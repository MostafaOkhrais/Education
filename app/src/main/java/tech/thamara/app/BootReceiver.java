package tech.thamara.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// بعيد جدولة التذكيرات بعد ما الجوال يشتغل من جديد
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        // بعد تشغيل الجوال أو بعد تحديث التطبيق (التحديث بيمسح المنبّهات)
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        Store st = new Store(c);
        String ev = st.get("c_events");
        if (st.loggedIn() && ev != null) Reminders.schedule(c, ev);
    }
}
