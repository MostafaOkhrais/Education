package tech.thamara.classroom;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    static boolean skipNetwork = false;      // للاختبارات
    static final String SITE = "https://thamara.tech";

    Store store;
    Snap snap = new Snap();
    int tab = 0;
    boolean loading;
    String error;                            // آخر خطأ بيظهر فوق
    LinearLayout shell, content, nav;
    ScrollView scroll;
    TextView refreshBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.theme(this);
        store = new Store(this);
        snap = Snap.load(this);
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
        // نحدّث تلقائي لو البيانات قديمة (أكتر من 20 دقيقة)
        if (store.signedIn() && !skipNetwork && System.currentTimeMillis() - snap.t > 20 * 60_000L) refresh();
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
                snap = new Snap();
                snap.email = store.get("email", "");
                if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                Remind.schedule(this);
                build();
                refresh();
            });
        }).start();
    }

    void setLoading(boolean l) {
        loading = l;
        if (refreshBtn != null) refreshBtn.setAlpha(l ? 0.4f : 1f);
    }

    void refresh() {
        if (loading || skipNetwork || !store.signedIn()) return;
        setLoading(true);
        new Thread(() -> {
            Snap s = null;
            String err = null;
            try { s = Classroom.fetch(this); } catch (Exception e) { err = Api.human(e); }
            final Snap fs = s;
            final String ferr = err;
            runOnUiThread(() -> {
                setLoading(false);
                if (fs != null) { snap = fs; error = null; }
                else error = ferr;
                if (!store.signedIn()) { build(); return; }   // التجديد فشل والدخول انمسح
                render();
            });
        }).start();
    }

    // ---------- الهيكل ----------

    void build() {
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.BG);
        if (!store.signedIn()) loginScreen(root); else mainShell(root);
        setContentView(root);
    }

    void mainShell(FrameLayout root) {
        shell = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.setBackgroundColor(Ui.GREEN);
        int p = Ui.dp(this, 20);
        head.setPadding(p, Ui.dp(this, 34), p, Ui.dp(this, 16));
        ImageViewHolder.logo(this, head);
        TextView title = Ui.tv(this, "ثمرة كلاسروم", 20, Ui.WHITE, true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 10));
        head.addView(title, tl);
        refreshBtn = Ui.tv(this, "تحديث", 13, Ui.WHITE, true);
        refreshBtn.setBackground(Ui.rect(this, 0x26FFFFFF, 20));
        refreshBtn.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        refreshBtn.setOnClickListener(v -> refresh());
        head.addView(refreshBtn);
        shell.addView(head, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 24));
        scroll.addView(content);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        nav = Ui.row(this);
        nav.setBackgroundColor(Ui.CARD);
        nav.setElevation(Ui.dp(this, 8));
        shell.addView(nav, new LinearLayout.LayoutParams(-1, Ui.dp(this, 64)));
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        buildNav();
        render();
    }

    static final String[] TABS = {"اليوم", "المواد", "الإعلانات", "المزيد"};
    static final int[] ICONS = {R.drawable.i_home, R.drawable.i_book, R.drawable.i_bell, R.drawable.i_grid};

    void buildNav() {
        nav.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            LinearLayout t = Ui.col(this);
            t.setGravity(Gravity.CENTER);
            int c = i == tab ? Ui.ACCENT : Ui.HINT;
            t.addView(Ui.icon(this, ICONS[i], c, 24));
            TextView l = Ui.tv(this, TABS[i], 11, c, i == tab);
            l.setGravity(Gravity.CENTER);
            t.addView(l, new LinearLayout.LayoutParams(-1, -2));
            Ui.margin(l, 0, 3, 0, 0);
            t.setOnClickListener(v -> { tab = k; buildNav(); render(); scroll.scrollTo(0, 0); });
            nav.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
    }

    void render() {
        if (content == null) return;
        content.removeAllViews();
        if (error != null) {
            LinearLayout e = Ui.card(this);
            e.setBackground(Ui.rect(this, Ui.dark ? 0xFF3A1F1A : 0xFFFBE9E4, 18));
            e.addView(Ui.tv(this, error, 13, Ui.DANGER, true));
            Ui.add(content, e, 0);
        }
        if (!snap.failed.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.tv(this, "ما قدرنا نسحب: " + String.join("، ", snap.failed), 12, Ui.MUTED, false));
            Ui.add(content, e, 10);
        }
        if (snap.t == 0) {
            if (loading) Ui.add(content, Ui.skeleton(this, 4), 4);
            else {
                TextView t = Ui.tv(this, "اضغط «تحديث» عشان نسحب موادك.", 14, Ui.MUTED, false);
                t.setGravity(Gravity.CENTER);
                Ui.add(content, t, 40);
            }
        } else if (tab == 0) home();
        else if (tab == 1) courses();
        else if (tab == 2) news();
        if (tab == 3) more();
    }

    // ---------- اليوم ----------

    void home() {
        Digest d = Digest.of(snap, System.currentTimeMillis());
        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.rect(this, Ui.GREEN, 24));
        int p = Ui.dp(this, 20);
        hero.setPadding(p, p, p, p);
        hero.addView(Ui.tv(this, d.open() == 0 ? "ما عندك واجبات مفتوحة 🎉" : d.open() + " واجب مفتوح", 22, Ui.WHITE, true));
        LinearLayout chips = Ui.row(this);
        if (!d.late.isEmpty()) chips.addView(Ui.chip(this, d.late.size() + " متأخر", Ui.WHITE, Ui.DANGER));
        if (!d.today.isEmpty()) chips.addView(gap(Ui.chip(this, d.today.size() + " اليوم", Ui.WHITE, Ui.TERRA_D)));
        if (!d.tomorrow.isEmpty()) chips.addView(gap(Ui.chip(this, d.tomorrow.size() + " بكرا", Ui.GREEN, 0xFFE9D9A6)));
        if (!d.exams.isEmpty()) chips.addView(gap(Ui.chip(this, d.exams.size() + " امتحان", Ui.GREEN, Ui.SOFT_GREEN)));
        if (chips.getChildCount() > 0) Ui.add(hero, chips, 12);
        Ui.add(content, hero, error != null || !snap.failed.isEmpty() ? 10 : 0);
        if (snap.t > 0) {
            TextView u = Ui.tv(this, "آخر تحديث " + Ui.fmt(snap.t / 1000, "h:mm a،  d/M"), 11, Ui.HINT, false);
            Ui.add(content, u, 8);
        }
        section("متأخرة", d.late, Ui.DANGER);
        section("اليوم", d.today, Ui.TERRA_D);
        section("بكرا", d.tomorrow, Ui.WARN);
        section("هذا الأسبوع", d.week, Ui.OK);
        section("لاحقاً", d.later, Ui.OK);
        section("بدون موعد", d.nodue, Ui.HINT);
    }

    View gap(View v) { Ui.margin(v, 8, 0, 0, 0); return v; }

    void section(String name, List<Snap.Work> l, int color) {
        if (l.isEmpty()) return;
        TextView h = Ui.tv(this, name + "  ·  " + l.size(), 14, color, true);
        Ui.add(content, h, 20);
        for (Snap.Work w : l) Ui.add(content, workRow(w, color), 8);
    }

    View workRow(Snap.Work w, int color) {
        LinearLayout r = Ui.card(this);
        r.setOnClickListener(v -> open(w.link));
        LinearLayout top = Ui.row(this);
        View bar = new View(this);
        bar.setBackground(Ui.rect(this, color, 3));
        top.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), Ui.dp(this, 40)));
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, w.title, 15, Ui.INK, true));
        TextView c = Ui.tv(this, w.course, 12, Ui.MUTED, false);
        Ui.margin(c, 0, 0, 0, 0);
        txt.addView(c);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        top.addView(txt, tl);
        r.addView(top);
        LinearLayout meta = Ui.row(this);
        TextView when;
        if (w.due > 0) {
            String rel = w.due * 1000 < System.currentTimeMillis() ? Ui.ago(w.due) : Ui.rel(w.due);
            when = Ui.tv(this, rel + "  ·  " + Digest.fmtTime(w.due), 12, color, true);
        } else when = Ui.tv(this, "بدون موعد تسليم", 12, Ui.HINT, false);
        meta.addView(when, new LinearLayout.LayoutParams(0, -2, 1));
        if (w.exam) {
            TextView ch = Ui.chip(this, "امتحان", Ui.WHITE, Ui.TERRA_D);
            meta.addView(ch);
            Ui.margin(ch, 8, 0, 0, 0);
        }
        Ui.add(r, meta, 10);
        return r;
    }

    // ---------- المواد ----------

    void courses() {
        if (snap.courses.isEmpty()) { empty("ما لقينا مواد نشطة."); return; }
        for (Snap.Course c : snap.courses) {
            LinearLayout r = Ui.card(this);
            r.setOnClickListener(v -> open(c.link));
            LinearLayout row = Ui.row(this);
            row.addView(Ui.badge(this, c.name, 44));
            LinearLayout txt = Ui.col(this);
            txt.addView(Ui.tv(this, c.name, 15, Ui.INK, true));
            if (!c.section.isEmpty()) txt.addView(Ui.tv(this, c.section, 12, Ui.MUTED, false));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(this, 12));
            row.addView(txt, tl);
            int n = Digest.openFor(snap, c.id);
            row.addView(n == 0 ? Ui.chip(this, "تمام ✓", Ui.OK, Ui.SOFT_GREEN) : Ui.chip(this, n + " مفتوح", Ui.WHITE, Ui.TERRA_D));
            r.addView(row);
            Ui.add(content, r, 10);
        }
    }

    // ---------- الإعلانات ----------

    void news() {
        if (snap.ann.isEmpty()) { empty("ما في إعلانات جديدة آخر 45 يوم."); return; }
        for (Snap.Ann a : snap.ann) {
            LinearLayout r = Ui.card(this);
            r.setOnClickListener(v -> open(a.link));
            LinearLayout h = Ui.row(this);
            h.addView(Ui.tv(this, a.course, 12, Ui.ACCENT, true), new LinearLayout.LayoutParams(0, -2, 1));
            h.addView(Ui.tv(this, Ui.fmt(a.time, "d/M  h:mm a"), 11, Ui.HINT, false));
            r.addView(h);
            Ui.add(r, Ui.tv(this, a.text, 14, Ui.INK, false), 8);
            Ui.add(content, r, 10);
        }
    }

    void empty(String s) {
        TextView t = Ui.tv(this, s, 14, Ui.MUTED, false);
        t.setGravity(Gravity.CENTER);
        Ui.add(content, t, 40);
    }

    // ---------- المزيد ----------

    void more() {
        LinearLayout acc = Ui.card(this);
        LinearLayout r = Ui.row(this);
        String email = snap.email.isEmpty() ? store.get("email", "") : snap.email;
        r.addView(Ui.badge(this, email.isEmpty() ? "ث" : email, 44));
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, "الحساب", 12, Ui.MUTED, false));
        TextView em = Ui.tv(this, email.isEmpty() ? "حساب جوجل" : email, 14, Ui.INK, true);
        em.setTextDirection(View.TEXT_DIRECTION_LTR);
        em.setGravity(Gravity.START);
        txt.addView(em);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        r.addView(txt, tl);
        acc.addView(r);
        Ui.add(content, acc, 0);

        LinearLayout rem = Ui.card(this);
        LinearLayout rr = Ui.row(this);
        LinearLayout rt = Ui.col(this);
        rt.addView(Ui.tv(this, "ملخص كل صبح", 15, Ui.INK, true));
        rt.addView(Ui.tv(this, "إشعار بالواجبات والامتحانات القريبة", 12, Ui.MUTED, false));
        rr.addView(rt, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(Remind.on(this));
        sw.setOnCheckedChangeListener((b, on) -> {
            store.putBool("daily", on);
            Remind.schedule(this);
            if (on && Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        });
        rr.addView(sw);
        rem.addView(rr);
        TextView time = Ui.button(this, String.format(L.locale(), "الوقت: %02d:%02d  (غيّره)", Remind.hour(this), Remind.minute(this)), false);
        time.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            store.putLong("hour", h); store.putLong("min", m);
            Remind.schedule(this);
            render();
        }, Remind.hour(this), Remind.minute(this), false).show());
        Ui.add(rem, time, 12);
        Ui.add(content, rem, 10);

        LinearLayout info = Ui.card(this);
        info.addView(Ui.tv(this, "بياناتك عندك بس", 15, Ui.INK, true));
        Ui.add(info, Ui.tv(this, "التطبيق بيقرأ (قراءة فقط) المواد والواجبات وحالة تسليمك والإعلانات من حسابك، وبيخزّنها على جهازك فقط. ما في سيرفر عندنا، وما بنشوف كلمة سرك. تقدر تسحب الصلاحية بأي وقت من myaccount.google.com/permissions.", 12, Ui.MUTED, false), 6);
        TextView pr = Ui.tv(this, "سياسة الخصوصية", 13, Ui.ACCENT, true);
        pr.setOnClickListener(v -> open(SITE));
        Ui.add(info, pr, 10);
        Ui.add(content, info, 10);

        TextView out = Ui.button(this, "تسجيل الخروج", false);
        out.setOnClickListener(v -> {
            Remind.cancel(this);
            Auth.signOut(this);
            snap = new Snap();
            error = null;
            tab = 0;
            build();
        });
        Ui.add(content, out, 16);
        TextView by = Ui.tv(this, "من ثمرة · thamara.tech", 11, Ui.HINT, false);
        by.setGravity(Gravity.CENTER);
        by.setOnClickListener(v -> open(SITE));
        Ui.add(content, by, 14);
    }

    void open(String url) {
        if (url == null || url.isEmpty()) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { Toast.makeText(this, "ما قدرنا نفتح الرابط", Toast.LENGTH_SHORT).show(); }
    }

    // ---------- شاشة الدخول ----------

    void loginScreen(FrameLayout root) {
        root.setBackgroundColor(Ui.GREEN);
        root.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.col(this);
        int p = Ui.dp(this, 24);
        col.setPadding(p, Ui.dp(this, 64), p, p);
        ImageViewHolder.logoBig(this, col);
        TextView t = Ui.tv(this, "ثمرة كلاسروم", 30, Ui.WHITE, true);
        Ui.add(col, t, 20);
        Ui.add(col, Ui.tv(this, "واجباتك وامتحاناتك وإعلانات موادك بمكان واحد، من حساب جامعتك.", 15, 0xCCFFFFFF, false), 8);
        feature(col, R.drawable.i_tasks, "الواجبات المتاحة والمتأخرة");
        feature(col, R.drawable.i_timer, "امتحانات واختبارات قريبة");
        feature(col, R.drawable.i_bell, "ملخص كل صبح الساعة 8");
        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.rect(this, Ui.CREAM, 24));
        int q = Ui.dp(this, 18);
        card.setPadding(q, q, q, q);
        if (error != null) Ui.add(card, Ui.tv(this, error, 13, Ui.DANGER, true), 0);
        if (loading) Ui.add(card, Ui.tv(this, "لحظة… بنكمّل الدخول", 14, Ui.MUTED, true), 0);
        TextView btn = Ui.button(this, "سجّل الدخول بحساب Google", true);
        btn.setOnClickListener(v -> {
            if (!Auth.configured()) { error = "لسا ما انضبط Client ID لجوجل (شوف README)."; build(); return; }
            try { Auth.start(this); } catch (Exception e) { error = Api.human(e); build(); }
        });
        Ui.add(card, btn, error != null || loading ? 12 : 0);
        TextView note = Ui.tv(this, "استخدم إيميل الجامعة. قراءة فقط، وما بنشوف كلمة السر، والبيانات بتضل على جهازك.", 12, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        Ui.add(card, note, 12);
        col.addView(card, new LinearLayout.LayoutParams(-1, -2));
        ((LinearLayout.LayoutParams) card.getLayoutParams()).topMargin = Ui.dp(this, 28);
        sv.addView(col, new FrameLayout.LayoutParams(-1, -1));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    }

    void feature(LinearLayout col, int icon, String s) {
        LinearLayout r = Ui.row(this);
        r.addView(Ui.icon(this, icon, Ui.TERRA, 22));
        TextView t = Ui.tv(this, s, 14, Ui.WHITE, false);
        Ui.margin(t, 12, 0, 0, 0);
        r.addView(t);
        Ui.add(col, r, 14);
    }

    // اللوقو (نفس لوقو ثمرة)
    static final class ImageViewHolder {
        static void logo(Activity a, LinearLayout parent) {
            android.widget.ImageView i = new android.widget.ImageView(a);
            i.setImageResource(R.drawable.logo_mark);
            parent.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 34)));
        }
        static void logoBig(Activity a, LinearLayout parent) {
            android.widget.ImageView i = new android.widget.ImageView(a);
            i.setImageResource(R.drawable.logo_mark);
            parent.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 64), Ui.dp(a, 64)));
        }
    }
}
