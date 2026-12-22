package tech.thamara.classroom;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// نسخة من بيانات الكلاسروم بنخزنها على الجهاز عشان تظهر بدون نت
final class Snap {
    static final class Course {
        String id, name, section, link;
    }

    static final class Work {
        String id, cid, course, title, link, type;
        String desc = "";  // وصف التكليف + أسماء المرفقات
        long due;          // ثواني (0 = بدون موعد)
        boolean done;      // مسلَّم (أو مرجَّع)
        boolean exam;      // شكله امتحان/اختبار
        double max = -1, grade = -1;
        String key() { return cid + "/" + id; }
    }

    // مادة تعليمية (ملف أو رابط) نشرها المدرّس
    static final class Mat {
        String cid, course, title, text, link;
        long time;
        final List<String> files = new ArrayList<>();
    }

    static final class Ann {
        String cid, course, text, link;
        long time;         // ثواني
    }

    long t;
    String email = "";
    final List<Course> courses = new ArrayList<>();
    final List<Work> work = new ArrayList<>();
    final List<Ann> ann = new ArrayList<>();
    final List<Mat> mat = new ArrayList<>();
    // أسماء مواد ما قدرنا نسحبها (مثلاً رفض صلاحية)
    final List<String> failed = new ArrayList<>();

    String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("t", t);
            o.put("email", email);
            JSONArray c = new JSONArray();
            for (Course x : courses) c.put(new JSONObject().put("id", x.id).put("n", x.name).put("s", x.section).put("l", x.link));
            o.put("courses", c);
            JSONArray w = new JSONArray();
            for (Work x : work) w.put(new JSONObject().put("id", x.id).put("cid", x.cid).put("c", x.course).put("n", x.title)
                    .put("x", x.desc).put("l", x.link).put("ty", x.type).put("d", x.due).put("done", x.done).put("ex", x.exam).put("m", x.max).put("g", x.grade));
            o.put("work", w);
            JSONArray a = new JSONArray();
            for (Ann x : ann) a.put(new JSONObject().put("cid", x.cid).put("c", x.course).put("x", x.text).put("l", x.link).put("t", x.time));
            o.put("ann", a);
            JSONArray m = new JSONArray();
            for (Mat x : mat) {
                JSONArray fs = new JSONArray();
                for (String f : x.files) fs.put(f);
                m.put(new JSONObject().put("cid", x.cid).put("c", x.course).put("n", x.title).put("x", x.text).put("l", x.link).put("t", x.time).put("f", fs));
            }
            o.put("mat", m);
            JSONArray f = new JSONArray();
            for (String x : failed) f.put(x);
            o.put("failed", f);
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    static Snap fromJson(String s) {
        Snap r = new Snap();
        if (s == null) return r;
        try {
            JSONObject o = new JSONObject(s);
            r.t = o.optLong("t");
            r.email = o.optString("email");
            JSONArray c = o.optJSONArray("courses");
            for (int i = 0; c != null && i < c.length(); i++) {
                JSONObject j = c.getJSONObject(i);
                Course x = new Course();
                x.id = j.optString("id"); x.name = j.optString("n"); x.section = j.optString("s"); x.link = j.optString("l");
                r.courses.add(x);
            }
            JSONArray w = o.optJSONArray("work");
            for (int i = 0; w != null && i < w.length(); i++) {
                JSONObject j = w.getJSONObject(i);
                Work x = new Work();
                x.id = j.optString("id"); x.cid = j.optString("cid"); x.course = j.optString("c"); x.title = j.optString("n");
                x.link = j.optString("l"); x.type = j.optString("ty"); x.due = j.optLong("d"); x.done = j.optBoolean("done");
                x.exam = j.optBoolean("ex"); x.desc = j.optString("x"); x.max = j.optDouble("m", -1); x.grade = j.optDouble("g", -1);
                r.work.add(x);
            }
            JSONArray a = o.optJSONArray("ann");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Ann x = new Ann();
                x.cid = j.optString("cid"); x.course = j.optString("c"); x.text = j.optString("x"); x.link = j.optString("l"); x.time = j.optLong("t");
                r.ann.add(x);
            }
            JSONArray m = o.optJSONArray("mat");
            for (int i = 0; m != null && i < m.length(); i++) {
                JSONObject j = m.getJSONObject(i);
                Mat x = new Mat();
                x.cid = j.optString("cid"); x.course = j.optString("c"); x.title = j.optString("n"); x.text = j.optString("x");
                x.link = j.optString("l"); x.time = j.optLong("t");
                JSONArray fs = j.optJSONArray("f");
                for (int k = 0; fs != null && k < fs.length(); k++) x.files.add(fs.getString(k));
                r.mat.add(x);
            }
            JSONArray f = o.optJSONArray("failed");
            for (int i = 0; f != null && i < f.length(); i++) r.failed.add(f.getString(i));
        } catch (Exception ignored) { }
        return r;
    }

    static Snap load(Store s) { return fromJson(s.get("snap", null)); }

    void save(Store s) { s.put("snap", toJson()); }

    // ترتيب المادة بالقائمة (بنعطيها لون حسب ترتيبها)
    int index(String cid) {
        for (int i = 0; i < courses.size(); i++) if (courses.get(i).id.equals(cid)) return i;
        return 0;
    }

    Course course(String cid) {
        for (Course c : courses) if (c.id.equals(cid)) return c;
        return null;
    }
}
