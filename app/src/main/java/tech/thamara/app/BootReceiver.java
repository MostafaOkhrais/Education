package tech.thamara.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يعيد جدولة التذكيرات بعد إعادة تشغيل الجوال، من النسخة المحفوظة (بدون نت). */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        Store st = new Store(c);
        String ev = st.get("c_events");
        if (st.loggedIn() && ev != null) Reminders.schedule(c, ev);
    }
}
