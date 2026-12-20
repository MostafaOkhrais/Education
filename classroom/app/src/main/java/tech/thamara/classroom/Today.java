package tech.thamara.classroom;

import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

// شاشة «اليوم»: ترحيب، شريط الأسبوع، أقرب موعد، تقدم، فلاتر، وقائمة الواجبات
final class Today {
    static void build(MainActivity a, LinearLayout out) {
        long now = System.currentTimeMillis();
        Digest d = Digest.of(a.snap, a.mine, now);
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greet = h < 12 ? "صباح الخير" : h < 18 ? "نهارك سعيد" : "مساء الخير";
        String date = new SimpleDateFormat("EEEE d MMMM", L.locale()).format(new Date(now));
        out.addView(a.titleRow(greet, date, true));
        if (a.searchOpen) {
            Ui.Field f = new Ui.Field(a, R.drawable.i_search, "ابحث بالواجبات…", Ui.TEXT);
            f.e.setText(a.query);
            f.e.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
                public void onTextChanged(CharSequence s, int x, int y, int z) { }
                public void afterTextChanged(android.text.Editable e) {
                    String q = e.toString();
                    if (q.equals(a.query)) return;
                    a.query = q;
                    a.renderKeepFocus();
                }
            });
            Ui.add(out, f, 12);
            if (a.focusSearch) { f.e.requestFocus(); f.e.setSelection(f.e.getText().length()); }
        }
        weekStrip(a, out, now);
        hero(a, out, d, now);
        stats(a, out, d, now);
        filters(a, out);
        list(a, out, d, now);
    }

    // ---------- شريط الأسبوع ----------

    static void weekStrip(MainActivity a, LinearLayout out, long now) {
        long ws = Digest.weekStart(now), sod = Digest.startOfDay(now);
        int[] cnt = Digest.dayCounts(a.snap, a.mine, ws);
        LinearLayout card = Ui.row(a);
        card.setBackground(Ui.rect(a, Ui.CARD, 20));
        card.setElevation(Ui.dp(a, 2));
        card.setPadding(Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10));
        SimpleDateFormat nm = new SimpleDateFormat("EEE", L.locale());
        Calendar c = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            c.setTimeInMillis(ws);
            c.add(Calendar.DAY_OF_YEAR, i);
            long ds = c.getTimeInMillis();
            boolean sel = a.selDay == ds, today = ds == sod;
            LinearLayout cell = Ui.col(a);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            if (sel) cell.setBackground(Ui.rect(a, Ui.dark ? 0xFF22604A : Ui.GREEN, 16));
            else if (today) cell.setBackground(Ui.stroke(a, 0, Ui.TERRA, 16, 1.5f));
            int fg = sel ? Ui.WHITE : Ui.INK;
            TextView n = Ui.tv(a, nm.format(c.getTime()), 11, sel ? 0xCCFFFFFF : Ui.MUTED, false);
            n.setGravity(Gravity.CENTER);
            TextView num = Ui.tv(a, String.valueOf(c.get(Calendar.DAY_OF_MONTH)), 17, fg, true);
            num.setGravity(Gravity.CENTER);
            cell.addView(n, new LinearLayout.LayoutParams(-1, -2));
            Ui.add(cell, num, 6);
            View dot = new View(a);
            dot.setBackground(Ui.rect(a, cnt[i] == 0 ? 0 : (sel ? Ui.WHITE : cnt[i] > 2 ? Ui.DANGER : Ui.TERRA), 4));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(a, 6), Ui.dp(a, 6));
            dl.topMargin = Ui.dp(a, 6);
            dl.gravity = Gravity.CENTER_HORIZONTAL;
            cell.addView(dot, dl);
            cell.setOnClickListener(v -> { a.selDay = a.selDay == ds ? 0 : ds; a.render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(Ui.dp(a, 2), 0, Ui.dp(a, 2), 0);
            card.addView(cell, lp);
        }
        Ui.add(out, card, 14);
    }

    // ---------- بطاقة أقرب موعد ----------

    static void hero(MainActivity a, LinearLayout out, Digest d, long now) {
        Snap.Work n = d.next(now);
        if (n == null) {
            LinearLayout e = Ui.col(a);
            e.setBackground(Ui.rect(a, Ui.SOFT_GREEN, 24));
            int p = Ui.dp(a, 20);
            e.setPadding(p, p, p, p);
            boolean none = d.open() == 0;
            e.addView(Ui.tv(a, none ? "خلصت كل شي 🎉" : "ما في موعد قريب جاي", 20, Ui.ACCENT, true));
            Ui.add(e, Ui.tv(a, none ? "ما عندك واجبات مفتوحة. استمتع بوقتك." : "في واجبات متأخرة أو بدون موعد، شوفها تحت.", 13, Ui.MUTED, false), 6);
            Ui.add(out, e, 14);
            return;
        }
        int cc = Ui.courseColor(a.snap.index(n.cid));
        LinearLayout h = Ui.col(a);
        h.setBackground(Ui.grad(a, cc, Ui.darken(cc, 0.62f), 24));
        h.setElevation(Ui.dp(a, 4));
        int p = Ui.dp(a, 20);
        h.setPadding(p, p, p, p);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.tv(a, "أقرب موعد", 12, 0xCCFFFFFF, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (n.exam) top.addView(Ui.chip(a, "امتحان", cc, Ui.WHITE));
        h.addView(top);
        Ui.add(h, Ui.tv(a, n.title, 21, Ui.WHITE, true), 8);
        Ui.add(h, Ui.tv(a, n.course, 13, 0xCCFFFFFF, false), 4);
        TextView left = Ui.tv(a, "", 26, Ui.WHITE, true);
        Ui.add(h, left, 16);
        a.live(left, () -> L.f("باقي {0}", Digest.left(Math.max(0, n.due - System.currentTimeMillis() / 1000))));
        Ui.add(h, Ui.tv(a, Digest.fmtTime(n.due), 12, 0xB3FFFFFF, false), 4);
        h.setOnClickListener(v -> Cards.sheet(a, n));
        Ui.add(out, h, 12);
        Ui.rise(h, 0);
    }

    // ---------- الأرقام ----------

    static void stats(MainActivity a, LinearLayout out, Digest d, long now) {
        int[] wp = Digest.weekProgress(a.snap, a.mine, now);
        LinearLayout row = Ui.row(a);
        row.setBaselineAligned(false);

        LinearLayout c1 = Ui.card(a);
        c1.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout in1 = Ui.row(a);
        float frac = wp[1] == 0 ? 0 : wp[0] / (float) wp[1];
        Ui.Ring ring = new Ui.Ring(a, frac, Ui.OK, wp[1] == 0 ? "—" : wp[0] + "/" + wp[1]);
        in1.addView(ring, new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56)));
        LinearLayout t1 = Ui.col(a);
        t1.addView(Ui.tv(a, "تقدم الأسبوع", 12, Ui.INK, true));
        Ui.add(t1, Ui.tv(a, wp[1] == 0 ? "ما في واجبات هالأسبوع" : L.f("سلّمت {0} من {1}", wp[0], wp[1]), 11, Ui.MUTED, false), 3);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(a, 10));
        in1.addView(t1, tl);
        c1.addView(in1);
        row.addView(c1, new LinearLayout.LayoutParams(0, -1, 1.3f));

        LinearLayout c2 = Ui.card(a);
        c2.setGravity(Gravity.CENTER_VERTICAL);
        stat(a, c2, d.late.size(), "متأخرة", d.late.isEmpty() ? Ui.OK : Ui.DANGER, false);
        stat(a, c2, d.exams.size(), "امتحانات قريبة", Ui.TERRA_D, true);
        stat(a, c2, d.open(), "مفتوحة", Ui.ACCENT, true);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, 1);
        l2.setMarginStart(Ui.dp(a, 10));
        row.addView(c2, l2);
        Ui.add(out, row, 12);
    }

    static void stat(MainActivity a, LinearLayout p, int n, String label, int color, boolean gap) {
        LinearLayout r = Ui.row(a);
        TextView num = Ui.tv(a, String.valueOf(n), 16, color, true);
        num.setMinWidth(Ui.dp(a, 24));
        r.addView(num);
        r.addView(Ui.tv(a, label, 11, Ui.MUTED, false));
        Ui.add(p, r, gap ? 7 : 0);
    }

    // ---------- الفلاتر ----------

    static void filters(MainActivity a, LinearLayout out) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(a);
        chip(a, row, "الكل", "all", null);
        chip(a, row, "امتحانات", "exam", null);
        chip(a, row, "متأخرة", "late", null);
        for (Snap.Course c : a.snap.courses) chip(a, row, c.name, "c:" + c.id, c);
        hs.addView(row);
        Ui.add(out, hs, 14);
    }

    static void chip(MainActivity a, LinearLayout row, String label, String key, Snap.Course c) {
        boolean on = a.filter.equals(key);
        TextView t = Ui.pill(a, label, on);
        if (c != null && on) t.setBackground(Ui.rect(a, Ui.courseColor(a.snap.index(c.id)), 20));
        t.setOnClickListener(v -> { a.filter = key; a.render(); });
        row.addView(t);
        Ui.margin(t, 0, 0, 8, 0);
    }

    static boolean pass(MainActivity a, Snap.Work w, long now) {
        String f = a.filter;
        if (f.equals("exam") && !w.exam) return false;
        if (f.equals("late") && !(w.due > 0 && w.due * 1000 < now && !a.mine.isDone(w))) return false;
        if (f.startsWith("c:") && !w.cid.equals(f.substring(2))) return false;
        String q = a.query.trim().toLowerCase();
        return q.isEmpty() || w.title.toLowerCase().contains(q) || w.course.toLowerCase().contains(q);
    }

    // ---------- القائمة ----------

    static void list(MainActivity a, LinearLayout out, Digest d, long now) {
        int[] idx = {0};
        if (a.selDay != 0) {
            List<Snap.Work> l = new ArrayList<>();
            for (Snap.Work w : Digest.onDay(a.snap, a.selDay)) if (pass(a, w, now)) l.add(w);
            heading(a, out, new SimpleDateFormat("EEEE d MMMM", L.locale()).format(new Date(a.selDay)), l.size(), Ui.ACCENT);
            for (Snap.Work w : l) card(a, out, w, now, idx);
            if (l.isEmpty()) a.emptyIn(out, "🌿", "ما في واجبات بهاليوم");
            return;
        }
        int shown = 0;
        shown += section(a, out, "متأخرة", d.late, Ui.DANGER, now, idx);
        shown += section(a, out, "اليوم", d.today, Ui.TERRA_D, now, idx);
        shown += section(a, out, "بكرا", d.tomorrow, Ui.WARN, now, idx);
        shown += section(a, out, "هذا الأسبوع", d.week, Ui.OK, now, idx);
        shown += section(a, out, "لاحقاً", d.later, Ui.ACCENT, now, idx);
        shown += section(a, out, "بدون موعد", d.nodue, Ui.HINT, now, idx);
        if (shown == 0) {
            boolean filtered = !a.filter.equals("all") || !a.query.trim().isEmpty();
            if (filtered) a.emptyIn(out, "🔍", "ما في نتائج بهالفلتر");
        }
        if (!d.mineDone.isEmpty()) {
            TextView t = Ui.tv(a, (a.showDone ? "▾ " : "◂ ") + L.f("خلّصتها ({0})", d.mineDone.size()), 13, Ui.MUTED, true);
            t.setOnClickListener(v -> { a.showDone = !a.showDone; a.render(); });
            t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            Ui.add(out, t, 18);
            if (a.showDone) for (Snap.Work w : d.mineDone) if (pass(a, w, now)) card(a, out, w, now, idx);
        }
    }

    static int section(MainActivity a, LinearLayout out, String name, List<Snap.Work> all, int color, long now, int[] idx) {
        List<Snap.Work> l = new ArrayList<>();
        for (Snap.Work w : all) if (pass(a, w, now)) l.add(w);
        if (l.isEmpty()) return 0;
        heading(a, out, L.t(name), l.size(), color);
        for (Snap.Work w : l) card(a, out, w, now, idx);
        return l.size();
    }

    static void heading(MainActivity a, LinearLayout out, String name, int n, int color) {
        LinearLayout r = Ui.row(a);
        View bar = new View(a);
        bar.setBackground(Ui.rect(a, color, 3));
        r.addView(bar, new LinearLayout.LayoutParams(Ui.dp(a, 4), Ui.dp(a, 16)));
        TextView t = Ui.tv(a, name, 15, Ui.INK, true);
        r.addView(t);
        Ui.margin(t, 8, 0, 0, 0);
        TextView cnt = Ui.chip(a, String.valueOf(n), Ui.MUTED, Ui.SAND);
        cnt.setTextSize(11);
        r.addView(cnt);
        Ui.margin(cnt, 8, 0, 0, 0);
        Ui.add(out, r, 20);
    }

    static void card(MainActivity a, LinearLayout out, Snap.Work w, long now, int[] idx) {
        View c = Cards.work(a, w, now, true);
        Ui.add(out, c, 8);
        if (idx[0] < 8) Ui.rise(c, idx[0] * 45);
        idx[0]++;
    }
}
