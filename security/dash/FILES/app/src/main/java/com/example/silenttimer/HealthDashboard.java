package com.example.silenttimer;

import android.content.Context;
import android.app.NotificationManager;
import android.app.AlarmManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;
import android.view.View;
import java.util.ArrayList;

/** A read-only snapshot. Never opens a backup file or asks for a permission. */
final class HealthDashboard {
    static final String TITLE="داشبورد سلامت نکسا";
    static final class Group {
        private final ArrayList<String> rows=new ArrayList<>();
        int attention;
        void add(String label,String state,boolean review){
            rows.add((review?"• ":"")+label+"  —  "+state);
            if(review)attention++;
        }
        String details(){return android.text.TextUtils.join("\n",rows);}
    }
    static Group security(boolean pin,boolean lock,boolean recovery,boolean background){
        Group g=new Group();
        g.add("پین",pin?"تنظیم شده":"تنظیم نشده",!pin);
        g.add("قفل برنامه",!pin?"نیاز به پین دارد":lock?"فعال":"خاموش",pin&&!lock);
        g.add("کد بازیابی",recovery?"تنظیم شده":"تنظیم نشده",!recovery);
        g.add("قفل صندوق در پس‌زمینه",background?"فعال":"خاموش",!background);
        return g;
    }
    static Group backups(Context c,long now,boolean allowed){
        Group g=new Group();
        String[] names={"عمومی","تصاویر فاکتور","صندوق امن"};
        for(int i=0;i<names.length;i++){
            long last=BackupSchedule.last(c,i);
            boolean review=(i==0&&last==0)||last>now||BackupSchedule.stale(last,BackupSchedule.days(c,i),now)||BackupSchedule.due(c,i,now);
            String state=last==0?(BackupSchedule.due(c,i,now)?"موعد رسیده":"بدون سابقه در این گوشی"):
                last>now?"ساعت گوشی را بررسی کن":(review?"قدیمی":"تازه")+"، "+PersianDateUtil.pretty(last);
            g.add(names[i],state,review);
        }
        boolean on=BackupSchedule.enabled(c);
        g.add("اعلان پشتیبان",!on?"خاموش":allowed?"مجاز":"مسدود",on&&!allowed);
        return g;
    }
    static Group permissions(boolean notifications,boolean alarms,boolean overlay,boolean dnd){
        Group g=new Group();
        g.add("اعلان‌های برنامه",notifications?"مجاز":"مسدود",false);
        g.add("زنگ دقیق",alarms?"در دسترس":"محدود",false);
        g.add("نمایش روی برنامه‌ها",overlay?"مجاز":"غیرفعال",false);
        g.add("کنترل مزاحم نشوید",dnd?"مجاز":"غیرفعال",false);
        return g;
    }
    interface Navigate {void open(int index);}
    final LinearLayout panel;
    private final TextView summary;
    private final TextView[] details=new TextView[3];
    HealthDashboard(Context c,Navigate nav){
        panel=new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        summary=UiKit.sectionTitle(c,"");
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(summary,UiKit.matchWrap(c,4,8));
        String[] titles={"امنیت حساب","آخرین خروجی موفق","دسترسی‌های گوشی"};
        String[] hints={"موارد نقطه‌دار را بررسی کن. این فهرست فقط وضعیت تنظیمات را نشان می‌دهد.",
            "تاریخ خروجی از نسخه ۲۵۹ ثبت می‌شود. برای اطمینان از سلامت فایل، آن را در مرکز پشتیبان بررسی کن.",
            "فقط دسترسی‌های مورد نیازت را فعال کن. محدودیت‌های این کارت در شمارش بالا نیستند."};
        String[] actions={"تنظیمات امنیتی","مرکز پشتیبان","همه دسترسی‌ها"};
        for(int i=0;i<3;i++){
            int index=i;
            LinearLayout card=UiKit.colorfulCardLayout(c,new int[]{3,5,6}[i]);
            card.addView(UiKit.sectionTitle(c,titles[i]));
            TextView t=details[i]=UiKit.muted(c,"");
            t.setTextColor(UiKit.TEXT);t.setSaveEnabled(false);t.setLineSpacing(UiKit.dp(c,5),1f);
            card.addView(t,UiKit.matchWrap(c,6,5));
            card.addView(UiKit.muted(c,hints[i]),UiKit.matchWrap(c,0,8));
            Button b=UiKit.secondaryButton(c,actions[i]);
            b.setOnClickListener(v->nav.open(index));
            card.addView(b,UiKit.matchWrap(c,0,4));
            panel.addView(card,UiKit.matchWrap(c,0,10));
        }
    }
    void refresh(){
        Context c=panel.getContext();
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        AlarmManager am=c.getSystemService(AlarmManager.class);
        Group s=security(NexaStore.pinConfigured(c),NexaStore.lockEnabled(c),NexaStore.recoveryCodeConfigured(c),NexaStore.vaultLockOnBackground(c));
        Group b=backups(c,System.currentTimeMillis(),BackupSchedule.allowed(c));
        Group p=permissions(nm!=null&&nm.areNotificationsEnabled(),Build.VERSION.SDK_INT<31||(am!=null&&am.canScheduleExactAlarms()),
                Settings.canDrawOverlays(c),nm!=null&&nm.isNotificationPolicyAccessGranted());
        int count=s.attention+b.attention;
        String title=count==0?"امنیت و پشتیبان • بدون هشدار فعلی":
            String.format(new java.util.Locale("fa"),"%d مورد برای بررسی در امنیت و پشتیبان",count);
        summary.setText(title);
        summary.setTextColor(count==0?UiKit.TEAL:UiKit.GOLD);
        details[0].setText(s.details());details[1].setText(b.details());details[2].setText(p.details());
    }
}
