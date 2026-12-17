package tech.thamara.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** هوية ثمرة: الألوان والخط ومكوّنات الواجهة. */
final class Brand {
    static final int GREEN = 0xFF143326, INK = 0xFF0C1411, CREAM = 0xFFF7F5F0,
            TERRA = 0xFFE37850, TERRA_D = 0xFFC85A32, MUTED = 0xFF5F7268,
            WHITE = 0xFFFFFFFF, LINE = 0x24143326;
    private static Typeface tf;

    static Typeface font(Context c) {
        if (tf == null) {
            try { tf = Typeface.createFromAsset(c.getAssets(), "fonts/plex-regular.ttf"); }
            catch (Exception e) { tf = Typeface.DEFAULT; }
        }
        return tf;
    }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable box(Context c, int fill, int stroke, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radius));
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    static TextView tv(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(font(c));
        t.getPaint().setFakeBoldText(bold);
        t.setLineSpacing(0, 1.2f);
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(box(c, WHITE, LINE, 14));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    static TextView button(Context c, String s, boolean primary) {
        TextView t = tv(c, s, 15, primary ? WHITE : GREEN, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(c, primary ? TERRA_D : 0x00000000, primary ? 0 : GREEN, 12));
        int h = dp(c, 14), v = dp(c, 12);
        t.setPadding(h, v, h, v);
        t.setClickable(true);
        return t;
    }

    static EditText input(Context c, String hint, int type) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setInputType(type);
        e.setTypeface(font(c));
        e.setTextSize(15);
        e.setTextColor(INK);
        e.setHintTextColor(0xFF8A9A92);
        e.setSingleLine(true);
        e.setBackground(box(c, WHITE, LINE, 12));
        int p = dp(c, 12);
        e.setPadding(p, p, p, p);
        return e;
    }

    static int PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    static int TEXT = InputType.TYPE_CLASS_TEXT;
    static int URI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
    static int DEC = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;

    static void add(ViewGroup p, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(p.getContext(), topDp);
        p.addView(v, lp);
    }
}
