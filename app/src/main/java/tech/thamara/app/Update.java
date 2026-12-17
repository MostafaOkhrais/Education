package tech.thamara.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** فحص تحديث التطبيق من موقعنا. لا يُرسل أي بيانات عن المستخدم، فقط يقرأ ملفاً عاماً صغيراً. */
final class Update {
    static final String URL = "https://thamara.tech/app/version.json";

    static int current(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }

    /** يفحص (مرة كل 12 ساعة كحد أقصى) ويحفظ النتيجة. يُستدعى من خيط خلفي. */
    static void check(Context c, boolean force) {
        Store st = new Store(c);
        if (!force && System.currentTimeMillis() - st.getLong("upd_t") < 12 * 3600_000L) return;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(URL).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setRequestProperty("User-Agent", "app");
            if (h.getResponseCode() != 200) return;
            InputStream in = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0 && o.size() < 20000) o.write(b, 0, n);
            JSONObject j = new JSONObject(o.toString("UTF-8"));
            st.putLong("upd_t", System.currentTimeMillis());
            st.put("upd", j.optInt("versionCode") > current(c) && j.optString("url").startsWith("https://") ? j.toString() : null);
        } catch (Exception ignored) { }
    }

    /** معلومات تحديث متوفر أو null. */
    static JSONObject available(Context c) {
        try {
            String s = new Store(c).get("upd");
            if (s == null) return null;
            JSONObject j = new JSONObject(s);
            return j.optInt("versionCode") > current(c) ? j : null;
        } catch (Exception e) { return null; }
    }
}
