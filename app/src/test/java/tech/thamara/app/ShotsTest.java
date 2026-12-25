package tech.thamara.app;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

// بيرسم الشاشات صور PNG عشان نراجع التصميم (بيانات تجريبية)
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-w360dp-h780dp-xxhdpi")
public class ShotsTest {
    static final File OUT = new File(System.getProperty("shots.dir", "build/shots"));

    static void seed(Context c) {
        Store st = new Store(c);
        long now = System.currentTimeMillis() / 1000;
        st.put("base", "https://moodle.iugaza.edu.ps");
        st.put("sesskey", "abc");
        st.put("name", "محمد أحمد الخطيب");
        st.putLong("uid", 5);
        String[] names = {"مبادئ البرمجة 1", "الجبر الخطي", "قواعد البيانات", "الفيزياء العامة", "اللغة الإنجليزية 2", "ثقافة إسلامية"};
        int[] prog = {72, 40, 88, 15, 60, 95};
        StringBuilder cs = new StringBuilder("{\"courses\":[");
        for (int i = 0; i < names.length; i++)
            cs.append(i > 0 ? "," : "").append("{\"id\":").append(i + 1).append(",\"fullname\":\"").append(names[i])
                    .append("\",\"shortname\":\"CS").append(100 + i).append("\",\"progress\":").append(prog[i]).append(",\"viewurl\":\"https://moodle.iugaza.edu.ps/course/view.php?id=").append(i + 1).append("\"}");
        st.put("c_courses", cs.append("]}").toString());
        long[] due = {now + 3 * 3600 + 20 * 60, now + 20 * 3600, now + 30 * 3600, now + 4 * 86400, now + 9 * 86400, now - 3600, now - 3 * 86400, now - 8 * 86400};
        String[] en = {"واجب الوحدة الثالثة", "اختبار قصير: المصفوفات", "تسليم مشروع قاعدة البيانات", "اختبار منتصف الفصل", "تقرير المختبر", "نشاط المناقشة", "واجب الوحدة الثانية", "تقرير المختبر الأول"};
        StringBuilder ev = new StringBuilder("{\"events\":[");
        for (int i = 0; i < en.length; i++)
            ev.append(i > 0 ? "," : "").append("{\"name\":\"").append(en[i]).append("\",\"timesort\":").append(due[i])
                    .append(",\"course\":{\"fullname\":\"").append(names[i % names.length]).append("\"},\"url\":\"https://moodle.iugaza.edu.ps/mod/assign/view.php?id=").append(i).append("\"}");
        st.put("c_events", ev.append("]}").toString());
        st.put("c_notifs", "{\"notifications\":[{\"id\":3,\"subject\":\"أضاف المدرّس ملفاً جديداً في الجبر الخطي\",\"read\":false,\"timecreated\":" + (now - 1800) + "},{\"id\":2,\"subject\":\"تم تصحيح واجبك في قواعد البيانات\",\"read\":false,\"timecreated\":" + (now - 86400) + "},{\"id\":1,\"subject\":\"رسالة جديدة من د. سامي\",\"read\":true,\"timecreated\":" + (now - 200000) + "}]}");
        st.put("c_grades", "[{\"c\":\"مبادئ البرمجة 1\",\"g\":\"88.5\",\"u\":\"\"},{\"c\":\"الجبر الخطي\",\"g\":\"72\",\"u\":\"\"},{\"c\":\"قواعد البيانات\",\"g\":\"91\",\"u\":\"\"},{\"c\":\"الفيزياء العامة\",\"g\":\"54\",\"u\":\"\"},{\"c\":\"اللغة الإنجليزية 2\",\"g\":\"-\",\"u\":\"\"}]");
        st.put("exams", "[{\"n\":\"الجبر الخطي - النهائي\",\"t\":" + (System.currentTimeMillis() + 9 * 86400_000L + 5 * 3600_000L) + "},{\"n\":\"قواعد البيانات - النصفي\",\"t\":" + (System.currentTimeMillis() + 2 * 86400_000L) + "}]");
        st.put("note_1", "مراجعة: الحلقات والمصفوفات قبل الاختبار القصير.");
        for (String k : new String[]{"events", "notifs", "courses", "grades"}) st.putLong("t_" + k, System.currentTimeMillis() + 3600_000L);
    }

