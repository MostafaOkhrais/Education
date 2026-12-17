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
            Reminders.notify(c, i.getIntExtra("id", 1), i.getStringExtra("t"), i.getStringExtra("x"));
        } else if ("poll".equals(i.getAction())) {
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    Store st = new Store(c);
                    if (st.loggedIn()) {
                        Moodle m = new Moodle(st);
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
                        if (fresh > 0 && last > 0) Reminders.notify(c, 99, "إشعار جديد على موقع جامعتك", top == null ? "" : top);
                    }
                } catch (Exception ignored) { }
                pr.finish();
            }).start();
        }
    }
}
