package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Test-only route for the two exact API26 secure-host labels reproduced in paired 312/315. */
final class RegistrationSecureHostFixture {
    private static final String LEDGER="ثبت مستقیم تراکنش طرف‌حساب";
    private static final String FINANCE="درآمد و هزینه";
    private static final String REGRESSION="com.example.silenttimer.regression";
    private static boolean owner(Activity page,String label,boolean desc){
        return Build.VERSION.SDK_INT==26&&page!=null&&REGRESSION.equals(page.getPackageName())
            &&((desc&&LEDGER.equals(label)&&page.getClass()==LedgerActivity.class)
              ||(!desc&&FINANCE.equals(label)&&page.getClass()==PersonalFinanceActivity.class));
    }
    private static void collect(View v,String label,boolean desc,ArrayList<View> matches,int[] seen){
        if(v==null||++seen[0]>512)return;
        CharSequence value=desc?v.getContentDescription():v instanceof TextView?((TextView)v).getText():null;
        if(value!=null&&label.contentEquals(value))matches.add(v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount()&&seen[0]<=512;n++)collect(g.getChildAt(n),label,desc,matches,seen);}
    }
    private static Rect hostRect(Activity page,String label,boolean desc,boolean tap){
        Handler h=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);
        Rect[] result={null};
        Runnable read=()->{try{
            if(!owner(page,label,desc)||page.isFinishing()||page.isDestroyed()||!page.hasWindowFocus()
                ||ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(page)!=Stage.RESUMED
                ||(page.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)==0)return;
            View decor=page.getWindow().getDecorView();
            if(!decor.isAttachedToWindow()||!decor.isShown()||!decor.hasWindowFocus())return;
            ArrayList<View> matches=new ArrayList<>();int[] seen={0};collect(decor,label,desc,matches,seen);
            if(seen[0]>512||matches.size()!=1)return;
            View v=matches.get(0);Rect visible=new Rect();
            if(!v.isAttachedToWindow()||!v.isShown()||!v.isEnabled()||!v.hasWindowFocus()
                ||!(v instanceof TextView)||!v.getGlobalVisibleRect(visible)
                ||v.getWidth()<=0||v.getHeight()<=0||visible.width()!=v.getWidth()||visible.height()!=v.getHeight())return;
            if(tap&&(!(v instanceof Button)||!v.isClickable()||!desc))return;
            int[] p=new int[2];v.getLocationOnScreen(p);
            Rect r=new Rect(p[0],p[1],p[0]+v.getWidth(),p[1]+v.getHeight());
            if(v.getRootView()!=decor||!visible.equals(r))return;
            Rect frame=new Rect();decor.getWindowVisibleDisplayFrame(frame);
            if(frame.isEmpty()||!frame.contains(r))return;
            result[0]=r;
        }catch(RuntimeException|AssertionError|LinkageError ignored){}finally{done.countDown();}};
        try{if(!h.post(read))return null;if(!done.await(300,TimeUnit.MILLISECONDS)){h.removeCallbacks(read);return null;}return result[0];}
        catch(InterruptedException e){h.removeCallbacks(read);Thread.currentThread().interrupt();return null;}
        catch(RuntimeException|AssertionError|LinkageError e){return null;}
    }
    private static boolean nullRoot(Instrumentation inst){
        FutureTask<Boolean> read=new FutureTask<>(()->{AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();if(root==null)return true;root.recycle();return false;});
        Thread t=new Thread(read,"NexaRegHostNullRoot");t.setDaemon(true);t.start();
        try{return Boolean.TRUE.equals(read.get(400,TimeUnit.MILLISECONDS));}
        catch(InterruptedException e){read.cancel(true);Thread.currentThread().interrupt();return false;}
        catch(Exception e){read.cancel(true);return false;}
    }
    private static Rect verified(Instrumentation inst,Activity page,String label,boolean desc,boolean tap){
        if(!owner(page,label,desc)||!nullRoot(inst))return null;
        Rect first=hostRect(page,label,desc,tap);
        if(first==null||!nullRoot(inst))return null;
        Rect second=hostRect(page,label,desc,tap);
        if(second==null||!first.equals(second))return null;
        return second;
    }
    static boolean visible(Instrumentation inst,Activity page,String label,boolean desc){
        Rect r=verified(inst,page,label,desc,false);
        if(r==null)return false;
        android.util.Log.i("NexaRegWindowDiag","NEXA_NATIVE_HOST_VISIBLE target="+label+";api26;secure;focused;twoNullRoots;bounds="+r.toShortString());
        return true;
    }
    static boolean tap(Instrumentation inst,Activity page,String label,boolean desc){
        if(!LEDGER.equals(label)||!desc)return false;
        Rect r=verified(inst,page,label,desc,true);if(r==null)return false;
        android.util.Log.i("NexaRegWindowDiag","NEXA_NATIVE_HOST_TAP target="+label+";api26;secure;focused;twoNullRoots;bounds="+r.toShortString());
        long down=SystemClock.uptimeMillis();
        MotionEvent d=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,r.exactCenterX(),r.exactCenterY(),0);
        MotionEvent u=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,r.exactCenterX(),r.exactCenterY(),0);
        d.setSource(InputDevice.SOURCE_TOUCHSCREEN);u.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{
            boolean injected=inst.getUiAutomation().injectInputEvent(d,true);
            if(!injected)throw new AssertionError("Native exact host DOWN injection failed");
            if(!inst.getUiAutomation().injectInputEvent(u,true))throw new AssertionError("Native exact host UP injection failed");
        }finally{d.recycle();u.recycle();}
        inst.waitForIdleSync();return true;
    }
}
