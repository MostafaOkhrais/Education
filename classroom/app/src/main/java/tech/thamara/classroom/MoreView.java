package tech.thamara.classroom;

import android.Manifest;
import android.app.TimePickerDialog;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

// المزيد: الحسابات، التذكيرات، المظهر واللغة، الخصوصية
final class MoreView {
    static void build(MainActivity a, LinearLayout out) {
        out.addView(a.titleRow("المزيد", null, false));
        accounts(a, out);
        reminders(a, out);
        look(a, out);
        privacy(a, out);
    }

    static LinearLayout section(MainActivity a, LinearLayout out, String title) {
        TextView t = Ui.tv(a, title, 13, Ui.MUTED, true);
        Ui.add(out, t, 18);
        LinearLayout c = Ui.card(a);
        Ui.add(out, c, 8);
        return c;
    }

    static void accounts(MainActivity a, LinearLayout out) {
        LinearLayout card = section(a, out, "الحسابات");
        List<Store> all = Store.all(a);
        for (Store s : all) {
            boolean act = s.acct.equals(a.store.acct);
            String email = s.get("email", "");
            LinearLayout r = Ui.row(a);
            r.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            TextView b = Ui.badge(a, Ui.initial(email), 40);
            r.addView(b);
            LinearLayout t = Ui.col(a);
            TextView em = Ui.tv(a, email.isEmpty() ? L.t("حساب جوجل") : email, 13, Ui.INK, true);
            em.setTextDirection(View.TEXT_DIRECTION_LTR);
            em.setGravity(Gravity.START);
            em.setSingleLine(true);
            em.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            t.addView(em);
            if (act) Ui.add(t, Ui.tv(a, "الحساب الحالي", 11, Ui.OK, true), 2);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Ui.dp(a, 12));
            r.addView(t, tl);
            View trash = Ui.icon(a, R.drawable.i_trash, Ui.HINT, 20);
            trash.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
            trash.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
            trash.setOnClickListener(v -> Cards.confirm(a, L.f("بدك تشيل حساب {0}؟ بنمسح بياناته من الجهاز.", email), "شيل الحساب", () -> a.removeAccount(s)));
            r.addView(trash);
            if (!act) r.setOnClickListener(v -> a.switchTo(s.acct));
            Ui.add(card, r, card.getChildCount() == 0 ? 0 : 4);
        }
        TextView add = Ui.button(a, "+ إضافة حساب", false);
        add.setOnClickListener(v -> a.startLogin());
        Ui.add(card, add, 12);
    }

    static void reminders(MainActivity a, LinearLayout out) {
        LinearLayout card = section(a, out, "التذكيرات");
        card.addView(switchRow(a, "ملخص كل صبح", "إشعار بالواجبات والامتحانات القريبة", Remind.on(a), on -> {
            a.global().putBool("daily", on);
            Remind.schedule(a);
            askNotif(a, on);
        }));
        TextView time = Ui.button(a, L.f("الوقت: {0}  (غيّره)", String.format(L.locale(), "%02d:%02d", Remind.hour(a), Remind.minute(a))), false);
        time.setOnClickListener(v -> new TimePickerDialog(a, (tp, h, m) -> {
            a.global().putLong("hour", h);
            a.global().putLong("min", m);
            Remind.schedule(a);
            a.render();
        }, Remind.hour(a), Remind.minute(a), false).show());
        Ui.add(card, time, 10);
        Ui.add(card, switchRow(a, "تذكير لكل واجب", "قبل الموعد بـ 24 ساعة و3 ساعات", Remind.itemsOn(a), on -> {
            a.global().putBool("items", on);
            Remind.schedule(a);
            askNotif(a, on);
        }), 16);
    }

    static void askNotif(MainActivity a, boolean on) {
        if (on && Build.VERSION.SDK_INT >= 33) a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    interface Toggle { void on(boolean b); }

    static View switchRow(MainActivity a, String title, String sub, boolean on, Toggle t) {
        LinearLayout rr = Ui.row(a);
        LinearLayout rt = Ui.col(a);
        rt.addView(Ui.tv(a, title, 15, Ui.INK, true));
        Ui.add(rt, Ui.tv(a, sub, 12, Ui.MUTED, false), 2);
        rr.addView(rt, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(a);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener((b, v) -> t.on(v));
        rr.addView(sw);
        return rr;
    }

    static void look(MainActivity a, LinearLayout out) {
        LinearLayout card = section(a, out, "المظهر واللغة");
        card.addView(Ui.tv(a, "المظهر", 14, Ui.INK, true));
        card.addView(choices(a, new String[][]{{"auto", "تلقائي"}, {"light", "فاتح"}, {"dark", "داكن"}}, a.global().get("theme", "auto"), v -> {
            a.global().put("theme", v);
            a.recreate();
        }), new LinearLayout.LayoutParams(-1, -2));
        ((LinearLayout.LayoutParams) card.getChildAt(1).getLayoutParams()).topMargin = Ui.dp(a, 8);
        Ui.add(card, Ui.tv(a, "اللغة", 14, Ui.INK, true), 14);
        Ui.add(card, choices(a, new String[][]{{"auto", "تلقائي"}, {"ar", "العربية"}, {"en", "English"}}, a.global().get("lang", "auto"), v -> {
            a.global().put("lang", v);
            a.recreate();
        }), 8);
    }

    interface Pick { void on(String v); }

    static View choices(MainActivity a, String[][] opts, String cur, Pick p) {
        LinearLayout row = Ui.row(a);
        for (String[] o : opts) {
            TextView t = Ui.pill(a, o[1], o[0].equals(cur));
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> p.on(o[0]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMarginEnd(Ui.dp(a, 8));
            row.addView(t, lp);
        }
        return row;
    }

    static void privacy(MainActivity a, LinearLayout out) {
        LinearLayout card = section(a, out, "الخصوصية");
        card.addView(Ui.tv(a, "بياناتك عندك بس", 15, Ui.INK, true));
        Ui.add(card, Ui.tv(a, "التطبيق بيقرأ (قراءة فقط) المواد والواجبات وحالة تسليمك والإعلانات والمواد التعليمية من حسابك، وبيخزّنها على جهازك فقط. ما بيوصلنا منها شي، وما بنشوف كلمة سرك. تقدر تسحب الصلاحية بأي وقت من myaccount.google.com/permissions.", 12, Ui.MUTED, false), 6);
        Ui.add(card, Ui.tv(a, "يرسل التطبيق عند فتحه رقماً عشوائياً ينشئه بنفسه مع اسم التطبيق ورقم الإصدار ونوع المنصة، لعدّ التثبيتات والمستخدمين النشطين. لا يُرسل اسمك أو بريدك أو أي من محتوى التطبيق، ولا يُسجَّل عنوان IP.", 12, Ui.MUTED, false), 6);
        TextView pr = Ui.tv(a, "سياسة الخصوصية", 13, Ui.ACCENT, true);
        pr.setOnClickListener(v -> a.open(MainActivity.PRIVACY));
        Ui.add(card, pr, 10);

        TextView outBtn = Ui.button(a, "تسجيل الخروج من هالحساب", false);
        outBtn.setOnClickListener(v -> Cards.confirm(a, "بدك تطلع من هالحساب؟ بنمسح بياناته من الجهاز.", "تسجيل الخروج", a::signOutCurrent));
        Ui.add(out, outBtn, 18);
        TextView by = Ui.tv(a, "من ثمرة · thamara.tech", 11, Ui.HINT, false);
        by.setGravity(Gravity.CENTER);
        by.setOnClickListener(v -> a.open(MainActivity.SITE));
        Ui.add(out, by, 14);
    }
}
