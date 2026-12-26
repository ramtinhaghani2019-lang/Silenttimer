package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Purpose-built synthetic schema-2 records; no personal backup values are used. */
public class LegacyOccasionRecoveryTest {
    private Context base,c;private String prefix;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="legacy_occasion_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+name);
    }
    private NexaStore.Reminder reminder(String id,String category,String title,boolean done){
        NexaStore.Reminder r=new NexaStore.Reminder();r.id=id;r.category=category;r.title=title;r.whenMillis=1800000000000L;r.done=done;r.active=!done;r.recurrence="none";return r;
    }
    private String payload(boolean emptyAnnual)throws Exception{
        JSONObject root=new JSONObject(),n=new JSONObject(),silent=new JSONObject();
        JSONArray reminders=new JSONArray();
        reminders.put(reminder("legacy-a","تولد","نمونه ساختگی الف",false).json());
        reminders.put(reminder("legacy-b","قرار","سالگرد نمونه ساختگی ب",true).json());
        reminders.put(reminder("ordinary","قرار","نمونه عادی",false).json());
        n.put("reminders",reminders.toString());n.put("ledger_entries","[{},{}]");n.put("ledger_parties","[{}]");
        n.put("medicine_dose_logs","[{},{},{}]");silent.put("allowed_contacts_json","[{}]");
        root.put("schema",2);root.put("nexa",n);root.put("silent",silent);
        if(emptyAnnual)root.put("annual_occasions",new JSONObject());
        return root.toString();
    }
    @Test public void reviewedLegacyCountsAndOriginalRecordsPreserved()throws Exception{
        String raw=payload(true);String source=new JSONObject(raw).getJSONObject("nexa").getString("reminders");
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,raw,null,SecurityGate.token());
        assertTrue(plan.summary.contains("یادآورهای مرتبط با تولد و مناسبت (جدا از مناسبت سالانه): فایل 2، پس از بازیابی 2"));
        assertTrue(plan.summary.contains("مناسبت‌های سالانه: فعلی 0، فایل 0، پس از بازیابی 0"));
        assertTrue(plan.summary.contains("ثبت‌های دفتر حساب  •  فعلی 0، ورودی 2، پس از بازیابی 2"));
        assertTrue(plan.summary.contains("سابقه مصرف دارو  •  فعلی 0، ورودی 3، پس از بازیابی 3"));
        assertTrue(plan.summary.contains("مخاطبان مجاز: فعلی 0، فایل 1، پس از بازیابی 1"));
        assertFalse(plan.summary.contains("نمونه ساختگی"));assertTrue(NexaStore.reminders(c).isEmpty());
        assertTrue(plan.apply(c));assertEquals(source,c.getSharedPreferences("nexa_store",0).getString("reminders",""));
        assertEquals(2,LegacyOccasionView.select(NexaStore.reminders(c),"","all",0).size());
        assertTrue(OccasionStore.all(c).isEmpty());assertEquals("none",NexaStore.reminder(c,"legacy-a").recurrence);assertTrue(NexaStore.reminder(c,"legacy-b").done);
    }
    @Test public void explicitEmptyAnnualWarnsAndMissingAnnualPreserves()throws Exception{
        OccasionStore.Occasion existing=new OccasionStore.Occasion();existing.id="annual-existing";existing.title="نمونه مستقل";OccasionStore.save(c,existing);
        PilotTransfer empty=PilotTransfer.reviewGeneral(c,payload(true),null,SecurityGate.token());
        assertTrue(empty.summary.contains("مناسبت‌های سالانه فعلی جایگزین می‌شوند"));empty.discard();
        assertNotNull(OccasionStore.find(c,existing.id));
        PilotTransfer missing=PilotTransfer.reviewGeneral(c,payload(false),null,SecurityGate.token());
        assertTrue(missing.summary.contains("داده فعلی این بخش حفظ می‌شود"));assertTrue(missing.apply(c));
        assertNotNull(OccasionStore.find(c,existing.id));
    }
    @Test public void noAutomaticConversionOrDuplicateIdentitySelection(){
        List<NexaStore.Reminder> all=new ArrayList<>();
        NexaStore.Reminder a=reminder("same","تولد","نمونه الف",false),b=reminder("same","قرار","سالگرد نمونه ب",true),other=reminder("ordinary","قرار","نمونه دیگر",false);
        all.add(a);all.add(b);all.add(other);
        assertEquals(2,LegacyOccasionView.select(all,"","all",0).size());
        assertEquals(1,LegacyOccasionView.select(all,"نمونه الف","birthday",0).size());
        assertNull(LegacyOccasionView.unique(all,"same"));assertNull(LegacyOccasionView.unique(all,"ordinary"));
        assertEquals("none",a.recurrence);assertTrue(b.done);
    }
    @Test public void annualScreenShowsLegacyAndKeepsOriginalData()throws Exception{
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        SharedPreferences p=base.getSharedPreferences("nexa_store",0),annual=base.getSharedPreferences("nexa_annual_occasions",0);
        String prior=p.getString("reminders",null),oldAnnual=annual.getString("items",null);
        String raw=new JSONObject(payload(true)).getJSONObject("nexa").getString("reminders");Activity page=null,editor=null;
        try{
            assertTrue(p.edit().putString("reminders",raw).commit());
            assertTrue(annual.edit().putString("items","[]").commit());
            page=inst.startActivitySync(new Intent(base,AnnualOccasionsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity dest=page;
            inst.runOnMainSync(()->{View toggle=dest.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_toggle");assertNotNull(toggle);assertTrue(toggle.performClick());
                assertNotNull(dest.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_legacy-a"));
                assertNotNull(dest.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_legacy-b"));
                assertNull(dest.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_ordinary"));
            });
            Instrumentation.ActivityMonitor m=inst.addMonitor(ReminderEditActivity.class.getName(),null,false);
            try{
                inst.runOnMainSync(()->{View row=dest.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_legacy-a");View button=find(row,"باز کردن یادآور اصلی نمونه ساختگی الف");assertNotNull(button);assertTrue(button.performClick());});
                editor=inst.waitForMonitorWithTimeout(m,6000);assertNotNull(editor);inst.waitForIdleSync();
                assertEquals("legacy-a",editor.getIntent().getStringExtra("edit_id"));
            }finally{inst.removeMonitor(m);}
            assertEquals(raw,p.getString("reminders",""));assertEquals("[]",annual.getString("items",""));
        }finally{
            final Activity ed=editor,pg=page;inst.runOnMainSync(()->{if(ed!=null)ed.finish();if(pg!=null)pg.finish();});inst.waitForIdleSync();
            SharedPreferences.Editor pe=p.edit(),ae=annual.edit();if(prior==null)pe.remove("reminders");else pe.putString("reminders",prior);if(oldAnnual==null)ae.remove("items");else ae.putString("items",oldAnnual);
            assertTrue(pe.commit());assertTrue(ae.commit());
        }
    }
    private View find(View v,String desc){
        if(desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),desc);if(r!=null)return r;}}
        return null;
    }
}
