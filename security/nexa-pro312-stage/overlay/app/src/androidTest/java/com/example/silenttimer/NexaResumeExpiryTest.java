package com.example.silenttimer;
import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import org.junit.Test;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Regression-package native route test; synthetic PIN, test-only elapsed deadline injection. */
public class NexaResumeExpiryTest {
    private static View find(View v,String desc,Class<?> kind){
        if(v!=null&&v.isShown()&&kind.isInstance(v)&&(desc==null||desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),desc,kind);if(r!=null)return r;}}
        return null;
    }
    private static Button pinButton(View v){
        if(v instanceof Button&&v.isShown()&&("ورود امن".contentEquals(((Button)v).getText())||"ورود با PIN".contentEquals(((Button)v).getText())))return (Button)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button r=pinButton(g.getChildAt(i));if(r!=null)return r;}}
        return null;
    }
    private static void waitFor(Instrumentation i,java.util.function.BooleanSupplier check){
        long end=SystemClock.elapsedRealtime()+10000;
        while(SystemClock.elapsedRealtime()<end){AtomicBoolean b=new AtomicBoolean();i.runOnMainSync(()->b.set(check.getAsBoolean()));if(b.get())return;SystemClock.sleep(70);}
        fail("native lifecycle did not reach expected state");
    }
    private static boolean resumed(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed()&&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a)==Stage.RESUMED;}
    @SuppressWarnings("unchecked") private static void restore(SharedPreferences prefs,Map<String,?> snapshot){
        SharedPreferences.Editor e=prefs.edit().clear();
        for(Map.Entry<String,?> x:snapshot.entrySet()){Object v=x.getValue();String k=x.getKey();if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Float)e.putFloat(k,(Float)v);else if(v instanceof Set)e.putStringSet(k,(Set<String>)v);}
        assertTrue(e.commit());
    }
    @Test public void actualExpiredAssetsHistoryReturnsOnlyAfterPin() throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        assertTrue(c.getPackageName().endsWith(".regression"));
        Instrumentation i=InstrumentationRegistry.getInstrumentation();
        SharedPreferences store=c.getSharedPreferences("nexa_store",0),app=AppPrefs.prefs(c),limiter=c.getSharedPreferences("nexa_auth_attempts_v1",0);
        Map<String,?> s=new HashMap<>(store.getAll()),p=new HashMap<>(app.getAll()),l=new HashMap<>(limiter.getAll());
        Activity parent=null,old=null,host=null,next=null;Instrumentation.ActivityMonitor auth=i.addMonitor(ResumeUnlockActivity.class.getName(),null,false),asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
        try{
            assertTrue(limiter.edit().clear().commit());assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic resume QA","","","753196"));
            assertTrue(NexaStore.saveSecuritySettings(c,"753196",true,5,false,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.unlock(c);
            i.runOnMainSync(NexaResumeCoordinator::resetDiagnostic);
            parent=i.startActivitySync(new Intent(c,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            final Activity underlying=parent;waitFor(i,()->resumed(underlying)&&underlying.hasWindowFocus());
            i.runOnMainSync(()->underlying.startActivity(new Intent(underlying,AssetsActivity.class)));
            old=i.waitForMonitorWithTimeout(asset,10000);assertTrue(old instanceof AssetsActivity);
            i.removeMonitor(asset);asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
            final AssetsActivity source=(AssetsActivity)old;final Instrumentation.ActivityMonitor reopenedMonitor=asset;
            waitFor(i,()->resumed(source)&&source.hasWindowFocus());
            i.runOnMainSync(()->{View row=find(source.findViewById(android.R.id.content),"سوابق؛ تاریخچه خرید و فروش",View.class);assertNotNull(row);assertTrue(row.performClick());assertEquals(ResumeRoutePolicy.AssetTab.HISTORY,source.captureExpiredRoute().tab);});
            long original=SecurityGate.token();
            // The test changes the PRIVATE elapsed deadline on the isolated process only; no setting or credential change.
            Field session=SecurityGate.class.getDeclaredField("session");session.setAccessible(true);
            Object state=session.get(null);Field deadline=SessionState.class.getDeclaredField("deadline");deadline.setAccessible(true);
            i.runOnMainSync(()->{try{synchronized(state){deadline.setLong(state,SystemClock.elapsedRealtime()-1);}}catch(IllegalAccessException e){throw new AssertionError(e);}});
            host=i.waitForMonitorWithTimeout(auth,10000);assertTrue(host instanceof ResumeUnlockActivity);final Activity unlock=host;
            waitFor(i,()->resumed(unlock)&&unlock.hasWindowFocus());
            i.runOnMainSync(()->{assertFalse(SecurityGate.isUnlocked());assertTrue(source.isFinishing()||source.isDestroyed());assertEquals(0,reopenedMonitor.getHits());});
            i.runOnMainSync(()->{View r=unlock.findViewById(android.R.id.content);EditText pin=(EditText)find(r,null,EditText.class);assertNotNull(pin);Button b=pinButton(r);assertNotNull(b);pin.setText("753196");assertTrue(b.performClick());});
            next=i.waitForMonitorWithTimeout(asset,10000);assertTrue(next instanceof AssetsActivity);final AssetsActivity reopened=(AssetsActivity)next;
            try{waitFor(i,()->resumed(reopened)&&reopened.captureExpiredRoute().tab==ResumeRoutePolicy.AssetTab.HISTORY);}
            catch(AssertionError failed){
                final String[] observed={""};
                i.runOnMainSync(()->observed[0]="stage="+ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(reopened)
                    +" finishing="+reopened.isFinishing()+" destroyed="+reopened.isDestroyed()+" focus="+reopened.hasWindowFocus()
                    +" decor="+reopened.getWindow().getDecorView().isShown()+" tab="+reopened.captureExpiredRoute().tab
                    +" fresh="+(SecurityGate.token()!=0&&SecurityGate.token()!=original)+" trace="+NexaResumeCoordinator.diagnosticSnapshot());
                throw new AssertionError("Expected new resumed HISTORY: "+observed[0],failed);
            }
            assertNotSame(source,reopened);assertTrue(SecurityGate.token()!=0&&SecurityGate.token()!=original);
            assertEquals(1,asset.getHits());
            // Assets History's actual Back command first returns to overview, then to parent.
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            waitFor(i,()->resumed(reopened)&&reopened.captureExpiredRoute().tab==ResumeRoutePolicy.AssetTab.OVERVIEW);
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            waitFor(i,()->resumed(underlying)&&underlying.hasWindowFocus()&&underlying.getWindow().getDecorView().isShown());
            assertTrue(SecurityGate.isUnlocked());
        }finally{
            i.removeMonitor(auth);i.removeMonitor(asset);for(Activity a:new Activity[]{next,host,old,parent})if(a!=null)i.runOnMainSync(a::finish);
            i.waitForIdleSync();SecurityGate.lock();restore(store,s);restore(app,p);restore(limiter,l);
        }
    }
    private static View text(View v,String label,boolean prefix){
        if(v!=null&&v.isShown()&&v instanceof TextView){String t=((TextView)v).getText().toString();if(prefix?t.startsWith(label):t.equals(label))return v;}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=text(g.getChildAt(i),label,prefix);if(r!=null)return r;}}
        return null;
    }
    private static void tap(Activity a,String label,boolean prefix){View v=text(a.findViewById(android.R.id.content),label,prefix);assertNotNull(label,v);assertTrue(v.performClick());}
    @Test public void actualExpiredReceiptModalRetiredAndCancelDoesNotReopen() throws Exception{
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        Instrumentation i=InstrumentationRegistry.getInstrumentation();
        SharedPreferences store=c.getSharedPreferences("nexa_store",0),app=AppPrefs.prefs(c),limiter=c.getSharedPreferences("nexa_auth_attempts_v1",0);
        Map<String,?> s=new HashMap<>(store.getAll()),p=new HashMap<>(app.getAll()),l=new HashMap<>(limiter.getAll());
        Activity old=null,host=null;Instrumentation.ActivityMonitor auth=i.addMonitor(ResumeUnlockActivity.class.getName(),null,false),asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
        try{
            assertTrue(limiter.edit().clear().commit());assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic modal QA","","","753196"));assertTrue(NexaStore.saveSecuritySettings(c,"753196",true,5,false,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.unlock(c);
            old=i.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            i.removeMonitor(asset);asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
            final Activity source=old;waitFor(i,()->resumed(source)&&source.hasWindowFocus());String before=NexaStore.receiptLotsRaw(c);
            i.runOnMainSync(()->{tap(source,"ثبت و سوابق خرید مطابق رسید",false);tap(source,"＋ ثبت خرید مطابق رسید",false);tap(source,"تاریخ واقعی معامله:",true);});
            waitFor(i,()->!source.hasWindowFocus()&&resumed(source)); // actual modal owns focus
            Field session=SecurityGate.class.getDeclaredField("session");session.setAccessible(true);Object state=session.get(null);
            Field deadline=SessionState.class.getDeclaredField("deadline");deadline.setAccessible(true);
            i.runOnMainSync(()->{try{synchronized(state){deadline.setLong(state,SystemClock.elapsedRealtime()-1);}}catch(IllegalAccessException e){throw new AssertionError(e);}});
            host=i.waitForMonitorWithTimeout(auth,10000);assertTrue(host instanceof ResumeUnlockActivity);final Activity unlock=host;
            waitFor(i,()->resumed(unlock)&&unlock.hasWindowFocus());
            i.runOnMainSync(()->{assertFalse(SecurityGate.isUnlocked());assertTrue(source.isFinishing()||source.isDestroyed());assertFalse(source.getWindow().getDecorView().isShown());});
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);waitFor(i,()->unlock.isFinishing()||unlock.isDestroyed());
            i.waitForIdleSync();assertFalse(SecurityGate.isUnlocked());assertEquals(before,NexaStore.receiptLotsRaw(c));assertEquals(0,asset.getHits());
        }finally{
            i.removeMonitor(auth);i.removeMonitor(asset);for(Activity a:new Activity[]{host,old})if(a!=null)i.runOnMainSync(a::finish);
            i.waitForIdleSync();SecurityGate.lock();restore(store,s);restore(app,p);restore(limiter,l);
        }
    }
}
