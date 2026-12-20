package tech.thamara.classroom;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

// الملخص اليومي: إشعار كل صبح بالساعة اللي بتختارها (8:00 افتراضي)
final class Remind {
    static final String CH = "daily", ACTION = "tech.thamara.classroom.DAILY";

    static boolean on(Context c) { return new Store(c).getBool("daily", true); }
    static int hour(Context c) { return (int) new Store(c).getLong("hour", 8); }
    static int minute(Context c) { return (int) new Store(c).getLong("min", 0); }

    static long nextTime(int h, int m, long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= nowMs) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    private static PendingIntent pi(Context c) {
        Intent i = new Intent(c, DailyReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c));
        if (!on(c) || !new Store(c).signedIn()) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTime(hour(c), minute(c), System.currentTimeMillis()), pi(c));
    }

    static void cancel(Context c) { ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(pi(c)); }

    static void show(Context c, String title, String body) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(new NotificationChannel(CH, "الملخص اليومي", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new android.app.Notification.Builder(c, CH) : new android.app.Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(body.split("\n")[0])
                .setStyle(new android.app.Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true);
        nm.notify(8, b.build());
    }

    // لما ينشتغل الإنذار: بنسحب أحدث بيانات (أو بنستعمل المخزنة لو ما في نت) وبنبعت الإشعار
    public static final class DailyReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent in) {
            final Context c = ctx.getApplicationContext();
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    Snap s;
                    try { s = Classroom.fetch(c); } catch (Exception e) { s = Snap.load(c); }
                    if (new Store(c).signedIn() && (s.t > 0)) {
                        String[] t = Digest.summary(s, System.currentTimeMillis());
                        show(c, t[0], t[1]);
                    }
                } catch (Exception ignored) {
                } finally {
                    schedule(c);
                    pr.finish();
                }
            }).start();
        }
    }

    public static final class BootReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent in) { schedule(c.getApplicationContext()); }
    }
}
