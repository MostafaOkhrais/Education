package tech.thamara.classroom;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

// المواد + صفحة المادة (واجبات، علامات، مواد تعليمية، إعلانات)
final class CoursesView {
    static void build(MainActivity a, LinearLayout out) {
        if (a.courseId != null && a.snap.course(a.courseId) != null) { detail(a, out, a.snap.course(a.courseId)); return; }
        a.courseId = null;
        out.addView(a.titleRow("المواد", L.f("{0} مواد نشطة", a.snap.courses.size()), false));
        if (a.snap.courses.isEmpty()) { a.emptyIn(out, "📚", "ما لقينا مواد نشطة"); return; }
        int i = 0;
        for (Snap.Course c : a.snap.courses) {
            int cc = Ui.courseColor(i);
            LinearLayout r = Ui.card(a);
            r.setOnClickListener(v -> { a.courseId = c.id; a.render(); a.scroll.scrollTo(0, 0); });
            LinearLayout row = Ui.row(a);
            TextView badge = Ui.tv(a, Ui.initial(c.name), 18, Ui.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.grad(a, cc, Ui.darken(cc, 0.7f), 16));
            row.addView(badge, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
            LinearLayout txt = Ui.col(a);
            txt.addView(Ui.tv(a, c.name, 15, Ui.INK, true));
            if (!c.section.isEmpty()) Ui.add(txt, Ui.tv(a, c.section, 12, Ui.MUTED, false), 2);
            LinearLayout chips = Ui.row(a);
            int n = Digest.openFor(a.snap, a.mine, c.id);
            TextView oc = n == 0 ? Ui.chip(a, "تمام ✓", Ui.OK, Ui.SOFT_GREEN) : Ui.chip(a, L.f("{0} مفتوح", n), cc, Ui.alpha(cc, 0x26));
            oc.setTextSize(11);
            chips.addView(oc);
            double pct = Grades.percent(a.snap, c.id);
            if (pct >= 0) {
                TextView pc = Ui.chip(a, Grades.n1(pct) + "%", Ui.ACCENT, Ui.SOFT_GREEN);
                pc.setTextSize(11);
                chips.addView(pc);
                Ui.margin(pc, 6, 0, 0, 0);
            }
            Ui.add(txt, chips, 8);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(a, 12));
            row.addView(txt, tl);
            row.addView(Ui.icon(a, R.drawable.i_chev, Ui.HINT, 20));
            r.addView(row);
            Ui.add(out, r, i == 0 ? 12 : 10);
            if (i < 8) Ui.rise(r, i * 40);
            i++;
        }
    }

    static void detail(MainActivity a, LinearLayout out, Snap.Course c) {
        int cc = Ui.courseColor(a.snap.index(c.id));
        long now = System.currentTimeMillis();
        LinearLayout back = Ui.row(a);
        back.addView(Ui.icon(a, R.drawable.i_back, Ui.ACCENT, 24));
        TextView bt = Ui.tv(a, "كل المواد", 14, Ui.ACCENT, true);
        back.addView(bt);
        ((LinearLayout.LayoutParams) bt.getLayoutParams()).setMarginStart(Ui.dp(a, 6));
        back.setOnClickListener(v -> { a.courseId = null; a.render(); });
        back.setPadding(0, Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 6));
        out.addView(back);

        LinearLayout h = Ui.col(a);
        h.setBackground(Ui.grad(a, cc, Ui.darken(cc, 0.62f), 24));
        h.setElevation(Ui.dp(a, 4));
        int p = Ui.dp(a, 20);
        h.setPadding(p, p, p, p);
        h.addView(Ui.tv(a, c.name, 21, Ui.WHITE, true));
        if (!c.section.isEmpty()) Ui.add(h, Ui.tv(a, c.section, 13, 0xCCFFFFFF, false), 4);
        double pct = Grades.percent(a.snap, c.id);
        LinearLayout st = Ui.row(a);
        st.addView(statBox(a, pct >= 0 ? Grades.n1(pct) + "%" : "—", "معدّلك"));
        st.addView(statBox(a, String.valueOf(Digest.openFor(a.snap, a.mine, c.id)), "واجبات مفتوحة"));
        int an = 0;
        for (Snap.Ann x : a.snap.ann) if (x.cid.equals(c.id)) an++;
        st.addView(statBox(a, String.valueOf(an), "إعلانات"));
        Ui.add(h, st, 16);
        Ui.add(out, h, 4);

