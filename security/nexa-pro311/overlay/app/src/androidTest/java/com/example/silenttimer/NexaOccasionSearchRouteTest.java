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
import org.json.JSONArray;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual read-only occasion and search routes with disposable synthetic data only. */
public class NexaOccasionSearchRouteTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs,annual;private String previousAnnual;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"cases","home_items","reminders","history","todos","services","vehicles","bills"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());annual=c.getSharedPreferences("nexa_annual_occasions",0);previousAnnual=annual.getString("items",null);assertTrue(annual.edit().putString("items","[]").commit());SecurityGate.unlock();
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
        if(annual!=null){SharedPreferences.Editor ed=annual.edit();if(previousAnnual==null)ed.remove("items");else ed.putString("items",previousAnnual);assertTrue(ed.commit());}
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
    private OccasionStore.Occasion occasion(String id,String title,boolean active){
        Calendar now=Calendar.getInstance();OccasionStore.Occasion e=new OccasionStore.Occasion();
        e.id=id;e.title=title;e.active=active;e.calendar="gregorian";e.year=now.get(Calendar.YEAR);e.month=now.get(Calendar.MONTH)+1;e.day=now.get(Calendar.DAY_OF_MONTH);e.hour=0;e.minute=0;return e;
    }
    private Map<String,String> snapshot(){Map<String,String> m=new LinkedHashMap<>();for(String k:prior.keySet())m.put(k,prefs.getString(k,null));m.put("annual",annual.getString("items",null));return m;}
    private void select(Activity a,String tag){inst.runOnMainSync(()->{View v=root(a).findViewWithTag(tag);assertNotNull(v);assertTrue(v.performClick());});}
    private Activity search(String q){
        Activity a=launch(new Intent(c,SearchActivity.class));query(a,q);return a;
    }
    private void query(Activity a,String q){
        inst.runOnMainSync(()->{
            EditText field=(EditText)findView(root(a),"عبارت جست‌وجو در همه بخش‌های نکسا",true);assertNotNull(field);field.setText(q);
            View go=findView(root(a),"اجرای جست‌وجو در همه بخش‌های نکسا",true);assertNotNull(go);assertTrue(go.performClick());
            for(int i=0;i<6;i++)assertNotNull(root(a).findViewWithTag("nexa_search_filter_"+i));
        });
    }
    private void backToSearch(Activity destination,Activity search){
        inst.runOnMainSync(destination::finish);
        long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){
            inst.waitForIdleSync();
            boolean[] focused={false};inst.runOnMainSync(()->focused[0]=search.hasWindowFocus());
            if(focused[0])return;SystemClock.sleep(120);
        }
        fail("Search page did not resume after returning from actual destination");
    }
    @Test public void searchIncludesExactAnnualOccasionWithoutChangingIt(){
        OccasionStore.save(c,occasion("annual-test295","تولد آزمایشی مستقل 295",false));
        OccasionStore.save(c,occasion("annual-other295","مناسبت دیگر 295",true));Map<String,String> raw=snapshot();
        Activity a=search("تولد آزمایشی مستقل 295");
        Activity dest=follow(a,AnnualOccasionsActivity.class,"تولد آزمایشی مستقل 295",false);
        waitSelected(dest,"nexa_occasion_row_annual-test295");
        inst.runOnMainSync(()->{assertFalse(root(dest).findViewWithTag("nexa_occasion_row_annual-other295").isSelected());
            for(String key:new String[]{"all","soon","birthday","marriage","memorial","personal","paused"})assertNotNull(root(dest).findViewWithTag("nexa_occasion_filter_"+key));
        });
        assertEquals(raw,snapshot());
    }
    @Test public void todayExactAnnualOccasion(){
        OccasionStore.save(c,occasion("annual-test295","تولد امروز نمونه 295",true));Map<String,String> raw=snapshot();
        Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,AnnualOccasionsActivity.class,"، تولد امروز نمونه 295، ",false);
        waitSelected(dest,"nexa_occasion_row_annual-test295");assertEquals(raw,snapshot());
    }
    @Test public void timelineAnnualTodayIsNotOverdue(){
        OccasionStore.save(c,occasion("timeline-test295","تولد خط زمانی نمونه 295",true));Map<String,String> raw=snapshot();
        Activity a=launch(new Intent(c,TimelineActivity.class));
        select(a,"timeline_kind_reminder");select(a,"timeline_window_overdue");
        inst.runOnMainSync(()->assertNull(findView(root(a),"باز کردن تولد خط زمانی نمونه 295",true)));
        select(a,"timeline_window_today");
        Activity dest=follow(a,AnnualOccasionsActivity.class,"باز کردن تولد خط زمانی نمونه 295",true);
        waitSelected(dest,"nexa_occasion_row_timeline-test295");assertEquals(raw,snapshot());
    }
    @Test public void searchRoutesToExactHomeCaseTask(){
        NexaStore.HomeItem home=new NexaStore.HomeItem();home.id="home295";home.title="نگهداری نمونه 295";home.nextDueDate=System.currentTimeMillis();NexaStore.addHomeItem(c,home);
        NexaStore.CaseItem hearing=new NexaStore.CaseItem();hearing.id="case295";hearing.title="پرونده نمونه 295";hearing.whenMillis=System.currentTimeMillis();NexaStore.addCase(c,hearing);
        NexaStore.TodoItem todo=new NexaStore.TodoItem();todo.id="todo295";todo.title="کار نمونه 295";todo.dueMillis=System.currentTimeMillis();NexaStore.addTodo(c,todo);
        Map<String,String> raw=snapshot();
        Activity original=search("نگهداری نمونه 295");
        Activity h=follow(original,HomeCareActivity.class,"نگهداری نمونه 295",false);waitSelected(h,"nexa_home_row_home295");
        backToSearch(h,original);query(original,"پرونده نمونه 295");
        Activity k=follow(original,CaseActivity.class,"پرونده نمونه 295",false);waitSelected(k,"nexa_case_row_case295");
        backToSearch(k,original);query(original,"کار نمونه 295");
        Activity t=follow(original,NexaListActivity.class,"کار نمونه 295",false);waitSelected(t,"nexa_todo_row_todo295");
        assertEquals(raw,snapshot());
    }
    @Test public void globalSearchServiceOpensExactVehicleHistory(){
        NexaStore.Vehicle v=new NexaStore.Vehicle();v.id="car-search295";v.name="خودرو نمونه 295";v.currentKm=10000;NexaStore.addVehicle(c,v);
        NexaStore.ServiceRecord r=new NexaStore.ServiceRecord();r.id="service-search295";r.vehicleId=v.id;r.category="سرویس جستجو 295";r.km=9000;r.note="یادداشت ساختگی برای جستجو";r.nextDueDate=System.currentTimeMillis();NexaStore.addService(c,r);
        Map<String,String> raw=snapshot();
        Activity dest=follow(search("یادداشت ساختگی برای جستجو"),VehicleActivity.class,"سرویس جستجو 295",false);
        waitSelected(dest,"nexa_service_row_service-search295");assertEquals(raw,snapshot());
    }
    @Test public void duplicateOccasionIdentityNeverHighlightsWrongRow()throws Exception{
        JSONArray rows=new JSONArray();rows.put(occasion("duplicate295","نمونه نخست 295",true).json());rows.put(occasion("duplicate295","نمونه دوم 295",true).json());annual.edit().putString("items",rows.toString()).commit();
        Map<String,String> raw=snapshot();
        Activity page=launch(new Intent(c,AnnualOccasionsActivity.class).putExtra(AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID,"duplicate295"));
        inst.runOnMainSync(()->{assertNull(root(page).findViewWithTag("nexa_occasion_row_duplicate295"));assertNotNull(root(page).findViewWithTag("nexa_occasion_retained_warning"));});assertEquals(raw,snapshot());
    }
}
