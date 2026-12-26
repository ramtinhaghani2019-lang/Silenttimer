package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual exact medicine navigation with stable synthetic medication schedules with disposable synthetic data only. */
public class NexaMedicineRouteTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"medicines","medicine_dose_logs","reminders","history"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());SecurityGate.unlock();
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
        SecurityGate.lock();
    }
    private Activity launch(Intent i){
        Activity a=inst.startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));pages.add(a);inst.waitForIdleSync();return a;
    }
    private View findView(View v,String value,boolean exact){
        CharSequence d=v.getContentDescription();if(d!=null&&(exact?value.contentEquals(d):d.toString().contains(value)))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int k=0;k<g.getChildCount();k++){View x=findView(g.getChildAt(k),value,exact);if(x!=null)return x;}}
        return null;
    }
    private View root(Activity a){return a.findViewById(android.R.id.content);}
    private Activity follow(Activity from,Class<?> target,String desc,boolean exact){
        Instrumentation.ActivityMonitor m=inst.addMonitor(target.getName(),null,false);
        try{
            inst.runOnMainSync(()->{View row=findView(root(from),desc,exact);assertNotNull(desc,row);assertTrue(row.performClick());});
            Activity b=inst.waitForMonitorWithTimeout(m,6000);assertNotNull(b);pages.add(b);inst.waitForIdleSync();return b;
        }finally{inst.removeMonitor(m);}
    }
    private void waitSelected(Activity a,String tag){
        boolean ready=false;long deadline=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<deadline){
            boolean[] match={false};inst.runOnMainSync(()->{View v=root(a).findViewWithTag(tag);match[0]=v!=null&&v.isAttachedToWindow()&&v.isSelected();});
            if(match[0]){ready=true;break;}SystemClock.sleep(120);
        }
        assertTrue("Selected row "+tag,ready);
    }
    private NexaStore.Medicine medicine(String id,String title,boolean active){
        Calendar cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        NexaStore.Medicine m=new NexaStore.Medicine();m.id=id;m.name=title;m.dose="نمونه ساختگی";m.active=active;m.intervalHours=8;
        m.nextDoseMillis=cal.getTimeInMillis();m.firstDoseMillis=m.nextDoseMillis-8L*3600000L;return m;
    }
    private Map<String,String> snapshot(){Map<String,String> m=new LinkedHashMap<>();for(String k:prior.keySet())m.put(k,prefs.getString(k,null));return m;}
    private void select(Activity a,String tag){inst.runOnMainSync(()->{View v=root(a).findViewWithTag(tag);assertNotNull(v);assertTrue(v.performClick());});}
    private void seed(){NexaStore.addMedicine(c,medicine("med296","داروی نمونه مسیر 296",true));NexaStore.addMedicine(c,medicine("other296","داروی دیگر 296",false));}
    private void check(Activity dest){
        waitSelected(dest,"nexa_medicine_row_med296");
        inst.runOnMainSync(()->{
            assertFalse(root(dest).findViewWithTag("nexa_medicine_row_other296").isSelected());
            assertNotNull(findView(root(dest),"داروی نمونه مسیر 296، بستن جزئیات",true));
            for(int i=0;i<4;i++)assertNotNull(root(dest).findViewWithTag("nexa_medicine_filter_"+i));
        });
    }
    @Test public void todayExactMedicineIsSelectedNoDoseLogChange(){
        seed();Map<String,String> raw=snapshot();Activity dest=follow(launch(new Intent(c,TodayActivity.class)),MedicineActivity.class,"، داروی نمونه مسیر 296، ",false);
        check(dest);assertEquals(raw,snapshot());
    }
    @Test public void timelineExactMedicineIsSelectedNoDoseLogChange(){
        seed();Map<String,String> raw=snapshot();Activity a=launch(new Intent(c,TimelineActivity.class));
        select(a,"timeline_kind_medicine");Activity dest=follow(a,MedicineActivity.class,"باز کردن داروی نمونه مسیر 296",true);
        check(dest);assertEquals(raw,snapshot());
    }
    @Test public void globalSearchExactMedicineAndDuplicateSafety(){
        seed();Map<String,String> raw=snapshot();Activity a=launch(new Intent(c,SearchActivity.class));
        inst.runOnMainSync(()->{EditText f=(EditText)findView(root(a),"عبارت جست‌وجو در همه بخش‌های نکسا",true);assertNotNull(f);f.setText("داروی نمونه مسیر 296");
            View go=findView(root(a),"اجرای جست‌وجو در همه بخش‌های نکسا",true);assertNotNull(go);assertTrue(go.performClick());});
        Activity dest=follow(a,MedicineActivity.class,"داروی نمونه مسیر 296",false);check(dest);assertEquals(raw,snapshot());
        inst.runOnMainSync(()->{dest.finish();a.finish();});inst.waitForIdleSync();
        NexaStore.addMedicine(c,medicine("med296","نمونه تکراری 296",false));raw=snapshot();
        Activity duplicate=launch(new Intent(c,MedicineActivity.class).putExtra(MedicineActivity.EXTRA_FOCUS_MEDICINE_ID,"med296"));
        inst.runOnMainSync(()->assertFalse(root(duplicate).findViewWithTag("nexa_medicine_row_med296").isSelected()));assertEquals(raw,snapshot());
    }
}
