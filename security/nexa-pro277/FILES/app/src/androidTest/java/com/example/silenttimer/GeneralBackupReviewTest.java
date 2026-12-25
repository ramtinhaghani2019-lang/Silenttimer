package com.example.silenttimer;

import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

/** Real encrypted and legacy encoded fixtures; no platform scheduling or external files. */
public class GeneralBackupReviewTest {
    private Context base,c;
    private String prefix;
    private static final String PASS="synthetic-review-password";
    @Before public void setup()throws Exception{
        base=ApplicationProvider.getApplicationContext();prefix="general_review_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        PersonalFinanceStore.update(c,b->{b.addName(true,"a","hidden-account");b.addName(false,"b","hidden-category");b.put(new PersonalFinance.Entry("e","a","b",PersonalFinance.EXPENSE,12934567L,1000,"hidden-note"));});
        NexaStore.Reminder r=new NexaStore.Reminder();r.sourceKey=FinanceReminderPolicy.key("e");r.title="private synthetic link";r.whenMillis=System.currentTimeMillis()+3600000;
        NexaStore.addReminder(c,r);SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+name);
    }
    private JSONObject legacy()throws Exception{
        JSONObject root=new JSONObject();JSONObject nexa=new JSONObject();nexa.put("reminders","[]");nexa.put("account_name","synthetic");
        root.put("nexa",nexa);root.put("silent",new JSONObject());return root;
    }
    @Test public void oldUnencryptedReviewPreservesFinanceAndRequiresFreshState()throws Exception{
        String raw=legacy().toString();
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,raw,null,SecurityGate.token());
        assertTrue(plan.summary.contains("بدون رمز"));assertTrue(plan.summary.contains("در مقصد حفظ می‌شود"));
        assertTrue(plan.summary.contains("1 یادآور وابسته"));assertFalse(plan.summary.contains("hidden"));assertFalse(plan.summary.contains("12934567"));
        assertEquals(1,PersonalFinanceStore.load(c).entries.size());assertEquals(1,NexaStore.reminders(c).size());
        c.getSharedPreferences("nexa_store",0).edit().putString("account_name","changed").commit();
        assertFalse(plan.apply(c));assertEquals(1,NexaStore.reminders(c).size());
        PilotTransfer fresh=PilotTransfer.reviewGeneral(c,raw,null,SecurityGate.token());
        assertTrue(fresh.apply(c));assertEquals(1,PersonalFinanceStore.load(c).entries.size());assertEquals(1,NexaStore.reminders(c).size());
        assertFalse(fresh.apply(c));
    }
    @Test public void explicitEmptyWarnsAndReportsOrphanBeforeApplying()throws Exception{
        JSONObject root=legacy();root.put("schema",2);
        JSONObject n=root.getJSONObject("nexa");n.put(PersonalFinanceStore.KEY,PersonalFinanceStore.empty());
        NexaStore.Reminder orphan=NexaStore.reminders(c).get(0);JSONArray rows=new JSONArray();rows.put(orphan.json());n.put("reminders",rows.toString());
        String sealed=PortableBackupUtil.seal(root.toString(),PASS);
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,sealed,PASS,SecurityGate.token());
        assertTrue(plan.summary.contains("دفتر مالی ورودی خالی است"));assertTrue(plan.summary.contains("1 پیوند فاقد تراکنش")||plan.summary.contains("فاقد تراکنش در فایل که وارد نمی‌شوند: 1"));
        assertTrue(plan.healthSummary.contains("1 پیوند فاقد تراکنش"));
        assertEquals(1,PersonalFinanceStore.load(c).entries.size());assertEquals(1,NexaStore.reminders(c).size());
        plan.discard();assertFalse(plan.apply(c));assertEquals(1,PersonalFinanceStore.load(c).entries.size());
        PilotTransfer fresh=PilotTransfer.reviewGeneral(c,sealed,PASS,SecurityGate.token());assertTrue(fresh.apply(c));
        assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.reminders(c).isEmpty());
    }
    @Test public void encryptedHealthReadOnlyAndWrongPasswordRejected()throws Exception{
        JSONObject root=legacy();root.put("schema",1);String sealed=PortableBackupUtil.seal(root.toString(),PASS);
        String health=BackupHealth.check(c,BackupHealth.GENERAL,sealed,null,PASS,SecurityGate.token());
        assertTrue(health.contains("دفتر مالی در فایل نیست"));
        try{BackupHealth.check(c,BackupHealth.GENERAL,sealed,null,"incorrect-fixture",SecurityGate.token());fail();}catch(Exception expected){}
        assertEquals(1,PersonalFinanceStore.load(c).entries.size());assertEquals(1,NexaStore.reminders(c).size());
    }
}
