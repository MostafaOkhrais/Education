package tech.thamara.classroom;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

// تذكيرات: ملخص كل صبح، وتذكير لكل واجب (قبل الموعد بـ 24 ساعة و3 ساعات، وتأجيلك)
final class Remind {
    static final String CH = "daily", CH2 = "items", ACTION_D = "tech.thamara.classroom.DAILY", ACTION_I = "tech.thamara.classroom.ITEM";
    static final long H = 3600_000L;

    static boolean on(Context c) { return new Store(c, "").getBool("daily", true); }
    static boolean itemsOn(Context c) { return new Store(c, "").getBool("items", true); }
    static int hour(Context c) { return (int) new Store(c, "").getLong("hour", 8); }
    static int minute(Context c) { return (int) new Store(c, "").getLong("min", 0); }

    static long nextTime(int h, int m, long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= nowMs) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    // ---------- تذكير لكل واجب ----------

    static final class Hit {
        long at;
        Snap.Work w;
        String email = "";
    }

    // أوقات التذكير لواجب مفتوح
    static List<Long> times(Snap.Work w, Mine m) {
        List<Long> t = new ArrayList<>();
        if (m.isDone(w)) return t;
        if (w.due > 0) { t.add(w.due * 1000 - 24 * H); t.add(w.due * 1000 - 3 * H); }
        long z = m.snooze(w);
        if (z > 0) t.add(z);
        return t;
    }

    // التذكيرات اللي وقتها بين (from, to]
    static List<Hit> hits(Snap s, Mine m, long from, long to) {
        List<Hit> r = new ArrayList<>();
        for (Snap.Work w : s.work) {
            for (long t : times(w, m)) {
                if (t <= from || t > to) continue;
                Hit h = new Hit();
                h.at = t; h.w = w; h.email = s.email;
                r.add(h);
            }
        }
        Collections.sort(r, (a, b) -> Long.compare(a.at, b.at));
        return r;
    }

    // أقرب وقت تذكير بعد now على كل الحسابات، أو -1
    static long nextHit(Context c, long now) {
        long best = -1;
        for (Store st : Store.all(c)) {
            Snap s = Snap.load(st);
            Mine m = new Mine(st);
            for (Snap.Work w : s.work) for (long t : times(w, m)) if (t > now && (best < 0 || t < best)) best = t;
        }
        return best;
    }

    private static PendingIntent pi(Context c, int code, String action, Class<?> cls) {
        Intent i = new Intent(c, cls).setAction(action);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c, 7, ACTION_D, DailyReceiver.class));
        am.cancel(pi(c, 8, ACTION_I, ItemReceiver.class));
        if (Store.all(c).isEmpty()) return;
        long now = System.currentTimeMillis();
        if (on(c)) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTime(hour(c), minute(c), now), pi(c, 7, ACTION_D, DailyReceiver.class));
        if (itemsOn(c)) {
            long n = nextHit(c, now);
            if (n > 0) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n + 1000, pi(c, 8, ACTION_I, ItemReceiver.class));
        }
        Widgets.refresh(c);
    }

    static void cancelAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c, 7, ACTION_D, DailyReceiver.class));
        am.cancel(pi(c, 8, ACTION_I, ItemReceiver.class));
    }

    static void show(Context c, int id, String chan, String title, String body) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(chan) == null)
            nm.createNotificationChannel(new NotificationChannel(chan, chan.equals(CH) ? L.t("الملخص اليومي") : L.t("تذكير بمواعيد التسليم"), NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new android.app.Notification.Builder(c, chan) : new android.app.Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(body.split("\n")[0])
                .setStyle(new android.app.Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true);
        nm.notify(id, b.build());
    }

    // لما ينشتغل إنذار الصبح: بنسحب أحدث بيانات (أو بنستعمل المخزنة لو ما في نت) وبنبعت الملخص
    public static final class DailyReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent in) {
            final Context c = ctx.getApplicationContext();
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    L.init(c);
                    int k = 0;
                    List<Store> all = Store.all(c);
                    for (Store st : all) {
                        Snap s;
                        try { s = Classroom.fetch(st); } catch (Exception e) { s = Snap.load(st); }
                        if (s.t <= 0) continue;
                        String[] t = Digest.summary(s, new Mine(st), System.currentTimeMillis());
                        show(c, 8 + k++, CH, all.size() > 1 && !s.email.isEmpty() ? t[0] + "  (" + s.email + ")" : t[0], t[1]);
                    }
                } catch (Exception ignored) {
                } finally {
                    schedule(c);
                    pr.finish();
                }
            }).start();
        }
    }

    // لما يوصل وقت تذكير واجب
    public static final class ItemReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent in) {
            final Context c = ctx.getApplicationContext();
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    L.init(c);
                    Store g = new Store(c, "");
                    long now = System.currentTimeMillis(), from = g.getLong("lastItem", now - 5 * 60_000L);
                    g.putLong("lastItem", now);
                    List<Hit> all = new ArrayList<>();
                    for (Store st : Store.all(c)) all.addAll(hits(Snap.load(st), new Mine(st), from, now + 60_000L));
                    if (!all.isEmpty() && itemsOn(c)) {
                        StringBuilder b = new StringBuilder();
                        int n = 0;
                        for (Hit h : all) {
                            if (n++ >= 6) break;
                            long left = h.w.due > 0 ? h.w.due - now / 1000 : 0;
                            b.append(h.w.title).append(" — ").append(h.w.course);
                            if (h.w.due > 0) b.append(left > 0 ? "  (" + L.f("باقي {0}", Digest.left(left)) + ")" : "");
                            b.append('\n');
                        }
                        show(c, 20, CH2, all.size() == 1 ? L.t("تذكير: واجب قرّب موعده") : L.f("تذكير: {0} واجبات قرّب موعدها", all.size()), b.toString().trim());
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
