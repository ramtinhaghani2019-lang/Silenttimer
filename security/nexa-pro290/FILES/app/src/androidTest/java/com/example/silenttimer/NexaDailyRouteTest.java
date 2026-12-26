package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual agenda-to-task/document navigation; fixture records only, read-only destination. */
public class NexaDailyRouteTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private final Map<String,String> prior=new LinkedHashMap<>();
    private final List<Activity> pages=new ArrayList<>();
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        SharedPreferences.Editor ed=prefs.edit();
        for(String key:new String[]{"todos","documents","reminders","history"}){prior.put(key,prefs.getString(key,null));ed.putString(key,"[]");}
        assertTrue(ed.commit());
    }
    @After public void cleanup(){
        if(inst!=null){for(int i=pages.size()-1;i>=0;i--){Activity page=pages.get(i);inst.runOnMainSync(page::finish);}inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();for(Map.Entry<String,String> e:prior.entrySet()){
            if(e.getValue()==null)ed.remove(e.getKey());else ed.putString(e.getKey(),e.getValue());}
            assertTrue(ed.commit());
        }
    }
    private NexaStore.TodoItem todo(String id,String title,boolean done,long when){
        NexaStore.TodoItem x=new NexaStore.TodoItem();x.id=id;x.title=title;x.category="نمونه";x.dueMillis=when;x.done=done;return x;
    }
    private NexaStore.DocumentItem doc(String id,String title,long when){
        NexaStore.DocumentItem x=new NexaStore.DocumentItem();x.id=id;x.title=title;x.expiryDate=when;return x;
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
    private void exactTodo(Activity a,String id,String other){
        waitSelected(a,"nexa_todo_row_"+id);
        inst.runOnMainSync(()->{
            assertTrue(root(a).findViewWithTag("nexa_task_tab").isSelected());
            assertFalse(root(a).findViewWithTag("nexa_shopping_tab").isSelected());
            assertEquals(View.VISIBLE,root(a).findViewWithTag("nexa_todo_actions_"+id).getVisibility());
            if(other!=null){assertFalse(root(a).findViewWithTag("nexa_todo_row_"+other).isSelected());assertEquals(View.GONE,root(a).findViewWithTag("nexa_todo_actions_"+other).getVisibility());}
        });
    }
    private void unchanged(String tasks,String docs){
        assertEquals(tasks,prefs.getString("todos",""));assertEquals(docs,prefs.getString("documents",""));
        assertEquals("[]",prefs.getString("reminders",""));assertEquals("[]",prefs.getString("history",""));
    }
    private void selectTimeline(Activity a,String type){
        inst.runOnMainSync(()->{View v=root(a).findViewWithTag("timeline_kind_"+type);assertNotNull(v);assertTrue(v.performClick());});
    }
    @Test public void actualTodayFocusesExactTodoAndDoesNotComplete(){
        long now=System.currentTimeMillis();
        NexaStore.saveTodos(c,Arrays.asList(todo("target290","کار نمونه امروز 290",false,now-120000L),todo("other290","کار دیگر 290",false,0)));
        String tasks=prefs.getString("todos","");Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,NexaListActivity.class,"، کار نمونه امروز 290، ",false);
        exactTodo(dest,"target290","other290");unchanged(tasks,"[]");assertFalse(NexaStore.todos(c).get(0).done);
    }
    @Test public void actualTimelineFocusesExactTodoAndKeepsShoppingTabAvailable(){
        long now=System.currentTimeMillis();
        NexaStore.saveTodos(c,Arrays.asList(todo("target290","کار نمونه خط زمانی 290",false,now-120000L),todo("other290","کار دیگر 290",false,0)));
        String tasks=prefs.getString("todos","");Activity a=launch(new Intent(c,TimelineActivity.class));selectTimeline(a,"todo");
        Activity dest=follow(a,NexaListActivity.class,"باز کردن کار نمونه خط زمانی 290",true);
        exactTodo(dest,"target290","other290");
        inst.runOnMainSync(()->{
            View shop=root(dest).findViewWithTag("nexa_shopping_tab");assertTrue(shop.performClick());assertTrue(shop.isSelected());assertEquals(View.GONE,root(dest).findViewWithTag("nexa_task_list").getVisibility());
            View task=root(dest).findViewWithTag("nexa_task_tab");assertTrue(task.performClick());assertTrue(task.isSelected());
            assertFalse(root(dest).findViewWithTag("nexa_todo_row_target290").isSelected());
            assertEquals(View.GONE,root(dest).findViewWithTag("nexa_todo_actions_target290").getVisibility());
        });
        unchanged(tasks,"[]");
    }
    @Test public void actualTodayFocusesExactDocumentWithoutEditing(){
        long now=System.currentTimeMillis();NexaStore.addDocument(c,doc("doc290","مدرک نمونه امروز 290",now-120000L));NexaStore.addDocument(c,doc("otherdoc","مدرک دیگر 290",now+86400000L));
        String raw=prefs.getString("documents","");Activity a=launch(new Intent(c,TodayActivity.class));
        Activity dest=follow(a,DocsActivity.class,"، مدرک نمونه امروز 290، ",false);
        waitSelected(dest,"nexa_document_row_doc290");unchanged("[]",raw);
    }
    @Test public void actualTimelineFocusesExactDocumentWithoutEditing(){
        long now=System.currentTimeMillis();NexaStore.addDocument(c,doc("doc290","مدرک نمونه خط زمانی 290",now-120000L));NexaStore.addDocument(c,doc("otherdoc","مدرک دیگر 290",now+86400000L));
        String raw=prefs.getString("documents","");Activity a=launch(new Intent(c,TimelineActivity.class));selectTimeline(a,"doc");
        Activity dest=follow(a,DocsActivity.class,"باز کردن انقضای مدرک نمونه خط زمانی 290",true);
        waitSelected(dest,"nexa_document_row_doc290");unchanged("[]",raw);
    }
    @Test public void staleOrAmbiguousTodoStillOpensTaskTabWithoutExpandingWrongRow(){
        long now=System.currentTimeMillis();
        NexaStore.saveTodos(c,Arrays.asList(todo("duplicate","نمونه اول 290",false,now),todo("duplicate","نمونه دوم 290",false,now)));
        String raw=prefs.getString("todos","");
        Activity a=launch(new Intent(c,NexaListActivity.class).putExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID,"duplicate"));
        inst.runOnMainSync(()->{
            assertTrue(root(a).findViewWithTag("nexa_task_tab").isSelected());
            assertFalse(root(a).findViewWithTag("nexa_todo_row_duplicate").isSelected());
            assertEquals(View.GONE,root(a).findViewWithTag("nexa_todo_actions_duplicate").getVisibility());
        });unchanged(raw,"[]");
    }
}
