package tech.thamara.app;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** أدوات ثمرة: حاسبة المعدل، عدّاد الامتحانات، الملاحظات، البحث بدون نت، حول. */
public class ToolActivity extends Activity {
    Store st;
    LinearLayout body;
    String mode;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Store(this);
        mode = getIntent().getStringExtra("tool");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Brand.CREAM);
        String title = "gpa".equals(mode) ? "حاسبة المعدل" : "countdown".equals(mode) ? "عدّاد الامتحانات"
                : "notes".equals(mode) ? "الملاحظات" : "search".equals(mode) ? "بحث بدون نت" : "حول ثمرة";
        root.addView(MainActivity.header(this, title, "رجوع", v -> finish()));
        ScrollView sv = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Brand.dp(this, 16);
        body.setPadding(p, p, p, p);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        switch (mode) {
            case "gpa": gpa(); break;
            case "countdown": countdown(); break;
            case "notes": notes(); break;
            case "search": search(); break;
            default: about();
        }
    }

    // ---------- حاسبة المعدل (بمقياس جامعتك: تكتب النقاط كما هي) ----------
    LinearLayout rows;
    EditText prevGpa, prevCr;
    TextView result;

    void gpa() {
        body.addView(Brand.tv(this, "اكتب عدد الساعات وعلامة كل مادة بمقياس جامعتك (4.0 أو 100 أو غيره)، والنتيجة بنفس المقياس.", 13, Brand.MUTED, false));
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        Brand.add(body, rows, 10);
        for (int i = 0; i < 5; i++) addRow();
        TextView add = Brand.button(this, "+ مادة", false);
        add.setOnClickListener(v -> addRow());
        Brand.add(body, add, 10);
        Brand.add(body, Brand.tv(this, "للمعدل التراكمي (اختياري)", 14, Brand.GREEN, true), 18);
        prevGpa = Brand.input(this, "معدلك التراكمي السابق", Brand.DEC);
        prevCr = Brand.input(this, "ساعاتك المنجزة سابقاً", Brand.DEC);
        Brand.add(body, prevGpa, 8);
        Brand.add(body, prevCr, 8);
        TextView go = Brand.button(this, "احسب", true);
        go.setOnClickListener(v -> calc());
        Brand.add(body, go, 16);
        result = Brand.tv(this, "", 17, Brand.GREEN, true);
        result.setGravity(Gravity.CENTER);
        Brand.add(body, result, 14);
    }

    void addRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        EditText c = Brand.input(this, "الساعات", Brand.DEC), g = Brand.input(this, "العلامة", Brand.DEC);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginEnd(Brand.dp(this, 8));
        r.addView(c, lp);
        r.addView(g, new LinearLayout.LayoutParams(0, -2, 1));
        Brand.add(rows, r, 8);
    }

    static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim()); } catch (Exception x) { return Double.NaN; }
    }

    void calc() {
        double sum = 0, cr = 0;
        for (int i = 0; i < rows.getChildCount(); i++) {
            LinearLayout r = (LinearLayout) rows.getChildAt(i);
            double c = num((EditText) r.getChildAt(0)), g = num((EditText) r.getChildAt(1));
            if (!Double.isNaN(c) && !Double.isNaN(g) && c > 0) { sum += c * g; cr += c; }
        }
        if (cr == 0) { result.setText("أدخل مادة واحدة على الأقل"); return; }
        StringBuilder s = new StringBuilder(String.format(Locale.US, "معدل الفصل: %.2f  (%.0f ساعة)", sum / cr, cr));
        double pg = num(prevGpa), pc = num(prevCr);
        if (!Double.isNaN(pg) && !Double.isNaN(pc) && pc >= 0)
            s.append(String.format(Locale.US, "\nالمعدل التراكمي: %.2f  (%.0f ساعة)", (sum + pg * pc) / (cr + pc), cr + pc));
        result.setText(s);
    }

    // ---------- عدّاد الامتحانات ----------
    void countdown() {
        body.removeAllViews();
        JSONArray a = load("exams");
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optJSONObject(i));
        java.util.Collections.sort(l, (x, y) -> Long.compare(x.optLong("t"), y.optLong("t")));
        if (l.isEmpty()) Brand.add(body, Brand.tv(this, "ما أضفت أي امتحان بعد.", 14, Brand.MUTED, false), 0);
        for (final JSONObject o : l) {
            LinearLayout c = Brand.card(this);
            c.addView(Brand.tv(this, o.optString("n"), 16, Brand.INK, true));
            c.addView(Brand.tv(this, MainActivity.rel(o.optLong("t") / 1000) + "  ·  " + fmt(o.optLong("t")), 13, Brand.TERRA_D, false));
            c.setOnLongClickListener(v -> { remove("exams", o.optLong("t")); countdown(); return true; });
            Brand.add(body, c, 10);
        }
        Brand.add(body, Brand.tv(this, "اضغط مطولاً على امتحان لحذفه", 12, Brand.MUTED, false), 8);
        final EditText name = Brand.input(this, "اسم المادة / الامتحان", Brand.TEXT);
        Brand.add(body, name, 18);
        TextView add = Brand.button(this, "اختر التاريخ والوقت وأضف", true);
        add.setOnClickListener(v -> {
            final String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("اكتب الاسم"); return; }
            final Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (dp, y, m, d) -> new TimePickerDialog(this, (tp, h, mi) -> {
                cal.set(y, m, d, h, mi, 0);
                try { JSONArray x = load("exams"); x.put(new JSONObject().put("n", n).put("t", cal.getTimeInMillis())); st.put("exams", x.toString()); }
                catch (Exception ignored) { }
                countdown();
            }, 9, 0, true).show(), cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        Brand.add(body, add, 10);
    }

    JSONArray load(String k) { try { return new JSONArray(st.get(k) == null ? "[]" : st.get(k)); } catch (Exception e) { return new JSONArray(); } }

    void remove(String k, long t) {
        JSONArray a = load(k), n = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optLong("t") != t) n.put(a.optJSONObject(i));
        st.put(k, n.toString());
    }

    static String fmt(long ms) { return new SimpleDateFormat("EEEE d MMMM، HH:mm", new Locale("ar")).format(new Date(ms)); }

    // ---------- ملاحظات لكل مادة ----------
    EditText noteBox;
    String noteKey;

    void notes() {
        String id = getIntent().getStringExtra("course");
        if (id != null) { editNote(id, getIntent().getStringExtra("name")); return; }
        try {
            JSONArray cs = new JSONObject(st.get("c_courses") == null ? "{}" : st.get("c_courses")).optJSONArray("courses");
            if (cs == null || cs.length() == 0) throw new Exception();
            for (int i = 0; i < cs.length(); i++) {
                final JSONObject c = cs.getJSONObject(i);
                LinearLayout card = Brand.card(this);
                card.addView(Brand.tv(this, c.optString("fullname"), 15, Brand.INK, true));
                if (st.get("note_" + c.optString("id")) != null)
                    card.addView(Brand.tv(this, "فيها ملاحظات", 12, Brand.TERRA_D, false));
                card.setOnClickListener(v -> { body.removeAllViews(); editNote(c.optString("id"), c.optString("fullname")); });
                Brand.add(body, card, 10);
            }
        } catch (Exception e) {
            body.addView(Brand.tv(this, "افتح تبويب «موادي» أولاً لتظهر موادك هنا.", 14, Brand.MUTED, false));
        }
    }

    void editNote(String id, String name) {
        noteKey = "note_" + id;
        body.addView(Brand.tv(this, name == null ? "ملاحظات" : name, 16, Brand.GREEN, true));
        noteBox = Brand.input(this, "اكتب ملاحظاتك هنا… (تُحفظ على جوالك فقط)", Brand.TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        noteBox.setSingleLine(false);
        noteBox.setMinLines(10);
        noteBox.setGravity(Gravity.TOP | Gravity.START);
        noteBox.setText(st.get(noteKey));
        Brand.add(body, noteBox, 10);
    }

    @Override protected void onPause() {
        super.onPause();
        if (noteBox != null && noteKey != null) {
            String t = noteBox.getText().toString();
            st.put(noteKey, t.trim().isEmpty() ? null : t);
        }
    }

    // ---------- البحث بكل المحفوظ على الجوال ----------
    void search() {
        final EditText q = Brand.input(this, "ابحث في موادك ومهامك وإشعاراتك وملاحظاتك…", Brand.TEXT);
        Brand.add(body, q, 0);
        final LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        Brand.add(body, out, 10);
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { run(e.toString().trim(), out); }
        });
    }

    void run(String q, LinearLayout out) {
        out.removeAllViews();
        if (q.length() < 2) return;
        String ql = q.toLowerCase(Locale.ROOT);
        int n = 0;
        try {
            n += hits(out, ql, "المواد", arr("c_courses", "courses"), "fullname", "");
            n += hits(out, ql, "المهام", arr("c_events", "events"), "name", "course");
            n += hits(out, ql, "الإشعارات", arr("c_notifs", "notifications"), "subject", "smallmessage");
            n += hits(out, ql, "الدرجات", new JSONArray(st.get("c_grades") == null ? "[]" : st.get("c_grades")), "c", "g");
        } catch (Exception ignored) { }
        for (String k : st.p.getAll().keySet()) {
            if (k.startsWith("note_") && String.valueOf(st.get(k)).toLowerCase(Locale.ROOT).contains(ql)) {
                LinearLayout c = Brand.card(this);
                c.addView(Brand.tv(this, "ملاحظة", 12, Brand.TERRA_D, true));
                c.addView(Brand.tv(this, st.get(k), 14, Brand.INK, false));
                Brand.add(out, c, 8);
                n++;
            }
        }
        if (n == 0) Brand.add(out, Brand.tv(this, "ما لقيت شي.", 14, Brand.MUTED, false), 6);
    }

    JSONArray arr(String key, String field) throws Exception {
        String s = st.get(key);
        JSONArray a = s == null ? null : new JSONObject(s).optJSONArray(field);
        return a == null ? new JSONArray() : a;
    }

    int hits(LinearLayout out, String ql, String label, JSONArray a, String f1, String f2) {
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String t = o.optString(f1), d = f2.isEmpty() ? "" : o.opt(f2) instanceof JSONObject ? ((JSONObject) o.opt(f2)).optString("fullname") : o.optString(f2);
            if ((t + " " + d).toLowerCase(Locale.ROOT).contains(ql)) {
                LinearLayout c = Brand.card(this);
                c.addView(Brand.tv(this, label, 12, Brand.TERRA_D, true));
                c.addView(Brand.tv(this, android.text.Html.fromHtml(t).toString(), 15, Brand.INK, true));
                if (!d.isEmpty()) c.addView(Brand.tv(this, android.text.Html.fromHtml(d).toString(), 13, Brand.MUTED, false));
                Brand.add(out, c, 8);
                n++;
            }
        }
        return n;
    }

    // ---------- حول ----------
    void about() {
        body.addView(Brand.tv(this, "ثمرة", 26, Brand.GREEN, true));
        body.addView(Brand.tv(this, "شغلنا بثمر · Built to Yield", 13, Brand.TERRA_D, false));
        String[] lines = {
                "عميل مودل خفيف ومجاني، مبني من استوديو ثمرة الفلسطيني.",
                "بيتصل مباشرة بموقع مودل جامعتك وبيعرض بياناتك كما هي.",
                "ما في خادم وسيط: بياناتك بين جوالك وموقع جامعتك فقط.",
                "كلمة المرور بتروح لموقع جامعتك بس، والتطبيق ما بيحفظها.",
                "بدون إعلانات ولا أدوات تتبع. عند تسجيل الخروج بنمسح كل شي من الجوال.",
                "ثمرة مستقل، وغير تابع لشركة Moodle ولا لأي جامعة.",
                "thamara.tech"};
        for (String s : lines) Brand.add(body, Brand.tv(this, s, 14, Brand.INK, false), 12);
    }
}
