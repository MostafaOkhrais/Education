package tech.thamara.classroom;

import android.content.Context;
import android.view.View;

import java.util.HashMap;
import java.util.Locale;

// اللغة: عربي (الأساس) أو إنجليزي. النصوص بالعربي وبنترجمها من En (نفس طريقة جامعتي)
final class L {
    static boolean rtl = true;
    private static HashMap<String, String> map;

    static void init(Context c) {
        String p = pref(c);
        if (p.equals("auto")) p = Locale.getDefault().getLanguage().equals("ar") ? "ar" : "en";
        rtl = p.equals("ar");
    }

    // المحفوظ: auto | ar | en
    static String pref(Context c) { return new Store(c, "").get("lang", "auto"); }

    static int dir() { return rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }

    static Locale locale() {
        return rtl ? new Locale.Builder().setLanguage("ar").setUnicodeLocaleKeyword("nu", "latn").build() : Locale.ENGLISH;
    }

    static String t(String ar) {
        if (rtl || ar == null) return ar;
        if (map == null) {
            map = new HashMap<>();
            for (String[] p : En.PAIRS) map.put(p[0], p[1]);
        }
        String e = map.get(ar);
        return e == null ? ar : e;
    }

    // قالب فيه {0} {1}: بنترجمه وبعدين بنحط القيم
    static String f(String ar, Object... a) {
        String s = t(ar);
        for (int i = 0; i < a.length; i++) s = s.replace("{" + i + "}", String.valueOf(a[i]));
        return s;
    }
}
