package tech.thamara.classroom;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

// سحب واجبات وإعلانات المواد من Google Classroom API (قراءة فقط)
final class Classroom {
    static final String BASE = "https://classroom.googleapis.com/v1/";
    // كلمات بتدل إنه امتحان أو اختبار (الكلاسروم ما فيه نوع «امتحان»)
    static final Pattern EXAM = Pattern.compile("امتحان|اختبار|كويز|midterm|\\b(final|exam|quiz|test)\\b", Pattern.CASE_INSENSITIVE);

    // موعد التسليم بثواني. dueTime بتوقيت UTC. لو ما في وقت: آخر اليوم بتوقيت الجهاز
    static long dueSec(JSONObject w) {
        JSONObject d = w.optJSONObject("dueDate");
        if (d == null || !d.has("year")) return 0;
        JSONObject t = w.optJSONObject("dueTime");
        Calendar c;
        if (t != null && (t.has("hours") || t.has("minutes"))) {
            c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            c.clear();
            c.set(d.optInt("year"), d.optInt("month") - 1, d.optInt("day"), t.optInt("hours"), t.optInt("minutes"), 0);
        } else {
            c = Calendar.getInstance();
            c.clear();
            c.set(d.optInt("year"), d.optInt("month") - 1, d.optInt("day"), 23, 59, 0);
        }
        return c.getTimeInMillis() / 1000;
    }

    // «2024-05-01T10:00:00.123Z» -> ثواني
    static long iso(String s) {
        try {
            String x = s.length() > 19 ? s.substring(0, 19) : s;
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(x).getTime() / 1000;
        } catch (Exception e) { return 0; }
    }

    static boolean isDone(String state) { return "TURNED_IN".equals(state) || "RETURNED".equals(state); }

    // واجب من عنصر courseWork + حالة تسليمي (ممكن تكون null)
    static Snap.Work work(Snap.Course c, JSONObject w, JSONObject sub) {
        Snap.Work x = new Snap.Work();
        x.id = w.optString("id");
        x.cid = c.id;
        x.course = c.name;
        x.title = w.optString("title", "(بدون عنوان)");
        x.desc = withFiles(w.optString("description", ""), w);
        x.link = w.optString("alternateLink", c.link);
        x.type = w.optString("workType");
        x.due = dueSec(w);
        x.exam = EXAM.matcher(x.title).find();
        if (w.has("maxPoints")) x.max = w.optDouble("maxPoints", -1);
        if (sub != null) {
            x.done = isDone(sub.optString("state"));
            if (sub.has("assignedGrade")) x.grade = sub.optDouble("assignedGrade", -1);
        }
        return x;
    }

