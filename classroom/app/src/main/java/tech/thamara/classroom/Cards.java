package tech.thamara.classroom;

import android.app.Dialog;
import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

// عناصر مشتركة: بطاقة الواجب + نوافذ الخيارات + حاسبة «كم أحتاج؟»
final class Cards {
    // بطاقة واجب. دايرة «خلصتها» على الطرف، والضغط على البطاقة بيفتح الخيارات
    static View work(MainActivity a, Snap.Work w, long now, boolean showCourse) {
        boolean done = a.mine.isDone(w);
        int cc = Ui.courseColor(a.snap.index(w.cid));
        boolean late = !done && w.due > 0 && w.due * 1000 < now;
        LinearLayout r = Ui.card(a);
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        r.setOnClickListener(v -> sheet(a, w));
        LinearLayout row = Ui.row(a);
        View ck = Ui.check(a, done, done ? Ui.OK : cc, 26);
        ck.setOnClickListener(v -> { a.setDone(w, !a.mine.isDone(w)); });
        // منطقة ضغط أكبر حول الدايرة
        LinearLayout hit = Ui.row(a);
        hit.setGravity(Gravity.CENTER);
        hit.setPadding(0, 0, Ui.dp(a, 4), 0);
        hit.addView(ck);
        hit.setOnClickListener(v -> a.setDone(w, !a.mine.isDone(w)));
        row.addView(hit);

        LinearLayout txt = Ui.col(a);
        TextView title = Ui.tv(a, w.title, 15, done ? Ui.HINT : Ui.INK, true);
        if (done) title.setPaintFlags(title.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        txt.addView(title);
        LinearLayout sub = Ui.row(a);
        if (showCourse) {
            View dot = new View(a);
            dot.setBackground(Ui.rect(a, cc, 5));
            sub.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 8), Ui.dp(a, 8)));
            TextView cn = Ui.tv(a, w.course, 12, Ui.MUTED, false);
            cn.setSingleLine(true);
            cn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            Ui.margin(cn, 6, 0, 0, 0);
            sub.addView(cn, new LinearLayout.LayoutParams(0, -2, 1));
            ((LinearLayout.LayoutParams) cn.getLayoutParams()).setMarginStart(Ui.dp(a, 6));
        }
        if (w.exam) {
            TextView ex = Ui.chip(a, "امتحان", Ui.WHITE, Ui.TERRA_D);
            ex.setTextSize(11);
            sub.addView(ex);
            Ui.margin(ex, 8, 0, 0, 0);
        }
        if (a.mine.isMineDone(w)) {
            TextView ex = Ui.chip(a, "ما سلّمتها بالكلاسروم", Ui.MUTED, Ui.SAND);
            ex.setTextSize(11);
            sub.addView(ex);
            Ui.margin(ex, 8, 0, 0, 0);
        }
        Ui.add(txt, sub, 5);
        if (!done && !w.desc.isEmpty()) {
            TextView ds = Ui.tv(a, w.desc.replaceAll("\\s+", " "), 12, Ui.MUTED, false);
            ds.setMaxLines(2);
            ds.setEllipsize(android.text.TextUtils.TruncateAt.END);
            Ui.add(txt, ds, 6);
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(a, 10));
        row.addView(txt, tl);

        r.addView(row);
        if (w.due > 0) {
            LinearLayout meta = Ui.row(a);
            int col = done ? Ui.HINT : late ? Ui.DANGER : Ui.urgency(w.due);
            String rel = done ? Ui.fmt(w.due, "d/M") : late ? Ui.ago(w.due) : Ui.rel(w.due);
            TextView ch = Ui.chip(a, rel, col, Ui.alpha(col, 0x26));
            ch.setTextSize(11);
            meta.addView(ch);
            TextView dt = Ui.tv(a, Ui.fmt(w.due, "EEE d/M، h:mm a"), 11, Ui.HINT, false);
            meta.addView(dt);
            Ui.margin(dt, 8, 0, 0, 0);
            Ui.add(r, meta, 10);
            ((LinearLayout.LayoutParams) meta.getLayoutParams()).setMarginStart(Ui.dp(a, 40));
        }
        return r;
    }

    // زر «علّق تم» تحت المنشور، ولما تعلّق بيصير علامة (الضغط عليها بيرجّع الزر)
    static View commentBtn(MainActivity a, String link) {
        boolean c = a.mine.commented.contains(link);
        TextView t = Ui.chip(a, c ? "علّقت ✓" : "علّق «تم»", c ? Ui.OK : Ui.ACCENT, c ? Ui.alpha(Ui.OK, 0x22) : Ui.SOFT_GREEN);
        t.setPadding(Ui.dp(a, 16), Ui.dp(a, 9), Ui.dp(a, 16), Ui.dp(a, 9));
        t.setOnClickListener(v -> {
            if (c) { a.mine.setCommented(link, false); a.render(); } else a.comment(link);
        });
        LinearLayout r = Ui.row(a);
        r.addView(t, new LinearLayout.LayoutParams(-2, -2));
        return r;
    }

    // ---------- نافذة خيارات الواجب ----------

    static void sheet(MainActivity a, Snap.Work w) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.tv(a, w.title, 17, Ui.INK, true));
        Ui.add(c, Ui.tv(a, w.course, 13, Ui.MUTED, false), 4);
        if (w.due > 0) Ui.add(c, Ui.tv(a, Digest.fmtTime(w.due), 12, Ui.HINT, false), 4);
        if (!w.desc.isEmpty()) {
            TextView ds = Ui.tv(a, w.desc, 13, Ui.INK, false);
            ds.setMaxLines(9);
            ds.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ds.setBackground(Ui.rect(a, Ui.CARD, 14));
            ds.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            Ui.add(c, ds, 12);
        }
        final Dialog[] d = new Dialog[1];
        boolean done = a.mine.isDone(w);
        if (!w.done) {
            Ui.add(c, action(a, R.drawable.i_check, done ? "رجّعها مفتوحة" : "خلصتها ✓", v -> { d[0].dismiss(); a.setDone(w, !done); }), 14);
        }
        if (!a.mine.isDone(w)) {
            Ui.add(c, action(a, R.drawable.i_bell, "ذكّرني بعد ساعة", v -> { d[0].dismiss(); snooze(a, w, System.currentTimeMillis() + 3600_000L); }), 6);
            Ui.add(c, action(a, R.drawable.i_timer, "ذكّرني بكرا الصبح", v -> { d[0].dismiss(); snooze(a, w, tomorrowMorning()); }), 6);
        }
        if (w.due > 0) Ui.add(c, action(a, R.drawable.i_cal, "أضفه لتقويم الجوال", v -> { d[0].dismiss(); toCalendar(a, w); }), 6);
        Ui.add(c, action(a, R.drawable.i_edit, "علّق «تم»", v -> { d[0].dismiss(); a.comment(w.link); }), 6);
        Ui.add(c, action(a, R.drawable.i_school, "افتحه بالكلاسروم", v -> { d[0].dismiss(); a.open(w.link); }), 6);
        d[0] = Ui.sheet(a, c);
        d[0].show();
    }

    static View action(MainActivity a, int icon, String label, View.OnClickListener l) {
        LinearLayout r = Ui.row(a);
        r.setBackground(Ui.ripple(a, Ui.CARD, 0x1A143326, 16));
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        r.addView(Ui.icon(a, icon, Ui.ACCENT, 22));
        TextView t = Ui.tv(a, label, 15, Ui.INK, true);
        Ui.margin(t, 12, 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(-2, -2));
        ((LinearLayout.LayoutParams) t.getLayoutParams()).setMarginStart(Ui.dp(a, 12));
        r.setOnClickListener(l);
        return r;
    }

    static long tomorrowMorning() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 8); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static void snooze(MainActivity a, Snap.Work w, long at) {
        a.mine.setSnooze(w, at);
        Remind.schedule(a);
        Toast.makeText(a, L.t("تمام، رح أذكّرك"), Toast.LENGTH_SHORT).show();
    }

    // بيفتح تقويم الجوال وفيه الموعد جاهز (بدون أي صلاحية)
    static void toCalendar(MainActivity a, Snap.Work w) {
        try {
            Intent i = new Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.Events.TITLE, w.title + " — " + w.course)
                    .putExtra(android.provider.CalendarContract.Events.DESCRIPTION, w.link)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, w.due * 1000 - 30 * 60_000L)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, w.due * 1000);
            a.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(a, L.t("ما لقينا تطبيق تقويم"), Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- «كم أحتاج؟» ----------

    static void need(MainActivity a, String cid) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.tv(a, "كم أحتاج بالنهائي؟", 18, Ui.INK, true));
        Ui.add(c, Ui.tv(a, "احسب علامة النهائي اللي بتوصّلك للنسبة اللي بدك إياها.", 13, Ui.MUTED, false), 4);
        double cur = Grades.percent(a.snap, cid);
        Ui.Field f1 = new Ui.Field(a, R.drawable.i_chart, "علامتك الحالية بالمئة", Ui.DEC);
        if (cur >= 0) f1.e.setText(Grades.n1(cur));
        Ui.Field f2 = new Ui.Field(a, R.drawable.i_edit, "وزن النهائي بالمئة (مثلاً 40)", Ui.DEC);
        f2.e.setText("40");
        Ui.Field f3 = new Ui.Field(a, R.drawable.i_bolt, "النسبة اللي بدك توصلها (مثلاً 60)", Ui.DEC);
        f3.e.setText("60");
        Ui.add(c, f1, 14);
        Ui.add(c, f2, 8);
        Ui.add(c, f3, 8);
        TextView res = Ui.tv(a, "", 15, Ui.ACCENT, true);
        res.setBackground(Ui.rect(a, Ui.SOFT_GREEN, 16));
        res.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        Ui.add(c, res, 12);
        Runnable calc = () -> {
            try {
                double cu = Double.parseDouble(f1.e.getText().toString()), w = Double.parseDouble(f2.e.getText().toString()),
                        t = Double.parseDouble(f3.e.getText().toString());
                double n = Grades.neededOnFinal(cu, w, t);
                if (Double.isNaN(n) || w > 100) res.setText(L.t("حط وزن النهائي بين 1 و100"));
                else if (n <= 0) res.setText(L.t("بتوصل هدفك من الآن، حتى لو جبت صفر بالنهائي 🎉"));
                else if (n > 100) res.setText(L.f("حتى لو جبت العلامة الكاملة بالنهائي ما بتوصل (بتحتاج {0}%)", Grades.n1(n)));
                else res.setText(L.f("لازم تجيب {0}% بالنهائي", Grades.n1(n)));
            } catch (Exception e) { res.setText(L.t("عبّي الأرقام")); }
        };
        TextWatcher tw = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            public void onTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(Editable e) { calc.run(); }
        };
        f1.e.addTextChangedListener(tw); f2.e.addTextChangedListener(tw); f3.e.addTextChangedListener(tw);
        calc.run();
        Ui.sheet(a, c).show();
    }

    // تأكيد قبل إجراء مؤثر
    static void confirm(MainActivity a, String msg, String yes, Runnable ok) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.tv(a, msg, 15, Ui.INK, true));
        final Dialog[] d = new Dialog[1];
        TextView y = Ui.button(a, yes, true);
        y.setOnClickListener(v -> { d[0].dismiss(); ok.run(); });
        Ui.add(c, y, 16);
        TextView n = Ui.button(a, "إلغاء", false);
        n.setOnClickListener(v -> d[0].dismiss());
        Ui.add(c, n, 8);
        d[0] = Ui.sheet(a, c);
        d[0].show();
    }
}