        LinearLayout btns = Ui.row(a);
        TextView o = Ui.button(a, "افتحها بالكلاسروم", false);
        o.setOnClickListener(v -> a.open(c.link));
        btns.addView(o, new LinearLayout.LayoutParams(0, -2, 1));
        TextView nd = Ui.button(a, "كم أحتاج؟", true);
        nd.setOnClickListener(v -> Cards.need(a, c.id));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1);
        nl.setMarginStart(Ui.dp(a, 10));
        btns.addView(nd, nl);
        Ui.add(out, btns, 12);

        // الواجبات
        List<Snap.Work> open = new ArrayList<>(), done = new ArrayList<>();
        for (Snap.Work w : a.snap.work) if (w.cid.equals(c.id)) (a.mine.isDone(w) ? done : open).add(w);
        open.sort((x, y) -> x.due == 0 ? (y.due == 0 ? 0 : 1) : y.due == 0 ? -1 : Long.compare(x.due, y.due));
        head(a, out, "الواجبات المفتوحة", open.size());
        if (open.isEmpty()) out.addView(Ui.tv(a, "ما عندك واجبات مفتوحة بهالمادة 🎉", 13, Ui.MUTED, false));
        for (Snap.Work w : open) Ui.add(out, Cards.work(a, w, now, false), 8);

        // العلامات
        List<Snap.Work> g = Grades.graded(a.snap, c.id);
        if (!g.isEmpty()) {
            head(a, out, "العلامات", g.size());
            LinearLayout card = Ui.card(a);
            double[] t = Grades.total(g);
            for (Snap.Work w : g) {
                LinearLayout r = Ui.row(a);
                TextView n = Ui.tv(a, w.title, 13, Ui.INK, false);
                r.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
                r.addView(Ui.tv(a, Grades.frac(w.grade, w.max), 13, Ui.ACCENT, true));
                Ui.add(card, r, card.getChildCount() == 0 ? 0 : 10);
                Ui.add(card, new Ui.Bar(a, (float) (w.grade / w.max), grade(w.grade / w.max)), 5);
                card.getChildAt(card.getChildCount() - 1).setLayoutParams(barLp(a));
            }
            LinearLayout tot = Ui.row(a);
            tot.addView(Ui.tv(a, "المجموع", 13, Ui.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
            tot.addView(Ui.tv(a, Grades.frac(t[0], t[1]) + "  (" + Grades.n1(t[0] / t[1] * 100) + "%)", 13, Ui.ACCENT, true));
            Ui.add(card, tot, 14);
            Ui.add(out, card, 8);
        }

        // المواد التعليمية
        List<Snap.Mat> ms = new ArrayList<>();
        for (Snap.Mat m : a.snap.mat) if (m.cid.equals(c.id)) ms.add(m);
        if (!ms.isEmpty()) {
            head(a, out, "المواد التعليمية", ms.size());
            int shown = 0;
            for (Snap.Mat m : ms) {
                if (shown++ >= 10) break;
                LinearLayout r = Ui.card(a);
                r.setOnClickListener(v -> a.open(m.link));
                LinearLayout top = Ui.row(a);
                top.addView(Ui.icon(a, R.drawable.i_book, cc, 20));
                TextView tt = Ui.tv(a, m.title, 14, Ui.INK, true);
                top.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
                ((LinearLayout.LayoutParams) tt.getLayoutParams()).setMarginStart(Ui.dp(a, 10));
                top.addView(Ui.tv(a, Ui.fmt(m.time, "d/M"), 11, Ui.HINT, false));
                r.addView(top);
                for (String f : m.files) Ui.add(r, Ui.tv(a, "• " + f, 12, Ui.MUTED, false), 4);
                Ui.add(r, Cards.commentBtn(a, m.link), 10);
                Ui.add(out, r, 8);
            }
        }

        // آخر الإعلانات
        List<Snap.Ann> as = new ArrayList<>();
        for (Snap.Ann x : a.snap.ann) if (x.cid.equals(c.id)) as.add(x);
        if (!as.isEmpty()) {
            head(a, out, "آخر الإعلانات", as.size());
            for (int i = 0; i < Math.min(3, as.size()); i++) Ui.add(out, NewsView.card(a, as.get(i), false), 8);
        }
    }

    static LinearLayout.LayoutParams barLp(MainActivity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 6));
        lp.topMargin = Ui.dp(a, 5);
        return lp;
    }

    static int grade(double f) { return f >= 0.85 ? Ui.OK : f >= 0.6 ? Ui.WARN : Ui.DANGER; }

    static View statBox(MainActivity a, String n, String label) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.tv(a, n, 20, Ui.WHITE, true));
        Ui.add(c, Ui.tv(a, label, 11, 0xCCFFFFFF, false), 2);
        c.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return c;
    }

    static void head(MainActivity a, LinearLayout out, String name, int n) {
        LinearLayout r = Ui.row(a);
        TextView t = Ui.tv(a, name, 15, Ui.INK, true);
        r.addView(t);
        TextView cnt = Ui.chip(a, String.valueOf(n), Ui.MUTED, Ui.SAND);
        cnt.setTextSize(11);
        r.addView(cnt);
        Ui.margin(cnt, 8, 0, 0, 0);
        Ui.add(out, r, 22);
    }
}
