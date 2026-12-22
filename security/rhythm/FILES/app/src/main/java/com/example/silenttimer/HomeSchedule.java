package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDateTime;
import java.util.*;
import static com.example.silenttimer.HomePresets.Mode;

/** Local wall-clock intervals. Bit zero is Saturday. Intervals exclude their end. */
final class HomeSchedule {
    static final String STORE="nexa_home_schedule_v1";
    static final String[] DAYS={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};
    static final class Rule {
        int days,start,end;
        Mode mode;
        boolean on;
        Rule(int d,int from,int to,Mode m,boolean enabled){
            days=d;start=from;end=to;mode=m;on=enabled;
        }
        boolean valid(){
            return days>0&&days<=127&&start>=0&&start<1440&&end>=0&&end<1440&&start!=end&&mode!=null;
        }
        boolean day(int d){return (days&(1<<d))!=0;}
        int duration(){return (end-start+1440)%1440;}
        int offset(int d,int minute){
            if(!on||!valid())return -1;
            if(minute>=start&&day(d)&&(end<start||minute<end))return 0;
            if(end<start&&minute<end&&day((d+6)%7))return 1;
            return -1;
        }
        String encode(){return days+","+start+","+end+","+mode.id+","+(on?1:0);}
        static Rule parse(String raw){
            String[] a=raw.split(",",-1);
            if(a.length!=5||!("0".equals(a[4])||"1".equals(a[4])))return null;
            for(Mode m:Mode.values())if(m.id.equals(a[3])){
                Rule r=new Rule(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),m,"1".equals(a[4]));
                return r.valid()?r:null;
            }
            return null;
        }
    }
    final ArrayList<Rule> rules=new ArrayList<>();
    String manual="";
    static HomeSchedule defaults(){
        HomeSchedule h=new HomeSchedule();
        h.rules.add(new Rule(31,480,1020,Mode.WORK,false));
        h.rules.add(new Rule(127,1020,1320,Mode.PERSONAL,false));
        h.rules.add(new Rule(127,1320,420,Mode.MINIMAL,false));
        return h;
    }
    boolean enabled(){for(Rule r:rules)if(r.on)return true;return false;}
    String error(){
        BitSet occupied=new BitSet(10080);
        for(Rule r:rules){
            if(!r.valid())return "روز و ساعت هر بازه را مشخص کن. شروع و پایان باید متفاوت باشند.";
            if(!r.on)continue;
            for(int d=0;d<7;d++)if(r.day(d)){
                for(int k=0;k<r.duration();k++){
                    int t=(1440*d+r.start+k)%10080;
                    if(occupied.get(t))return "بازه‌های روشن هم‌پوشانی دارند. روزها و ساعت‌ها را بررسی کن.";
                    occupied.set(t);
                }
            }
        }
        return null;
    }
    Rule current(LocalDateTime time){
        int d=(time.getDayOfWeek().getValue()+1)%7;
        for(Rule r:rules)if(r.offset(d,time.getHour()*60+time.getMinute())>=0)return r;
        return null;
    }
    String occurrence(LocalDateTime time){
        Rule r=current(time);
        if(r==null)return "";
        int back=r.offset((time.getDayOfWeek().getValue()+1)%7,time.getHour()*60+time.getMinute());
        return time.toLocalDate().minusDays(back).toString()+"/"+r.encode();
    }
    boolean overridden(LocalDateTime time){return !manual.isEmpty()&&manual.equals(occurrence(time));}
    Mode effective(Mode fallback,LocalDateTime time){
        Rule r=current(time);
        return r==null||overridden(time)?fallback:r.mode;
    }
    void override(Context c,LocalDateTime time){
        manual=occurrence(time);
        c.getSharedPreferences(STORE,0).edit().putString("manual",manual).apply();
    }
    boolean save(Context c){
        if(error()!=null)return false;
        List<String> rows=new ArrayList<>();
        for(Rule r:rules)rows.add(r.encode());
        manual="";
        c.getSharedPreferences(STORE,0).edit().putString("rows",android.text.TextUtils.join(";",rows)).remove("manual").apply();
        return true;
    }
    static HomeSchedule load(Context c){
        SharedPreferences p=c.getSharedPreferences(STORE,0);
        try{
            String raw=p.getString("rows",null);
            if(raw==null)return defaults();
            HomeSchedule h=new HomeSchedule();
            if(!raw.isEmpty())for(String token:raw.split(";",-1)){
                Rule r=Rule.parse(token);
                if(r==null)return defaults();
                h.rules.add(r);
            }
            h.manual=p.getString("manual","");
            return h.error()==null?h:defaults();
        }catch(IllegalArgumentException|ClassCastException e){return defaults();}
    }
}
