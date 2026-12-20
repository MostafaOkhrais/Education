package tech.thamara.classroom;

import java.util.ArrayList;
import java.util.List;

// العلامات اللي نزّلها المدرّس + حساب «كم أحتاج؟»
final class Grades {
    // واجبات المادة اللي إلها علامة وعلامتها العظمى معروفة
    static List<Snap.Work> graded(Snap s, String cid) {
        List<Snap.Work> l = new ArrayList<>();
        for (Snap.Work w : s.work) if (w.cid.equals(cid) && w.grade >= 0 && w.max > 0) l.add(w);
        l.sort((a, b) -> Long.compare(b.due, a.due));
        return l;
    }

    // {مجموع علاماتك، مجموع العلامات العظمى}
    static double[] total(List<Snap.Work> l) {
        double g = 0, m = 0;
        for (Snap.Work w : l) { g += w.grade; m += w.max; }
        return new double[]{g, m};
    }

    // النسبة المئوية أو -1 لو ما في علامات
    static double percent(Snap s, String cid) {
        double[] t = total(graded(s, cid));
        return t[1] > 0 ? t[0] / t[1] * 100 : -1;
    }

    // لو علامتك الحالية cur% (من الجزء اللي نزل) والنهائي وزنه w% وبدك t% بالمجموع:
    // العلامة المطلوبة بالنهائي بالمئة. (t - cur*(1-w)) / w
    static double neededOnFinal(double cur, double w, double t) {
        double wf = w / 100;
        if (wf <= 0) return Double.NaN;
        return (t - cur * (1 - wf)) / wf;
    }

    static String n1(double v) {
        return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.US, "%.1f", v);
    }

    // «14 / 20» بترتيب ثابت من اليسار لليمين حتى لو النص عربي
    static String frac(double g, double m) { return "\u2066" + n1(g) + " / " + n1(m) + "\u2069"; }
}
