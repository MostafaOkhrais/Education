package tech.thamara.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

/** تذكيرات محلية قبل التسليم بيوم وبساعتين، وفحص دوري للإشعارات. */
final class Reminders {
    static final String CH = "thamara";

    static int flags() { return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0); }

    static void notify(Context c, int id, String title, String text) { notify(c, id, title, text, null); }

    static String lead(int min) { return min >= 4320 ? "تسليم بعد 3 أيام" : min >= 1440 ? "تسليم بعد يوم" : min >= 120 ? "تسليم بعد ساعتين" : "تسليم بعد نص ساعة"; }

    /** أوقات التذكير المختارة (بالدقائق قبل الموعد). */
    static int[] leads(Store st) {
        String s = st.get("rem") == null ? "1440,120" : st.get("rem");
        java.util.ArrayList<Integer> l = new java.util.ArrayList<>();
        for (String x : s.split(",")) try { l.add(Integer.parseInt(x.trim())); } catch (Exception ignored) { }
        int[] o = new int[l.size()];
        for (int i = 0; i < o.length; i++) o[i] = l.get(i);
        return o;
    }

    static void notify(Context c, int id, String title, String text, String key) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(CH, L.t("تذكيرات جامعتي ـ ثمرة"), NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), flags());
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(pi);
        if (Build.VERSION.SDK_INT >= 21) b.setColor(Ui.GREEN);
        if (key != null) {
            b.addAction(0, L.t("تم ✓"), PendingIntent.getBroadcast(c, id * 31 + 1,
                    new Intent(c, AlarmReceiver.class).setAction("done").putExtra("key", key).putExtra("id", id), flags()));
            b.addAction(0, L.t("غفوة ساعة"), PendingIntent.getBroadcast(c, id * 31 + 2,
                    new Intent(c, AlarmReceiver.class).setAction("snooze").putExtra("key", key).putExtra("id", id)
                            .putExtra("t", title).putExtra("x", text), flags()));
        }
        nm.notify(id, b.build());
    }

    static void set(Context c, long at, int code, Intent i) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, code, i, flags());
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.set(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static void schedule(Context c, String eventsJson) {
        Store st = new Store(c);
        L.init(c);
        cancelAll(c);
        JSONArray codes = new JSONArray();
        try {
            JSONArray ev = new JSONObject(eventsJson).optJSONArray("events");
            long now = System.currentTimeMillis();
            for (int i = 0; ev != null && i < ev.length() && codes.length() < 60; i++) {
                JSONObject e = ev.getJSONObject(i);
                long due = e.optLong("timesort") * 1000;
                String name = e.optString("name");
                String key = Store.evKey(e);
                if (st.isDone(key)) continue;
                for (int mins : leads(st)) {
                    long at = due - mins * 60_000L;
                    if (at <= now) continue;
                    int code = (name + due + mins).hashCode();
                    Intent in = new Intent(c, AlarmReceiver.class).setAction("remind")
                            .putExtra("t", L.t(lead(mins))).putExtra("x", name).putExtra("id", code).putExtra("key", key);
                    set(c, at, code, in);
                    codes.put(code);
                }
            }
        } catch (Exception ignored) { }
        st.put("alarms", codes.toString());
        startPolling(c);
    }

    static void startPolling(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, AlarmReceiver.class).setAction("poll"), flags());
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HOUR,
                AlarmManager.INTERVAL_HOUR, pi);
    }

    static void cancelAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Store st = new Store(c);
        try {
            JSONArray a = new JSONArray(st.get("alarms") == null ? "[]" : st.get("alarms"));
            for (int i = 0; i < a.length(); i++)
                am.cancel(PendingIntent.getBroadcast(c, a.getInt(i), new Intent(c, AlarmReceiver.class).setAction("remind"), flags()));
        } catch (Exception ignored) { }
        am.cancel(PendingIntent.getBroadcast(c, 7, new Intent(c, AlarmReceiver.class).setAction("poll"), flags()));
    }
}
