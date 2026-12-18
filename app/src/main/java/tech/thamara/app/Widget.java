package tech.thamara.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

// ودجت: أقرب 3 مواعيد من النسخة المحفوظة (بدون نت)
public class Widget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    // بنحدّث كل الودجتات مرة وحدة
    static void refresh(Context c) {
        refreshMain(c);
        GradesWidget.refresh(c);
        NextWidget.refresh(c);
    }

    static void refreshMain(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
            if (ids == null || ids.length == 0) return;
            L.init(c);
            Store st = new Store(c);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
            v.setTextViewText(R.id.head, L.t("جامعتي ـ ثمرة · أقرب المواعيد"));
            int[][] rid = {{R.id.r0, R.id.b0, R.id.t0, R.id.c0, R.id.w0}, {R.id.r1, R.id.b1, R.id.t1, R.id.c1, R.id.w1},
                    {R.id.r2, R.id.b2, R.id.t2, R.id.c2, R.id.w2}};
            ArrayList<JSONObject> up = new ArrayList<>();
            long now = System.currentTimeMillis() / 1000;
            String raw = st.loggedIn() ? st.get("c_events") : null;
            if (raw != null) {
                JSONArray ev = new JSONObject(raw).optJSONArray("events");
                for (int i = 0; ev != null && i < ev.length(); i++) if (ev.getJSONObject(i).optLong("timesort") > now && !new Store(c).isDone(Store.evKey(ev.getJSONObject(i)))) up.add(ev.getJSONObject(i));
            }
            for (int i = 0; i < 3; i++) {
                if (i < up.size()) {
                    JSONObject e = up.get(i);
                    JSONObject co = e.optJSONObject("course");
                    v.setViewVisibility(rid[i][0], View.VISIBLE);
                    v.setTextViewText(rid[i][2], android.text.Html.fromHtml(e.optString("name")).toString());
                    v.setTextViewText(rid[i][3], co == null ? "" : co.optString("shortname", co.optString("fullname")));
                    v.setTextViewText(rid[i][4], Ui.rel(e.optLong("timesort")));
                    int col = Ui.urgency(e.optLong("timesort"));
                    v.setInt(rid[i][1], "setBackgroundColor", col);
                    v.setTextColor(rid[i][4], col);
                } else v.setViewVisibility(rid[i][0], View.GONE);
            }
            v.setViewVisibility(R.id.empty, up.isEmpty() ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.empty, L.t(raw == null ? "افتح التطبيق وسجّل دخولك لتظهر مواعيدك هنا" : "ما عندك مواعيد قريبة"));
            PendingIntent pi = PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class), Reminders.flags());
            v.setOnClickPendingIntent(R.id.root, pi);
            m.updateAppWidget(ids, v);
        } catch (Exception ignored) { }
    }
}
