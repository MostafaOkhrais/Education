package tech.thamara.classroom;

import android.content.Context;
import android.view.View;

import java.util.Locale;

// عربي بس بالنسخة هاي. أبقيناه بنفس شكل جامعتي عشان الدمج لاحقاً يكون سهل
final class L {
    static final boolean rtl = true;

    static void init(Context c) { }

    static int dir() { return View.LAYOUT_DIRECTION_RTL; }

    static Locale locale() { return new Locale.Builder().setLanguage("ar").setUnicodeLocaleKeyword("nu", "latn").build(); }

    static String t(String ar) { return ar; }

    static String f(String ar, Object... a) {
        String s = ar;
        for (int i = 0; i < a.length; i++) s = s.replace("{" + i + "}", String.valueOf(a[i]));
        return s;
    }
}