    static void shot(Activity a, String name) throws Exception {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
        View v = a.getWindow().getDecorView();
        int w = v.getWidth() > 0 ? v.getWidth() : 1080, h = v.getHeight() > 0 ? v.getHeight() : 2340;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        OUT.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(OUT, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void login() throws Exception {
        new Store(org.robolectric.RuntimeEnvironment.getApplication()).put("lastSite", "https://moodle.najah.edu");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "00_login");
    }

    @Test public void tabs() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        a.st.put("c_asg", "{\"events\":[{\"id\":\"as9\",\"name\":\"تقرير المشروع\",\"timesort\":0,\"url\":\"https://moodle.iugaza.edu.ps/mod/assign/view.php?id=9\",\"course\":{\"fullname\":\"هندسة البرمجيات\"}}]}");
        a.tab = 2; a.buildNav(); a.render(false); a.scroll.scrollTo(0, 99999); shot(a, "03c_tasks_nodate"); a.scroll.scrollTo(0, 0);
        a.taskView = 1; a.tab = 2; a.buildNav(); a.render(false); shot(a, "03b_tasks_late"); a.taskView = 0; a.tab = 0;
        String[] n = {"01_today", "02_courses", "03_tasks", "04_grades", "05_more"};
        for (int i = 0; i < 5; i++) { a.tab = i; a.buildNav(); a.render(false); shot(a, n[i]); }
    }

