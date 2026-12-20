package tech.thamara.classroom;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

// ترتيب الواجبات بمجموعات + نص الملخص اليومي
final class Digest {
    final List<Snap.Work> late = new ArrayList<>(), today = new ArrayList<>(), tomorrow = new ArrayList<>(),
            week = new ArrayList<>(), later = new ArrayList<>(), nodue = new ArrayList<>();
    final List<Snap.Work> exams = new ArrayList<>();   // الامتحانات القادمة (المفتوحة)

    static long startOfDay(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static Digest of(Snap s, long nowMs) {
        Digest d = new Digest();
        long day = 86400_000L, sod = startOfDay(nowMs);
        List<Snap.Work> open = new ArrayList<>();
        for (Snap.Work w : s.work) if (!w.done) open.add(w);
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

    // عدد الواجبات المفتوحة لمادة
    static int openFor(Snap s, String cid) {
        int n = 0;
        for (Snap.Work w : s.work) if (!w.done && w.cid.equals(cid)) n++;
        return n;
    }

    static String fmtTime(long sec) {
        return new java.text.SimpleDateFormat("EEEE d/M، h:mm a", L.locale()).format(new java.util.Date(sec * 1000));
    }

    // نص الإشعار الصباحي: سطر عنوان + تفاصيل
    static String[] summary(Snap s, long nowMs) {
        Digest d = of(s, nowMs);
        if (d.open() == 0) return new String[]{"ما عندك واجبات مفتوحة 🎉", "كل شي مسلَّم، يعطيك العافية."};
        StringBuilder head = new StringBuilder();
        if (!d.late.isEmpty()) head.append(d.late.size()).append(" متأخر");
        if (!d.today.isEmpty()) head.append(head.length() > 0 ? " · " : "").append(d.today.size()).append(" اليوم");
        if (!d.tomorrow.isEmpty()) head.append(head.length() > 0 ? " · " : "").append(d.tomorrow.size()).append(" بكرا");
        if (head.length() == 0) head.append(d.open()).append(" واجب مفتوح");
        StringBuilder body = new StringBuilder();
        int n = 0;
        n = lines(body, "⚠️ متأخر", d.late, n);
        n = lines(body, "اليوم", d.today, n);
        n = lines(body, "بكرا", d.tomorrow, n);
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
