package tech.thamara.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UnisTest {
    static final String[][] B = {{"أ", "https://moodle.a.edu"}, {"ب", "https://moodle.b.edu"}};

    @Test public void builtinOnlyWhenNoRemote() {
        assertEquals(2, Unis.merge(B, null, true).size());
        assertEquals(2, Unis.merge(B, "not json", true).size());
    }

    @Test public void remoteAddsRenamesAndHides() {
        String j = "{\"universities\":[{\"name_ar\":\"جديدة\",\"name_en\":\"New\",\"url\":\"moodle.c.edu\"},"
                + "{\"name_ar\":\"أ معدّل\",\"url\":\"https://moodle.a.edu\"},{\"url\":\"https://moodle.b.edu\",\"hide\":true}]}";
        List<String[]> ar = Unis.merge(B, j, true);
        assertEquals(2, ar.size());
        assertEquals("أ معدّل", ar.get(0)[0]);
        assertEquals("جديدة", ar.get(1)[0]);
        assertEquals("https://moodle.c.edu", ar.get(1)[1]);
        assertEquals("New", Unis.merge(B, j, false).get(1)[0]);
        for (String[] u : ar) assertFalse(u[1].contains("b.edu"));
        assertTrue(ar.get(0)[1].startsWith("https://"));
    }

    @Test public void gazaCityFirst() {
        String[][] b = {{"خارج", "https://moodle.najah.edu"}, {"غزة", "https://moodle.iugaza.edu.ps"}, {"جديدة", "https://moodle.x.edu"}};
        List<String[]> l = Unis.merge(b, "{\"universities\":[{\"name_ar\":\"جديدة غزة\",\"url\":\"https://moodle.x.edu\",\"city\":\"gaza\"}]}", true);
        assertEquals("https://moodle.iugaza.edu.ps", l.get(0)[1]);
        assertEquals("https://moodle.x.edu", l.get(1)[1]);
        assertEquals("https://moodle.najah.edu", l.get(2)[1]);
    }
}
