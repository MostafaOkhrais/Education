package tech.thamara.classroom;

import static org.junit.Assert.*;

import android.net.Uri;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.TimeZone;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClassroomTest {
    static Snap.Course course() {
        Snap.Course c = new Snap.Course();
        c.id = "7"; c.name = "قواعد البيانات"; c.link = "https://classroom.google.com/c/7";
        return c;
    }

    @Test public void dueWithTimeIsUtc() throws Exception {
        JSONObject w = new JSONObject("{\"dueDate\":{\"year\":2030,\"month\":5,\"day\":1},\"dueTime\":{\"hours\":21,\"minutes\":30}}");
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(Classroom.dueSec(w) * 1000);
        assertEquals(2030, c.get(Calendar.YEAR));
        assertEquals(Calendar.MAY, c.get(Calendar.MONTH));
        assertEquals(21, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, c.get(Calendar.MINUTE));
    }

    @Test public void dueWithoutTimeIsEndOfLocalDay() throws Exception {
        JSONObject w = new JSONObject("{\"dueDate\":{\"year\":2030,\"month\":5,\"day\":1}}");
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(Classroom.dueSec(w) * 1000);
        assertEquals(1, c.get(Calendar.DAY_OF_MONTH));
        assertEquals(23, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, Classroom.dueSec(new JSONObject("{}")));
    }

    @Test public void workStateAndExam() throws Exception {
        JSONObject w = new JSONObject("{\"id\":\"1\",\"title\":\"اختبار منتصف الفصل\",\"maxPoints\":30,\"alternateLink\":\"https://x/1\"}");
        Snap.Work a = Classroom.work(course(), w, new JSONObject("{\"state\":\"CREATED\"}"));
        assertFalse(a.done);
        assertTrue(a.exam);
        assertEquals(30, a.max, 0);
        assertEquals("https://x/1", a.link);
        Snap.Work b = Classroom.work(course(), new JSONObject("{\"id\":\"2\",\"title\":\"Lab report\"}"),
                new JSONObject("{\"state\":\"RETURNED\",\"assignedGrade\":18}"));
        assertTrue(b.done);
        assertFalse(b.exam);
        assertEquals(18, b.grade, 0);
        assertTrue(Classroom.work(course(), new JSONObject("{\"title\":\"Final exam\"}"), null).exam);
        assertFalse(Classroom.work(course(), new JSONObject("{\"title\":\"Example solutions\"}"), null).exam);
        assertFalse(Classroom.work(course(), new JSONObject("{\"title\":\"The latest notes\"}"), null).exam);
    }

    @Test public void announcementParsing() throws Exception {
        Snap.Ann a = Classroom.ann(course(), new JSONObject("{\"text\":\"  محاضرة بكرا أونلاين \",\"updateTime\":\"2030-01-02T10:00:00.123Z\"}"));
        assertEquals("محاضرة بكرا أونلاين", a.text);
        assertEquals(Classroom.iso("2030-01-02T10:00:00Z"), a.time);
        assertTrue(a.time > 0);
        assertNull(Classroom.ann(course(), new JSONObject("{\"text\":\"  \"}")));
    }

    static Mine mine() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        return new Mine(new Store(c, "1"));
    }

    static Snap.Work w(String t, long dueMs, boolean done, boolean exam) {
        Snap.Work x = new Snap.Work();
        x.id = t; x.cid = "7"; x.course = "قواعد البيانات"; x.title = t; x.due = dueMs / 1000; x.done = done; x.exam = exam;
        return x;
    }

    @Test public void digestGroups() {
        long now = System.currentTimeMillis(), h = 3600_000L, d = 86400_000L;
        long sod = Digest.startOfDay(now);
        Snap s = new Snap();
        s.work.add(w("late", now - 5 * h, false, false));
        s.work.add(w("today", sod + d - 1000, false, false));
        s.work.add(w("tomorrow", sod + d + h, false, false));
        s.work.add(w("week", sod + 4 * d, false, false));
        s.work.add(w("far", sod + 20 * d, false, false));
        s.work.add(w("none", 0, false, false));
        s.work.add(w("done", now - h, true, false));
        s.work.add(w("exam", sod + 3 * d, false, true));
        Digest g = Digest.of(s, mine(), now);
        if (now < sod + d - 1000) assertEquals("today", g.today.get(0).title);
        assertEquals("late", g.late.get(0).title);
        assertEquals(1, g.nodue.size());
        assertEquals(1, g.later.size());
        assertEquals(7, g.open());
        assertEquals(1, g.exams.size());
        String[] sum = Digest.summary(s, mine(), now);
        assertTrue(sum[0].contains("متأخر"));
        assertTrue(sum[1].contains("late"));
    }

    @Test public void nothingOpen() {
        Snap s = new Snap();
        s.work.add(w("x", 0, true, false));
        assertEquals(0, Digest.of(s, mine(), System.currentTimeMillis()).open());
        assertTrue(Digest.summary(s, mine(), 0)[0].contains("ما عندك"));
    }

    @Test public void snapRoundTrip() {
        Snap s = new Snap();
        s.t = 5; s.email = "a@b.edu";
        s.courses.add(course());
        s.work.add(w("x", 1000000, false, true));
        Snap.Ann a = new Snap.Ann(); a.cid = "7"; a.course = "c"; a.text = "t"; a.time = 9; s.ann.add(a);
        s.failed.add("مادة");
        Snap r = Snap.fromJson(s.toJson());
        assertEquals("a@b.edu", r.email);
        assertEquals(1, r.courses.size());
        assertTrue(r.work.get(0).exam);
        assertEquals(1000, r.work.get(0).due);
        assertEquals("t", r.ann.get(0).text);
        assertEquals("مادة", r.failed.get(0));
    }

    @Test public void pkceAndUrl() throws Exception {
        // مثال من RFC 7636
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Auth.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
        String u = Auth.authUrl("st", "ch", null);
        assertTrue(u.contains("code_challenge_method=S256"));
        assertTrue(u.contains("access_type=offline"));
        assertTrue(u.contains("classroom.courses.readonly"));
        assertTrue(Auth.SCOPES.contains("student-submissions.me.readonly"));
        assertFalse(Auth.SCOPES.contains(".coursework.me.readonly"));
        assertTrue(Auth.redirect().startsWith("com.googleusercontent.apps."));
        assertTrue(Auth.isRedirect(Uri.parse(Auth.redirect() + "?code=1")));
        assertFalse(Auth.isRedirect(Uri.parse("https://example.com/x")));
    }

    @Test public void emailFromIdToken() {
        String p = android.util.Base64.encodeToString("{\"email\":\"s@uni.edu.ps\"}".getBytes(), android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
        assertEquals("s@uni.edu.ps", Auth.emailOf("h." + p + ".s"));
        assertEquals("", Auth.emailOf("garbage"));
    }

    @Test public void errorMessages() {
        assertTrue(Api.human(Api.error(403, "{\"error\":{\"code\":403,\"message\":\"x\",\"status\":\"PERMISSION_DENIED\",\"errors\":[{\"reason\":\"accessNotConfigured\"}]}}")).contains("Classroom API"));
        assertTrue(Api.human(Api.error(400, "{\"error\":\"invalid_grant\",\"error_description\":\"Bad\"}")).contains("سجّل دخول"));
        assertTrue(Api.human(Api.error(403, "{\"error\":\"admin_policy_enforced\"}")).contains("الجامعة"));
        assertTrue(Api.human(new java.net.UnknownHostException()).contains("نت"));
    }

    @Test public void mineDoneAndSnooze() {
        Mine m = mine();
        Snap.Work x = w("x", System.currentTimeMillis() + 5 * 3600_000L, false, false);
        assertFalse(m.isDone(x));
        m.setDone(x, true);
        assertTrue(new Mine(m.s).isDone(x));
        assertTrue(new Mine(m.s).isMineDone(x));
        Snap s = new Snap();
        s.work.add(x);
        Digest d = Digest.of(s, new Mine(m.s), System.currentTimeMillis());
        assertEquals(0, d.open());
        assertEquals(1, d.mineDone.size());
        m.setDone(x, false);
        assertEquals(1, Digest.of(s, new Mine(m.s), System.currentTimeMillis()).open());
        assertTrue(Remind.times(x, new Mine(m.s)).size() == 2);
        m.setDone(x, true);
        assertTrue(Remind.times(x, new Mine(m.s)).isEmpty());
        // الإنجاز اللي من الكلاسروم نفسه ما بيتحسب «بإيدك»
        x.done = true;
        assertFalse(new Mine(m.s).isMineDone(x));
    }

    @Test public void reminderHits() {
        long now = System.currentTimeMillis(), H = 3600_000L;
        Snap s = new Snap();
        s.work.add(w("a", now + 25 * H, false, false));   // تذكير 24 ساعة بعد ساعة
        s.work.add(w("b", now + 4 * H, false, false));    // تذكير 3 ساعات بعد ساعة
        s.work.add(w("c", now + 80 * H, false, false));   // بعيد
        s.work.add(w("d", now + 4 * H, true, false));     // مسلَّم
        Mine m = mine();
        java.util.List<Remind.Hit> h = Remind.hits(s, m, now, now + 2 * H);
        assertEquals(2, h.size());
        assertTrue(h.get(0).at <= h.get(1).at);
        assertEquals(0, Remind.hits(s, m, now - 2 * H, now - H).size());
        // التأجيل بيضيف تذكير
        Snap.Work c = s.work.get(2);
        m.setSnooze(c, now + H / 2);
        assertEquals(3, Remind.hits(s, new Mine(m.s), now, now + 2 * H).size());
    }

    @Test public void gradesMath() {
        Snap s = new Snap();
        Snap.Work a = w("a", 1000, true, false); a.grade = 18; a.max = 20;
        Snap.Work b = w("b", 2000, true, false); b.grade = 7; b.max = 10;
        Snap.Work c = w("c", 3000, true, false); c.grade = 5; // بدون علامة عظمى
        s.work.add(a); s.work.add(b); s.work.add(c);
        assertEquals(2, Grades.graded(s, "7").size());
        assertEquals(25.0 / 30 * 100, Grades.percent(s, "7"), 0.001);
        assertEquals(-1, Grades.percent(s, "zzz"), 0);
        // 60% حالياً، النهائي 40%، بدي 70 => (70-36)/0.4 = 85
        assertEquals(85, Grades.neededOnFinal(60, 40, 70), 0.001);
        assertTrue(Double.isNaN(Grades.neededOnFinal(60, 0, 70)));
        assertEquals("85", Grades.n1(85.01));
        assertEquals("85.5", Grades.n1(85.5));
    }

    @Test public void weekAndDays() {
        long now = System.currentTimeMillis(), d = 86400_000L;
        long ws = Digest.weekStart(now);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ws);
        assertEquals(Calendar.SATURDAY, c.get(Calendar.DAY_OF_WEEK));
        assertTrue(ws <= now && now < ws + 8 * d);
        Snap s = new Snap();
        s.work.add(w("x", ws + 1 * d + 5 * 3600_000L, false, false));
        s.work.add(w("y", ws + 1 * d + 9 * 3600_000L, true, false));
        s.work.add(w("z", ws + 9 * d, false, false));
        int[] cnt = Digest.dayCounts(s, mine(), ws);
        assertEquals(1, cnt[1]);
        assertEquals(0, cnt[0]);
        int[] wp = Digest.weekProgress(s, mine(), ws + 2 * d);
        assertEquals(1, wp[0]);
        assertEquals(2, wp[1]);
        assertEquals(2, Digest.onDay(s, ws + d).size());
    }

    @Test public void accountsAndKeys() {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        String a = Store.create(ctx), b = Store.create(ctx);
        assertNotEquals(a, b);
        new Store(ctx, a).put("email", "a@x.edu");
        new Store(ctx, a).put("refresh", "p:1");
        new Store(ctx, b).put("email", "b@x.edu");
        new Store(ctx, b).put("refresh", "p:2");
        assertEquals(b, Store.activeId(ctx));
        assertEquals(a, Store.findByEmail(ctx, "A@X.edu"));
        assertEquals(2, Store.all(ctx).size());
        new Store(ctx, a).put("snap", "A");
        assertEquals("A", new Store(ctx, a).get("snap", null));
        assertNull(new Store(ctx, b).get("snap", null));
        new Store(ctx, "").put("theme", "dark");
        assertEquals("dark", new Store(ctx, a).get("theme", null));
        Store.removeAccount(ctx, b);
        assertEquals(1, Store.ids(ctx).size());
        assertEquals(a, Store.activeId(ctx));
        assertNull(new Store(ctx, b).get("email", null));
    }

    @Test public void materialParsing() throws Exception {
        Snap.Mat m = Classroom.mat(course(), new JSONObject("{\"title\":\"محاضرة 3\",\"alternateLink\":\"https://x\",\"updateTime\":\"2030-01-02T10:00:00Z\","
                + "\"materials\":[{\"driveFile\":{\"driveFile\":{\"title\":\"slides.pdf\"}}},{\"link\":{\"url\":\"https://a.b\",\"title\":\"مرجع\"}},{\"youtubeVideo\":{\"title\":\"شرح\"}}]}"));
        assertEquals("محاضرة 3", m.title);
        assertEquals(3, m.files.size());
        assertEquals("slides.pdf", m.files.get(0));
        assertNull(Classroom.mat(course(), new JSONObject("{\"title\":\"\"}")));
    }

    @Test public void grantedScopesWithGoogleMerging() {
        String c = "https://www.googleapis.com/auth/classroom.";
        String merged = "openid " + c + "courses.readonly " + c + "student-submissions.me.readonly " + c + "announcements.readonly";
        assertTrue(Auth.allGranted(merged));
        assertFalse(Auth.allGranted("openid " + c + "courses.readonly"));
    }

    @Test public void updateFile() {
        String j = "{\"versionCode\": 11, \"url\": \"https://thamara.tech/x.apk\"}";
        assertTrue(Upd.newer(j, 10) != null);
        assertTrue(Upd.newer(j, 11) == null);
        assertTrue(Upd.newer(j.replace("https://", "http://"), 10) == null);
        assertTrue(Upd.newer("", 10) == null);
    }

    @Test public void descriptionAndFileOnlyPosts() throws Exception {
        String f = "\"materials\":[{\"driveFile\":{\"driveFile\":{\"title\":\"محاضرة 3.pdf\"}}},{\"link\":{\"url\":\"https://x.y\"}}]";
        Snap.Work w = Classroom.work(course(), new JSONObject("{\"id\":\"1\",\"title\":\"t\",\"description\":\" حل السؤال \"," + f + "}"), null);
        assertEquals("حل السؤال\n📎 محاضرة 3.pdf\n📎 https://x.y", w.desc);
        assertEquals("", Classroom.work(course(), new JSONObject("{\"title\":\"t\"}"), null).desc);
        // منشور بدون نص بس فيه ملف
        assertTrue(Classroom.ann(course(), new JSONObject("{" + f + "}")).text.startsWith("📎 محاضرة 3.pdf"));
        Snap s = new Snap(); s.work.add(w);
        assertEquals(w.desc, Snap.fromJson(s.toJson()).work.get(0).desc);
    }

    @Test public void commentCopiesWordAndOpensPost() {
        android.app.Application app = org.robolectric.RuntimeEnvironment.getApplication();
        ShotsTest.seed(app);
        MainActivity a = ShotsTest.start();
        a.comment("https://classroom.google.com/c/1/p/2");
        assertEquals("تم", ((android.content.ClipboardManager) app.getSystemService("clipboard")).getPrimaryClip().getItemAt(0).getText().toString());
        assertEquals("https://classroom.google.com/c/1/p/2", org.robolectric.Shadows.shadowOf(a).getNextStartedActivity().getDataString());
        assertFalse(a.mine.commented.contains("https://classroom.google.com/c/1/p/2"));   // ما بنعلّمها قبل ما يأكد
        a.mine.setCommented("k", true);
        assertTrue(new Mine(a.store).commented.contains("k"));
    }

    @Test public void weakNetwork() throws Exception {
        assertEquals("النت ضعيف أو انقطع، جرّب بعد شوي.", Api.human(new java.io.IOException("unexpected end of stream on com.android.okhttp.Address@fc889648")));
        // سيرفر بيقطع أول 3 اتصالات وبعدين بيرد
        java.net.ServerSocket srv = new java.net.ServerSocket(0, 10, java.net.InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> {
            try {
                for (int i = 0; ; i++) try (java.net.Socket c = srv.accept()) {
                    c.getInputStream().read(new byte[4096]);
                    if (i >= 3) c.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok".getBytes());
                }
            } catch (Exception ignored) { }
        });
        t.setDaemon(true);
        t.start();
        assertEquals("ok", Api.get("http://127.0.0.1:" + srv.getLocalPort() + "/", null));
        srv.close();
    }

    @Test public void failedCourseKeepsOldData() {
        Snap old = new Snap(), s = new Snap();
        for (String c : new String[]{"c1", "c2"}) {
            Snap.Work w = new Snap.Work(); w.id = "1"; w.cid = c; old.work.add(w);
            Snap.Ann a = new Snap.Ann(); a.cid = c; old.ann.add(a);
        }
        Classroom.keepOld(s, old, "c1", true, true, true);
        Classroom.keepOld(s, old, "c2", false, true, false);
        assertEquals(1, s.work.size());
        assertEquals("c1", s.work.get(0).cid);
        assertEquals(2, s.ann.size());
    }
}
