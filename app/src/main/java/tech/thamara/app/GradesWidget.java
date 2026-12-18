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

// ودجت الدرجات: أول 4 مواد من النسخة المحفوظة
public class GradesWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, GradesWidget.class));
            if (ids == null || ids.length == 0) return;
            L.init(c);
            Store st = new Store(c);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_grades);
            v.setTextViewText(R.id.head, L.t("جامعتي ـ ثمرة · درجاتي"));
            int[][] rid = {{R.id.gr0, R.id.gn0, R.id.gv0}, {R.id.gr1, R.id.gn1, R.id.gv1}, {R.id.gr2, R.id.gn2, R.id.gv2}, {R.id.gr3, R.id.gn3, R.id.gv3}};
            String raw = st.loggedIn() ? st.get("c_grades") : null;
            JSONArray g = raw == null ? null : new JSONArray(raw);
            int shown = 0;
            for (int i = 0; g != null && i < g.length() && shown < 4; i++) {
                JSONObject o = g.getJSONObject(i);
                String val = o.optString("g");
                if (val.isEmpty() || val.equals("-")) continue;
                v.setViewVisibility(rid[shown][0], View.VISIBLE);
                v.setTextViewText(rid[shown][1], o.optString("c"));
                v.setTextViewText(rid[shown][2], val);
                shown++;
            }
            for (int i = shown; i < 4; i++) v.setViewVisibility(rid[i][0], View.GONE);
            v.setViewVisibility(R.id.empty, shown == 0 ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.empty, L.t(raw == null ? "افتح التطبيق وسجّل دخولك لتظهر درجاتك هنا" : "لسا ما نزلت درجات"));
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class), Reminders.flags()));
            m.updateAppWidget(ids, v);
        } catch (Exception ignored) { }
    }
}
