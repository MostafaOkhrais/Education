package tech.thamara.app;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

// الأدوات: حاسبة المعدل، عداد الامتحانات، ملاحظات، بحث، حول
public class ToolActivity extends Activity {
    Store st;
    LinearLayout body, root;
    FrameLayout footer;
    String mode;
    final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ping.install(this);
        Ui.theme(this);
        st = new Store(this);
        mode = getIntent().getStringExtra("tool");
        if (mode == null) mode = "about";
        root = Ui.col(this);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.BG);
        String title = "gpa".equals(mode) ? "حاسبة المعدل" : "countdown".equals(mode) ? "عدّاد الامتحانات"
                : "notes".equals(mode) ? "الملاحظات" : "search".equals(mode) ? "بحث بدون نت" : "privacy".equals(mode) ? "سياسة الخصوصية" : "predict".equals(mode) ? "كم أحتاج؟" : ("course".equals(mode) || "cgrades".equals(mode)) ? getIntent().getStringExtra("name") : "bg".equals(mode) ? "ما وصلني تذكير؟" : "calendar".equals(mode) ? "تقويم الواجبات" : "ann".equals(mode) ? "إعلانات المواد" : "حول ثمرة";
        if ("about".equals(mode)) { buildAbout(); setContentView(root); return; }

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 6));
        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.ripple(this, Ui.CARD, 0x33E37850, 22));
        back.setElevation(Ui.dp(this, 2));
        back.addView(Ui.icon(this, R.drawable.i_back, Ui.ACCENT, 24), new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView t = Ui.tv(this, title, 22, Ui.INK, true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.setMarginStart(Ui.dp(this, 14));
        bar.addView(t, tl);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = Ui.col(this);
        int p = Ui.dp(this, 16);
        body.setPadding(p, Ui.dp(this, 8), p, p);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        footer = new FrameLayout(this);
        root.addView(footer, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        switch (mode) {
            case "gpa": gpa(); break;
            case "countdown": countdown(); break;
            case "notes": notes(); break;
            case "privacy": privacy(); break;
            case "predict": predict(); break;
            case "course": course(); break;
            case "cgrades": cgrades(); break;
            case "bg": bg(); break;
            case "calendar": calendar(); break;
            case "ann": ann(); break;
            default: search();
        }
        for (int i = 0; i < Math.min(body.getChildCount(), 8); i++) Ui.rise(body.getChildAt(i), i * 40);
    }

    // حاسبة المعدل
    LinearLayout rows;
    EditText prevGpa, prevCr;
    TextView semNum, semLbl, cumNum, cumLbl;
    LinearLayout cumBox;

    EditText small(String hint) {
        EditText e = new EditText(this);
        e.setHint(L.t(hint));
        e.setInputType(Ui.DEC);
        e.setTypeface(Ui.font(this, true));
        e.setTextSize(16);
        e.setTextColor(Ui.INK);
        e.setHintTextColor(Ui.HINT);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setBackground(Ui.stroke(this, Ui.BG, Ui.LINE, 14, 1.5f));
        e.setMinHeight(Ui.dp(this, 48));
        e.setIncludeFontPadding(false);
        e.addTextChangedListener(live);
        return e;
    }

    final TextWatcher live = new TextWatcher() {
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        public void onTextChanged(CharSequence s, int a, int b, int c) { }
        public void afterTextChanged(Editable e) { calc(); }
    };

    void gpa() {
        TextView hint = Ui.tv(this, "اكتب ساعات وعلامة كل مادة بمقياس جامعتك (4.0 أو 100 أو غيره). النتيجة بتتحدّث لحظياً.", 13, Ui.MUTED, false);
        body.addView(hint);
        rows = Ui.col(this);
        Ui.add(body, rows, 14);
        for (int i = 0; i < 5; i++) addRow();
        TextView add = Ui.button(this, "+  إضافة مادة", false);
        add.setOnClickListener(v -> { addRow(); });
        Ui.add(body, add, 12);

        LinearLayout c = Ui.card(this);
        c.addView(Ui.tv(this, "المعدل التراكمي (اختياري)", 15, Ui.INK, true));
        TextView s = Ui.tv(this, "أضف معدلك وساعاتك المنجزة سابقاً", 12, Ui.MUTED, false);
        c.addView(s);
        Ui.margin(s, 0, 3, 0, 0);
        LinearLayout r = Ui.row(this);
        prevGpa = small("معدلك السابق");
        prevCr = small("ساعاتك المنجزة");
        Ui.weight(r, prevGpa, 1, 10);
        Ui.weight(r, prevCr, 1, 0);
        Ui.add(c, r, 12);
        Ui.add(body, c, 14);
        body.setPadding(body.getPaddingLeft(), body.getPaddingTop(), body.getPaddingRight(), Ui.dp(this, 16));

        // بطاقة النتيجة
        LinearLayout res = Ui.row(this);
        GradientDrawable g = Ui.rect(this, Ui.GREEN, 28);
        float r2 = Ui.dp(this, 28);
        g.setCornerRadii(new float[]{r2, r2, r2, r2, 0, 0, 0, 0});
        res.setBackground(g);
        res.setElevation(Ui.dp(this, 12));
        res.setPadding(Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 20));
        LinearLayout a = Ui.col(this);
        semNum = Ui.tv(this, "—", 38, Ui.TERRA, true);
        semLbl = Ui.tv(this, "معدل الفصل", 13, 0xFFB9CBC1, false);
        a.addView(semNum);
        a.addView(semLbl);
        Ui.margin(semLbl, 0, 4, 0, 0);
        res.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        cumBox = Ui.col(this);
        cumNum = Ui.tv(this, "—", 38, Ui.CREAM, true);
        cumLbl = Ui.tv(this, "المعدل التراكمي", 13, 0xFFB9CBC1, false);
        cumBox.addView(cumNum);
        cumBox.addView(cumLbl);
        Ui.margin(cumLbl, 0, 4, 0, 0);
        res.addView(cumBox, new LinearLayout.LayoutParams(0, -2, 1));
        footer.addView(res);
    }

    void addRow() {
        final LinearLayout card = Ui.card(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        TextView n = Ui.tv(this, String.valueOf(rows.getChildCount() + 1), 14, Ui.ACCENT, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 16));
        card.addView(n, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -2, 1);
        l1.setMarginStart(Ui.dp(this, 12)); l1.setMarginEnd(Ui.dp(this, 8));
        card.addView(small("الساعات"), l1);
        card.addView(small("العلامة"), new LinearLayout.LayoutParams(0, -2, 1));
        FrameLayout x = new FrameLayout(this);
        x.addView(Ui.icon(this, R.drawable.i_close, Ui.MUTED, 18), new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
        x.setOnClickListener(v -> { rows.removeView(card); renumber(); calc(); });
        LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
        xl.setMarginStart(Ui.dp(this, 4));
        card.addView(x, xl);
        Ui.add(rows, card, rows.getChildCount() == 0 ? 0 : 10);
        if (semNum != null) Ui.rise(card, 0);
    }

    void renumber() {
        for (int i = 0; i < rows.getChildCount(); i++) ((TextView) ((LinearLayout) rows.getChildAt(i)).getChildAt(0)).setText(String.valueOf(i + 1));
    }

    static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim()); } catch (Exception x) { return Double.NaN; }
    }

    void calc() {
        if (rows == null) return;
        if (semNum == null) return;
        double sum = 0, cr = 0;
        for (int i = 0; i < rows.getChildCount(); i++) {
            LinearLayout r = (LinearLayout) rows.getChildAt(i);
            double c = num((EditText) r.getChildAt(1)), g = num((EditText) r.getChildAt(2));
            if (!Double.isNaN(c) && !Double.isNaN(g) && c > 0) { sum += c * g; cr += c; }
        }
        if (cr == 0) { semNum.setText("—"); semLbl.setText(L.t("معدل الفصل")); cumNum.setText("—"); return; }
        semNum.setText(String.format(Locale.US, "%.2f", sum / cr));
        semLbl.setText(L.f("معدل الفصل · {0} ساعة", String.format(Locale.US, "%.0f", cr)));
        double pg = num(prevGpa), pc = num(prevCr);
        if (!Double.isNaN(pg) && !Double.isNaN(pc) && pc >= 0) {
            cumNum.setText(String.format(Locale.US, "%.2f", (sum + pg * pc) / (cr + pc)));
            cumLbl.setText(L.f("التراكمي · {0} ساعة", String.format(Locale.US, "%.0f", cr + pc)));
        } else { cumNum.setText("—"); cumLbl.setText(L.t("المعدل التراكمي")); }
    }

    // عدّاد الامتحانات
    void countdown() {
        body.removeAllViews();
        footer.removeAllViews();
        JSONArray a = load("exams");
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optJSONObject(i));
        java.util.Collections.sort(l, (x, y) -> Long.compare(x.optLong("t"), y.optLong("t")));
        if (l.isEmpty()) {
            LinearLayout e = Ui.col(this);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, Ui.dp(this, 70), 0, 0);
            FrameLayout ring = new FrameLayout(this);
            ring.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 44));
            ring.addView(Ui.icon(this, R.drawable.i_timer, Ui.ACCENT, 40), new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
            e.addView(ring, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 88)));
            TextView t = Ui.tv(this, "ما أضفت أي امتحان", 18, Ui.INK, true);
            Ui.add(e, t, 16);
            TextView s = Ui.tv(this, "أضف موعد امتحانك وشوف كم باقي عليه", 13, Ui.MUTED, false);
            s.setGravity(Gravity.CENTER);
            Ui.add(e, s, 4);
            Ui.add(body, e, 0);
        }
        boolean first = true;
        for (final JSONObject o : l) {
            long ms = o.optLong("t");
            long d = ms - System.currentTimeMillis();
            boolean past = d < 0;
            int days = (int) Math.max(0, d / 86400_000L), hrs = (int) Math.max(0, (d % 86400_000L) / 3600_000L);
            int col = past ? Ui.MUTED : Ui.urgency(ms / 1000);
            LinearLayout c = Ui.card(this);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            if (first && !past) c.setBackground(Ui.ripple(this, Ui.GREEN, 0x33FFFFFF, 22));
            boolean hero = first && !past;
            LinearLayout num = Ui.col(this);
            num.setGravity(Gravity.CENTER);
            num.setBackground(Ui.rect(this, hero ? 0x26E37850 : (col & 0x00FFFFFF) | 0x1A000000, 18));
            num.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            TextView nn = Ui.tv(this, past ? "—" : String.valueOf(days), 34, hero ? Ui.TERRA : col, true);
            nn.setGravity(Gravity.CENTER);
            num.addView(nn);
            TextView nl = Ui.tv(this, past ? "انتهى" : "يوم", 12, hero ? 0xFFB9CBC1 : Ui.MUTED, false);
            nl.setGravity(Gravity.CENTER);
            num.addView(nl);
            c.addView(num, new LinearLayout.LayoutParams(Ui.dp(this, 78), -2));
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, o.optString("n"), 17, hero ? Ui.CREAM : Ui.INK, true));
            TextView s = Ui.tv(this, Ui.fmt(ms / 1000, "EEEE d MMMM، HH:mm"), 12, hero ? 0xFFB9CBC1 : Ui.MUTED, false);
            t.addView(s);
            Ui.margin(s, 0, 4, 0, 0);
            if (!past) {
                TextView h = Ui.tv(this, L.f("و {0} ساعة", hrs), 12, hero ? Ui.TERRA : col, true);
                t.addView(h);
                Ui.margin(h, 0, 3, 0, 0);
            }
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(this, 14));
            c.addView(t, tl);
            FrameLayout x = new FrameLayout(this);
            x.addView(Ui.icon(this, R.drawable.i_trash, hero ? 0xFFB9CBC1 : Ui.MUTED, 20), new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
            x.setOnClickListener(v -> { remove("exams", o.optLong("t")); countdown(); });
            c.addView(x, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
            Ui.add(body, c, first ? 8 : 10);
            first = false;
        }
        TextView add = Ui.button(this, "+  إضافة امتحان", true);
        add.setOnClickListener(v -> addExam());
        LinearLayout hold = Ui.col(this);
        hold.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 16));
        hold.addView(add);
        footer.addView(hold);
    }

    void addExam() {
        final long[] when = {0};
        LinearLayout c = Ui.col(this);
        c.addView(Ui.tv(this, "امتحان جديد", 20, Ui.INK, true));
        final Ui.Field name = new Ui.Field(this, R.drawable.i_book, "اسم المادة", Ui.TEXT);
        Ui.add(c, name, 16);
        final TextView pick = Ui.button(this, "اختر التاريخ والوقت", false);
        Ui.add(c, pick, 10);
        final TextView ok = Ui.button(this, "إضافة", true);
        Ui.add(c, ok, 14);
        final Dialog d = Ui.sheet(this, c);
        pick.setOnClickListener(v -> {
            final Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (dp, y, m, dd) -> new TimePickerDialog(this, (tp, h, mi) -> {
                cal.set(y, m, dd, h, mi, 0);
                when[0] = cal.getTimeInMillis();
                pick.setText(Ui.fmt(when[0] / 1000, "EEEE d MMMM، HH:mm"));
            }, 9, 0, true).show(), cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        ok.setOnClickListener(v -> {
            String n = name.e.getText().toString().trim();
            if (n.isEmpty()) { name.e.setError("اكتب اسم المادة"); return; }
            if (when[0] == 0) { pick.setText(L.t("اختر التاريخ والوقت أولاً")); return; }
            try { JSONArray x = load("exams"); x.put(new JSONObject().put("n", n).put("t", when[0])); st.put("exams", x.toString()); }
            catch (Exception ignored) { }
            d.dismiss();
            countdown();
        });
        d.show();
    }

    JSONArray load(String k) { try { return new JSONArray(st.get(k) == null ? "[]" : st.get(k)); } catch (Exception e) { return new JSONArray(); } }

    void remove(String k, long t) {
        JSONArray a = load(k), n = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optLong("t") != t) n.put(a.optJSONObject(i));
        st.put(k, n.toString());
    }

    // الملاحظات
    EditText noteBox;
    String noteKey;
    TextView saved;
    final Runnable saveNow = () -> {
        if (noteBox == null || noteKey == null) return;
        String t = noteBox.getText().toString();
        st.put(noteKey, t.trim().isEmpty() ? null : t);
        if (saved != null) saved.setText(L.t("تم الحفظ ✓"));
    };

    void notes() {
        String id = getIntent().getStringExtra("course");
        if (id != null) { editNote(id, getIntent().getStringExtra("name")); return; }
        try {
            JSONArray cs = new JSONObject(st.get("c_courses") == null ? "{}" : st.get("c_courses")).optJSONArray("courses");
            if (cs == null || cs.length() == 0) throw new Exception();
            for (int i = 0; i < cs.length(); i++) {
                final JSONObject c = cs.getJSONObject(i);
                final String name = android.text.Html.fromHtml(c.optString("fullname")).toString();
                LinearLayout card = Ui.card(this);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.addView(Ui.badge(this, name, 44));
                LinearLayout t = Ui.col(this);
                t.addView(Ui.tv(this, name, 15, Ui.INK, true));
                boolean has = st.get("note_" + c.optString("id")) != null;
                TextView s = Ui.tv(this, has ? "فيها ملاحظات" : "فاضية", 12, has ? Ui.TERRA_D : Ui.MUTED, has);
                t.addView(s);
                Ui.margin(s, 0, 3, 0, 0);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
                tl.setMarginStart(Ui.dp(this, 12));
                card.addView(t, tl);
                card.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
                card.setOnClickListener(v -> { body.removeAllViews(); editNote(c.optString("id"), name); });
                Ui.add(body, card, i == 0 ? 8 : 10);
            }
        } catch (Exception e) {
            TextView t = Ui.tv(this, "افتح تبويب «موادي» أولاً لتظهر موادك هنا.", 14, Ui.MUTED, false);
            Ui.add(body, t, 40);
        }
    }

    void editNote(String id, String name) {
        noteKey = "note_" + id;
        LinearLayout head = Ui.row(this);
        head.addView(Ui.badge(this, name == null ? "ملاحظات" : name, 40));
        TextView t = Ui.tv(this, name == null ? "ملاحظات" : name, 16, Ui.INK, true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        head.addView(t, tl);
        saved = Ui.chip(this, "تُحفظ تلقائياً", Ui.MUTED, Ui.SAND);
        head.addView(saved);
        Ui.add(body, head, 8);
        noteBox = new EditText(this);
        noteBox.setHint("اكتب ملاحظاتك هنا… بتنحفظ على جوالك فقط");
        noteBox.setInputType(Ui.MULTI);
        noteBox.setTypeface(Ui.font(this, false));
        noteBox.setTextSize(16);
        noteBox.setLineSpacing(0, 1.4f);
        noteBox.setTextColor(Ui.INK);
        noteBox.setHintTextColor(Ui.HINT);
        noteBox.setGravity(Gravity.TOP | Gravity.START);
        noteBox.setMinLines(12);
        noteBox.setBackground(Ui.rect(this, Ui.CARD, 20));
        noteBox.setElevation(Ui.dp(this, 2));
        int p = Ui.dp(this, 16);
        noteBox.setPadding(p, p, p, p);
        noteBox.setText(st.get(noteKey));
        noteBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { saved.setText(L.t("جاري الحفظ…")); ui.removeCallbacks(saveNow); ui.postDelayed(saveNow, 600); }
        });
        Ui.add(body, noteBox, 14);
        TextView lec = Ui.button(this, "＋ محاضرة جديدة", false);
        lec.setOnClickListener(v -> {
            String h = "── " + L.t("محاضرة") + " " + Ui.fmt(System.currentTimeMillis() / 1000, "EEEE d MMMM") + " ──\n";
            Editable ed = noteBox.getText();
            if (ed.length() > 0 && !ed.toString().endsWith("\n\n")) ed.append(ed.toString().endsWith("\n") ? "\n" : "\n\n");
            ed.append(h);
            noteBox.requestFocus();
            noteBox.setSelection(ed.length());
        });
        Ui.add(body, lec, 12);
    }

    @Override protected void onPause() { super.onPause(); ui.removeCallbacks(saveNow); saveNow.run(); }

    // البحث
    void search() {
        final Ui.Field q = new Ui.Field(this, R.drawable.i_search, "ابحث في موادك وملفاتها ومهامك وإشعاراتك وملاحظاتك", Ui.TEXT);
        Ui.add(body, q, 8);
        final LinearLayout out = Ui.col(this);
        Ui.add(body, out, 6);
        TextView hint = Ui.tv(this, "البحث يشتغل على المحفوظ في جوالك، بدون نت.", 12, Ui.MUTED, false);
        Ui.add(out, hint, 10);
        q.e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { run(e.toString().trim(), out); }
        });
    }

    void run(String q, LinearLayout out) {
        out.removeAllViews();
        if (q.length() < 2) { Ui.add(out, Ui.tv(this, "اكتب حرفين على الأقل.", 12, Ui.MUTED, false), 10); return; }
        String ql = q.toLowerCase(Locale.ROOT);
        int n = 0;
        try {
            n += hits(out, ql, q, "مادة", R.drawable.i_book, arr("c_courses", "courses"), "fullname", "");
            n += hits(out, ql, q, "مهمة", R.drawable.i_tasks, arr("c_events", "events"), "name", "course");
            n += hits(out, ql, q, "إشعار", R.drawable.i_bell, arr("c_notifs", "notifications"), "subject", "smallmessage");
            n += hits(out, ql, q, "درجة", R.drawable.i_chart, new JSONArray(st.get("c_grades") == null ? "[]" : st.get("c_grades")), "c", "g");
        } catch (Exception ignored) { }
        for (String k : new java.util.ArrayList<>(st.p.getAll().keySet())) {
            if (k.startsWith("c_course_")) {
                try {
                    String cn = courseName(k.substring(9));
                    JSONArray secs = new JSONObject(st.get(k)).optJSONArray("sections");
                    for (int i = 0; secs != null && i < secs.length(); i++) {
                        JSONArray its = secs.getJSONObject(i).getJSONArray("items");
                        for (int j = 0; j < its.length(); j++) {
                            final JSONObject o = its.getJSONObject(j);
                            if (o.optString("name").toLowerCase(Locale.ROOT).contains(ql) && n < 60) {
                                nextClick = () -> go(o.optString("url"));
                                result(out, typeName(o.optString("type")), R.drawable.i_book, o.optString("name"), cn, q);
                                n++;
                            }
                        }
                    }
                } catch (Exception ignored) { }
            }
        }
        try {
            JSONArray dl = new JSONArray(st.get("dl") == null ? "[]" : st.get("dl"));
            for (int i = dl.length() - 1; i >= 0; i--) {
                final String nm = dl.getString(i);
                if (nm.toLowerCase(Locale.ROOT).contains(ql)) {
                    nextClick = () -> { try { startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)); } catch (Exception ignored) { } };
                    result(out, "ملف محمّل", R.drawable.i_book, nm, null, q);
                    n++;
                }
            }
        } catch (Exception ignored) { }
        for (String k : st.p.getAll().keySet()) {
            if (k.startsWith("note_") && String.valueOf(st.get(k)).toLowerCase(Locale.ROOT).contains(ql)) {
                result(out, "ملاحظة", R.drawable.i_edit, st.get(k), null, q);
                n++;
            }
        }
        if (n == 0) Ui.add(out, Ui.tv(this, L.f("ما لقيت شي لـ «{0}»", q), 14, Ui.MUTED, false), 18);
    }

    String courseName(String id) {
        try {
            JSONArray cs = arr("c_courses", "courses");
            for (int i = 0; i < cs.length(); i++) if (id.equals(cs.getJSONObject(i).optString("id")))
                return android.text.Html.fromHtml(cs.getJSONObject(i).optString("fullname")).toString();
        } catch (Exception ignored) { }
        return "";
    }

    void result(LinearLayout out, String kind, int ic, String title, String sub, String q) {
        LinearLayout c = Ui.card(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 14));
        f.addView(Ui.icon(this, ic, Ui.ACCENT, 20), new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        c.addView(f, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, kind, 11, Ui.TERRA_D, true));
        TextView tt = Ui.tv(this, "", 14, Ui.INK, true);
        tt.setText(highlight(android.text.Html.fromHtml(title).toString(), q));
        tt.setMaxLines(3);
        t.addView(tt);
        Ui.margin(tt, 0, 2, 0, 0);
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.tv(this, android.text.Html.fromHtml(sub).toString(), 12, Ui.MUTED, false);
            s.setMaxLines(2);
            t.addView(s);
            Ui.margin(s, 0, 3, 0, 0);
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.setMarginStart(Ui.dp(this, 12));
        c.addView(t, tl);
        if (nextClick != null) { final Runnable rr = nextClick; c.setOnClickListener(v -> rr.run()); nextClick = null; }
        Ui.add(out, c, 10);
    }

    Runnable nextClick;

    static CharSequence highlight(String s, String q) {
        SpannableString sp = new SpannableString(s);
        String sl = s.toLowerCase(Locale.ROOT), ql = q.toLowerCase(Locale.ROOT);
        int i = sl.indexOf(ql);
        while (i >= 0) {
            sp.setSpan(new BackgroundColorSpan(0x55E37850), i, i + ql.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            i = sl.indexOf(ql, i + ql.length());
        }
        return sp;
    }

    JSONArray arr(String key, String field) throws Exception {
        String s = st.get(key);
        JSONArray a = s == null ? null : new JSONObject(s).optJSONArray(field);
        return a == null ? new JSONArray() : a;
    }

    int hits(LinearLayout out, String ql, String q, String kind, int ic, JSONArray a, String f1, String f2) {
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String t = o.optString(f1), d = f2.isEmpty() ? "" : o.opt(f2) instanceof JSONObject ? ((JSONObject) o.opt(f2)).optString("fullname") : o.optString(f2);
            if ((t + " " + d).toLowerCase(Locale.ROOT).contains(ql)) { result(out, kind, ic, t, d, q); n++; }
        }
        return n;
    }

    // حول
    void buildAbout() {
        FrameLayout hero = new FrameLayout(this);
        float r = Ui.dp(this, 32);
        GradientDrawable g = Ui.rect(this, Ui.GREEN, 0);
        g.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        hero.setBackground(g);
        hero.setClipToOutline(true);
        hero.addView(new Ui.Deco(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout hc = Ui.col(this);
        hc.setGravity(Gravity.CENTER);
        hc.setPadding(Ui.dp(this, 20), Ui.dp(this, 50), Ui.dp(this, 20), Ui.dp(this, 36));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_mark);
        hc.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84)));
        TextView n = Ui.tv(this, "جامعتي ـ ثمرة", 30, Ui.CREAM, true);
        n.setGravity(Gravity.CENTER);
        Ui.add(hc, n, 8);
        TextView s = Ui.tv(this, "شغلنا بثمر · Built to Yield", 14, Ui.TERRA, false);
        s.setGravity(Gravity.CENTER);
        Ui.add(hc, s, 4);
        hero.addView(hc);
        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.ripple(this, 0x24F7F5F0, 0x33E37850, 22));
        back.addView(Ui.icon(this, R.drawable.i_back, Ui.CREAM, 24), new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.TOP | Gravity.START);
        bl.setMargins(Ui.dp(this, 16), Ui.dp(this, 18), 0, 0);
        hero.addView(back, bl);
        root.addView(hero);

        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout b = Ui.col(this);
        int p = Ui.dp(this, 16);
        b.setPadding(p, Ui.dp(this, 8), p, p);
        sv.addView(b);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        Object[][] items = {
                {R.drawable.i_lock, "خصوصيتك أولاً", "كلمة المرور تروح لموقع جامعتك مباشرة ولا تنحفظ. وعند تسجيل الخروج نمسح كل شي من جوالك."},
                {R.drawable.i_bolt, "خفيف وسريع", "حجمه بالكيلوبايت، ويشتغل على الجوالات القديمة من أندرويد 5."},
                {R.drawable.i_cloud_off, "ما بيوقف مع النت", "بيعرض آخر نسخة محفوظة لما ينقطع، وبيعيد المحاولة لحاله لما يكون ضعيف."},
                {R.drawable.i_info, "مستقل", "ثمرة غير تابع لشركة Moodle ولا لأي جامعة. بيعرض بياناتك من موقع جامعتك كما هي. بدون إعلانات."}};
        for (int i = 0; i < items.length; i++) {
            LinearLayout c = Ui.card(this);
            c.setOrientation(LinearLayout.HORIZONTAL);
            FrameLayout f = new FrameLayout(this);
            f.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 16));
            f.addView(Ui.icon(this, (Integer) items[i][0], Ui.ACCENT, 22), new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
            c.addView(f, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, (String) items[i][1], 15, Ui.INK, true));
            TextView d = Ui.tv(this, (String) items[i][2], 13, Ui.MUTED, false);
            t.addView(d);
            Ui.margin(d, 0, 4, 0, 0);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(this, 14));
            c.addView(t, tl);
            Ui.add(b, c, i == 0 ? 8 : 10);
            Ui.rise(c, 80 + i * 60);
        }
        TextView pv = Ui.button(this, "سياسة الخصوصية", true);
        pv.setOnClickListener(v -> startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "privacy")));
        Ui.add(b, pv, 16);
        TextView web = Ui.button(this, "زيارة موقعنا · thamara.tech", false);
        web.setOnClickListener(v -> site());
        Ui.add(b, web, 10);
        TextView foot = Ui.tv(this, "thamara.tech · الإصدار 1.0", 12, Ui.MUTED, false);
        foot.setGravity(Gravity.CENTER);
        Ui.add(b, foot, 20);
    }

    // كم أحتاج؟
    EditText pe, pcm, pfm, ptp, pg, pcr, pnc, ptg, pms;
    TextView r1, r2;

    final TextWatcher plive = new TextWatcher() {
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        public void onTextChanged(CharSequence s, int a, int b, int c) { }
        public void afterTextChanged(Editable e) { pcalc(); }
    };

    EditText pf(LinearLayout row, String label, String hint, String def) {
        LinearLayout c = Ui.col(this);
        TextView l = Ui.tv(this, label, 12, Ui.MUTED, true);
        c.addView(l);
        EditText e = small(hint);
        e.removeTextChangedListener(live);
        e.addTextChangedListener(plive);
        if (def != null) e.setText(def);
        Ui.add(c, e, 6);
        Ui.weight(row, c, 1, 8);
        return e;
    }

    void predict() {
        // 1) الدرجة المطلوبة في النهائي
        LinearLayout a = Ui.card(this);
        a.addView(Ui.tv(this, "كم أحتاج في النهائي؟", 16, Ui.INK, true));
        TextView h1 = Ui.tv(this, "اكتب درجة أعمال الفصل ودرجة النهائي، وبنقلك كم لازم تجيب لتوصل للنسبة اللي تريدها.", 12, Ui.MUTED, false);
        Ui.add(a, h1, 4);
        LinearLayout ra = Ui.row(this);
        pe = pf(ra, "درجة أعمالي", "مثلاً 38", null);
        pcm = pf(ra, "من", "50", "50");
        Ui.add(a, ra, 14);
        LinearLayout rb = Ui.row(this);
        pfm = pf(rb, "درجة النهائي", "50", "50");
        ptp = pf(rb, "النسبة المطلوبة %", "60", "60");
        Ui.add(a, rb, 10);
        r1 = Ui.tv(this, "—", 15, Ui.INK, true);
        r1.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 14));
        r1.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        Ui.add(a, r1, 14);
        Ui.add(body, a, 4);

        // 2) المعدل المطلوب هذا الفصل
        LinearLayout b = Ui.card(this);
        b.addView(Ui.tv(this, "كم لازم يكون معدل الفصل؟", 16, Ui.INK, true));
        TextView h2 = Ui.tv(this, "لو بدك توصل لمعدل تراكمي معيّن، هذا المعدل اللي تحتاجه هالفصل.", 12, Ui.MUTED, false);
        Ui.add(b, h2, 4);
        LinearLayout rc = Ui.row(this);
        pg = pf(rc, "معدلي الحالي", "3.2", null);
        pcr = pf(rc, "ساعاتي المنجزة", "60", null);
        Ui.add(b, rc, 14);
        LinearLayout rd = Ui.row(this);
        pnc = pf(rd, "ساعات هذا الفصل", "15", null);
        ptg = pf(rd, "المعدل المطلوب", "3.5", null);
        Ui.add(b, rd, 10);
        LinearLayout re = Ui.row(this);
        pms = pf(re, "أعلى معدل بمقياسك", "4", "4");
        re.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        Ui.add(b, re, 10);
        r2 = Ui.tv(this, "—", 15, Ui.INK, true);
        r2.setBackground(Ui.rect(this, Ui.SOFT_GREEN, 14));
        r2.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        Ui.add(b, r2, 14);
        Ui.add(body, b, 12);
        pcalc();
    }

    static String n1(double v) {
        return Math.abs(v - Math.rint(v)) < 0.005 ? String.valueOf((long) Math.rint(v)) : String.format(Locale.US, "%.2f", v);
    }

    void pcalc() {
        if (r1 == null || r2 == null || pe == null || ptg == null) return;
        double e = num(pe), cm = num(pcm), fm = num(pfm), tp = num(ptp);
        if (Double.isNaN(e) || Double.isNaN(cm) || Double.isNaN(fm) || Double.isNaN(tp) || cm + fm <= 0) r1.setText(L.t("اكتب الأرقام لتظهر النتيجة"));
        else {
            double need = tp / 100 * (cm + fm) - e;
            if (need <= 0) r1.setText(L.t("ناجح من الآن، حتى لو جبت صفر بالنهائي 🎉"));
            else if (need > fm) r1.setText(L.f("حتى لو جبت العلامة الكاملة، بتوصل {0} فقط من {1}", n1(e + fm), n1(cm + fm)));
            else r1.setText(L.f("لازم تجيب {0} من {1} في النهائي (يعني {2} بالمئة)", n1(need), n1(fm), n1(need / fm * 100)));
        }
        double g = num(pg), cr = num(pcr), nc = num(pnc), tg = num(ptg), ms = num(pms);
        if (Double.isNaN(g) || Double.isNaN(cr) || Double.isNaN(nc) || Double.isNaN(tg) || nc <= 0) r2.setText(L.t("اكتب الأرقام لتظهر النتيجة"));
        else {
            double need = (tg * (cr + nc) - g * cr) / nc;
            if (!Double.isNaN(ms) && need > ms + 0.0001) r2.setText(L.f("ما بيصير هالفصل: بتحتاج {0} وأعلى معدل عندك {1}. جرّب هدفاً أقرب أو وزّعه على فصلين", n1(need), n1(ms)));
            else if (need <= 0) r2.setText(L.t("بتوصل هدفك من الآن 🎉"));
            else r2.setText(L.f("لازم يكون معدل هالفصل {0} على الأقل", n1(need)));
        }
    }

    // محتوى المادة
    LinearLayout courseBody;
    boolean courseHas;

    void course() {
        final String id = getIntent().getStringExtra("course");
        courseBody = Ui.col(this);
        Ui.add(body, courseBody, 0);
        final String cached = st.get("c_course_" + id);
        courseHas = cached != null;
        if (cached != null) drawCourse(cached, id);
        else courseBody.addView(Ui.skeleton(this, 4));
        final Moodle mo = new Moodle(st);
        new Thread(() -> {
            String err = null, out = null;
            try { out = mo.course(id); } catch (Exception e) { err = Moodle.why(e); }
            final String o = out, e2 = err;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (o != null) { courseBody.removeAllViews(); drawCourse(o, id); }
                else if (!courseHas) { courseBody.removeAllViews(); courseBody.addView(msgCard(e2)); }
            });
        }).start();
    }


    // تقويم الواجبات: شهر كامل، والأيام المزدحمة بتتلوّن
    int calY, calM, calSel = -1;
    LinearLayout calBody;

    void calendar() {
        Calendar c = Calendar.getInstance();
        calY = c.get(Calendar.YEAR);
        calM = c.get(Calendar.MONTH);
        calSel = c.get(Calendar.DAY_OF_MONTH);
        calBody = Ui.col(this);
        Ui.add(body, calBody, 0);
        drawCal();
    }

    void drawCal() {
        calBody.removeAllViews();
        // الواجبات حسب اليوم (غير المنجزة بس)
        java.util.HashMap<Integer, ArrayList<JSONObject>> byDay = new java.util.HashMap<>();
        try {
            String raw = st.get("c_events");
            JSONArray ev = raw == null ? null : new JSONObject(raw).optJSONArray("events");
            for (int i = 0; ev != null && i < ev.length(); i++) {
                JSONObject e = ev.getJSONObject(i);
                if (st.isDone(Store.evKey(e))) continue;
                Calendar d = Calendar.getInstance();
                d.setTimeInMillis(e.optLong("timesort") * 1000);
                if (d.get(Calendar.YEAR) != calY || d.get(Calendar.MONTH) != calM) continue;
                int k = d.get(Calendar.DAY_OF_MONTH);
                if (!byDay.containsKey(k)) byDay.put(k, new ArrayList<>());
                byDay.get(k).add(e);
            }
        } catch (Exception ignored) { }

        Calendar first = Calendar.getInstance();
        first.clear();
        first.set(calY, calM, 1, 12, 0);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = Ui.tv(this, "‹", 28, Ui.ACCENT, true);
        prev.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        prev.setOnClickListener(v -> { calM--; if (calM < 0) { calM = 11; calY--; } calSel = -1; drawCal(); });
        TextView next = Ui.tv(this, "›", 28, Ui.ACCENT, true);
        next.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        next.setOnClickListener(v -> { calM++; if (calM > 11) { calM = 0; calY++; } calSel = -1; drawCal(); });
        head.addView(prev);
        TextView mt = Ui.tv(this, Ui.fmt(first.getTimeInMillis() / 1000, "MMMM yyyy"), 18, Ui.INK, true);
        mt.setGravity(Gravity.CENTER);
        head.addView(mt, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(next);
        calBody.addView(head);

        // الأسبوع عندنا بيبدأ سبت
        String[] ar = {"سبت", "أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة"}, en = {"Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"};
        LinearLayout wk = Ui.row(this);
        for (int i = 0; i < 7; i++) {
            TextView w = Ui.tv(this, L.rtl ? ar[i] : en[i], 11, Ui.MUTED, true);
            w.setGravity(Gravity.CENTER);
            wk.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        }
        Ui.add(calBody, wk, 14);

        int dow = first.get(Calendar.DAY_OF_WEEK);
        int offset = dow == Calendar.SATURDAY ? 0 : dow;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        Calendar now = Calendar.getInstance();
        boolean thisMonth = now.get(Calendar.YEAR) == calY && now.get(Calendar.MONTH) == calM;
        int today = now.get(Calendar.DAY_OF_MONTH);
        int cell = 0;
        LinearLayout rowL = null;
        for (int n = 0; n < offset + days || cell % 7 != 0; n++, cell++) {
            if (cell % 7 == 0) { rowL = Ui.row(this); Ui.add(calBody, rowL, 6); }
            int day = n - offset + 1;
            LinearLayout box = Ui.col(this);
            box.setGravity(Gravity.CENTER);
            if (day >= 1 && day <= days) {
                final int dd = day;
                int cnt = byDay.containsKey(day) ? byDay.get(day).size() : 0;
                boolean sel = day == calSel;
                int tint = cnt == 0 ? 0x00000000 : cnt == 1 ? 0x33E37850 : cnt == 2 ? 0x66E37850 : 0x99C8432F;
                if (sel) box.setBackground(Ui.rect(this, Ui.GREEN, 14));
                else if (thisMonth && day == today) box.setBackground(Ui.stroke(this, tint, Ui.TERRA, 14, 2));
                else box.setBackground(Ui.rect(this, tint, 14));
                TextView num = Ui.tv(this, String.valueOf(day), 14, sel ? Ui.CREAM : Ui.INK, cnt > 0 || sel);
                num.setGravity(Gravity.CENTER);
                box.addView(num);
                if (cnt > 0) {
                    TextView dot = Ui.tv(this, cnt > 3 ? "3+" : String.valueOf(cnt), 10, sel ? Ui.TERRA : Ui.TERRA_D, true);
                    dot.setGravity(Gravity.CENTER);
                    box.addView(dot);
                }
                box.setOnClickListener(v -> { calSel = dd; drawCal(); });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1);
            lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
            rowL.addView(box, lp);
        }

        // مفتاح الألوان + اليوم المختار
        Ui.add(calBody, Ui.tv(this, "كل ما اللون أغمق = أيام أكثر ازدحاماً بالتسليم", 12, Ui.MUTED, false), 14);
        if (calSel > 0) {
            ArrayList<JSONObject> list = byDay.get(calSel);
            Calendar sd = Calendar.getInstance();
            sd.clear();
            sd.set(calY, calM, calSel, 12, 0);
            Ui.add(calBody, Ui.tv(this, Ui.fmt(sd.getTimeInMillis() / 1000, "EEEE، d MMMM"), 16, Ui.INK, true), 18);
            if (list == null || list.isEmpty()) {
                Ui.add(calBody, msgCard(L.t("ما في تسليمات هاليوم")), 8);
            } else {
                java.util.Collections.sort(list, (x, y) -> Long.compare(x.optLong("timesort"), y.optLong("timesort")));
                for (final JSONObject e : list) {
                    LinearLayout r = Ui.card(this);
                    r.addView(Ui.tv(this, android.text.Html.fromHtml(e.optString("name")).toString(), 14, Ui.INK, true));
                    JSONObject co = e.optJSONObject("course");
                    String cn = co == null ? "" : co.optString("fullname", co.optString("shortname"));
                    TextView sub = Ui.tv(this, (cn.isEmpty() ? "" : cn + "  ·  ") + Ui.fmt(e.optLong("timesort"), "h:mm a"), 12, Ui.MUTED, false);
                    Ui.add(r, sub, 4);
                    r.setOnClickListener(v -> { if (!e.optString("url").isEmpty()) startActivity(new Intent(this, WebActivity.class).putExtra("url", e.optString("url"))); });
                    Ui.add(calBody, r, 8);
                }
            }
        }
    }

    // إعلانات المواد (منتدى الإعلانات عند الدكاترة)
    void ann() {
        courseBody = Ui.col(this);
        Ui.add(body, courseBody, 0);
        final String cached = st.get("c_ann");
        courseHas = cached != null;
        if (cached != null) drawAnn(cached); else courseBody.addView(Ui.skeleton(this, 4));
        final Moodle mo = new Moodle(st);
        new Thread(() -> {
            String err = null, out = null;
            try { out = mo.fetch("ann"); } catch (Exception e) { err = Moodle.why(e); }
            final String o = out, e2 = err;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (o != null) drawAnn(o);
                else if (!courseHas) { courseBody.removeAllViews(); courseBody.addView(msgCard(e2)); }
            });
        }).start();
    }

    void drawAnn(String json) {
        courseBody.removeAllViews();
        try {
            JSONArray a = new JSONArray(json);
            if (a.length() == 0) { courseBody.addView(msgCard(L.t("ما لقيت إعلانات. ممكن مواديك ما فيها منتدى إعلانات أو لسا ما نزّل الدكاترة شي."))); return; }
            for (int i = 0; i < a.length(); i++) {
                final JSONObject o = a.getJSONObject(i);
                LinearLayout c = Ui.card(this);
                c.addView(Ui.tv(this, o.optString("t"), 15, Ui.INK, true));
                Ui.add(c, Ui.tv(this, o.optString("c"), 12, Ui.MUTED, false), 4);
                c.setOnClickListener(v -> startActivity(new Intent(this, WebActivity.class).putExtra("url", o.optString("u"))));
                Ui.add(courseBody, c, i == 0 ? 0 : 10);
            }
        } catch (Exception e) { courseBody.addView(msgCard(null)); }
    }

    // تنزيل كل ملفات المادة مرة وحدة. مدير التنزيلات بيكمّل لحاله لما النت يرجع
    void downloadAll(final String json) {
        android.widget.Toast.makeText(this, L.t("جاري تجهيز الملفات…"), android.widget.Toast.LENGTH_SHORT).show();
        final Moodle mo = new Moodle(st);
        new Thread(() -> {
            int started = 0, skipped = 0;
            String err = null;
            try {
                JSONArray secs = new JSONObject(json).optJSONArray("sections");
                java.util.ArrayList<String> urls = new java.util.ArrayList<>();
                for (int i = 0; secs != null && i < secs.length(); i++) {
                    JSONArray its = secs.getJSONObject(i).getJSONArray("items");
                    for (int k = 0; k < its.length(); k++) if (its.getJSONObject(k).optString("type").matches("resource|file") && !its.getJSONObject(k).optBoolean("lock")) urls.add(its.getJSONObject(k).optString("url"));
                }
                android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                for (String u : urls) {
                    String f = mo.resolveFile(u);
                    if (f == null) continue;
                    String name = android.webkit.URLUtil.guessFileName(f.replaceAll("[?#].*$", ""), null, null);
                    if (st.hasDl(name)) { skipped++; continue; }
                    android.app.DownloadManager.Request r = new android.app.DownloadManager.Request(android.net.Uri.parse(f));
                    if (tokenless(f)) r.addRequestHeader("Cookie", mo.cookieHeader());
                    r.addRequestHeader("User-Agent", mo.ua != null ? mo.ua : Moodle.UA);
                    r.setTitle(name);
                    r.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalFilesDir(this, android.os.Environment.DIRECTORY_DOWNLOADS, name);
                    dm.enqueue(r);
                    st.markDl(name);
                    started++;
                }
            } catch (Exception e) { err = Moodle.why(e); }
            final int a = started, b = skipped;
            final String e2 = err;
            runOnUiThread(() -> android.widget.Toast.makeText(this, e2 != null ? e2
                    : a == 0 && b == 0 ? L.t("ما لقيت ملفات للتنزيل في هالمادة")
                    : L.f("بدأ تنزيل {0} ملف (و{1} منزّلة من قبل)", String.valueOf(a), String.valueOf(b)), android.widget.Toast.LENGTH_LONG).show());
        }).start();
    }

    static boolean tokenless(String u) { return !u.contains("token="); }

    // درجات المادة بالتفصيل
    void cgrades() {
        final String id = getIntent().getStringExtra("course");
        courseBody = Ui.col(this);
        Ui.add(body, courseBody, 0);
        final String cached = st.get("c_cg_" + id);
        courseHas = cached != null;
        if (cached != null) drawCg(cached); else courseBody.addView(Ui.skeleton(this, 4));
        final Moodle mo = new Moodle(st);
        new Thread(() -> {
            String err = null, out = null;
            try { out = mo.courseGrades(id); } catch (Exception e) { err = Moodle.why(e); }
            final String o = out, e2 = err;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (o != null) drawCg(o);
                else if (!courseHas) { courseBody.removeAllViews(); courseBody.addView(msgCard(e2)); }
            });
        }).start();
    }

    void drawCg(String json) {
        courseBody.removeAllViews();
        try {
            JSONArray a = new JSONArray(json);
            if (a.length() == 0) { courseBody.addView(msgCard(L.t("ما لقيت تفاصيل درجات لهالمادة. ممكن الدكتور ما نشر الدرجات بعد."))); return; }
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                boolean cat = o.optBoolean("cat");
                String g = o.optString("g"), rg = o.optString("r"), p = o.optString("p");
                LinearLayout c = Ui.card(this);
                LinearLayout top = Ui.row(this);
                top.addView(Ui.tv(this, o.optString("n"), cat ? 15 : 14, cat ? Ui.ACCENT : Ui.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
                boolean has = !g.isEmpty() && !g.equals("-");
                double pc = Double.NaN;
                try { pc = Double.parseDouble(p.replaceAll("[^0-9.]", "")); } catch (Exception ignored) { }
                int col = Double.isNaN(pc) ? Ui.MUTED : pc >= 85 ? Ui.OK : pc >= 60 ? Ui.WARN : Ui.DANGER;
                top.addView(Ui.chip(this, has ? g : "—", col, (col & 0x00FFFFFF) | 0x24000000));
                c.addView(top);
                if (has) {
                    String sub = (rg.isEmpty() ? "" : L.t("من") + " \u200E" + rg + "\u200E") + (p.isEmpty() ? "" : "  ·  \u200E" + p + "\u200E");
                    if (!sub.isEmpty()) { TextView s = Ui.tv(this, sub, 12, Ui.MUTED, false); c.addView(s); Ui.margin(s, 0, 4, 0, 0); }
                    if (!Double.isNaN(pc))
                        Ui.add(c, new Ui.Bar(this, (float) Math.min(1, pc / 100), col), 10);
                }
                Ui.add(courseBody, c, i == 0 ? 0 : 10);
                if (!Double.isNaN(pc)) { View bar = c.getChildAt(c.getChildCount() - 1); if (bar instanceof Ui.Bar) bar.getLayoutParams().height = Ui.dp(this, 7); }
            }
        } catch (Exception e) { courseBody.addView(msgCard(null)); }
    }

    // ما وصلني تذكير؟
    void bg() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.tv(this, "بعض أنواع الجوالات (شاومي، هواوي، أوبو، سامسونج…) بتوقف التطبيقات في الخلفية لتوفير البطارية، وهيك التذكيرات ما بتوصل. جرّب هالخطوات:", 14, Ui.INK, false));
        String[] steps = {"1. اسمح بالإشعارات للتطبيق.", "2. اختر «بدون قيود» أو «غير محسّن» في البطارية للتطبيق.",
                "3. فعّل «التشغيل التلقائي» (Autostart) إن وُجد في إعدادات جوالك.", "4. ثبّت التطبيق في قائمة التطبيقات الأخيرة (قفل) إن كان جوالك بيغلقه."};
        for (String x : steps) Ui.add(c, Ui.tv(this, x, 14, Ui.MUTED, false), 10);
        Ui.add(body, c, 8);
        TextView n = Ui.button(this, "إعدادات إشعارات التطبيق", true);
        n.setOnClickListener(v -> { try { startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())); } catch (Exception ignored) { } });
        Ui.add(body, n, 16);
        TextView b = Ui.button(this, "إعدادات البطارية", false);
        b.setOnClickListener(v -> { try { startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) { } } });
        Ui.add(body, b, 10);
    }

    View msgCard(String t) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.tv(this, t == null ? "تعذّر تحميل المادة" : t, 14, Ui.INK, false));
        return c;
    }

    // روابط برّا مودل (يوتيوب، درايف…) بتفتح بتطبيقها
    void go(String u) {
        try {
            if (u.startsWith(new Moodle(st).base)) startActivity(new Intent(this, WebActivity.class).putExtra("url", u));
            else startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u)));
        } catch (Exception ignored) { }
    }

    static String typeName(String t) {
        switch (t) {
            case "resource": case "file": return "ملف";
            case "label": return "نص";
            case "video": return "فيديو";
            case "folder": return "مجلد";
            case "assign": return "واجب";
            case "quiz": return "اختبار";
            case "forum": return "نقاش";
            case "url": return "رابط";
            case "page": return "صفحة";
            case "bigbluebuttonbn": case "zoom": return "لقاء";
            default: return "نشاط";
        }
    }

    static int typeColor(String t) {
        switch (t) {
            case "resource": case "folder": case "file": return Ui.PALETTE[0];
            case "assign": return Ui.TERRA_D;
            case "quiz": return Ui.PALETTE[3];
            case "forum": return Ui.PALETTE[2];
            default: return Ui.PALETTE[5];
        }
    }

    void drawCourse(String json, String id) {
        try {
            JSONArray secs = new JSONObject(json).optJSONArray("sections");
            LinearLayout gb = Ui.card(this);
            gb.setOrientation(LinearLayout.HORIZONTAL);
            gb.setGravity(Gravity.CENTER_VERTICAL);
            gb.addView(Ui.icon(this, R.drawable.i_chart, Ui.ACCENT, 22));
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, -2, 1);
            gl.setMarginStart(Ui.dp(this, 12));
            gb.addView(Ui.tv(this, "درجاتي في هالمادة بالتفصيل", 15, Ui.INK, true), gl);
            gb.addView(Ui.icon(this, R.drawable.i_chev, Ui.MUTED, 20));
            gb.setOnClickListener(v -> startActivity(new Intent(this, ToolActivity.class).putExtra("tool", "cgrades")
                    .putExtra("course", id).putExtra("name", getIntent().getStringExtra("name"))));
            Ui.add(courseBody, gb, 4);
            LinearLayout da = Ui.card(this);
            da.setOrientation(LinearLayout.HORIZONTAL);
            da.setGravity(Gravity.CENTER_VERTICAL);
            da.addView(Ui.icon(this, R.drawable.i_cloud_off, Ui.ACCENT, 22));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(0, -2, 1);
            dl.setMarginStart(Ui.dp(this, 12));
            LinearLayout dt = Ui.col(this);
            dt.addView(Ui.tv(this, "نزّل كل ملفات المادة", 15, Ui.INK, true));
            dt.addView(Ui.tv(this, "بتضل عندك بدون نت، والتنزيل بيكمل لحاله لو النت قطع", 12, Ui.MUTED, false));
            da.addView(dt, dl);
            da.setOnClickListener(v -> downloadAll(json));
            Ui.add(courseBody, da, 10);
            if (secs == null || secs.length() == 0) {
                courseBody.addView(msgCard(L.t("ما قدرت أقرأ محتوى المادة هون. افتحها في المتصفح من الزر تحت.")));
            }
            for (int i = 0; secs != null && i < secs.length(); i++) {
                JSONObject sc = secs.getJSONObject(i);
                String nm = sc.optString("name");
                if (!nm.isEmpty()) Ui.add(courseBody, Ui.tv(this, nm, 15, Ui.ACCENT, true), i == 0 ? 4 : 20);
                JSONArray its = sc.getJSONArray("items");
                for (int k = 0; k < its.length(); k++) {
                    final JSONObject o = its.getJSONObject(k);
                    LinearLayout r = Ui.card(this);
                    r.setOrientation(LinearLayout.HORIZONTAL);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    r.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                    String ty = o.optString("type");
                    int col = typeColor(ty);
                    TextView chip = Ui.chip(this, typeName(ty), col, (col & 0x00FFFFFF) | 0x24000000);
                    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
                    cl.setMarginEnd(Ui.dp(this, 12));
                    r.addView(chip, cl);
                    r.addView(Ui.tv(this, o.optString("name"), ty.equals("label") ? 13 : 14, Ui.INK, !ty.equals("label")), new LinearLayout.LayoutParams(0, -2, 1));
                    if (o.optBoolean("lock")) { r.addView(Ui.icon(this, R.drawable.i_lock, Ui.MUTED, 18)); r.setAlpha(0.6f); r.setContentDescription(o.optString("name") + "، " + L.t("مقفل حالياً")); }
                    r.setOnClickListener(v -> {
                        if (o.optBoolean("lock")) android.widget.Toast.makeText(this, L.t("مقفل حالياً. شوف شرط الفتح بصفحة المادة"), android.widget.Toast.LENGTH_LONG).show();
                        go(o.optString("url"));
                    });
                    Ui.add(courseBody, r, 8);
                }
            }
            TextView web = Ui.button(this, "فتح المادة في المتصفح الداخلي", false);
            web.setOnClickListener(v -> startActivity(new Intent(this, WebActivity.class).putExtra("url", new Moodle(st).base + "/course/view.php?id=" + id)));
            Ui.add(courseBody, web, 20);
        } catch (Exception e) { courseBody.addView(msgCard(null)); }
    }

    void site() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://thamara.tech"))); }
        catch (Exception e) { android.widget.Toast.makeText(this, "thamara.tech", android.widget.Toast.LENGTH_LONG).show(); }
    }

    // سياسة الخصوصية
    void privacy() {
        String[][] sec = {
            {"آخر تحديث", "ديسمبر 2026. هذه السياسة تخص تطبيق «ثمرة» من ثمرة (thamara.tech)."},
            {"ما هو التطبيق", "ثمرة تطبيق مجاني يعرض بياناتك من موقع مودل الخاص بجامعتك: المواد والمهام والدرجات والإشعارات. هو غير تابع لـ Moodle ولا لأي جامعة."},
            {"ما الذي نجمعه", "يرسل التطبيق عند فتحه رقماً عشوائياً ينشئه بنفسه مع اسم التطبيق ورقم الإصدار ونوع المنصة، لعدّ التثبيتات والمستخدمين النشطين. لا يُرسل اسمك أو بريدك أو أي من محتوى التطبيق، ولا يُسجَّل عنوان IP. ما في حسابات عندنا، وما في خادم وسيط، وما في إعلانات."},
            {"كلمة المرور", "تُرسل كلمة المرور إلى موقع جامعتك مباشرة عبر اتصال مشفّر (HTTPS) لتسجيل الدخول فقط، ولا تُحفظ على جوالك ولا في أي مكان."},
            {"ما يُحفظ على جوالك", "بعد الدخول يُحفظ على جوالك فقط: جلسة الدخول (كوكيز الجامعة، أو توكن Moodle Mobile إذا دخلت بالطريقة البديلة)، ونسخة من مواديك ومهامك ودرجاتك وإشعاراتك لعرضها بدون نت، وملاحظاتك، والواجبات اللي علّمتها «تم»، وأسماء الملفات اللي نزّلتها، وعدّاداتك وحسابات المعدل وتفضيلاتك (المظهر واللغة وأوقات التذكير). إذا أضفت أكثر من حساب، تُحفظ جلسة كل حساب وبياناته منفصلة على جوالك. كل ذلك داخل مساحة التطبيق الخاصة ولا يُرسل لأي جهة. ويُحفظ أيضاً رقم العدّ العشوائي وتاريخ آخر إرسال."},
            {"الاتصال بالإنترنت", "يتصل التطبيق بموقع جامعتك، وبموقعنا thamara.tech لفحص وجود تحديث وجلب قائمة الجامعات المحدّثة، ولإرسال رقم العدّ المذكور أعلاه مرة واحدة يومياً كحد أقصى. لا يتصل بأي خادم آخر."},
            {"الإشعارات والتذكيرات", "تُجدول التذكيرات (قبل موعد التسليم بالأوقات اللي تختارها) محلياً على جوالك، ويفحص التطبيق الجديد دورياً من موقع جامعتك للحساب الحالي. يمكنك إيقافها من إعدادات التطبيق أو النظام."},
            {"الأذونات", "الإنترنت (للاتصال بالجامعة)، الإشعارات (للتذكيرات)، والتشغيل بعد إعادة التشغيل (لإعادة جدولة التذكيرات)."},
            {"حذف بياناتك", "من «المزيد» يمكنك تسجيل الخروج من حساب واحد (فتُمسح بياناته فقط)، أو «مسح كل الحسابات وبيانات التطبيق» فتُمسح كل بياناتك والتذكيرات والكوكيز فوراً. يبقى رقم العدّ العشوائي فقط، ويُمسح مع حذف التطبيق."},
            {"الأطفال", "التطبيق موجّه لطلبة الجامعات ولا يجمع بيانات شخصية من أحد."},
            {"التغييرات والتواصل", "إذا تغيّرت هذه السياسة سننشر النسخة الجديدة في التطبيق وعلى thamara.tech. للتواصل: عبر موقعنا thamara.tech."}};
        for (int i = 0; i < sec.length; i++) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.tv(this, sec[i][0], 15, Ui.ACCENT, true));
            TextView d = Ui.tv(this, sec[i][1], 14, Ui.INK, false);
            Ui.add(c, d, 6);
            Ui.add(body, c, i == 0 ? 4 : 10);
        }
        TextView web = Ui.button(this, "زيارة موقعنا · thamara.tech", false);
        web.setOnClickListener(v -> site());
        Ui.add(body, web, 16);
    }
}
