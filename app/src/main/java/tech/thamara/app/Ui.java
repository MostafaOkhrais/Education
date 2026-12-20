package tech.thamara.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

// ألوان وبطاقات وأشياء مشتركة للتصميم
final class Ui {
    static final int CREAM = 0xFFF7F5F0, TERRA = 0xFFE37850, TERRA_D = 0xFFC85A32, WHITE = 0xFFFFFFFF,
            OK = 0xFF2E8B57, WARN = 0xFFD99A2B, DANGER = 0xFFC8432F;
    // ألوان تتبدّل بين الفاتح والداكن (انظر theme)
    static int GREEN = 0xFF143326, GREEN2 = 0xFF1E4A38, INK = 0xFF0C1411, BG = 0xFFF7F5F0, CARD = 0xFFFFFFFF,
            SAND = 0xFFECE7DA, MUTED = 0xFF66776E, LINE = 0xFFE3DED0, SOFT_GREEN = 0xFFDCE8E0, ACCENT = 0xFF143326,
            HINT = 0xFF93A29A;
    static boolean dark;

    // بضبط الألوان واللغة، نناديها أول كل شاشة
    static void theme(Activity a) {
        L.init(a);
        String m = a.getSharedPreferences("thamara", Context.MODE_PRIVATE).getString("theme", "auto");
        boolean night = (a.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        dark = m.equals("dark") || (m.equals("auto") && night);
        if (dark) {
            GREEN = 0xFF194A38; GREEN2 = 0xFF22604A; INK = 0xFFF2EFE8; BG = 0xFF0C1411; CARD = 0xFF16231D;
            SAND = 0xFF22312A; MUTED = 0xFF9FB0A7; LINE = 0xFF2B3B34; SOFT_GREEN = 0xFF1C3A2D; ACCENT = 0xFF7FD1A3; HINT = 0xFF6F8279;
        } else {
            GREEN = 0xFF143326; GREEN2 = 0xFF1E4A38; INK = 0xFF0C1411; BG = 0xFFF7F5F0; CARD = 0xFFFFFFFF;
            SAND = 0xFFECE7DA; MUTED = 0xFF66776E; LINE = 0xFFE3DED0; SOFT_GREEN = 0xFFDCE8E0; ACCENT = 0xFF143326; HINT = 0xFF93A29A;
        }
        Window w = a.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        w.setStatusBarColor(0xFF143326);
        w.setNavigationBarColor(dark ? 0xFF0C1411 : 0xFF143326);
    }

    static final int[] PALETTE = {0xFF2F7D5B, 0xFFE37850, 0xFF3F6FA8, 0xFF8A5CA8, 0xFFC59A2B, 0xFF2A8C8C};
    static final int TEXT = InputType.TYPE_CLASS_TEXT;
    // اسم المستخدم: بدون تصحيح تلقائي ولا حرف كبير ولا مسافة زيادة
    static final int USER = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    static final int PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    static final int DEC = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    static final int MULTI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;

    private static Typeface reg, bold;

    static Typeface font(Context c, boolean b) {
        if (reg == null) {
            try {
                reg = Typeface.createFromAsset(c.getAssets(), "fonts/plex-regular.ttf");
                bold = Typeface.createFromAsset(c.getAssets(), "fonts/plex-bold.ttf");
            } catch (Exception e) { reg = Typeface.DEFAULT; bold = Typeface.DEFAULT_BOLD; }
        }
        return b ? bold : reg;
    }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static Locale arLatin() { return L.locale(); }

    static GradientDrawable rect(Context c, int fill, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, r));
        return g;
    }

    static GradientDrawable stroke(Context c, int fill, int line, float r, float w) {
        GradientDrawable g = rect(c, fill, r);
        g.setStroke(Math.round(dp(c, w)), line);
        return g;
    }

    static RippleDrawable ripple(Context c, int fill, int rippleColor, float r) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), rect(c, fill, r), rect(c, CARD, r));
    }

    static TextView tv(Context c, String s, float sp, int color, boolean b) {
        TextView t = new TextView(c);
        t.setText(L.t(s));
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(font(c, b));
        t.setLineSpacing(0, 1.25f);
        t.setIncludeFontPadding(false);
        t.setTextDirection(L.rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        return t;
    }

    static ImageView icon(Context c, int res, int tint, float size) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        i.setColorFilter(tint);
        if (!L.rtl && (res == R.drawable.i_chev || res == R.drawable.i_back)) i.setScaleX(-1);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, size), dp(c, size)));
        return i;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    // بطاقة بظل خفيف
    static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(ripple(c, CARD, 0x1A143326, 20));
        l.setElevation(dp(c, 2));
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        return l;
    }

    static void margin(View v, int start, int top, int end, int bottom) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) p;
            Context c = v.getContext();
            l.setMargins(0, 0, 0, 0);
            l.setMarginStart(dp(c, start)); l.topMargin = dp(c, top); l.setMarginEnd(dp(c, end)); l.bottomMargin = dp(c, bottom);
        }
    }

    static void add(ViewGroup p, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(p.getContext(), top);
        p.addView(v, lp);
    }

    static void weight(ViewGroup p, View v, float w, int endMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMarginEnd(dp(p.getContext(), endMargin));
        p.addView(v, lp);
    }

    static TextView button(Context c, String s, boolean primary) {
        TextView t = tv(c, s, 16, primary ? WHITE : ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 52));
        t.setBackground(primary ? ripple(c, TERRA_D, 0x33FFFFFF, 16) : new RippleDrawable(ColorStateList.valueOf(0x22143326), stroke(c, 0, ACCENT, 16, 1.5f), null));
        int h = dp(c, 18);
        t.setPadding(h, 0, h, 0);
        t.setClickable(true);
        return t;
    }

    static TextView chip(Context c, String s, int fg, int bg) {
        TextView t = tv(c, s, 12, fg, true);
        t.setBackground(rect(c, bg, 20));
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        return t;
    }

    // دايرة فيها أول حرف من الاسم
    static TextView badge(Context c, String name, float size) {
        int col = PALETTE[Math.abs(name.hashCode()) % PALETTE.length];
        String l = name.trim().isEmpty() ? "ث" : name.trim().substring(0, name.trim().offsetByCodePoints(0, 1));
        TextView t = tv(c, l, size * 0.42f, col, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rect(c, (col & 0x00FFFFFF) | 0x24000000, size / 2.8f));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, size), dp(c, size)));
        return t;
    }

    static void rise(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 18));
        v.animate().alpha(1f).translationY(0).setStartDelay(delayMs).setDuration(340)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    // شريط تقدم
    static final class Bar extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        float frac;
        int color;
        Bar(Context c, float f, int color) { super(c); frac = Math.max(0, Math.min(1, f)); this.color = color; }
        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), w = getWidth();
            p.setColor(SAND);
            r.set(0, 0, w, h);
            cv.drawRoundRect(r, h / 2, h / 2, p);
            if (frac > 0) {
                p.setColor(color);
                r.set(isRtl() ? w - Math.max(h, w * frac) : 0, 0, isRtl() ? w : Math.max(h, w * frac), h);
                cv.drawRoundRect(r, h / 2, h / 2, p);
            }
        }
        boolean isRtl() { return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; }
    }

    // دوايِر ديكور للخلفية الخضرا
    static final class Deco extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Deco(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setColor(0x1AE37850);
            cv.drawCircle(w * 0.05f, h * 0.08f, w * 0.36f, p);
            p.setColor(0x0DF7F5F0);
            cv.drawCircle(w * 0.98f, h * 0.55f, w * 0.30f, p);
            p.setColor(0x14E37850);
            cv.drawCircle(w * 0.80f, h * 0.02f, w * 0.12f, p);
        }
    }

    // حقل إدخال بأيقونة
    static final class Field extends LinearLayout {
        final EditText e;
        Field(Context c, int iconRes, String hint, int type) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(stroke(c, CARD, LINE, 16, 1.5f));
            setPadding(dp(c, 14), 0, dp(c, 14), 0);
            addView(icon(c, iconRes, MUTED, 20));
            e = new EditText(c);
            e.setBackground(null);
            e.setHint(L.t(hint));
            e.setInputType(type);
            e.setTypeface(font(c, false));
            e.setTextSize(15);
            e.setTextColor(INK);
            e.setHintTextColor(HINT);
            e.setSingleLine(type != MULTI);
            e.setMinHeight(dp(c, 52));
            e.setIncludeFontPadding(false);
            e.setOnFocusChangeListener((v, f) -> setBackground(stroke(c, CARD, f ? TERRA_D : LINE, 16, f ? 2f : 1.5f)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMarginStart(dp(c, 10));
            addView(e, lp);
        }
    }

    // لوقو الجامعة لو موجود وإلا أول حرف. المفتاح: ثاني جزء من رابط المودل (iugaza, najah…)
    static View uniLogo(Context c, String base, String label, int sizeDp) {
        int res = 0;
        try {
            String[] h = java.net.URI.create(base).getHost().split("\\.");
            if (h.length > 1) res = c.getResources().getIdentifier("uni_" + h[1], "drawable", c.getPackageName());
        } catch (Exception ignored) { }
        android.graphics.Bitmap remote = null;
        if (res == 0) {
            // لوقو نزّلناه من موقعنا للجامعات الجديدة
            try {
                java.io.File lf = Unis.logoFile(c, base);
                if (lf != null && lf.exists()) remote = android.graphics.BitmapFactory.decodeFile(lf.getPath());
            } catch (Exception ignored) { }
            if (remote == null) return badge(c, label, sizeDp);
        }
        FrameLayout f = new FrameLayout(c);
        f.setBackground(rect(c, WHITE, sizeDp / 3));
        ImageView iv = new ImageView(c);
        if (remote != null) iv.setImageBitmap(remote); else iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p = dp(c, sizeDp / 9 + 1);
        iv.setPadding(p, p, p, p);
        f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return f;
    }

    // نافذة بتطلع من تحت
    static Dialog sheet(Activity a, View content) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout w = col(a);
        w.setLayoutDirection(L.dir());
        GradientDrawable g = rect(a, BG, 28);
        g.setCornerRadii(new float[]{dp(a, 28), dp(a, 28), dp(a, 28), dp(a, 28), 0, 0, 0, 0});
        w.setBackground(g);
        int p = dp(a, 20);
        w.setPadding(p, dp(a, 12), p, p);
        View grip = new View(a);
        grip.setBackground(rect(a, LINE, 3));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 5));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        gl.bottomMargin = dp(a, 14);
        w.addView(grip, gl);
        w.addView(content);
        d.setContentView(w);
        Window win = d.getWindow();
        win.setBackgroundDrawableResource(android.R.color.transparent);
        win.setGravity(Gravity.BOTTOM);
        win.setLayout(-1, -2);
        win.setDimAmount(0.5f);
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        win.getAttributes().windowAnimations = android.R.style.Animation_InputMethod;
        return d;
    }

    // شكل التحميل
    static View skeleton(Context c, int n) {
        LinearLayout l = col(c);
        for (int i = 0; i < n; i++) {
            View v = new View(c);
            v.setBackground(rect(c, SAND, 20));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(c, i == 0 ? 150 : 76));
            lp.topMargin = dp(c, i == 0 ? 0 : 12);
            l.addView(v, lp);
        }
        ValueAnimator a = ValueAnimator.ofFloat(0.45f, 1f);
        a.setDuration(900);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.addUpdateListener(x -> l.setAlpha((float) x.getAnimatedValue()));
        l.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { a.start(); }
            public void onViewDetachedFromWindow(View v) { a.cancel(); }
        });
        return l;
    }

    // أوقات
    static String rel(long ts) {
        long d = ts - System.currentTimeMillis() / 1000;
        if (d < 0) return L.t("انتهى");
        if (!L.rtl) {
            if (d < 3600) return "in " + Math.max(1, d / 60) + " min";
            if (d < 86400) return "in " + d / 3600 + " hr";
            return "in " + d / 86400 + (d / 86400 == 1 ? " day" : " days");
        }
        if (d < 3600) return L.f("بعد {0} دقيقة", Math.max(1, d / 60));
        if (d < 86400) return L.f("بعد {0} ساعة", d / 3600);
        return L.f("بعد {0} يوم", d / 86400);
    }

    static String ago(long ts) {
        long d = System.currentTimeMillis() / 1000 - ts;
        if (!L.rtl) {
            if (d < 3600) return Math.max(1, d / 60) + " min late";
            if (d < 86400) return d / 3600 + " hr late";
            return d / 86400 + (d / 86400 == 1 ? " day late" : " days late");
        }
        if (d < 3600) return L.f("متأخر {0} دقيقة", Math.max(1, d / 60));
        if (d < 86400) return L.f("متأخر {0} ساعة", d / 3600);
        return L.f("متأخر {0} يوم", d / 86400);
    }

    static String fmt(long ts, String pattern) {
        return new java.text.SimpleDateFormat(L.rtl ? pattern : pattern.replace("،", ","), arLatin()).format(new java.util.Date(ts * 1000));
    }

    // لون حسب قديش الموعد قريب
    static int urgency(long ts) {
        long d = ts - System.currentTimeMillis() / 1000;
        if (d < 3 * 3600) return DANGER;
        if (d < 24 * 3600) return TERRA_D;
        if (d < 3 * 86400) return WARN;
        return OK;
    }

    // اسم المجموعة (اليوم، بكرا...)
    static String bucket(long ts) {
        long now = System.currentTimeMillis();
        if (ts * 1000 < now) return "متأخرة";
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, 0); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
        long day = 86400_000L, s = t.getTimeInMillis(), x = ts * 1000;
        if (x < s + day) return "اليوم";
        if (x < s + 2 * day) return "غداً";
        if (x < s + 7 * day) return "هذا الأسبوع";
        return "لاحقاً";
    }
}
