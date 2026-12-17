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
}
