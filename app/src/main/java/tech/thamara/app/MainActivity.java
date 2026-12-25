package tech.thamara.app;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    // الجامعات اللي تأكدنا إن إلها صفحة دخول مودل. اللي عليها «غير مؤكد» ورا Cloudflare
    static final String[][] UNIS = {
            {"الجامعة الإسلامية - غزة", "https://moodle.iugaza.edu.ps"},
            {"جامعة الأزهر - غزة", "https://moodle.alazhar.edu.ps"},
            {"جامعة النجاح الوطنية", "https://moodle.najah.edu"},
            {"الكلية الجامعية للعلوم التطبيقية", "https://moodle.ucas.edu.ps"},
            {"جامعة الأقصى (غير مؤكد)", "https://moodle.alaqsa.edu.ps"},
            {"الجامعة العربية الأمريكية (غير مؤكد)", "https://moodle.aaup.edu"},
            {"الأونروا · منصة التعلم (UNRWA)", "https://moodle.unrwa.org/moodle"},
            {"كلية فلسطين التقنية - دير البلح", "https://moodle.ptcdb.edu.ps"},
            {"جامعة غزة", "https://moodle.gu.edu.ps"},
            {"جامعة الإسراء - غزة", "https://moodle.israa.edu.ps"},
            {"جامعة بيت لحم", "https://eclass.bethlehem.edu"},
            {"جامعة القدس - أبو ديس", "https://eclass.alquds.edu"},
            {"جامعة بوليتكنك فلسطين - الخليل", "https://eclass.ppu.edu"}};
    static final String[] TABS = {"اليوم", "موادي", "المهام", "الدرجات", "المزيد"};
    static final int[] TAB_ICONS = {R.drawable.i_home, R.drawable.i_book, R.drawable.i_tasks, R.drawable.i_chart, R.drawable.i_grid};

    static boolean skipNetwork; // للاختبار بس
    Store st;
    Moodle mo;
    LinearLayout page, nav;
    ScrollView scroll;
    ImageView spinner;
    String banner;
    boolean altLogin;
    boolean loading;
    int tab = 0, gen = 0, taskView = 0;
    String courseFilter = "";
    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ping.install(this);
        Ui.theme(this);
        st = new Store(this);
        if (b != null) tab = b.getInt("tab", 0);
        // بنحفظ سبب أي توقّف مفاجئ بالجوال عشان الطالب يقدر ينسخه ويبعتلنا
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        if (!(prev instanceof Crash)) Thread.setDefaultUncaughtExceptionHandler(new Crash(st, prev));
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (st.loggedIn()) { mo = new Moodle(st); Reminders.startPolling(this); showMain(); }
        else showLogin(null);
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); o.putInt("tab", tab); }

    // لما النت يرجع بنحدّث لحالنا لو كنا بدون نت
    android.net.ConnectivityManager.NetworkCallback netCb;

    @Override protected void onStart() {
        super.onStart();
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            netCb = new android.net.ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(android.net.Network n) {
                    ui.post(() -> { if (banner != null && mo != null && !loading && !isDestroyed()) render(true); });
                }
            };
            cm.registerNetworkCallback(new android.net.NetworkRequest.Builder()
                    .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), netCb);
        } catch (Exception e) { netCb = null; }
    }

    @Override protected void onStop() {
        if (netCb != null) {
            try { ((android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb); } catch (Exception ignored) { }
            netCb = null;
        }
        super.onStop();
    }

    @Override protected void onDestroy() { io.shutdownNow(); super.onDestroy(); }

    // شاشة الدخول
    String chosenBase;

    void showLogin(String msg) {
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.GREEN);
        root.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = Ui.col(this);
        sv.addView(col, new FrameLayout.LayoutParams(-1, -1));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        // فوق: اللوقو
        LinearLayout top = Ui.col(this);
        top.setGravity(Gravity.CENTER);
        top.setPadding(Ui.dp(this, 24), Ui.dp(this, 56), Ui.dp(this, 24), Ui.dp(this, 28));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_mark);
        top.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 92), Ui.dp(this, 92)));
        TextView name = Ui.tv(this, "جامعتي ـ ثمرة", 30, Ui.CREAM, true);
        name.setGravity(Gravity.CENTER);
        Ui.add(top, name, 10);
        TextView tag = Ui.tv(this, "مودل جامعتك، بنافذة أخف", 15, Ui.TERRA, false);
        tag.setGravity(Gravity.CENTER);
        Ui.add(top, tag, 6);
        LinearLayout chips = Ui.row(this);
        chips.setGravity(Gravity.CENTER);
        String[] cs = {"خفيف جداً", "بدون خادم وسيط", "بلا إعلانات"};
        for (String c : cs) {
            TextView ch = Ui.chip(this, c, Ui.CREAM, 0x1FF7F5F0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(Ui.dp(this, 4)); lp.setMarginEnd(Ui.dp(this, 4));
            chips.addView(ch, lp);
        }
        Ui.add(top, chips, 18);
        col.addView(top, new LinearLayout.LayoutParams(-1, 0, 1));

        // تحت: الدخول
        LinearLayout sheet = Ui.col(this);
        GradientDrawable g = Ui.rect(this, Ui.BG, 32);
        float r = Ui.dp(this, 32);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(g);
        int p = Ui.dp(this, 22);
        sheet.setPadding(p, Ui.dp(this, 24), p, Ui.dp(this, 22));
        sheet.addView(Ui.tv(this, "تسجيل الدخول", 22, Ui.INK, true));
        sheet.addView(Ui.tv(this, "بنفس حسابك الجامعي في مودل", 13, Ui.MUTED, false));
        Ui.margin(sheet.getChildAt(1), 0, 4, 0, 0);

        io.execute(() -> Unis.refresh(this, false));
        String last = st.get("lastSite");
        chosenBase = last;
        final LinearLayout uniRow = Ui.row(this);
        uniRow.setBackground(Ui.ripple(this, Ui.CARD, 0x1A143326, 16));
        uniRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15));
        final FrameLayout logoSlot = new FrameLayout(this);
        logoSlot.addView(last == null ? Ui.icon(this, R.drawable.i_school, Ui.MUTED, 20) : Ui.uniLogo(this, last, uniLabel(last), 30));
        uniRow.addView(logoSlot, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        final TextView uniTxt = Ui.tv(this, uniLabel(last), 15, last == null ? Ui.HINT : Ui.INK, false);
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(0, -2, 1);
        ul.setMarginStart(Ui.dp(this, 10));
        uniRow.addView(uniTxt, ul);
        uniRow.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
        Ui.add(sheet, uniRow, 18);
        uniRow.setOnClickListener(v -> pickUni(base -> { chosenBase = base; logoSlot.removeAllViews(); logoSlot.addView(Ui.uniLogo(this, base, uniLabel(base), 30)); uniTxt.setText(uniLabel(base)); uniTxt.setTextColor(Ui.INK); }));

        final Ui.Field user = new Ui.Field(this, R.drawable.i_person, "اسم المستخدم الجامعي", Ui.USER);
        final Ui.Field pass = new Ui.Field(this, R.drawable.i_lock, "كلمة المرور", Ui.PASS);
        if (st.get("lastUser") != null && last != null) user.e.setText(st.get("lastUser"));
        Ui.add(sheet, user, 10);
        Ui.add(sheet, pass, 10);
        final TextView err = Ui.tv(this, msg == null ? "" : msg, 13, Ui.DANGER, false);
        err.setVisibility(msg == null ? View.GONE : View.VISIBLE);
        Ui.add(sheet, err, 10);
        final TextView go = Ui.button(this, "دخول", true);
        Ui.add(sheet, go, 14);

        LinearLayout priv = Ui.row(this);
        priv.setGravity(Gravity.CENTER);
        priv.addView(Ui.icon(this, R.drawable.i_lock, Ui.MUTED, 14));
        TextView pt = Ui.tv(this, "كلمة المرور تروح لموقع جامعتك مباشرة، ولا تنحفظ", 12, Ui.MUTED, false);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
        pl.setMarginStart(Ui.dp(this, 6));
        priv.addView(pt, pl);
        Ui.add(sheet, priv, 14);
        final TextView alt = Ui.tv(this, "لو الدخول العادي ما اشتغل جرّب الدخول البديل بـ Moodle Mobile", 12, Ui.ACCENT, true);
        alt.setGravity(Gravity.CENTER);
        alt.setOnClickListener(v -> {
            altLogin = !altLogin;
            alt.setText((altLogin ? "✓ " : "") + L.t("لو الدخول العادي ما اشتغل جرّب الدخول البديل بـ Moodle Mobile"));
        });
        Ui.add(sheet, alt, 12);
        final TextView webLogin = Ui.tv(this, "مدخّل صح وما زبط؟ ادخل من صفحة الجامعة نفسها", 12, Ui.ACCENT, true);
        webLogin.setGravity(Gravity.CENTER);
        webLogin.setOnClickListener(v -> {
            if (chosenBase == null) { showErr(err, "اختر جامعتك أولاً"); return; }
            startWebLogin(Moodle.normalize(chosenBase));
        });
        Ui.add(sheet, webLogin, 10);
        col.addView(sheet, new LinearLayout.LayoutParams(-1, -2));

        go.setOnClickListener(v -> {
            final String base = chosenBase == null ? null : Moodle.normalize(chosenBase);
            final String u = user.e.getText().toString().trim(), pw = pass.e.getText().toString();
            if (base == null) { showErr(err, "اختر جامعتك أولاً"); return; }
            if (u.isEmpty() || pw.isEmpty()) { showErr(err, "اكتب اسم المستخدم وكلمة المرور"); return; }
            err.setVisibility(View.GONE);
            go.setText(L.t("جاري الدخول…"));
            go.setAlpha(0.7f);
            go.setEnabled(false);
            io.execute(() -> {
                Moodle m = new Moodle(st);
                try {
                    if (altLogin) m.loginToken(base, u, pw);
                    else {
                        try { m.login(base, u, pw); }
                        catch (Moodle.BadLogin e) {
                            // لو ما عرفنا صفحة الدخول العادية نجرب التوكن
                            if (e.getMessage() != null && e.getMessage().startsWith("ما قدرت أتعرف")) m.loginToken(base, u, pw); else throw e;
                        }
                    }
                    st.put("lastSite", base);
                    st.put("lastUser", Moodle.cleanUser(u));
                    st.register();
                    ui.post(() -> { mo = m; showMain(); });
                } catch (Exception e) {
                    final String w = Moodle.why(e);
                    final boolean blocked = e instanceof Moodle.Blocked;
                    ui.post(() -> { if (blocked) startWebLogin(base); showErr(err, w); go.setText(L.t("دخول")); go.setAlpha(1f); go.setEnabled(true); });
                }
            });
        });
        setContentView(root);
        Ui.rise(logo, 0);
        Ui.rise(name, 80);
        Ui.rise(tag, 140);
        Ui.rise(sheet, 200);
    }

    // الدخول من صفحة الجامعة (WebView) وبعدين بنكمل بالكوكيز
    void startWebLogin(String base) {
        startActivityForResult(new Intent(this, WebLoginActivity.class).putExtra("url", base), 88);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 88 || res != RESULT_OK || data == null) return;
        final String base = data.getStringExtra("base"), ck = data.getStringExtra("cookies"), ua = data.getStringExtra("ua");
        if (base == null || ck == null) return;
        io.execute(() -> {
            Moodle m = new Moodle(st);
            try {
                m.loginWithCookies(base, ck, ua);
                st.put("lastSite", base);
                st.register();
                ui.post(() -> { mo = m; showMain(); });
            } catch (Exception e) {
                final String w = Moodle.why(e);
                ui.post(() -> showLogin(w));
            }
        });
    }

    void showErr(TextView t, String s) { t.setText(L.t(s)); t.setVisibility(View.VISIBLE); Ui.rise(t, 0); }

    static final class Crash implements Thread.UncaughtExceptionHandler {
        final Store st;
        final Thread.UncaughtExceptionHandler prev;
        Crash(Store s, Thread.UncaughtExceptionHandler p) { st = s; prev = p; }
        @Override public void uncaughtException(Thread t, Throwable e) {
            try {
                java.io.StringWriter w = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(w));
                String t1 = w.toString();
                st.put("crash", "v" + st.ctx.getPackageManager().getPackageInfo(st.ctx.getPackageName(), 0).versionName + " · Android " + Build.VERSION.SDK_INT + " · " + Build.MODEL + "\n" + t1.substring(0, Math.min(t1.length(), 1800)));
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        }
    }

    String uniLabel(String base) {
        if (base == null) return L.t("اختر جامعتك");
        for (String[] u : Unis.all(this)) if (u[1].equals(base)) return L.t(u[0]);
        return base.replace("https://", "");
    }

    interface Pick { void on(String base); }

    void pickUni(final Pick cb) {
        LinearLayout c = Ui.col(this);
        c.addView(Ui.tv(this, "اختر جامعتك", 20, Ui.INK, true));
        final LinearLayout list = Ui.col(this);
        final Dialog[] dlg = new Dialog[1];
        for (String[] u : Unis.all(this)) {
            final String[] x = u;
            LinearLayout r = Ui.row(this);
            r.setBackground(Ui.ripple(this, Ui.CARD, 0x1A143326, 16));
            r.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
            r.addView(Ui.uniLogo(this, x[1], x[0], 42));
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, x[0], 15, Ui.INK, true));
            t.addView(Ui.tv(this, x[1].replace("https://", ""), 12, Ui.MUTED, false));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(this, 12));
            r.addView(t, tl);
            r.setOnClickListener(v -> { dlg[0].dismiss(); cb.on(x[1]); });
            Ui.add(list, r, 8);
        }
        final Ui.Field other = new Ui.Field(this, R.drawable.i_search, "جامعة أخرى: اكتب عنوان مودل", Ui.TEXT);
        other.e.setOnEditorActionListener((v, a, ev) -> {
            String s = Moodle.normalize(other.e.getText().toString());
            if (s != null) { dlg[0].dismiss(); cb.on(s); }
            return true;
        });
        other.e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        Ui.add(list, other, 14);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(this, 6);
        c.addView(sv, sl);
        dlg[0] = Ui.sheet(this, c);
        dlg[0].show();
    }

    // الشاشة الرئيسية
    void showMain() {
        if (st.get("acct") == null) st.register();
        io.execute(() -> { Update.check(this, false); ui.post(() -> { if (!isDestroyed()) { maybeUpdateDialog(false); } }); });
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.BG);
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Ui.dp(this, 104));
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        page = Ui.col(this);
        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        nav = Ui.row(this);
        nav.setBackground(Ui.rect(this, Ui.CARD, 30));
        nav.setElevation(Ui.dp(this, 10));
        nav.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        LayoutTransition lt = new LayoutTransition();
        lt.setDuration(220);
        nav.setLayoutTransition(lt);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        nl.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 16));
        root.addView(nav, nl);
        setContentView(root);
        buildNav();
        render(true);
    }

    void buildNav() {
        nav.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            boolean on = i == tab;
            LinearLayout it = Ui.row(this);
            it.setGravity(Gravity.CENTER);
            it.setBackground(on ? Ui.ripple(this, Ui.GREEN, 0x33FFFFFF, 22) : Ui.ripple(this, 0x00FFFFFF, Ui.dark ? 0x22FFFFFF : 0x22143326, 22));
            it.setPadding(Ui.dp(this, on ? 14 : 8), Ui.dp(this, 11), Ui.dp(this, on ? 14 : 8), Ui.dp(this, 11));
            it.addView(Ui.icon(this, TAB_ICONS[i], on ? Ui.TERRA : Ui.MUTED, 22));
            if (on) {
                TextView t = Ui.tv(this, TABS[i], 13, Ui.CREAM, true);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.setMarginStart(Ui.dp(this, 7));
                it.addView(t, tl);
            }
            it.setOnClickListener(v -> { if (tab != k) { tab = k; courseFilter = ""; buildNav(); render(false); scroll.scrollTo(0, 0); } });
            nav.addView(it, new LinearLayout.LayoutParams(on ? -2 : 0, -2, on ? 0 : 1));
        }
    }

    String[] keysFor(int t) {
        switch (t) {
            case 0: return new String[]{"events", "notifs", "courses"};
            case 1: return new String[]{"courses"};
            case 2: return new String[]{"events", "asg"};
            case 3: return new String[]{"grades"};
            default: return new String[]{};
        }
    }

    // واجبات بدون موعد بدها طلب لكل مادة، فما بنعيدها كثير
    static long maxAge(String k) { return k.equals("asg") ? 1800_000 : 300_000; }

    void render(boolean refresh) {
        final int my = ++gen;
        draw();
        final String[] keys = keysFor(tab);
        if (keys.length == 0) return;
        boolean stale = refresh;
        for (String k : keys) if (st.get("c_" + k) == null || System.currentTimeMillis() - st.getLong("t_" + k) > maxAge(k)) stale = true;
        if (!stale || skipNetwork) return;
        setLoading(true);
        io.execute(() -> {
            String problem = null;
            boolean expired = false;
            for (String k : keys) {
                if (k.equals("asg")) {
                    if (!refresh && st.get("c_asg") != null && System.currentTimeMillis() - st.getLong("t_asg") < maxAge(k)) continue;
                    ui.post(() -> { if (!isDestroyed() && my == gen) draw(); });   // الباقي جاهز، ما نستنى هاي
                }
                try {
                    String d = mo.fetch(k);
                    if (k.equals("events")) Reminders.schedule(this, d);
                    Widget.refresh(this);
                } catch (Moodle.Expired e) { expired = true; problem = Moodle.why(e); break; }
                catch (Exception e) {
                    if (!k.equals("asg")) { problem = Moodle.why(e); continue; }
                    if (st.get("c_asg") == null) st.put("c_asg", "{\"events\":[]}");
                    st.putLong("t_asg", System.currentTimeMillis());
                }
            }
            final String pr = problem;
            final boolean ex = expired;
            ui.post(() -> {
                if (isDestroyed()) return;
                setLoading(false);
                if (ex) { st.put("sesskey", null); st.put("tok", null); showLogin(pr); return; }
                long last = st.getLong("t_events");
                banner = pr == null ? null : pr + (last > 0 ? "  ·  " + L.t("آخر تحديث") + " " + Ui.fmt(last / 1000, "d MMM h:mm a") : "");
                if (my == gen) draw();
            });
        });
    }

    void setLoading(boolean on) {
        loading = on;
        if (spinner == null) return;
        spinner.animate().cancel();
        if (on) spinner.animate().rotationBy(36000).setDuration(60000).setInterpolator(new LinearInterpolator()).start();
        else spinner.setRotation(0);
    }

    // مكوّنات الصفحات
    void put(View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, top), Ui.dp(this, 16), 0);
        page.addView(v, lp);
    }

    View refreshBtn(boolean onDark) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.ripple(this, onDark ? 0x24F7F5F0 : Ui.CARD, 0x33E37850, 22));
        f.setElevation(onDark ? 0 : Ui.dp(this, 2));
        spinner = Ui.icon(this, R.drawable.i_refresh, onDark ? Ui.CREAM : Ui.ACCENT, 22);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER);
        f.addView(spinner, ip);
        f.setOnClickListener(v -> { if (!loading) render(true); });
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        return f;
    }

    // لو الإشعارات مقفلة التذكيرات ما رح توصل، فبننبّه الطالب
    View notifCard() {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null || nm.areNotificationsEnabled()) return null;
        } catch (Exception e) { return null; }
        LinearLayout c = Ui.card(this);
        c.addView(Ui.tv(this, "الإشعارات مقفلة", 15, Ui.DANGER, true));
        Ui.add(c, Ui.tv(this, "ما رح توصلك تذكيرات التسليم ولا تنبيهات الجديد. فعّلها من إعدادات الجوال.", 13, Ui.MUTED, false), 4);
        TextView b = Ui.button(this, "فتح الإعدادات", false);
        b.setOnClickListener(v -> {
            try {
                Intent i = Build.VERSION.SDK_INT >= 26 ? new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                        : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception ignored) { }
        });
        Ui.add(c, b, 10);
        return c;
    }

    View statusPill() {
        TextView t = Ui.tv(this, "  " + (banner == null ? "" : banner), 12, Ui.TERRA_D, true);
        t.setBackground(Ui.rect(this, 0x1FE37850, 20));
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        return t;
    }

    void pageTitle(String title, String sub) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 22), 0, 0);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, title, 28, Ui.INK, true));
        if (sub != null) { TextView s = Ui.tv(this, sub, 13, Ui.MUTED, false); t.addView(s); Ui.margin(s, 0, 4, 0, 0); }
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(refreshBtn(false));
        put(r, 8);
        if (banner != null) put(statusPill(), 8);
    }

    JSONArray cached(String key, String field) {
        try {
            String s = st.get("c_" + key);
            if (s == null) return null;
            if (field == null) return new JSONArray(s);
            JSONArray a = new JSONObject(s).optJSONArray(field);
            return a == null ? new JSONArray() : a;
        } catch (Exception e) { return null; }
    }

    void open(String url) {
        if (url == null || url.isEmpty()) return;
        startActivity(new Intent(this, WebActivity.class).putExtra("url", url));
    }

    void tool(String t) { startActivity(new Intent(this, ToolActivity.class).putExtra("tool", t)); }

    View emptyState(String title, String sub) {
        LinearLayout c = Ui.col(this);
        c.setGravity(Gravity.CENTER);
        c.setPadding(0, Ui.dp(this, 40), 0, Ui.dp(this, 20));
        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 40));
        ImageView ic = Ui.icon(this, R.drawable.i_check, Ui.ACCENT, 36);
        ring.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36), Gravity.CENTER));
        c.addView(ring, new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 80)));
        TextView t = Ui.tv(this, title, 17, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        Ui.add(c, t, 14);
        if (sub != null) {
            TextView s = Ui.tv(this, sub, 13, Ui.MUTED, false);
            s.setGravity(Gravity.CENTER);
            Ui.add(c, s, 4);
        }
        return c;
    }

    void animateIn() {
        for (int i = 0; i < Math.min(page.getChildCount(), 9); i++) Ui.rise(page.getChildAt(i), i * 45);
    }

    // الرسم
    void draw() {
        page.removeAllViews();
        spinner = null;
        try {
            switch (tab) {
                case 0: drawToday(); break;
                case 1: drawCourses(); break;
                case 2: drawEvents(); break;
                case 3: drawGrades(); break;
                default: drawMore();
            }
        } catch (Exception e) {
            put(emptyState("تعذّر عرض البيانات", "اضغط زر التحديث"), 20);
        }
        if (loading && spinner != null) setLoading(true);
        animateIn();
    }

    String first(String full) {
        if (full == null || full.trim().isEmpty()) return L.t("طالب");
        return full.trim().split("\\s+")[0];
    }

    String greeting() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return L.t(h < 12 ? "صباح الخير" : h < 18 ? "مساء الخير" : "مساء النور");
    }

    // اليوم
    void drawToday() {
        FrameLayout hero = new FrameLayout(this);
        float r = Ui.dp(this, 32);
        GradientDrawable g = Ui.rect(this, Ui.GREEN, 0);
        g.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        hero.setBackground(g);
        hero.setClipToOutline(true);
        hero.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout hc = Ui.col(this);
        hc.setPadding(Ui.dp(this, 20), Ui.dp(this, 44), Ui.dp(this, 20), Ui.dp(this, 70));
        LinearLayout top = Ui.row(this);
        TextView av = Ui.tv(this, first(st.get("name")).substring(0, 1), 18, Ui.GREEN, true);
        av.setGravity(Gravity.CENTER);
        av.setBackground(Ui.rect(this, Ui.TERRA, 22));
        top.addView(av, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout tt = Ui.col(this);
        tt.addView(Ui.tv(this, greeting() + (L.rtl ? "،" : ","), 13, 0xFFB9CBC1, false));
        tt.addView(Ui.tv(this, first(st.get("name")), 22, Ui.CREAM, true));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        top.addView(tt, tl);
        top.addView(refreshBtn(true));
        hc.addView(top);
        TextView date = Ui.tv(this, Ui.fmt(System.currentTimeMillis() / 1000, "EEEE، d MMMM"), 13, Ui.TERRA, true);
        Ui.add(hc, date, 18);
        hero.addView(hc);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        page.addView(hero, hp);

        JSONArray ev = split(cached("events", "events"), false), nt = cached("notifs", "notifications"), cs = cached("courses", "courses");
        final boolean evNull = cached("events", "events") == null;
        int lateN = split(cached("events", "events"), true).length();
        int unread = 0;
        for (int i = 0; nt != null && i < nt.length(); i++) if (!nt.optJSONObject(i).optBoolean("read")) unread++;

        final JSONObject upd = Update.available(this);
        // الأرقام فوق
        LinearLayout stats = Ui.row(this);
        stats.setGravity(Gravity.CENTER);
        String[][] sx = {{String.valueOf(cs == null ? 0 : cs.length()), "مواد"}, {String.valueOf(ev.length()), "مهام قادمة"}, {String.valueOf(unread), "إشعارات جديدة"}};
        for (int i = 0; i < 3; i++) {
            LinearLayout c = Ui.card(this);
            c.setGravity(Gravity.CENTER);
            c.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
            TextView n = Ui.tv(this, sx[i][0], 24, i == 2 && unread > 0 ? Ui.TERRA_D : Ui.ACCENT, true);
            n.setGravity(Gravity.CENTER);
            c.addView(n);
            TextView l = Ui.tv(this, sx[i][1], 12, Ui.MUTED, false);
            l.setGravity(Gravity.CENTER);
            c.addView(l);
            Ui.margin(l, 0, 4, 0, 0);
            Ui.weight(stats, c, 1, i == 2 ? 0 : 10);
        }
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(Ui.dp(this, 16), -Ui.dp(this, 46), Ui.dp(this, 16), 0);
        page.addView(stats, sp);
        if (banner != null) put(statusPill(), 12);
        if (upd != null) put(updateCard(upd), 12);
        View nc = notifCard();
        if (nc != null) put(nc, 12);

        if (evNull) { if (banner != null) put(emptyState("تعذّر جلب المهام", "اضغط تحديث للمحاولة"), 10); else put(Ui.skeleton(this, 3), 22); return; }

        if (lateN > 0) {
            LinearLayout w = Ui.card(this);
            w.setOrientation(LinearLayout.HORIZONTAL);
            w.setGravity(Gravity.CENTER_VERTICAL);
            w.addView(Ui.tv(this, L.f("عندك {0} واجب فاتك تسليمه", lateN), 14, Ui.DANGER, true), new LinearLayout.LayoutParams(0, -2, 1));
            w.addView(Ui.chip(this, L.t("عرض"), Ui.DANGER, (Ui.DANGER & 0x00FFFFFF) | 0x1F000000));
            w.setOnClickListener(v -> { tab = 2; taskView = 1; buildNav(); render(false); });
            put(w, 18);
        }

        // الموعد الأقرب
        put(sectionTitle("الأقرب تسليماً", null), 24);
        if (ev.length() == 0) put(emptyState("ما عندك مهام قريبة", "استمتع بوقتك، وبنذكّرك أول ما يظهر شي"), 4);
        else put(heroDeadline(ev.optJSONObject(0)), 10);
        for (int i = 1; i < Math.min(4, ev.length()); i++) put(eventRow(ev.optJSONObject(i)), 10);
        if (ev.length() > 4) {
            TextView more = Ui.button(this, L.f("كل المهام ({0})", ev.length()), false);
            more.setOnClickListener(v -> { tab = 2; buildNav(); render(false); });
            put(more, 12);
        }

        // الإشعارات
        if (nt != null && nt.length() > 0) {
            put(sectionTitle("آخر الإشعارات", unread > 0 ? L.f("{0} جديد", unread) : null), 26);
            for (int i = 0; i < Math.min(5, nt.length()); i++) put(notifRow(nt.optJSONObject(i)), 10);
        }
    }

    View sectionTitle(String t, String chip) {
        LinearLayout r = Ui.row(this);
        r.addView(Ui.tv(this, t, 18, Ui.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (chip != null) r.addView(Ui.chip(this, chip, Ui.WHITE, Ui.TERRA_D));
        return r;
    }

    View heroDeadline(final JSONObject e) {
        long ts = e.optLong("timesort");
        long d = Math.max(0, ts - System.currentTimeMillis() / 1000);
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.ripple(this, Ui.CARD, 0x1A143326, 24));
        c.setElevation(Ui.dp(this, 3));
        c.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        int col = Ui.urgency(ts);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.chip(this, d == 0 ? "انتهى الموعد" : "الأقرب", Ui.WHITE, col));
        c.addView(top);
        TextView title = Ui.tv(this, android.text.Html.fromHtml(e.optString("name")).toString(), 18, Ui.INK, true);
        Ui.add(c, title, 12);
        JSONObject co = e.optJSONObject("course");
        if (co != null) Ui.add(c, Ui.tv(this, co.optString("fullname"), 13, Ui.MUTED, false), 4);
        LinearLayout tiles = Ui.row(this);
        long[] v = {d / 86400, (d % 86400) / 3600, (d % 3600) / 60};
        String[] lb = {"يوم", "ساعة", "دقيقة"};
        for (int i = 0; i < 3; i++) {
            LinearLayout t = Ui.col(this);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.rect(this, (col & 0x00FFFFFF) | 0x1A000000, 16));
            t.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 10));
            TextView n = Ui.tv(this, String.valueOf(v[i]), 28, col, true);
            n.setGravity(Gravity.CENTER);
            t.addView(n);
            TextView l = Ui.tv(this, lb[i], 12, Ui.MUTED, false);
            l.setGravity(Gravity.CENTER);
            t.addView(l);
            Ui.margin(l, 0, 2, 0, 0);
            Ui.weight(tiles, t, 1, i == 2 ? 0 : 10);
        }
        Ui.add(c, tiles, 16);
        Ui.add(c, Ui.tv(this, Ui.fmt(ts, "EEEE d MMMM، HH:mm"), 13, Ui.INK, true), 12);
        c.setOnClickListener(x -> taskSheet(e));
        return c;
    }

    View eventRow(final JSONObject e) {
        long ts = e.optLong("timesort");
        boolean isLate = ts > 0 && ts < System.currentTimeMillis() / 1000;
        int col = ts <= 0 ? Ui.ACCENT : isLate ? Ui.DANGER : Ui.urgency(ts);
        LinearLayout c = Ui.card(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        View rail = new View(this);
        rail.setBackground(Ui.rect(this, col, 3));
        c.addView(rail, new LinearLayout.LayoutParams(Ui.dp(this, 5), Ui.dp(this, 46)));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, android.text.Html.fromHtml(e.optString("name")).toString(), 15, Ui.INK, true));
        JSONObject co = e.optJSONObject("course");
        if (co != null) { TextView s = Ui.tv(this, co.optString("fullname"), 12, Ui.MUTED, false); t.addView(s); Ui.margin(s, 0, 3, 0, 0); }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12)); tl.setMarginEnd(Ui.dp(this, 8));
        if (ts > 0) { TextView when = Ui.tv(this, Ui.fmt(ts, "EEE d MMM، h:mm a"), 11, Ui.MUTED, false); t.addView(when); Ui.margin(when, 0, 3, 0, 0); }
        c.addView(t, tl);
        c.addView(Ui.chip(this, ts <= 0 ? "بدون موعد" : isLate ? Ui.ago(ts) : Ui.rel(ts), col, (col & 0x00FFFFFF) | 0x1F000000));
        c.setOnClickListener(x -> taskSheet(e));
        return c;
    }

    View notifRow(final JSONObject o) {
        boolean unread = !o.optBoolean("read");
        LinearLayout c = Ui.card(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(Ui.rect(this, unread ? 0x1FE37850 : Ui.SAND, 20));
        ic.addView(Ui.icon(this, R.drawable.i_bell, unread ? Ui.TERRA_D : Ui.MUTED, 20), new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        c.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, android.text.Html.fromHtml(o.optString("subject")).toString(), 14, Ui.INK, unread));
        TextView s = Ui.tv(this, Ui.fmt(o.optLong("timecreated"), "d MMMM، HH:mm"), 12, Ui.MUTED, false);
        t.addView(s);
        Ui.margin(s, 0, 3, 0, 0);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        c.addView(t, tl);
        c.setOnClickListener(x -> open(o.optString("contexturl")));
        return c;
    }

    // إما القادمة بس أو الفايتة بس (الفايتة الأحدث أول)
    JSONArray split(JSONArray ev, boolean late) {
        JSONArray o = new JSONArray();
        long now = System.currentTimeMillis() / 1000;
        if (ev == null) return o;
        if (late) { for (int i = ev.length() - 1; i >= 0; i--) if (ev.optJSONObject(i).optLong("timesort") < now && !st.isDone(Store.evKey(ev.optJSONObject(i)))) o.put(ev.optJSONObject(i)); }
        else for (int i = 0; i < ev.length(); i++) if (ev.optJSONObject(i).optLong("timesort") >= now && !st.isDone(Store.evKey(ev.optJSONObject(i)))) o.put(ev.optJSONObject(i));
        return o;
    }

    JSONArray doneList(JSONArray ev) {
        JSONArray o = new JSONArray();
        for (int i = ev == null ? -1 : ev.length() - 1; i >= 0; i--) if (st.isDone(Store.evKey(ev.optJSONObject(i)))) o.put(ev.optJSONObject(i));
        return o;
    }

    void afterDoneChange() {
        Reminders.schedule(this, st.get("c_events") == null ? "{}" : st.get("c_events"));
        Widget.refresh(this);
        render(false);
    }

    void remindAt(JSONObject e, long at) {
        String key = Store.evKey(e);
        Reminders.set(this, at, (key + "snz" + at).hashCode(), new Intent(this, AlarmReceiver.class).setAction("remind")
                .putExtra("t", L.t("تذكير")).putExtra("x", e.optString("name")).putExtra("id", (key + "snz" + at).hashCode()).putExtra("key", key));
        android.widget.Toast.makeText(this, L.t("تمام، رح أذكّرك"), android.widget.Toast.LENGTH_SHORT).show();
    }

    // نافذة المهمة: فتح، تسليم، تم، تذكير
    void taskSheet(final JSONObject e) {
        final String key = Store.evKey(e);
        final boolean done = st.isDone(key);
        final long ts = e.optLong("timesort");
        final boolean isLate = ts > 0 && ts < System.currentTimeMillis() / 1000;
        final String url = e.optString("url");
        LinearLayout c = Ui.col(this);
        c.addView(Ui.tv(this, android.text.Html.fromHtml(e.optString("name")).toString(), 18, Ui.INK, true));
        JSONObject co = e.optJSONObject("course");
        if (co != null) Ui.add(c, Ui.tv(this, co.optString("fullname"), 13, Ui.MUTED, false), 4);
        Ui.add(c, Ui.tv(this, ts <= 0 ? L.t("بدون موعد تسليم") : Ui.fmt(ts, "EEEE d MMMM، h:mm a") + "  ·  " + (isLate ? Ui.ago(ts) : Ui.rel(ts)), 13, isLate ? Ui.DANGER : Ui.ACCENT, true), 8);
        final Dialog[] d = new Dialog[1];
        if (url.contains("/mod/assign/") && !done) {
            TextView sb = Ui.button(this, "سلّم من الجوال", true);
            sb.setOnClickListener(v -> { d[0].dismiss(); open(url + (url.contains("?") ? "&" : "?") + "action=editsubmission"); });
            Ui.add(c, sb, 16);
        }
        TextView ob = Ui.button(this, "فتح في المتصفح الداخلي", false);
        ob.setOnClickListener(v -> { d[0].dismiss(); open(url); });
        Ui.add(c, ob, 10);
        TextView db = Ui.button(this, done ? "رجّعها للقائمة" : "تم ✓ خلّصتها", false);
        db.setOnClickListener(v -> { d[0].dismiss(); st.setDone(key, !done); afterDoneChange(); });
        Ui.add(c, db, 10);
        if (!done && !isLate) {
            Ui.add(c, Ui.tv(this, "ذكّرني", 13, Ui.MUTED, true), 16);
            LinearLayout rr = Ui.row(this);
            String[] lb = {"بعد ساعة", "الليلة 8م", "بكرة 8ص"};
            for (int i = 0; i < 3; i++) {
                final int k = i;
                TextView t = Ui.tv(this, lb[i], 13, Ui.INK, true);
                t.setGravity(Gravity.CENTER);
                t.setBackground(Ui.ripple(this, Ui.SAND, 0x1A143326, 12));
                t.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
                t.setOnClickListener(v -> {
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    long at;
                    if (k == 0) at = System.currentTimeMillis() + 3600_000L;
                    else {
                        cal.set(java.util.Calendar.HOUR_OF_DAY, k == 1 ? 20 : 8); cal.set(java.util.Calendar.MINUTE, 0); cal.set(java.util.Calendar.SECOND, 0);
                        if (k == 2 || cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
                        at = cal.getTimeInMillis();
                    }
                    d[0].dismiss();
                    remindAt(e, at);
                });
                Ui.weight(rr, t, 1, k == 2 ? 0 : 8);
            }
            Ui.add(c, rr, 8);
        }
        d[0] = Ui.sheet(this, c);
        d[0].show();
    }

    // المهام
    void drawEvents() {
        pageTitle("المهام", "مرتبة حسب الأقرب، وتذكير قبل بيوم وبساعتين");
        JSONArray all = cached("events", "events");
        if (all == null) { if (banner != null) put(emptyState("تعذّر جلب المهام", "اضغط تحديث للمحاولة"), 10); else put(Ui.skeleton(this, 4), 18); return; }
        final JSONArray open = split(all, false), late = split(all, true), dn = doneList(all), nd = new JSONArray(), asg = cached("asg", "events");
        for (int i = 0; asg != null && i < asg.length(); i++) (st.isDone(Store.evKey(asg.optJSONObject(i))) ? dn : nd).put(asg.optJSONObject(i));
        put(seg(new String[]{L.f("متاحة ({0})", open.length() + nd.length()), L.f("فاتها ({0})", late.length()), L.f("منجزة ({0})", dn.length())}, taskView,
                i -> { taskView = i; render(false); }), 14);
        if (taskView == 2) {
            if (dn.length() == 0) { put(emptyState("ما في واجبات منجزة", "اضغط على أي واجب واختر «تم» لتنقله هون"), 10); return; }
            for (int i = 0; i < dn.length(); i++) put(eventRow(dn.optJSONObject(i)), 10);
            return;
        }
        if (taskView == 1) {
            if (late.length() == 0) { put(emptyState("ما في واجبات فائتة", "ما فاتك شي في آخر 45 يوم ✓"), 10); return; }
            put(Ui.tv(this, "واجبات انتهى موعدها ولسا ما انسلّمت. افتحها وشوف إذا بقي مجال للتسليم المتأخر.", 12, Ui.MUTED, false), 4);
            for (int i = 0; i < late.length(); i++) put(eventRow(late.optJSONObject(i)), 10);
            return;
        }
        JSONArray ev = open;
        if (ev.length() + nd.length() == 0) { put(emptyState("ما في واجبات متاحة للتسليم", "كل شي تمام ✓"), 10); return; }
        Map<String, JSONArray> groups = new LinkedHashMap<>();
        for (String k : new String[]{"اليوم", "غداً", "هذا الأسبوع", "لاحقاً"}) groups.put(k, new JSONArray());
        for (int i = 0; i < ev.length(); i++) groups.get(Ui.bucket(ev.optJSONObject(i).optLong("timesort"))).put(ev.optJSONObject(i));
        for (Map.Entry<String, JSONArray> g : groups.entrySet()) {
            if (g.getValue().length() == 0) continue;
            LinearLayout h = Ui.row(this);
            boolean isLate = false;
            h.addView(Ui.tv(this, g.getKey(), 15, isLate ? Ui.DANGER : Ui.ACCENT, true));
            h.addView(Ui.chip(this, String.valueOf(g.getValue().length()), Ui.MUTED, Ui.SAND));
            Ui.margin(h.getChildAt(1), 8, 0, 0, 0);
            put(h, 22);
            for (int i = 0; i < g.getValue().length(); i++) put(eventRow(g.getValue().optJSONObject(i)), 10);
        }
        if (nd.length() > 0) {
            LinearLayout h = Ui.row(this);
            h.addView(Ui.tv(this, "بدون موعد تسليم", 15, Ui.ACCENT, true));
            h.addView(Ui.chip(this, String.valueOf(nd.length()), Ui.MUTED, Ui.SAND));
            Ui.margin(h.getChildAt(1), 8, 0, 0, 0);
            put(h, 22);
            for (int i = 0; i < nd.length(); i++) put(eventRow(nd.optJSONObject(i)), 10);
        }
    }

    // المواد
    void drawCourses() {
        JSONArray cs = cached("courses", "courses");
        pageTitle("موادي", cs == null ? null : L.f("{0} مادة هذا الفصل", cs.length()));
        if (cs == null) { put(Ui.skeleton(this, 4), 18); return; }
        final Ui.Field q = new Ui.Field(this, R.drawable.i_search, "ابحث في موادك", Ui.TEXT);
        q.e.setText(courseFilter);
        put(q, 14);
        final LinearLayout holder = Ui.col(this);
        put(holder, 12);
        fillCourses(holder, cs);
        q.e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { courseFilter = e.toString(); fillCourses(holder, cached("courses", "courses")); }
        });
    }

    void fillCourses(LinearLayout h, JSONArray cs) {
        h.removeAllViews();
        int n = 0;
        for (int i = 0; cs != null && i < cs.length(); i++) {
            final JSONObject c = cs.optJSONObject(i);
            String name = android.text.Html.fromHtml(c.optString("fullname")).toString();
            if (!courseFilter.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(courseFilter.toLowerCase(Locale.ROOT))) continue;
            LinearLayout card = Ui.card(this);
            LinearLayout top = Ui.row(this);
            top.addView(Ui.badge(this, name, 48));
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, name, 15, Ui.INK, true));
            String sn = c.optString("shortname");
            if (!sn.isEmpty() && !sn.equals(name)) { TextView s = Ui.tv(this, sn, 12, Ui.MUTED, false); t.addView(s); Ui.margin(s, 0, 3, 0, 0); }
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(this, 12));
            top.addView(t, tl);
            FrameLayout nb = new FrameLayout(this);
            nb.setBackground(Ui.ripple(this, Ui.SAND, 0x33E37850, 18));
            nb.addView(Ui.icon(this, R.drawable.i_edit, Ui.ACCENT, 18), new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
            nb.setOnClickListener(v -> startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "notes")
                    .putExtra("course", c.optString("id")).putExtra("name", name)));
            top.addView(nb, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
            card.addView(top);
            if (c.has("progress") && !c.isNull("progress")) {
                double pr = c.optDouble("progress");
                LinearLayout pr2 = Ui.row(this);
                pr2.addView(new Ui.Bar(this, (float) (pr / 100), Ui.PALETTE[Math.abs(name.hashCode()) % Ui.PALETTE.length]),
                        new LinearLayout.LayoutParams(0, Ui.dp(this, 7), 1));
                TextView pt = Ui.tv(this, Math.round(pr) + "%", 12, Ui.MUTED, true);
                LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
                pl.setMarginStart(Ui.dp(this, 10));
                pr2.addView(pt, pl);
                Ui.add(card, pr2, 14);
            }
            card.setOnClickListener(v -> startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "course")
                    .putExtra("course", c.optString("id")).putExtra("name", name)));
            Ui.add(h, card, n == 0 ? 0 : 10);
            n++;
        }
        if (n == 0) h.addView(emptyState("ما لقيت مواد", courseFilter.isEmpty() ? null : "جرّب كلمة ثانية"));
    }

    // الدرجات
    void drawGrades() {
        JSONArray g = cached("grades", null);
        pageTitle("الدرجات", g == null ? null : L.f("{0} مادة", g.length()));
        if (g == null) { put(Ui.skeleton(this, 4), 18); return; }
        LinearLayout calc = Ui.row(this);
        calc.setBackground(Ui.ripple(this, Ui.GREEN, 0x33FFFFFF, 20));
        calc.setElevation(Ui.dp(this, 3));
        calc.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(Ui.rect(this, 0x26E37850, 22));
        ic.addView(Ui.icon(this, R.drawable.i_calc, Ui.TERRA, 22), new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        calc.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, "حاسبة المعدل", 16, Ui.CREAM, true));
        TextView s = Ui.tv(this, "للفصل وللتراكمي، بمقياس جامعتك", 12, 0xFFB9CBC1, false);
        t.addView(s);
        Ui.margin(s, 0, 3, 0, 0);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        calc.addView(t, tl);
        calc.addView(Ui.icon(this, R.drawable.i_chev, Ui.TERRA, 20));
        calc.setOnClickListener(v -> tool("gpa"));
        put(calc, 16);
        if (g.length() == 0) { put(emptyState("ما لقيت درجات معروضة", "ممكن موقع جامعتك ما بيعرضها هون"), 10); return; }
        for (int i = 0; i < g.length(); i++) {
            final JSONObject o = g.optJSONObject(i);
            LinearLayout c = Ui.card(this);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.addView(Ui.badge(this, o.optString("c"), 40));
            TextView n = Ui.tv(this, o.optString("c"), 15, Ui.INK, true);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1);
            nl.setMarginStart(Ui.dp(this, 12)); nl.setMarginEnd(Ui.dp(this, 8));
            c.addView(n, nl);
            String gr = o.optString("g");
            int col = gradeColor(gr);
            c.addView(Ui.chip(this, gr.isEmpty() || gr.equals("-") ? "—" : gr, col, (col & 0x00FFFFFF) | 0x1F000000));
            c.setOnClickListener(v -> {
                String cid = Moodle.find(o.optString("u"), "[?&]id=(\\d+)");
                if (cid != null) startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "cgrades").putExtra("course", cid).putExtra("name", o.optString("c")));
                else open(o.optString("u"));
            });
            put(c, 10);
        }
    }

    int gradeColor(String g) {
        try {
            double v = Double.parseDouble(g.replaceAll("[^0-9.]", ""));
            if (g.contains("%") || v > 10) return v >= 80 ? Ui.OK : v >= 60 ? Ui.WARN : Ui.DANGER;
            return Ui.ACCENT;
        } catch (Exception e) { return Ui.MUTED; }
    }


    interface Seg { void on(int i); }

    // شريط خيارات
    View seg(String[] labels, int sel, final Seg p) {
        final LinearLayout r = Ui.row(this);
        r.setBackground(Ui.rect(this, Ui.SAND, 14));
        r.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            TextView t = Ui.tv(this, labels[i], 13, i == sel ? Ui.WHITE : Ui.INK, true);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(this, 38));
            if (i == sel) t.setBackground(Ui.rect(this, Ui.dark ? Ui.GREEN2 : Ui.GREEN, 11));
            t.setOnClickListener(v -> {
                for (int j = 0; j < r.getChildCount(); j++) {
                    TextView o = (TextView) r.getChildAt(j);
                    o.setBackground(null);
                    o.setTextColor(Ui.INK);
                }
                ((TextView) v).setBackground(Ui.rect(this, Ui.dark ? Ui.GREEN2 : Ui.GREEN, 11));
                ((TextView) v).setTextColor(Ui.WHITE);
                p.on(k);
            });
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return r;
    }

    View updateCard(JSONObject u) {
        LinearLayout c = Ui.row(this);
        c.setBackground(Ui.ripple(this, Ui.TERRA_D, 0x33FFFFFF, 20));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        c.addView(Ui.icon(this, R.drawable.i_bolt, Ui.WHITE, 24));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, L.f("تحديث جديد متوفر · {0}", u.optString("versionName")), 15, Ui.WHITE, true));
        String nt = u.optString(L.rtl ? "notes_ar" : "notes_en");
        if (!nt.isEmpty()) { TextView s = Ui.tv(this, nt, 12, 0xFFFFE3D8, false); t.addView(s); Ui.margin(s, 0, 3, 0, 0); }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        c.addView(t, tl);
        c.addView(Ui.tv(this, "تنزيل", 14, Ui.WHITE, true));
        c.setOnClickListener(v -> Update.download(this, u));
        return c;
    }

    // نافذة التحديث: مرة وحدة لكل نسخة، وإذا إجباري ما بتتسكّر
    void maybeUpdateDialog(boolean always) {
        final JSONObject u = Update.available(this);
        if (u == null) return;
        final boolean must = Update.mandatory(this);
        int vc = u.optInt("versionCode");
        if (!always && !must && st.getLong("upd_shown") == vc) return;
        st.putLong("upd_shown", vc);
        LinearLayout c = Ui.col(this);
        c.addView(Ui.tv(this, must ? "تحديث مطلوب" : "في تحديث جديد", 20, Ui.INK, true));
        Ui.add(c, Ui.tv(this, L.f("النسخة {0}", u.optString("versionName")), 13, Ui.TERRA_D, true), 4);
        String nt = u.optString(L.rtl ? "notes_ar" : "notes_en");
        if (!nt.isEmpty()) Ui.add(c, Ui.tv(this, nt, 14, Ui.INK, false), 12);
        if (must) Ui.add(c, Ui.tv(this, "لازم تحدّث التطبيق عشان يكمل شغله", 13, Ui.DANGER, false), 10);
        final Dialog[] d = new Dialog[1];
        TextView go = Ui.button(this, "تنزيل الآن", true);
        go.setOnClickListener(v -> { Update.download(this, u); if (!must) d[0].dismiss(); });
        Ui.add(c, go, 16);
        if (!must) {
            TextView later = Ui.button(this, "لاحقاً", false);
            later.setOnClickListener(v -> d[0].dismiss());
            Ui.add(c, later, 8);
        }
        d[0] = Ui.sheet(this, c);
        if (must) { d[0].setCancelable(false); d[0].setCanceledOnTouchOutside(false); }
        d[0].show();
    }

    // المزيد
    void drawMore() {
        FrameLayout hero = new FrameLayout(this);
        float r = Ui.dp(this, 32);
        GradientDrawable gd = Ui.rect(this, Ui.GREEN, 0);
        gd.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        hero.setBackground(gd);
        hero.setClipToOutline(true);
        hero.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout hc = Ui.row(this);
        hc.setPadding(Ui.dp(this, 20), Ui.dp(this, 46), Ui.dp(this, 20), Ui.dp(this, 30));
        String nm = st.get("name") == null ? L.t("طالب") : st.get("name");
        TextView av = Ui.tv(this, first(nm).substring(0, 1), 24, Ui.GREEN, true);
        av.setGravity(Gravity.CENTER);
        av.setBackground(Ui.rect(this, Ui.TERRA, 32));
        hc.addView(av, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, nm, 19, Ui.CREAM, true));
        TextView u = Ui.tv(this, uniLabel(st.get("base")), 13, Ui.TERRA, false);
        t.addView(u);
        Ui.margin(u, 0, 4, 0, 0);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 14));
        hc.addView(t, tl);
        hero.addView(hc);
        page.addView(hero, new LinearLayout.LayoutParams(-1, -2));

        final JSONObject upd = Update.available(this);
        if (upd != null) put(updateCard(upd), 18);

        put(Ui.tv(this, "أدواتك", 18, Ui.INK, true), 24);
        String[][] items = {{"gpa", "حاسبة المعدل", "للفصل وللتراكمي"}, {"predict", "كم أحتاج؟", "توقّع الدرجة والمعدل"},
                {"countdown", "عدّاد الامتحانات", "كم باقي لكل امتحان"}, {"notes", "الملاحظات", "لكل مادة على حدة"},
                {"search", "بحث بدون نت", "في كل المحفوظ"},
                {"calendar", "تقويم الواجبات", "الشهر كله بنظرة"}, {"ann", "إعلانات المواد", "من منتدى كل مادة"}};
        int[] ics = {R.drawable.i_calc, R.drawable.i_bolt, R.drawable.i_timer, R.drawable.i_edit, R.drawable.i_search, R.drawable.i_tasks, R.drawable.i_bell};
        for (int i = 0; i < items.length; i += 2) {
            LinearLayout rw = Ui.row(this);
            for (int j = 0; j < 2; j++) {
                if (i + j >= items.length) { rw.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1)); continue; }
                final String k = items[i + j][0];
                LinearLayout c = Ui.card(this);
                int col = Ui.PALETTE[(i + j) % Ui.PALETTE.length];
                FrameLayout ic = new FrameLayout(this);
                ic.setBackground(Ui.rect(this, (col & 0x00FFFFFF) | 0x24000000, 14));
                ic.addView(Ui.icon(this, ics[i + j], col, 22), new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
                c.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
                TextView tt = Ui.tv(this, items[i + j][1], 15, Ui.INK, true);
                Ui.add(c, tt, 12);
                Ui.add(c, Ui.tv(this, items[i + j][2], 12, Ui.MUTED, false), 3);
                c.setOnClickListener(v -> tool(k));
                Ui.weight(rw, c, 1, j == 1 ? 0 : 10);
            }
            put(rw, 10);
        }

        put(Ui.tv(this, "حساباتي", 18, Ui.INK, true), 24);
        LinearLayout ac = Ui.card(this);
        JSONArray accts = st.accounts();
        final String curId = st.get("acct");
        for (int i = 0; i < accts.length(); i++) {
            final JSONObject a = accts.optJSONObject(i);
            final String id = a.optString("id");
            LinearLayout ar = Ui.row(this);
            ar.setBackground(Ui.ripple(this, Ui.CARD, 0x1A143326, 14));
            ar.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            String lab = a.optString("label").isEmpty() ? L.t("طالب") : a.optString("label");
            ar.addView(Ui.uniLogo(this, a.optString("base"), lab, 40));
            LinearLayout tx = Ui.col(this);
            tx.addView(Ui.tv(this, lab, 14, Ui.INK, true));
            TextView us = Ui.tv(this, uniLabel(a.optString("base")), 12, Ui.MUTED, false);
            tx.addView(us);
            LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, -2, 1);
            xl.setMarginStart(Ui.dp(this, 12));
            ar.addView(tx, xl);
            if (id.equals(curId)) ar.addView(Ui.chip(this, L.t("الحالي"), Ui.WHITE, Ui.dark ? Ui.GREEN2 : Ui.GREEN));
            else ar.setOnClickListener(v -> { st.switchTo(id); mo = new Moodle(st); banner = null; tab = 0; showMain(); });
            Ui.add(ac, ar, i == 0 ? 0 : 2);
        }
        TextView addA = Ui.tv(this, "＋ إضافة حساب", 14, Ui.ACCENT, true);
        addA.setOnClickListener(v -> { st.beginAdd(); mo = null; banner = null; showLogin(null); });
        Ui.add(ac, addA, accts.length() == 0 ? 0 : 12);
        put(ac, 10);

        final String crash = st.get("crash");
        if (crash != null) {
            LinearLayout cc = Ui.card(this);
            cc.addView(Ui.tv(this, "التطبيق وقف فجأة آخر مرة", 15, Ui.DANGER, true));
            Ui.add(cc, Ui.tv(this, "انسخ التفاصيل وابعتها لنا عشان نصلّح المشكلة. ما فيها كلمة مرور ولا بياناتك.", 13, Ui.MUTED, false), 4);
            LinearLayout br = Ui.row(this);
            TextView cp = Ui.button(this, "نسخ التفاصيل", true);
            cp.setOnClickListener(v -> {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("crash", crash));
                android.widget.Toast.makeText(this, L.t("تم النسخ"), android.widget.Toast.LENGTH_SHORT).show();
            });
            TextView dm = Ui.button(this, "تجاهل", false);
            dm.setOnClickListener(v -> { st.put("crash", null); render(false); });
            Ui.weight(br, cp, 1, 10);
            Ui.weight(br, dm, 1, 0);
            Ui.add(cc, br, 10);
            put(cc, 24);
        }

        put(Ui.tv(this, "الإعدادات", 18, Ui.INK, true), 24);
        LinearLayout set = Ui.card(this);
        set.addView(Ui.tv(this, "المظهر", 13, Ui.MUTED, true));
        String th = st.get("theme") == null ? "auto" : st.get("theme");
        Ui.add(set, seg(new String[]{"تلقائي", "فاتح", "داكن"}, th.equals("auto") ? 0 : th.equals("light") ? 1 : 2, i -> {
            st.put("theme", i == 0 ? "auto" : i == 1 ? "light" : "dark");
            recreate();
        }), 8);
        TextView ll = Ui.tv(this, "اللغة", 13, Ui.MUTED, true);
        Ui.add(set, ll, 16);
        String lg = L.pref(this);
        Ui.add(set, seg(new String[]{"تلقائي", "العربية", "English"}, lg.equals("auto") ? 0 : lg.equals("ar") ? 1 : 2, i -> {
            st.put("lang", i == 0 ? "auto" : i == 1 ? "ar" : "en");
            recreate();
        }), 8);
        TextView nl = Ui.tv(this, "تنبيهات الجديد", 13, Ui.MUTED, true);
        Ui.add(set, nl, 16);
        boolean on = !"0".equals(st.get("notify_new"));
        Ui.add(set, seg(new String[]{"مفعّلة", "متوقفة"}, on ? 0 : 1, i -> st.put("notify_new", i == 0 ? "1" : "0")), 8);
        TextView nh = Ui.tv(this, "درجة جديدة، واجب جديد، أو مادة جديدة", 12, Ui.MUTED, false);
        Ui.add(set, nh, 6);
        Ui.add(set, Ui.tv(this, "وقت التذكير قبل التسليم", 13, Ui.MUTED, true), 16);
        final int[] opts = {4320, 1440, 120, 30};
        final String[] olb = {"3 أيام", "يوم", "ساعتين", "30 دقيقة"};
        final java.util.Set<Integer> sel = new java.util.HashSet<>();
        for (int x : Reminders.leads(st)) sel.add(x);
        LinearLayout rr = Ui.row(this);
        for (int i = 0; i < 4; i++) {
            final int mins = opts[i];
            final TextView rt = Ui.tv(this, olb[i], 13, Ui.INK, true);
            rt.setGravity(Gravity.CENTER);
            rt.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12));
            final Runnable paint = () -> {
                boolean on2 = sel.contains(mins);
                rt.setBackground(Ui.rect(this, on2 ? (Ui.dark ? Ui.GREEN2 : Ui.GREEN) : Ui.SAND, 11));
                rt.setTextColor(on2 ? Ui.WHITE : Ui.INK);
            };
            paint.run();
            rt.setOnClickListener(v -> {
                if (!sel.remove(mins)) sel.add(mins);
                StringBuilder sb = new StringBuilder();
                for (int o : opts) if (sel.contains(o)) sb.append(sb.length() > 0 ? "," : "").append(o);
                st.put("rem", sb.length() == 0 ? "" : sb.toString());
                paint.run();
                Reminders.schedule(this, st.get("c_events") == null ? "{}" : st.get("c_events"));
            });
            Ui.weight(rr, rt, 1, i == 3 ? 0 : 6);
        }
        Ui.add(set, rr, 8);
        TextView hb = Ui.tv(this, "ما وصلني تذكير؟ شوف الحل", 13, Ui.ACCENT, true);
        hb.setOnClickListener(v -> tool("bg"));
        Ui.add(set, hb, 14);
        put(set, 10);

        LinearLayout about = Ui.card(this);
        about.setOrientation(LinearLayout.HORIZONTAL);
        about.setGravity(Gravity.CENTER_VERTICAL);
        about.addView(Ui.icon(this, R.drawable.i_info, Ui.ACCENT, 22));
        TextView at = Ui.tv(this, "حول ثمرة", 15, Ui.INK, true);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, -2, 1);
        al.setMarginStart(Ui.dp(this, 12));
        about.addView(at, al);
        about.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
        about.setOnClickListener(v -> tool("about"));
        put(about, 10);
        LinearLayout pv = Ui.card(this);
        pv.setOrientation(LinearLayout.HORIZONTAL);
        pv.setGravity(Gravity.CENTER_VERTICAL);
        pv.addView(Ui.icon(this, R.drawable.i_lock, Ui.ACCENT, 22));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, -2, 1);
        pl.setMarginStart(Ui.dp(this, 12));
        pv.addView(Ui.tv(this, "سياسة الخصوصية", 15, Ui.INK, true), pl);
        pv.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
        pv.setOnClickListener(v -> tool("privacy"));
        put(pv, 10);
        LinearLayout ws = Ui.card(this);
        ws.setOrientation(LinearLayout.HORIZONTAL);
        ws.setGravity(Gravity.CENTER_VERTICAL);
        ws.addView(Ui.icon(this, R.drawable.i_cloud_off, Ui.ACCENT, 22));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1);
        wl.setMarginStart(Ui.dp(this, 12));
        ws.addView(Ui.tv(this, "موقعنا · thamara.tech", 15, Ui.INK, true), wl);
        ws.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
        ws.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://thamara.tech"))));
        put(ws, 10);
        final TextView chk = Ui.button(this, "فحص التحديثات", false);
        chk.setOnClickListener(v -> {
            chk.setText(L.t("جاري الفحص…"));
            io.execute(() -> {
                final boolean ok = Update.check(this, true);
                ui.post(() -> {
                    if (isDestroyed()) return;
                    chk.setText(L.t("فحص التحديثات"));
                    if (!ok) android.widget.Toast.makeText(this, L.t("تعذّر فحص التحديثات، تأكد من النت"), android.widget.Toast.LENGTH_SHORT).show();
                    else if (Update.available(this) == null) android.widget.Toast.makeText(this, L.t("أنت على آخر نسخة ✓"), android.widget.Toast.LENGTH_SHORT).show();
                    else { render(false); maybeUpdateDialog(true); }
                });
            });
        });
        put(chk, 10);

        TextView out = Ui.button(this, "تسجيل الخروج ومسح بيانات التطبيق", false);
        out.setTextColor(Ui.DANGER);
        out.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22C8432F),
                Ui.stroke(this, 0, Ui.DANGER, 16, 1.5f), null));
        final boolean multi = st.accounts().length() > 1;
        if (multi) out.setText(L.t("تسجيل الخروج من هذا الحساب"));
        out.setOnClickListener(v -> {
            if (multi) {
                st.removeCurrent();
                mo = new Moodle(st);
                banner = null;
                tab = 0;
                showMain();
                return;
            }
            st.wipe();
            mo = null;
            banner = null;
            showLogin(L.t("تم تسجيل الخروج، ومسحنا كل بيانات التطبيق من جوالك"));
        });
        put(out, 24);
        if (multi) {
            TextView all = Ui.tv(this, "مسح كل الحسابات وبيانات التطبيق", 13, Ui.DANGER, true);
            all.setGravity(Gravity.CENTER);
            all.setOnClickListener(v -> {
                st.wipe();
                mo = null;
                banner = null;
                showLogin(L.t("تم تسجيل الخروج، ومسحنا كل بيانات التطبيق من جوالك"));
            });
            put(all, 16);
        }
        TextView foot = Ui.tv(this, "ثمرة · شغلنا بثمر · thamara.tech", 12, Ui.MUTED, false);
        foot.setGravity(Gravity.CENTER);
        put(foot, 18);
    }
}
