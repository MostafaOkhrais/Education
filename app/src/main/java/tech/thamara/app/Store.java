package tech.thamara.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;
import android.webkit.WebStorage;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// تخزين على الجوال بس. الباسورد ما بنحفظه أبداً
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

    // حسابات متعددة: كل حساب لقطة محلية منفصلة، والإعدادات العامة مشتركة
    static final Set<String> GLOBAL = new HashSet<>(Arrays.asList("lang", "theme", "notify_new", "upd", "upd_t", "rem", "unis", "unis_t", "upd_n", "upd_shown", "expNotif", "crash"));

    SharedPreferences ap() { return ctx.getSharedPreferences("thamara_accts", Context.MODE_PRIVATE); }

    JSONArray accounts() {
        try { return new JSONArray(ap().getString("list", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    // بعد الدخول بنسجل الحساب بالقائمة
    void register() {
        try {
            String id = get("base") + "|" + getLong("uid");
            put("acct", id);
            JSONArray a = accounts(), n = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (!id.equals(a.getJSONObject(i).optString("id"))) n.put(a.getJSONObject(i));
            n.put(new JSONObject().put("id", id).put("label", get("name") == null ? "" : get("name")).put("base", get("base")));
            ap().edit().putString("list", n.toString()).apply();
        } catch (Exception ignored) { }
    }

    private void saveCurrent() {
        String id = get("acct");
        if (id == null) return;
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
                if (GLOBAL.contains(e.getKey()) || e.getKey().equals("acct")) continue;
                Object v = e.getValue();
                o.put(e.getKey(), new JSONArray().put(v instanceof Long ? "l" : "s").put(v));
            }
            ap().edit().putString("d_" + id, o.toString()).apply();
        } catch (Exception ignored) { }
    }

    private void clearAccount() {
        Reminders.cancelAll(ctx);
        SharedPreferences.Editor ed = p.edit();
        for (String k : p.getAll().keySet()) if (!GLOBAL.contains(k)) ed.remove(k);
        ed.commit();
        try { CookieManager.getInstance().removeAllCookies(null); WebStorage.getInstance().deleteAllData(); } catch (Throwable ignored) { }
        Widget.refresh(ctx);
    }

    // تبديل لحساب تاني
    void switchTo(String id) {
        if (id.equals(get("acct"))) return;
        saveCurrent();
        String blob = ap().getString("d_" + id, null);
        clearAccount();
        if (blob != null) {
            try {
                JSONObject o = new JSONObject(blob);
                SharedPreferences.Editor ed = p.edit();
                for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                    String k = it.next();
                    JSONArray v = o.getJSONArray(k);
                    if ("l".equals(v.getString(0))) ed.putLong(k, v.getLong(1)); else ed.putString(k, v.getString(1));
                }
                ed.putString("acct", id);
                ed.commit();
            } catch (Exception ignored) { }
        }
        String ev = get("c_events");
        if (loggedIn() && ev != null) Reminders.schedule(ctx, ev);
        Widget.refresh(ctx);
    }

    // إضافة حساب جديد: بنحفظ الحالي ونفضّي الجلسة
    void beginAdd() { saveCurrent(); clearAccount(); }

    // خروج من الحساب الحالي بس، بيرجع true لو في حساب تاني انتقلنا إله
    boolean removeCurrent() {
        String id = get("acct");
        try {
            JSONArray a = accounts(), n = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (!a.getJSONObject(i).optString("id").equals(id)) n.put(a.getJSONObject(i));
            ap().edit().putString("list", n.toString()).remove("d_" + id).apply();
            clearAccount();
            if (n.length() > 0) { switchTo(n.getJSONObject(0).getString("id")); return true; }
        } catch (Exception ignored) { }
        return false;
    }

    // المهام المنجزة
    static String evKey(JSONObject e) { return e.optString("id", e.optString("name") + e.optLong("timesort")); }

    private Set<String> doneSet() {
        Set<String> s = new HashSet<>();
        try { JSONArray a = new JSONArray(get("done") == null ? "[]" : get("done")); for (int i = 0; i < a.length(); i++) s.add(a.getString(i)); }
        catch (Exception ignored) { }
        return s;
    }
    boolean isDone(String key) { return doneSet().contains(key); }
    void setDone(String key, boolean d) {
        Set<String> s = doneSet();
        if (d) s.add(key); else s.remove(key);
        JSONArray a = new JSONArray();
        int skip = Math.max(0, s.size() - 300);
        for (String k : s) { if (skip-- > 0) continue; a.put(k); }
        put("done", a.toString());
    }

    // أسماء الملفات اللي نزّلناها
    boolean hasDl(String name) {
        try { JSONArray a = new JSONArray(get("dl") == null ? "[]" : get("dl")); for (int i = 0; i < a.length(); i++) if (name.equals(a.getString(i))) return true; } catch (Exception ignored) { }
        return false;
    }

    void markDl(String name) {
        try {
            JSONArray a = new JSONArray(get("dl") == null ? "[]" : get("dl")), n = new JSONArray();
            for (int i = Math.max(0, a.length() - 199); i < a.length(); i++) if (!name.equals(a.getString(i))) n.put(a.getString(i));
            put("dl", n.put(name).toString());
        } catch (Exception ignored) { }
    }

    // خروج ومسح كل شي من الجوال (كل الحسابات)
    void wipe() {
        ap().edit().clear().commit();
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
