package com.example.silenttimer;

import android.content.Context;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Explicit opt-in; use existing linked-reminder storage so all backup formats remain compatible. */
final class DocumentReminderController {
    private DocumentReminderController(){}
    static String key(NexaStore.DocumentItem d){return "doc:"+d.id;}

    /** Status reflects a saved active reminder, not just the document's old alert template. */
    static NexaStore.Reminder active(Context c,NexaStore.DocumentItem d){
        if(d==null)return null;
        for(NexaStore.Reminder r:NexaStore.reminders(c))
            if(key(d).equals(r.sourceKey)&&r.active&&!r.done)return r;
        return null;
    }

    static boolean sameSchedule(NexaStore.Reminder old,NexaStore.DocumentItem d){
        return old!=null && old.whenMillis==d.expiryDate && old.repeatMinutes==d.alertRepeat
                && AlertRules.split(old.offsetsMinutes).equals(AlertRules.split(d.alertRules))
                && ReminderRecurrence.normalize(old.recurrence).equals(ReminderRecurrence.normalize(d.recurrence));
    }

    @FunctionalInterface interface Operation {void perform(NexaStore.Reminder r);}

    /** Actual entry point wraps platform calls; failures do not erase saved documents/links. */
    static void apply(Context c,NexaStore.DocumentItem d,boolean enable,long now,String oldTitle){
        apply(c,d,enable,now,oldTitle,
                r->BackgroundReliability.run(c,"doc.cancel",()->ReminderScheduler.cancelReminder(c,r)),
                r->BackgroundReliability.run(c,"doc.schedule",()->ReminderScheduler.restoreRows(c,
                        Collections.singletonList(r),id->NexaStore.reminder(c,id),
                        token->NexaStore.tokenDismissed(c,token),System::currentTimeMillis,
                        (id,token,when,repeat)->ReminderScheduler.scheduleToken(c,id,token,when,repeat))));
        BackgroundReliability.run(c,"doc.lock",()->ReminderScheduler.updateLockCard(c));
        BackgroundReliability.run(c,"doc.refresh",()->TodayNotificationManager.refresh(c));
    }

    /**
     * Never refresh unchanged schedules: keep their token IDs, dismissed state, and
     * per-occurrence completion history. Disabling an active link removes only doc:id.
     * Platform installation/cancellation is injectable for isolated tests.
     */
    static void apply(Context c,NexaStore.DocumentItem d,boolean enable,long now,String oldTitle,
                      Operation cancel,Operation install){
        List<NexaStore.Reminder> rows=NexaStore.reminders(c);
        List<NexaStore.Reminder> linked=new ArrayList<>();
        NexaStore.Reminder active=null;
        for(NexaStore.Reminder r:rows)if(key(d).equals(r.sourceKey)){
            linked.add(r);if(active==null&&r.active&&!r.done)active=r;
        }
        if(!enable&&active==null)return; // preserve legacy inactive/completed history on unrelated edits
        if(enable&&sameSchedule(active,d)){
            if(!Objects.equals(d.title,oldTitle)&&Objects.equals(active.title,"تمدید "+oldTitle)){
                active.title="تمدید "+d.title;
                NexaStore.saveReminders(c,rows);
            }
            return;
        }
        if(enable&&(!DocumentExpiryPolicy.validAlertRules(d.expiryDate,d.alertRules)
                ||!DocumentExpiryPolicy.hasFutureAlert(d.expiryDate,d.alertRules,now)))
            throw new IllegalArgumentException("Future document alert required");
        // Persist source removal first: any raced old delivery is rejected by receiver identity.
        rows.removeIf(r->key(d).equals(r.sourceKey));
        NexaStore.Reminder replacement=null;
        if(enable){
            replacement=new NexaStore.Reminder();
            replacement.title="تمدید "+d.title;
            replacement.category="مدارک";replacement.icon="📄";
            replacement.note=""; // do not copy document numbers or notes to reminder payloads
            replacement.sourceKey=key(d);replacement.whenMillis=d.expiryDate;
            replacement.offsetsMinutes=d.alertRules;replacement.repeatMinutes=d.alertRepeat;
            replacement.recurrence=ReminderRecurrence.normalize(d.recurrence);
            rows.add(replacement);
        }
        NexaStore.saveReminders(c,rows);
        for(NexaStore.Reminder r:linked)cancel.perform(r);
        if(replacement!=null)install.perform(replacement);
    }

    /** Title-only document edits do not recreate or un-dismiss a linked reminder. */
    static void rename(Context c,NexaStore.DocumentItem d,String oldTitle){
        NexaStore.Reminder r=active(c,d);
        if(r!=null&&Objects.equals(r.title,"تمدید "+oldTitle)){
            r.title="تمدید "+d.title;
            NexaStore.updateReminder(c,r);
        }
        BackgroundReliability.run(c,"doc.refresh",()->TodayNotificationManager.refresh(c));
    }

    /** Explicit document deletion removes saved links first, then refreshes the agenda. */
    static void delete(Context c,NexaStore.DocumentItem d){
        delete(c,d,r->BackgroundReliability.run(c,"doc.cancel",()->ReminderScheduler.cancelReminder(c,r)));
        BackgroundReliability.run(c,"doc.lock",()->ReminderScheduler.updateLockCard(c));
        BackgroundReliability.run(c,"doc.refresh",()->TodayNotificationManager.refresh(c));
    }
    static void delete(Context c,NexaStore.DocumentItem d,Operation cancel){
        List<NexaStore.Reminder> rows=NexaStore.reminders(c),linked=new ArrayList<>();
        for(NexaStore.Reminder r:rows)if(key(d).equals(r.sourceKey))linked.add(r);
        if(!linked.isEmpty()){
            rows.removeIf(r->key(d).equals(r.sourceKey));
            NexaStore.saveReminders(c,rows);
            for(NexaStore.Reminder r:linked)cancel.perform(r);
        }
        NexaStore.removeDocument(c,d.id);
    }
}
