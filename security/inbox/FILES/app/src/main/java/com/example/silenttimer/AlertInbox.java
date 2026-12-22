package com.example.silenttimer;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.*;
import java.util.*;

final class AlertInbox {
    static final String TITLE="مرکز اعلان‌ها", STORE="nexa_inbox_v1";
    static final String[] LABELS={"امنیت","باتری","دارو","یادآوری","پشتیبان","تماس","هواشناسی","سایر"};
    static int category(String channel){
        if(channel==null)return 7;
        int priority=NexaNotificationEngine.priorityForChannel(channel);
        if(priority>=NexaNotificationEngine.PRIORITY_SECURITY)return 0;
        if(priority==NexaNotificationEngine.PRIORITY_BATTERY)return 1;
        if(priority==NexaNotificationEngine.PRIORITY_MEDICINE)return 2;
        if(priority==NexaNotificationEngine.PRIORITY_REMINDER)return 3;
        if(BackupSchedule.CHANNEL.equals(channel))return 4;
        if(NotificationChannelHelper.CHANNEL_MISSED_CALL.equals(channel))return 5;
        if(NotificationChannelHelper.CHANNEL_WEATHER.equals(channel))return 6;
        return 7;
    }
    static final class Snapshot {
        final int[] counts=new int[LABELS.length];
        final long[] latest=new long[LABELS.length];
        void add(String channel,long time){
            int i=category(channel);
            counts[i]++;
            latest[i]=Math.max(latest[i],time);
        }
        boolean unread(SharedPreferences p,int i){
            return counts[i]>0&&latest[i]!=p.getLong("seen"+i,-1);
        }
        boolean tracked(SharedPreferences p,int i){
            return counts[i]>0&&p.getBoolean("follow"+i,false);
        }
        boolean visible(SharedPreferences p,int i,int filter){
            return counts[i]>0&&(filter==0||(filter==1&&unread(p,i))||(filter==2&&tracked(p,i)));
        }
        void mark(SharedPreferences p,int i,boolean seen){
            if(counts[i]==0)return;
            p.edit().putLong("seen"+i,seen?latest[i]:-1L).apply();
        }
        void follow(SharedPreferences p,int i){
            if(counts[i]>0)p.edit().putBoolean("follow"+i,!tracked(p,i)).apply();
        }
        void clearAbsent(SharedPreferences p){
            SharedPreferences.Editor e=p.edit();
            for(int i=0;i<LABELS.length;i++)if(counts[i]==0)e.remove("seen"+i).remove("follow"+i);
            e.apply();
        }
    }
    interface Route { void open(int category); }
    final LinearLayout panel;
    final LinearLayout list;
    final TextView summary;
    private final Context c;
    private final SharedPreferences prefs;
    private final Route route;
    private int filter;
    private final Button[] tabs=new Button[3];
    private static final String[] FILTERS={"همه","جدید","پیگیری"};
    AlertInbox(Context context,Route target){
        c=context;route=target;
        prefs=c.getSharedPreferences(STORE,0);
        panel=column();
        summary=UiKit.sectionTitle(c,"");
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(summary,UiKit.matchWrap(c,4,8));
        panel.addView(UiKit.muted(c,"فقط اعلان‌های فعال نکسا نمایش داده می‌شوند. خواندن یا پیگیری یک دسته، هشدار گوشی را قطع نمی‌کند."),UiKit.matchWrap(c,0,8));
        LinearLayout bar=new LinearLayout(c);
        for(int i=0;i<3;i++){
            int index=i;
            tabs[i]=UiKit.secondaryButton(c,FILTERS[i]);
            tabs[i].setTextSize(13);
            tabs[i].setOnClickListener(v->{filter=index;refresh();});
            bar.addView(tabs[i],new LinearLayout.LayoutParams(0,-2,1f));
        }
        panel.addView(bar,UiKit.matchWrap(c,0,8));
        Button reload=UiKit.secondaryButton(c,"به‌روزرسانی اعلان‌ها");
        reload.setOnClickListener(v->refresh());
        panel.addView(reload,UiKit.matchWrap(c,0,8));
        list=column();panel.addView(list);
        Button health=UiKit.secondaryButton(c,"بررسی سلامت و دسترسی‌ها");
        health.setOnClickListener(v->route.open(-1));
        panel.addView(health,UiKit.matchWrap(c,6,4));
    }
    private LinearLayout column(){
        LinearLayout box=new LinearLayout(c);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }
    void refresh(){
        Snapshot s=new Snapshot();
        boolean enabled;
        try{
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            enabled=nm.areNotificationsEnabled();
            for(StatusBarNotification n:nm.getActiveNotifications()){
                if(!c.getPackageName().equals(n.getPackageName()))continue;
                if((n.getNotification().flags&android.app.Notification.FLAG_GROUP_SUMMARY)!=0)continue;
                s.add(n.getNotification().getChannelId(),n.getPostTime());
            }
        }catch(RuntimeException e){
            list.removeAllViews();summary.setText("دریافت اعلان‌ها ممکن نشد. دوباره تلاش کن.");return;
        }
        s.clearAbsent(prefs);
        render(s,enabled);
    }
    void render(Snapshot s,boolean enabled){
        list.removeAllViews();
        for(int i=0;i<3;i++){
            tabs[i].setSelected(filter==i);
            tabs[i].setTextColor(filter==i?UiKit.GOLD:UiKit.TEXT);
            String label=(filter==i?"✓ ":"")+FILTERS[i];
            tabs[i].setText(label);
        }
        int total=0,fresh=0;
        for(int i=0;i<LABELS.length;i++){
            total+=s.counts[i];
            if(s.unread(prefs,i))fresh++;
            if(s.visible(prefs,i,filter))card(s,i,enabled);
        }
        String header=String.format(new Locale("fa"),"%d اعلان فعال • %d دسته جدید",total,fresh);
        summary.setText(header);
        if(!enabled)list.addView(UiKit.muted(c,"اعلان‌های نکسا در اندروید مسدود است. تنظیمات گوشی را بررسی کن."));
        boolean empty=true;
        for(int i=0;i<LABELS.length;i++)if(s.visible(prefs,i,filter))empty=false;
        if(empty)list.addView(UiKit.muted(c,filter==0?"اعلان فعالی وجود ندارد.":filter==1?"دسته جدیدی نداری.":"دسته‌ای برای پیگیری انتخاب نشده است."),UiKit.matchWrap(c,8,10));
    }
    private void card(Snapshot s,int i,boolean enabled){
        boolean unread=s.unread(prefs,i),follow=s.tracked(prefs,i);
        LinearLayout card=UiKit.colorfulCardLayout(c,i%6);
        String title=String.format(new Locale("fa"),"%s • %d اعلان%s%s",LABELS[i],s.counts[i],unread?" • جدید":"",follow?" • پیگیری":"");
        card.addView(UiKit.sectionTitle(c,title));
        String when="آخرین اعلان  "+PersianDateUtil.pretty(s.latest[i])+"  "+android.text.format.DateFormat.format("HH:mm",s.latest[i]);
        card.addView(UiKit.muted(c,when),UiKit.matchWrap(c,4,6));
        Button read=UiKit.secondaryButton(c,unread?"علامت‌گذاری به‌عنوان خوانده‌شده":"برگرداندن به جدید");
        read.setOnClickListener(v->{s.mark(prefs,i,unread);render(s,enabled);});
        card.addView(read,UiKit.matchWrap(c,0,5));
        Button track=UiKit.secondaryButton(c,follow?"پایان پیگیری":"برای پیگیری نگه دار");
        track.setOnClickListener(v->{s.follow(prefs,i);render(s,enabled);});
        card.addView(track,UiKit.matchWrap(c,0,5));
        if(i==0||i==4){
            Button go=UiKit.secondaryButton(c,i==0?"تنظیمات امنیتی":"مرکز پشتیبان");
            go.setOnClickListener(v->route.open(i));
            card.addView(go,UiKit.matchWrap(c,0,4));
        }
        list.addView(card,UiKit.matchWrap(c,0,10));
    }
}
