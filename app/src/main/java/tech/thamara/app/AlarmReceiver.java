package tech.thamara.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context c, Intent i) {
        if ("remind".equals(i.getAction())) {
            String key = i.getStringExtra("key");
            if (key != null && new Store(c).isDone(key)) return;
            Reminders.notify(c, i.getIntExtra("id", 1), i.getStringExtra("t"), i.getStringExtra("x"), key);
        } else if ("done".equals(i.getAction())) {
            new Store(c).setDone(i.getStringExtra("key"), true);
            ((android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(i.getIntExtra("id", 1));
            Widget.refresh(c);
        } else if ("snooze".equals(i.getAction())) {
            int id = i.getIntExtra("id", 1);
            ((android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(id);
            Reminders.set(c, System.currentTimeMillis() + 3600_000L, id, new Intent(c, AlarmReceiver.class).setAction("remind")
                    .putExtra("t", i.getStringExtra("t")).putExtra("x", i.getStringExtra("x")).putExtra("id", id).putExtra("key", i.getStringExtra("key")));
        } else if ("poll".equals(i.getAction())) {
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    Store st = new Store(c);
                    L.init(c);
                    if (st.loggedIn()) {
                        Moodle m = new Moodle(st);
                        boolean notify = !"0".equals(st.get("notify_new"));
                        JSONArray n = new JSONObject(m.fetch("notifs")).optJSONArray("notifications");
                        long last = st.getLong("lastNotif"), max = last;
                        int fresh = 0;
                        String top = null;
                        for (int k = 0; n != null && k < n.length(); k++) {
                            JSONObject o = n.getJSONObject(k);
                            long id = o.optLong("id");
                            if (id > last && !o.optBoolean("read")) { fresh++; if (top == null) top = o.optString("subject"); }
                            max = Math.max(max, id);
                        }
                        st.putLong("lastNotif", max);
                        if (notify && fresh > 0 && last > 0) Reminders.notify(c, 99, L.t("إشعار جديد على موقع جامعتك"), top == null ? "" : top);
                        if (notify) diff(c, st, m);
                        else { try { Reminders.schedule(c, m.fetch("events")); } catch (Exception ignored) { } }
                        Widget.refresh(c);
                        Update.check(c, false);
                    }
                } catch (Moodle.Expired e) {
                    // الجلسة انتهت: بننبّه الطالب مرة باليوم عشان ما تضل التذكيرات واقفة وهو مش دارٍ
                    try {
                        Store st = new Store(c);
                        if (System.currentTimeMillis() - st.getLong("expNotif") > 86400_000L) {
                            st.putLong("expNotif", System.currentTimeMillis());
                            Reminders.notify(c, 98, L.t("انتهت جلستك"), L.t("افتح التطبيق وسجّل دخولك من جديد عشان ترجع التذكيرات والتنبيهات"));
                        }
                    } catch (Exception ignored) { }
                } catch (Exception ignored) { }
                pr.finish();
            }).start();
        }
    }

    // بقارن مع آخر نسخة محفوظة وبنبّه على الجديد (مهام ودرجات ومواد). أول مرة بس بيحفظ
    static void diff(Context c, Store st, Moodle m) {
        try {
            // المهام
            JSONArray ev = new JSONObject(m.fetch("events")).optJSONArray("events");
            Reminders.schedule(c, st.get("c_events"));
            java.util.HashSet<String> seen = new java.util.HashSet<>();
            String prev = st.get("seen_ev");
            if (prev != null) { JSONArray p = new JSONArray(prev); for (int i = 0; i < p.length(); i++) seen.add(p.getString(i)); }
            JSONArray now = new JSONArray();
            int k = 100;
            for (int i = 0; ev != null && i < ev.length(); i++) {
                JSONObject e = ev.getJSONObject(i);
                String key = e.optString("id", e.optString("name") + e.optLong("timesort"));
                now.put(key);
                if (prev != null && !seen.contains(key))
                    Reminders.notify(c, k++, L.t("مهمة جديدة"), e.optString("name"));
            }
            st.put("seen_ev", now.toString());

            // المواد
            JSONArray cs = new JSONObject(m.fetch("courses")).optJSONArray("courses");
            String pc = st.get("seen_co");
            java.util.HashSet<String> sc = new java.util.HashSet<>();
            if (pc != null) { JSONArray p = new JSONArray(pc); for (int i = 0; i < p.length(); i++) sc.add(p.getString(i)); }
            JSONArray nc = new JSONArray();
            for (int i = 0; cs != null && i < cs.length(); i++) {
                JSONObject o = cs.getJSONObject(i);
                String id = o.optString("id");
                nc.put(id);
                if (pc != null && !sc.contains(id))
                    Reminders.notify(c, k++, L.t("مادة جديدة"), android.text.Html.fromHtml(o.optString("fullname")).toString());
            }
            st.put("seen_co", nc.toString());

            // الدرجات
            JSONArray gr = new JSONArray(m.fetch("grades"));
            String pg = st.get("seen_gr");
            JSONObject old = pg == null ? null : new JSONObject(pg), cur = new JSONObject();
            for (int i = 0; i < gr.length(); i++) {
                JSONObject o = gr.getJSONObject(i);
                String name = o.optString("c"), g = o.optString("g");
                cur.put(name, g);
                boolean has = !g.isEmpty() && !g.equals("-");
                if (old != null && has && !g.equals(old.optString(name, "-")))
                    Reminders.notify(c, k++, L.t("درجة جديدة"), name + " · " + g);
            }
            st.put("seen_gr", cur.toString());

            // الإعلانات
            JSONArray an = new JSONArray(m.fetch("ann"));
            String pa = st.get("seen_an");
            java.util.HashSet<String> sa = new java.util.HashSet<>();
            if (pa != null) { JSONArray p = new JSONArray(pa); for (int i = 0; i < p.length(); i++) sa.add(p.getString(i)); }
            JSONArray na = new JSONArray();
            int shown = 0;
            for (int i = 0; i < an.length(); i++) {
                JSONObject o = an.getJSONObject(i);
                String id = o.optString("cid") + ":" + o.optString("id");
                na.put(id);
                if (pa != null && !sa.contains(id) && shown++ < 5)
                    Reminders.notify(c, k++, L.t("إعلان جديد") + " · " + o.optString("c"), o.optString("t"));
            }
            st.put("seen_an", na.toString());
        } catch (Exception ignored) { }
    }
}
