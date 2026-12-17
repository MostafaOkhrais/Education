package tech.thamara.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;
import android.webkit.WebStorage;

import java.io.File;

/** تخزين محلي فقط. كلمة المرور لا تُحفظ أبداً. */
final class Store {
    final Context ctx;
    final SharedPreferences p;

    Store(Context c) {
        ctx = c.getApplicationContext();
        p = ctx.getSharedPreferences("thamara", Context.MODE_PRIVATE);
    }

    String get(String k) { return p.getString(k, null); }
    void put(String k, String v) { if (v == null) p.edit().remove(k).apply(); else p.edit().putString(k, v).apply(); }
    long getLong(String k) { return p.getLong(k, 0); }
    void putLong(String k, long v) { p.edit().putLong(k, v).apply(); }
    boolean loggedIn() { return get("sesskey") != null && get("base") != null; }

    /** تسجيل الخروج: مسح كل شيء من الجوال. */
    void wipe() {
        Reminders.cancelAll(ctx);
        p.edit().clear().commit();
        try {
            CookieManager.getInstance().removeAllCookies(null);
            WebStorage.getInstance().deleteAllData();
        } catch (Throwable ignored) { }
        deleteDir(ctx.getCacheDir());
        deleteDir(ctx.getFilesDir());
        Widget.refresh(ctx);
    }

    private static void deleteDir(File d) {
        File[] fs = d == null ? null : d.listFiles();
        if (fs == null) return;
        for (File f : fs) { if (f.isDirectory()) deleteDir(f); f.delete(); }
    }
}
