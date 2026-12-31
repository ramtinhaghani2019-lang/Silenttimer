package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Test-only metadata for one actual API26 Back after receipt source retirement. */
final class ResumeCancelBackDiagnostic {
    private static boolean eligible(Activity source,Activity unlock){
        return Build.VERSION.SDK_INT==26&&source!=null&&unlock!=null
            &&"com.example.silenttimer.regression".equals(unlock.getPackageName())
            &&source.getClass()==AssetsActivity.class&&unlock.getClass()==ResumeUnlockActivity.class;
    }
    private static String activity(Activity a){
        View decor=a.getWindow()==null?null:a.getWindow().getDecorView();
        String stage="unavailable";
        try{stage=String.valueOf(ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a));}catch(RuntimeException ignored){}
        return a.getClass().getSimpleName()+",stage="+stage+",focus="+a.hasWindowFocus()
            +",shown="+(decor!=null&&decor.isShown())+",finishing="+a.isFinishing()+",destroyed="+a.isDestroyed();
    }
    /** Called only on main in existing test snapshot/predicate; no input or auth mutation. */
    static String nativeState(Activity source,Activity unlock,Object session){
        if(!eligible(source,unlock))return "not-applicable";
        try{
            View decor=unlock.getWindow().getDecorView();Rect visible=new Rect();
            decor.getWindowVisibleDisplayFrame(visible);int[] origin=new int[2];decor.getLocationOnScreen(origin);
            WindowInsets insets=decor.getRootWindowInsets();View focused=unlock.getCurrentFocus();
            String raw="unavailable",deadline="unavailable";
            if(session!=null&&session.getClass()==SessionState.class){
                java.lang.reflect.Field u=SessionState.class.getDeclaredField("unlocked"),d=SessionState.class.getDeclaredField("deadline");
                u.setAccessible(true);d.setAccessible(true);
                synchronized(session){raw=String.valueOf(u.getBoolean(session));deadline=String.valueOf(d.getLong(session)>SystemClock.elapsedRealtime());}
            }
            return "source="+activity(source)+"; unlock="+activity(unlock)+"; decorSize="+decor.getWidth()+"x"+decor.getHeight()
                +"; decorOrigin="+origin[0]+","+origin[1]+"; visibleFrame="+visible.toShortString()
                +"; systemBottom="+(insets==null?-1:insets.getSystemWindowInsetBottom())
                +"; stableBottom="+(insets==null?-1:insets.getStableInsetBottom())
                +"; focusedClass="+(focused==null?"none":identifier(focused.getClass().getName()))
                +"; focusedEditText="+(focused instanceof EditText)+"; focusedShown="+(focused!=null&&focused.isShown())
                +"; authInProgress="+SecurityGate.isAuthenticationInProgress()+"; rawUnlocked="+raw+"; deadlineFuture="+deadline;
        }catch(Exception|AssertionError|LinkageError unavailable){return "nativeUnavailable="+unavailable.getClass().getSimpleName();}
    }
    private static String finalNative(Activity source,Activity unlock,Object session){
        Handler h=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);
        String[] result={"nativeUnavailable=timeout"};
        Runnable read=()->{try{result[0]=nativeState(source,unlock,session);}finally{done.countDown();}};
        try{if(!h.post(read))return "nativeUnavailable=post";if(!done.await(300,TimeUnit.MILLISECONDS)){h.removeCallbacks(read);return result[0];}return result[0];}
        catch(InterruptedException stopped){h.removeCallbacks(read);Thread.currentThread().interrupt();return "nativeUnavailable=interrupted";}
        catch(RuntimeException|AssertionError|LinkageError unavailable){return "nativeUnavailable="+unavailable.getClass().getSimpleName();}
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
    private static final Pattern IME_FLAG=Pattern.compile("\\b(mInputShown|mShowRequested|mShowExplicitlyRequested|mShowForced|mImeWindowVis|mWindowVisible|mInputViewShown)=((?:true|false|0x[0-9a-fA-F]+|[0-9]+))\\b");
    private static String readInputMethod(UiAutomation automation){
        ArrayList<String> values=new ArrayList<>();
        try(ParcelFileDescriptor.AutoCloseInputStream stream=new ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("dumpsys -t 2 input_method"));
            BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            int lines=0,chars=0;String line;
            while(lines++<2048&&chars<100000&&(line=reader.readLine())!=null){
                chars+=line.length();Matcher flag=IME_FLAG.matcher(line);
                while(flag.find()&&values.size()<24)values.add(flag.group(1)+"="+flag.group(2));
            }
        }catch(Exception unavailable){values.add("status="+unavailable.getClass().getSimpleName());}
        return values.toString();
    }
    private static String bounded(java.util.concurrent.Callable<String> call,long ms,String name){
        FutureTask<String> task=new FutureTask<>(call);Thread t=new Thread(task,name);t.setDaemon(true);t.start();
        try{return task.get(ms,TimeUnit.MILLISECONDS);}
        catch(InterruptedException stopped){task.cancel(true);Thread.currentThread().interrupt();return "unavailable=InterruptedException";}
        catch(Exception unavailable){task.cancel(true);return "unavailable="+unavailable.getClass().getSimpleName();}
    }
    static void attach(AssertionError original,Instrumentation i,Activity source,Activity unlock,Object session,String before,String first){
        if(!eligible(source,unlock))return;
        try{
            String finalState=finalNative(source,unlock,session);
            String window=bounded(()->readSelectedDumpsys(i.getUiAutomation()),5000,"NexaResumeBackWindow");
            String ime=bounded(()->readInputMethod(i.getUiAutomation()),3000,"NexaResumeBackIme");
            String metadata="NEXA_RESUME_BACK_DIAGNOSTIC before={"+before+"}; firstPoll={"+first+"}; timeout={"+finalState+"}; window="+window+"; ime="+ime;
            emit("modal-failed",metadata);
            original.addSuppressed(new AssertionError(metadata));
        }catch(RuntimeException|AssertionError|LinkageError unavailable){
            String message="NEXA_RESUME_BACK_DIAGNOSTIC unavailable="+unavailable.getClass().getSimpleName();
            emit("modal-unavailable",message);
            original.addSuppressed(new AssertionError(message));
        }
    }

    private static boolean eligibleHistory(AssetsActivity assets,Activity parent){
        return Build.VERSION.SDK_INT==26&&assets!=null&&parent!=null
            &&"com.example.silenttimer.regression".equals(assets.getPackageName())
            &&assets.getClass()==AssetsActivity.class&&parent.getClass()==ModulesActivity.class;
    }
    static String historyState(AssetsActivity assets,Activity parent){
        if(!eligibleHistory(assets,parent))return "not-applicable";
        try{
            View decor=assets.getWindow().getDecorView();Rect visible=new Rect();
            decor.getWindowVisibleDisplayFrame(visible);int[] origin=new int[2];decor.getLocationOnScreen(origin);
            WindowInsets insets=decor.getRootWindowInsets();View focused=assets.getCurrentFocus();
            return "assets="+activity(assets)+"; parent="+activity(parent)+"; tab="+assets.captureExpiredRoute().tab
                +"; decorSize="+decor.getWidth()+"x"+decor.getHeight()+"; decorOrigin="+origin[0]+","+origin[1]
                +"; visibleFrame="+visible.toShortString()+"; systemBottom="+(insets==null?-1:insets.getSystemWindowInsetBottom())
                +"; stableBottom="+(insets==null?-1:insets.getStableInsetBottom())
                +"; focusedClass="+(focused==null?"none":identifier(focused.getClass().getName()))
                +"; focusedEditText="+(focused instanceof EditText)+"; focusedShown="+(focused!=null&&focused.isShown())
                +"; authInProgress="+SecurityGate.isAuthenticationInProgress();
        }catch(Exception|AssertionError|LinkageError unavailable){return "nativeUnavailable="+unavailable.getClass().getSimpleName();}
    }
    private static String finalHistory(AssetsActivity assets,Activity parent){
        Handler h=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);
        String[] result={"nativeUnavailable=timeout"};
        Runnable read=()->{try{result[0]=historyState(assets,parent);}finally{done.countDown();}};
        try{if(!h.post(read))return "nativeUnavailable=post";if(!done.await(300,TimeUnit.MILLISECONDS)){h.removeCallbacks(read);return result[0];}return result[0];}
        catch(InterruptedException stopped){h.removeCallbacks(read);Thread.currentThread().interrupt();return "nativeUnavailable=interrupted";}
        catch(RuntimeException|AssertionError|LinkageError unavailable){return "nativeUnavailable="+unavailable.getClass().getSimpleName();}
    }
    // Only finite metadata in the synthetic regression emulator; no content,
    // PIN, raw dumpsys text, or window titles. Emit direct log because JUnit
    // suppressed exception metadata was not retained in R03 XML or job logs.
    private static void emit(String label,String metadata){
        if(Build.VERSION.SDK_INT!=26)return;
        for(int i=0;i<metadata.length();i+=2400)
            android.util.Log.i("NexaBackDiag",label+"["+i+"] "+metadata.substring(i,Math.min(i+2400,metadata.length())));
    }
    static void passMetadata(String label,String before,String first){emit(label+"-passed","before={"+before+"}; firstPoll={"+first+"}");}
    static void historyAttach(AssertionError original,Instrumentation i,AssetsActivity assets,Activity parent,String before,String first){
        if(!eligibleHistory(assets,parent))return;
        try{
            String finalState=finalHistory(assets,parent);
            String window=bounded(()->readSelectedDumpsys(i.getUiAutomation()),5000,"NexaHistoryBackWindow");
            String ime=bounded(()->readInputMethod(i.getUiAutomation()),3000,"NexaHistoryBackIme");
            String metadata="NEXA_HISTORY_BACK_DIAGNOSTIC before={"+before+"}; firstPoll={"+first+"}; timeout={"+finalState+"}; window="+window+"; ime="+ime;
            emit("history-failed",metadata);original.addSuppressed(new AssertionError(metadata));
        }catch(RuntimeException|AssertionError|LinkageError unavailable){
            String message="NEXA_HISTORY_BACK_DIAGNOSTIC unavailable="+unavailable.getClass().getSimpleName();
            emit("history-unavailable",message);original.addSuppressed(new AssertionError(message));
        }
    }
}
