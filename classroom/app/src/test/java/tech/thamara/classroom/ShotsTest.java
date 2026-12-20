package tech.thamara.classroom;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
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

// بيرسم الشاشات PNG عشان نراجع التصميم (بيانات تجريبية)
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-w360dp-h780dp-xxhdpi")
public class ShotsTest {
    static final File OUT = new File(System.getProperty("shots.dir", "build/shots"));

    static Snap.Work w(String c, String t, long dueMs, boolean exam) {
        Snap.Work x = new Snap.Work();
        x.id = t; x.cid = c; x.course = c; x.title = t; x.due = dueMs / 1000; x.exam = exam; x.link = "https://classroom.google.com";
        return x;
    }

    static void seed(Context ctx) {
        Store st = new Store(ctx);
        st.put("refresh", "p:x");
        st.put("email", "mohammed.k@students.uni.edu.ps");
        long now = System.currentTimeMillis(), h = 3600_000L, d = 86400_000L, sod = Digest.startOfDay(now);
        Snap s = new Snap();
        s.t = now - 10 * 60_000L;
        s.email = "mohammed.k@students.uni.edu.ps";
        String[] names = {"قواعد البيانات", "الجبر الخطي", "مبادئ البرمجة 1", "اللغة الإنجليزية 2"};
        for (int i = 0; i < names.length; i++) {
            Snap.Course c = new Snap.Course();
            c.id = names[i]; c.name = names[i]; c.section = i == 0 ? "شعبة 2 · الفصل الأول" : ""; c.link = "https://classroom.google.com";
            s.courses.add(c);
        }
        s.work.add(w(names[0], "تسليم مشروع قاعدة البيانات", now - 20 * h, false));
        s.work.add(w(names[2], "واجب الوحدة الثالثة", now + 3 * h, false));
        s.work.add(w(names[1], "اختبار قصير: المصفوفات", sod + d + 2 * h, true));
        s.work.add(w(names[3], "Reading response 4", sod + d + 8 * h, false));
        s.work.add(w(names[0], "تقرير المختبر", sod + 4 * d, false));
        s.work.add(w(names[1], "اختبار منتصف الفصل", sod + 9 * d, true));
        s.work.add(w(names[3], "مشروع نهاية الفصل", 0, false));
        Snap.Ann a = new Snap.Ann(); a.cid = names[0]; a.course = names[0]; a.time = now / 1000 - 3600; a.link = "x";
        a.text = "المحاضرة القادمة أونلاين الساعة 10 صباحاً، رابط الاجتماع بالمنشور المثبّت. الرجاء مراجعة الفصل الرابع قبل اللقاء.";
        s.ann.add(a);
        Snap.Ann b = new Snap.Ann(); b.cid = names[1]; b.course = names[1]; b.time = now / 1000 - 3 * 86400; b.link = "x";
        b.text = "تم تأجيل الاختبار القصير ليوم الأحد.";
        s.ann.add(b);
        s.save(ctx);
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
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "00_login");
    }

    @Test public void tabs() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        MainActivity.skipNetwork = true;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "01_today");
        for (int i = 1; i < 4; i++) { a.tab = i; a.buildNav(); a.render(); shot(a, "0" + (i + 1) + "_tab" + i); }
    }
}
