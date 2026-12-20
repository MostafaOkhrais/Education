package tech.thamara.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// بنفحص التحديث من موقعنا. ما بنبعت أي بيانات، بس بنقرا ملف صغير
final class Update {
    static final String URL = "https://thamara.tech/app/version.json";

    static int current(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }

    // بنفحص كل 12 ساعة مرة بالكتير، لازم من thread بالخلفية
    // بترجّع false لو ما قدرنا نوصل للملف
    static boolean check(Context c, boolean force) {
        Store st = new Store(c);
        if (!force && System.currentTimeMillis() - st.getLong("upd_t") < 3 * 3600_000L) return true;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(URL).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setRequestProperty("User-Agent", "app");
            if (h.getResponseCode() != 200) return false;
            InputStream in = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0 && o.size() < 20000) o.write(b, 0, n);
            JSONObject j = new JSONObject(o.toString("UTF-8"));
            st.putLong("upd_t", System.currentTimeMillis());
            boolean newer = j.optInt("versionCode") > current(c) && j.optString("url").startsWith("https://");
            st.put("upd", newer ? j.toString() : null);
            // إشعار مرة وحدة لكل نسخة جديدة
            if (newer && st.getLong("upd_n") != j.optInt("versionCode")) {
                st.putLong("upd_n", j.optInt("versionCode"));
                L.init(c);
                String nt = j.optString(L.rtl ? "notes_ar" : "notes_en");
                Reminders.notify(c, 97, L.f("تحديث جديد متوفر · {0}", j.optString("versionName")), nt.isEmpty() ? L.t("افتح التطبيق ونزّل النسخة الجديدة") : nt);
            }
            Unis.refresh(c, false);
            return true;
        } catch (Exception e) { return false; }
    }

    // تحديث إجباري: لو النسخة الحالية أقل من الحد الأدنى اللي بنحطه بالملف
    static boolean mandatory(Context c) {
        JSONObject j = available(c);
        return j != null && current(c) < j.optInt("minVersionCode", 0);
    }

    // بننزّل الـ APK بمدير التنزيلات، ولما يخلص الإشعار بيفتح التثبيت. لو فشل بنفتح الرابط بالمتصفح
    static void download(Context c, JSONObject u) {
        String url = u.optString("url");
        try {
            android.app.DownloadManager.Request r = new android.app.DownloadManager.Request(android.net.Uri.parse(url));
            String name = "jamiati-thamara-" + u.optString("versionName") + ".apk";
            r.setTitle(name);
            r.setMimeType("application/vnd.android.package-archive");
            r.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalFilesDir(c, android.os.Environment.DIRECTORY_DOWNLOADS, name);
            ((android.app.DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            android.widget.Toast.makeText(c, L.t("بدأ تنزيل التحديث. لما يخلص اضغط على الإشعار وثبّته"), android.widget.Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            try { c.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) { }
        }
    }

    // معلومات التحديث أو null
    static JSONObject available(Context c) {
        try {
            String s = new Store(c).get("upd");
            if (s == null) return null;
            JSONObject j = new JSONObject(s);
            return j.optInt("versionCode") > current(c) ? j : null;
        } catch (Exception e) { return null; }
    }
}
