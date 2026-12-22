package tech.thamara.classroom;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;

// دخول جوجل بدون مكتبات: OAuth + PKCE بمتصفح الجهاز. التطبيق ما بيشوف كلمة السر أبداً
final class Auth {
    static final String CLS = "https://www.googleapis.com/auth/classroom.";
    static final String[] NEED = {CLS + "courses.readonly", CLS + "coursework.me.readonly",
            CLS + "student-submissions.me.readonly", CLS + "announcements.readonly"};
    // اختيارية: لو المستخدم ما وافق عليها بس ما بنعرض المواد التعليمية
    static final String MATERIALS = CLS + "courseworkmaterials.readonly";
    // ما بنطلب coursework.me.readonly: جوجل بتمنحها مع student-submissions.me.readonly،
    // وطلبها لحالها بيطلّع شاشة "unverified app" وبيطبّق حد الـ 100 مستخدم
    static final String SCOPES = ("openid email " + String.join(" ", NEED) + " " + MATERIALS)
            .replace(CLS + "coursework.me.readonly ", "");

    static String clientId() { return BuildConfig.CLIENT_ID; }

    static boolean configured() { return !clientId().startsWith("YOUR_"); }

    // جوجل بترجّع المستخدم على مخطط = Client ID مقلوب
    static String redirect() { return "com.googleusercontent.apps." + clientId().replace(".apps.googleusercontent.com", "") + ":/oauth2redirect"; }

    private static String rnd(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    static String challenge(String verifier) throws Exception {
        byte[] h = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes("US-ASCII"));
        return Base64.encodeToString(h, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    static String authUrl(String state, String challenge, String hint) {
        return "https://accounts.google.com/o/oauth2/v2/auth?client_id=" + Api.enc(clientId())
                + "&redirect_uri=" + Api.enc(redirect())
                + "&response_type=code&scope=" + Api.enc(SCOPES)
                + "&code_challenge=" + challenge + "&code_challenge_method=S256"
                + "&state=" + state + "&access_type=offline&prompt="
                + (hint == null ? "select_account%20consent" : "consent&login_hint=" + Api.enc(hint));
    }

    // بنفتح صفحة جوجل بالمتصفح (جوجل ما بتسمح بالـ WebView)
    // جوجل بتعتبر coursework.me.readonly و student-submissions.me.readonly نفس الإذن
    // وممكن ترجّع واحد منهم بس، فما بنشترط الأول
    static boolean allGranted(String granted) {
        java.util.List<String> got = java.util.Arrays.asList(granted.split(" "));
        for (String n : NEED) if (!n.endsWith(".coursework.me.readonly") && !got.contains(n)) return false;
        return true;
    }

    static void start(Activity a, String hint) throws Exception {
        String verifier = rnd(48), state = rnd(16);
        Store s = new Store(a);
        s.put("pkce_v", verifier);
        s.put("pkce_s", state);
        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(authUrl(state, challenge(verifier), hint))));
    }

    static boolean isRedirect(Uri u) {
        return u != null && u.getScheme() != null && redirect().startsWith(u.getScheme() + ":");
    }

    // بتكمّل الدخول لما المتصفح يرجّعنا. لازم تنشتغل بخيط خلفي. بترجّع null لو نجح أو نص الخطأ
    static String finish(Context c, Uri u) {
        Store s0 = new Store(c);
        try {
            String err = u.getQueryParameter("error");
            if (err != null) return Api.human(new Api.Err(403, err, err));
            String state = s0.get("pkce_s", null), verifier = s0.get("pkce_v", null), code = u.getQueryParameter("code");
            s0.remove("pkce_s", "pkce_v");
            if (state == null || verifier == null || code == null || !state.equals(u.getQueryParameter("state")))
                return "ما قدرنا نكمل الدخول، جرّب مرة ثانية.";
            JSONObject r = new JSONObject(Api.post("https://oauth2.googleapis.com/token",
                    "client_id=" + Api.enc(clientId()) + "&code=" + Api.enc(code) + "&code_verifier=" + Api.enc(verifier)
                            + "&grant_type=authorization_code&redirect_uri=" + Api.enc(redirect())));
            String granted = r.optString("scope", "");
            if (!allGranted(granted))
                return "لازم توافق على كل الصلاحيات (قراءة فقط) عشان التطبيق يشتغل.";
            String refresh = r.optString("refresh_token", "");
            if (refresh.isEmpty()) return "جوجل ما رجّعت صلاحية دائمة، جرّب مرة ثانية.";
            String email = emailOf(r.optString("id_token", ""));
            // نفس الإيميل = نفس الحساب (بنجدد التوكن)، غير هيك حساب جديد
            String id = email.isEmpty() ? null : Store.findByEmail(c, email);
            if (id == null) id = Store.create(c); else Store.setActive(c, id);
            Store s = new Store(c, id);
            s.putSecret("refresh", refresh);
            s.put("granted", granted);
            save(s, r);
            s.put("email", email);
            return null;
        } catch (Exception e) {
            return Api.human(e);
        }
    }

    private static void save(Store s, JSONObject r) {
        s.putSecret("access", r.optString("access_token"));
        s.putLong("exp", System.currentTimeMillis() + r.optLong("expires_in", 3000) * 1000);
    }

    static String emailOf(String idToken) {
        try {
            String p = idToken.split("\\.")[1];
            return new JSONObject(new String(Base64.decode(p, Base64.URL_SAFE), "UTF-8")).optString("email", "");
        } catch (Exception e) { return ""; }
    }

    // توكن صالح (بنجدده لو قرّب ينتهي). لو جوجل رفضت التجديد بنطلّع المستخدم
    static String token(Store s) throws Exception {
        String a = s.secret("access");
        if (a != null && s.getLong("exp", 0) > System.currentTimeMillis() + 60_000) return a;
        String rt = s.secret("refresh");
        if (rt == null) throw new Api.Err(401, "invalid_grant", "signed out");
        try {
            JSONObject r = new JSONObject(Api.postSafe("https://oauth2.googleapis.com/token",
                    "client_id=" + Api.enc(clientId()) + "&refresh_token=" + Api.enc(rt) + "&grant_type=refresh_token"));
            save(s, r);
            return r.getString("access_token");
        } catch (Api.Err e) {
            if (e.reason.equals("invalid_grant")) s.remove("refresh", "access", "exp");
            throw e;
        }
    }

    // خروج: بنلغي الصلاحية عند جوجل وبنمسح كل شي من الجهاز
    static void signOut(Context c, Store s) {
        String rt = s.secret("refresh");
        Store.removeAccount(c, s.acct);
        if (rt != null) new Thread(() -> {
            try { Api.post("https://oauth2.googleapis.com/revoke", "token=" + Api.enc(rt)); } catch (Exception ignored) { }
        }).start();
    }
}
