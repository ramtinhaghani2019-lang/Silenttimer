package com.example.silenttimer;

import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** API26 only, synthetic party chooser row. No general dialog or accessibility action fallback. */
final class RegistrationPartyRowFixture {
    private static final String PKG="com.example.silenttimer.regression";
    private static final String TITLE="طرف‌حساب تراکنش جدید";
    private static final String LIST="طرف‌حساب‌های قابل انتخاب";
    private static final String ROW="طرف‌حساب نمونه 288 • 00088";
    private static boolean eq(String value,CharSequence actual){return actual!=null&&value.contentEquals(actual);}
    private static boolean host(LedgerActivity page){
        if(Build.VERSION.SDK_INT!=26||page==null||page.getClass()!=LedgerActivity.class||!PKG.equals(page.getPackageName()))return false;
        Handler h=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);
        boolean[] valid={false};
        Runnable read=()->{try{
            View decor=page.getWindow().getDecorView();
            valid[0]=!page.isFinishing()&&!page.isDestroyed()&&!page.hasWindowFocus()
                &&decor.isAttachedToWindow()&&decor.isShown()&&!decor.hasWindowFocus()
                &&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(page)==Stage.RESUMED
                &&(page.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;
        }catch(RuntimeException|AssertionError|LinkageError ignored){}finally{done.countDown();}};
        try{if(!h.post(read))return false;if(!done.await(300,TimeUnit.MILLISECONDS)){h.removeCallbacks(read);return false;}return valid[0];}
        catch(InterruptedException e){h.removeCallbacks(read);Thread.currentThread().interrupt();return false;}
        catch(RuntimeException|AssertionError|LinkageError e){return false;}
    }
    private static final class Matches{
        final ArrayList<AccessibilityNodeInfo> titles=new ArrayList<>(),lists=new ArrayList<>(),rows=new ArrayList<>();
        int seen;
        void close(){for(AccessibilityNodeInfo n:titles)n.recycle();for(AccessibilityNodeInfo n:lists)n.recycle();for(AccessibilityNodeInfo n:rows)n.recycle();}
    }
    private static void collect(AccessibilityNodeInfo n,Matches m){
        if(n==null||++m.seen>512)return;
        if(eq(TITLE,n.getText()))m.titles.add(AccessibilityNodeInfo.obtain(n));
        if(eq(LIST,n.getContentDescription()))m.lists.add(AccessibilityNodeInfo.obtain(n));
        if(eq(ROW,n.getText()))m.rows.add(AccessibilityNodeInfo.obtain(n));
        for(int i=0;i<n.getChildCount()&&m.seen<=512;i++){
            AccessibilityNodeInfo c=n.getChild(i);if(c!=null)try{collect(c,m);}finally{c.recycle();}
        }
    }
    private static boolean current(AccessibilityNodeInfo n,int id){
        return n.refresh()&&n.getWindowId()==id&&eq(PKG,n.getPackageName())&&n.isVisibleToUser()&&n.isEnabled();
    }
    private static Rect bounds(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
    private static final class Snapshot{
        final int id;final Rect root,title,list,row;
        Snapshot(int id,Rect root,Rect title,Rect list,Rect row){this.id=id;this.root=root;this.title=title;this.list=list;this.row=row;}
        boolean same(Snapshot other){return other!=null&&id==other.id&&root.equals(other.root)&&title.equals(other.title)&&list.equals(other.list)&&row.equals(other.row);}
    }
    private static Snapshot read(Instrumentation inst){
        AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();if(root==null)return null;
        Matches m=new Matches();
        try{
            int id=root.getWindowId();
            if(!current(root,id)||!eq("android.widget.FrameLayout",root.getClassName()))return null;
            collect(root,m);
            if(m.seen>512||m.titles.size()!=1||m.lists.size()!=1||m.rows.size()!=1)return null;
            AccessibilityNodeInfo title=m.titles.get(0),list=m.lists.get(0),row=m.rows.get(0);
            if(!current(title,id)||!current(list,id)||!current(row,id)
                ||!eq(TITLE,title.getText())||!eq(LIST,list.getContentDescription())||!eq(ROW,row.getText())
                ||!eq("android.widget.ListView",list.getClassName())||!eq("android.widget.TextView",row.getClassName())
                ||row.isClickable()||list.isClickable())return null;
            AccessibilityNodeInfo parent=row.getParent();
            try{
                if(parent==null||!current(parent,id)||!parent.equals(list)||!eq(LIST,parent.getContentDescription())
                    ||!eq("android.widget.ListView",parent.getClassName())||parent.isClickable())return null;
                Rect a=bounds(root),b=bounds(title),c=bounds(list),d=bounds(row);
                if(a.isEmpty()||b.isEmpty()||c.isEmpty()||d.isEmpty()||b.bottom>c.top
                    ||!a.contains(b)||!a.contains(c)||!c.contains(d)||!bounds(parent).equals(c))return null;
                return new Snapshot(id,a,b,c,d);
            }finally{if(parent!=null)parent.recycle();}
        }finally{m.close();root.recycle();}
    }
    private static Snapshot bounded(Instrumentation inst){
        FutureTask<Snapshot> task=new FutureTask<>(()->read(inst));Thread t=new Thread(task,"NexaRegPartyRowRead");t.setDaemon(true);t.start();
        try{return task.get(400,TimeUnit.MILLISECONDS);}
        catch(InterruptedException e){task.cancel(true);Thread.currentThread().interrupt();return null;}
        catch(Exception e){task.cancel(true);return null;}
    }
    static boolean tap(Instrumentation inst,LedgerActivity page,String text,boolean desc){
        if(desc||!ROW.equals(text)||!host(page))return false;
        Snapshot first=bounded(inst);if(first==null||!host(page))return false;
        Snapshot second=bounded(inst);if(!first.same(second)||!host(page))return false;
        Rect r=second.row;
        android.util.Log.i("NexaRegWindowDiag","NEXA_NATIVE_PARTY_ROW_TAP api26;windowId="+second.id+";title="+second.title.toShortString()+";list="+second.list.toShortString()+";row="+r.toShortString());
        long down=SystemClock.uptimeMillis();
        MotionEvent d=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,r.exactCenterX(),r.exactCenterY(),0);
        MotionEvent u=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,r.exactCenterX(),r.exactCenterY(),0);
        d.setSource(InputDevice.SOURCE_TOUCHSCREEN);u.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{
            if(!inst.getUiAutomation().injectInputEvent(d,true))throw new AssertionError("Native exact party row DOWN injection failed");
            if(!inst.getUiAutomation().injectInputEvent(u,true))throw new AssertionError("Native exact party row UP injection failed");
        }finally{d.recycle();u.recycle();}
        inst.waitForIdleSync();return true;
    }
}
