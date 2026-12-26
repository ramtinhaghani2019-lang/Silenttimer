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

/** Actual read-only case and home-care routes with disposable synthetic data only. */
public class NexaCareCaseRouteTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"cases","home_items","reminders","history"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
    }
    private NexaStore.CaseItem hearing(String id,String title,long when,String repeat){
        NexaStore.CaseItem x=new NexaStore.CaseItem();x.id=id;x.title=title;x.whenMillis=when;x.recurrence=repeat;return x;
    }
    private NexaStore.HomeItem home(String id,String title,long when){
        NexaStore.HomeItem x=new NexaStore.HomeItem();x.id=id;x.title=title;x.nextDueDate=when;x.cost=300001L;return x;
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
    private void unchanged(String cases,String homes){
        assertEquals(cases,prefs.getString("cases",""));assertEquals(homes,prefs.getString("home_items",""));
        assertEquals("[]",prefs.getString("reminders",""));assertEquals("[]",prefs.getString("history",""));
    }
    private void select(Activity a,String key){
        inst.runOnMainSync(()->{View v=root(a).findViewWithTag(key);assertNotNull(v);assertTrue(v.performClick());});
    }
    @Test public void actualTodayFocusesExactCaseReadOnly(){
        long now=System.currentTimeMillis();NexaStore.addCase(c,hearing("case291","جلسه نمونه امروز 291",now-120000L,"none"));NexaStore.addCase(c,hearing("othercase","جلسه دیگر 291",now+86400000L,"none"));
        String raw=prefs.getString("cases","");Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,CaseActivity.class,"، جلسه نمونه امروز 291، ",false);
        waitSelected(dest,"nexa_case_row_case291");
        inst.runOnMainSync(()->{
            assertFalse(root(dest).findViewWithTag("nexa_case_row_othercase").isSelected());
            for(int i=0;i<3;i++)assertNotNull(root(dest).findViewWithTag("nexa_case_filter_"+i));
        });unchanged(raw,"[]");
    }
    @Test public void timelineRecurringCaseMatchesReadOnlyOverviewDate(){
        long now=System.currentTimeMillis();long saved=now-7200000L;
        NexaStore.addCase(c,hearing("rec291","جلسه تکراری نمونه 291",saved,"daily"));
        NexaStore.addCase(c,hearing("past291","جلسه گذشته نمونه 291",saved,"none"));
        String raw=prefs.getString("cases","");
        assertTrue(CaseOverviewPolicy.shownDate(saved,"daily",now)>now);
        Activity a=launch(new Intent(c,TimelineActivity.class));
        select(a,"timeline_kind_case");select(a,"timeline_window_overdue");
        inst.runOnMainSync(()->{
            assertNull(findView(root(a),"باز کردن جلسه تکراری نمونه 291",true));
            assertNotNull(findView(root(a),"باز کردن جلسه گذشته نمونه 291",true));
        });
        select(a,"timeline_window_all");
        Activity dest=follow(a,CaseActivity.class,"باز کردن جلسه تکراری نمونه 291",true);
        waitSelected(dest,"nexa_case_row_rec291");
        select(dest,"nexa_case_filter_2");
        inst.runOnMainSync(()->{
            assertNull(root(dest).findViewWithTag("nexa_case_row_rec291"));
            assertNotNull(root(dest).findViewWithTag("nexa_case_row_past291"));
        });unchanged(raw,"[]");
    }
    @Test public void todayFocusesHomeServiceWithoutEditing(){
        long now=System.currentTimeMillis();NexaStore.addHomeItem(c,home("home291","سرویس منزل نمونه امروز 291",now-120000L));NexaStore.addHomeItem(c,home("otherhome","سرویس دیگر 291",now+86400000L));
        String raw=prefs.getString("home_items","");Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,HomeCareActivity.class,"، سرویس منزل نمونه امروز 291، ",false);
        waitSelected(dest,"nexa_home_row_home291");inst.runOnMainSync(()->assertFalse(root(dest).findViewWithTag("nexa_home_row_otherhome").isSelected()));
        unchanged("[]",raw);
    }
    @Test public void timelineFocusesHomeServiceAndKeepsFiltering(){
        long now=System.currentTimeMillis();NexaStore.addHomeItem(c,home("home291","سرویس نمونه خط زمانی 291",now-120000L));NexaStore.addHomeItem(c,home("otherhome","سرویس دیگر 291",now+86400000L));
        String raw=prefs.getString("home_items","");Activity a=launch(new Intent(c,TimelineActivity.class));select(a,"timeline_kind_home");
        Activity dest=follow(a,HomeCareActivity.class,"باز کردن سرویس نمونه خط زمانی 291",true);
        waitSelected(dest,"nexa_home_row_home291");
        inst.runOnMainSync(()->{
            Spinner filter=(Spinner)findView(root(dest),"فیلتر موعدهای نگهداری خانه",true);assertNotNull(filter);filter.setSelection(2);
        });inst.waitForIdleSync();
        boolean filtered=false;long deadline=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<deadline){
            boolean[] match={false};inst.runOnMainSync(()->match[0]=root(dest).findViewWithTag("nexa_home_row_home291")==null&&root(dest).findViewWithTag("nexa_home_row_otherhome")!=null);
            if(match[0]){filtered=true;break;}SystemClock.sleep(120);
        }
        assertTrue(filtered);unchanged("[]",raw);
    }
    @Test public void duplicateCaseOrHomeIdentityDoesNotSelectWrongRow(){
        long now=System.currentTimeMillis();
        NexaStore.addCase(c,hearing("samecase","پرونده اول نمونه 291",now,"none"));NexaStore.addCase(c,hearing("samecase","پرونده دوم نمونه 291",now,"none"));
        NexaStore.addHomeItem(c,home("samehome","خانه اول نمونه 291",now));NexaStore.addHomeItem(c,home("samehome","خانه دوم نمونه 291",now));
        String cr=prefs.getString("cases",""),hr=prefs.getString("home_items","");
        Activity ca=launch(new Intent(c,CaseActivity.class).putExtra(CaseActivity.EXTRA_FOCUS_CASE_ID,"samecase"));
        inst.runOnMainSync(()->assertFalse(root(ca).findViewWithTag("nexa_case_row_samecase").isSelected()));
        Activity ha=launch(new Intent(c,HomeCareActivity.class).putExtra(HomeCareActivity.EXTRA_FOCUS_HOME_ID,"samehome"));
        inst.runOnMainSync(()->assertFalse(root(ha).findViewWithTag("nexa_home_row_samehome").isSelected()));
        unchanged(cr,hr);
    }
}
