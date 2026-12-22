package tech.thamara.classroom;

import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

// الإعلانات: فلتر حسب المادة، والضغط بيفتح النص كامل
final class NewsView {
    static void build(MainActivity a, LinearLayout out) {
        out.addView(a.titleRow("الإعلانات", "آخر 45 يوم", false));
        if (a.snap.ann.isEmpty()) { a.emptyIn(out, "📣", "ما في إعلانات جديدة"); return; }
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(a);
        row.addView(chip(a, "الكل", null, null));
        for (Snap.Course c : a.snap.courses) row.addView(chip(a, c.name, c.id, c));
        hs.addView(row);
        Ui.add(out, hs, 12);
        int i = 0;
        for (Snap.Ann x : a.snap.ann) {
            if (a.annCourse != null && !a.annCourse.equals(x.cid)) continue;
            View v = card(a, x, true);
            Ui.add(out, v, 10);
            if (i++ < 8) Ui.rise(v, i * 40);
        }
    }

    static View chip(MainActivity a, String label, String cid, Snap.Course c) {
        boolean on = cid == null ? a.annCourse == null : cid.equals(a.annCourse);
        TextView t = Ui.pill(a, label, on);
        if (c != null && on) t.setBackground(Ui.rect(a, Ui.courseColor(a.snap.index(cid)), 20));
        t.setOnClickListener(v -> { a.annCourse = cid; a.render(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(Ui.dp(a, 8));
        t.setLayoutParams(lp);
        return t;
    }

    static View card(MainActivity a, Snap.Ann x, boolean showCourse) {
        int cc = Ui.courseColor(a.snap.index(x.cid));
        String key = x.cid + "/" + x.time;
        boolean open = a.expanded.contains(key);
        LinearLayout r = Ui.card(a);
        LinearLayout h = Ui.row(a);
        View dot = new View(a);
        dot.setBackground(Ui.rect(a, cc, 5));
        h.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 8), Ui.dp(a, 8)));
        TextView cn = Ui.tv(a, x.course, 12, cc, true);
        h.addView(cn, new LinearLayout.LayoutParams(0, -2, 1));
        ((LinearLayout.LayoutParams) cn.getLayoutParams()).setMarginStart(Ui.dp(a, 6));
        h.addView(Ui.tv(a, Ui.fmt(x.time, "d/M  h:mm a"), 11, Ui.HINT, false));
        r.addView(h);
        TextView body = Ui.tv(a, x.text, 14, Ui.INK, false);
        if (!open) { body.setMaxLines(3); body.setEllipsize(android.text.TextUtils.TruncateAt.END); }
        Ui.add(r, body, 8);
        Ui.add(r, Cards.commentBtn(a, x.link), 10);
        if (open) {
            TextView go = Ui.tv(a, "افتحه بالكلاسروم", 13, Ui.ACCENT, true);
            go.setOnClickListener(v -> a.open(x.link));
            go.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
            Ui.add(r, go, 8);
        }
        r.setOnClickListener(v -> { if (open) a.expanded.remove(key); else a.expanded.add(key); a.render(); });
        return r;
    }
}
