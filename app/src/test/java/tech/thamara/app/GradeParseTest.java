package tech.thamara.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34)
public class GradeParseTest {
    @Test public void parsesUserReport() throws Exception {
        String h = "<table class=\"generaltable user-grade\"><thead><tr><th class=\"header column-itemname\">Grade item</th><th class=\"header column-grade\">Grade</th></tr></thead><tbody>"
                + "<tr class=\"category\"><th class=\"level1 column-itemname\"><span>Programming 1</span></th><td class=\"column-weight\">-</td><td class=\"column-grade\">88.5</td><td class=\"column-range\">0–100</td><td class=\"column-percentage\">88.50 %</td></tr>"
                + "<tr><th class=\"level2 column-itemname\"><a>Assignment 1</a></th><td class=\"column-weight\">10 %</td><td class=\"column-grade\">9.00</td><td class=\"column-range\">0–10</td><td class=\"column-percentage\">90.00 %</td></tr>"
                + "<tr><th class=\"level2 column-itemname\"><a>Final exam</a></th><td class=\"column-grade\">-</td><td class=\"column-range\">0–50</td><td class=\"column-percentage\">-</td></tr>"
                + "</tbody></table>";
        JSONArray a = new JSONArray(Moodle.parseGradeItems(h));
        assertEquals(3, a.length());
        assertEquals("Assignment 1", a.getJSONObject(1).getString("n"));
        assertEquals("9.00", a.getJSONObject(1).getString("g"));
        assertEquals("0–10", a.getJSONObject(1).getString("r"));
        assertTrue(a.getJSONObject(0).getBoolean("cat"));
        assertEquals("-", a.getJSONObject(2).getString("g"));
    }
}
