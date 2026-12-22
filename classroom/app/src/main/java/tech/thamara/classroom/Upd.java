package tech.thamara.classroom;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// التطبيق بيتوزع من موقعنا، فبنفحص التحديث من ملف صغير. ما بنبعت أي بيانات
final class Upd {
    static final String URL = "https://thamara.tech/classroom/version.json";

    static int current(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }

    // مرة كل 3 ساعات بالكتير، ولازم من thread بالخلفية. بترجّع true لو تغير شي
    static boolean check(Context c) {
        Store st = new Store(c, "");
        long last = 0;
        try { last = Long.parseLong(st.get("upd_t", "0")); } catch (Exception ignored) { }
        if (System.currentTimeMillis() - last < 3 * 3600_000L) return false;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(URL).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            if (h.getResponseCode() != 200) return false;
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[4096];
                int n;
                while ((n = in.read(b)) > 0 && o.size() < 20000) o.write(b, 0, n);
            }
            String s = o.toString("UTF-8");
            st.put("upd_t", String.valueOf(System.currentTimeMillis()));
            st.put("upd", newer(s, current(c)) == null ? "" : s);
            return true;
        } catch (Exception e) { return false; }
    }

    // معلومات النسخة لو أحدث من الحالية ورابطها https، غير هيك null
    static JSONObject newer(String json, int current) {
        try {
            JSONObject j = new JSONObject(json);
            return j.optInt("versionCode") > current && j.optString("url").startsWith("https://") ? j : null;
        } catch (Exception e) { return null; }
    }

    static JSONObject available(Context c) {
        return newer(new Store(c, "").get("upd", ""), current(c));
    }
}