    @Test public void tools() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        for (String t : new String[]{"gpa", "countdown", "notes", "search", "about"}) {
            ToolActivity a = Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", t)).setup().get();
            if (t.equals("gpa")) {
                LinearLayoutHelper.fillGpa(a);
            }
            if (t.equals("search")) LinearLayoutHelper.search(a);
            shot(a, "10_" + t);
        }
    }

    static void prefs(String theme, String lang) {
        Store st = new Store(org.robolectric.RuntimeEnvironment.getApplication());
        st.put("theme", theme);
        st.put("lang", lang);
    }

    @Test public void darkTabs() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        prefs("dark", "ar");
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        String[] n = {"20_dark_today", "21_dark_courses", "22_dark_tasks", "23_dark_grades", "24_dark_more"};
        for (int i = 0; i < 5; i++) { a.tab = i; a.buildNav(); a.render(false); shot(a, n[i]); }
        ToolActivity g = Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "gpa")).setup().get();
        LinearLayoutHelper.fillGpa(g);
        shot(g, "25_dark_gpa");
    }

    @Test public void english() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        prefs("light", "en");
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        String[] n = {"30_en_today", "31_en_courses", "32_en_tasks", "33_en_grades", "34_en_more"};
        for (int i = 0; i < 5; i++) { a.tab = i; a.buildNav(); a.render(false); shot(a, n[i]); }
        a.tab = 4; a.buildNav(); a.render(false); a.scroll.scrollTo(0, 99999); shot(a, "36_en_more_bottom");
        for (String t : new String[]{"predict", "privacy", "countdown"}) {
            ToolActivity x = Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", t)).setup().get();
            shot(x, "35_en_" + t);
        }
    }

    @Test public void courseAndPredict() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        seed(c);
        Store st = new Store(c);
        st.put("c_course_1", "{\"sections\":[{\"name\":\"عام\",\"items\":[{\"type\":\"forum\",\"name\":\"الإعلانات\",\"url\":\"https://moodle.iugaza.edu.ps/mod/forum/view.php?id=1\"}]},"
                + "{\"name\":\"الوحدة الأولى\",\"items\":[{\"type\":\"label\",\"name\":\"محاضرات الأسبوع الأول. اقرأوا الفصل الأول قبل اللقاء\",\"url\":\"https://moodle.iugaza.edu.ps/course/view.php?id=1\"},{\"type\":\"video\",\"name\":\"شرح المحاضرة الأولى\",\"url\":\"https://youtu.be/x\"},{\"type\":\"quiz\",\"name\":\"كويز 1\",\"url\":\"https://moodle.iugaza.edu.ps/course/view.php?id=1\",\"lock\":true},{\"type\":\"resource\",\"name\":\"المحاضرة الأولى - مقدمة\",\"url\":\"https://moodle.iugaza.edu.ps/mod/resource/view.php?id=2\"},"
                + "{\"type\":\"assign\",\"name\":\"الواجب الأول\",\"url\":\"https://moodle.iugaza.edu.ps/mod/assign/view.php?id=3\"},"
                + "{\"type\":\"quiz\",\"name\":\"اختبار قصير 1\",\"url\":\"https://moodle.iugaza.edu.ps/mod/quiz/view.php?id=4\"}]}]}");
        ToolActivity a = Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "course").putExtra("course", "1").putExtra("name", "مبادئ البرمجة 1")).setup().get();
        shot(a, "40_course");
        ToolActivity p = Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "predict")).setup().get();
        p.pe.setText("38"); p.pg.setText("3.2"); p.pcr.setText("60"); p.pnc.setText("15"); p.ptg.setText("3.5");
        shot(p, "41_predict");
        st.put("c_cg_1", "[{\"n\":\"مبادئ البرمجة 1\",\"g\":\"88.5\",\"r\":\"0–100\",\"p\":\"88.50 %\",\"cat\":true},{\"n\":\"الواجب الأول\",\"g\":\"9\",\"r\":\"0–10\",\"p\":\"90.00 %\"},{\"n\":\"اختبار قصير 1\",\"g\":\"13\",\"r\":\"0–20\",\"p\":\"65.00 %\"},{\"n\":\"الامتحان النهائي\",\"g\":\"-\",\"r\":\"0–50\",\"p\":\"\"}]");
        shot(Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "cgrades").putExtra("course", "1").putExtra("name", "مبادئ البرمجة 1")).setup().get(), "42_cgrades");
        // حسابات متعددة + مهمة منجزة
        st.register();
        st.ap().edit().putString("list", "[{\"id\":\"https://moodle.iugaza.edu.ps|5\",\"label\":\"أحمد خليل\",\"base\":\"https://moodle.iugaza.edu.ps\"},{\"id\":\"https://moodle.unrwa.org/moodle|9\",\"label\":\"أحمد خليل\",\"base\":\"https://moodle.unrwa.org/moodle\"},{\"id\":\"https://moodle.najah.edu|3\",\"label\":\"أحمد\",\"base\":\"https://moodle.najah.edu\"}]").commit();
        st.put("acct", "https://moodle.iugaza.edu.ps|5");
        MainActivity.skipNetwork = true;
        MainActivity mm = Robolectric.buildActivity(MainActivity.class).setup().get();
        mm.tab = 4; mm.buildNav(); mm.render(false); shot(mm, "43_more_accounts");
        mm.scroll.scrollTo(0, 1500); shot(mm, "43b_accounts"); mm.scroll.scrollTo(0, 99999); shot(mm, "44_more_bottom");
        st.setDone("x", true);
        org.json.JSONObject first = new org.json.JSONObject(st.get("c_events")).getJSONArray("events").getJSONObject(0);
        st.setDone(Store.evKey(first), true);
        mm.taskView = 2; mm.tab = 2; mm.buildNav(); mm.render(false); shot(mm, "45_tasks_done");
        // ودجت
        Widget.refresh(c);
    }

    @Test public void calendarAndAnnouncements() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        seed(c);
        Store st = new Store(c);
        st.put("c_ann", "[{\"cid\":\"1\",\"c\":\"مبادئ البرمجة 1\",\"id\":30,\"t\":\"تأجيل محاضرة الأحد إلى الثلاثاء\",\"u\":\"https://moodle.iugaza.edu.ps/mod/forum/discuss.php?d=30\"},"
                + "{\"cid\":\"3\",\"c\":\"قواعد البيانات\",\"id\":22,\"t\":\"موعد الاختبار النصفي والمواضيع المطلوبة\",\"u\":\"\"}]");
        long now = System.currentTimeMillis() / 1000;
        // يوم مزدحم: 3 تسليمات بنفس اليوم
        String raw = st.get("c_events");
        org.json.JSONObject o = new org.json.JSONObject(raw);
        for (int i = 0; i < 3; i++) o.getJSONArray("events").put(new org.json.JSONObject().put("name", "تسليم إضافي " + i).put("timesort", now + 86400L * 2 + i * 600L).put("url", "").put("id", 900 + i));
        st.put("c_events", o.toString());
        shot(Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "calendar")).setup().get(), "50_calendar");
        shot(Robolectric.buildActivity(ToolActivity.class, new Intent().putExtra("tool", "ann")).setup().get(), "51_ann");
        Widget.refresh(c);
        GradesWidget.refresh(c);
        NextWidget.refresh(c);
    }

    // بيانات تجريبية للحاسبة والبحث
    static final class LinearLayoutHelper {
        static void fillGpa(ToolActivity a) {
            double[][] v = {{3, 88}, {3, 72}, {4, 91}};
            for (int i = 0; i < v.length; i++) {
                android.widget.LinearLayout r = (android.widget.LinearLayout) a.rows.getChildAt(i);
                ((android.widget.EditText) r.getChildAt(1)).setText(String.valueOf((int) v[i][0]));
                ((android.widget.EditText) r.getChildAt(2)).setText(String.valueOf((int) v[i][1]));
            }
            a.prevGpa.setText("82.5");
            a.prevCr.setText("60");
        }
        static void search(ToolActivity a) {
            a.run("قواعد", (android.widget.LinearLayout) ((android.widget.LinearLayout) ((android.widget.ScrollView) a.root.getChildAt(1)).getChildAt(0)).getChildAt(1));
        }
    }
}
