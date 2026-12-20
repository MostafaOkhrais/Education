package tech.thamara.classroom;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

// ترتيب الواجبات بمجموعات + أرقام الأسبوع + نص الملخص اليومي
final class Digest {
    final List<Snap.Work> late = new ArrayList<>(), today = new ArrayList<>(), tomorrow = new ArrayList<>(),
            week = new ArrayList<>(), later = new ArrayList<>(), nodue = new ArrayList<>();
    final List<Snap.Work> mineDone = new ArrayList<>();   // خلّصتها بإيدك (ما انسلّمت بالكلاسروم)
    final List<Snap.Work> exams = new ArrayList<>();      // الامتحانات القادمة (المفتوحة)

    static long startOfDay(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    // بداية أسبوعنا: السبت
    static long weekStart(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startOfDay(nowMs));
        int back = (c.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7;
        c.add(Calendar.DAY_OF_YEAR, -back);
        return c.getTimeInMillis();
    }

    static Digest of(Snap s, Mine m, long nowMs) {
        Digest d = new Digest();
        long day = 86400_000L, sod = startOfDay(nowMs);
        List<Snap.Work> open = new ArrayList<>();
        for (Snap.Work w : s.work) {
            if (w.done) continue;
            if (m.isMineDone(w)) d.mineDone.add(w); else open.add(w);
        }
        Collections.sort(open, (a, b) -> a.due == 0 ? (b.due == 0 ? 0 : 1) : b.due == 0 ? -1 : Long.compare(a.due, b.due));
        for (Snap.Work w : open) {
            long t = w.due * 1000;
            if (w.due == 0) d.nodue.add(w);
            else if (t < nowMs) d.late.add(w);
            else if (t < sod + day) d.today.add(w);
            else if (t < sod + 2 * day) d.tomorrow.add(w);
            else if (t < sod + 7 * day) d.week.add(w);
            else d.later.add(w);
            if (w.exam && (w.due == 0 || t >= nowMs - day) && (w.due == 0 || t < sod + 21 * day)) d.exams.add(w);
        }
        return d;
    }

    int open() { return late.size() + today.size() + tomorrow.size() + week.size() + later.size() + nodue.size(); }

    List<Snap.Work> all() {
        List<Snap.Work> l = new ArrayList<>();
        l.addAll(late); l.addAll(today); l.addAll(tomorrow); l.addAll(week); l.addAll(later); l.addAll(nodue);
        return l;
    }

    // أقرب واجب لسا موعده ما فات
    Snap.Work next(long nowMs) {
        Snap.Work best = null;
        for (Snap.Work w : all()) if (w.due * 1000 >= nowMs && w.due > 0 && (best == null || w.due < best.due)) best = w;
        return best;
    }

    // عدد الواجبات المفتوحة لمادة
    static int openFor(Snap s, Mine m, String cid) {
        int n = 0;
        for (Snap.Work w : s.work) if (!m.isDone(w) && w.cid.equals(cid)) n++;
        return n;
    }

    // تقدم الأسبوع: {المسلَّم، الكل} للواجبات اللي موعدها هالأسبوع (سبت-جمعة)
    static int[] weekProgress(Snap s, Mine m, long nowMs) {
        long ws = weekStart(nowMs), we = ws + 7 * 86400_000L;
        int done = 0, all = 0;
        for (Snap.Work w : s.work) {
            long t = w.due * 1000;
            if (w.due == 0 || t < ws || t >= we) continue;
            all++;
            if (m.isDone(w)) done++;
        }
        return new int[]{done, all};
    }

    // عدد الواجبات المفتوحة بكل يوم من 7 أيام تبدأ من start
    static int[] dayCounts(Snap s, Mine m, long start) {
        int[] r = new int[7];
        for (Snap.Work w : s.work) {
            if (w.due == 0 || m.isDone(w)) continue;
            long i = dayIndex(start, w.due * 1000);
            if (i >= 0 && i < 7) r[(int) i]++;
        }
        return r;
    }

    // رقم اليوم بالنسبة لـ start (بنعتمد على التقويم عشان تغيير الساعة الصيفية)
    static long dayIndex(long start, long t) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(start);
        b.setTimeInMillis(startOfDay(t));
        return Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400_000.0);
    }

    // واجبات يوم معيّن (بما فيها المسلَّم)
    static List<Snap.Work> onDay(Snap s, long dayStart) {
        List<Snap.Work> l = new ArrayList<>();
        for (Snap.Work w : s.work) if (w.due > 0 && dayIndex(dayStart, w.due * 1000) == 0) l.add(w);
        Collections.sort(l, (a, b) -> Long.compare(a.due, b.due));
        return l;
    }

    static String fmtTime(long sec) {
        return Ui.fmt(sec, "EEEE d/M، h:mm a");
    }

    // «باقي …» بشكل مختصر
    static String left(long sec) {
        long d = sec / 86400, h = sec % 86400 / 3600, m = sec % 3600 / 60;
        if (d >= 1) return L.f("{0} يوم {1} ساعة", d, h);
        if (h >= 1) return L.f("{0} ساعة {1} دقيقة", h, m);
        return L.f("{0} دقيقة", Math.max(1, m));
    }

    // نص الإشعار الصباحي: سطر عنوان + تفاصيل
    static String[] summary(Snap s, Mine m, long nowMs) {
        Digest d = of(s, m, nowMs);
        if (d.open() == 0) return new String[]{L.t("ما عندك واجبات مفتوحة 🎉"), L.t("كل شي مسلَّم، يعطيك العافية.")};
        StringBuilder head = new StringBuilder();
        if (!d.late.isEmpty()) head.append(L.f("{0} متأخر", d.late.size()));
        if (!d.today.isEmpty()) head.append(head.length() > 0 ? " · " : "").append(L.f("{0} اليوم", d.today.size()));
        if (!d.tomorrow.isEmpty()) head.append(head.length() > 0 ? " · " : "").append(L.f("{0} بكرا", d.tomorrow.size()));
        if (head.length() == 0) head.append(L.f("{0} واجب مفتوح", d.open()));
        StringBuilder body = new StringBuilder();
        int n = 0;
        n = lines(body, L.t("⚠️ متأخر"), d.late, n);
        n = lines(body, L.t("اليوم"), d.today, n);
        n = lines(body, L.t("بكرا"), d.tomorrow, n);
        for (Snap.Work e : d.exams) {
            if (e.due > 0 && e.due * 1000 < nowMs + 7 * 86400_000L && !d.today.contains(e) && !d.tomorrow.contains(e) && !d.late.contains(e) && n < 8) {
                body.append("📝 ").append(e.title).append(" (").append(e.course).append(")\n");
                n++;
            }
        }
        return new String[]{head.toString(), body.toString().trim()};
    }

    private static int lines(StringBuilder b, String tag, List<Snap.Work> l, int n) {
        for (Snap.Work w : l) {
            if (n >= 8) break;
            b.append(tag).append(": ").append(w.title).append(" — ").append(w.course).append('\n');
            n++;
        }
        return n;
    }
}
