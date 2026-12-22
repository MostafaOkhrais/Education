package tech.thamara.classroom;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

// طلبات HTTP بسيطة (بدون مكتبات)
final class Api {
    // خطأ من السيرفر: الكود + السبب اللي رجّعته جوجل
    static final class Err extends Exception {
        final int code;
        final String reason;
        Err(int code, String reason, String msg) { super(msg); this.code = code; this.reason = reason == null ? "" : reason; }
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    static String get(String url, String bearer) throws Exception { return retry("GET", url, bearer, null); }

    // POST آمن نعيده (مثل تجديد التوكن). تبديل كود الدخول ما بينعاد لأنه بيشتغل مرة وحدة
    static String postSafe(String url, String form) throws Exception { return retry("POST", url, null, form); }

    // النت الضعيف بيقطع الاتصال بالنص، فبنحاول 3 مرات قبل ما نطلّع خطأ
    private static String retry(String method, String url, String bearer, String form) throws Exception {
        for (int i = 0; ; i++) {
            try {
                return call(method, url, bearer, form);
            } catch (java.net.UnknownHostException e) {
                throw e;   // ما في نت أصلاً
            } catch (java.io.IOException e) {
                if (i >= (e instanceof java.net.SocketTimeoutException ? 1 : 2)) throw e;
                Thread.sleep(i == 0 ? 700 : 2000);
            }
        }
    }

    static String post(String url, String form) throws Exception { return call("POST", url, null, form); }

    private static String call(String method, String url, String bearer, String form) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setRequestProperty("Accept", "application/json");
        if (bearer != null) c.setRequestProperty("Authorization", "Bearer " + bearer);
        if (form != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = c.getOutputStream()) { o.write(form.getBytes("UTF-8")); }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String body = in == null ? "" : read(in);
        c.disconnect();
        if (code >= 400) throw error(code, body);
        return body;
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return b.toString("UTF-8");
    }

    // جوجل بترجّع الخطأ بشكلين: {"error":{"message","status","errors":[{"reason"}]}} أو {"error":"invalid_grant"}
    static Err error(int code, String body) {
        String reason = "", msg = "HTTP " + code;
        try {
            JSONObject o = new JSONObject(body);
            Object e = o.opt("error");
            if (e instanceof JSONObject) {
                JSONObject eo = (JSONObject) e;
                msg = eo.optString("message", msg);
                reason = eo.optString("status", "");
                org.json.JSONArray ers = eo.optJSONArray("errors");
                if (ers != null && ers.length() > 0) reason = ers.getJSONObject(0).optString("reason", reason);
                org.json.JSONArray det = eo.optJSONArray("details");
                if (det != null) for (int i = 0; i < det.length(); i++) {
                    String r = det.getJSONObject(i).optString("reason", "");
                    if (!r.isEmpty()) { reason = r; break; }
                }
            } else if (e instanceof String) {
                reason = (String) e;
                msg = o.optString("error_description", reason);
            }
        } catch (Exception ignored) { }
        return new Err(code, reason, msg);
    }

    // رسالة مفهومة للمستخدم
    static String human(Throwable t) {
        if (t instanceof Err) {
            Err e = (Err) t;
            String r = e.reason.toLowerCase();
            if (r.contains("accessnotconfigured") || r.contains("service_disabled"))
                return "واجهة Classroom غير مفعّلة بمشروع Google Cloud (فعّل Google Classroom API).";
            if (r.contains("admin_policy") || r.contains("access_denied") || r.contains("org_internal"))
                return "إدارة الجامعة مانعة الدخول لهالتطبيق على حساب الطلاب.";
            if (r.equals("invalid_grant")) return "انتهت صلاحية الدخول، سجّل دخول من جديد.";
            if (e.code == 401) return "انتهت صلاحية الدخول، سجّل دخول من جديد.";
            if (e.code == 403) return "الجامعة أو جوجل رفضت الطلب (403). " + e.getMessage();
            if (e.code == 429) return "طلبات كثيرة، جرّب بعد شوي.";
            if (e.code >= 500) return "خدمة جوجل مش جاهزة هلأ، جرّب بعد شوي.";
            return e.getMessage();
        }
        if (t instanceof java.net.UnknownHostException || t instanceof java.net.SocketTimeoutException || t instanceof java.net.ConnectException)
            return "ما في اتصال بالنت.";
        if (t instanceof java.io.IOException) return "النت ضعيف أو انقطع، جرّب بعد شوي.";
        return t.getMessage() == null ? t.toString() : t.getMessage();
    }
}