    // أسماء المرفقات (ملف درايف، رابط، يوتيوب، فورم)
    static List<String> files(JSONObject m) {
        List<String> out = new ArrayList<>();
        JSONArray a = m.optJSONArray("materials");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            JSONObject d = o.optJSONObject("driveFile"), l = o.optJSONObject("link"),
                    y = o.optJSONObject("youtubeVideo"), f = o.optJSONObject("form");
            String t = "";
            if (d != null && d.optJSONObject("driveFile") != null) t = d.optJSONObject("driveFile").optString("title");
            else if (l != null) t = l.optString("title", l.optString("url"));
            else if (y != null) t = y.optString("title");
            else if (f != null) t = f.optString("title");
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    // النص (مختصر لو طويل) وتحته أسماء المرفقات
    static String withFiles(String text, JSONObject o) {
        text = text.trim();
        StringBuilder b = new StringBuilder(text.length() > 600 ? text.substring(0, 600) + "…" : text);
        for (String f : files(o)) b.append(b.length() == 0 ? "" : "\n").append("📎 ").append(f);
        return b.toString();
    }

    static Snap.Ann ann(Snap.Course c, JSONObject a) {
        String text = withFiles(a.optString("text", ""), a);   // منشور فيه ملف بس لازم يظهر برضه
        if (text.isEmpty()) return null;
        Snap.Ann x = new Snap.Ann();
        x.cid = c.id;
        x.course = c.name;
        x.text = text;
        x.link = a.optString("alternateLink", c.link);
        x.time = iso(a.optString("updateTime", a.optString("creationTime", "")));
        return x;
    }

    // نمشي على كل الصفحات (نوقف عند حد معقول)
    static List<JSONObject> list(String token, String url, String key) throws Exception {
        List<JSONObject> out = new ArrayList<>();
        String page = null;
        for (int i = 0; i < 6; i++) {
            String u = url + (url.contains("?") ? "&" : "?") + "pageSize=100" + (page == null ? "" : "&pageToken=" + Api.enc(page));
            JSONObject r = new JSONObject(Api.get(u, token));
            JSONArray a = r.optJSONArray(key);
            for (int j = 0; a != null && j < a.length(); j++) out.add(a.getJSONObject(j));
            page = r.optString("nextPageToken", "");
            if (page.isEmpty()) break;
        }
        return out;
    }

    // مادة تعليمية: العنوان + أسماء المرفقات (ملف درايف، رابط، يوتيوب، فورم)
    static Snap.Mat mat(Snap.Course c, JSONObject m) {
        Snap.Mat x = new Snap.Mat();
        x.cid = c.id;
        x.course = c.name;
        x.title = m.optString("title", "").trim();
        if (x.title.isEmpty()) return null;
        x.text = m.optString("description", "").trim();
        if (x.text.length() > 300) x.text = x.text.substring(0, 300) + "…";
        x.link = m.optString("alternateLink", c.link);
        x.time = iso(m.optString("updateTime", m.optString("creationTime", "")));
        x.files.addAll(files(m));
        return x;
    }

    static final class PerCourse {
        Snap.Course course;
        List<Snap.Work> work = new ArrayList<>();
        List<Snap.Ann> ann = new ArrayList<>();
        List<Snap.Mat> mat = new ArrayList<>();
        Exception error;
        boolean annFail, matFail;
    }

    static PerCourse fetchCourse(String token, Snap.Course c, long now, boolean mats) {
        PerCourse r = new PerCourse();
        r.course = c;
        try {
            List<JSONObject> cw = list(token, BASE + "courses/" + c.id + "/courseWork", "courseWork");
            HashMap<String, JSONObject> subs = new HashMap<>();
            for (JSONObject s : list(token, BASE + "courses/" + c.id + "/courseWork/-/studentSubmissions?userId=me", "studentSubmissions"))
                subs.put(s.optString("courseWorkId"), s);
            for (JSONObject w : cw) {
                Snap.Work x = work(c, w, subs.get(w.optString("id")));
                // المسلَّم القديم ما بيهمنا
                // المسلَّم القديم بدون علامة ما بيهمنا (اللي إلو علامة بنحتفظ فيه للعلامات)
                if (x.done && x.grade < 0 && (x.due == 0 || x.due < now - 30 * 86400L)) continue;
                r.work.add(x);
            }
        } catch (Exception e) {
            r.error = e;
            return r;
        }
        // الإعلانات ممكن تفشل لحالها (صلاحية) وما نخرّب باقي المادة
        try {
            List<JSONObject> an = list(token, BASE + "courses/" + c.id + "/announcements?orderBy=updateTime%20desc", "announcements");
            for (JSONObject a : an) {
                Snap.Ann x = ann(c, a);
                if (x != null && x.time > now - 45 * 86400L) r.ann.add(x);
            }
        } catch (Exception e) { r.annFail = true; }
        if (mats) {
            try {
                for (JSONObject m : list(token, BASE + "courses/" + c.id + "/courseWorkMaterials?orderBy=updateTime%20desc", "courseWorkMaterial")) {
                    Snap.Mat x = mat(c, m);
                    if (x != null && r.mat.size() < 25) r.mat.add(x);
                }
            } catch (Exception e) { r.matFail = true; }
        }
        return r;
    }

    // مادة فشل تحديثها: بنخلّي بياناتها القديمة بدل ما تختفي الواجبات وتذكيراتها
    static void keepOld(Snap s, Snap old, String cid, boolean work, boolean ann, boolean mat) {
        if (work) for (Snap.Work x : old.work) if (cid.equals(x.cid)) s.work.add(x);
        if (ann) for (Snap.Ann x : old.ann) if (cid.equals(x.cid)) s.ann.add(x);
        if (mat) for (Snap.Mat x : old.mat) if (cid.equals(x.cid)) s.mat.add(x);
    }

    // السحب الكامل. بيرمي استثناء لو الدخول نفسه فشل (401 أو المواد كلها فشلت)
    static Snap fetch(Store st) throws Exception {
        final String token = Auth.token(st);
        final boolean mats = st.get("granted", "").contains("courseworkmaterials");
        final long now = System.currentTimeMillis() / 1000;
        final Snap old = Snap.load(st);
        Snap s = new Snap();
        s.t = System.currentTimeMillis();
        s.email = st.get("email", "");
        for (JSONObject j : list(token, BASE + "courses?courseStates=ACTIVE&studentId=me", "courses")) {
            Snap.Course c = new Snap.Course();
            c.id = j.optString("id");
            c.name = j.optString("name", "مادة");
            c.section = j.optString("section", "");
            c.link = j.optString("alternateLink", "");
            s.courses.add(c);
        }
        ExecutorService ex = Executors.newFixedThreadPool(4);
        try {
            List<Future<PerCourse>> fs = new ArrayList<>();
            for (final Snap.Course c : s.courses) fs.add(ex.submit((Callable<PerCourse>) () -> fetchCourse(token, c, now, mats)));
            Exception first = null;
            for (Future<PerCourse> f : fs) {
                PerCourse r = f.get();
                if (r.error != null) {
                    s.failed.add(r.course.name);
                    if (first == null) first = r.error;
                    keepOld(s, old, r.course.id, true, true, true);
                    continue;
                }
                keepOld(s, old, r.course.id, false, r.annFail, r.matFail);
                s.work.addAll(r.work);
                s.ann.addAll(r.ann);
                s.mat.addAll(r.mat);
            }
            if (!s.courses.isEmpty() && s.failed.size() == s.courses.size() && first != null) throw first;
        } finally {
            ex.shutdown();
        }
        java.util.Collections.sort(s.ann, (a, b) -> Long.compare(b.time, a.time));
        java.util.Collections.sort(s.mat, (a, b) -> Long.compare(b.time, a.time));
        s.save(st);
        return s;
    }
}
