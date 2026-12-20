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

    static Snap.Ann ann(Snap.Course c, JSONObject a) {
        String text = a.optString("text", "").trim();
        if (text.isEmpty()) return null;
        Snap.Ann x = new Snap.Ann();
        x.cid = c.id;
        x.course = c.name;
        x.text = text.length() > 600 ? text.substring(0, 600) + "…" : text;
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

    static final class PerCourse {
        Snap.Course course;
        List<Snap.Work> work = new ArrayList<>();
        List<Snap.Ann> ann = new ArrayList<>();
        Exception error;
    }

    static PerCourse fetchCourse(String token, Snap.Course c, long now) {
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
                if (x.done && x.due > 0 && x.due < now - 30 * 86400L) continue;
                if (x.done && x.due == 0) continue;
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
        } catch (Exception ignored) { }
        return r;
    }

    // السحب الكامل. بيرمي استثناء لو الدخول نفسه فشل (401 أو المواد كلها فشلت)
    static Snap fetch(android.content.Context ctx) throws Exception {
        final String token = Auth.token(ctx);
        final long now = System.currentTimeMillis() / 1000;
        Snap s = new Snap();
        s.t = System.currentTimeMillis();
        s.email = new Store(ctx).get("email", "");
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
            for (final Snap.Course c : s.courses) fs.add(ex.submit((Callable<PerCourse>) () -> fetchCourse(token, c, now)));
            Exception first = null;
            for (Future<PerCourse> f : fs) {
                PerCourse r = f.get();
                if (r.error != null) { s.failed.add(r.course.name); if (first == null) first = r.error; continue; }
                s.work.addAll(r.work);
                s.ann.addAll(r.ann);
            }
            if (!s.courses.isEmpty() && s.failed.size() == s.courses.size() && first != null) throw first;
        } finally {
            ex.shutdown();
        }
        java.util.Collections.sort(s.ann, (a, b) -> Long.compare(b.time, a.time));
        s.save(ctx);
        return s;
    }
}
