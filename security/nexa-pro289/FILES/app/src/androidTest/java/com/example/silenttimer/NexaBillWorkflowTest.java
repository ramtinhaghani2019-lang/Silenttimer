package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual regression app with disposable synthetic bills, no real payments or user device data. */
public class NexaBillWorkflowTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"bills","reminders","history"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
    }
    private NexaStore.BillItem seed(String id,String title,boolean paid,String cycle){
        NexaStore.BillItem x=new NexaStore.BillItem();x.id=id;x.title=title;x.paid=paid;x.amount=300001L;x.dueDate=System.currentTimeMillis()-120000L;x.recurrence=cycle;
        NexaStore.saveBills(c,Collections.singletonList(x));return x;
    }
    private Activity launch(Intent i){
        Activity a=inst.startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));pages.add(a);inst.waitForIdleSync();return a;
    }
    private Activity follow(Activity from,String desc,boolean exact){
        Instrumentation.ActivityMonitor m=inst.addMonitor(BillsActivity.class.getName(),null,false);
        try{
            inst.runOnMainSync(()->{
                View row=findView(from.findViewById(android.R.id.content),desc,exact);assertNotNull(desc,row);assertTrue(row.performClick());
            });
            Activity b=inst.waitForMonitorWithTimeout(m,6000);assertNotNull(b);pages.add(b);inst.waitForIdleSync();return b;
        }finally{inst.removeMonitor(m);}
    }
    private static View findView(View v,String value,boolean exact){
        CharSequence d=v.getContentDescription();if(d!=null&&(exact?value.contentEquals(d):d.toString().contains(value)))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int k=0;k<g.getChildCount();k++){View x=findView(g.getChildAt(k),value,exact);if(x!=null)return x;}}
        return null;
    }
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value,boolean desc){
        if(root==null)return null;CharSequence s=desc?root.getContentDescription():root.getText();
        if(s!=null&&value.contentEquals(s))return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo x=find(root.getChild(i),value,desc);if(x!=null)return x;}
        return null;
    }
    private AccessibilityNodeInfo waitNode(String text,boolean desc){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=find(inst.getUiAutomation().getRootInActiveWindow(),text,desc);if(n!=null)return n;
            SystemClock.sleep(120);
        }
        throw new AssertionError("Expected visible dialog control: "+text);
    }
    private void click(String text,boolean desc){
        AccessibilityNodeInfo n=waitNode(text,desc);while(n!=null&&!n.isClickable())n=n.getParent();
        assertNotNull(text,n);assertTrue(text,n.performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();
    }
    private void click(String text){click(text,false);}
    private void unchanged(String raw){
        assertEquals(raw,prefs.getString("bills",""));assertEquals("[]",prefs.getString("reminders",""));assertEquals("[]",prefs.getString("history",""));
    }
    @Test public void actualTodayOpensPendingBillMenuAndDoesNotPay(){
        seed("bill289_today","سررسید امروز نمونه 289",false,"none");
        String raw=prefs.getString("bills","");
        Activity a=launch(new Intent(c,TodayActivity.class));
        Activity b=follow(a,"، سررسید امروز نمونه 289، ",false);
        // The extra is consumed only after lookup; actual dialog proves the exact selected record.
        waitNode("سررسید امروز نمونه 289",false);waitNode("پرداخت شد",false);unchanged(raw);
        inst.runOnMainSync(b::finish);inst.waitForIdleSync();unchanged(raw);
    }
    @Test public void actualTimelineOpensExactBillMenuAndDoesNotPay(){
        seed("bill289_time","سررسید خط زمانی نمونه 289",false,"none");
        String raw=prefs.getString("bills","");
        Activity a=launch(new Intent(c,TimelineActivity.class));
        inst.runOnMainSync(()->{View v=a.findViewById(android.R.id.content).findViewWithTag("timeline_kind_bill");assertNotNull(v);assertTrue(v.performClick());});
        Activity b=follow(a,"باز کردن سررسید خط زمانی نمونه 289",true);
        waitNode("سررسید خط زمانی نمونه 289",false);waitNode("پرداخت شد",false);unchanged(raw);
        inst.runOnMainSync(b::finish);inst.waitForIdleSync();unchanged(raw);
    }
    @Test public void staleConfirmationDoesNotAdvanceOrWritePayment(){
        NexaStore.BillItem due=seed("bill289_stale","قسط نمونه تغییر یافته 289",false,"monthly");
        launch(new Intent(c,BillsActivity.class).putExtra(BillsActivity.EXTRA_FOCUS_BILL_ID,due.id));
        click("پرداخت شد");waitNode("تأیید پرداخت این نوبت",false);
        NexaStore.BillItem changed=NexaStore.bills(c).get(0);changed.dueDate+=86400000L;NexaStore.updateBill(c,changed);
        String raw=prefs.getString("bills","");
        click("تأیید پرداخت");waitNode("＋ ثبت پرداخت یا سررسید جدید",false);
        unchanged(raw);assertFalse(NexaStore.bills(c).get(0).paid);
    }
    @Test public void paidBillEditCannotRecreateLinkedReminder(){
        NexaStore.BillItem paid=seed("bill289_paid","پرداخت‌شده نمونه 289",true,"none");
        // Seed an obsolete linked reminder without scheduling it, only in the regression package.
        NexaStore.Reminder r=new NexaStore.Reminder();r.id="bill289_paid_stale_reminder";r.sourceKey="bill:"+paid.id;r.title="یادآور قدیمی نمونه";r.whenMillis=System.currentTimeMillis()+3600000L;r.active=false;
        NexaStore.saveReminders(c,Collections.singletonList(r));
        Activity a=launch(new Intent(c,BillsActivity.class));
        inst.runOnMainSync(()->{
            View root=a.findViewById(android.R.id.content);
            for(int i=0;i<5;i++)assertNotNull(root.findViewWithTag("nexa_bill_filter_"+i));
            View v=root.findViewWithTag("nexa_bill_filter_4");assertTrue(v.performClick());assertTrue(v.isSelected());
        });
        click("سررسید پرداخت‌شده نمونه 289، باز کردن عملیات",true);click("ویرایش");waitNode("ویرایش سررسید",false);
        click("ذخیره");waitNode("＋ ثبت پرداخت یا سررسید جدید",false);
        List<NexaStore.BillItem> rows=NexaStore.bills(c);assertEquals(1,rows.size());assertTrue(rows.get(0).paid);
        assertEquals(paid.amount,rows.get(0).amount);assertEquals(paid.dueDate,rows.get(0).dueDate);
        for(NexaStore.Reminder rem:NexaStore.reminders(c))assertFalse(("bill:"+paid.id).equals(rem.sourceKey));
    }
    @Test public void guardAndResponsiveChoices(){
        NexaStore.BillItem a=new NexaStore.BillItem();a.id="same";a.amount=1;a.dueDate=10;
        NexaStore.BillItem b=new NexaStore.BillItem();b.id="same";b.amount=1;b.dueDate=10;
        assertTrue(BillsActivity.samePendingPayment(a,b));
        b.dueDate=11;assertFalse(BillsActivity.samePendingPayment(a,b));b.dueDate=10;
        b.amount=2;assertFalse(BillsActivity.samePendingPayment(a,b));b.amount=1;
        b.bankCardId="new";assertFalse(BillsActivity.samePendingPayment(a,b));b.bankCardId="";
        b.paid=true;assertFalse(BillsActivity.samePendingPayment(a,b));assertFalse(BillsActivity.samePendingPayment(a,null));
        for(float width:new float[]{280,320,360,440}){
            assertEquals(width>=390?3:2,BillsActivity.billFilterColumns(width,1f));
            assertEquals(1,BillsActivity.billFilterColumns(width,1.6f));
        }
    }
}
