package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.ContentValues;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.platform.app.InstrumentationRegistry;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import java.util.UUID;
import static org.junit.Assert.*;

/** Synthetic legacy ledger only; no real records, money movement or settings changes. */
public class LedgerRecoveryPlanTest {
    private Context base,c;private String prefix;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="ledger_recovery_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){SecurityGate.lock();base.deleteSharedPreferences(prefix+"nexa_store");}
    private JSONObject party(String id,String name,String phone,String note)throws Exception{
        NexaStore.LedgerParty p=new NexaStore.LedgerParty();p.id=id;p.name=name;p.phone=phone;p.note=note;return p.json();
    }
    private JSONObject entry(String id,String party,long amount,String kind,long date,String note)throws Exception{
        NexaStore.LedgerEntry e=new NexaStore.LedgerEntry();e.id=id;e.partyId=party;e.amount=amount;e.kind=kind;e.dateMillis=date;e.note=note;e.dueMillis=1810000000000L;e.dueRecurrence="none";return e.json();
    }
    private String rows(JSONObject... a)throws Exception{JSONArray r=new JSONArray();for(JSONObject o:a)r.put(o);return r.toString();}
    @Test public void reviewedAddPreservesOldEntriesPartyIdentityAndSignedAmounts()throws Exception{
        SharedPreferences store=c.getSharedPreferences("nexa_store",0);
        JSONObject a=party("a","شخص نمونه الف","00001","یادداشت مقصد");
        JSONObject old=entry("old","a",300001L,"DEBT",1800000000000L,"نمونه قدیم");
        String beforeP=rows(a),beforeE=rows(old),reminders="[]",finance=PersonalFinanceStore.empty();
        store.edit().putString("ledger_parties",beforeP).putString("ledger_entries",beforeE)
            .putString("reminders",reminders).putString(PersonalFinanceStore.KEY,finance).commit();
        JSONObject fresh=entry("fresh","a",400002L,"CREDIT",1800000000001L,"نمونه تازه"),
            bEntry=entry("bentry","b",500003L,"PAYMENT",1800000000002L,"نمونه ب");
        String srcP=rows(party("a","شخص نمونه الف","00001","شرح فایل"),party("b","شخص نمونه ب","00002",""),
            party("dup-person","شخص نمونه الف","00003",""));
        String srcE=rows(old,fresh,bEntry,entry("old","a",17L,"RECEIPT",1800000000009L,"اختلاف"),entry("possible-duplicate","a",300001L,"DEBT",1800000000000L,"نمونه قدیم"),
            entry("orphan","absent",222L,"CREDIT",1800000000003L,"فاقد طرف حساب"),entry("ambiguous","dup-person",33L,"DEBT",1800000000004L,"نمونه"));
        LedgerRecoveryPlan plan=LedgerRecoveryPlan.prepare(srcP,srcE,beforeP,beforeE,SecurityGate.token(),true);
        assertEquals(1,plan.partyCount());assertEquals(2,plan.entryCount());
        assertEquals(beforeP,store.getString("ledger_parties",""));assertEquals(beforeE,store.getString("ledger_entries",""));
        assertEquals(3,plan.apply(c));assertEquals(-1,plan.apply(c));
        JSONArray parties=new JSONArray(store.getString("ledger_parties","")),entries=new JSONArray(store.getString("ledger_entries",""));
        assertEquals(2,parties.length());assertEquals(3,entries.length());
        assertEquals(a.toString(),parties.getJSONObject(0).toString());assertEquals(old.toString(),entries.getJSONObject(0).toString());
        assertEquals(fresh.toString(),entries.getJSONObject(1).toString());assertEquals(bEntry.toString(),entries.getJSONObject(2).toString());
        assertEquals(100001L,NexaStore.ledgerBalance(c,"a"));assertEquals(500003L,NexaStore.ledgerBalance(c,"b"));
        assertEquals(reminders,store.getString("reminders",""));assertEquals(finance,store.getString(PersonalFinanceStore.KEY,""));
        LedgerRecoveryPlan again=LedgerRecoveryPlan.prepare(srcP,srcE,store.getString("ledger_parties",""),store.getString("ledger_entries",""),SecurityGate.token(),true);
        assertEquals(0,again.partyCount()+again.entryCount());again.discard();
    }
    @Test public void staleAndExpiredSessionAreReadOnly()throws Exception{
        SharedPreferences p=c.getSharedPreferences("nexa_store",0);
        String sp=rows(party("a","شخص نمونه","00001","")),se=rows(entry("e","a",15L,"DEBT",1800000000000L,""));
        LedgerRecoveryPlan stale=LedgerRecoveryPlan.prepare(sp,se,null,null,SecurityGate.token(),true);
        p.edit().putString("ledger_parties","[]").commit();assertEquals(-1,stale.apply(c));assertFalse(p.contains("ledger_entries"));
        LedgerRecoveryPlan expired=LedgerRecoveryPlan.prepare(sp,se,"[]",null,SecurityGate.token(),true);
        SecurityGate.lock();SecurityGate.unlock();assertEquals(-1,expired.apply(c));assertFalse(p.contains("ledger_entries"));
    }
    @Test public void unsafeAmountOrUnverifiedPartyCannotBeAdded()throws Exception{
        SharedPreferences p=c.getSharedPreferences("nexa_store",0);
        String bp=rows(party("a","نمونه الف","00001","")),be=rows(entry("max","a",Long.MAX_VALUE,"CREDIT",1800000000000L,""));
        p.edit().putString("ledger_parties",bp).putString("ledger_entries",be).commit();
        String sp=rows(party("a","نمونه الف","00001",""));
        String se=rows(entry("too-much","a",1L,"CREDIT",1800000000001L,""));
        LedgerRecoveryPlan overflow=LedgerRecoveryPlan.prepare(sp,se,bp,be,SecurityGate.token(),false);
        assertEquals(0,overflow.partyCount()+overflow.entryCount());assertEquals(-1,overflow.apply(c));assertEquals(be,p.getString("ledger_entries",""));
        LedgerRecoveryPlan mismatch=LedgerRecoveryPlan.prepare(rows(party("a","شخص دیگر","00009","")),se,bp,be,SecurityGate.token(),false);
        assertEquals(0,mismatch.partyCount()+mismatch.entryCount());
    }
    @Test public void actualPickerAddsLegacyLedgerOnlyAfterSecondConfirmation()throws Exception{
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences store=base.getSharedPreferences("nexa_store",0);
        String[] keys={"ledger_parties","ledger_entries","reminders",PersonalFinanceStore.KEY,"pin","pin_secure"};
        String[] prior=new String[keys.length];for(int i=0;i<keys.length;i++)prior[i]=store.getString(keys[i],null);
        Uri uri=null;Activity page=null;Instrumentation.ActivityMonitor monitor=null;
        JSONObject existingParty=party("ui-party","شخص نمونه دفتر","00009","");
        JSONObject existingEntry=entry("ui-existing","ui-party",300001L,"DEBT",1800000000000L,"");
        JSONObject freshEntry=entry("ui-fresh","ui-party",400002L,"CREDIT",1800000000001L,"");
        String beforeP=rows(existingParty),beforeE=rows(existingEntry),reminders="[]",finance=PersonalFinanceStore.empty();
        try{
            assertTrue(store.edit().putString("ledger_parties",beforeP).putString("ledger_entries",beforeE)
                .putString("reminders",reminders).putString(PersonalFinanceStore.KEY,finance).commit());
            assertTrue(NexaStore.setPin(base,"2468"));SecurityGate.unlock();
            JSONObject root=new JSONObject(),n=new JSONObject();root.put("schema",2);root.put("nexa",n);root.put("silent",new JSONObject());
            n.put("ledger_parties",beforeP);n.put("ledger_entries",rows(existingEntry,freshEntry));
            ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,"nexa-ledger-synthetic-"+UUID.randomUUID()+".json");
            values.put(MediaStore.Downloads.MIME_TYPE,"application/json");
            uri=base.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);assertNotNull(uri);
            try(java.io.OutputStream out=base.getContentResolver().openOutputStream(uri)){assertNotNull(out);out.write(root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            IntentFilter filter=new IntentFilter(Intent.ACTION_OPEN_DOCUMENT);filter.addCategory(Intent.CATEGORY_OPENABLE);filter.addDataType("*/*");
            monitor=inst.addMonitor(filter,new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)),true);
            page=inst.startActivitySync(new Intent(base,SettingsActivity.class).putExtra(BackupSchedule.OPEN,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity activity=page;
            inst.runOnMainSync(()->{View button=find(activity.findViewById(android.R.id.content),"مقایسه پشتیبان عمومی با اطلاعات فعلی");assertNotNull(button);assertTrue(button.performClick());});
            clickDialog(inst,activity,AlertDialog.BUTTON_POSITIVE,"بررسی");
            clickDialog(inst,activity,AlertDialog.BUTTON_NEGATIVE,"افزودن دفتر حساب");
            assertEquals(beforeP,store.getString("ledger_parties",""));assertEquals(beforeE,store.getString("ledger_entries",""));
            clickDialog(inst,activity,AlertDialog.BUTTON_POSITIVE,"افزودن بدون جایگزینی");
            assertEquals(beforeP,store.getString("ledger_parties",""));
            JSONArray after=new JSONArray(store.getString("ledger_entries",""));
            assertEquals(2,after.length());assertEquals(existingEntry.toString(),after.getJSONObject(0).toString());assertEquals(freshEntry.toString(),after.getJSONObject(1).toString());
            assertEquals(100001L,NexaStore.ledgerBalance(base,"ui-party"));assertEquals(reminders,store.getString("reminders",""));assertEquals(finance,store.getString(PersonalFinanceStore.KEY,""));
        }finally{
            if(monitor!=null)inst.removeMonitor(monitor);final Activity done=page;if(done!=null)inst.runOnMainSync(done::finish);inst.waitForIdleSync();
            if(uri!=null)base.getContentResolver().delete(uri,null,null);
            SharedPreferences.Editor restore=store.edit();for(int i=0;i<keys.length;i++){if(prior[i]==null)restore.remove(keys[i]);else restore.putString(keys[i],prior[i]);}assertTrue(restore.commit());
        }
    }
    private void clickDialog(Instrumentation inst,Activity a,int which,String expected)throws Exception{
        java.lang.reflect.Field field=SettingsActivity.class.getDeclaredField("transferDialog");field.setAccessible(true);
        long end=SystemClock.elapsedRealtime()+12000;
        while(SystemClock.elapsedRealtime()<end){
            boolean[] clicked={false};
            inst.runOnMainSync(()->{
                try{
                    AlertDialog d=(AlertDialog)field.get(a);
                    if(d!=null&&d.isShowing()&&d.getButton(which)!=null&&expected.contentEquals(d.getButton(which).getText())){
                        assertTrue(d.getButton(which).performClick());clicked[0]=true;
                    }
                }catch(IllegalAccessException e){throw new AssertionError(e);}
            });
            if(clicked[0]){inst.waitForIdleSync();return;}SystemClock.sleep(120);
        }
        fail("Did not see expected dialog button "+expected);
    }
    private View find(View v,String desc){
        if(v.getContentDescription()!=null&&desc.contentEquals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),desc);if(r!=null)return r;}}
        return null;
    }
}
