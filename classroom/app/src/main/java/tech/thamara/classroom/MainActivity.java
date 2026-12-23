package tech.thamara.classroom;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;

public class MainActivity extends Activity {
    static boolean skipNetwork = false;      // للاختبارات
    static final String SITE = "https://thamara.tech";
    static final String PRIVACY = "https://thamara.tech/classroom/privacy.html";

    Store store;
    Snap snap = new Snap();
    Mine mine;
    // حالة الشاشات
    int tab = 0;
    boolean loading;
    String error;
    long selDay = 0;                          // يوم مختار من شريط الأسبوع
    String filter = "all", query = "";
    boolean searchOpen, focusSearch, showDone;
    long calMonth = 0, calSel = 0;
    String courseId, annCourse;
    final HashSet<String> expanded = new HashSet<>();

    LinearLayout content, nav;
    ScrollView scroll;
    View refreshIcon, bar;
    final Handler ui = new Handler(Looper.getMainLooper());
    final List<Runnable> ticks = new ArrayList<>();
    final Runnable ticker = new Runnable() {
        @Override public void run() {
            for (Runnable r : ticks) r.run();
            ui.postDelayed(this, 30_000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ping.install(this);
        Ui.theme(this);
        reload();
        build();
        handle(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handle(i);
    }

    @Override protected void onStart() {
        super.onStart();
        if (store.signedIn() && !skipNetwork && System.currentTimeMillis() - snap.t > 20 * 60_000L) refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        if (commentLink != null) {
            String l = commentLink;
            commentLink = null;
            Cards.confirm(this, "بعتت التعليق على المنشور؟", "آه، علّقت ✓", () -> { mine.setCommented(l, true); render(); });
        }
        checkUpdate();
        ui.removeCallbacks(ticker);
        ui.post(ticker);
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(ticker);
    }

    @Override public void onBackPressed() {
        if (courseId != null) { courseId = null; render(); }
        else if (selDay != 0) { selDay = 0; render(); }
        else if (tab != 0) { tab = 0; buildNav(); render(); }
        else super.onBackPressed();
    }

    // نعيد تحميل بيانات الحساب الفعّال
    void reload() {
        store = new Store(this);
        snap = Snap.load(store);
        mine = new Mine(store);
        mine.prune(System.currentTimeMillis());
    }

    void checkUpdate() {
        if (skipNetwork) return;
        new Thread(() -> { if (Upd.check(this)) runOnUiThread(this::render); }).start();
    }

    Store global() { return new Store(this, ""); }

    // ---------- الدخول والحسابات ----------

    void startLogin() {
        if (!Auth.configured()) { error = L.t("لسا ما انضبط Client ID لجوجل (شوف README)."); render(); build(); return; }
        // أول شي: نخلي المستخدم يختار حساب جوجل من حسابات الجوال (لو عنده أكثر من واحد)
        try {
            Intent pick = android.accounts.AccountManager.newChooseAccountIntent(null, null,
                    new String[]{"com.google"}, null, null, null, null);
            startActivityForResult(pick, 77);
        } catch (Exception e) { go(null); }
    }

    void go(String hint) {
        try { Auth.start(this, hint); } catch (Exception e) { error = Api.human(e); build(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        if (req != 77) return;
        if (res == RESULT_OK && d != null) go(d.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME));
        else if (res != RESULT_CANCELED) go(null); // مفيش حسابات؟ بنفتح صفحة جوجل عادي
    }

    // لو رجعنا من صفحة جوجل
    void handle(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (!Auth.isRedirect(u)) return;
        setIntent(new Intent());
        setLoading(true);
        new Thread(() -> {
            String err = Auth.finish(this, u);
            runOnUiThread(() -> {
                if (err != null) { error = err; setLoading(false); build(); return; }
                error = null;
                reload();
                tab = 0; courseId = null; selDay = 0;
                if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                Remind.schedule(this);
                setLoading(false);
                build();
                refresh();
            });
        }).start();
    }

    void switchTo(String id) {
        Store.setActive(this, id);
        reload();
        courseId = null; selDay = 0; filter = "all"; query = ""; annCourse = null;
        build();
        Widgets.refresh(this);
        if (System.currentTimeMillis() - snap.t > 20 * 60_000L) refresh();
    }

    void removeAccount(Store s) {
        Auth.signOut(this, s);
        reload();
        Remind.schedule(this);
        Widgets.refresh(this);
        courseId = null; selDay = 0;
        build();
    }

    void signOutCurrent() {
        removeAccount(store);
        tab = 0;
    }

    // ---------- تحديث البيانات ----------

    void setLoading(boolean l) {
        loading = l;
        if (bar != null) bar.setVisibility(l ? View.VISIBLE : View.GONE);
        if (refreshIcon != null) {
            refreshIcon.animate().cancel();
            if (l) spin(); else refreshIcon.setRotation(0);
        }
    }

    void spin() {
        if (refreshIcon == null || !loading) return;
        refreshIcon.animate().rotationBy(360).setDuration(900).setInterpolator(new android.view.animation.LinearInterpolator())
                .withEndAction(this::spin).start();
    }

    void refresh() {
        if (loading || skipNetwork || !store.signedIn()) return;
        setLoading(true);
        final Store st = store;
        new Thread(() -> {
            Snap s = null;
            String err = null;
            try { s = Classroom.fetch(st); } catch (Exception e) { err = Api.human(e); }
            final Snap fs = s;
            final String ferr = err;
            runOnUiThread(() -> {
                setLoading(false);
                if (st != store && !st.acct.equals(store.acct)) return;   // بدّل الحساب أثناء التحميل
                if (fs != null) { snap = fs; error = null; Remind.schedule(this); }
                else error = ferr;
                if (!store.signedIn()) { reload(); build(); return; }   // التجديد فشل والدخول انمسح
                render();
            });
        }).start();
    }

    void setDone(Snap.Work w, boolean d) {
        mine.setDone(w, d);
        Remind.schedule(this);
        render();
    }

    // نص بيتحدّث لحاله كل 30 ثانية
    void live(TextView t, Supplier<String> s) {
        Runnable r = () -> t.setText(s.get());
        r.run();
        ticks.add(r);
    }

    String commentLink;   // منشور فتحناه للتعليق، وبنسأل عنه لما يرجع

    // جوجل ما بتسمح لأي تطبيق يكتب تعليق، فبننسخ الكلمة وبنفتح المنشور والطالب بيلصقها
    void comment(String link) {
        if (link == null || link.isEmpty()) return;
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                .setPrimaryClip(android.content.ClipData.newPlainText("comment", "تم"));
        Toast.makeText(this, L.t("نسخنا «تم». الصقها بخانة التعليق وابعتها"), Toast.LENGTH_LONG).show();
        commentLink = link;
        open(link);
    }

    void open(String url) {
        if (url == null || url.isEmpty()) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { Toast.makeText(this, L.t("ما قدرنا نفتح الرابط"), Toast.LENGTH_SHORT).show(); }
    }

    // ---------- الهيكل ----------

    FrameLayout root;

    void build() {
        root = new FrameLayout(this);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.BG);
        content = null;
        if (!store.signedIn()) loginScreen(root); else mainShell(root);
        setContentView(root);
    }

    void mainShell(FrameLayout root) {
        LinearLayout shell = Ui.col(this);
        bar = new View(this);
        bar.setBackgroundColor(Ui.TERRA);
        bar.setVisibility(loading ? View.VISIBLE : View.GONE);
        shell.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 3)));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 28));
        scroll.addView(content);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = Ui.row(this);
        nav.setBackgroundColor(Ui.CARD);
        nav.setElevation(Ui.dp(this, 8));
        shell.addView(nav, new LinearLayout.LayoutParams(-1, Ui.dp(this, 68)));
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        buildNav();
        render();
    }

    static final String[] TABS = {"اليوم", "التقويم", "المواد", "الإعلانات", "المزيد"};
    static final int[] ICONS = {R.drawable.i_home, R.drawable.i_cal, R.drawable.i_book, R.drawable.i_bell, R.drawable.i_grid};

    void buildNav() {
        nav.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            boolean on = i == tab;
            LinearLayout t = Ui.col(this);
            t.setGravity(Gravity.CENTER);
            FrameLayout pill = new FrameLayout(this);
            pill.setBackground(on ? Ui.rect(this, Ui.SOFT_GREEN, 16) : null);
            android.widget.ImageView ic = new android.widget.ImageView(this);
            ic.setImageResource(ICONS[i]);
            ic.setColorFilter(on ? Ui.ACCENT : Ui.HINT);
            pill.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
            t.addView(pill, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 32)));
            TextView l = Ui.tv(this, !L.rtl && i == 3 ? "News" : TABS[i], 11, on ? Ui.ACCENT : Ui.HINT, on);
            l.setSingleLine(true);
            l.setGravity(Gravity.CENTER);
            Ui.add(t, l, 3);
            t.setOnClickListener(v -> { if (tab != k) { tab = k; courseId = null; buildNav(); render(); scroll.scrollTo(0, 0); } else if (k == 2 && courseId != null) { courseId = null; render(); } });
            nav.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
    }

    // عنوان كل شاشة + أزرار تحديث وبحث
    View titleRow(String title, String sub, boolean search) {
        LinearLayout r = Ui.row(this);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, title, 26, Ui.INK, true));
        if (sub != null) Ui.add(t, Ui.tv(this, sub, 13, Ui.MUTED, false), 4);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (search) {
            View s = iconBtn(R.drawable.i_search, searchOpen);
            s.setOnClickListener(v -> {
                searchOpen = !searchOpen;
                if (!searchOpen) query = "";
                focusSearch = searchOpen;
                render();
                focusSearch = false;
            });
            r.addView(s);
        }
        View rf = iconBtn(R.drawable.i_refresh, false);
        refreshIcon = ((FrameLayout) rf).getChildAt(0);
        if (loading) spin();
        rf.setOnClickListener(v -> refresh());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42));
        lp.setMarginStart(Ui.dp(this, 8));
        r.addView(rf, lp);
        return r;
    }

    View iconBtn(int res, boolean on) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.rect(this, on ? Ui.SOFT_GREEN : Ui.CARD, 21));
        f.setElevation(Ui.dp(this, 1));
        android.widget.ImageView i = new android.widget.ImageView(this);
        i.setImageResource(res);
        i.setColorFilter(Ui.ACCENT);
        f.addView(i, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        return f;
    }

    void render() {
        if (content == null) return;
        ticks.clear();
        content.removeAllViews();
        org.json.JSONObject up = Upd.available(this);
        if (up != null) {
            LinearLayout u = Ui.card(this);
            u.addView(Ui.tv(this, L.f("تحديث جديد متوفر · {0}", up.optString("versionName")), 14, Ui.INK, true));
            Ui.add(u, Ui.tv(this, "اضغط لتنزيل النسخة الجديدة", 12, Ui.ACCENT, false), 4);
            u.setOnClickListener(v -> open(up.optString("url")));
            Ui.add(content, u, 0);
        }
        if (error != null) {
            LinearLayout e = Ui.card(this);
            e.setBackground(Ui.rect(this, Ui.dark ? 0xFF3A1F1A : 0xFFFBE9E4, 18));
            e.addView(Ui.tv(this, error, 13, Ui.DANGER, true));
            Ui.add(content, e, 0);
        }
        if (!snap.failed.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.tv(this, L.f("ما قدرنا نحدّث: {0}", String.join("، ", snap.failed)), 12, Ui.MUTED, false));
            Ui.add(content, e, 10);
        }
        if (tab == 4) MoreView.build(this, content);
        else if (snap.t == 0) {
            content.addView(titleRow(TABS[tab], null, false));
            if (loading) Ui.add(content, Ui.skeleton(this, 4), 16);
            else emptyIn(content, "☁️", "اضغط تحديث عشان نسحب موادك");
        } else if (tab == 0) Today.build(this, content);
        else if (tab == 1) CalView.build(this, content);
        else if (tab == 2) CoursesView.build(this, content);
        else if (tab == 3) NewsView.build(this, content);
        for (Runnable r : ticks) r.run();
    }

    // كتابة بالبحث: نحدّث القائمة بدون ما نخسر الكيبورد
    void renderKeepFocus() {
        focusSearch = true;
        int pos = scroll == null ? 0 : scroll.getScrollY();
        render();
        scroll.scrollTo(0, pos);
        focusSearch = false;
    }

    void emptyIn(LinearLayout out, String emoji, String msg) {
        LinearLayout e = Ui.col(this);
        e.setGravity(Gravity.CENTER);
        TextView em = Ui.tv(this, emoji, 40, Ui.INK, false);
        em.setGravity(Gravity.CENTER);
        e.addView(em, new LinearLayout.LayoutParams(-1, -2));
        TextView t = Ui.tv(this, msg, 14, Ui.MUTED, false);
        t.setGravity(Gravity.CENTER);
        Ui.add(e, t, 10);
        Ui.add(out, e, 40);
    }

    // ---------- شاشة الدخول ----------

    void loginScreen(FrameLayout root) {
        root.setBackgroundColor(Ui.GREEN);
        root.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(this);

        LinearLayout top = Ui.col(this);
        int p = Ui.dp(this, 24);
        top.setPadding(p, Ui.dp(this, 18), p, 0);

        // زر اللغة
        TextView lang = Ui.tv(this, L.rtl ? "English" : "العربية", 13, Ui.WHITE, true);
        lang.setBackground(Ui.rect(this, 0x22FFFFFF, 20));
        lang.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        lang.setOnClickListener(v -> { global().put("lang", L.rtl ? "en" : "ar"); recreate(); });
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
        ll.gravity = Gravity.END;
        top.addView(lang, ll);

        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.logo_mark);
        logo.setBackground(Ui.rect(this, 0x1FFFFFFF, 26));
        int lp = Ui.dp(this, 16);
        logo.setPadding(lp, lp, lp, lp);
        LinearLayout.LayoutParams lg = new LinearLayout.LayoutParams(Ui.dp(this, 92), Ui.dp(this, 92));
        lg.gravity = Gravity.CENTER_HORIZONTAL;
        lg.topMargin = Ui.dp(this, 4);
        top.addView(logo, lg);

        TextView title = Ui.tv(this, "جامعتي - مهامي", 30, Ui.WHITE, true);
        title.setGravity(Gravity.CENTER);
        Ui.add(top, title, 14);
        TextView sub = Ui.tv(this, "كل مواعيدك من كلاسروم الجامعة بمكان واحد", 15, 0xCCFFFFFF, false);
        sub.setGravity(Gravity.CENTER);
        Ui.add(top, sub, 4);

        // مثال على شكل التطبيق من جوّا
        View c1 = sample(R.drawable.i_tasks, Ui.TERRA, "تسليم المشروع الأول", "قواعد البيانات", "اليوم");
        View c2 = sample(R.drawable.i_timer, 0xFF3F6FA8, "اختبار قصير", "هندسة البرمجيات", "بكرا");
        View c3 = sample(R.drawable.i_chart, 0xFF2F7D5B, "علامة الواجب الثاني", "الشبكات", "18/20");
        Ui.add(top, c1, 26);
        Ui.add(top, c2, 10);
        Ui.add(top, c3, 10);
        TextView ex = Ui.tv(this, "مثال توضيحي", 11, 0x88FFFFFF, false);
        ex.setGravity(Gravity.CENTER);
        Ui.add(top, ex, 8);
        col.addView(top, new LinearLayout.LayoutParams(-1, -2));
        col.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));

        // اللوحة السفلية
        LinearLayout sheet = Ui.col(this);
        android.graphics.drawable.GradientDrawable bg = Ui.rect(this, 0xFFF7F5F0, 0);
        float r = Ui.dp(this, 30);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setPadding(p, Ui.dp(this, 22), p, Ui.dp(this, 20));

        LinearLayout trust = Ui.row(this);
        trust.setGravity(Gravity.CENTER);
        for (String t : new String[]{"قراءة فقط", "بدون كلمة سر", "على جهازك"}) {
            TextView chip = Ui.chip(this, "✓ " + L.t(t), 0xFF1F5A43, 0x1A2F7D5B);
            trust.addView(chip);
            Ui.margin(chip, 3, 0, 3, 0);
        }
        sheet.addView(trust, new LinearLayout.LayoutParams(-1, -2));

        if (error != null) {
            TextView err = Ui.tv(this, error, 13, 0xFFB3261E, true);
            err.setGravity(Gravity.CENTER);
            err.setBackground(Ui.rect(this, 0x14B3261E, 14));
            int e = Ui.dp(this, 12);
            err.setPadding(e, e, e, e);
            Ui.add(sheet, err, 14);
        }

        LinearLayout btn = Ui.row(this);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(Ui.dp(this, 56));
        android.graphics.drawable.GradientDrawable white = Ui.stroke(this, 0xFFFFFFFF, 0xFFD5D9D6, 16, 1.2f);
        btn.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22143326), white, null));
        if (loading) {
            android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
            btn.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        } else {
            android.widget.ImageView g = new android.widget.ImageView(this);
            g.setImageResource(R.drawable.g_logo);
            btn.addView(g, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        }
        TextView bt = Ui.tv(this, loading ? "لحظة… بنكمّل الدخول" : "المتابعة بحساب Google", 16, 0xFF1F1F1F, true);
        btn.addView(bt);
        Ui.margin(bt, 12, 0, 0, 0);
        if (!loading) btn.setOnClickListener(v -> startLogin());
        Ui.add(sheet, btn, 16);

        TextView note = Ui.tv(this, "استخدم إيميل الجامعة", 12, 0xFF66776E, false);
        note.setGravity(Gravity.CENTER);
        Ui.add(sheet, note, 10);
        TextView privacy = Ui.tv(this, "سياسة الخصوصية", 12, 0xFF1F5A43, true);
        privacy.setGravity(Gravity.CENTER);
        privacy.setPaintFlags(privacy.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        privacy.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        privacy.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))); }
            catch (Exception ignored) { }
        });
        Ui.add(sheet, privacy, 2);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(this, 16);
        col.addView(sheet, sl);

        sv.addView(col, new FrameLayout.LayoutParams(-1, -1));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        if (error == null && !loading) {
            Ui.rise(c1, 80);
            Ui.rise(c2, 180);
            Ui.rise(c3, 280);
        }
    }

    // كرت صغير بيورّي الطالب شو رح يشوف
    View sample(int icon, int color, String title, String course, String when) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(Ui.rect(this, 0xFFF7F5F0, 18));
        int q = Ui.dp(this, 12);
        r.setPadding(q, q, q, q);
        android.widget.ImageView i = Ui.icon(this, icon, color, 20);
        i.setBackground(Ui.rect(this, Ui.alpha(color, 0x22), 12));
        int ip = Ui.dp(this, 9);
        i.setPadding(ip, ip, ip, ip);
        r.addView(i, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout c = Ui.col(this);
        c.addView(Ui.tv(this, title, 14, 0xFF14261D, true));
        c.addView(Ui.tv(this, course, 12, 0xFF66776E, false));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1);
        cl.setMarginStart(Ui.dp(this, 12));
        r.addView(c, cl);
        r.addView(Ui.chip(this, L.t(when), color, Ui.alpha(color, 0x1F)));
        return r;
    }
}
