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

    static void notify(Context c, int id, String title, String text) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(CH, L.t("تذكيرات جامعتي ـ ثمرة"), NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), flags());
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(pi);
        if (Build.VERSION.SDK_INT >= 21) b.setColor(Ui.GREEN);
        nm.notify(id, b.build());
    }

    private static void set(Context c, long at, int code, Intent i) {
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
                for (int k = 0; k < 2; k++) {
                    long at = due - (k == 0 ? 24L : 2L) * 3600_000L;
                    if (at <= now) continue;
                    int code = (name + due + k).hashCode();
                    Intent in = new Intent(c, AlarmReceiver.class).setAction("remind")
                            .putExtra("t", L.t(k == 0 ? "تسليم بعد يوم" : "تسليم بعد ساعتين")).putExtra("x", name).putExtra("id", code);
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
