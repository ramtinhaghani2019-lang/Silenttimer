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
        Set<Activity> fixtureBaseline=NexaNativeLifecycleTestHarness.snapshot(i);Throwable primary=null;
        try{
            assertTrue(limiter.edit().clear().commit());assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic resume QA","","","753196"));
            assertTrue(NexaStore.saveSecuritySettings(c,"753196",true,5,false,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.unlock(c);
            parent=i.startActivitySync(new Intent(c,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            parent=NexaNativeLifecycleTestHarness.awaitFocused(i,ModulesActivity.class,parent,fixtureBaseline,"initial Modules focus",10000);
            final Activity underlying=parent;
            Set<Activity> beforeAsset=NexaNativeLifecycleTestHarness.snapshot(i);
            i.runOnMainSync(()->underlying.startActivity(new Intent(underlying,AssetsActivity.class)));
            old=i.waitForMonitorWithTimeout(asset,10000);assertTrue(old instanceof AssetsActivity);
            i.removeMonitor(asset);asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
            old=NexaNativeLifecycleTestHarness.awaitFocused(i,AssetsActivity.class,old,beforeAsset,"initial Assets focus",10000);
            final AssetsActivity source=(AssetsActivity)old;final Instrumentation.ActivityMonitor reopenedMonitor=asset;
            i.runOnMainSync(()->{View row=find(source.findViewById(android.R.id.content),"سوابق؛ تاریخچه خرید و فروش",View.class);assertNotNull(row);assertTrue(row.performClick());assertEquals(ResumeRoutePolicy.AssetTab.HISTORY,source.captureExpiredRoute().tab);});
            long original=SecurityGate.token();
            // The test changes the PRIVATE elapsed deadline on the isolated process only; no setting or credential change.
            Field session=SecurityGate.class.getDeclaredField("session");session.setAccessible(true);
            Object state=session.get(null);Field deadline=SessionState.class.getDeclaredField("deadline");deadline.setAccessible(true);
            Set<Activity> beforeAuth=NexaNativeLifecycleTestHarness.snapshot(i);
            i.runOnMainSync(()->{try{synchronized(state){deadline.setLong(state,SystemClock.elapsedRealtime()-1);}}catch(IllegalAccessException e){throw new AssertionError(e);}});
            host=i.waitForMonitorWithTimeout(auth,10000);assertTrue(host instanceof ResumeUnlockActivity);
            host=NexaNativeLifecycleTestHarness.awaitFocused(i,ResumeUnlockActivity.class,host,beforeAuth,"expiry authentication focus",10000);final Activity unlock=host;
            i.runOnMainSync(()->{assertFalse(SecurityGate.isUnlocked());assertTrue(source.isFinishing()||source.isDestroyed());assertEquals(0,reopenedMonitor.getHits());});
            i.runOnMainSync(()->{View r=unlock.findViewById(android.R.id.content);EditText pin=(EditText)find(r,null,EditText.class);assertNotNull(pin);Button b=pinButton(r);assertNotNull(b);pin.setText("753196");assertTrue(b.performClick());});
            // ActivityMonitor can return a cached destroyed instance: select the one actual
            // resumed, focused, fresh Activity from lifecycle registry, never the source.
            final AssetsActivity[] current={null};
            try{waitFor(i,()->{
                List<AssetsActivity> live=new ArrayList<>();
                for(Activity candidate:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                    if(candidate instanceof AssetsActivity&&candidate!=source&&resumed(candidate))live.add((AssetsActivity)candidate);
                if(live.size()!=1)return false;
                current[0]=live.get(0);
                return current[0].hasWindowFocus()&&current[0].getWindow().getDecorView().isShown()
                    &&current[0].captureExpiredRoute().tab==ResumeRoutePolicy.AssetTab.HISTORY
                    &&text(current[0].findViewById(android.R.id.content),"سوابق دارایی‌ها",false)!=null
                    &&SecurityGate.token()!=0&&SecurityGate.token()!=original;
            });}catch(AssertionError failed){
                final String[] observed={""};
                i.runOnMainSync(()->observed[0]="current="+(current[0]!=null)
                    +" fresh="+(SecurityGate.token()!=0&&SecurityGate.token()!=original)
                    );
                throw new AssertionError("Expected one new native resumed visible HISTORY: "+observed[0],failed);
            }
            next=current[0];final AssetsActivity reopened=current[0];
            assertNotSame(source,reopened);assertTrue(SecurityGate.token()!=0&&SecurityGate.token()!=original);
            i.runOnMainSync(()->{
                assertTrue(SecurityGate.matches(SecurityGate.token()));
                assertTrue(reopened.hasWindowFocus()&&reopened.getWindow().getDecorView().isShown());
                assertNotNull(text(reopened.findViewById(android.R.id.content),"سوابق دارایی‌ها",false));
                assertEquals(ResumeRoutePolicy.AssetTab.HISTORY,reopened.captureExpiredRoute().tab);
                android.util.Log.i("NexaResumeQA","Fresh native HISTORY, current token, visible focus, source retired="+(source.isFinishing()||source.isDestroyed()));
            });
            // Assets History's actual Back command first returns to overview, then to parent.
            final String[] historyBack={null,null};
            i.runOnMainSync(()->historyBack[0]=ResumeCancelBackDiagnostic.historyState(reopened,underlying));
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            try{waitFor(i,()->{boolean done=resumed(reopened)&&reopened.hasWindowFocus()&&reopened.captureExpiredRoute().tab==ResumeRoutePolicy.AssetTab.OVERVIEW&&text(reopened.findViewById(android.R.id.content),"دارایی‌های من",false)!=null;if(historyBack[1]==null)historyBack[1]=ResumeCancelBackDiagnostic.historyState(reopened,underlying);return done;});}
            catch(AssertionError originalFailure){ResumeCancelBackDiagnostic.historyAttach(originalFailure,i,reopened,underlying,historyBack[0],historyBack[1]);throw originalFailure;}
            ResumeCancelBackDiagnostic.passMetadata("history",historyBack[0],historyBack[1]);
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            waitFor(i,()->resumed(underlying)&&underlying.hasWindowFocus()&&underlying.getWindow().getDecorView().isShown());
            assertTrue(SecurityGate.isUnlocked());
        }catch(Exception|Error failure){primary=failure;throw failure;}finally{
            final Instrumentation.ActivityMonitor finalAsset=asset;
            NexaNativeLifecycleTestHarness.cleanup(primary,
                ()->i.removeMonitor(auth),()->i.removeMonitor(finalAsset),
                ()->NexaNativeLifecycleTestHarness.finishFixtureActivities(i,fixtureBaseline,ResumeUnlockActivity.class,AssetsActivity.class,ModulesActivity.class),
                SecurityGate::lock,()->restore(store,s),()->restore(app,p),()->restore(limiter,l),
                ()->assertFalse(SecurityGate.isAuthenticationInProgress()));
        }
    }
    private static View text(View v,String label,boolean prefix){
        if(v!=null&&v.isShown()&&v instanceof TextView){String t=((TextView)v).getText().toString();if(prefix?t.startsWith(label):t.equals(label))return v;}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=text(g.getChildAt(i),label,prefix);if(r!=null)return r;}}
        return null;
    }
    private static void tap(Activity a,String label,boolean prefix){View v=text(a.findViewById(android.R.id.content),label,prefix);assertNotNull(label,v);assertTrue(v.performClick());}
    // API26: a Back key can first dismiss the Android soft keyboard. A second
    // Back is permitted only after observing the keyboard occupy and then
    // release the same focused window while all retirement/lock guards hold.
    private static int imeFrameState(Activity a){
        View decor=a.getWindow().getDecorView();
        WindowInsets insets=decor.getRootWindowInsets();
        if(insets==null||decor.getHeight()<=0)return -1;
        android.graphics.Rect frame=new android.graphics.Rect();
        decor.getWindowVisibleDisplayFrame(frame);
        int[] xy=new int[2];decor.getLocationOnScreen(xy);
        int gap=xy[1]+decor.getHeight()-frame.bottom;
        int bottom=insets.getSystemWindowInsetBottom(),stable=insets.getStableInsetBottom();
        if(bottom>stable+100&&gap>stable+100)return 1;
        if(bottom==stable&&Math.abs(gap-stable)<=2)return 0;
        return -1;
    }
    private static void waitForModalBack(Instrumentation i,Activity source,Activity unlock,
            Object state,Instrumentation.ActivityMonitor reopen,Context c,String before,
            String[] backState,boolean initialImeVisible){
        long end=SystemClock.elapsedRealtime()+10000;
        boolean seenIme=initialImeVisible;int hidden=0;
        while(SystemClock.elapsedRealtime()<end){
            final int[] sample={-1};
            i.runOnMainSync(()->{
                if(backState[1]==null)backState[1]=ResumeCancelBackDiagnostic.nativeState(source,unlock,state);
                if(unlock.isFinishing()||unlock.isDestroyed()){sample[0]=2;return;}
                // Never send more input on an unexpected window, security
                // change, source revival, data change, or reopening.
                assertFalse(SecurityGate.isUnlocked());
                assertTrue(source.isFinishing()||source.isDestroyed());
                assertFalse(source.getWindow().getDecorView().isShown());
                assertEquals(0,reopen.getHits());
                assertEquals(before,NexaStore.receiptLotsRaw(c));
                if(android.os.Build.VERSION.SDK_INT==26&&resumed(unlock)
                        &&unlock.hasWindowFocus()&&unlock.getWindow().getDecorView().isShown()
                        &&unlock.getCurrentFocus() instanceof EditText
                        &&SecurityGate.isAuthenticationInProgress())
                    sample[0]=imeFrameState(unlock);
            });
            if(sample[0]==2)return;
            if(sample[0]==1){seenIme=true;hidden=0;}
            else if(sample[0]==0&&seenIme){
                if(++hidden>=3){
                    final AtomicBoolean verified=new AtomicBoolean(false);
                    i.runOnMainSync(()->{
                        assertFalse(SecurityGate.isUnlocked());
                        assertTrue(source.isFinishing()||source.isDestroyed());
                        assertFalse(source.getWindow().getDecorView().isShown());
                        assertEquals(0,reopen.getHits());assertEquals(before,NexaStore.receiptLotsRaw(c));
                        verified.set(resumed(unlock)&&unlock.hasWindowFocus()
                            &&unlock.getWindow().getDecorView().isShown()
                            &&unlock.getCurrentFocus() instanceof EditText
                            &&SecurityGate.isAuthenticationInProgress()&&imeFrameState(unlock)==0);
                    });
                    if(verified.get()){
                        android.util.Log.i("NexaBackDiag","modal-ime-dismissal-confirmed[0] visible-then-hidden, locked source retired, same focused PIN window");
                        i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
                        waitFor(i,()->unlock.isFinishing()||unlock.isDestroyed());
                        return;
                    }
                    hidden=0;
                }
            }else{hidden=0;seenIme=false;}
            SystemClock.sleep(70);
        }
        fail("native lifecycle did not reach expected state");
    }
    @Test public void actualExpiredReceiptModalRetiredAndCancelDoesNotReopen() throws Exception{
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        Instrumentation i=InstrumentationRegistry.getInstrumentation();
        SharedPreferences store=c.getSharedPreferences("nexa_store",0),app=AppPrefs.prefs(c),limiter=c.getSharedPreferences("nexa_auth_attempts_v1",0);
        Map<String,?> s=new HashMap<>(store.getAll()),p=new HashMap<>(app.getAll()),l=new HashMap<>(limiter.getAll());
        Activity old=null,host=null;Instrumentation.ActivityMonitor auth=i.addMonitor(ResumeUnlockActivity.class.getName(),null,false),asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
        Set<Activity> fixtureBaseline=NexaNativeLifecycleTestHarness.snapshot(i);Throwable primary=null;
        try{
            assertTrue(limiter.edit().clear().commit());assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic modal QA","","","753196"));assertTrue(NexaStore.saveSecuritySettings(c,"753196",true,5,false,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.unlock(c);
            old=i.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            i.removeMonitor(asset);asset=i.addMonitor(AssetsActivity.class.getName(),null,false);
            old=NexaNativeLifecycleTestHarness.awaitFocused(i,AssetsActivity.class,old,fixtureBaseline,"initial receipt Assets focus",10000);final Activity source=old;String before=NexaStore.receiptLotsRaw(c);
            i.runOnMainSync(()->{tap(source,"ثبت و سوابق خرید مطابق رسید",false);tap(source,"＋ ثبت خرید مطابق رسید",false);tap(source,"تاریخ واقعی معامله:",true);});
            waitFor(i,()->!source.hasWindowFocus()&&resumed(source)); // actual modal owns focus
            Field session=SecurityGate.class.getDeclaredField("session");session.setAccessible(true);Object state=session.get(null);
            Field deadline=SessionState.class.getDeclaredField("deadline");deadline.setAccessible(true);
            Set<Activity> beforeAuth=NexaNativeLifecycleTestHarness.snapshot(i);
            i.runOnMainSync(()->{try{synchronized(state){deadline.setLong(state,SystemClock.elapsedRealtime()-1);}}catch(IllegalAccessException e){throw new AssertionError(e);}});
            host=i.waitForMonitorWithTimeout(auth,10000);assertTrue(host instanceof ResumeUnlockActivity);
            host=NexaNativeLifecycleTestHarness.awaitFocused(i,ResumeUnlockActivity.class,host,beforeAuth,"expiry authentication focus",10000);final Activity unlock=host;
            final String[] backState={null,null};final AtomicBoolean initialIme=new AtomicBoolean(false);
            i.runOnMainSync(()->{assertFalse(SecurityGate.isUnlocked());assertTrue(source.isFinishing()||source.isDestroyed());assertFalse(source.getWindow().getDecorView().isShown());backState[0]=ResumeCancelBackDiagnostic.nativeState(source,unlock,state);initialIme.set(android.os.Build.VERSION.SDK_INT==26&&unlock.getCurrentFocus() instanceof EditText&&imeFrameState(unlock)==1);});
            i.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            try{waitForModalBack(i,source,unlock,state,asset,c,before,backState,initialIme.get());}
            catch(AssertionError original){ResumeCancelBackDiagnostic.attach(original,i,source,unlock,state,backState[0],backState[1]);throw original;}
            ResumeCancelBackDiagnostic.passMetadata("modal",backState[0],backState[1]);
            i.waitForIdleSync();assertFalse(SecurityGate.isUnlocked());assertEquals(before,NexaStore.receiptLotsRaw(c));assertEquals(0,asset.getHits());
        }catch(Exception|Error failure){primary=failure;throw failure;}finally{
            final Instrumentation.ActivityMonitor finalAsset=asset;
            NexaNativeLifecycleTestHarness.cleanup(primary,
                ()->i.removeMonitor(auth),()->i.removeMonitor(finalAsset),
                ()->NexaNativeLifecycleTestHarness.finishFixtureActivities(i,fixtureBaseline,ResumeUnlockActivity.class,AssetsActivity.class),
                SecurityGate::lock,()->restore(store,s),()->restore(app,p),()->restore(limiter,l),
                ()->assertFalse(SecurityGate.isAuthenticationInProgress()));
        }
    }
}
