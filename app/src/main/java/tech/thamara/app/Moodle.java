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

/** اتصال مباشر بموقع مودل الجامعة بدون أي خادم وسيط. */
final class Moodle {
    static final class Expired extends IOException { Expired() { super("انتهت الجلسة"); } }
    static final class BadLogin extends IOException { BadLogin(String m) { super(m); } }
    static final class Res { int code; String body = ""; String url; }

    final Store st;
    String base, sesskey;
    long uid;
    private final Map<String, String> jar = new LinkedHashMap<>();

    Moodle(Store st) {
        this.st = st;
        base = st.get("base");
        sesskey = st.get("sesskey");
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
        st.putLong("uid", uid);
        st.put("jar", cookieHeader());
    }

    /** طلب HTTP مع إعادة المحاولة عند ضعف النت. */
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
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) Thamara/1.0");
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

    /** يوضّح سبب الفشل بالعربي. */
    static String why(Exception e) {
        if (e instanceof BadLogin) return L.t(e.getMessage());
        if (e instanceof Expired) return L.t("انتهت الجلسة، سجّل دخولك من جديد");
        if (e instanceof UnknownHostException) return L.t("ما قدرت أوصل لموقع الجامعة. تأكد من النت ومن عنوان الموقع");
        if (e instanceof SocketTimeoutException) return L.t("النت ضعيف والموقع ما رد. جرّب بعد شوي");
        if (e instanceof SSLException) return L.t("شهادة الأمان لموقع الجامعة غير صالحة، فمنعت الاتصال حمايةً لبياناتك");
        return L.f("تعذّر الاتصال: {0}", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }

    /** تسجيل الدخول بحساب الجامعة العادي (بدون خدمة التطبيقات). */
    void login(String site, String user, String pass) throws IOException {
        base = site;
        jar.clear();
        Res p = req("GET", base + "/login/index.php", null, null);
        String tok = find(p.body, "name=\"logintoken\"\\s+value=\"([^\"]*)\"");
        String form = "username=" + enc(user) + "&password=" + enc(pass)
                + (tok != null ? "&logintoken=" + enc(tok) : "") + "&anchor=";
        Res r = req("POST", base + "/login/index.php", form, "application/x-www-form-urlencoded");
        pass = null;
        String sk = find(r.body, "\"sesskey\":\"(\\w+)\"");
        if (sk == null) sk = find(r.body, "logout\\.php\\?sesskey=(\\w+)");
        if (sk == null || r.body.contains("loginerrormessage")) {
            throw new BadLogin(r.body.contains("loginerrormessage") || r.body.contains("name=\"logintoken\"")
                    ? "اسم المستخدم أو كلمة المرور غير صحيحة" : "ما قدرت أتعرف على صفحة الجامعة. تأكد من العنوان");
        }
        sesskey = sk;
        String nm = find(r.body, "class=\"usertext[^\"]*\"[^>]*>([^<]+)<");
        if (nm != null) st.put("name", android.text.Html.fromHtml(nm).toString().trim());
        String id = find(r.body, "\"userId\":(\\d+)");
        if (id == null) id = find(r.body, "data-userid=\"(\\d+)\"");
        uid = id == null ? 0 : Long.parseLong(id);
        save();
    }

    String ajax(String fn, String args) throws IOException {
        Res r = req("POST", base + "/lib/ajax/service.php?sesskey=" + sesskey + "&info=" + fn,
                "[{\"index\":0,\"methodname\":\"" + fn + "\",\"args\":" + args + "}]", "application/json");
        String b = r.body.trim();
        if (!b.startsWith("[")) throw new Expired();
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

    /** يجلب نوع بيانات ويحفظ نسخة للعمل بدون نت. */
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
                out = grades();
                break;
            default:
                throw new IOException("نوع غير معروف");
        }
        st.put("c_" + key, out);
        st.putLong("t_" + key, System.currentTimeMillis());
        st.put("jar", cookieHeader());
        return out;
    }

    private String events(long now) throws IOException {
        String[] tries = {
            "{\"limitnum\":60,\"timesortfrom\":" + (now - 3600) + ",\"limittononsuspendedevents\":true}",
            "{\"timesortfrom\":" + (now - 3600) + ",\"limitnum\":50}",
            "{\"timesortfrom\":" + (now - 3600) + "}"};
        IOException last = null;
        for (String a : tries) {
            try {
                String d = ajax("core_calendar_get_action_events_by_timesort", a);
                if (d.startsWith("{")) return withOverdue(d, now);
            } catch (Expired e) { throw e; } catch (IOException e) { last = e; }
        }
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

    /** يضيف الواجبات الفائتة (آخر 45 يوم، غير المسلَّمة) إلى قائمة القادمة. فشلها غير قاتل. */
    private String withOverdue(String upcoming, long now) throws IOException {
        try {
            String[] tries = {
                "{\"timesortfrom\":" + (now - 45 * 86400L) + ",\"timesortto\":" + now + ",\"limitnum\":50,\"limittononsuspendedevents\":true}",
                "{\"timesortfrom\":" + (now - 45 * 86400L) + ",\"timesortto\":" + now + ",\"limitnum\":50}"};
            for (String a : tries) {
                try {
                    String d = ajax("core_calendar_get_action_events_by_timesort", a);
                    if (!d.startsWith("{")) continue;
                    JSONArray up = new JSONObject(upcoming).optJSONArray("events");
                    JSONArray od = new JSONObject(d).optJSONArray("events");
                    java.util.HashSet<String> seen = new java.util.HashSet<>();
                    java.util.ArrayList<JSONObject> all = new java.util.ArrayList<>();
                    for (JSONArray src : new JSONArray[]{up, od})
                        for (int i = 0; src != null && i < src.length(); i++) {
                            JSONObject e = src.getJSONObject(i);
                            if (seen.add(e.optString("id", e.optString("name") + e.optLong("timesort")))) all.add(e);
                        }
                    java.util.Collections.sort(all, (x, y) -> Long.compare(x.optLong("timesort"), y.optLong("timesort")));
                    JSONArray out = new JSONArray();
                    for (JSONObject e : all) out.put(e);
                    return new JSONObject().put("events", out).toString();
                } catch (Expired e) { throw e; } catch (IOException e) { /* جرّب التالي */ }
            }
        } catch (Expired e) { throw e; } catch (Exception e) { /* نكتفي بالقادمة */ }
        return upcoming;
    }

    /** درجات مادة بالتفصيل (كل واجب واختبار) من تقرير المستخدم. */
    String courseGrades(String id) throws IOException {
        Res r = req("GET", base + "/grade/report/user/index.php?id=" + enc(id), null, null);
        if (!r.body.contains("logout.php")) throw new Expired();
        String out = parseGradeItems(r.body);
        st.put("c_cg_" + id, out);
        st.putLong("t_cg_" + id, System.currentTimeMillis());
        return out;
    }

    private static String gcell(String row, String col) {
        Matcher m = Pattern.compile("<(?:td|th)[^>]*class=\"[^\"]*column-" + col + "[^\"]*\"[^>]*>(.*?)</(?:td|th)>", Pattern.DOTALL).matcher(row);
        return m.find() ? strip(m.group(1)) : null;
    }

    /** يحلّل جدول التقرير إلى [{n,g,r,p,cat}]. */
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

    /** محتوى مادة: أقسام وأنشطة (ملفات، واجبات، اختبارات...) من صفحة المادة نفسها. */
    String course(String id) throws IOException {
        Res r = req("GET", base + "/course/view.php?id=" + enc(id), null, null);
        if (!r.body.contains("logout.php")) throw new Expired();
        String out = parseCourse(r.body, base);
        st.put("c_course_" + id, out);
        st.putLong("t_course_" + id, System.currentTimeMillis());
        return out;
    }

    static String strip(String h) {
        String t = h.replaceAll("(?s)<span class=\"accesshide[^\"]*\">.*?</span>", "")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#039;", "'").replace("&#39;", "'").replace("&nbsp;", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    /** يحلّل صفحة المادة (موودل 3.x و4.x) إلى {sections:[{name,items:[{type,name,url}]}]}. */
    static String parseCourse(String html, String base) {
        JSONArray secs = new JSONArray();
        try {
            Matcher m = Pattern.compile("<li[^>]*\\bid=\"section-(\\d+)\"[^>]*>").matcher(html);
            java.util.ArrayList<int[]> pos = new java.util.ArrayList<>();
            java.util.ArrayList<String> tags = new java.util.ArrayList<>();
            while (m.find()) { pos.add(new int[]{m.start(), m.end()}); tags.add(m.group()); }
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
                JSONArray items = new JSONArray();
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                Matcher a = Pattern.compile("(?s)<a[^>]*href=\"([^\"]*/mod/(\\w+)/view\\.php\\?id=\\d+[^\"]*)\"[^>]*>(.*?)</a>").matcher(chunk);
                while (a.find()) {
                    String url = a.group(1).replace("&amp;", "&");
                    String nm = strip(a.group(3));
                    if (nm.isEmpty() || seen.contains(url)) continue;
                    seen.add(url);
                    items.put(new JSONObject().put("type", a.group(2)).put("name", nm).put("url", url));
                }
                if (items.length() > 0) secs.put(new JSONObject().put("name", name).put("items", items));
            }
            return new JSONObject().put("sections", secs).toString();
        } catch (Exception e) { return "{\"sections\":[]}"; }
    }

    private String grades() throws IOException {
        Res r = req("GET", base + "/grade/report/overview/index.php", null, null);
        if (!r.body.contains("logout.php")) throw new Expired();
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
