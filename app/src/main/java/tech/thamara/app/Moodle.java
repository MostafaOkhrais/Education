package tech.thamara.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.SSLException;

// الاتصال بمودل الجامعة مباشرة، مفيش سيرفر بالنص
final class Moodle {
    static final class Expired extends IOException { Expired() { super("انتهت الجلسة"); } }
    static final class BadLogin extends IOException { BadLogin(String m) { super(m); } }
    static final class Blocked extends IOException { Blocked() { super("موقع الجامعة محمي بتحقق Cloudflare"); } }
    static final class Res { int code; String body = ""; String url; }
    static final String UA = "Mozilla/5.0 (Linux; Android 10) Thamara/1.0";

    final Store st;
    String base, sesskey, tok, ua;
    long uid;
    private final Map<String, String> jar = new LinkedHashMap<>();

    Moodle(Store st) {
        this.st = st;
        base = st.get("base");
        sesskey = st.get("sesskey");
        tok = st.get("tok");
        ua = st.get("ua");
        uid = st.getLong("uid");
        String c = st.get("jar");
        if (c != null) for (String kv : c.split("; ")) {
            int i = kv.indexOf('=');
            if (i > 0) jar.put(kv.substring(0, i), kv.substring(i + 1));
        }
    }

    static String normalize(String in) {
        String s = in.trim().replaceAll("\\s", "");
        if (s.isEmpty()) return null;
        if (s.startsWith("http://")) s = "https://" + s.substring(7);
        if (!s.startsWith("https://")) s = "https://" + s;
        s = s.replaceAll("/(login|my|course)(/.*)?$", "");
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    String cookieHeader() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : jar.entrySet()) {
            if (b.length() > 0) b.append("; ");
            b.append(e.getKey()).append('=').append(e.getValue());
        }
        return b.toString();
    }

    Map<String, String> jar() { return jar; }

    private void save() {
        st.put("base", base);
        st.put("sesskey", sesskey);
        st.put("tok", tok);
        st.put("ua", ua);
        st.putLong("uid", uid);
        st.put("jar", cookieHeader());
    }

    // طلب http وبعيد المحاولة لو النت ضعيف
    Res req(String method, String url, String body, String ctype) throws IOException {
        IOException last = null;
        for (int a = 0; a < 3; a++) {
            try { return once(method, url, body, ctype); }
            catch (SocketTimeoutException | java.net.SocketException e) {
                last = e;
                try { Thread.sleep(1000L << a); } catch (InterruptedException ie) { throw new IOException("توقف"); }
            }
        }
        throw last;
    }

    private Res once(String method, String url, String body, String ctype) throws IOException {
        String host = new URL(base).getHost();
        for (int hop = 0; hop < 10; hop++) {
            if (url.startsWith("http://")) url = "https://" + url.substring(7);
            URL u = new URL(url);
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", ua != null ? ua : UA);
            c.setRequestProperty("Accept-Language", "ar,en;q=0.8");
            if (u.getHost().equalsIgnoreCase(host) && !jar.isEmpty()) c.setRequestProperty("Cookie", cookieHeader());
            if (body != null && method.equals("POST")) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", ctype);
                byte[] b = body.getBytes("UTF-8");
                c.setFixedLengthStreamingMode(b.length);
                try (OutputStream o = c.getOutputStream()) { o.write(b); }
            }
            int code = c.getResponseCode();
            if (u.getHost().equalsIgnoreCase(host)) {
                List<String> sc = c.getHeaderFields().get("Set-Cookie");
                if (sc != null) for (String h : sc) {
                    String kv = h.split(";", 2)[0];
                    int i = kv.indexOf('=');
                    if (i <= 0) continue;
                    String k = kv.substring(0, i).trim(), v = kv.substring(i + 1).trim();
                    if (v.isEmpty() || v.equals("deleted") || h.toLowerCase().contains("max-age=0")) jar.remove(k);
                    else jar.put(k, v);
                }
            }
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                url = new URL(u, c.getHeaderField("Location")).toString();
                if (code == 301 || code == 302 || code == 303) { method = "GET"; body = null; }
                c.disconnect();
                continue;
            }
            Res r = new Res();
            r.code = code;
            r.url = url;
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in != null) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0 && bo.size() < 4_000_000) bo.write(buf, 0, n);
                r.body = bo.toString("UTF-8");
                in.close();
            }
            c.disconnect();
            if ((code == 403 || code == 503) && r.body.contains("challenges.cloudflare.com")) throw new Blocked();
            return r;
        }
        throw new IOException("تحويلات كثيرة");
    }

    static String find(String s, String re) {
        Matcher m = Pattern.compile(re, Pattern.DOTALL).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    // رسالة الخطأ بالعربي
    static String why(Exception e) {
        if (e instanceof BadLogin) return L.t(e.getMessage());
        if (e instanceof Blocked) return L.t("موقع الجامعة بيطلب الدخول من صفحته (تحقق أمني أو دخول موحّد). كمّل من الصفحة اللي فتحت");
        if (e instanceof Expired) return L.t("انتهت الجلسة، سجّل دخولك من جديد");
        if (e instanceof UnknownHostException) return L.t("ما قدرت أوصل لموقع الجامعة. تأكد من النت ومن عنوان الموقع");
        if (e instanceof SocketTimeoutException) return L.t("النت ضعيف والموقع ما رد. جرّب بعد شوي");
        if (e instanceof SSLException) return L.t("شهادة الأمان لموقع الجامعة غير صالحة، فمنعت الاتصال حمايةً لبياناتك");
        return L.f("تعذّر الاتصال: {0}", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }

    // تسجيل دخول عادي بحساب الجامعة
    void login(String site, String user, String pass) throws IOException {
        base = site;
        tok = null;
        ua = null;
        user = cleanUser(user);
        jar.clear();
        Res p = req("GET", base + "/login/index.php", null, null);
        // لو الجامعة حوّلتنا لموقع دخول موحّد (SSO) ما بنقدر نسجّل من التطبيق مباشرة
        if (p.url != null && !new URL(p.url).getHost().equalsIgnoreCase(new URL(base).getHost())) throw new Blocked();
        String tok = find(p.body, "name=\"logintoken\"\\s+value=\"([^\"]*)\"");
        String form = "username=" + enc(user) + "&password=" + enc(pass)
                + (tok != null ? "&logintoken=" + enc(tok) : "") + "&anchor=";
        Res r = req("POST", base + "/login/index.php", form, "application/x-www-form-urlencoded");
        pass = null;
        String sk = find(r.body, "\"sesskey\":\"(\\w+)\"");
        if (sk == null) sk = find(r.body, "logout\\.php\\?sesskey=(\\w+)");
        if (sk == null || r.body.contains("loginerrormessage")) {
            boolean bad = r.body.contains("loginerrormessage") || r.body.contains("name=\"logintoken\"");
            String why = find(r.body, "alert-danger[^>]*>\\s*([^<]{4,200})<");
            why = why == null ? "" : strip(why);
            // لو رد الجامعة غير رسالة كلمة السر المعتادة (مثلاً الجلسة انتهت) نعرضه
            throw new BadLogin(!bad ? "ما قدرت أتعرف على صفحة الجامعة. تأكد من العنوان"
                    : why.isEmpty() || why.contains("كلمة") || why.toLowerCase().contains("password") ? "اسم المستخدم أو كلمة المرور غير صحيحة"
                    : "رد الجامعة: " + why);
        }
        sesskey = sk;
        String nm = find(r.body, "class=\"usertext[^\"]*\"[^>]*>([^<]+)<");
        if (nm != null) st.put("name", android.text.Html.fromHtml(nm).toString().trim());
        String id = find(r.body, "\"userId\":(\\d+)");
        if (id == null) id = find(r.body, "data-userid=\"(\\d+)\"");
        uid = id == null ? 0 : Long.parseLong(id);
        save();
    }


    // بنوحّد اسم المستخدم: أرقام عربية/فارسية لإنجليزية، وبنشيل المسافات والرموز الخفية
    static String cleanUser(String u) {
        StringBuilder b = new StringBuilder();
        for (char ch : u.toCharArray()) {
            if (ch >= '\u0660' && ch <= '\u0669') b.append((char) ('0' + ch - '\u0660'));
            else if (ch >= '\u06F0' && ch <= '\u06F9') b.append((char) ('0' + ch - '\u06F0'));
            else if (ch == '\u200E' || ch == '\u200F' || ch == '\u200B' || ch == '\uFEFF' || ch == '\u00A0' || ch == '\u202A' || ch == '\u202C') continue;
            else b.append(ch);
        }
        return b.toString().trim();
    }

    // الدخول من صفحة الجامعة نفسها (WebView): بناخد الكوكيز والـ User-Agent ونكمل منهم
    void loginWithCookies(String site, String cookies, String agent) throws IOException {
        base = site;
        tok = null;
        ua = agent;
        jar.clear();
        for (String kv : cookies.split(";\\s*")) {
            int i = kv.indexOf('=');
            if (i > 0) jar.put(kv.substring(0, i).trim(), kv.substring(i + 1).trim());
        }
        Res r = req("GET", base + "/my/", null, null);
        String sk = find(r.body, "\"sesskey\":\"(\\w+)\"");
        if (sk == null) sk = find(r.body, "logout\\.php\\?sesskey=(\\w+)");
        if (sk == null || !r.body.contains("logout.php")) throw new BadLogin("ما قدرت أتأكد من دخولك. كمّل الدخول من صفحة الجامعة للآخر وجرّب مرة ثانية");
        sesskey = sk;
        String nm = find(r.body, "class=\"usertext[^\"]*\"[^>]*>([^<]+)<");
        if (nm != null) st.put("name", android.text.Html.fromHtml(nm).toString().trim());
        String id = find(r.body, "\"userId\":(\\d+)");
        if (id == null) id = find(r.body, "data-userid=\"(\\d+)\"");
        uid = id == null ? 0 : Long.parseLong(id);
        st.put("ua", ua);
        save();
    }


    // لو الموقع مشغول أو واقع ما نعتبرها انتهاء جلسة (قبل كان بيطلّع الطالب من حسابه)
    static void busy(Res r) throws IOException {
        if (r.code >= 500 || r.code == 429) throw new IOException(L.f("موقع الجامعة مشغول أو واقع مؤقتاً ({0}). جرّب بعد شوي", String.valueOf(r.code)));
    }

    // بنتأكد إنه ما زلنا داخلين. بنعتبرها انتهاء جلسة بس لو الموقع رجّعنا لصفحة الدخول
    static void ensureSession(Res r) throws IOException {
        busy(r);
        if (r.url != null && r.url.contains("/login/") || r.body.contains("name=\"logintoken\"")) throw new Expired();
    }

    String ajax(String fn, String args) throws IOException {
        if (tok != null) return ws(fn, args);
        Res r = req("POST", base + "/lib/ajax/service.php?sesskey=" + sesskey + "&info=" + fn,
                "[{\"index\":0,\"methodname\":\"" + fn + "\",\"args\":" + args + "}]", "application/json");
        String b = r.body.trim();
        if (!b.startsWith("[")) {
            busy(r);
            if (r.url != null && r.url.contains("/login/") || b.contains("logintoken")) throw new Expired();
            throw new IOException("رد غير متوقع من الموقع");
        }
        try {
            JSONObject o = new JSONArray(b).getJSONObject(0);
            if (o.optBoolean("error")) {
                String code = o.optJSONObject("exception") == null ? "" : o.optJSONObject("exception").optString("errorcode");
                if (code.contains("login") || code.contains("sesskey")) throw new Expired();
                throw new IOException(L.f("رفض الموقع الطلب ({0})", code));
            }
            return o.get("data").toString();
        } catch (org.json.JSONException e) {
            throw new IOException("رد غير متوقع من الموقع");
        }
    }


    // ---------- الدخول بالتوكن (Moodle Mobile) ----------
    // بنستعمله لو صفحة الدخول العادية ما اشتغلت، أو لو الطالب اختاره
    void loginToken(String site, String user, String pass) throws IOException {
        base = site;
        ua = null;
        user = cleanUser(user);
        jar.clear();
        Res r = req("POST", base + "/login/token.php",
                "username=" + enc(user) + "&password=" + enc(pass) + "&service=moodle_mobile_app", "application/x-www-form-urlencoded");
        pass = null;
        JSONObject o;
        try { o = new JSONObject(r.body.trim()); }
        catch (org.json.JSONException e) { throw new BadLogin("ما قدرت أتعرف على صفحة الجامعة. تأكد من العنوان"); }
        String t = o.optString("token");
        if (t.isEmpty()) {
            String code = o.optString("errorcode");
            throw new BadLogin(code.equals("invalidlogin") ? "اسم المستخدم أو كلمة المرور غير صحيحة"
                    : "هالجامعة ما بتسمح بدخول تطبيقات الجوال، جرّب الدخول العادي");
        }
        tok = t;
        sesskey = "token";
        try {
            JSONObject si = new JSONObject(ws("core_webservice_get_site_info", "{}"));
            uid = si.optLong("userid");
            String fn = si.optString("fullname");
            if (!fn.isEmpty()) st.put("name", fn);
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        save();
    }

    // نداء REST بالتوكن، والباراميترات بتتحول لـ form
    String ws(String fn, String args) throws IOException {
        StringBuilder f = new StringBuilder("wstoken=" + enc(tok) + "&wsfunction=" + enc(fn) + "&moodlewsrestformat=json");
        try {
            JSONObject a = new JSONObject(args);
            java.util.Iterator<String> it = a.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object v = a.get(k);
                if (v == JSONObject.NULL) continue;
                if (v instanceof JSONArray) {
                    JSONArray arr = (JSONArray) v;
                    for (int i = 0; i < arr.length(); i++) f.append('&').append(enc(k + "[" + i + "]")).append('=').append(enc(String.valueOf(arr.get(i))));
                } else f.append('&').append(enc(k)).append('=').append(enc(v instanceof Boolean ? ((Boolean) v ? "1" : "0") : String.valueOf(v)));
            }
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        Res r = req("POST", base + "/webservice/rest/server.php", f.toString(), "application/x-www-form-urlencoded");
        String b = r.body.trim();
        if (!b.startsWith("{") && !b.startsWith("[")) throw new IOException("رد غير متوقع من الموقع");
        if (b.startsWith("{") && b.contains("\"exception\"")) {
            try {
                String code = new JSONObject(b).optString("errorcode");
                if (code.equals("invalidtoken") || code.equals("accessexception") && b.contains("token")) throw new Expired();
                throw new IOException(L.f("رفض الموقع الطلب ({0})", code));
            } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        }
        return b;
    }

    private String apiGrades() throws IOException {
        JSONArray out = new JSONArray();
        try {
            java.util.HashMap<String, String> names = new java.util.HashMap<>();
            JSONArray cs = new JSONObject(st.get("c_courses") == null ? fetch("courses") : st.get("c_courses")).optJSONArray("courses");
            for (int i = 0; cs != null && i < cs.length(); i++) names.put(cs.getJSONObject(i).optString("id"), strip(cs.getJSONObject(i).optString("fullname")));
            JSONArray g = new JSONObject(ws("gradereport_overview_get_course_grades", "{\"userid\":" + uid + "}")).optJSONArray("grades");
            for (int i = 0; g != null && i < g.length(); i++) {
                JSONObject o = g.getJSONObject(i);
                String id = o.optString("courseid");
                String gr = strip(o.optString("grade", "-"));
                out.put(new JSONObject().put("c", names.containsKey(id) ? names.get(id) : id).put("g", gr.isEmpty() ? "-" : gr)
                        .put("u", base + "/grade/report/user/index.php?id=" + id));
            }
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        return out.toString();
    }

    private String apiCourseGrades(String id) throws IOException {
        JSONArray out = new JSONArray();
        try {
            JSONArray ug = new JSONObject(ws("gradereport_user_get_grade_items", "{\"courseid\":" + enc(id) + ",\"userid\":" + uid + "}")).optJSONArray("usergrades");
            JSONArray it = ug == null || ug.length() == 0 ? null : ug.getJSONObject(0).optJSONArray("gradeitems");
            for (int i = 0; it != null && i < it.length(); i++) {
                JSONObject x = it.getJSONObject(i);
                String ty = x.optString("itemtype");
                String n = x.isNull("itemname") ? "" : strip(x.optString("itemname"));
                if (n.isEmpty()) n = ty.equals("course") ? "المجموع" : ty.equals("category") ? "تصنيف" : "";
                if (n.isEmpty()) continue;
                String g = strip(x.optString("gradeformatted", ""));
                String r = x.has("grademax") ? x.optString("grademin", "0") + "–" + x.optString("grademax") : "";
                out.put(new JSONObject().put("n", n).put("g", g).put("r", r).put("p", strip(x.optString("percentageformatted", "")))
                        .put("cat", ty.equals("course") || ty.equals("category")));
            }
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        return out.toString();
    }

    private String apiCourse(String id) throws IOException {
        JSONArray secs = new JSONArray();
        try {
            JSONArray a = new JSONArray(ws("core_course_get_contents", "{\"courseid\":" + enc(id) + "}"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject sc = a.getJSONObject(i);
                JSONArray ms = sc.optJSONArray("modules"), items = new JSONArray();
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                String page = base + "/course/view.php?id=" + id;
                text(items, seen, sc.optString("summary"), base, page, false);
                for (int k = 0; ms != null && k < ms.length(); k++) {
                    JSONObject m = ms.getJSONObject(k);
                    String ty = m.optString("modname"), url = m.optString("url");
                    JSONArray ct = m.optJSONArray("contents");
                    if (ty.equals("resource") && ct != null && ct.length() > 0 && ct.getJSONObject(0).has("fileurl")) {
                        String fu = ct.getJSONObject(0).optString("fileurl");
                        url = fu + (fu.contains("?") ? "&" : "?") + "token=" + tok;
                    }
                    String ds = m.optString("description");
                    if (ty.equals("label")) { text(items, seen, ds, base, page, true); continue; }
                    if (ty.equals("subsection")) continue;
                    if (!m.optBoolean("uservisible", true)) {
                        items.put(new JSONObject().put("type", ty).put("name", strip(m.optString("name"))).put("url", page).put("lock", true));
                        continue;
                    }
                    if (url.isEmpty()) continue;
                    items.put(new JSONObject().put("type", ty).put("name", strip(m.optString("name"))).put("url", url));
                    links(items, seen, ds, base);
                }
                for (int k = 0; k < items.length(); k++) {
                    String u = items.getJSONObject(k).optString("url");
                    if (u.contains("/webservice/pluginfile.php") && !u.contains("token=")) items.getJSONObject(k).put("url", u + (u.contains("?") ? "&" : "?") + "token=" + tok);
                }
                if (items.length() > 0) secs.put(new JSONObject().put("name", strip(sc.optString("name"))).put("items", items));
            }
            return new JSONObject().put("sections", secs).toString();
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
    }

    // ---------- الإعلانات (منتدى الإعلانات في كل مادة) ----------
    static final Pattern NEWS = Pattern.compile("(?i)announce|news|إعلان|اعلان|أخبار|اخبار");

    // بنجيب آخر إعلانات المواد: [{cid,c,id,t,u}]
    private String announcements() throws IOException {
        JSONArray out = new JSONArray();
        String raw = st.get("c_courses");
        if (raw == null) raw = fetch("courses");
        try {
            JSONArray cs = new JSONObject(raw).optJSONArray("courses");
            java.util.ArrayList<JSONObject> all = new java.util.ArrayList<>();
            for (int i = 0; cs != null && i < Math.min(cs.length(), 15); i++) {
                String cid = cs.getJSONObject(i).optString("id"), cn = strip(cs.getJSONObject(i).optString("fullname"));
                try {
                    JSONArray ds = tok != null ? apiNews(cid) : htmlNews(cid);
                    for (int k = 0; k < ds.length(); k++) {
                        JSONObject d = ds.getJSONObject(k);
                        all.add(new JSONObject().put("cid", cid).put("c", cn).put("id", d.optLong("id")).put("t", d.optString("t")).put("u", d.optString("u")));
                    }
                } catch (Expired e) { throw e; } catch (IOException | org.json.JSONException e) { /* مادة وحدة فشلت، كمّل */ }
            }
            java.util.Collections.sort(all, (x, y) -> Long.compare(y.optLong("id"), x.optLong("id")));
            for (JSONObject o : all) out.put(o);
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
        return out.toString();
    }

    private JSONArray htmlNews(String cid) throws IOException, org.json.JSONException {
        JSONArray res = new JSONArray();
        String nf = st.get("nf_" + cid);
        if (nf == null) {
            Res r = req("GET", base + "/course/view.php?id=" + enc(cid), null, null);
            ensureSession(r);
            nf = "-";
            JSONArray secs = new JSONObject(parseCourse(r.body, base)).optJSONArray("sections");
            for (int i = 0; secs != null && i < secs.length() && nf.equals("-"); i++) {
                JSONArray its = secs.getJSONObject(i).getJSONArray("items");
                for (int k = 0; k < its.length(); k++) {
                    JSONObject o = its.getJSONObject(k);
                    if (o.optString("type").equals("forum") && o.optString("url").contains("/mod/forum/") && NEWS.matcher(o.optString("name")).find()) {
                        String id = find(o.optString("url"), "[?&]id=(\\d+)");
                        if (id != null) { nf = id; break; }
                    }
                }
            }
            st.put("nf_" + cid, nf);
        }
        if (nf.equals("-")) return res;
        Res v = req("GET", base + "/mod/forum/view.php?id=" + nf, null, null);
        ensureSession(v);
        Matcher a = Pattern.compile("(?s)<a[^>]*href=\"([^\"]*/mod/forum/discuss\\.php\\?d=(\\d+)[^\"#]*)\"[^>]*>(.*?)</a>").matcher(v.body);
        java.util.LinkedHashMap<String, String[]> seen = new java.util.LinkedHashMap<>();
        while (a.find()) {
            String t = strip(a.group(3));
            String[] old = seen.get(a.group(2));
            if (!t.isEmpty() && (old == null || old[0].isEmpty())) seen.put(a.group(2), new String[]{t, a.group(1).replace("&amp;", "&")});
            else if (old == null) seen.put(a.group(2), new String[]{"", a.group(1).replace("&amp;", "&")});
        }
        int n = 0;
        for (Map.Entry<String, String[]> e : seen.entrySet()) {
            if (e.getValue()[0].isEmpty() || n >= 5) continue;
            res.put(new JSONObject().put("id", Long.parseLong(e.getKey())).put("t", e.getValue()[0]).put("u", e.getValue()[1]));
            n++;
        }
        return res;
    }

    private JSONArray apiNews(String cid) throws IOException, org.json.JSONException {
        JSONArray res = new JSONArray();
        String nf = st.get("nf_" + cid);
        if (nf == null) {
            nf = "-";
            JSONArray fs = new JSONArray(ws("mod_forum_get_forums_by_courses", "{\"courseids\":[" + enc(cid) + "]}"));
            for (int i = 0; i < fs.length(); i++) if (fs.getJSONObject(i).optString("type").equals("news")) { nf = fs.getJSONObject(i).optString("id"); break; }
            st.put("nf_" + cid, nf);
        }
        if (nf.equals("-")) return res;
        JSONArray ds = new JSONObject(ws("mod_forum_get_forum_discussions", "{\"forumid\":" + nf + ",\"sortorder\":-1,\"page\":0,\"perpage\":5}")).optJSONArray("discussions");
        for (int i = 0; ds != null && i < ds.length(); i++) {
            JSONObject d = ds.getJSONObject(i);
            String t = strip(d.optString("name", d.optString("subject")));
            long id = d.optLong("discussion");
            if (!t.isEmpty() && id > 0) res.put(new JSONObject().put("id", id).put("t", t).put("u", base + "/mod/forum/discuss.php?d=" + id));
        }
        return res;
    }

    // بنوصل لرابط الملف الفعلي (مودل أحياناً بيحوّل لصفحة فيها الملف مضمّن) عشان التنزيل الجماعي
    String resolveFile(String url) throws IOException {
        if (url.contains("pluginfile.php")) return url;
        String host = new URL(base).getHost(), cur = url;
        for (int hop = 0; hop < 6; hop++) {
            if (cur.startsWith("http://")) cur = "https://" + cur.substring(7);
            URL u = new URL(cur);
            if (!u.getHost().equalsIgnoreCase(host)) return cur;
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            try {
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(25000);
                c.setRequestProperty("User-Agent", ua != null ? ua : UA);
                if (!jar.isEmpty()) c.setRequestProperty("Cookie", cookieHeader());
                int code = c.getResponseCode();
                String loc = c.getHeaderField("Location");
                if (code >= 300 && code < 400 && loc != null) { cur = new URL(u, loc).toString(); continue; }
                String ct = c.getContentType();
                if (c.getHeaderField("Content-Disposition") != null || ct != null && !ct.contains("text/html")) return cur;
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in == null) return null;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0 && bo.size() < 1_000_000) bo.write(buf, 0, n);
                in.close();
                String f = find(bo.toString("UTF-8"), "href=\"(https?:[^\"]*pluginfile\\.php[^\"]*)\"");
                return f == null ? null : f.replace("&amp;", "&");
            } finally { c.disconnect(); }
        }
        return null;
    }

    // بجيب البيانات وبحفظ نسخة عشان تشتغل بدون نت
    String fetch(String key) throws IOException {
        String out;
        long now = System.currentTimeMillis() / 1000;
        switch (key) {
            case "courses":
                out = ajax("core_course_get_enrolled_courses_by_timeline_classification",
                        "{\"offset\":0,\"limit\":0,\"classification\":\"all\",\"sort\":\"fullname\",\"customfieldname\":\"\",\"customfieldvalue\":\"\"}");
                break;
            case "events":
                out = events(now);
                break;
            case "notifs":
                out = ajax("message_popup_get_popup_notifications",
                        "{\"useridto\":" + uid + ",\"newestfirst\":true,\"limit\":30,\"offset\":0}");
                break;
            case "msgs":
                out = ajax("core_message_get_conversations",
                        "{\"userid\":" + uid + ",\"type\":null,\"limitnum\":30,\"limitfrom\":0,\"favourites\":false,\"mergeself\":true}");
                break;
            case "grades":
                out = tok != null ? apiGrades() : grades();
                break;
            case "asg":
                out = noDue(now);
                break;
            case "ann":
                out = announcements();
                break;
            default:
                throw new IOException("نوع غير معروف");
        }
        st.put("c_" + key, out);
        st.putLong("t_" + key, System.currentTimeMillis());
        st.put("jar", cookieHeader());
        return out;
    }

    // كل المهام بين تاريخين، صفحة ورا صفحة (مودل بيرجّع 50 كحد أقصى بالطلب)
    private JSONArray actions(long from, long to) throws IOException, org.json.JSONException {
        JSONArray all = new JSONArray();
        String extra = ",\"limittononsuspendedevents\":true";
        long after = 0;
        for (int p = 0; p < 5; p++) {
            String a = "{\"limitnum\":50,\"timesortfrom\":" + from + (to > 0 ? ",\"timesortto\":" + to : "") + (after > 0 ? ",\"aftereventid\":" + after : "");
            String d;
            try { d = ajax("core_calendar_get_action_events_by_timesort", a + extra + "}"); }
            catch (Expired e) { throw e; }
            catch (IOException e) {
                if (extra.isEmpty()) throw e;
                extra = "";   // نسخ مودل القديمة ما بتعرف هالخيار
                d = ajax("core_calendar_get_action_events_by_timesort", a + "}");
            }
            JSONArray ev = new JSONObject(d).optJSONArray("events");
            for (int i = 0; ev != null && i < ev.length(); i++) all.put(ev.get(i));
            if (ev == null || ev.length() < 50) break;
            after = ev.getJSONObject(ev.length() - 1).optLong("id");
            if (after == 0) break;
        }
        return all;
    }

    private String events(long now) throws IOException {
        IOException last = null;
        try {
            JSONArray up = actions(now - 3600, 0), od = new JSONArray(), cal = new JSONArray();
            // الفايتة (آخر 45 يوم ولسا مش مسلّمة)، ومواعيد كتبها الدكتور بالتقويم بإيده (زي امتحان). لو فشلوا عادي
            try { od = actions(now - 45 * 86400L, now); } catch (Expired e) { throw e; } catch (Exception ignored) { }
            try {
                JSONArray c = new JSONObject(ajax("core_calendar_get_calendar_upcoming_view", "{\"courseid\":1,\"categoryid\":0}")).optJSONArray("events");
                for (int i = 0; c != null && i < c.length(); i++) {
                    JSONObject e = c.getJSONObject(i);
                    if (!e.isNull("modulename") && !e.optString("modulename").isEmpty()) continue;
                    cal.put(new JSONObject().put("id", e.optString("id")).put("name", e.optString("name")).put("timesort", e.optLong("timesort", e.optLong("timestart")))
                            .put("url", e.optString("viewurl", e.optString("url"))).putOpt("course", e.optJSONObject("course")));
                }
            } catch (Expired e) { throw e; } catch (Exception ignored) { }
            return merge(up, od, cal);
        } catch (Expired e) { throw e; } catch (IOException e) { last = e; } catch (org.json.JSONException e) { last = new IOException("رد غير متوقع من الموقع"); }
        try {
            String d = ajax("core_calendar_get_calendar_upcoming_view", "{\"courseid\":1,\"categoryid\":0}");
            JSONArray src = new JSONObject(d).optJSONArray("events");
            JSONArray out = new JSONArray();
            for (int i = 0; src != null && i < src.length(); i++) {
                JSONObject e = src.getJSONObject(i);
                JSONObject n = new JSONObject();
                n.put("name", e.optString("name"));
                n.put("timesort", e.optLong("timesort", e.optLong("timestart")));
                n.put("url", e.optString("viewurl", e.optString("url")));
                JSONObject c = e.optJSONObject("course");
                if (c != null) n.put("course", c);
                out.put(n);
            }
            return new JSONObject().put("events", out).toString();
        } catch (Expired e) { throw e; } catch (Exception e) {
            throw last != null ? last : new IOException("تعذّر جلب المهام");
        }
    }

    static String merge(JSONArray... srcs) throws org.json.JSONException {
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        java.util.ArrayList<JSONObject> all = new java.util.ArrayList<>();
        for (JSONArray src : srcs)
            for (int i = 0; i < src.length(); i++) if (seen.add(Store.evKey(src.getJSONObject(i)))) all.add(src.getJSONObject(i));
        java.util.Collections.sort(all, (x, y) -> Long.compare(x.optLong("timesort"), y.optLong("timesort")));
        JSONArray out = new JSONArray();
        for (JSONObject e : all) out.put(e);
        return new JSONObject().put("events", out).toString();
    }

    // درجات المادة بالتفصيل من صفحة تقرير الطالب
    String courseGrades(String id) throws IOException {
        if (tok != null) {
            String o = apiCourseGrades(id);
            st.put("c_cg_" + id, o);
            st.putLong("t_cg_" + id, System.currentTimeMillis());
            return o;
        }
        Res r = req("GET", base + "/grade/report/user/index.php?id=" + enc(id), null, null);
        ensureSession(r);
        String out = parseGradeItems(r.body);
        st.put("c_cg_" + id, out);
        st.putLong("t_cg_" + id, System.currentTimeMillis());
        return out;
    }

    private static String gcell(String row, String col) {
        Matcher m = Pattern.compile("<(?:td|th)[^>]*class=\"[^\"]*column-" + col + "[^\"]*\"[^>]*>(.*?)</(?:td|th)>", Pattern.DOTALL).matcher(row);
        return m.find() ? strip(m.group(1)) : null;
    }

    // بقرا جدول التقرير: [{n,g,r,p,cat}]
    static String parseGradeItems(String html) {
        JSONArray out = new JSONArray();
        try {
            Matcher tm = Pattern.compile("(<table[^>]*user-grade.*?</table>)", Pattern.DOTALL).matcher(html);
            String t = tm.find() ? tm.group(1) : null;
            if (t == null) { Matcher g = Pattern.compile("(<table[^>]*generaltable.*?</table>)", Pattern.DOTALL).matcher(html); t = g.find() ? g.group(1) : null; }
            if (t == null) return out.toString();
            for (String row : t.split("<tr")) {
                if (!row.contains("<td")) continue;
                String n = gcell(row, "itemname");
                if (n == null || n.isEmpty()) continue;
                String g = gcell(row, "grade"), rg = gcell(row, "range"), p = gcell(row, "percentage");
                JSONObject o = new JSONObject().put("n", n).put("g", g == null ? "" : g).put("r", rg == null ? "" : rg).put("p", p == null ? "" : p);
                o.put("cat", row.contains("category") || row.contains("courseitem"));
                out.put(o);
            }
        } catch (Exception ignored) { }
        return out.toString();
    }

    // محتوى المادة (أقسام وملفات وواجبات) من صفحتها
    String course(String id) throws IOException {
        if (tok != null) {
            String o = apiCourse(id);
            st.put("c_course_" + id, o);
            st.putLong("t_course_" + id, System.currentTimeMillis());
            return o;
        }
        Res r = req("GET", base + "/course/view.php?id=" + enc(id), null, null);
        ensureSession(r);
        String page = base + "/course/view.php?id=" + id;
        java.util.TreeMap<Integer, JSONObject> secs = parseSecs(r.body, base, page);
        otherSections(r.body, id, secs, page);
        if (r.body.contains("core_courseformat"))
            try { mergeState(secs, ajax("core_courseformat_get_state", "{\"courseid\":" + id + "}"), page); }
            catch (Expired e) { throw e; } catch (IOException | org.json.JSONException ignored) { }
        String out = pack(secs);
        st.put("c_course_" + id, out);
        st.putLong("t_course_" + id, System.currentTimeMillis());
        return out;
    }

    static String strip(String h) {
        String t = h.replaceAll("(?s)<span class=\"(?:accesshide|visually-hidden|sr-only)[^\"]*\"[^>]*>.*?</span>", "")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#039;", "'").replace("&#39;", "'").replace("&nbsp;", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    // بقرا صفحة المادة (مودل 3 و 4): {sections:[{name,items:[{type,name,url}]}]}
    static String parseCourse(String html, String base) { return pack(parseSecs(html, base, base)); }

    private static String pack(java.util.TreeMap<Integer, JSONObject> m) {
        JSONArray out = new JSONArray();
        try {
            for (JSONObject s : m.values()) if (s.getJSONArray("items").length() > 0)
                out.put(new JSONObject().put("name", s.optString("name")).put("items", s.getJSONArray("items")));
            return new JSONObject().put("sections", out).toString();
        } catch (Exception e) { return "{\"sections\":[]}"; }
    }

    static final Pattern VIEW = Pattern.compile("(?s)<a[^>]*href=\"([^\"]*/mod/(\\w+)/view\\.php\\?id=\\d+[^\"]*)\"[^>]*>(.*?)</a>");

    // الأقسام برقمها. sum = القسم معروض كعنوان بس ومحتواه بصفحة لحاله، did = رقمه بقاعدة مودل
    static java.util.TreeMap<Integer, JSONObject> parseSecs(String html, String base, String page) {
        java.util.TreeMap<Integer, JSONObject> res = new java.util.TreeMap<>();
        try {
            Matcher m = Pattern.compile("<li[^>]*\\bid=\"section-(\\d+)\"[^>]*>").matcher(html);
            java.util.ArrayList<int[]> pos = new java.util.ArrayList<>();
            java.util.ArrayList<String> tags = new java.util.ArrayList<>();
            while (m.find()) { pos.add(new int[]{m.start(), m.end(), Integer.parseInt(m.group(1))}); tags.add(m.group()); }
            for (int k = 0; k < pos.size(); k++) {
                int end = k + 1 < pos.size() ? pos.get(k + 1)[0] : html.length();
                String chunk = html.substring(pos.get(k)[1], end);
                String tag = tags.get(k);
                String name = find(tag, "data-sectionname=\"([^\"]*)\"");
                if (name == null) name = find(tag, "aria-label=\"([^\"]*)\"");
                if (name == null) {
                    String h = find(chunk, "(?s)<h3[^>]*sectionname[^>]*>(.*?)</h3>");
                    if (h != null) name = strip(h);
                }
                name = name == null ? "" : strip(name);
                JSONObject sec = new JSONObject().put("name", name).put("items", items(chunk, base, page, !html.contains("modtype_") || !chunk.contains("modtype_") && chunk.contains("class=\"activity ")))
                        .put("sum", tag.contains("section-summary")).put("did", String.valueOf(find(tag, "data-id=\"(\\d+)\"")));
                if (!res.containsKey(pos.get(k)[2])) res.put(pos.get(k)[2], sec);
            }
        } catch (Exception ignored) { }
        return res;
    }

    private static JSONArray items(String chunk, String base, String page, boolean plain) throws org.json.JSONException {
        JSONArray out = new JSONArray();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        Matcher li = Pattern.compile("<li[^>]*\\bmodtype_(\\w+)[^>]*>").matcher(chunk);
        java.util.ArrayList<int[]> at = new java.util.ArrayList<>();
        java.util.ArrayList<String> ty = new java.util.ArrayList<>();
        while (li.find()) { at.add(new int[]{li.start()}); ty.add(li.group(1)); }
        String head = at.isEmpty() ? chunk : chunk.substring(0, at.get(0)[0]);
        text(out, seen, box(head, "summarytext|summary"), base, page, false);
        if (plain) {   // قوالب ما بتكتب نوع النشاط
            Matcher a = VIEW.matcher(chunk);
            while (a.find()) add(out, seen, a.group(2), strip(a.group(3)), a.group(1).replace("&amp;", "&"));
            return out;
        }
        for (int i = 0; i < at.size(); i++) {
            String c = chunk.substring(at.get(i)[0], i + 1 < at.size() ? at.get(i + 1)[0] : chunk.length()), t = ty.get(i);
            if (t.equals("subsection")) continue;   // محتواه بيجي كقسم لحاله
            String extra = box(c, "activity-altcontent|contentwithoutlink|contentafterlink");
            if (t.equals("label")) { text(out, seen, extra, base, page, true); continue; }
            boolean ok = false;
            String mid = find(c, "id=\"module-(\\d+)\"");
            Matcher a = VIEW.matcher(c);
            while (!ok && a.find()) {
                String n = strip(a.group(3));
                // شرط الفتح أحياناً فيه رابط لنشاط ثاني
                if (n.isEmpty() || mid != null && !a.group(1).matches(".*[?;&]id=" + mid + "(\\D.*)?")) continue;
                add(out, seen, a.group(2), n, a.group(1).replace("&amp;", "&"));
                ok = true;
            }
            if (ok) { links(out, seen, extra, base); continue; }
            // نشاط بدون رابط: يا مقفل بشرط من الدكتور، يا ملفاته معروضة بنفس الصفحة
            String n = find(c, "data-activityname=\"([^\"]*)\"");
            if (n == null) n = find(c, "(?s)class=\"instancename\">(.*?)</span>");
            if (n == null || strip(n).isEmpty() || mid == null) continue;
            boolean lock = c.contains("availabilityinfo") || c.contains("isrestricted") || c.contains("dimmed");
            out.put(new JSONObject().put("type", t).put("name", strip(n)).put("url", page + "#module-" + mid).put("cm", mid).put("lock", lock));
            links(out, seen, c, base);
        }
        return out;
    }

    private static void add(JSONArray out, java.util.Set<String> seen, String type, String name, String url) throws org.json.JSONException {
        if (name.isEmpty() || !seen.add(url)) return;
        out.put(new JSONObject().put("type", type).put("name", name).put("url", url));
    }

    // محتوى أول div من الكلاسات المطلوبة، مع كل اللي جواه
    static String box(String h, String cls) {
        Matcher m = Pattern.compile("<div[^>]*class=\"(?:[^\"]*\\s)?(?:" + cls + ")(?:\\s[^\"]*)?\"[^>]*>").matcher(h);
        if (!m.find()) return "";
        Matcher d = Pattern.compile("<div\\b|</div>").matcher(h);
        int depth = 1, p = m.end();
        while (d.find(p)) {
            depth += d.group().startsWith("</") ? -1 : 1;
            if (depth == 0) return h.substring(m.end(), d.start());
            p = d.end();
        }
        return "";
    }

    // نص كتبه الدكتور بالصفحة مباشرة (كثير بيحطوا المحاضرات والروابط هيك) + الروابط اللي جواه
    private static void text(JSONArray out, java.util.Set<String> seen, String h, String base, String page, boolean pics) throws org.json.JSONException {
        if (h.isEmpty()) return;
        JSONArray ls = new JSONArray();
        links(ls, seen, h, base);
        String t = strip(h.replaceAll("(?s)<(script|style)\\b.*?</\\1>", " "));
        if (t.length() > 400) t = t.substring(0, 400).trim() + "…";
        boolean same = ls.length() == 1 && t.equals(ls.getJSONObject(0).optString("name"));
        if (!t.isEmpty() && !same) out.put(new JSONObject().put("type", "label").put("name", t).put("url", page));
        if (t.isEmpty() && ls.length() == 0 && pics) {
            String src = find(h, "<img[^>]*src=\"([^\"]*pluginfile\\.php[^\"]*)\"");
            if (src != null) add(ls, seen, "file", fileName(src), src.replace("&amp;", "&"));
        }
        for (int i = 0; i < ls.length(); i++) out.put(ls.get(i));
    }

    private static void links(JSONArray out, java.util.Set<String> seen, String h, String base) throws org.json.JSONException {
        Matcher a = Pattern.compile("(?s)<a\\b[^>]*href=\"(https?://[^\"]+)\"[^>]*>(.*?)</a>").matcher(h);
        while (a.find()) {
            String u = a.group(1).replace("&amp;", "&"), n = strip(a.group(2)), t;
            if (u.startsWith(base + "/")) {
                if (!u.contains("pluginfile.php")) continue;   // روابط لأنشطة ثانية، بتطلع بمكانها
                t = "file";
            } else t = video(u) ? "video" : "url";
            add(out, seen, t, n.isEmpty() || n.startsWith("http") && t.equals("file") ? fileName(u) : n, u);
        }
        Matcher f = Pattern.compile("<(iframe|video|audio|source)\\b[^>]*\\bsrc=\"(https?://[^\"]+)\"[^>]*>").matcher(h);
        while (f.find()) {
            String u = f.group(2).replace("&amp;", "&"), y = find(u, "youtube(?:-nocookie)?\\.com/embed/([\\w-]{11})"), n = find(f.group(), "title=\"([^\"]+)\"");
            if (y != null) u = "https://www.youtube.com/watch?v=" + y;
            add(out, seen, "video", n != null ? strip(n) : u.contains("pluginfile.php") ? fileName(u) : "فيديو", u);
        }
    }

    private static boolean video(String u) { return u.contains("youtube.com/") || u.contains("youtu.be/") || u.contains("vimeo.com/"); }

    private static String fileName(String u) {
        String p = u.replaceAll("[?#].*$", "");
        p = p.substring(p.lastIndexOf('/') + 1);
        try { p = java.net.URLDecoder.decode(p, "UTF-8"); } catch (Exception ignored) { }
        return p.isEmpty() ? u : p;
    }

    // مواد بتعرض كل أسبوع بصفحة لحاله: بنفتح الأقسام اللي ما بيّن محتواها
    private void otherSections(String html, String id, java.util.TreeMap<Integer, JSONObject> secs, String page) throws IOException {
        Matcher m = Pattern.compile("href=\"([^\"#]*/course/(?:section\\.php\\?id=(\\d+)|view\\.php\\?[^\"#]*section=(\\d+))[^\"#]*)").matcher(html);
        java.util.LinkedHashMap<String, String> todo = new java.util.LinkedHashMap<>();
        java.util.HashMap<String, Integer> byDid = new java.util.HashMap<>();
        for (Map.Entry<Integer, JSONObject> e : secs.entrySet()) byDid.put(e.getValue().optString("did"), e.getKey());
        while (m.find()) {
            String u = m.group(1).replace("&amp;", "&");
            if (m.group(3) != null && !u.matches(".*[?&]id=" + id + "(&.*)?$")) continue;
            Integer n = m.group(3) != null ? Integer.valueOf(m.group(3)) : byDid.get(m.group(2));
            if (n != null && secs.containsKey(n) && !secs.get(n).optBoolean("sum")) continue;
            String k = n != null ? "n" + n : "d" + m.group(2);
            if (!todo.containsKey(k) && todo.size() < 30) todo.put(k, u);
        }
        IOException fail = null;
        for (Map.Entry<String, String> e : todo.entrySet()) {
            try {
                Res r = req("GET", e.getValue(), null, null);
                ensureSession(r);
                for (Map.Entry<Integer, JSONObject> s : parseSecs(r.body, base, page).entrySet()) {
                    boolean mine = e.getKey().startsWith("d") ? !secs.containsKey(s.getKey()) : e.getKey().equals("n" + s.getKey());
                    if (!mine) continue;
                    JSONObject old = secs.get(s.getKey());
                    if (s.getValue().optString("name").isEmpty() && old != null) s.getValue().put("name", old.optString("name"));
                    if (old == null || s.getValue().getJSONArray("items").length() > 0) secs.put(s.getKey(), s.getValue());
                }
            } catch (Expired x) { throw x; } catch (IOException x) { fail = x; } catch (org.json.JSONException ignored) { }
        }
        // لو قسم ما وصل والنسخة المحفوظة موجودة، بنخليها بدل ما نستبدلها بنسخة ناقصة
        if (fail != null && st.get("c_course_" + id) != null) throw fail;
    }

    // مودل 4+: قائمة بكل أنشطة المادة. بنضيف منها أي شي ما قدرنا نقراه من الصفحة
    static void mergeState(java.util.TreeMap<Integer, JSONObject> secs, String state, String page) throws org.json.JSONException {
        JSONObject s = new JSONObject(state);
        java.util.HashSet<String> have = new java.util.HashSet<>();
        for (JSONObject x : secs.values()) {
            JSONArray its = x.getJSONArray("items");
            for (int i = 0; i < its.length(); i++) {
                JSONObject o = its.getJSONObject(i);
                have.add(o.has("cm") ? o.optString("cm") : String.valueOf(find(o.optString("url"), "/mod/\\w+/view\\.php\\?id=(\\d+)")));
            }
        }
        java.util.HashMap<String, String> names = new java.util.HashMap<>();
        JSONArray ss = s.optJSONArray("section"), cm = s.optJSONArray("cm");
        for (int i = 0; ss != null && i < ss.length(); i++) names.put(ss.getJSONObject(i).optString("number"), strip(ss.getJSONObject(i).optString("title")));
        for (int i = 0; cm != null && i < cm.length(); i++) {
            JSONObject c = cm.getJSONObject(i);
            String t = c.optString("module"), u = c.optString("url");
            if (t.equals("label") || t.equals("subsection") || t.isEmpty() || !c.optBoolean("visible", true) || !have.add(c.optString("id"))) continue;
            boolean lock = !c.optBoolean("uservisible", true) || u.isEmpty();
            int n = c.optInt("sectionnumber");
            if (!secs.containsKey(n)) secs.put(n, new JSONObject().put("name", names.containsKey("" + n) ? names.get("" + n) : "").put("items", new JSONArray()));
            secs.get(n).getJSONArray("items").put(new JSONObject().put("type", t).put("name", strip(c.optString("name")))
                    .put("url", lock ? page : u).put("cm", c.optString("id")).put("lock", lock));
        }
    }

    // ---------- واجبات بدون موعد تسليم (تقويم مودل ما بيرجّعها) ----------

    // صفحة «كل الواجبات» بالمادة: [{id,name,url,s}] للي ما إلها موعد. s = نص حالة التسليم
    static JSONArray parseNoDue(String html, String base) {
        JSONArray out = new JSONArray();
        try {
            for (String row : html.split("<tr")) {
                Matcher a = Pattern.compile("(?s)<a[^>]*href=\"([^\"]*view\\.php\\?id=(\\d+)[^\"]*)\"[^>]*>(.*?)</a>").matcher(row);
                if (!a.find() || strip(a.group(3)).isEmpty() || a.group(1).contains("/mod/") && !a.group(1).contains("/mod/assign/")) continue;
                String sub;
                if (row.contains("data-mdl-overview-item")) {
                    // مودل 5: نفس الصفحة فيها كل أنواع الأنشطة
                    if (!a.group(1).contains("/mod/assign/")) continue;
                    String due = find(row, "data-mdl-overview-item=\"duedate\"\\s+data-mdl-overview-value=\"([^\"]*)\"");
                    if (due != null && !due.isEmpty()) continue;
                    sub = find(row, "data-mdl-overview-item=\"submissionstatus\"\\s+data-mdl-overview-value=\"([^\"]*)\"");
                } else {
                    Matcher td = Pattern.compile("(?s)<td[^>]*>(.*?)</td>").matcher(row.substring(a.end()));
                    if (!td.find() || !strip(td.group(1)).equals("-")) continue;
                    sub = td.find() ? strip(td.group(1)) : "";
                }
                out.put(new JSONObject().put("id", a.group(2)).put("name", strip(a.group(3))).put("url", base + "/mod/assign/view.php?id=" + a.group(2)).put("s", sub == null ? "" : sub));
            }
        } catch (org.json.JSONException ignored) { }
        return out;
    }

    // مادة الفصل الحالي: ما خلصت، ولو ما إلها تاريخ نهاية لازم تكون بلشت خلال آخر 8 شهور
    static boolean current(JSONObject c, long now) {
        long s = c.optLong("startdate"), e = c.optLong("enddate");
        return e > 0 ? e > now : s <= 0 || s > now - 240 * 86400L;
    }

    private String noDue(long now) throws IOException {
        JSONArray out = new JSONArray();
        IOException fail = null;
        try {
            JSONArray cs = new JSONObject(st.get("c_courses") == null ? fetch("courses") : st.get("c_courses")).optJSONArray("courses");
            JSONObject old = new JSONObject(st.get("asg_st") == null ? "{}" : st.get("asg_st")), nw = new JSONObject();
            for (int i = 0, n = 0; cs != null && i < cs.length() && n < 15; i++) {
                JSONObject c = cs.getJSONObject(i);
                if (!current(c, now)) continue;
                n++;
                try {
                    JSONArray a;
                    if (tok != null) a = apiNoDue(c.optString("id"));
                    else {
                        Res r = req("GET", base + "/mod/assign/index.php?id=" + enc(c.optString("id")), null, null);
                        ensureSession(r);
                        a = parseNoDue(r.body, base);
                    }
                    for (int k = 0; k < a.length(); k++) {
                        JSONObject x = a.getJSONObject(k);
                        String id = x.optString("id"), s = x.optString("s");
                        if (s.isEmpty()) continue;   // ما بيحتاج تسليم من الموقع
                        // نص الحالة حسب لغة الموقع، فبنفتح الواجب مرة وحدة بس كل ما تغيّرت حالته
                        String was = old.optString(id);
                        String v = was.endsWith("|" + s) ? was : (sent(x) ? "1" : "0") + "|" + s;
                        nw.put(id, v);
                        if (v.startsWith("1")) continue;
                        out.put(new JSONObject().put("id", "as" + id).put("name", x.optString("name")).put("url", x.optString("url")).put("timesort", 0)
                                .put("course", new JSONObject().put("id", c.optString("id")).put("fullname", strip(c.optString("fullname")))));
                    }
                } catch (Expired e) { throw e; } catch (IOException e) { fail = e; }
            }
            if (fail != null) throw fail;   // بتضل النسخة القديمة
            st.put("asg_st", nw.toString());
            return new JSONObject().put("events", out).toString();
        } catch (org.json.JSONException e) { throw new IOException("رد غير متوقع من الموقع"); }
    }

    private boolean sent(JSONObject x) throws IOException {
        if (x.has("sent")) return x.optBoolean("sent");
        Res r = req("GET", x.optString("url"), null, null);
        ensureSession(r);
        return r.body.contains("submissionstatussubmitted");
    }

    private JSONArray apiNoDue(String cid) throws IOException, org.json.JSONException {
        JSONArray out = new JSONArray();
        JSONArray cs = new JSONObject(ws("mod_assign_get_assignments", "{\"courseids\":[" + enc(cid) + "]}")).optJSONArray("courses");
        JSONArray as = cs == null || cs.length() == 0 ? null : cs.getJSONObject(0).optJSONArray("assignments");
        for (int i = 0; as != null && i < as.length(); i++) {
            JSONObject a = as.getJSONObject(i);
            if (a.optLong("duedate") > 0 || a.optInt("nosubmissions") == 1) continue;
            JSONObject la = new JSONObject(ws("mod_assign_get_submission_status", "{\"assignid\":" + a.optLong("id") + "}")).optJSONObject("lastattempt");
            JSONObject sb = la == null ? null : la.optJSONObject("submission");
            String s = sb == null ? "new" : sb.optString("status", "new");
            out.put(new JSONObject().put("id", a.optString("cmid")).put("name", strip(a.optString("name")))
                    .put("url", base + "/mod/assign/view.php?id=" + a.optString("cmid")).put("s", s).put("sent", s.equals("submitted")));
        }
        return out;
    }

    private String grades() throws IOException {
        Res r = req("GET", base + "/grade/report/overview/index.php", null, null);
        ensureSession(r);
        JSONArray out = new JSONArray();
        String t = find(r.body, "(<table[^>]*id=\"overview-grade\".*?</table>)");
        if (t == null) t = find(r.body, "(<table[^>]*generaltable.*?</table>)");
        if (t == null) return out.toString();
        for (String row : t.split("<tr")) {
            Matcher m = Pattern.compile("<td[^>]*>(.*?)</td>", Pattern.DOTALL).matcher(row);
            String c = null, g = null, href = null;
            int i = 0;
            while (m.find() && i < 2) {
                String txt = android.text.Html.fromHtml(m.group(1)).toString().trim();
                if (i == 0) { c = txt; href = find(m.group(1), "href=\"([^\"]+)\""); } else g = txt;
                i++;
            }
            if (c != null && g != null && !c.isEmpty()) {
                try { out.put(new JSONObject().put("c", c).put("g", g).put("u", href == null ? "" : href.replace("&amp;", "&"))); }
                catch (org.json.JSONException ignored) { }
            }
        }
        return out.toString();
    }
}
