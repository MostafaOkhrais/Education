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
        Digest g = Digest.of(s, now);
        if (now < sod + d - 1000) assertEquals("today", g.today.get(0).title);
        assertEquals("late", g.late.get(0).title);
        assertEquals(1, g.nodue.size());
        assertEquals(1, g.later.size());
        assertEquals(7, g.open());
        assertEquals(1, g.exams.size());
        String[] sum = Digest.summary(s, now);
        assertTrue(sum[0].contains("متأخر"));
        assertTrue(sum[1].contains("late"));
    }

    @Test public void nothingOpen() {
        Snap s = new Snap();
        s.work.add(w("x", 0, true, false));
        assertEquals(0, Digest.of(s, System.currentTimeMillis()).open());
        assertTrue(Digest.summary(s, 0)[0].contains("ما عندك"));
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
        String u = Auth.authUrl("st", "ch");
        assertTrue(u.contains("code_challenge_method=S256"));
        assertTrue(u.contains("access_type=offline"));
        assertTrue(u.contains("classroom.courses.readonly"));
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
}
