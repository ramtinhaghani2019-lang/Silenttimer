package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** Finance ownership is explicit in the existing portable reminder array.
 * Both records commit together; unchanged fields never re-arm a dismissed occurrence. */
final class FinanceReminderController {
    private FinanceReminderController(){}
    static String key(String id){return FinanceReminderPolicy.key(id);}
    static boolean owned(String source){return FinanceReminderPolicy.owned(source);}
    static NexaStore.Reminder active(Context c,String id){
        for(NexaStore.Reminder r:NexaStore.reminders(c))
            if(key(id).equals(r.sourceKey)&&r.active&&!r.done)return r;
        return null;
    }
    interface Operation {void perform(NexaStore.Reminder r);}
    static void save(Context c,PersonalFinance.Entry entry,boolean changeReminder,Long due)throws Exception{
        change(c,entry.id,entry,changeReminder,due,System.currentTimeMillis(),
                r->BackgroundReliability.run(c,"finance.cancel",()->ReminderScheduler.cancelReminder(c,r)),
                r->BackgroundReliability.run(c,"finance.schedule",()->ReminderScheduler.restoreRows(c,Collections.singletonList(r),
                    id->NexaStore.reminder(c,id),token->NexaStore.tokenDismissed(c,token),System::currentTimeMillis,
                    (id,token,when,repeat)->ReminderScheduler.scheduleToken(c,id,token,when,repeat))));
        refresh(c);
    }
    static void delete(Context c,String id)throws Exception{
        change(c,id,null,true,null,System.currentTimeMillis(),
                r->BackgroundReliability.run(c,"finance.cancel",()->ReminderScheduler.cancelReminder(c,r)),r->{});
        refresh(c);
    }
    private static void refresh(Context c){
        BackgroundReliability.run(c,"finance.lock",()->ReminderScheduler.updateLockCard(c));
        BackgroundReliability.run(c,"finance.refresh",()->TodayNotificationManager.refresh(c));
    }
    static void change(Context c,String id,PersonalFinance.Entry entry,boolean changeReminder,Long due,long now,
                       Operation cancel,Operation install)throws Exception{
        synchronized(NexaStore.class){
            if(entry!=null&&!id.equals(entry.id))throw new IllegalArgumentException("شناسه نامعتبر است.");
            SharedPreferences p=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
            PersonalFinance.Book b=PersonalFinanceStore.decode(p.getString(PersonalFinanceStore.KEY,PersonalFinanceStore.empty()));
            if(entry==null)b.remove(id);else b.put(entry);
            String book=PersonalFinanceStore.encode(b);PersonalFinanceStore.decode(book);
            if(!changeReminder&&entry!=null){
                if(!p.edit().putString(PersonalFinanceStore.KEY,book).commit())throw new IllegalStateException("ذخیره انجام نشد.");
                return;
            }
            FinanceReminderPolicy.validateDue(entry!=null,due,now);
            JSONArray old=new JSONArray(p.getString("reminders","[]")),next=new JSONArray();
            List<NexaStore.Reminder> linked=new ArrayList<>();
            for(int i=0;i<old.length();i++){
                JSONObject o=old.getJSONObject(i);
                if(key(id).equals(o.optString("sourceKey")))linked.add(NexaStore.Reminder.from(o));
                else next.put(o);
            }
            if(due!=null&&linked.size()==1&&linked.get(0).active&&!linked.get(0).done&&linked.get(0).whenMillis==due){
                if(!p.edit().putString(PersonalFinanceStore.KEY,book).commit())throw new IllegalStateException("ذخیره انجام نشد.");
                return;
            }
            NexaStore.Reminder replacement=null;
            if(due!=null){
                replacement=new NexaStore.Reminder();replacement.sourceKey=key(id);
                replacement.title="یادآور مالی";replacement.category="مالی";replacement.icon="📅";
                replacement.note="";replacement.whenMillis=due;replacement.offsetsMinutes="0";
                replacement.repeatMinutes=0;replacement.recurrence="none";next.put(replacement.json());
            }
            if(!p.edit().putString(PersonalFinanceStore.KEY,book).putString("reminders",next.toString()).commit())
                throw new IllegalStateException("ذخیره انجام نشد.");
            for(NexaStore.Reminder r:linked)cancel.perform(r);
            if(replacement!=null)install.perform(replacement);
        }
    }
    /** Legacy restore lacking finance keeps its current links and dismissed occurrences.
     * Full restore accepts only links to entries in its restored finance ledger. */
    static void reconcileRestore(Map<String,Object> decoded,Map<String,?> snapshot,boolean legacy)throws Exception{
        Object value=decoded.get(PersonalFinanceStore.KEY);
        Set<String> valid=new HashSet<>();
        if(value!=null)for(PersonalFinance.Entry e:PersonalFinanceStore.decode((String)value).entries)valid.add(key(e.id));
        JSONArray incoming=new JSONArray((String)decoded.getOrDefault("reminders","[]"));
        JSONArray result=new JSONArray();Set<String> ids=new HashSet<>();boolean changed=false;
        for(int i=0;i<incoming.length();i++){
            JSONObject row=incoming.getJSONObject(i);
            String source=row.optString("sourceKey");
            if(owned(source)&&(legacy||!valid.contains(source))){changed=true;continue;}
            result.put(row);ids.add(row.optString("id"));
        }
        if(legacy&&snapshot.containsKey("reminders")){
            JSONArray prior=new JSONArray((String)snapshot.get("reminders"));
            Set<String> oldTokens=new HashSet<>(),retainedTokens=new HashSet<>();
            Object before=snapshot.get("dismissed_tokens"),after=decoded.get("dismissed_tokens");
            if(before instanceof Set)for(Object x:(Set<?>)before)if(x instanceof String)oldTokens.add((String)x);
            if(after instanceof Set)for(Object x:(Set<?>)after)if(x instanceof String)retainedTokens.add((String)x);
            for(int i=0;i<prior.length();i++){
                JSONObject row=prior.getJSONObject(i);
                if(!valid.contains(row.optString("sourceKey")))continue;
                NexaStore.Reminder r=NexaStore.Reminder.from(row);
                if(!ids.add(r.id))throw new IllegalArgumentException("Duplicate finance reminder identity");
                result.put(row);changed=true;
                for(String rule:AlertRules.split(r.offsetsMinutes)){
                    String t=ReminderScheduler.occurrenceToken(r.id,rule,r.whenMillis);
                    if(oldTokens.contains(t))retainedTokens.add(t);
                }
            }
            if(!retainedTokens.isEmpty())decoded.put("dismissed_tokens",retainedTokens);
        }
        if(changed)decoded.put("reminders",result.toString());
    }
}
