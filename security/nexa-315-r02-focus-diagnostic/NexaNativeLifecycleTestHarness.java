package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.PowerManager;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    // Actual system metadata only; never read accessibility text/contentDescription,
    // type PIN, capture screenshot, change settings, or dismiss an Android window.
    private static String identifier(CharSequence raw){
        return raw!=null&&raw.length()<=160&&raw.toString().matches("[A-Za-z0-9._:/$-]+")?raw.toString():"none";
    }
    private static String titleHash(String title){
        try{
            byte[] d=MessageDigest.getInstance("SHA-256").digest(title.getBytes(StandardCharsets.UTF_8));
            StringBuilder b=new StringBuilder();for(byte x:d)b.append(String.format(Locale.US,"%02x",x&255));return b.substring(0,20);
        }catch(Exception unavailable){return "unavailable";}
    }
    private static String match(Pattern pattern,String input){
        Matcher m=pattern.matcher(input);return m.find()?m.group(1):"none";
    }
    private static final Pattern WINDOW=Pattern.compile("Window\\{([0-9a-f]+)\\s+u[0-9]+\\s+([^}]+)\\}");
    private static final Pattern COMPONENT=Pattern.compile("((?:android|com\\.[A-Za-z0-9_.]+)/(?:[A-Za-z0-9_.$]+))");
    private static final Pattern OWNER=Pattern.compile("mOwnerUid=([0-9]+)");
    private static final Pattern TYPE=Pattern.compile("\\bty=([A-Za-z0-9_-]+)");
    private static String windowRef(String raw){
        Matcher m=WINDOW.matcher(raw);
        if(!m.find())return raw.trim().endsWith("=null")?"null":"component="+match(COMPONENT,raw);
        String title=m.group(2);
        // Unknown window titles are only hashed, never returned as text.
        return "id="+m.group(1)+",component="+match(COMPONENT,title)+",titleHash="+titleHash(title);
    }
    private static String readSelectedDumpsys(UiAutomation automation){
        ArrayList<String> selected=new ArrayList<>();java.util.Set<String> selectedIds=new java.util.LinkedHashSet<>();String focus="none";
        java.util.Map<String,String> owners=new java.util.HashMap<>(),types=new java.util.HashMap<>();
        String current="none";
        try(ParcelFileDescriptor.AutoCloseInputStream stream=new ParcelFileDescriptor.AutoCloseInputStream(
                automation.executeShellCommand("dumpsys -t 4 window"));
            BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            int lines=0,chars=0;String line;
            while(lines++<8192&&chars<300000&&(line=reader.readLine())!=null){
                chars+=line.length();String t=line.trim();
                if(t.startsWith("Window #")){
                    Matcher w=WINDOW.matcher(t);current=w.find()?w.group(1):"none";
                }
                if(!"none".equals(current)){
                    String owner=match(OWNER,t),type=match(TYPE,t);
                    if(!"none".equals(owner))owners.putIfAbsent(current,owner);
                    if(!"none".equals(type))types.putIfAbsent(current,type);
                }
                for(String k:new String[]{"mCurrentFocus=","mFocusedApp=","mInputMethodTarget=","mInputMethodWindow=","mFocusedWindow=","mObscuringWindow="}){
                    if(!t.startsWith(k))continue;
                    if(selected.size()<24){selected.add(k+windowRef(t));String id=match(WINDOW,t);if(!"none".equals(id))selectedIds.add(id);}
                    if(k.equals("mCurrentFocus="))focus=match(WINDOW,t);
                }
                if(t.startsWith("mTopFocusedDisplayId=")&&selected.size()<24)
                    selected.add("mTopFocusedDisplayId="+match(Pattern.compile("mTopFocusedDisplayId=([0-9]+)"),t));
            }
        }catch(Exception unavailable){selected.add("dumpsysStatus="+unavailable.getClass().getSimpleName());}
        ArrayList<String> identities=new ArrayList<>();
        for(String id:selectedIds)identities.add("id="+id+",ownerUid="+owners.getOrDefault(id,"none")+",type="+types.getOrDefault(id,"none"));
        return selected.toString()+"; selectedWindowIdentities="+identities+"; lastFocusId="+focus
                +"; lastFocusOwnerUid="+owners.getOrDefault(focus,"none")+"; lastFocusType="+types.getOrDefault(focus,"none");
    }
    private static String boundedProbe(java.util.concurrent.Callable<String> call,long ms,String name){
        java.util.concurrent.FutureTask<String> task=new java.util.concurrent.FutureTask<>(call);
        Thread reader=new Thread(task,name);reader.setDaemon(true);reader.start();
        try{return task.get(ms,java.util.concurrent.TimeUnit.MILLISECONDS);}
        catch(InterruptedException stopped){task.cancel(true);Thread.currentThread().interrupt();return "unavailable=InterruptedException";}
        catch(Exception unavailable){task.cancel(true);return "unavailable="+unavailable.getClass().getSimpleName();}
    }
    private static String failureWindowMetadata(Instrumentation i){
        // The native deadline has already failed. This never changes the focus verdict or issues input.
        try{
            String shell=boundedProbe(()->readSelectedDumpsys(i.getUiAutomation()),5000,"NexaSyntheticWindowShell");
            String a11y=boundedProbe(()->readAccessibilityMetadata(i.getUiAutomation()),800,"NexaSyntheticWindowA11y");
            return "selectedDumpsys="+shell+"; accessibility="+a11y;
        }catch(RuntimeException|AssertionError|LinkageError unavailable){return "windowMetadataStatus="+unavailable.getClass().getSimpleName();}
    }
    private static String readAccessibilityMetadata(UiAutomation automation){
        StringBuilder out=new StringBuilder();
        try{
            AccessibilityNodeInfo root=automation.getRootInActiveWindow();
            if(root!=null){
                out.append("activePackage=").append(identifier(root.getPackageName())).append("; activeClass=")
                    .append(identifier(root.getClassName())).append("; activeWindowId=").append(root.getWindowId()).append("; activeResource=").append(identifier(root.getViewIdResourceName()));
                AccessibilityWindowInfo win=root.getWindow();
                if(win!=null){out.append("; activeWindowType=").append(win.getType()).append("; activeWindowFocused=").append(win.isFocused());win.recycle();}
                // Resource identifiers and widget classes only for Android system roots,
                // bounded nodes, no text/title/contentDescription of any widget.
                String pkg=identifier(root.getPackageName());
                if("android".equals(pkg)||pkg.startsWith("com.android.")){
                    ArrayList<AccessibilityNodeInfo> q=new ArrayList<>();q.add(root);
                    int at=0;while(at<q.size()&&at<40){
                        AccessibilityNodeInfo node=q.get(at++);
                        out.append("; systemNode=").append(identifier(node.getClassName())).append('/').append(identifier(node.getViewIdResourceName()));
                        for(int n=0;n<node.getChildCount()&&q.size()<40;n++){
                            AccessibilityNodeInfo child=node.getChild(n);if(child!=null)q.add(child);
                        }
                    }
                    for(int n=1;n<q.size();n++)q.get(n).recycle();
                }
                root.recycle();
            }else out.append("activePackage=unavailable");
            List<AccessibilityWindowInfo> windows=automation.getWindows();int n=0;
            if(windows!=null)for(AccessibilityWindowInfo win:windows){
                if(n++<16){
                    out.append("; windowId=").append(win.getId()).append(",windowType=").append(win.getType()).append(",focused=").append(win.isFocused()).append(",active=").append(win.isActive());
                    AccessibilityNodeInfo w=win.getRoot();if(w!=null){out.append(",pkg=").append(identifier(w.getPackageName())).append(",class=").append(identifier(w.getClassName())).append(",res=").append(identifier(w.getViewIdResourceName()));w.recycle();}
                }
                win.recycle();
            }
        }catch(RuntimeException unavailable){out.append("; accessibilityStatus=").append(unavailable.getClass().getSimpleName());}
        return out.toString();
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
        String primary=describe(i,sample,phase);
        fail(primary+"; NEXA_FOCUS_WINDOW_METADATA "+failureWindowMetadata(i));return null;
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
