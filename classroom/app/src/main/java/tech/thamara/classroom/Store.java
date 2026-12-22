package tech.thamara.classroom;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// تخزين محلي بس. التوكنات مشفّرة. أكتر من حساب: مفاتيح كل حساب بتبدأ بـ a<رقم>_
final class Store {
    // إعدادات عامة (مش مرتبطة بحساب)
    static final Set<String> GLOBAL = new HashSet<>(Arrays.asList(
            "upd", "upd_t", "lang", "theme", "daily", "hour", "min", "items", "accts", "active", "next_id", "lastItem"));

    final SharedPreferences p;
    final String acct;

    Store(Context c, String acct) {
        p = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE);
        this.acct = acct == null ? "" : acct;
    }

    // الحساب الفعّال
    Store(Context c) { this(c, activeId(c)); }

    private String key(String k) { return GLOBAL.contains(k) ? k : "a" + acct + "_" + k; }

    String get(String k, String d) { return p.getString(key(k), d); }
    void put(String k, String v) { p.edit().putString(key(k), v).apply(); }
    long getLong(String k, long d) { return p.getLong(key(k), d); }
    void putLong(String k, long v) { p.edit().putLong(key(k), v).apply(); }
    boolean getBool(String k, boolean d) { return p.getBoolean(key(k), d); }
    void putBool(String k, boolean v) { p.edit().putBoolean(key(k), v).apply(); }
    void remove(String... ks) { SharedPreferences.Editor e = p.edit(); for (String k : ks) e.remove(key(k)); e.apply(); }

    String secret(String k) { return Secure.dec(p.getString(key(k), null)); }
    void putSecret(String k, String v) { p.edit().putString(key(k), Secure.enc(v)).apply(); }

    boolean signedIn() { return !acct.isEmpty() && p.contains(key("refresh")); }

    // ---------- الحسابات ----------

    static List<String> ids(Context c) {
        String s = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE).getString("accts", "");
        List<String> l = new ArrayList<>();
        for (String x : s.split(",")) if (!x.isEmpty()) l.add(x);
        return l;
    }

    static String activeId(Context c) {
        List<String> l = ids(c);
        String a = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE).getString("active", "");
        return l.contains(a) ? a : (l.isEmpty() ? "" : l.get(0));
    }

    static List<Store> all(Context c) {
        List<Store> r = new ArrayList<>();
        for (String id : ids(c)) { Store s = new Store(c, id); if (s.signedIn()) r.add(s); }
        return r;
    }

    // رقم حساب جديد (وبنعمله الفعّال)
    static String create(Context c) {
        SharedPreferences p = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE);
        long n = p.getLong("next_id", 1);
        List<String> l = ids(c);
        l.add(String.valueOf(n));
        p.edit().putLong("next_id", n + 1).putString("accts", String.join(",", l)).putString("active", String.valueOf(n)).apply();
        return String.valueOf(n);
    }

    // أول حساب بنفس الإيميل (لو سجّل دخول مرة ثانية ما بنكرره)
    static String findByEmail(Context c, String email) {
        for (String id : ids(c)) if (email.equalsIgnoreCase(new Store(c, id).get("email", ""))) return id;
        return null;
    }

    static void setActive(Context c, String id) {
        c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE).edit().putString("active", id).apply();
    }

    // بنمسح حساب بكل بياناته
    static void removeAccount(Context c, String id) {
        SharedPreferences p = c.getApplicationContext().getSharedPreferences("classroom", Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        for (String k : new ArrayList<>(p.getAll().keySet())) if (k.startsWith("a" + id + "_")) e.remove(k);
        List<String> l = ids(c);
        l.remove(id);
        e.putString("accts", String.join(",", l));
        if (p.getString("active", "").equals(id)) e.putString("active", l.isEmpty() ? "" : l.get(0));
        e.apply();
    }
}
