package tech.thamara.classroom;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

// ودجتين: «أقرب 3 واجبات» و«الواجب الجاي». بيقرؤوا النسخة المحفوظة (بدون نت)
final class Widgets {
    static void refresh(Context c) {
        today(c);
        next(c);
    }

    private static Digest digest(Context c) {
        Store st = new Store(c);
        if (!st.signedIn()) return null;
        return Digest.of(Snap.load(st), new Mine(st), System.currentTimeMillis());
    }

    private static PendingIntent open(Context c, int code) {
        return PendingIntent.getActivity(c, code, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static int urgency(long ts) {
        long d = ts - System.currentTimeMillis() / 1000;
        if (d < 3 * 3600) return Ui.DANGER;
        if (d < 24 * 3600) return Ui.TERRA_D;
        if (d < 3 * 86400) return Ui.WARN;
        return Ui.OK;
    }

    static void today(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Today.class));
            if (ids == null || ids.length == 0) return;
            L.init(c);
            Digest d = digest(c);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_today);
            v.setTextViewText(R.id.head, L.t("جامعتي - كلاسروم · أقرب الواجبات"));
            int[][] rid = {{R.id.r0, R.id.b0, R.id.t0, R.id.c0, R.id.w0}, {R.id.r1, R.id.b1, R.id.t1, R.id.c1, R.id.w1},
                    {R.id.r2, R.id.b2, R.id.t2, R.id.c2, R.id.w2}};
            List<Snap.Work> up = d == null ? new java.util.ArrayList<>() : d.all();
            up.removeIf(w -> w.due == 0);
            for (int i = 0; i < 3; i++) {
                if (i < up.size()) {
                    Snap.Work w = up.get(i);
                    v.setViewVisibility(rid[i][0], View.VISIBLE);
                    v.setTextViewText(rid[i][2], w.title);
                    v.setTextViewText(rid[i][3], w.course);
                    boolean late = w.due * 1000 < System.currentTimeMillis();
                    v.setTextViewText(rid[i][4], late ? Ui.ago(w.due) : Ui.rel(w.due));
                    int col = late ? Ui.DANGER : urgency(w.due);
                    v.setInt(rid[i][1], "setBackgroundColor", col);
                    v.setTextColor(rid[i][4], col);
                } else v.setViewVisibility(rid[i][0], View.GONE);
            }
            v.setViewVisibility(R.id.empty, up.isEmpty() ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.empty, L.t(d == null ? "افتح التطبيق وسجّل دخولك لتظهر واجباتك هنا" : "ما عندك واجبات قريبة"));
            v.setOnClickPendingIntent(R.id.root, open(c, 3));
            m.updateAppWidget(ids, v);
        } catch (Exception ignored) { }
    }

    static void next(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Next.class));
            if (ids == null || ids.length == 0) return;
            L.init(c);
            Digest d = digest(c);
            Snap.Work w = d == null ? null : d.next(System.currentTimeMillis());
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_next);
            v.setTextViewText(R.id.head, L.t("الواجب الجاي"));
            if (w == null) {
                v.setTextViewText(R.id.when, "—");
                v.setTextViewText(R.id.name, L.t(d == null ? "افتح التطبيق وسجّل دخولك" : "ما عندك واجبات قريبة"));
                v.setTextViewText(R.id.course, "");
            } else {
                v.setTextViewText(R.id.when, Ui.rel(w.due));
                v.setTextColor(R.id.when, urgency(w.due));
                v.setTextViewText(R.id.name, w.title);
                v.setTextViewText(R.id.course, w.course);
            }
            v.setOnClickPendingIntent(R.id.root, open(c, 5));
            m.updateAppWidget(ids, v);
        } catch (Exception ignored) { }
    }

    public static class Today extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }
    }

    public static class Next extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }
    }
}
