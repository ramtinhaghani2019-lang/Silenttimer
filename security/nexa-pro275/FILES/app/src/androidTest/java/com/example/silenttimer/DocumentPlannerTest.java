package com.example.silenttimer;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import static org.junit.Assert.*;

/** Test real persisted documents and links, injecting operations so no alarm is installed. */
public class DocumentPlannerTest {
    private Context base,src,dst;
    private String prefix;
    private static final long NOW=1800000000000L;
    private final List<String> installed=new ArrayList<>(),cancelled=new ArrayList<>();
    private Context side(String tag){return new ContextWrapper(base){
        @Override public SharedPreferences getSharedPreferences(String name,int mode){
            return base.getSharedPreferences(prefix+tag+name,mode);
        }
    };}
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="docs_"+UUID.randomUUID()+"_";
        src=side("s");dst=side("d");SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String tag:new String[]{"s","d"})
            for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})
                base.deleteSharedPreferences(prefix+tag+name);
    }
    private NexaStore.DocumentItem doc(){
        NexaStore.DocumentItem d=new NexaStore.DocumentItem();
        d.title="Synthetic";d.number="synthetic-number";d.note="synthetic-note";
        d.issueDate=NOW-1;d.expiryDate=NOW+2*DocumentExpiryPolicy.DAY_MS;d.alertRules="1440,0";
        NexaStore.addDocument(src,d);return d;
    }
    private void save(NexaStore.DocumentItem d,boolean on,String old){
        DocumentReminderController.apply(src,d,on,NOW,old,r->cancelled.add(r.id),r->installed.add(r.id));
    }
    @Test public void optionalAndStableIdentity(){
        NexaStore.DocumentItem d=doc();
        save(d,false,d.title);
        assertNull(DocumentReminderController.active(src,d));
        assertTrue(installed.isEmpty());assertTrue(cancelled.isEmpty());
        save(d,true,d.title);
        NexaStore.Reminder first=DocumentReminderController.active(src,d);
        assertNotNull(first);assertEquals("",first.note);
        assertEquals(d.expiryDate,first.whenMillis);assertEquals(1,installed.size());
        String token=ReminderScheduler.occurrenceToken(first.id,"0",first.whenMillis);
        NexaStore.dismissToken(src,token);
        first.completedDueDates="123";NexaStore.updateReminder(src,first);
        String old=d.title;d.title="Synthetic renamed";NexaStore.updateDocument(src,d);
        save(d,true,old);
        NexaStore.Reminder same=DocumentReminderController.active(src,d);
        assertEquals(first.id,same.id);assertEquals("123",same.completedDueDates);
        assertEquals("تمدید Synthetic renamed",same.title);
        assertTrue(NexaStore.tokenDismissed(src,token));
        assertEquals(1,installed.size());assertTrue(cancelled.isEmpty());
        d.expiryDate+=DocumentExpiryPolicy.DAY_MS;NexaStore.updateDocument(src,d);
        save(d,true,d.title);
        NexaStore.Reminder replacement=DocumentReminderController.active(src,d);
        assertNotEquals(first.id,replacement.id);
        assertEquals(Arrays.asList(first.id),cancelled);
        assertEquals(2,installed.size());assertEquals(1,NexaStore.reminders(src).size());
        save(d,false,d.title);
        assertNull(DocumentReminderController.active(src,d));
        assertEquals(Arrays.asList(first.id,replacement.id),cancelled);
        assertEquals(1,NexaStore.documents(src).size());
    }

    @Test public void preservesInactiveAndOtherSources(){
        NexaStore.DocumentItem d=doc();
        NexaStore.Reminder paused=new NexaStore.Reminder();
        paused.sourceKey=DocumentReminderController.key(d);paused.active=false;
        NexaStore.Reminder unrelated=new NexaStore.Reminder();unrelated.sourceKey="bill:fixture";
        NexaStore.addReminder(src,paused);NexaStore.addReminder(src,unrelated);
        save(d,false,d.title);
        assertEquals(2,NexaStore.reminders(src).size());assertTrue(cancelled.isEmpty());
        DocumentReminderController.delete(src,d,r->cancelled.add(r.id));
        assertEquals(Arrays.asList(paused.id),cancelled);
        assertEquals(0,NexaStore.documents(src).size());
        assertEquals(unrelated.id,NexaStore.reminders(src).get(0).id);
    }

    @Test public void refusesPastAndInvalidBeforeTouchingRows(){
        NexaStore.DocumentItem d=doc();
        d.expiryDate=NOW;
        try{save(d,true,d.title);fail("past");}catch(IllegalArgumentException expected){}
        d.expiryDate=NOW+DocumentExpiryPolicy.DAY_MS;d.alertRules="1440";
        try{save(d,true,d.title);fail("past offset");}catch(IllegalArgumentException expected){}
        d.alertRules="0,bad";
        try{save(d,true,d.title);fail("invalid rule");}catch(IllegalArgumentException expected){}
        assertTrue(NexaStore.reminders(src).isEmpty());assertTrue(installed.isEmpty());
    }

    @Test public void linkedStateRoundTripsEncryptedBackup()throws Exception{
        NexaStore.DocumentItem d=doc();save(d,true,d.title);
        String backup=PortableBackupUtil.exportEncrypted(src,"synthetic-doc-backup");
        assertTrue(PortableBackupUtil.restore(dst,backup,"synthetic-doc-backup",false));
        NexaStore.DocumentItem restored=NexaStore.documents(dst).get(0);
        assertEquals(d.id,restored.id);assertEquals(d.number,restored.number);
        NexaStore.Reminder linked=DocumentReminderController.active(dst,restored);
        assertNotNull(linked);assertEquals("",linked.note);
        assertEquals(DocumentReminderController.active(src,d).id,linked.id);
    }
}
