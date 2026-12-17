package tech.thamara.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    /** جامعات تأكّد وجود صفحة دخول مودل فيها. المعلَّمة «غير مؤكد» خلف حماية Cloudflare ولم أستطع فحصها آلياً. */
    static final String[][] UNIS = {
            {"الجامعة الإسلامية - غزة", "https://moodle.iugaza.edu.ps"},
            {"جامعة الأزهر - غزة", "https://moodle.alazhar.edu.ps"},
            {"جامعة النجاح الوطنية", "https://moodle.najah.edu"},
            {"الكلية الجامعية للعلوم التطبيقية", "https://moodle.ucas.edu.ps"},
            {"جامعة الأقصى (غير مؤكد)", "https://moodle.alaqsa.edu.ps"},
            {"الجامعة العربية الأمريكية (غير مؤكد)", "https://moodle.aaup.edu"}};
    static final String[] TABS = {"اليوم", "موادي", "المهام", "الدرجات", "المزيد"};
    Store st;
    Moodle mo;
    LinearLayout list, bar;
    TextView banner;
    int tab = 0;
    int gen = 0;
    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Store(this);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (st.loggedIn()) { mo = new Moodle(st); Reminders.startPolling(this); showMain(); }
        else showLogin(null);
    }

    @Override protected void onDestroy() { io.shutdownNow(); super.onDestroy(); }

    // ---------- مكوّنات مشتركة ----------
    static View header(Activity a, String title, String action, View.OnClickListener l) {
        LinearLayout h = new LinearLayout(a);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(Brand.GREEN);
        int p = Brand.dp(a, 16);
        h.setPadding(p, Brand.dp(a, 12), p, Brand.dp(a, 12));
        ImageView logo = new ImageView(a);
        logo.setImageResource(R.drawable.logo_mark);
        h.addView(logo, new LinearLayout.LayoutParams(Brand.dp(a, 30), Brand.dp(a, 30)));
        TextView t = Brand.tv(a, title, 18, Brand.CREAM, true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Brand.dp(a, 10));
        h.addView(t, tl);
        if (action != null) {
            TextView x = Brand.tv(a, action, 14, Brand.TERRA, true);
            x.setPadding(Brand.dp(a, 8), Brand.dp(a, 6), Brand.dp(a, 8), Brand.dp(a, 6));
            x.setOnClickListener(l);
            h.addView(x);
        }
        return h;
    }

    static String rel(long ts) {
        long d = ts - System.currentTimeMillis() / 1000;
        if (d < 0) return "انتهى";
        if (d < 3600) return "بعد " + Math.max(1, d / 60) + " دقيقة";
        if (d < 86400) return "بعد " + d / 3600 + " ساعة";
        return "بعد " + d / 86400 + " يوم";
    }

    static String fmt(long ts) { return new SimpleDateFormat("EEEE d MMMM، HH:mm", new Locale("ar")).format(new Date(ts * 1000)); }

    // ---------- شاشة الدخول ----------
    void showLogin(String msg) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setBackgroundColor(Brand.GREEN);
        int p = Brand.dp(this, 24);
        r.setPadding(p, Brand.dp(this, 48), p, p);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_mark);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(Brand.dp(this, 84), Brand.dp(this, 84));
        ll.gravity = Gravity.CENTER_HORIZONTAL;
        r.addView(logo, ll);
        TextView t = Brand.tv(this, "ثمرة", 30, Brand.CREAM, true);
        t.setGravity(Gravity.CENTER);
        Brand.add(r, t, 8);
        TextView s = Brand.tv(this, "مودل جامعتك، بنافذة أخف", 14, Brand.TERRA, false);
        s.setGravity(Gravity.CENTER);
        Brand.add(r, s, 2);
        final android.widget.EditText site = Brand.input(this, "عنوان مودل جامعتك (مثال: moodle.example.edu)", Brand.URI);
        final TextView pick = Brand.tv(this, "", 15, Brand.INK, false);
        pick.setBackground(Brand.box(this, Brand.WHITE, Brand.LINE, 12));
        pick.setPadding(Brand.dp(this, 12), Brand.dp(this, 13), Brand.dp(this, 12), Brand.dp(this, 13));
        final String last = st.get("lastSite");
        String shown = "اختر جامعتك  ▾";
        boolean known = false;
        for (String[] u : UNIS) if (u[1].equals(last)) { shown = u[0] + "  ▾"; known = true; }
        pick.setText(shown);
        site.setText(known ? last : last == null ? "" : last);
        site.setVisibility(last != null && !known ? View.VISIBLE : View.GONE);
        pick.setOnClickListener(v -> {
            String[] names = new String[UNIS.length + 1];
            for (int i = 0; i < UNIS.length; i++) names[i] = UNIS[i][0];
            names[UNIS.length] = "جامعة أخرى… (اكتب العنوان)";
            new android.app.AlertDialog.Builder(this).setTitle("جامعتك").setItems(names, (d, i) -> {
                if (i < UNIS.length) { site.setText(UNIS[i][1]); site.setVisibility(View.GONE); pick.setText(UNIS[i][0] + "  ▾"); }
                else { site.setText(""); site.setVisibility(View.VISIBLE); site.requestFocus(); pick.setText("جامعة أخرى  ▾"); }
            }).show();
        });
        Brand.add(r, pick, 28);
        Brand.add(r, site, 10);
        final android.widget.EditText user = Brand.input(this, "اسم المستخدم الجامعي", Brand.TEXT);
        final android.widget.EditText pass = Brand.input(this, "كلمة المرور", Brand.PASS);
        site.setText(st.get("lastSite"));
        Brand.add(r, user, 10);
        Brand.add(r, pass, 10);
        final TextView err = Brand.tv(this, msg == null ? "" : msg, 13, 0xFFFFB59E, false);
        Brand.add(r, err, 10);
        final TextView go = Brand.button(this, "دخول", true);
        Brand.add(r, go, 10);
        TextView note = Brand.tv(this, "كلمة المرور بتروح لموقع جامعتك مباشرة، والتطبيق ما بيحفظها. بدون خادم وسيط، بدون إعلانات.", 12, 0xFF9FB0A7, false);
        note.setGravity(Gravity.CENTER);
        Brand.add(r, note, 16);
        go.setOnClickListener(v -> {
            final String base = Moodle.normalize(site.getText().toString());
            final String u = user.getText().toString().trim(), pw = pass.getText().toString();
            if (base == null || u.isEmpty() || pw.isEmpty()) { err.setText("عبّي الحقول كلها"); return; }
            go.setText("جاري الدخول…");
            go.setEnabled(false);
            io.execute(() -> {
                Moodle m = new Moodle(st);
                try {
                    m.login(base, u, pw);
                    st.put("lastSite", base);
                    ui.post(() -> { mo = m; showMain(); });
                } catch (Exception e) {
                    final String w = Moodle.why(e);
                    ui.post(() -> { err.setText(w); go.setText("دخول"); go.setEnabled(true); });
                }
            });
        });
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Brand.GREEN);
        sv.setFillViewport(true);
        sv.addView(r);
        setContentView(sv);
    }

    // ---------- الشاشة الرئيسية ----------
    void showMain() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Brand.CREAM);
        root.addView(header(this, "ثمرة", "تحديث", v -> render(true)));
        banner = Brand.tv(this, "", 12, Brand.WHITE, false);
        banner.setBackgroundColor(Brand.TERRA_D);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(0, Brand.dp(this, 6), 0, Brand.dp(this, 6));
        banner.setVisibility(View.GONE);
        root.addView(banner, new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int p = Brand.dp(this, 16);
        list.setPadding(p, p, p, p);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Brand.WHITE);
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            TextView t = Brand.tv(this, TABS[i], 13, Brand.MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Brand.dp(this, 14), 0, Brand.dp(this, 14));
            t.setOnClickListener(v -> { tab = k; render(false); });
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        render(true);
    }

    String[] keysFor(int t) {
        switch (t) {
            case 0: return new String[]{"events", "notifs"};
            case 1: return new String[]{"courses"};
            case 2: return new String[]{"events"};
            case 3: return new String[]{"grades"};
            default: return new String[]{};
        }
    }

    void render(boolean refresh) {
        for (int i = 0; i < bar.getChildCount(); i++) {
            TextView t = (TextView) bar.getChildAt(i);
            t.setTextColor(i == tab ? Brand.TERRA_D : Brand.MUTED);
        }
        final int my = ++gen;
        draw();
        final String[] keys = keysFor(tab);
        if (keys.length == 0) { banner.setVisibility(View.GONE); return; }
        boolean stale = false;
        for (String k : keys) if (st.get("c_" + k) == null || refresh || System.currentTimeMillis() - st.getLong("t_" + k) > 300_000) stale = true;
        if (!stale) { banner.setVisibility(View.GONE); return; }
        banner.setText("جاري التحديث…");
        banner.setVisibility(View.VISIBLE);
        io.execute(() -> {
            String problem = null;
            boolean expired = false;
            for (String k : keys) {
                try {
                    String d = mo.fetch(k);
                    if (k.equals("events")) Reminders.schedule(this, d);
                } catch (Moodle.Expired e) { expired = true; problem = Moodle.why(e); break; }
                catch (Exception e) { problem = Moodle.why(e); }
            }
            final String pr = problem;
            final boolean ex = expired;
            ui.post(() -> {
                if (my != gen || isDestroyed()) return;
                if (ex) { st.put("sesskey", null); showLogin(pr); return; }
                if (pr == null) banner.setVisibility(View.GONE);
                else banner.setText("غير متصل: عرض آخر نسخة محفوظة · " + pr);
                draw();
            });
        });
    }

    // ---------- الرسم ----------
    void draw() {
        list.removeAllViews();
        try {
            switch (tab) {
                case 0: drawToday(); break;
                case 1: drawCourses(); break;
                case 2: drawEvents(); break;
                case 3: drawGrades(); break;
                default: drawMore();
            }
        } catch (Exception e) {
            Brand.add(list, Brand.tv(this, "تعذّر عرض البيانات. اضغط «تحديث».", 14, Brand.MUTED, false), 0);
        }
    }

    JSONArray cached(String key, String field) throws Exception {
        String s = st.get("c_" + key);
        if (s == null) return new JSONArray();
        if (field == null) return new JSONArray(s);
        JSONArray a = new JSONObject(s).optJSONArray(field);
        return a == null ? new JSONArray() : a;
    }

    void open(String url) {
        if (url == null || url.isEmpty()) return;
        startActivity(new Intent(this, WebActivity.class).putExtra("url", url));
    }

    TextView empty(String s) { return Brand.tv(this, s, 14, Brand.MUTED, false); }

    void drawToday() throws Exception {
        JSONArray ev = cached("events", "events");
        Brand.add(list, Brand.tv(this, "أقرب مواعيد التسليم", 15, Brand.GREEN, true), 0);
        if (ev.length() == 0) Brand.add(list, empty(st.get("c_events") == null ? "جاري التحميل…" : "ما في مهام قريبة. ✓"), 8);
        for (int i = 0; i < Math.min(3, ev.length()); i++) eventCard(ev.getJSONObject(i), i == 0);
        JSONArray n = cached("notifs", "notifications");
        Brand.add(list, Brand.tv(this, "آخر الإشعارات", 15, Brand.GREEN, true), 22);
        if (n.length() == 0) Brand.add(list, empty("ما في إشعارات."), 8);
        for (int i = 0; i < Math.min(8, n.length()); i++) {
            final JSONObject o = n.getJSONObject(i);
            LinearLayout c = Brand.card(this);
            c.addView(Brand.tv(this, android.text.Html.fromHtml(o.optString("subject")).toString(), 14, Brand.INK, !o.optBoolean("read")));
            c.addView(Brand.tv(this, fmt(o.optLong("timecreated")), 12, Brand.MUTED, false));
            c.setOnClickListener(v -> open(o.optString("contexturl")));
            Brand.add(list, c, 8);
        }
    }

    void eventCard(final JSONObject e, boolean hero) {
        LinearLayout c = Brand.card(this);
        if (hero) c.setBackground(Brand.box(this, Brand.GREEN, 0, 14));
        int fg = hero ? Brand.CREAM : Brand.INK;
        c.addView(Brand.tv(this, e.optString("name"), hero ? 17 : 15, fg, true));
        JSONObject co = e.optJSONObject("course");
        if (co != null) c.addView(Brand.tv(this, co.optString("fullname"), 13, hero ? 0xFF9FB0A7 : Brand.MUTED, false));
        c.addView(Brand.tv(this, rel(e.optLong("timesort")) + "  ·  " + fmt(e.optLong("timesort")), 13, hero ? Brand.TERRA : Brand.TERRA_D, true));
        c.setOnClickListener(v -> open(e.optString("url")));
        Brand.add(list, c, 8);
    }

    void drawEvents() throws Exception {
        JSONArray ev = cached("events", "events");
        if (ev.length() == 0) Brand.add(list, empty(st.get("c_events") == null ? "جاري التحميل…" : "ما في مهام قريبة."), 0);
        for (int i = 0; i < ev.length(); i++) eventCard(ev.getJSONObject(i), false);
        Brand.add(list, empty("تذكير قبل التسليم بيوم وبساعتين، حتى بدون نت."), 14);
    }

    void drawCourses() throws Exception {
        JSONArray cs = cached("courses", "courses");
        if (cs.length() == 0) Brand.add(list, empty(st.get("c_courses") == null ? "جاري التحميل…" : "ما لقيت مواد."), 0);
        for (int i = 0; i < cs.length(); i++) {
            final JSONObject c = cs.getJSONObject(i);
            LinearLayout card = Brand.card(this);
            card.addView(Brand.tv(this, c.optString("fullname"), 15, Brand.INK, true));
            if (c.has("progress") && !c.isNull("progress"))
                card.addView(Brand.tv(this, "الإنجاز " + Math.round(c.optDouble("progress")) + "%", 12, Brand.TERRA_D, false));
            TextView note = Brand.tv(this, "ملاحظات المادة", 12, Brand.MUTED, true);
            note.setPadding(0, Brand.dp(this, 8), 0, 0);
            note.setOnClickListener(v -> startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "notes")
                    .putExtra("course", c.optString("id")).putExtra("name", c.optString("fullname"))));
            card.addView(note);
            card.setOnClickListener(v -> open(c.optString("viewurl")));
            Brand.add(list, card, i == 0 ? 0 : 10);
        }
    }

    void drawGrades() throws Exception {
        JSONArray g = cached("grades", null);
        if (g.length() == 0) Brand.add(list, empty(st.get("c_grades") == null ? "جاري التحميل…" : "ما لقيت درجات معروضة."), 0);
        for (int i = 0; i < g.length(); i++) {
            final JSONObject o = g.getJSONObject(i);
            LinearLayout c = Brand.card(this);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.addView(Brand.tv(this, o.optString("c"), 15, Brand.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
            c.addView(Brand.tv(this, o.optString("g"), 16, Brand.TERRA_D, true));
            c.setOnClickListener(v -> open(o.optString("u")));
            Brand.add(list, c, i == 0 ? 0 : 8);
        }
        TextView b = Brand.button(this, "حاسبة المعدل", false);
        b.setOnClickListener(v -> tool("gpa"));
        Brand.add(list, b, 16);
    }

    void tool(String t) { startActivity(new Intent(this, ToolActivity.class).putExtra("tool", t)); }

    void drawMore() {
        String[][] items = {{"gpa", "حاسبة المعدل", "للفصل وللتراكمي، بمقياس جامعتك"},
                {"countdown", "عدّاد الامتحانات", "كم باقي على كل امتحان"},
                {"notes", "الملاحظات", "ملاحظات خاصة لكل مادة"},
                {"search", "بحث بدون نت", "في كل المحفوظ على جوالك"},
                {"about", "حول ثمرة", "الخصوصية والمصدر"}};
        for (int i = 0; i < items.length; i++) {
            final String k = items[i][0];
            LinearLayout c = Brand.card(this);
            c.addView(Brand.tv(this, items[i][1], 15, Brand.INK, true));
            c.addView(Brand.tv(this, items[i][2], 12, Brand.MUTED, false));
            c.setOnClickListener(v -> tool(k));
            Brand.add(list, c, i == 0 ? 0 : 10);
        }
        TextView out = Brand.button(this, "تسجيل الخروج ومسح بيانات التطبيق", false);
        out.setOnClickListener(v -> {
            st.wipe();
            mo = null;
            showLogin("تم تسجيل الخروج ومسح كل بيانات التطبيق من الجوال");
        });
        Brand.add(list, out, 22);
    }
}
