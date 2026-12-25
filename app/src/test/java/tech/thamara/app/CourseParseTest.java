package tech.thamara.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CourseParseTest {
    static final String M4 = "<ul class=\"topics\">"
            + "<li id=\"section-0\" class=\"section course-section main clearfix\" data-sectionid=\"1\" data-sectionname=\"General\">"
            + "<div class=\"content\"><ul><li class=\"activity forum modtype_forum\" id=\"module-5\">"
            + "<a href=\"https://m.uni.edu/mod/forum/view.php?id=5\"><img src=\"x.png\"></a>"
            + "<div class=\"activityname\"><a href=\"https://m.uni.edu/mod/forum/view.php?id=5\" class=\"aalink stretched-link\">"
            + "<span class=\"instancename\">Announcements <span class=\"accesshide \"> Forum</span></span></a></div></li></ul></div></li>"
            + "<li id=\"section-1\" class=\"section course-section main clearfix\" data-sectionname=\"الوحدة الأولى\">"
            + "<ul><li class=\"activity resource\"><a class=\"aalink\" href=\"https://m.uni.edu/mod/resource/view.php?id=11\">"
            + "<span class=\"instancename\">المحاضرة 1 &amp; ملاحظات<span class=\"accesshide \"> File</span></span></a></li>"
            + "<li class=\"activity assign\"><a class=\"aalink\" href=\"https://m.uni.edu/mod/assign/view.php?id=12&amp;x=1\">"
            + "<span class=\"instancename\">Homework 1<span class=\"accesshide \"> Assignment</span></span></a></li></ul></li></ul>";
    static final String M3 = "<li id=\"section-2\" class=\"section main clearfix\" role=\"region\" aria-label=\"Week 2\">"
            + "<h3 class=\"sectionname\"><span>Week 2</span></h3>"
            + "<li class=\"activity quiz\"><a class=\"\" href=\"https://m.uni.edu/mod/quiz/view.php?id=30\"><span class=\"instancename\">Quiz A</span></a></li></li>";

    @Test
    public void parsesMoodle4() throws Exception {
        JSONArray s = new JSONObject(Moodle.parseCourse(M4, "https://m.uni.edu")).getJSONArray("sections");
        assertEquals(2, s.length());
        assertEquals("General", s.getJSONObject(0).getString("name"));
        assertEquals("Announcements", s.getJSONObject(0).getJSONArray("items").getJSONObject(0).getString("name"));
        JSONArray it = s.getJSONObject(1).getJSONArray("items");
        assertEquals(2, it.length());
        assertEquals("المحاضرة 1 & ملاحظات", it.getJSONObject(0).getString("name"));
        assertEquals("resource", it.getJSONObject(0).getString("type"));
        assertTrue(it.getJSONObject(1).getString("url").endsWith("id=12&x=1"));
    }

    @Test
    public void parsesMoodle3() throws Exception {
        JSONArray s = new JSONObject(Moodle.parseCourse(M3, "https://m.uni.edu")).getJSONArray("sections");
        assertEquals(1, s.length());
        assertEquals("Week 2", s.getJSONObject(0).getString("name"));
        assertEquals("quiz", s.getJSONObject(0).getJSONArray("items").getJSONObject(0).getString("type"));
    }

    static String act(int id, String mod, String inner) { return "<li class=\"activity " + mod + " modtype_" + mod + " \" id=\"module-" + id + "\">" + inner + "</li>"; }
    static String link(int id, String mod, String n) { return "<a href=\"https://m.uni.edu/mod/" + mod + "/view.php?id=" + id + "\"><span class=\"instancename\">" + n + "</span></a>"; }

    // محاضرات مكتوبة كنص وروابط بالصفحة، ونشاط مقفل
    @Test public void readsTextLinksAndLocked() throws Exception {
        String h = "<li id=\"section-1\" class=\"section main\" aria-label=\"أسبوع 1\"><div class=\"summary\"><p>مقدمة</p></div><ul>"
                + act(1, "label", "<div class=\"contentwithoutlink \"><div><p>المحاضرة الأولى</p><a href=\"https://youtu.be/abc\">شرح</a>"
                    + "<a href=\"https://m.uni.edu/pluginfile.php/9/a%20b.pdf\"></a><a href=\"https://evil.com/pluginfile.php/x.pdf\">برّا</a>"
                    + "<iframe src=\"https://www.youtube.com/embed/ABCDEFGHIJK?x=1\"></iframe></div></div><a href=\"https://out.com\">مش من النص</a>")
                + act(2, "assign", "<div class=\"dimmed\"><span class=\"instancename\">واجب مقفل</span></div><div class=\"availabilityinfo\">x</div>")
                + act(3, "page", link(3, "page", "صفحة")) + "</ul></li>";
        JSONArray it = new JSONObject(Moodle.parseCourse(h, "https://m.uni.edu")).getJSONArray("sections").getJSONObject(0).getJSONArray("items");
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < it.length(); i++) s.append(it.getJSONObject(i).getString("type")).append(it.getJSONObject(i).optBoolean("lock") ? "!" : "").append(' ');
        assertEquals("label label video file url video assign! page ", s.toString());
        assertEquals("a b.pdf", it.getJSONObject(3).getString("name"));
        assertEquals("https://www.youtube.com/watch?v=ABCDEFGHIJK", it.getJSONObject(5).getString("url"));
    }

    // واجبات بدون موعد: مودل القديم (جدول عادي) ومودل 5
    @Test public void findsAssignmentsWithoutDueDate() throws Exception {
        String old = "<table class=\"generaltable\"><tr><th>x</th></tr>"
                + "<tr><td class=\"cell c0\">1</td><td class=\"cell c1\"><a href=\"https://m.uni.edu/mod/assign/view.php?id=7\">بدون</a></td><td class=\"cell c2\">-</td><td class=\"cell c3\">لا يوجد</td><td>-</td></tr>"
                + "<tr><td class=\"cell c0\"></td><td class=\"cell c1\"><a href=\"view.php?id=8\">إله موعد</a></td><td class=\"cell c2\">الأحد 3 يناير</td><td>لا يوجد</td><td>-</td></tr></table>";
        JSONArray a = Moodle.parseNoDue(old, "https://m.uni.edu");
        assertEquals(1, a.length());
        assertEquals("7", a.getJSONObject(0).getString("id"));
        assertEquals("لا يوجد", a.getJSONObject(0).getString("s"));
        String r = "<tr data-mdl-overview-cmid=\"9\"><td data-mdl-overview-item=\"name\"\n data-mdl-overview-value=\"N\"><a href=\"https://m.uni.edu/mod/assign/view.php?id=9\">N</a></td>"
                + "<td data-mdl-overview-item=\"duedate\"\n data-mdl-overview-value=\"%s\">d</td><td data-mdl-overview-item=\"submissionstatus\"\n data-mdl-overview-value=\"No submission\">s</td></tr>";
        assertEquals(1, Moodle.parseNoDue(r.replace("%s", ""), "https://m.uni.edu").length());
        assertEquals(0, Moodle.parseNoDue(r.replace("%s", "1700000000"), "https://m.uni.edu").length());
    }

    @Test public void stateFillsWhatPageHides() throws Exception {
        java.util.TreeMap<Integer, JSONObject> m = Moodle.parseSecs(M4, "https://m.uni.edu", "P");
        Moodle.mergeState(m, "{\"section\":[{\"number\":4,\"title\":\"رابع\"}],\"cm\":[{\"id\":\"11\",\"module\":\"resource\",\"name\":\"x\",\"url\":\"u\",\"sectionnumber\":1},"
                + "{\"id\":\"50\",\"module\":\"quiz\",\"name\":\"كويز\",\"url\":\"https://m.uni.edu/mod/quiz/view.php?id=50\",\"uservisible\":true,\"sectionnumber\":4},"
                + "{\"id\":\"51\",\"module\":\"label\",\"name\":\"t\",\"sectionnumber\":4}]}", "P");
        assertEquals(2, m.get(1).getJSONArray("items").length());
        assertEquals("رابع", m.get(4).getString("name"));
        assertEquals(1, m.get(4).getJSONArray("items").length());
    }
}
