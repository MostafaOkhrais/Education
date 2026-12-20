package tech.thamara.app;

import android.content.Context;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

// قائمة الجامعات: المدمجة بالتطبيق + اللي بنضيفها من موقعنا بدون ما ننزّل نسخة جديدة
final class Unis {
    static final String URL = "https://thamara.tech/app/universities.json";

    // كل الجامعات [الاسم، العنوان]
    static List<String[]> all(Context c) {
        return merge(MainActivity.UNIS, new Store(c).get("unis"), L.rtl);
    }

    // بندمج المدمج مع ملف الموقع: نفس العنوان بيتحدّث اسمه، والجديد بينضاف، و hide بيشيله
    // جامعات مدينة غزة بتظهر أول القائمة (والجديدة بتنضاف لهون بـ "city": "gaza" بالملف)
    static final java.util.Set<String> GAZA = new java.util.HashSet<>(java.util.Arrays.asList(
            "https://moodle.iugaza.edu.ps", "https://moodle.alazhar.edu.ps", "https://moodle.alaqsa.edu.ps",
            "https://moodle.ucas.edu.ps", "https://moodle.israa.edu.ps", "https://moodle.gu.edu.ps"));

    static List<String[]> merge(String[][] builtin, String json, boolean ar) {
        LinkedHashMap<String, String[]> m = new LinkedHashMap<>();
        java.util.HashSet<String> gaza = new java.util.HashSet<>(GAZA);
        for (String[] u : builtin) m.put(u[1], new String[]{u[0], u[1]});
        try {
            JSONArray a = json == null ? null : new JSONObject(json).optJSONArray("universities");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String base = Moodle.normalize(o.optString("url"));
                if (base == null || !base.startsWith("https://")) continue;
                if (o.optBoolean("hide")) { m.remove(base); continue; }
                String ar_ = o.optString("name_ar", o.optString("name")), en = o.optString("name_en", ar_);
                String name = ar ? ar_ : en;
                if (name.isEmpty()) name = ar_.isEmpty() ? en : ar_;
                if (name.isEmpty()) continue;
                m.put(base, new String[]{name, base});
                if ("gaza".equalsIgnoreCase(o.optString("city"))) gaza.add(base);
            }
        } catch (Exception ignored) { }
        ArrayList<String[]> out = new ArrayList<>();
        for (String[] u : m.values()) if (gaza.contains(u[1])) out.add(u);
        for (String[] u : m.values()) if (!gaza.contains(u[1])) out.add(u);
        return out;
    }

    static File logoFile(Context c, String base) {
        try {
            String h = java.net.URI.create(base).getHost().replaceAll("[^a-z0-9.-]", "_");
            return new File(new File(c.getFilesDir(), "unilogos"), h + ".png");
        } catch (Exception e) { return null; }
    }

    // بنجيب الملف (مرة كل 3 ساعات) وبننزّل اللوقوهات الجديدة. لازم من thread بالخلفية
    static boolean refresh(Context c, boolean force) {
        Store st = new Store(c);
        if (!force && System.currentTimeMillis() - st.getLong("unis_t") < 3 * 3600_000L) return true;
        try {
            String body = get(URL, 200_000);
            if (body == null) return false;
            JSONArray a = new JSONObject(body).optJSONArray("universities");
            if (a == null) return false;
            st.put("unis", body);
            st.putLong("unis_t", System.currentTimeMillis());
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String logo = o.optString("logo"), base = Moodle.normalize(o.optString("url"));
                if (base == null || !logo.startsWith("https://")) continue;
                File f = logoFile(c, base);
                if (f == null || f.exists() && logo.equals(st.get("ul_" + f.getName()))) continue;
                try {
                    byte[] img = bytes(logo, 400_000);
                    if (img == null || BitmapFactory.decodeByteArray(img, 0, img.length) == null) continue;
                    f.getParentFile().mkdirs();
                    try (FileOutputStream os = new FileOutputStream(f)) { os.write(img); }
                    st.put("ul_" + f.getName(), logo);
                } catch (Exception ignored) { }
            }
            return true;
        } catch (Exception e) { return false; }
    }

    private static String get(String u, int max) throws Exception {
        byte[] b = bytes(u, max);
        return b == null ? null : new String(b, "UTF-8");
    }

    private static byte[] bytes(String u, int max) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setRequestProperty("User-Agent", "app");
        if (h.getResponseCode() != 200) return null;
        InputStream in = h.getInputStream();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            o.write(buf, 0, n);
            if (o.size() > max) return null;
        }
        in.close();
        return o.toByteArray();
    }
}
