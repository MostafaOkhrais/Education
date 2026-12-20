package tech.thamara.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LoginUtilTest {
    @Test public void arabicDigitsAndInvisibleCharsAreCleaned() {
        assertEquals("120201234", Moodle.cleanUser("١٢٠٢٠١٢٣٤"));
        assertEquals("120201234", Moodle.cleanUser(" 120201234\u200F \u00A0"));
        assertEquals("ahmed.k", Moodle.cleanUser("ahmed.k"));
        assertEquals("1234", Moodle.cleanUser("\u06F1\u06F2\u06F3\u06F4"));
    }
}
