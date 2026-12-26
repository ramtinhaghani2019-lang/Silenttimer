package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import java.io.File;
import java.io.FileOutputStream;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual native screens, synthetic reminders only; never save an editor or schedule an alarm. */
public class NexaPlanningFlowTest {
    private Context c; private Instrumentation inst; private SharedPreferences prefs; private String prior;
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();
        prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        prior=prefs.getString("reminders",null);
        assertTrue(prefs.edit().putString("reminders","[]").commit());
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();if(prior==null)ed.remove("reminders");else ed.putString("reminders",prior);assertTrue(ed.commit());}
    }
    private Activity launch(Class<?> type){
        Activity a=inst.startActivitySync(new Intent(c,type).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        pages.add(a);inst.waitForIdleSync();return a;
    }
    private Activity openFrom(Activity from,Class<?> target,Runnable click){
        Instrumentation.ActivityMonitor m=inst.addMonitor(target.getName(),null,false);
        try{
            inst.runOnMainSync(click);
            Activity a=inst.waitForMonitorWithTimeout(m,6000);
            assertNotNull("Expected "+target.getName(),a);pages.add(a);inst.waitForIdleSync();return a;
        }finally{inst.removeMonitor(m);}
    }
    private View findDescription(View v,String value,boolean exact){
        CharSequence d=v.getContentDescription();
        if(d!=null&&(exact?value.contentEquals(d):d.toString().contains(value)))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=findDescription(g.getChildAt(i),value,exact);if(r!=null)return r;}}
        return null;
    }
    private boolean hasText(View v,String text){
        if(v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),text))return true;}
        return false;
    }
    private View root(Activity a){return a.findViewById(android.R.id.content);}
    private void proof(Activity a){
        View view=root(a);assertTrue(view.getWidth()>0&&view.getHeight()>0);
        Bitmap bmp=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bmp));
        try(FileOutputStream out=new FileOutputStream(new File(c.getCacheDir(),"nexa287-timeline.png"))){
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,out));
        }catch(java.io.IOException e){throw new AssertionError(e);}finally{bmp.recycle();}
    }
    private NexaStore.Reminder reminder(String id,String title,long when,boolean active,boolean done,String source){
        NexaStore.Reminder r=new NexaStore.Reminder();r.id=id;r.title=title;r.whenMillis=when;r.active=active;r.done=done;r.sourceKey=source;return r;
    }
    private int count(Activity a,String label){
        View summary=root(a).findViewWithTag("nexa_timeline_summary");assertNotNull(summary);
        View tile=findDescription(summary,label+"، ",false);assertNotNull(label,tile);
        return Integer.parseInt(tile.getContentDescription().toString().substring((label+"، ").length()));
    }
    private void select(Activity a,String key){
        View chip=root(a).findViewWithTag(key);assertNotNull(key,chip);assertTrue(chip.isFocusable());assertTrue(chip.performClick());
        View current=root(a).findViewWithTag(key);assertTrue(key,current.isSelected());
    }

    @Test public void actualTimelineRefreshFiltersAndCompletedStatus(){
        Activity a=launch(TimelineActivity.class);int[] base=new int[3];
        inst.runOnMainSync(()->{
            base[0]=count(a,"پیش رو");base[1]=count(a,"معوق");base[2]=count(a,"گذشته و تکمیل‌شده");
            for(String key:new String[]{"all","reminder","medicine","bill","case","todo","doc","home","vehicle","history"})
                assertNotNull(root(a).findViewWithTag("timeline_kind_"+key));
            for(String key:new String[]{"all","today","7d","overdue"})
                assertNotNull(root(a).findViewWithTag("timeline_window_"+key));
        });
        // A normally resumed activity must refresh both its header counts and item list.
        Activity other=openFrom(a,TodayActivity.class,()->a.startActivity(new Intent(a,TodayActivity.class)));
        long now=System.currentTimeMillis();
        NexaStore.saveReminders(c,Arrays.asList(
            reminder("nexa287_overdue","نمونه معوق 287",now-3600000L,true,false,""),
            reminder("nexa287_done","نمونه تمام 287",now-7200000L,true,true,""),
            reminder("nexa287_done_paused","نمونه تمام غیرفعال 287",now+10800000L,false,true,""),
            reminder("nexa287_paused","نمونه متوقف 287",now-10800000L,false,false,""),
            reminder("nexa287_future","نمونه آینده 287",now+7200000L,true,false,""),
            reminder("nexa287_linked","نمونه پیوند 287",now+7200000L,true,false,"finance:synthetic")
        ));
        String raw=prefs.getString("reminders","");
        inst.runOnMainSync(other::finish);inst.waitForIdleSync();
        boolean refreshed=false;long deadline=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<deadline){
            boolean[] match={false};inst.runOnMainSync(()->match[0]=count(a,"گذشته و تکمیل‌شده")==base[2]+3);
            if(match[0]){refreshed=true;break;}SystemClock.sleep(120);
        }
        assertTrue("Timeline refresh on actual return",refreshed);
        inst.runOnMainSync(()->{
            assertEquals(base[0]+2,count(a,"پیش رو"));
            assertEquals(base[1]+1,count(a,"معوق"));
            assertEquals(base[2]+3,count(a,"گذشته و تکمیل‌شده"));
            select(a,"timeline_kind_reminder");select(a,"timeline_window_overdue");
            assertTrue(hasText(root(a),"نمونه معوق 287"));
            assertFalse(hasText(root(a),"نمونه تمام 287"));
            assertFalse(hasText(root(a),"نمونه تمام غیرفعال 287"));
            assertFalse(hasText(root(a),"نمونه متوقف 287"));
            select(a,"timeline_window_all");
            View completed=findDescription(root(a),"باز کردن نمونه تمام 287",true);
            View completedInactive=findDescription(root(a),"باز کردن نمونه تمام غیرفعال 287",true);
            assertNotNull(completed);assertTrue(hasText(completed,"انجام‌شده"));assertFalse(hasText(completed,"معوق"));
            assertNotNull(completedInactive);assertTrue(hasText(completedInactive,"انجام‌شده"));
            assertTrue(hasText(root(a),"نمونه پیوند 287"));
        });
        inst.waitForIdleSync();inst.runOnMainSync(()->proof(a));
        assertEquals(raw,prefs.getString("reminders",""));
    }

    @Test public void actualTodayOpensExactPendingReminderWithoutSaving(){
        long now=System.currentTimeMillis();
        NexaStore.saveReminders(c,Collections.singletonList(reminder("nexa287_exact","قرار آزمایشی دقیق 287",now-120000L,true,false,"")));
        String raw=prefs.getString("reminders","");
        Activity a=launch(TodayActivity.class);View[] firstRow={null};
        Activity editor=openFrom(a,ReminderEditActivity.class,()->{
            View row=findDescription(root(a),"، قرار آزمایشی دقیق 287، ",false);
            assertNotNull(row);firstRow[0]=row;assertTrue(row.performClick());
        });
        assertEquals("nexa287_exact",editor.getIntent().getStringExtra("edit_id"));
        assertEquals(raw,prefs.getString("reminders",""));
        inst.runOnMainSync(editor::finish);inst.waitForIdleSync();
        // Wait for the real onResume rebuild, not just an idle queue during the transition.
        boolean resumed=false;long deadline=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<deadline){
            boolean[] ready={false};
            inst.runOnMainSync(()->{
                View row=findDescription(root(a),"، قرار آزمایشی دقیق 287، ",false);
                ready[0]=row!=null&&row!=firstRow[0];
            });
            if(ready[0]){resumed=true;break;}SystemClock.sleep(120);
        }
        assertTrue("Today repopulates the still-existing reminder after return",resumed);
        // Keep deletion and tap in one UI callback so onResume cannot refresh the stale row before tap.
        Activity overview=openFrom(a,RemindersActivity.class,()->{
            View row=findDescription(root(a),"، قرار آزمایشی دقیق 287، ",false);
            assertNotNull("Visible row exists before synthetic deletion",row);
            NexaStore.saveReminders(c,Collections.emptyList());
            assertNull(NexaStore.reminder(c,"nexa287_exact"));
            assertTrue(row.performClick());
        });
        assertFalse(overview.getIntent().hasExtra("edit_id"));
        assertTrue(NexaStore.reminders(c).isEmpty());
    }

    @Test public void responsiveFilterRowsUseReadableColumns(){
        for(float width:new float[]{280,320,360,440}){
            assertEquals(width<350?2:3,TimelineActivity.filterColumns(width,1f,false));
            assertEquals(2,TimelineActivity.filterColumns(width,1f,true));
            assertEquals(1,TimelineActivity.filterColumns(width,1.6f,false));
            assertEquals(1,TimelineActivity.filterColumns(width,1.6f,true));
        }
    }
}
