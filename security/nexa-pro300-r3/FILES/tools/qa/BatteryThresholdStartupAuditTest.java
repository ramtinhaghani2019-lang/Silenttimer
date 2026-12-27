package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.MotionEvent;
import android.view.InputDevice;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.UiAutomation;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ScrollView;
import android.widget.Spinner;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/** Dedicated fresh disposable regression emulator only. No real account, permission, or device settings. */
public class BatteryThresholdStartupAuditTest {
    private static final String LIMIT="low_battery_threshold", LATCH="low_battery_alarm_latched";
    private static final String[] FIXTURE={LIMIT,LATCH,"low_battery_alarm_enabled","charge_alarm_enabled","theft_guard_enabled","monitoring_enabled"};

    @Test public void actualOpenReopenNeverWritesAndExplicitChoiceWritesBothOnce(){
        Context c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        assertFalse("fresh QA app has no configured PIN",NexaStore.pinConfigured(c));
        assertFalse("fresh QA app has no configured account",NexaStore.accountConfigured(c));
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences p=AppPrefs.prefs(c);
        SharedPreferences store=c.getSharedPreferences("nexa_store",0);
        SharedPreferences style=c.getSharedPreferences(R03Appearance.STORE,0);
        SharedPreferences appearance=c.getSharedPreferences(R03HomeUi.STORE,0);
        // All mutations below are app-local synthetic fixtures on disposable QA only.
        java.util.Map<String,?> pBefore=new java.util.HashMap<>(p.getAll());
        java.util.Map<String,?> styleBefore=new java.util.HashMap<>(style.getAll());
        java.util.Map<String,?> appearanceBefore=new java.util.HashMap<>(appearance.getAll());
        java.util.Map<String,?> storeBefore=new java.util.HashMap<>(store.getAll());
        final List<String> changed=new ArrayList<>();
        SharedPreferences.OnSharedPreferenceChangeListener watch=(prefs,key)->{
            if(LIMIT.equals(key)||LATCH.equals(key)){
                // Both values must already be visible atomically at either notification.
                changed.add(key+":"+AppPrefs.getLowBatteryThreshold(c)+":"+AppPrefs.isLowBatteryAlarmLatched(c));
            }
        };
        try{
            NexaStore.setMarketRefreshMode(c,0);
            MarketRefreshScheduler.sync(c);
            assertTrue(p.edit().putBoolean("low_battery_alarm_enabled",false)
                    .putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false)
                    .putBoolean("monitoring_enabled",false).commit());
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                for(int initial:new int[]{10,12}){
                    assertTrue(p.edit().putInt(LIMIT,initial).putBoolean(LATCH,true).commit());
                    inst.waitForIdleSync();changed.clear();p.registerOnSharedPreferenceChangeListener(watch);
                    try{
                        for(int attempt=0;attempt<2;attempt++){
                            Activity page=open(c,inst);
                            try{
                                Spinner spinner=waitForSpinner(inst,page,initial+"٪");
                                assertNotNull(spinner);
                                assertEquals(initial,AppPrefs.getLowBatteryThreshold(c));
                                assertTrue(AppPrefs.isLowBatteryAlarmLatched(c));
                                assertTrue("No preference callback on open/reopen",changed.isEmpty());
                                if(attempt==1){
                                    inst.runOnMainSync(()->{
                                        ScrollView scroll=find(page.findViewById(android.R.id.content),ScrollView.class);
                                        assertNotNull(scroll);
                                        scroll.scrollTo(0,scroll.getChildAt(0).getHeight());
                                    });
                                    inst.waitForIdleSync();
                                    // Use the ordinary tap path, not Spinner.setSelection or a listener call.
                                    // Dropdown may have its own accessibility window rather than the Activity root.
                                    UiAutomation auto=inst.getUiAutomation();
                                    AccessibilityServiceInfo info=auto.getServiceInfo();
                                    int originalFlags=info.flags;
                                    info.flags=originalFlags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
                                    auto.setServiceInfo(info);
                                    try{
                                        final Rect[] spinnerBounds={null};
                                        inst.runOnMainSync(()->{
                                            Rect visible=new Rect();
                                            assertTrue(page.hasWindowFocus()&&spinner.isShown()&&spinner.isEnabled()&&spinner.getGlobalVisibleRect(visible));
                                            assertTrue(visible.height()>=UiKit.dp(c,48));
                                            int[] at=new int[2];spinner.getLocationOnScreen(at);
                                            spinnerBounds[0]=new Rect(at[0],at[1],at[0]+spinner.getWidth(),at[1]+spinner.getHeight());
                                        });
                                        tap(inst,spinnerBounds[0]); // Open only the observed app spinner.
                                        Rect choice=awaitOption(auto,c.getPackageName(),"15٪");
                                        assertNotNull("An actual visible option in an app popup was identified",choice);
                                        tap(inst,choice); // One tap on that exact visible option.
                                    }finally{
                                        AccessibilityServiceInfo restore=auto.getServiceInfo();
                                        restore.flags=originalFlags;auto.setServiceInfo(restore);
                                    }
                                    waitForSpinner(inst,page,"15٪");
                                    assertEquals(15,AppPrefs.getLowBatteryThreshold(c));
                                    assertFalse(AppPrefs.isLowBatteryAlarmLatched(c));
                                    assertEquals("Exactly two changed keys, once each",2,changed.size());
                                    assertTrue(changed.contains(LIMIT+":15:false"));
                                    assertTrue(changed.contains(LATCH+":15:false"));
                                    // A repeated current-value request is explicitly a no-op, even with latch true.
                                    p.unregisterOnSharedPreferenceChangeListener(watch);
                                    assertTrue(p.edit().putBoolean(LATCH,true).commit());inst.waitForIdleSync();
                                    changed.clear();p.registerOnSharedPreferenceChangeListener(watch);
                                    assertFalse(AppPrefs.selectLowBatteryThreshold(c,15));
                                    inst.waitForIdleSync();assertTrue(AppPrefs.isLowBatteryAlarmLatched(c));assertTrue(changed.isEmpty());
                                }
                            }finally{close(inst,page);}
                        }
                    }finally{p.unregisterOnSharedPreferenceChangeListener(watch);}
                }
            }
        }finally{
            p.unregisterOnSharedPreferenceChangeListener(watch);
            restoreKeys(p,pBefore,FIXTURE);
            restoreKeys(store,storeBefore,new String[]{"market_refresh_mode"});
            restoreAll(style,styleBefore);restoreAll(appearance,appearanceBefore);
            // Do not reschedule an automatic network job during teardown of the disposable test.
        }
    }
    private static Activity open(Context c,Instrumentation inst){
        return inst.startActivitySync(new Intent(c,BatteryGuardActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private static void close(Instrumentation inst,Activity page){inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
    private static Spinner waitForSpinner(Instrumentation inst,Activity page,String expected){
        long until=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<until){
            final Spinner[] answer={null};
            inst.runOnMainSync(()->{
                Spinner s=find(page.findViewById(android.R.id.content),Spinner.class);
                if(page.hasWindowFocus()&&s!=null&&s.getWidth()>0&&s.getHeight()>0&&expected.equals(String.valueOf(s.getSelectedItem())))answer[0]=s;
            });
            if(answer[0]!=null){inst.waitForIdleSync();return answer[0];}
            SystemClock.sleep(80);
        }
        fail("Actual spinner selection never reached expected fixture");return null;
    }
    private static Rect awaitOption(UiAutomation auto,String pkg,String expected){
        long until=SystemClock.elapsedRealtime()+8000;
        int windowCount=0;
        while(SystemClock.elapsedRealtime()<until){
            List<AccessibilityWindowInfo> windows=auto.getWindows();windowCount=windows.size();
            for(AccessibilityWindowInfo window:windows){
                if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;
                AccessibilityNodeInfo root=window.getRoot();
                Rect r=findOption(root,pkg,expected);
                if(r!=null)return r;
            }
            // Some Android implementations expose only the active application window.
            Rect active=findOption(auto.getRootInActiveWindow(),pkg,expected);
            if(active!=null)return active;
            SystemClock.sleep(80);
        }
        fail("No exact visible synthetic app popup option; observed window count="+windowCount);return null;
    }
    private static Rect findOption(AccessibilityNodeInfo node,String pkg,String expected){
        if(node==null)return null;
        if(pkg.contentEquals(node.getPackageName()==null?"":node.getPackageName())&&node.isVisibleToUser()
                &&expected.contentEquals(node.getText()==null?"":node.getText())){
            Rect r=new Rect();node.getBoundsInScreen(r);if(r.width()>0&&r.height()>0)return r;
        }
        for(int i=0;i<node.getChildCount();i++){Rect r=findOption(node.getChild(i),pkg,expected);if(r!=null)return r;}
        return null;
    }
    private static void tap(Instrumentation inst,Rect r){
        assertNotNull(r);assertTrue(r.width()>0&&r.height()>0);
        long down=SystemClock.uptimeMillis();
        MotionEvent press=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,r.exactCenterX(),r.exactCenterY(),0);
        press.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(press);}finally{press.recycle();}
        SystemClock.sleep(60); // Ordinary short finger tap duration.
        MotionEvent release=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,r.exactCenterX(),r.exactCenterY(),0);
        release.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(release);}finally{release.recycle();}
        inst.waitForIdleSync();
    }
    private static <T extends View>T find(View v,Class<T> cls){
        if(v==null)return null;if(cls.isInstance(v))return cls.cast(v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){T x=find(g.getChildAt(i),cls);if(x!=null)return x;}}
        return null;
    }
    private static void restoreKeys(SharedPreferences p,java.util.Map<String,?> before,String[] keys){
        SharedPreferences.Editor e=p.edit();for(String k:keys)put(e,k,before.get(k));assertTrue(e.commit());
    }
    private static void restoreAll(SharedPreferences p,java.util.Map<String,?> before){
        SharedPreferences.Editor e=p.edit().clear();for(java.util.Map.Entry<String,?> kv:before.entrySet())put(e,kv.getKey(),kv.getValue());assertTrue(e.commit());
    }
    @SuppressWarnings("unchecked") private static void put(SharedPreferences.Editor e,String k,Object v){
        if(v==null)e.remove(k);else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
        else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);
        else if(v instanceof Float)e.putFloat(k,(Float)v);else if(v instanceof String)e.putString(k,(String)v);
        else if(v instanceof java.util.Set)e.putStringSet(k,new java.util.HashSet<>((java.util.Set<String>)v));
        else throw new AssertionError("Unexpected synthetic preference type");
    }
}
