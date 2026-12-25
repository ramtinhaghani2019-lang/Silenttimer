package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.JSONObject;
import java.util.*;
import static org.junit.Assert.*;

public class FinanceReminderTest {
    private Context base,c;
    private String prefix;
    private static final long NOW=1800000000000L;
    private final List<String> installed=new ArrayList<>(),cancelled=new ArrayList<>();
    @Before public void setup()throws Exception{
        base=ApplicationProvider.getApplicationContext();prefix="finance_reminder_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        PersonalFinanceStore.update(c,b->{b.addName(true,"a","حساب");b.addName(false,"b","دسته");});
    }
    @After public void cleanup(){base.deleteSharedPreferences(prefix+"nexa_store");}
    private PersonalFinance.Entry entry(String id,long amount){return new PersonalFinance.Entry(id,"a","b",PersonalFinance.EXPENSE,amount,NOW,"private synthetic");}
    private void change(PersonalFinance.Entry e,boolean changed,Long due)throws Exception{FinanceReminderController.change(c,"transaction",e,changed,due,NOW,r->cancelled.add(r.id),r->installed.add(r.id));}
    @Test public void optionalPrivacyAndIdentity()throws Exception{
        change(entry("transaction",10),false,null);assertTrue(NexaStore.reminders(c).isEmpty());
        change(entry("transaction",10),true,NOW+3600000);
        NexaStore.Reminder first=FinanceReminderController.active(c,"transaction");assertEquals("یادآور مالی",first.title);assertEquals("",first.note);
        assertEquals(1,installed.size());
        change(entry("transaction",20),false,null);assertEquals(first.id,FinanceReminderController.active(c,"transaction").id);
        change(entry("transaction",30),true,NOW+3600000);assertEquals(first.id,FinanceReminderController.active(c,"transaction").id);
        assertEquals(1,installed.size());assertTrue(cancelled.isEmpty());
        change(entry("transaction",30),true,NOW+7200000);
        NexaStore.Reminder next=FinanceReminderController.active(c,"transaction");assertNotEquals(first.id,next.id);assertEquals(Arrays.asList(first.id),cancelled);
        change(entry("transaction",30),true,null);assertNull(FinanceReminderController.active(c,"transaction"));
        assertEquals(Arrays.asList(first.id,next.id),cancelled);assertEquals(30,PersonalFinanceStore.load(c).entries.get(0).rial);
    }
    @Test public void deletionAndRejectedPastAreAtomic()throws Exception{
        NexaStore.Reminder unrelated=new NexaStore.Reminder();unrelated.title="unrelated";NexaStore.addReminder(c,unrelated);
        change(entry("transaction",10),true,NOW+3600000);
        try{change(entry("transaction",20),true,NOW);fail("past");}catch(IllegalArgumentException expected){}
        assertEquals(10,PersonalFinanceStore.load(c).entries.get(0).rial);
        change(null,true,null);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());
        assertEquals(1,NexaStore.reminders(c).size());assertEquals(unrelated.id,NexaStore.reminders(c).get(0).id);
    }
    @Test public void legacyRestorePreservesLinkFullRestoreDropsOrphan()throws Exception{
        change(entry("transaction",10),true,NOW+3600000);
        NexaStore.Reminder r=FinanceReminderController.active(c,"transaction");
        String token=ReminderScheduler.occurrenceToken(r.id,"0",r.whenMillis);NexaStore.dismissToken(c,token);
        Map<String,?> snapshot=c.getSharedPreferences("nexa_store",0).getAll();JSONObject legacy=new JSONObject();legacy.put("reminders","[]");
        Map<String,Object> restored=NexaStore.decodePortable(0,legacy,snapshot);
        assertEquals(snapshot.get(PersonalFinanceStore.KEY),restored.get(PersonalFinanceStore.KEY));
        assertTrue(((Set<?>)restored.get("dismissed_tokens")).contains(token));
        assertTrue(((String)restored.get("reminders")).contains(r.id));
        JSONObject full=new JSONObject();full.put("reminders",snapshot.get("reminders"));full.put(PersonalFinanceStore.KEY,PersonalFinanceStore.empty());
        assertEquals("[]",NexaStore.decodePortable(0,full,snapshot).get("reminders"));
    }
}
