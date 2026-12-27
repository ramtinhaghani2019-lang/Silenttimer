package com.example.silenttimer;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import static org.junit.Assert.*;

/** Actual direct-item entry, existing legacy intent, and atomic synthetic records.
 * Fresh disposable regression package, no microphone, permissions, screenshots or alarms. */
public class QuickShoppingWorkflowAuditTest {
    private static final String PKG="com.example.silenttimer.regression",L="shopping_lists",I="shopping";
    private Context base;private Instrumentation inst;private SharedPreferences store;private UiAutomation automation;
    private static final String EMPTY_TITLE="ساخت لیست و ثبت اولین قلم";
    private static final String BLOCKED_TITLE="فهرست خرید نیاز به بررسی دارد";
    private static final String FAILED_TITLE="ثبت قلم تکمیل نشد";
    private int cases;private String mode;private final JSONArray results=new JSONArray();
    private void completeCase(String id)throws Exception{cases++;results.put(new JSONObject().put("mode",mode).put("case",id).put("completed",true));}
    @Test public void actualFourThemeShoppingWorkflow()throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();
        assertEquals(PKG,base.getPackageName());assertFalse(NexaStore.pinConfigured(base));assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.lockEnabled(base));
        store=NexaStore.portableStore(base,0);assertFalse(store.contains(L));assertFalse(store.contains(I));assertEquals(0,AttachmentStore.count(base));
        assertTrue(NexaStore.reminders(base).isEmpty());AppPrefs.setMonitoringEnabled(base,false);
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);assertEquals(0,NexaStore.marketRefreshMode(base));
        final long marketAttemptBefore=NexaStore.marketLastAttempt(base);assertEquals(0L,marketAttemptBefore);
        automation=inst.getUiAutomation();AccessibilityServiceInfo info=automation.getServiceInfo();int flags=info.flags;
        info.flags=flags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;automation.setServiceInfo(info);
        try{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                mode=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
                emptyCancelAndSave();
                uniqueCancelAndSave();
                multipleCancelAndSelect();
                ambiguousLists();
                duplicateIdentity();
                inferredLegacy();
                ambiguousLegacy();
                staleAndInvalid();
                legacyAndVoice();
                lockedSessionAtSave();
            }
            assertEquals(40,cases);
            assertFalse(AppPrefs.isMonitoringEnabled(base));assertTrue(NexaStore.reminders(base).isEmpty());
            assertEquals(0,NexaStore.marketRefreshMode(base));assertEquals(marketAttemptBefore,NexaStore.marketLastAttempt(base));
        }finally{
            SecurityGate.lock();AccessibilityServiceInfo restore=automation.getServiceInfo();restore.flags=flags;automation.setServiceInfo(restore);
            JSONObject report=new JSONObject().put("version",BuildConfig.VERSION_CODE).put("expectedCases",40).put("completedCases",cases).put("syntheticOnly",true).put("screenshots",0).put("cases",results);
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(base.getCacheDir(),"quick-shopping-proof.json"))){out.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        }
    }
    private JSONObject list(String id,String name)throws Exception{return new JSONObject().put("id",id).put("name",name).put("createdAt",1L).put("due",0L).put("recurrence","none").put("extension",new JSONObject().put("keep",true));}
    private JSONObject item(String id,String list,String name)throws Exception{return new JSONObject().put("id",id).put("list",list).put("name",name).put("created",1L).put("qtyValue",1.0).put("qty","۱ عدد").put("unit","عدد").put("done",false).put("extension",new JSONObject().put("keep",new JSONArray(Arrays.asList(1,"synthetic"))));}
    private String rawRows(JSONObject... rows){JSONArray a=new JSONArray();for(JSONObject row:rows)a.put(row);return "  "+a.toString()+"  ";}
    private void fixture(String lists,String items){
        synchronized(NexaStore.class){SharedPreferences.Editor e=store.edit();if(lists==null)e.remove(L);else e.putString(L,lists);if(items==null)e.remove(I);else e.putString(I,items);assertTrue(e.commit());}
        inst.waitForIdleSync();
    }
    private Map<String,?> snapshot(SharedPreferences p){return new HashMap<>(p.getAll());}
    private void changedExactly(Map<String,?> before,SharedPreferences p,Set<String> allowed){
        Map<String,?> after=snapshot(p);Set<String> keys=new HashSet<>(before.keySet());keys.addAll(after.keySet());Set<String> changed=new HashSet<>();
        for(String k:keys)if(before.containsKey(k)!=after.containsKey(k)||!Objects.equals(before.get(k),after.get(k)))changed.add(k);
        assertEquals("Only intended synthetic preference keys",allowed,changed);
    }
    private void unchanged(Map<String,?> before,Map<String,?> prefs){changedExactly(before,store,Collections.emptySet());changedExactly(prefs,AppPrefs.prefs(base),Collections.emptySet());}
    private void savedOnly(Map<String,?> before,Map<String,?> prefs,String... keys){changedExactly(before,store,new HashSet<>(Arrays.asList(keys)));changedExactly(prefs,AppPrefs.prefs(base),Collections.emptySet());assertTrue(NexaStore.reminders(base).isEmpty());}
    private static final class Opened {final Activity launch,page;Opened(Activity l,Activity p){launch=l;page=p;}}
    private Opened openQuick(){
        Activity launch=inst.startActivitySync(new Intent(base,QuickAddActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(launch);
        final Activity l=launch;
        inst.runOnMainSync(()->{
            View f=findView(l.findViewById(android.R.id.content),"جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی");assertTrue(f instanceof EditText);
            ((EditText)f).setText("قلم خرید جدید");
        });inst.waitForIdleSync();
        Instrumentation.ActivityMonitor m=inst.addMonitor(NexaListActivity.class.getName(),null,false);
        try{
            inst.runOnMainSync(()->{View v=findView(l.findViewById(android.R.id.content),"قلم خرید جدید، افزودن به فهرست خرید");assertNotNull(v);assertTrue(v.isClickable()&&v.performClick());});
            Activity page=inst.waitForMonitorWithTimeout(m,9000);assertNotNull("real direct quick action opens list activity",page);assertSame(NexaListActivity.class,page.getClass());return new Opened(launch,page);
        }finally{inst.removeMonitor(m);}
    }
    private Activity legacy(String voice){
        Intent i=new Intent(base,NexaListActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("quick_add","shopping");
        if(voice!=null)i.putExtra("voice_title",voice);return inst.startActivitySync(i);
    }
    private static View findView(View v,String desc){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;if(desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=findView(g.getChildAt(i),desc);if(r!=null)return r;}}return null;
    }
    private void awaitFocus(Activity a){
        long end=SystemClock.elapsedRealtime()+9000;while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->ok[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(ok[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}fail("Activity never regained focus");
    }
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private void close(Opened o){finish(o.page);finish(o.launch);}
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo n,String value,boolean description){
        if(n==null)return null;CharSequence x=description?n.getContentDescription():n.getText();
        if(PKG.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&n.isVisibleToUser()&&value.contentEquals(x==null?"":x))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo q=find(n.getChild(i),value,description);if(q!=null)return q;}return null;
    }
    private AccessibilityNodeInfo node(String text,boolean desc){
        long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){
            for(AccessibilityWindowInfo w:automation.getWindows()){if(w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;AccessibilityNodeInfo n=find(w.getRoot(),text,desc);if(n!=null)return n;}
            AccessibilityNodeInfo n=find(automation.getRootInActiveWindow(),text,desc);if(n!=null)return n;SystemClock.sleep(80);
        }fail("Missing synthetic actual "+(desc?"field":"control")+": "+text);return null;
    }
    private void title(String value){assertNotNull(node(value,false));}
    private void click(String value){
        AccessibilityNodeInfo n=node(value,false);Rect r=new Rect();n.getBoundsInScreen(r);assertTrue(r.width()>0&&r.height()>0);
        long down=SystemClock.uptimeMillis();MotionEvent press=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,r.exactCenterX(),r.exactCenterY(),0);press.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(press);}finally{press.recycle();}
        SystemClock.sleep(50);MotionEvent release=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,r.exactCenterX(),r.exactCenterY(),0);release.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(release);}finally{release.recycle();}inst.waitForIdleSync();
    }
    private void set(String desc,String value){
        AccessibilityNodeInfo n=node(desc,true);assertTrue(n.isEditable());
        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue("real editable field accepts synthetic input",n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b));inst.waitForIdleSync();
        long end=SystemClock.elapsedRealtime()+6000;while(SystemClock.elapsedRealtime()<end){AccessibilityNodeInfo q=node(desc,true);if(value.contentEquals(q.getText()==null?"":q.getText()))return;SystemClock.sleep(80);}fail("Text was not retained in actual field");
    }
    private void cancel(Opened o){click("انصراف");awaitFocus(o.page);}
    private JSONArray rows(String key)throws Exception{return new JSONArray(store.getString(key,"[]"));}
    private void emptyCancelAndSave()throws Exception{
        fixture(null,null);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));
        Opened o=openQuick();try{title(EMPTY_TITLE);set("نام لیست جدید","لیست نمونه");set("نام کالا","قلم نمونه");cancel(o);unchanged(before,prefs);}finally{close(o);}
        o=openQuick();
        List<Boolean> atomic=Collections.synchronizedList(new ArrayList<>());Set<String> events=Collections.synchronizedSet(new HashSet<>());
        SharedPreferences.OnSharedPreferenceChangeListener observer=(p,k)->{if(L.equals(k)||I.equals(k)){events.add(k);atomic.add(p.contains(L)&&p.contains(I));}};
        store.registerOnSharedPreferenceChangeListener(observer);
        try{
            title(EMPTY_TITLE);set("نام لیست جدید","لیست نمونه");set("نام کالا","قلم نمونه");set("مقدار کالا","2.5");click("ذخیره");awaitFocus(o.page);
            savedOnly(before,prefs,L,I);assertEquals(new HashSet<>(Arrays.asList(L,I)),events);assertFalse(atomic.isEmpty());assertTrue(!atomic.contains(false));
            JSONArray lists=rows(L),items=rows(I);assertEquals(1,lists.length());assertEquals(1,items.length());
            JSONObject list=lists.getJSONObject(0),item=items.getJSONObject(0);assertEquals("لیست نمونه",list.getString("name"));assertEquals("none",list.getString("recurrence"));assertEquals(0L,list.getLong("due"));
            assertEquals("لیست نمونه",item.getString("list"));assertEquals("قلم نمونه",item.getString("name"));assertEquals(2.5,item.getDouble("qtyValue"),0.00001);
        }finally{store.unregisterOnSharedPreferenceChangeListener(observer);close(o);}completeCase("empty-cancel-atomic-save");
    }
    private void uniqueCancelAndSave()throws Exception{
        String list=rawRows(list("list-a","لیست الف")),items=rawRows(item("item-a","لیست الف","قلم قبلی"));
        fixture(list,items);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));
        Opened o=openQuick();try{title("افزودن قلم به «لیست الف»");set("نام کالا","لغو نمونه");cancel(o);unchanged(before,prefs);}finally{close(o);}
        o=openQuick();try{title("افزودن قلم به «لیست الف»");set("نام کالا","قلم تازه");click("ذخیره");awaitFocus(o.page);savedOnly(before,prefs,I);
            assertEquals(list,store.getString(L,null));String next=store.getString(I,null);assertTrue(next.startsWith(items.substring(0,items.lastIndexOf(']'))+","));
            JSONArray a=rows(I);assertEquals(2,a.length());assertEquals("قلم قبلی",a.getJSONObject(0).getString("name"));assertTrue(a.getJSONObject(0).getJSONObject("extension").has("keep"));
            assertEquals("لیست الف",a.getJSONObject(1).getString("list"));assertEquals("قلم تازه",a.getJSONObject(1).getString("name"));
        }finally{close(o);}completeCase("unique-cancel-save");
    }
    private void multipleCancelAndSelect()throws Exception{
        String ls=rawRows(list("list-a","لیست الف"),list("list-b","لیست ب")),is=rawRows(item("item-a","لیست الف","قدیمی الف"),item("item-b","لیست ب","قدیمی ب"));
        fixture(ls,is);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));
        Opened o=openQuick();try{title("انتخاب لیست خرید");click("انصراف");awaitFocus(o.page);unchanged(before,prefs);}finally{close(o);}
        o=openQuick();try{title("انتخاب لیست خرید");click("لیست ب");title("افزودن قلم به «لیست ب»");set("نام کالا","تازه ب");click("ذخیره");awaitFocus(o.page);savedOnly(before,prefs,I);
            assertEquals(ls,store.getString(L,null));JSONArray a=rows(I);assertEquals(3,a.length());assertEquals("قدیمی الف",a.getJSONObject(0).getString("name"));assertEquals("قدیمی ب",a.getJSONObject(1).getString("name"));assertEquals("لیست ب",a.getJSONObject(2).getString("list"));
        }finally{close(o);}completeCase("multiple-choose-cancel-save");
    }
    private void blocked(String ls,String is)throws Exception{
        fixture(ls,is);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));
        Opened o=openQuick();try{title(BLOCKED_TITLE);click("بستن");awaitFocus(o.page);unchanged(before,prefs);}finally{close(o);}
    }
    private void ambiguousLists()throws Exception{blocked(rawRows(list("list-a","خرید خانه"),list("list-b","خريد خانه")),null);completeCase("ambiguous-names");}
    private void duplicateIdentity()throws Exception{blocked(rawRows(list("same","لیست الف"),list("SAME","لیست ب")),null);completeCase("duplicate-identifiers");}
    private void inferredLegacy()throws Exception{
        String raw=rawRows(item("legacy-item","فهرست قدیمی","کالای قبلی"));fixture(null,raw);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));
        Opened o=openQuick();try{title("افزودن قلم به «فهرست قدیمی»");cancel(o);unchanged(before,prefs);}finally{close(o);}
        o=openQuick();try{title("افزودن قلم به «فهرست قدیمی»");set("نام کالا","تازه");click("ذخیره");awaitFocus(o.page);savedOnly(before,prefs,I);assertFalse(store.contains(L));assertEquals("فهرست قدیمی",rows(I).getJSONObject(1).getString("list"));assertTrue(store.getString(I,null).startsWith(raw.substring(0,raw.lastIndexOf(']'))+","));
        }finally{close(o);}completeCase("inferred-legacy");
    }
    private void ambiguousLegacy()throws Exception{blocked(null,rawRows(item("item-a","Home","الف"),item("item-b","home","ب")));completeCase("ambiguous-legacy");}
    private void staleAndInvalid()throws Exception{
        fixture(rawRows(list("list-a","لیست الف")),null);
        Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));Opened o=openQuick();
        try{title("افزودن قلم به «لیست الف»");click("ذخیره");title("افزودن قلم به «لیست الف»");unchanged(before,prefs);
            set("نام کالا","قلم نمونه");set("مقدار کالا","0");click("ذخیره");title("افزودن قلم به «لیست الف»");unchanged(before,prefs);cancel(o);
        }finally{close(o);}
        o=openQuick();try{title("افزودن قلم به «لیست الف»");set("نام کالا","قلم نباید ثبت شود");
            synchronized(NexaStore.class){assertTrue(store.edit().putString(I,rawRows(item("other","لیست الف","تغییر همزمان"))).commit());}
            Map<String,?> changed=snapshot(store);click("ذخیره");title(FAILED_TITLE);click("بستن");awaitFocus(o.page);unchanged(changed,prefs);
        }finally{close(o);}completeCase("stale-and-invalid");
    }
    private void legacyAndVoice()throws Exception{
        fixture(null,null);Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));Activity a=legacy(null);
        try{title("لیست خرید جدید");click("انصراف");awaitFocus(a);unchanged(before,prefs);}finally{finish(a);}
        a=legacy("نام لیست صوتی نمونه");try{title("لیست خرید جدید");title("نام لیست صوتی نمونه");click("انصراف");awaitFocus(a);unchanged(before,prefs);}finally{finish(a);}completeCase("legacy-and-voice");
    }
    private void awaitSecurityClosed(Opened o){
        long end=SystemClock.elapsedRealtime()+9000;
        while(SystemClock.elapsedRealtime()<end){
            final boolean[] closed={false};inst.runOnMainSync(()->closed[0]=securityClosed(o.page)&&securityClosed(o.launch));
            if(closed[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);
        }
        fail("Global security did not close the actual editor and its launch screen");
    }
    private static boolean securityClosed(Activity a){
        return (a.isFinishing()||a.isDestroyed())&&!a.hasWindowFocus()
            &&(a.isDestroyed()||a.getWindow().getDecorView().getVisibility()!=View.VISIBLE);
    }
    private void lockedSessionAtSave()throws Exception{
        fixture(rawRows(list("lock-list","لیست امن نمونه")),null);
        // Only a disposable test identity/session; never alter a real phone preference.
        if(!NexaStore.pinConfigured(base))assertTrue(NexaStore.setPin(base,"2468"));
        NexaStore.setLockEnabled(base,true);SecurityGate.unlock(base);assertTrue(SecurityGate.isUnlocked());
        final long activeToken=SecurityGate.token();assertTrue(activeToken!=0&&SecurityGate.matches(activeToken));
        Map<String,?> before=snapshot(store),prefs=snapshot(AppPrefs.prefs(base));Opened o=null;
        try{
            o=openQuick();title("افزودن قلم به «لیست امن نمونه»");set("نام کالا","نباید ذخیره شود");
            assertTrue(SecurityGate.matches(activeToken));SecurityGate.lock();assertFalse(SecurityGate.matches(activeToken));assertFalse(SecurityGate.isUnlocked());
            // The application-wide security tick intentionally closes private screens.
            // No requirement to regain focus, no bypass and no click after revocation.
            awaitSecurityClosed(o);unchanged(before,prefs);assertFalse(SecurityGate.matches(activeToken));assertFalse(SecurityGate.isUnlocked());
            // Independent production plan authorization check with no activity opened.
            SecurityGate.unlock(base);final long planToken=SecurityGate.token();assertTrue(planToken!=0&&SecurityGate.matches(planToken));
            QuickShoppingPlan plan=QuickShoppingPlan.prepare(base);assertEquals(1,plan.choices().size());QuickShoppingPlan.Choice choice=plan.choices().get(0);
            NexaStore.ShoppingItem draft=new NexaStore.ShoppingItem();draft.name="نباید ذخیره شود";draft.category="نمونه";
            SecurityGate.lock();assertFalse(SecurityGate.matches(planToken));assertFalse(SecurityGate.isUnlocked());
            assertEquals(QuickShoppingPlan.Result.LOCKED,plan.save(base,choice,null,draft));unchanged(before,prefs);
            assertFalse(SecurityGate.matches(planToken));assertFalse(SecurityGate.isUnlocked());assertTrue(plan.choices().isEmpty());
        }finally{NexaStore.setLockEnabled(base,false);SecurityGate.lock();if(o!=null)close(o);}
        cases++;results.put(new JSONObject().put("mode",mode).put("case","locked-final-save").put("completed",true)
            .put("actualUiClosedAfterRevocation",true).put("separateProductionPlanLocked",true).put("allDomainUnchanged",true));
    }
}
