package tech.thamara.classroom;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

// عدّاد تثبيتات مجهول: رقم عشوائي + اسم التطبيق ونسخته، مرة باليوم بالكتير. ولا أي معلومة عن الطالب
final class Ping {
    static final String APP = "jamiati-tasks";
    static String url = "https://thamara.tech/api/ping";   // بيتغيّر بالاختبارات بس
    private static final AtomicBoolean busy = new AtomicBoolean();
    private static Application hooked;

    // بنسمع لكل شاشات التطبيق: أي فتح أو رجعة من الخلفية بيمر من هون
    static void install(Activity a) {
        Application app = a.getApplication();
        if (hooked == app) return;
        hooked = app;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityStarted(Activity x) { send(x.getApplicationContext()); }
            public void onActivityCreated(Activity x, Bundle b) { }
            public void onActivityResumed(Activity x) { }
            public void onActivityPaused(Activity x) { }
            public void onActivityStopped(Activity x) { }
            public void onActivitySaveInstanceState(Activity x, Bundle b) { }
            public void onActivityDestroyed(Activity x) { }
        });
    }

    // ملف لحاله، عشان تسجيل الخروج ما يعمل رقم جديد ويحسب الجوال مرتين
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ping", Context.MODE_PRIVATE); }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    static String id(Context c) {
        SharedPreferences p = prefs(c);
        String id = p.getString("id", null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            p.edit().putString("id", id).commit();
        }
        return id;
    }

    static String version(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName.replaceAll("[^A-Za-z0-9.-]", "");
            return v.length() > 20 ? v.substring(0, 20) : v;
        } catch (Exception e) { return "0"; }
    }

    static String body(Context c) {
        return "{\"app\":\"" + APP + "\",\"id\":\"" + id(c) + "\",\"platform\":\"android\",\"version\":\"" + version(c) + "\"}";
    }

    static void send(Context c) {
        if ((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) return;   // نسخ التطوير ما بتنعد
        if (!busy.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                String d = today();
                if (!d.equals(prefs(c).getString("day", "")) && post(body(c))) prefs(c).edit().putString("day", d).commit();
            } catch (Exception ignored) {   // بنجرب بالفتحة الجاي
            } finally { busy.set(false); }
        }).start();
    }

    private static boolean post(String json) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(5000);
            h.setReadTimeout(5000);
            h.setInstanceFollowRedirects(false);
            h.setUseCaches(false);
            h.setRequestMethod("POST");
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("User-Agent", "app");   // الافتراضي فيه موديل الجوال ونسخة أندرويد
            h.setDoOutput(true);
            byte[] b = json.getBytes("UTF-8");
            h.setFixedLengthStreamingMode(b.length);
            try (OutputStream o = h.getOutputStream()) { o.write(b); }
            return h.getResponseCode() == 204;
        } finally { h.disconnect(); }
    }
}
