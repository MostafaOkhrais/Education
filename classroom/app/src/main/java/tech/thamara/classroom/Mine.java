package tech.thamara.classroom;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;

// اللي بتحدده إنت محلياً: «خلصتها» (حتى لو ما سلّمتها بالكلاسروم) وتأجيل التذكير. بتضل على جهازك
final class Mine {
    final Store s;
    final HashSet<String> done = new HashSet<>();
    final HashSet<String> commented = new HashSet<>();   // روابط المنشورات اللي علّقت عليها
    final JSONObject snz;

    Mine(Store s) {
        this.s = s;
        try {
            JSONArray a = new JSONArray(s.get("mine_done", "[]"));
            for (int i = 0; i < a.length(); i++) done.add(a.getString(i));
        } catch (Exception ignored) { }
        try {
            JSONArray a = new JSONArray(s.get("mine_com", "[]"));
            for (int i = 0; i < a.length(); i++) commented.add(a.getString(i));
        } catch (Exception ignored) { }
        JSONObject o;
        try { o = new JSONObject(s.get("mine_snz", "{}")); } catch (Exception e) { o = new JSONObject(); }
        snz = o;
    }

    boolean isDone(Snap.Work w) { return w.done || done.contains(w.key()); }
    boolean isMineDone(Snap.Work w) { return !w.done && done.contains(w.key()); }

    void setDone(Snap.Work w, boolean d) {
        if (d) done.add(w.key()); else done.remove(w.key());
        JSONArray a = new JSONArray();
        for (String k : done) a.put(k);
        s.put("mine_done", a.toString());
    }

    void setCommented(String link, boolean c) {
        if (c) commented.add(link); else commented.remove(link);
        JSONArray a = new JSONArray();
        for (String k : commented) a.put(k);
        s.put("mine_com", a.toString());
    }

    long snooze(Snap.Work w) { return snz.optLong(w.key(), 0); }

    void setSnooze(Snap.Work w, long atMs) {
        try { snz.put(w.key(), atMs); } catch (Exception ignored) { }
        s.put("mine_snz", snz.toString());
    }

    // بنشيل التأجيلات القديمة
    void prune(long nowMs) {
        boolean ch = false;
        for (Iterator<String> it = snz.keys(); it.hasNext(); ) {
            String k = it.next();
            if (snz.optLong(k) < nowMs - 86400_000L) { it.remove(); ch = true; }
        }
        if (ch) s.put("mine_snz", snz.toString());
    }
}
