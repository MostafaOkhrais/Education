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

    static boolean EN = false;
    static String T(String ar, String en) { return EN ? en : ar; }

    static Snap.Work w(Snap s, int ci, String t, long dueMs, boolean exam, double g, double max, boolean done) {
        Snap.Work x = new Snap.Work();
        Snap.Course c = s.courses.get(ci);
        x.id = t; x.cid = c.id; x.course = c.name; x.title = t; x.due = dueMs / 1000; x.exam = exam; x.link = "https://classroom.google.com";
        x.grade = g; x.max = max; x.done = done;
        return x;
    }

    static void seed(Context ctx) {
        Store.create(ctx);
        Store st = new Store(ctx);
        st.put("refresh", "p:x");
        st.put("email", "mohammed.k@students.uni.edu.ps");
        long now = System.currentTimeMillis(), h = 3600_000L, d = 86400_000L, sod = Digest.startOfDay(now);
        Snap s = new Snap();
        s.t = now - 10 * 60_000L;
        s.email = "mohammed.k@students.uni.edu.ps";
        String[] names = EN ? new String[]{"Databases", "Linear Algebra", "Programming 1", "English 2"} : new String[]{"قواعد البيانات", "الجبر الخطي", "مبادئ البرمجة 1", "اللغة الإنجليزية 2"};
        for (int i = 0; i < names.length; i++) {
            Snap.Course c = new Snap.Course();
            c.id = "c" + i; c.name = names[i]; c.section = i == 0 ? T("شعبة 2 · الفصل الأول", "Section 2 · Fall") : ""; c.link = "https://classroom.google.com";
            s.courses.add(c);
        }
        s.work.add(w(s, 0, T("تسليم مشروع قاعدة البيانات", "Database project"), now - 20 * h, false, -1, -1, false));
        s.work.add(w(s, 2, T("واجب الوحدة الثالثة", "Unit 3 homework"), now + 3 * h, false, -1, -1, false));
        s.work.add(w(s, 1, T("اختبار قصير: المصفوفات", "Quiz: Matrices"), sod + d + 2 * h, true, -1, -1, false));
        s.work.add(w(s, 3, "Reading response 4", sod + d + 8 * h, false, -1, -1, false));
        s.work.add(w(s, 0, T("تقرير المختبر", "Lab report"), sod + 4 * d, false, -1, -1, false));
        s.work.add(w(s, 1, T("اختبار منتصف الفصل", "Midterm exam"), sod + 9 * d, true, -1, -1, false));
        s.work.add(w(s, 3, T("مشروع نهاية الفصل", "Final project"), 0, false, -1, -1, false));
        s.work.add(w(s, 0, T("واجب 1: نمذجة ER", "HW 1: ER modeling"), now - 6 * d, false, 18, 20, true));
        s.work.add(w(s, 0, T("واجب 2: التطبيع", "HW 2: Normalization"), now - 3 * d, false, 14, 20, true));
        s.work.add(w(s, 2, T("واجب الوحدة الأولى", "Unit 1 homework"), now - 2 * d, false, 9, 10, true));
        s.work.add(w(s, 1, T("واجب المصفوفات", "Matrices homework"), sod + 5 * h, false, -1, -1, true));
        Snap.Ann a = new Snap.Ann(); a.cid = "c0"; a.course = names[0]; a.time = now / 1000 - 3600; a.link = "x1";
        a.text = T("المحاضرة القادمة أونلاين الساعة 10 صباحاً، رابط الاجتماع بالمنشور المثبّت. الرجاء مراجعة الفصل الرابع قبل اللقاء.", "Next lecture is online at 10 AM, the meeting link is in the pinned post. Please review chapter 4 before we meet.");
        s.ann.add(a);
        Snap.Ann b = new Snap.Ann(); b.cid = "c1"; b.course = names[1]; b.time = now / 1000 - 3 * 86400; b.link = "x2";
        b.text = T("تم تأجيل الاختبار القصير ليوم الأحد.", "The quiz has been postponed to Sunday.");
        s.ann.add(b);
        Snap.Mat m = new Snap.Mat(); m.cid = "c0"; m.course = names[0]; m.title = T("محاضرة 5: التطبيع", "Lecture 5: Normalization"); m.time = now / 1000 - 86400; m.link = "x3";
        m.files.add("lecture5.pdf"); m.files.add(T("تمارين إضافية", "Extra exercises"));
        s.mat.add(m);
        s.work.get(1).desc = T("حل الأسئلة من 1 إلى 5 صفحة 42، وارفع الحل ملف PDF واحد. الواجب فردي.\n📎 الوحدة الثالثة.pdf", "Solve questions 1 to 5 on page 42 and upload one PDF. Individual work.\n📎 unit3.pdf");
        s.save(st);
        new Mine(st).setCommented("x2", true);
        new Mine(st).setDone(s.work.get(4), true);   // «خلصتها» بإيدي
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

    static MainActivity start() {
        MainActivity.skipNetwork = true;
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    static void go(MainActivity a, int tab) { a.tab = tab; a.buildNav(); a.render(); }

    @Test public void login() throws Exception {
        MainActivity a = start();
        shot(a, "00_login");
        a.error = "لازم توافق على كل الصلاحيات (قراءة فقط) عشان التطبيق يشتغل."; a.build(); shot(a, "00b_login_error");
        a.error = null; a.global().put("lang", "en"); Ui.theme(a); a.build(); shot(a, "00c_login_en");
    }

    @Test public void screens() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        MainActivity a = start();
        shot(a, "01_today");
        a.selDay = Digest.weekStart(System.currentTimeMillis()) + 86400_000L; a.render(); shot(a, "01b_day"); a.selDay = 0;
        a.searchOpen = true; a.query = "اختبار"; a.render(); shot(a, "01c_search"); a.searchOpen = false; a.query = "";
        a.filter = "c0"; a.render(); shot(a, "01d_filter"); a.filter = "all";
        a.filter = "c2"; a.render(); shot(a, "01e_desc"); a.scroll.scrollTo(0, 1900); shot(a, "01e_desc"); a.scroll.scrollTo(0, 0); a.filter = "all";
        Cards.sheet(a, a.snap.work.get(1));
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        View sv = org.robolectric.shadows.ShadowDialog.getLatestDialog().getWindow().getDecorView();
        Bitmap sb = Bitmap.createBitmap(1080, 1900, Bitmap.Config.ARGB_8888);
        sv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1900, View.MeasureSpec.AT_MOST));
        sv.layout(0, 0, 1080, sv.getMeasuredHeight()); sv.draw(new Canvas(sb));
        try (FileOutputStream o = new FileOutputStream(new File(OUT, "01f_sheet.png"))) { sb.compress(Bitmap.CompressFormat.PNG, 100, o); }
        org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();
        go(a, 1); shot(a, "02_calendar");
        go(a, 2); shot(a, "03_courses");
        a.courseId = "c0"; a.render(); shot(a, "03b_course");
        a.courseId = null;
        go(a, 3); shot(a, "04_news");
        go(a, 4); shot(a, "05_more");
    }

    @Test public void darkAndEnglish() throws Exception {
        seed(org.robolectric.RuntimeEnvironment.getApplication());
        new Store(org.robolectric.RuntimeEnvironment.getApplication(), "").put("theme", "dark");
        MainActivity a = start();
        shot(a, "10_dark_today");
        go(a, 2); a.courseId = "c0"; a.render(); shot(a, "11_dark_course");
    }

    // بالإنجليزي: ما لازم يضل أي نص عربي من واجهة التطبيق (بيانات المستخدم بس بتضل)
    @Test public void englishHasNoArabic() throws Exception {
        EN = true;
        try {
            seed(org.robolectric.RuntimeEnvironment.getApplication());
            new Store(org.robolectric.RuntimeEnvironment.getApplication(), "").put("lang", "en");
            MainActivity a = start();
            java.util.TreeSet<String> bad = new java.util.TreeSet<>();
            scan(a, bad);
            a.selDay = Digest.weekStart(System.currentTimeMillis()) + 86400_000L; a.render(); scan(a, bad); a.selDay = 0;
            a.filter = "exam"; a.render(); scan(a, bad); a.filter = "all";
            a.searchOpen = true; a.render(); scan(a, bad); a.searchOpen = false;
            for (int t = 1; t < 5; t++) { go(a, t); scan(a, bad); }
            go(a, 2); a.courseId = "c0"; a.render(); scan(a, bad);
            a.expanded.add("c0/" + a.snap.ann.get(0).time); go(a, 3); scan(a, bad);
            shot(a, "20_english");
            org.junit.Assert.assertTrue("Arabic left in English UI: " + bad, bad.isEmpty());
        } finally { EN = false; }
    }

    static void scan(Activity a, java.util.Set<String> bad) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        walk(a.getWindow().getDecorView(), bad);
    }

    static void walk(View v, java.util.Set<String> bad) {
        if (v instanceof android.widget.TextView) {
            String t = String.valueOf(((android.widget.TextView) v).getText());
            if (t.matches("(?s).*[\\u0600-\\u06FF].*") && !t.equals("العربية") && !t.equals("Comment “تم”")) bad.add(t);
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), bad);
        }
    }
}
