package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import org.junit.Test;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Actual Main/Unlock lifecycle on a synthetic regression APK/emulator only. PIN substitutes
 * for native biometric hardware which is not enrolled in CI. No Android permission/settings actions. */
public class NexaBiometricLifecycleTest {
    private static final String SYNTHETIC_PIN="642891";
    private static <T extends View> T find(View root,Class<T> cls,String text){
        if(cls.isInstance(root)&&(text==null||root instanceof Button&&text.contentEquals(((Button)root).getText())))return cls.cast(root);
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){T v=find(group.getChildAt(i),cls,text);if(v!=null)return v;}
        }
        return null;
    }
    private static void await(Instrumentation inst,java.util.function.BooleanSupplier condition,String message){
        long end=SystemClock.elapsedRealtime()+9000L;
        while(SystemClock.elapsedRealtime()<end){
            AtomicBoolean yes=new AtomicBoolean();
            inst.runOnMainSync(()->yes.set(condition.getAsBoolean()));
            if(yes.get())return;SystemClock.sleep(70);
        }
        fail(message);
    }
    private static boolean resumed(Activity a){
        return !a.isFinishing()&&!a.isDestroyed()&&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a)==Stage.RESUMED;
    }
    private static UnlockActivity waitUnlock(Instrumentation inst,Instrumentation.ActivityMonitor monitor,Set<Activity> excluded,String phase){
        Activity a=inst.waitForMonitorWithTimeout(monitor,9000L);
        assertTrue("actual UnlockActivity",a instanceof UnlockActivity);
        UnlockActivity page=NexaNativeLifecycleTestHarness.awaitFocused(inst,UnlockActivity.class,a,excluded,phase,9000L);
        inst.runOnMainSync(()->{
            assertTrue(SecurityGate.isAuthenticationInProgress());
            assertEquals(!BuildConfig.NEXA_QA_CAPTURE,(page.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
        });
        return page;
    }
    private static Instrumentation.ActivityMonitor nextUnlock(Instrumentation inst){
        return inst.addMonitor(UnlockActivity.class.getName(),null,false);
    }
    private static void actualPin(Instrumentation inst,UnlockActivity page){
        inst.runOnMainSync(()->{
            View root=page.findViewById(android.R.id.content);
            EditText field=find(root,EditText.class,null);
            Button enter=find(root,Button.class,"ورود امن");if(enter==null)enter=find(root,Button.class,"ورود با PIN");
            assertNotNull(field);assertNotNull(enter);field.setText(SYNTHETIC_PIN);
            assertTrue(enter.performClick());
            // Synchronous in the real click path: old Activity's onDestroy has not yet run.
            assertTrue(SecurityGate.isUnlocked());
            assertFalse("owner released before activity result/onDestroy",SecurityGate.isAuthenticationInProgress());
        });
    }
    private static void assertHomeHidden(Instrumentation inst,MainActivity home){
        inst.runOnMainSync(()->{
            assertFalse(home.isFinishing());assertTrue(home.waitingForSecurityUnlock());
            assertEquals(View.INVISIBLE,home.getWindow().getDecorView().getVisibility());
            assertFalse(SecurityGate.isUnlocked());
        });
    }
    private static void waitHome(Instrumentation inst,MainActivity home){
        await(inst,()->resumed(home)&&!home.waitingForSecurityUnlock()
            &&home.getWindow().getDecorView().getVisibility()==View.VISIBLE&&SecurityGate.isUnlocked(),"legitimate unlock did not return to home");
    }
    private static void restore(SharedPreferences prefs,Map<String,?> snapshot){
        SharedPreferences.Editor e=prefs.edit().clear();
        for(Map.Entry<String,?> x:snapshot.entrySet()){
            Object v=x.getValue();String k=x.getKey();
            if(v instanceof String)e.putString(k,(String)v);
            else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
            else if(v instanceof Integer)e.putInt(k,(Integer)v);
            else if(v instanceof Long)e.putLong(k,(Long)v);
            else if(v instanceof Float)e.putFloat(k,(Float)v);
            else if(v instanceof Set)e.putStringSet(k,(Set<String>)v);
        }
        assertTrue(e.commit());
    }
    private static void moveToLauncher(Instrumentation inst,MainActivity home){
        inst.runOnMainSync(()->home.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
        await(inst,()->ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(home)==Stage.STOPPED,
            "home did not background");
    }
    private static void returnToHome(Instrumentation inst,MainActivity home){
        inst.runOnMainSync(()->home.startActivity(new Intent(home,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)));
    }
    @Test public void actualRepeatedHomeReturnRecreatesUnlockAndDoesNotExitAfterSuccess()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        assertTrue("synthetic regression package only",c.getPackageName().endsWith(".regression"));
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertFalse("no competing auth in fixture",SecurityGate.isAuthenticationInProgress());
        SharedPreferences store=c.getSharedPreferences("nexa_store",0),app=AppPrefs.prefs(c),limiter=c.getSharedPreferences("nexa_auth_attempts_v1",0);
        Map<String,?> s=new HashMap<>(store.getAll()),p=new HashMap<>(app.getAll()),l=new HashMap<>(limiter.getAll());
        MainActivity home=null;UnlockActivity unlocking=null;
        ArrayList<Instrumentation.ActivityMonitor> extra=new ArrayList<>();
        Set<Activity> fixtureBaseline=NexaNativeLifecycleTestHarness.snapshot(inst);Throwable primary=null;
        try{
            // Synthetic test-only account/PIN. No native device credential or biometric enrollment.
            assertTrue(limiter.edit().clear().commit());
            assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic lifecycle QA","","",SYNTHETIC_PIN));
            assertTrue(NexaStore.saveSecuritySettings(c,SYNTHETIC_PIN,true,5,true,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.lock();
            Instrumentation.ActivityMonitor first=nextUnlock(inst);extra.add(first);
            home=(MainActivity)inst.startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            unlocking=waitUnlock(inst,first,fixtureBaseline,"initial home authentication focus");assertHomeHidden(inst,home);
            final MainActivity original=home;
            inst.runOnMainSync(()->{
                Bundle out=new Bundle();inst.callActivityOnSaveInstanceState(original,out);
                assertTrue("outstanding child belongs to recreated parent",out.getBoolean("nexa_main_unlock_pending"));
            });
            Instrumentation.ActivityMonitor recreated=nextUnlock(inst);extra.add(recreated);
            Set<Activity> beforeRecreate=NexaNativeLifecycleTestHarness.snapshot(inst);
            final UnlockActivity old=unlocking;inst.runOnMainSync(old::recreate);
            unlocking=waitUnlock(inst,recreated,beforeRecreate,"recreated authentication focus");assertNotSame(old,unlocking);assertHomeHidden(inst,home);
            actualPin(inst,unlocking);unlocking=null;waitHome(inst,home);
            // Twice simulate leaving for another app and expiry (process-local lock, no timer/settings change).
            for(int round=0;round<2;round++){
                moveToLauncher(inst,home);inst.runOnMainSync(SecurityGate::lock);
                Instrumentation.ActivityMonitor returning=nextUnlock(inst);extra.add(returning);
                Set<Activity> beforeReturn=NexaNativeLifecycleTestHarness.snapshot(inst);
                returnToHome(inst,home);
                unlocking=waitUnlock(inst,returning,beforeReturn,"background return authentication focus");assertHomeHidden(inst,home);
                Instrumentation.ActivityMonitor duplicate=nextUnlock(inst);extra.add(duplicate);
                final MainActivity h=home;inst.runOnMainSync(()->{h.requestSecurityUnlock();h.requestSecurityUnlock();});
                SystemClock.sleep(300);assertEquals("duplicate request suppressed",0,duplicate.getHits());inst.removeMonitor(duplicate);
                actualPin(inst,unlocking);unlocking=null;waitHome(inst,home);
            }
            // Foreground expiry: global tick must hide+prompt home, not finish it.
            Instrumentation.ActivityMonitor expiring=nextUnlock(inst);extra.add(expiring);
            Set<Activity> beforeExpiry=NexaNativeLifecycleTestHarness.snapshot(inst);
            inst.runOnMainSync(SecurityGate::lock);
            unlocking=waitUnlock(inst,expiring,beforeExpiry,"foreground expiry authentication focus");assertHomeHidden(inst,home);
            // Explicit cancel retains legacy fail-closed exit semantics.
            final UnlockActivity canceled=unlocking;inst.runOnMainSync(canceled::finish);unlocking=null;
            final MainActivity finishHome=home;
            await(inst,()->finishHome.isFinishing()||finishHome.isDestroyed(),"cancel unexpectedly revealed home");
            assertFalse(SecurityGate.isUnlocked());
        }catch(Exception|Error failure){primary=failure;throw failure;}finally{
            ArrayList<Runnable> cleanup=new ArrayList<>();
            for(Instrumentation.ActivityMonitor monitor:extra)cleanup.add(()->inst.removeMonitor(monitor));
            cleanup.add(()->NexaNativeLifecycleTestHarness.finishFixtureActivities(inst,fixtureBaseline,UnlockActivity.class,MainActivity.class));
            cleanup.add(SecurityGate::lock);cleanup.add(()->restore(store,s));cleanup.add(()->restore(app,p));
            cleanup.add(()->restore(limiter,l));cleanup.add(()->assertFalse(SecurityGate.isAuthenticationInProgress()));
            NexaNativeLifecycleTestHarness.cleanup(primary,cleanup.toArray(new Runnable[0]));
        }
    }
}
