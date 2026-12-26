package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Spinner;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual read-only vehicle service routes with disposable synthetic data only. */
public class NexaVehicleRouteTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"vehicles","services","fuels","reminders","history"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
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
    private void seed(){
        for(String id:new String[]{"car292","other292"}){NexaStore.Vehicle v=new NexaStore.Vehicle();v.id=id;v.name=id;v.currentKm=10000;NexaStore.addVehicle(c,v);}
        service("service292","car292","سرویس نمونه 292",9000);
        service("otherService292","car292","سرویس دیگر 292",15000);
        service("third292","other292","سرویس وسیله دیگر 292",15000);
    }
    private void service(String id,String vehicle,String category,int nextKm){
        NexaStore.ServiceRecord r=new NexaStore.ServiceRecord();r.id=id;r.vehicleId=vehicle;r.category=category;r.km=8000;r.nextDueKm=nextKm;r.cost=300001L;r.nextDueDate=System.currentTimeMillis()-120000L;NexaStore.addService(c,r);
    }
    private Map<String,String> snapshot(){Map<String,String> result=new LinkedHashMap<>();for(String k:prior.keySet())result.put(k,prefs.getString(k,null));return result;}
    private void selected(Activity dest){waitSelected(dest,"nexa_service_row_service292");inst.runOnMainSync(()->{
        View row=root(dest).findViewWithTag("nexa_service_row_service292");assertTrue(row.isShown());
        assertFalse(root(dest).findViewWithTag("nexa_service_row_otherService292").isSelected());
        assertNull(root(dest).findViewWithTag("nexa_service_row_third292"));
    });}
    @Test public void todayExactServiceReadOnly(){seed();Map<String,String> before=snapshot();Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,VehicleActivity.class,"، سرویس نمونه 292، ",false);selected(dest);assertEquals(before,snapshot());}
    @Test public void timelineExactServiceReadOnly(){seed();Map<String,String> before=snapshot();Activity a=launch(new Intent(c,TimelineActivity.class));
        inst.runOnMainSync(()->{View v=root(a).findViewWithTag("timeline_kind_vehicle");assertNotNull(v);assertTrue(v.performClick());});
        Activity dest=follow(a,VehicleActivity.class,"باز کردن سرویس نمونه 292",true);selected(dest);assertEquals(before,snapshot());}
    @Test public void overdueMileageOpensExactRecord(){seed();Map<String,String> before=snapshot();Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,VehicleActivity.class,"باز کردن هشدار کیلومتری car292، سرویس نمونه 292",true);selected(dest);assertEquals(before,snapshot());}
    @Test public void duplicateOrMissingServiceFallsBackToGarage(){
        seed();service("service292","other292","نمونه تکراری 292",19000);Map<String,String> before=snapshot();Activity source=launch(new Intent(c,GarageActivity.class));
        for(String id:new String[]{"service292","missing292"}){
            Instrumentation.ActivityMonitor m=inst.addMonitor(GarageActivity.class.getName(),null,false);
            try{inst.runOnMainSync(()->source.startActivity(VehicleActivity.serviceIntent(c,"car292",id)));Activity page=inst.waitForMonitorWithTimeout(m,6000);assertNotNull(page);pages.add(page);inst.waitForIdleSync();
                inst.runOnMainSync(()->assertNull(root(page).findViewWithTag("nexa_service_row_service292")));
            }finally{inst.removeMonitor(m);}
        }
        assertEquals(before,snapshot());
    }
}
