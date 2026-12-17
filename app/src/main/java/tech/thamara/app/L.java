package tech.thamara.app;

import android.content.Context;

import java.util.HashMap;
import java.util.Locale;

/** اللغة: عربي (افتراضي) أو إنجليزي. النصوص مكتوبة بالعربي في الكود وتُترجم من القاموس En. */
final class L {
    static boolean rtl = true;
    static String lang = "ar";
    private static HashMap<String, String> map;

    static void init(Context c) {
        String p = c.getApplicationContext().getSharedPreferences("thamara", Context.MODE_PRIVATE).getString("lang", "auto");
        if (p.equals("auto")) p = Locale.getDefault().getLanguage().equals("ar") ? "ar" : "en";
        lang = p;
        rtl = p.equals("ar");
    }

    static int dir() { return rtl ? android.view.View.LAYOUT_DIRECTION_RTL : android.view.View.LAYOUT_DIRECTION_LTR; }

    static Locale locale() {
        return rtl ? new Locale.Builder().setLanguage("ar").setUnicodeLocaleKeyword("nu", "latn").build() : Locale.ENGLISH;
    }

    /** يترجم نصاً عربياً حرفياً إذا كانت اللغة إنجليزية؛ وإلا يرجعه كما هو. */
    static String t(String ar) {
        if (rtl || ar == null) return ar;
        if (map == null) {
            map = new HashMap<>();
            for (String[] p : En.PAIRS) map.put(p[0], p[1]);
        }
        String e = map.get(ar);
        return e == null ? ar : e;
    }

    /** قالب فيه {0} {1}: يترجم القالب ثم يعوّض القيم. */
    static String f(String ar, Object... a) {
        String s = t(ar);
        for (int i = 0; i < a.length; i++) s = s.replace("{" + i + "}", String.valueOf(a[i]));
        return s;
    }

    /** تفضيل المستخدم المحفوظ: auto | ar | en. */
    static String pref(Context c) { return c.getSharedPreferences("thamara", Context.MODE_PRIVATE).getString("lang", "auto"); }
}
