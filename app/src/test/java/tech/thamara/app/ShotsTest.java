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

/** يرسم الشاشات إلى صور PNG للمراجعة البصرية للتصميم (بيانات تجريبية وهمية). */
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
        long[] due = {now + 3 * 3600 + 20 * 60, now + 20 * 3600, now + 30 * 3600, now + 4 * 86400, now + 9 * 86400, now - 3600};
        String[] en = {"واجب الوحدة الثالثة", "اختبار قصير: المصفوفات", "تسليم مشروع قاعدة البيانات", "اختبار منتصف الفصل", "تقرير المختبر", "نشاط المناقشة"};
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
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "00_login");
    }

    @Test public void tabs() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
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

    /** مساعد لتعبئة بيانات تجريبية في الحاسبة والبحث. */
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
