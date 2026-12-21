package com.example.silenttimer;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import android.content.pm.PackageManager;
import java.util.Calendar;

/** Device-only metadata. No filenames, password material, content or backup URIs. */
final class BackupSchedule {
    static final String STORE="nexa_backup_schedule_v1",OPEN="nexa.open.backup";
    static final int ID=754259;
    static final long DAY=86400000L;
    static final String CHANNEL="nexa_backup_due";
    static final int[] PERIODS={0,1,7,30};
    static final String[] OPTIONS={"خاموش","هر روز","هر ۷ روز","هر ۳۰ روز"};
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,0);}
    private static void validate(int kind){if(kind<0||kind>=3)throw new IllegalArgumentException();}
    static int days(Context c,int kind){validate(kind);return prefs(c).getInt("days"+kind,0);}
    static long last(Context c,int kind){validate(kind);return prefs(c).getLong("last"+kind,0);}
    static void set(Context c,int kind,int days,long now){
        validate(kind);
        if(days!=0&&days!=1&&days!=7&&days!=30)throw new IllegalArgumentException();
        if(days(c,kind)==days)return;
        prefs(c).edit().putInt("days"+kind,days).putLong("start"+kind,now).apply();
    }
    static void saved(Context c,int kind,long now){
        validate(kind);
        if(now<=0)throw new IllegalArgumentException();
        prefs(c).edit().putLong("last"+kind,now).apply();
    }
    static boolean stale(long last,int days,long now){
        return last>0&&last<=now&&now-last>=(days==0?7:days)*DAY;
    }
    static boolean due(Context c,int kind,long now){
        int interval=days(c,kind);
        if(interval==0)return false;
        long time=last(c,kind);
        if(time==0)time=prefs(c).getLong("start"+kind,0);
        return stale(time,interval,now);
    }
    static boolean anyDue(Context c,long now){
        for(int i=0;i<3;i++)if(due(c,i,now))return true;
        return false;
    }
    static boolean window(long previous,long now,int hour){
        return hour>=9&&hour<21&&(previous<=0||now-previous>=DAY);
    }
    static String status(Context c,int kind,long now){
        long time=last(c,kind);int interval=days(c,kind);
        if(time==0)return due(c,kind,now)?"موعد پشتیبان رسیده • خروجی موفقی ثبت نشده":"از این نسخه به بعد، هنوز خروجی موفقی ثبت نشده";
        if(time>now)return "زمان ثبت در آینده است. ساعت گوشی را بررسی کن.";
        long age=(now-time)/DAY;
        String elapsed=age==0?"کمتر از یک روز پیش":age+" روز پیش";
        return "آخرین خروجی موفق  "+PersianDateUtil.pretty(time)+"\n"+elapsed+
            (stale(time,interval,now)?" • پشتیبان تازه بساز":"");
    }
    static boolean enabled(Context c){
        for(int i=0;i<3;i++)if(days(c,i)>0)return true;
        return false;
    }
    static boolean allowed(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null||!nm.areNotificationsEnabled())return false;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static boolean sync(Context c){
        try{
            JobScheduler jobs=c.getSystemService(JobScheduler.class);
            if(jobs==null)return false;
            if(!enabled(c)){
                if(jobs.getPendingJob(ID)!=null)jobs.cancel(ID);
                clearIfDone(c);return true;
            }
            if(jobs.getPendingJob(ID)!=null)return true;
            JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,BackupReminderJob.class))
                .setPersisted(true).setPeriodic(4*60*60*1000L).build();
            return jobs.schedule(job)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException e){return false;}
    }
    static void clearIfDone(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm!=null&&!anyDue(c,System.currentTimeMillis()))nm.cancel(ID);
    }
    static synchronized void notifyIfDue(Context c){
        Calendar clock=Calendar.getInstance();
        long now=clock.getTimeInMillis();
        if(!anyDue(c,now)){clearIfDone(c);return;}
        if(!window(prefs(c).getLong("notified",0),now,clock.get(Calendar.HOUR_OF_DAY))||!allowed(c))return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"یادآوری پشتیبان",NotificationManager.IMPORTANCE_LOW);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(channel);
        Intent i=new Intent(c,SettingsActivity.class).putExtra(OPEN,true);
        PendingIntent pi=PendingIntent.getActivity(c,ID,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        int icon=android.R.drawable.ic_popup_reminder;
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(icon)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationPrivacy.publicVersion(c,CHANNEL,icon,"Nexa"))
            .setContentTitle("یادآوری نکسا").setContentText("وقت تهیه پشتیبان تازه رسیده است.")
            .setContentIntent(pi).setAutoCancel(true).build();
        nm.notify(ID,n);
        prefs(c).edit().putLong("notified",now).apply();
    }
}
