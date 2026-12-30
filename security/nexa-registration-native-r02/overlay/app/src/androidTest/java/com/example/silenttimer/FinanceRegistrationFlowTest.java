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

/** Actual regression application dialogs; disposable synthetic data only. */
public class FinanceRegistrationFlowTest {
    private Context c;
    private SharedPreferences prefs;
    private Instrumentation inst;
    private PersonalFinanceActivity page;
    private String previous;
    private boolean wasUnlocked;
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();
        prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        previous=prefs.getString(PersonalFinanceStore.KEY,null);
        wasUnlocked=SecurityGate.isUnlocked();SecurityGate.unlock();
        assertTrue(prefs.edit().putString(PersonalFinanceStore.KEY,PersonalFinanceStore.empty()).commit());
    }
    @After public void cleanup(){
        if(page!=null){inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();if(previous==null)ed.remove(PersonalFinanceStore.KEY);else ed.putString(PersonalFinanceStore.KEY,previous);assertTrue(ed.commit());}
        if(!wasUnlocked)SecurityGate.lock();
    }
    private void start(){
        page=(PersonalFinanceActivity)inst.startActivitySync(new Intent(c,PersonalFinanceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("quick_add",true));
        inst.waitForIdleSync();
    }
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value,boolean description){
        if(root==null)return null;
        CharSequence s=description?root.getContentDescription():root.getText();
        if(s!=null&&value.contentEquals(s))return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo n=find(root.getChild(i),value,description);if(n!=null)return n;}
        return null;
    }
    private AccessibilityNodeInfo waitNode(String text,boolean desc){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=find(inst.getUiAutomation().getRootInActiveWindow(),text,desc);
            if(n!=null)return n;
            SystemClock.sleep(120);
        }
        RegistrationWindowDiagnostic.report(inst,page,text,desc);
        throw new AssertionError("Expected visible dialog control: "+text);
    }
    private void waitHost(String text,boolean desc){
        try{waitNode(text,desc);}
        catch(AssertionError original){if(!RegistrationSecureHostFixture.visible(inst,page,text,desc))throw original;}
    }
    private void click(String text){
        AccessibilityNodeInfo n=waitNode(text,false);
        assertTrue(text,n.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        inst.waitForIdleSync();
    }
    private void type(String description,String value){
        AccessibilityNodeInfo n=waitNode(description,true);
        Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue(description,n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args));
        inst.waitForIdleSync();
    }
    private void counts(int accounts,int categories,int entries)throws Exception{
        PersonalFinance.Book b=PersonalFinanceStore.load(c);
        assertEquals(accounts,b.accounts.size());assertEquals(categories,b.categories.size());assertEquals(entries,b.entries.size());
    }
    @Test public void setupCancellationDoesNotCreateDefinitions()throws Exception{
        start();waitNode("آماده‌سازی اولین ثبت",false);
        type("نام اولین حساب","کارت آزمایشی");
        type("نام اولین دسته","خرید آزمایشی");
        click("انصراف");waitHost("درآمد و هزینه",false);counts(0,0,0);
        assertEquals(PersonalFinanceStore.empty(),prefs.getString(PersonalFinanceStore.KEY,""));
    }
    @Test public void invalidSecondNameDoesNotPartiallyWriteThenContinues()throws Exception{
        start();waitNode("آماده‌سازی اولین ثبت",false);
        type("نام اولین حساب","کارت آزمایشی");
        click("ساخت و ادامه");waitNode("آماده‌سازی اولین ثبت",false);counts(0,0,0);
        type("نام اولین دسته","خرید آزمایشی");
        click("ساخت و ادامه");waitNode("ثبت تراکنش",false);counts(1,1,0);
        PersonalFinance.Book b=PersonalFinanceStore.load(c);
        assertEquals("کارت آزمایشی",b.accounts.get(0).name);assertEquals("خرید آزمایشی",b.categories.get(0).name);
        click("انصراف");waitHost("درآمد و هزینه",false);counts(1,1,0);
    }
    @Test public void existingAccountAndBudgetArePreserved()throws Exception{
        String m=PersonalFinance.month(System.currentTimeMillis());
        PersonalFinanceStore.update(c,b->{b.addName(true,"existing_account","حساب موجود");b.setBudget(m,300001L);});
        start();waitNode("آماده‌سازی اولین ثبت",false);
        type("نام اولین دسته","دسته آزمایشی");
        click("ساخت و ادامه");waitNode("ثبت تراکنش",false);counts(1,1,0);
        PersonalFinance.Book b=PersonalFinanceStore.load(c);
        assertEquals("existing_account",b.accounts.get(0).id);assertEquals(300001L,b.budget(m));
        click("انصراف");counts(1,1,0);
    }
    @Test public void preparedBookBypassesSetupAndKeepsExistingEntry()throws Exception{
        long now=System.currentTimeMillis();
        PersonalFinanceStore.update(c,b->{b.addName(true,"a","حساب نمونه");b.addName(false,"c","دسته نمونه");b.put(new PersonalFinance.Entry("e","a","c",PersonalFinance.EXPENSE,300001L,now,"ثبت نمونه"));});
        String before=prefs.getString(PersonalFinanceStore.KEY,"");
        start();waitNode("ثبت تراکنش",false);counts(1,1,1);
        click("انصراف");waitHost("درآمد و هزینه",false);
        assertEquals(before,prefs.getString(PersonalFinanceStore.KEY,""));
    }
}
