package com.example.silenttimer;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import static org.junit.Assert.*;

/** Actual regression app dialogs and disposable synthetic ledger records, no transaction save. */
public class NexaLedgerRegistrationTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;private LedgerActivity page;
    private String priorParties,priorEntries,priorReminders,priorHistory;
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        priorParties=prefs.getString("ledger_parties",null);priorEntries=prefs.getString("ledger_entries",null);
        priorReminders=prefs.getString("reminders",null);priorHistory=prefs.getString("history",null);
        assertTrue(prefs.edit().putString("ledger_parties","[]").putString("ledger_entries","[]").commit());
    }
    @After public void cleanup(){
        if(page!=null){inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
        if(prefs!=null){
            SharedPreferences.Editor ed=prefs.edit();
            if(priorParties==null)ed.remove("ledger_parties");else ed.putString("ledger_parties",priorParties);
            if(priorEntries==null)ed.remove("ledger_entries");else ed.putString("ledger_entries",priorEntries);
            assertTrue(ed.commit());
        }
    }
    private void start(boolean quick){
        Intent intent=quick?QuickAddActivity.intentFor(c,LedgerActivity.class,"ledger"):new Intent(c,LedgerActivity.class);
        if(quick){assertTrue(intent.getBooleanExtra(LedgerActivity.EXTRA_REGISTER_ENTRY,false));assertFalse(intent.hasExtra("quick_add"));}
        page=(LedgerActivity)inst.startActivitySync(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
    }
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value,boolean description){
        if(root==null)return null;CharSequence s=description?root.getContentDescription():root.getText();
        if(s!=null&&value.contentEquals(s))return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo n=find(root.getChild(i),value,description);if(n!=null)return n;}
        return null;
    }
    private AccessibilityNodeInfo waitNode(String text,boolean desc){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=find(inst.getUiAutomation().getRootInActiveWindow(),text,desc);
            if(n!=null)return n;SystemClock.sleep(120);
        }
        RegistrationWindowDiagnostic.report(inst,page,text,desc);
        throw new AssertionError("Expected visible dialog control: "+text);
    }
    private void waitHost(String text,boolean desc){
        try{waitNode(text,desc);}
        catch(AssertionError original){if(!RegistrationSecureHostFixture.visible(inst,page,text,desc))throw original;}
    }
    private void click(String text,boolean desc){
        // Wait for a current, visible actionable accessibility node, not an old layout snapshot.
        // Perform the user action once: false is still a failure, never retried as a second click.
        long end=SystemClock.elapsedRealtime()+6000;
        AccessibilityNodeInfo target=null;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=find(inst.getUiAutomation().getRootInActiveWindow(),text,desc);
            if(n!=null&&n.refresh()&&n.isVisibleToUser()&&n.isEnabled()){
                while(n!=null&&!n.isClickable())n=n.getParent();
                if(n!=null&&n.refresh()&&n.isVisibleToUser()&&n.isEnabled()
                    &&(n.getActions()&AccessibilityNodeInfo.ACTION_CLICK)!=0){target=n;break;}
            }
            SystemClock.sleep(80);
        }
        if(target==null)RegistrationWindowDiagnostic.report(inst,page,text,desc);
        if(target==null&&RegistrationSecureHostFixture.tap(inst,page,text,desc))return;
        if(target==null&&RegistrationPartyRowFixture.tap(inst,page,text,desc))return;
        assertNotNull("Expected current actionable dialog control: "+text,target);
        assertTrue(text,target.performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();
    }
    private void click(String text){click(text,false);}
    private void type(String description,String value){
        AccessibilityNodeInfo n=waitNode(description,true);Bundle args=new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue(description,n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args));inst.waitForIdleSync();
    }
    private void count(int parties,int entries){
        assertEquals(parties,NexaStore.ledgerParties(c).size());assertEquals(entries,NexaStore.ledgerEntries(c).size());
        assertEquals(priorReminders,prefs.getString("reminders",null));assertEquals(priorHistory,prefs.getString("history",null));
    }
    private void seed(){
        NexaStore.LedgerParty p=new NexaStore.LedgerParty();p.id="existing_288";p.name="طرف‌حساب نمونه 288";p.phone="00088";p.note="یادداشت نمونه محفوظ";
        NexaStore.upsertLedgerParty(c,p);
        NexaStore.LedgerEntry e=new NexaStore.LedgerEntry();e.id="entry_288";e.partyId=p.id;e.kind="DEBT";e.amount=300001L;e.note="نمونه";
        NexaStore.addLedgerEntry(c,e);
    }
    @Test public void emptyQuickRegistrationCancelIsReadOnly(){
        start(true);waitNode("طرف‌حساب تراکنش جدید",false);
        click("انصراف");waitHost("ثبت مستقیم تراکنش طرف‌حساب",true);count(0,0);
        assertEquals("[]",prefs.getString("ledger_parties",""));assertEquals("[]",prefs.getString("ledger_entries",""));
    }
    @Test public void existingPartySearchOpensExactDraftWithoutChanges(){
        seed();String parties=prefs.getString("ledger_parties",""),entries=prefs.getString("ledger_entries","");
        start(true);waitNode("طرف‌حساب تراکنش جدید",false);
        type("جستجوی طرف‌حساب برای ثبت","00088");waitNode("انتخاب از ۱ طرف‌حساب",false);
        click("طرف‌حساب نمونه 288 • 00088");waitNode("تراکنش جدید • طرف‌حساب نمونه 288",false);
        count(1,1);click("انصراف");waitHost("ثبت مستقیم تراکنش طرف‌حساب",true);
        assertEquals(parties,prefs.getString("ledger_parties",""));assertEquals(entries,prefs.getString("ledger_entries",""));
        assertEquals(-300001L,NexaStore.ledgerBalance(c,"existing_288"));
    }
    @Test public void filteringChangesResultPositionButOpensOnlyBoundPartyAndKeepsData(){
        seed();
        NexaStore.LedgerParty other=new NexaStore.LedgerParty();other.id="other_288";
        other.name="الف نمونه دیگر 288";other.phone="00099";NexaStore.upsertLedgerParty(c,other);
        String parties=prefs.getString("ledger_parties",""),entries=prefs.getString("ledger_entries","");
        start(true);waitNode("طرف‌حساب تراکنش جدید",false);
        waitNode("انتخاب از ۲ طرف‌حساب",false);
        type("جستجوی طرف‌حساب برای ثبت","00088");waitNode("انتخاب از ۱ طرف‌حساب",false);
        click("طرف‌حساب نمونه 288 • 00088");waitNode("تراکنش جدید • طرف‌حساب نمونه 288",false);
        count(2,1);click("انصراف");waitHost("ثبت مستقیم تراکنش طرف‌حساب",true);
        assertEquals(parties,prefs.getString("ledger_parties",""));assertEquals(entries,prefs.getString("ledger_entries",""));
        assertEquals(-300001L,NexaStore.ledgerBalance(c,"existing_288"));assertEquals(0L,NexaStore.ledgerBalance(c,"other_288"));
    }
    @Test public void explicitFirstPartyCreationContinuesAndDraftCancelDoesNotWriteTransaction(){
        start(false);click("ثبت مستقیم تراکنش طرف‌حساب",true);waitNode("طرف‌حساب تراکنش جدید",false);
        click("＋ ساخت طرف‌حساب جدید");waitNode("طرف‌حساب جدید",false);
        type("نام طرف‌حساب جدید","نام لغوشده 288");click("انصراف");count(0,0);
        click("ثبت مستقیم تراکنش طرف‌حساب",true);click("＋ ساخت طرف‌حساب جدید");
        type("نام طرف‌حساب جدید","طرف‌حساب تازه 288");click("ساخت و ادامه");
        waitNode("تراکنش جدید • طرف‌حساب تازه 288",false);count(1,0);
        assertEquals("طرف‌حساب تازه 288",NexaStore.ledgerParties(c).get(0).name);
        click("انصراف");count(1,0);
    }
    @Test public void guidedDuplicateNameDoesNotOverwriteExistingMetadata(){
        seed();String parties=prefs.getString("ledger_parties",""),entries=prefs.getString("ledger_entries","");
        start(true);click("＋ ساخت طرف‌حساب جدید");type("نام طرف‌حساب جدید","طرف‌حساب نمونه 288");
        click("ساخت و ادامه");waitNode("طرف‌حساب جدید",false);count(1,1);
        assertEquals(parties,prefs.getString("ledger_parties",""));assertEquals(entries,prefs.getString("ledger_entries",""));
        click("انصراف");waitHost("ثبت مستقیم تراکنش طرف‌حساب",true);count(1,1);
    }
}
