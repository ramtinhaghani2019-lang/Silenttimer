package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import static org.junit.Assert.*;

/** Disposable synthetic test only. Never substitutes accessibility visibility for actual native focus. */
final class NexaNativeLifecycleTestHarness {
    private NexaNativeLifecycleTestHarness(){}
    static Set<Activity> snapshot(Instrumentation i){
        Set<Activity> result=Collections.newSetFromMap(new IdentityHashMap<>());
        i.runOnMainSync(()->{
            for(Stage s:Stage.values())if(s!=Stage.DESTROYED)
                result.addAll(ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(s));
        });
        return result;
    }
    static boolean resumed(Activity a){
        return a!=null&&!a.isFinishing()&&!a.isDestroyed()
            &&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a)==Stage.RESUMED;
    }
    static String describe(Instrumentation i,Activity sample,String phase){
        final String[] observed={""};
        i.runOnMainSync(()->{
            StringBuilder states=new StringBuilder();
            for(Stage s:Stage.values())if(s!=Stage.DESTROYED)
                for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(s)){
                    View v=a.getWindow()==null?null:a.getWindow().getDecorView();
                    states.append(a.getClass().getSimpleName()).append(" stage=").append(s)
                        .append(" sample=").append(a==sample).append(" focus=").append(a.hasWindowFocus())
                        .append(" shown=").append(v!=null&&v.isShown()).append(" visibility=").append(v==null?-1:v.getVisibility())
                        .append(" finishing=").append(a.isFinishing()).append(';');
                }
            if(sample!=null)states.append("sampleStage=").append(ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(sample));
            observed[0]=states.toString();
        });
        Context c=i.getTargetContext();PowerManager p=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
        KeyguardManager k=(KeyguardManager)c.getSystemService(Context.KEYGUARD_SERVICE);
        String active="unavailable";
        try{AccessibilityNodeInfo root=i.getUiAutomation().getRootInActiveWindow();if(root!=null){active=String.valueOf(root.getPackageName());root.recycle();}}
        catch(RuntimeException ignored){}
        return phase+"; "+observed[0]+"; activePackage="+active+" interactive="+(p!=null&&p.isInteractive())
            +" keyguard="+(k!=null&&k.isKeyguardLocked())+" unlocked="+SecurityGate.isUnlocked()
            +" authentication="+SecurityGate.isAuthenticationInProgress();
    }
    static <T extends Activity> T awaitFocused(Instrumentation i,Class<T> cls,Activity sample,Set<Activity> excluded,String phase,long timeout){
        final Activity[] current={null};long end=SystemClock.elapsedRealtime()+timeout;
        while(SystemClock.elapsedRealtime()<end){
            i.runOnMainSync(()->{
                ArrayList<Activity> live=new ArrayList<>();
                for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                    if(a.getClass()==cls&&!excluded.contains(a)&&resumed(a))live.add(a);
                current[0]=live.size()==1&&live.get(0).hasWindowFocus()&&live.get(0).getWindow().getDecorView().isShown()?live.get(0):null;
            });
            if(current[0]!=null){
                final Activity candidate=current[0];i.waitForIdleSync();
                final boolean[] still={false};i.runOnMainSync(()->still[0]=resumed(candidate)&&candidate.hasWindowFocus()&&candidate.getWindow().getDecorView().isShown());
                if(still[0])return cls.cast(candidate);
            }
            SystemClock.sleep(70);
        }
        fail(describe(i,sample,phase));return null;
    }
    /** Attempt every independent synthetic cleanup even if an earlier step failed.
     * Report first cleanup failure when test passed, otherwise retain original failure. */
    static void cleanup(Throwable primary,Runnable... steps){
        Throwable failure=primary;
        for(Runnable step:steps){
            try{step.run();}
            catch(RuntimeException|Error next){
                if(failure==null)failure=next;
                else if(failure!=next)failure.addSuppressed(next);
            }
        }
        if(primary==null&&failure!=null){
            if(failure instanceof RuntimeException)throw (RuntimeException)failure;
            throw (Error)failure;
        }
    }
    static void finishFixtureActivities(Instrumentation i,Set<Activity> baseline,Class<?>... classes){
        Set<Activity> requested=Collections.newSetFromMap(new IdentityHashMap<>());
        long end=SystemClock.elapsedRealtime()+3000L;
        while(SystemClock.elapsedRealtime()<end){
            Set<Activity> live=snapshot(i);final boolean[] outstanding={false};
            i.runOnMainSync(()->{
                // Authentication child first: finish() releases its actual owned authentication attempt.
                for(Class<?> cls:classes)for(Activity a:live)if(!baseline.contains(a)&&a.getClass()==cls&&!a.isDestroyed()){
                    outstanding[0]=true;
                    if(!a.isFinishing()&&requested.add(a))a.finish();
                }
            });
            i.waitForIdleSync();if(!outstanding[0])return;SystemClock.sleep(70);
        }
        fail(describe(i,null,"fixture Activity cleanup did not finish"));
    }
}
