package tech.thamara.classroom;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

// التقويم الشهري: كل يوم بنقاط بلون المادة، وبالضغط بتطلع واجبات اليوم
final class CalView {
    static void build(MainActivity a, LinearLayout out) {
        long now = System.currentTimeMillis(), sod = Digest.startOfDay(now);
        if (a.calMonth == 0) { a.calMonth = monthStart(now); a.calSel = sod; }
        out.addView(a.titleRow("التقويم", new SimpleDateFormat("MMMM yyyy", L.locale()).format(new Date(a.calMonth)), false));

        LinearLayout card = Ui.card(a);
        LinearLayout head = Ui.row(a);
        head.addView(arrow(a, "‹", -1));
        TextView mt = Ui.tv(a, new SimpleDateFormat("MMMM yyyy", L.locale()).format(new Date(a.calMonth)), 16, Ui.INK, true);
        mt.setGravity(Gravity.CENTER);
        head.addView(mt, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(arrow(a, "›", 1));
        card.addView(head);

        // أسماء الأيام (سبت أول يوم)
        LinearLayout names = Ui.row(a);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(Digest.weekStart(now));
        SimpleDateFormat nm = new SimpleDateFormat("EEE", L.locale());
        for (int i = 0; i < 7; i++) {
            TextView t = Ui.tv(a, nm.format(c.getTime()), 11, Ui.MUTED, true);
            t.setGravity(Gravity.CENTER);
            names.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        Ui.add(card, names, 14);

        Calendar first = Calendar.getInstance();
        first.setTimeInMillis(a.calMonth);
        int lead = (first.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        long gridStart = a.calMonth - 0;
        Calendar cur = Calendar.getInstance();
        cur.setTimeInMillis(a.calMonth);
        cur.add(Calendar.DAY_OF_YEAR, -lead);
        int cells = (lead + days + 6) / 7 * 7;
        for (int r = 0; r < cells / 7; r++) {
            LinearLayout row = Ui.row(a);
            for (int k = 0; k < 7; k++) {
                long ds = cur.getTimeInMillis();
                boolean inMonth = cur.get(Calendar.MONTH) == first.get(Calendar.MONTH);
                row.addView(cell(a, cur, ds, inMonth, ds == sod), new LinearLayout.LayoutParams(0, Ui.dp(a, 54), 1));
                cur.add(Calendar.DAY_OF_YEAR, 1);
            }
            Ui.add(card, row, r == 0 ? 6 : 2);
        }
        Ui.add(out, card, 12);

        // واجبات اليوم المختار
        List<Snap.Work> l = Digest.onDay(a.snap, a.calSel);
        TextView h = Ui.tv(a, new SimpleDateFormat("EEEE d MMMM", L.locale()).format(new Date(a.calSel)), 15, Ui.INK, true);
        Ui.add(out, h, 20);
        if (l.isEmpty()) a.emptyIn(out, "🌿", "ما في واجبات بهاليوم");
        int i = 0;
        for (Snap.Work w : l) {
            View v = Cards.work(a, w, now, true);
            Ui.add(out, v, 8);
            if (i++ < 6) Ui.rise(v, i * 40);
        }
    }

    static long monthStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static View arrow(MainActivity a, String s, int dir) {
        TextView t = Ui.tv(a, s, 26, Ui.ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(a, 44));
        t.setMinHeight(Ui.dp(a, 40));
        t.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(a.calMonth);
            c.add(Calendar.MONTH, dir);
            a.calMonth = c.getTimeInMillis();
            a.render();
        });
        return t;
    }

    static View cell(MainActivity a, Calendar day, long ds, boolean inMonth, boolean today) {
        boolean sel = a.calSel == ds;
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER);
        if (sel) c.setBackground(Ui.rect(a, Ui.dark ? 0xFF22604A : Ui.GREEN, 14));
        else if (today) c.setBackground(Ui.stroke(a, 0, Ui.TERRA, 14, 1.5f));
        int fg = sel ? Ui.WHITE : inMonth ? Ui.INK : Ui.HINT;
        TextView n = Ui.tv(a, String.valueOf(day.get(Calendar.DAY_OF_MONTH)), 14, fg, today || sel);
        n.setGravity(Gravity.CENTER);
        c.addView(n, new LinearLayout.LayoutParams(-1, -2));
        // نقاط: لون كل مادة عندها واجب هاليوم (حتى 3)، والامتحان بإطار أحمر
        LinearLayout dots = Ui.row(a);
        dots.setGravity(Gravity.CENTER);
        int k = 0;
        boolean exam = false;
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (Snap.Work w : Digest.onDay(a.snap, ds)) {
            if (w.exam && !a.mine.isDone(w)) exam = true;
            if (!seen.add(w.cid) || k >= 3) continue;
            View d = new View(a);
            int col = a.mine.isDone(w) ? Ui.HINT : Ui.courseColor(a.snap.index(w.cid));
            d.setBackground(Ui.rect(a, sel ? Ui.WHITE : col, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 6), Ui.dp(a, 6));
            lp.setMargins(Ui.dp(a, 1.5f), 0, Ui.dp(a, 1.5f), 0);
            dots.addView(d, lp);
            k++;
        }
        if (exam) n.setTextColor(sel ? Ui.WHITE : Ui.DANGER);
        Ui.add(c, dots, 4);
        if (k == 0) dots.addView(new View(a), new LinearLayout.LayoutParams(Ui.dp(a, 6), Ui.dp(a, 6)));
        c.setOnClickListener(v -> {
            a.calSel = ds;
            if (!inMonth) a.calMonth = monthStart(ds);
            a.render();
        });
        return c;
    }
}
