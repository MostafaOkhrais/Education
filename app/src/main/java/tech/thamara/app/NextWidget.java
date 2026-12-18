package tech.thamara.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

// ودجت صغير: أقرب موعد بس
public class NextWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, NextWidget.class));
            if (ids == null || ids.length == 0) return;
            L.init(c);
            Store st = new Store(c);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_next);
            v.setTextViewText(R.id.head, L.t("الموعد الجاي"));
            JSONObject next = null;
            long now = System.currentTimeMillis() / 1000;
            String raw = st.loggedIn() ? st.get("c_events") : null;
            JSONArray ev = raw == null ? null : new JSONObject(raw).optJSONArray("events");
            for (int i = 0; ev != null && i < ev.length(); i++) {
                JSONObject e = ev.getJSONObject(i);
                if (e.optLong("timesort") > now && !st.isDone(Store.evKey(e)) && (next == null || e.optLong("timesort") < next.optLong("timesort"))) next = e;
            }
            if (next == null) {
                v.setTextViewText(R.id.when, "—");
                v.setTextViewText(R.id.name, L.t(raw == null ? "افتح التطبيق وسجّل دخولك" : "ما عندك مواعيد قريبة"));
                v.setTextViewText(R.id.course, "");
            } else {
                JSONObject co = next.optJSONObject("course");
                v.setTextViewText(R.id.when, Ui.rel(next.optLong("timesort")));
                v.setTextColor(R.id.when, Ui.urgency(next.optLong("timesort")));
                v.setTextViewText(R.id.name, android.text.Html.fromHtml(next.optString("name")).toString());
                v.setTextViewText(R.id.course, co == null ? "" : co.optString("shortname", co.optString("fullname")));
            }
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 5, new Intent(c, MainActivity.class), Reminders.flags()));
            m.updateAppWidget(ids, v);
        } catch (Exception ignored) { }
    }
}
