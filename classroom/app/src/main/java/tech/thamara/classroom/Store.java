package tech.thamara.classroom;

import android.content.Context;
import android.content.SharedPreferences;

// تخزين محلي بس. التوكنات مشفّرة، والباقي بيانات الكلاسروم المخزّنة للعرض بدون نت
final class Store {
    final SharedPreferences p;

    Store(Context c) { p = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE); }

    String get(String k, String d) { return p.getString(k, d); }
    void put(String k, String v) { p.edit().putString(k, v).apply(); }
    long getLong(String k, long d) { return p.getLong(k, d); }
    void putLong(String k, long v) { p.edit().putLong(k, v).apply(); }
    boolean getBool(String k, boolean d) { return p.getBoolean(k, d); }
    void putBool(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    void remove(String... ks) { SharedPreferences.Editor e = p.edit(); for (String k : ks) e.remove(k); e.apply(); }

    String secret(String k) { return Secure.dec(p.getString(k, null)); }
    void putSecret(String k, String v) { p.edit().putString(k, Secure.enc(v)).apply(); }

    boolean signedIn() { return p.contains("refresh"); }

    // خروج: بنمسح كل شي (توكنات وبيانات). إعدادات التذكير بتنمسح كمان
    void wipe() { p.edit().clear().apply(); }
}
