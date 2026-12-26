package com.example.silenttimer;

import java.util.ArrayList;
import java.util.List;

/** A read-only view of ordinary reminder records whose labels mention an occasion.
 * A reminder due date is not a birth date or an annual recurrence instruction. */
final class LegacyOccasionView {
    private LegacyOccasionView(){}
    static String kind(NexaStore.Reminder r){
        if(r==null||r.sourceKey==null||!r.sourceKey.isEmpty())return "";
        String text=SearchQueryPolicy.normalize(r.title+" "+r.category);
        if(text.contains("تولد")||text.contains("زادروز")||text.contains("زاد روز")||text.contains("birthday"))
            return "birthday";
        if(text.contains("سالگرد")||text.contains("anniversary")){
            if(text.contains("ازدواج"))return "marriage";
            if(text.contains("فوت")||text.contains("درگذشت")||text.contains("یادبود"))return "memorial";
            return "anniversary";
        }
        return text.contains("مناسبت")?"personal":"";
    }
    static List<NexaStore.Reminder> select(List<NexaStore.Reminder> all,String query,String filter,long now){
        List<NexaStore.Reminder> out=new ArrayList<>();
        if(all==null)return out;
        for(NexaStore.Reminder r:all){
            String k=kind(r);if(k.isEmpty())continue;
            if(OccasionDirectoryPolicy.SOON.equals(filter)){
                if(!r.active||r.done||r.whenMillis<now||r.whenMillis>OccasionDirectoryPolicy.afterDays(now,30))continue;
            }else if(OccasionDirectoryPolicy.PAUSED.equals(filter)){if(r.active)continue;}
            else if(!OccasionDirectoryPolicy.ALL.equals(filter)&&!k.equals(filter))continue;
            if(!SearchQueryPolicy.normalize(query).isEmpty()&&!SearchQueryPolicy.matches(r.title+" "+r.category,query))continue;
            out.add(r);
        }
        out.sort((a,b)->Long.compare(a.whenMillis,b.whenMillis));
        return out;
    }
    static NexaStore.Reminder unique(List<NexaStore.Reminder> all,String id){
        if(id==null||id.isEmpty())return null;
        NexaStore.Reminder match=null;
        for(NexaStore.Reminder r:all)if(id.equals(r.id)){if(match!=null)return null;match=r;}
        return match!=null&&!kind(match).isEmpty()?match:null;
    }
    static int count(Object raw)throws Exception{
        if(raw==null)return 0;
        org.json.JSONArray rows=new org.json.JSONArray((String)raw);int n=0;
        for(int i=0;i<rows.length();i++)if(!kind(NexaStore.Reminder.from(rows.getJSONObject(i))).isEmpty())n++;
        return n;
    }
}
