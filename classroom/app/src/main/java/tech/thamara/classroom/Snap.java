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
        long due;          // ثواني (0 = بدون موعد)
        boolean done;      // مسلَّم (أو مرجَّع)
        boolean exam;      // شكله امتحان/اختبار
        double max = -1, grade = -1;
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
                    .put("l", x.link).put("ty", x.type).put("d", x.due).put("done", x.done).put("ex", x.exam).put("m", x.max).put("g", x.grade));
            o.put("work", w);
            JSONArray a = new JSONArray();
            for (Ann x : ann) a.put(new JSONObject().put("cid", x.cid).put("c", x.course).put("x", x.text).put("l", x.link).put("t", x.time));
            o.put("ann", a);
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
                x.exam = j.optBoolean("ex"); x.max = j.optDouble("m", -1); x.grade = j.optDouble("g", -1);
                r.work.add(x);
            }
            JSONArray a = o.optJSONArray("ann");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Ann x = new Ann();
                x.cid = j.optString("cid"); x.course = j.optString("c"); x.text = j.optString("x"); x.link = j.optString("l"); x.time = j.optLong("t");
                r.ann.add(x);
            }
            JSONArray f = o.optJSONArray("failed");
            for (int i = 0; f != null && i < f.length(); i++) r.failed.add(f.getString(i));
        } catch (Exception ignored) { }
        return r;
    }

    static Snap load(android.content.Context c) { return fromJson(new Store(c).get("snap", null)); }

    void save(android.content.Context c) { new Store(c).put("snap", toJson()); }
}
