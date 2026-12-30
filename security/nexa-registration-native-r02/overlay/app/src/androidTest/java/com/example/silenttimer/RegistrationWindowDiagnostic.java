package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Synthetic-only failure metadata; actual assertion is retained by caller. */
final class RegistrationWindowDiagnostic {
    private static boolean hostLabel(String label){return "ثبت مستقیم تراکنش طرف‌حساب".equals(label)||"درآمد و هزینه".equals(label)||"طرف‌حساب نمونه 288 • 00088".equals(label);}
    private static String safe(CharSequence c){return c!=null&&c.length()<=160&&c.toString().matches("[A-Za-z0-9._:/$-]+")?c.toString():"none";}
    private static void nativeMatches(View v,String label,boolean desc,StringBuilder out,int[] count){
        if(v==null||count[0]++>=512)return;
        CharSequence value=desc?v.getContentDescription():v instanceof TextView?((TextView)v).getText():null;
        if(value!=null&&label.contentEquals(value)){
            Rect r=new Rect();boolean vis=v.getGlobalVisibleRect(r);
            out.append(";nativeMatch class=").append(v.getClass().getSimpleName()).append(",shown=").append(v.isShown()).append(",enabled=").append(v.isEnabled()).append(",clickable=").append(v.isClickable()).append(",visible=").append(vis).append(",full=").append(vis&&r.width()>=v.getWidth()&&r.height()>=v.getHeight()&&v.getWidth()>0&&v.getHeight()>0).append(",bounds=").append(r.left).append(',').append(r.top).append(',').append(r.right).append(',').append(r.bottom);
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount()&&count[0]<512;n++)nativeMatches(g.getChildAt(n),label,desc,out,count);}
    }
    private static String nativeHost(Activity page,String label,boolean desc){
        if(page==null)return "host=none";
        Handler h=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);String[] result={"host=unavailable"};
        Runnable action=()->{try{
            View decor=page.getWindow().getDecorView();StringBuilder b=new StringBuilder("host=").append(page.getClass().getSimpleName());
            b.append(";focus=").append(page.hasWindowFocus()).append(";shown=").append(decor.isShown()).append(";finishing=").append(page.isFinishing()).append(";destroyed=").append(page.isDestroyed()).append(";stage=").append(ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(page)).append(";secure=").append((page.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            nativeMatches(decor,label,desc,b,new int[]{0});result[0]=b.toString();
        }catch(RuntimeException|AssertionError|LinkageError e){result[0]="host="+e.getClass().getSimpleName();}finally{done.countDown();}};
        try{if(!h.post(action))return "host=post-failed";if(!done.await(300,TimeUnit.MILLISECONDS)){h.removeCallbacks(action);return "host=timeout";}return result[0];}
        catch(InterruptedException e){h.removeCallbacks(action);Thread.currentThread().interrupt();return "host=interrupted";}
        catch(RuntimeException|AssertionError|LinkageError e){return "host="+e.getClass().getSimpleName();}
    }
    private static void accessibilityMatches(AccessibilityNodeInfo n,String label,boolean desc,StringBuilder b,int[] visited){
        if(n==null||visited[0]++>=512)return;
        CharSequence value=desc?n.getContentDescription():n.getText();
        if("طرف‌حساب نمونه 288 • 00088".equals(label)){
            CharSequence txt=n.getText(),cd=n.getContentDescription();
            boolean marker=txt!=null&&"طرف‌حساب تراکنش جدید".contentEquals(txt);
            boolean list=cd!=null&&"طرف‌حساب‌های قابل انتخاب".contentEquals(cd);
            if(marker||list){Rect q=new Rect();n.getBoundsInScreen(q);b.append(";chooserMarker=").append(marker?"title":"list").append(",visible=").append(n.isVisibleToUser()).append(",windowId=").append(n.getWindowId()).append(",bounds=").append(q.left).append(',').append(q.top).append(',').append(q.right).append(',').append(q.bottom);}
        }
        if(value!=null&&label.contentEquals(value)){
            Rect r=new Rect();n.getBoundsInScreen(r);b.append(";a11yMatch visible=").append(n.isVisibleToUser()).append(",enabled=").append(n.isEnabled()).append(",clickable=").append(n.isClickable()).append(",bounds=").append(r.left).append(',').append(r.top).append(',').append(r.right).append(',').append(r.bottom);
            AccessibilityNodeInfo p=n.getParent();
            try{if(p!=null){Rect q=new Rect();p.getBoundsInScreen(q);b.append(";a11yParent class=").append(safe(p.getClassName())).append(",visible=").append(p.isVisibleToUser()).append(",enabled=").append(p.isEnabled()).append(",clickable=").append(p.isClickable()).append(",actions=").append(p.getActions()).append(",bounds=").append(q.left).append(',').append(q.top).append(',').append(q.right).append(',').append(q.bottom);}}finally{if(p!=null)p.recycle();}
        }
        for(int x=0;x<n.getChildCount()&&visited[0]<512;x++){AccessibilityNodeInfo child=n.getChild(x);if(child!=null)try{accessibilityMatches(child,label,desc,b,visited);}finally{child.recycle();}}
    }
    private static String activeRoot(Instrumentation inst,String label,boolean desc){
        FutureTask<String> f=new FutureTask<>(()->{AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();if(root==null)return "activeRoot=null";try{StringBuilder b=new StringBuilder("activePackage=").append(safe(root.getPackageName())).append(";activeClass=").append(safe(root.getClassName())).append(";activeWindowId=").append(root.getWindowId());accessibilityMatches(root,label,desc,b,new int[]{0});return b.toString();}finally{root.recycle();}});
        Thread t=new Thread(f,"NexaRegistrationWindowDiagnostic");t.setDaemon(true);t.start();
        try{return f.get(400,TimeUnit.MILLISECONDS);}catch(InterruptedException e){f.cancel(true);Thread.currentThread().interrupt();return "activeRoot=interrupted";}catch(Exception e){f.cancel(true);return "activeRoot="+e.getClass().getSimpleName();}
    }
    static void report(Instrumentation inst,Activity page,String label,boolean desc){
        if(!hostLabel(label))return;
        try{android.util.Log.i("NexaRegWindowDiag","NEXA_REGISTRATION_WINDOW_DIAGNOSTIC target="+label+";"+nativeHost(page,label,desc)+";"+activeRoot(inst,label,desc));}
        catch(RuntimeException|AssertionError|LinkageError e){android.util.Log.i("NexaRegWindowDiag","NEXA_REGISTRATION_WINDOW_DIAGNOSTIC unavailable="+e.getClass().getSimpleName());}
    }
}
