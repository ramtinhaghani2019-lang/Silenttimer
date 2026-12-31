package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.graphics.Color;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

/** Owner-only experimental QA316. Generic secure policy is never weakened. */
final class NexaOwnerQaPilotCapture {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final Map<Activity,Page> pages=new IdentityHashMap<>();
    private static final String TAG="NexaOwnerQaDiag";
    private NexaOwnerQaPilotCapture(){}
    static boolean enabled(){return BuildConfig.NEXA_OWNER_QA_PILOT_CAPTURE;}
    private static boolean supported(){return enabled()&&Build.VERSION.SDK_INT>=33;}
    // Reviewed positive activity allowlist, not subclasses or mixed/credential screens.
    static boolean allowed(Activity a){
        Class<?> c=a.getClass();
        return c==MainActivity.class||c==ModulesActivity.class||c==AssetsActivity.class||c==PersonalFinanceActivity.class;
    }
    private static void protect(Window w){if(w!=null)w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    static void protectActivity(Activity a){
        if(!enabled())return;
        protect(a.getWindow());
        if(Build.VERSION.SDK_INT>=33)a.setRecentsScreenshotEnabled(false);
    }
    static void protectDialog(Dialog d){if(enabled()&&d!=null)protect(d.getWindow());}
    // Every app-created builder in this overlay uses the default-secure factory.
    static AlertDialog.Builder alert(Context c){return new SecureBuilder(c);}
    static AlertDialog.Builder alert(Context c,int theme){return new SecureBuilder(c,theme);}
    private static final class SecureBuilder extends AlertDialog.Builder {
        SecureBuilder(Context c){super(c);}
        SecureBuilder(Context c,int theme){super(c,theme);}
        @Override public AlertDialog create(){AlertDialog d=super.create();protectDialog(d);return d;}
        @Override public AlertDialog show(){AlertDialog d=create();d.show();return d;}
    }
    static Dialog dialog(Context c){Dialog d=new Dialog(c);protectDialog(d);return d;}
    static Dialog dialog(Context c,int theme){Dialog d=new Dialog(c,theme);protectDialog(d);return d;}
    static TimePickerDialog timePicker(Context c,TimePickerDialog.OnTimeSetListener l,int h,int m,boolean twentyFour){
        TimePickerDialog d=new TimePickerDialog(c,l,h,m,twentyFour);protectDialog(d);return d;
    }
    private static final String START="آزمایشی QA • شروع تست تصویر این صفحه";
    private static final String ACTIVE="⚠ ضبط/تصویر مجاز • پایان تست";
    private static final String UNSUPPORTED="آزمایشی QA • تصویر در این نسخه اندروید غیرفعال";
    private static final String LOCKED="آزمایشی QA • برای تست ابتدا ورود امن لازم است";
    private static final class Page {
        final Activity a;final Button button;final View decor;
        final OwnerQaCaptureSession session=new OwnerQaCaptureSession();
        boolean resumed=false,armed=false;long attempt;
        final ViewTreeObserver.OnWindowFocusChangeListener focus=hasFocus->{if(!hasFocus)stop("focus-lost");else update();};
        final Runnable tick=new Runnable(){public void run(){
            if(!armed)return;
            String block=blocked();
            if(block!=null||!valid()||!bannerVisible()){stop(block!=null?block:!bannerVisible()?"banner-not-fully-visible":"session-expired");return;}
            long delay=Math.min(100L,session.remaining(SystemClock.elapsedRealtime()));
            MAIN.postDelayed(this,Math.max(1L,delay));
        }};
        Page(Activity activity,Button button){this.a=activity;this.button=button;decor=a.getWindow().getDecorView();}
        String blocked(){
            if(!supported())return "unsupported-api";
            if(!allowed(a))return "not-allowlisted";
            if(!resumed||a.isFinishing()||a.isDestroyed())return "not-live-resumed";
            if(!a.hasWindowFocus()||!decor.isShown())return "not-focused-visible";
            if(a.isInMultiWindowMode()||a.isInPictureInPictureMode())return "multiwindow-or-pip";
            if(SecurityGate.isAuthenticationInProgress()||!NexaStore.pinConfigured(a))return "authentication-required";
            if(a instanceof MainActivity&&((MainActivity)a).waitingForSecurityUnlock())return "main-waiting-authentication";
            if(a instanceof AssetsActivity&&((AssetsActivity)a).waitingForSecurityUnlock())return "assets-waiting-authentication";
            return SecurityGate.token()==0?"session-locked":null;
        }
        boolean eligible(){return blocked()==null;}
        void diagnostic(String event){android.util.Log.i(TAG,a.getClass().getSimpleName()+" "+event);}

        boolean valid(){return session.active(SystemClock.elapsedRealtime(),SecurityGate.token(),eligible());}
        boolean bannerVisible(){
            android.graphics.Rect visible=new android.graphics.Rect();
            if(!button.isShown()||button.getHeight()<=0||button.getWidth()<=0||!button.getGlobalVisibleRect(visible)||visible.height()<button.getHeight()||visible.width()<button.getWidth())return false;
            if(Build.VERSION.SDK_INT<33)return false;
            // View clipping alone cannot prove the warning lies outside edge-to-edge system bars.
            // Require the entire actual on-screen rectangle within current safe window bounds.
            android.view.WindowMetrics metrics=a.getWindowManager().getCurrentWindowMetrics();
            android.graphics.Rect bounds=metrics.getBounds();
            android.graphics.Insets safeInsets=metrics.getWindowInsets().getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
            android.graphics.Rect safe=new android.graphics.Rect(bounds.left+safeInsets.left,bounds.top+safeInsets.top,bounds.right-safeInsets.right,bounds.bottom-safeInsets.bottom);
            int[] at={0,0};button.getLocationOnScreen(at);
            android.graphics.Rect target=new android.graphics.Rect(at[0],at[1],at[0]+button.getWidth(),at[1]+button.getHeight());
            return !safe.isEmpty()&&safe.contains(target);
        }
        void update(){
            button.setText(!supported()?UNSUPPORTED:armed?ACTIVE:eligible()?START:LOCKED);
            button.setEnabled(supported()&&(armed||eligible()));
            button.setBackgroundColor(armed?Color.rgb(145,32,12):Color.rgb(83,43,12));
            button.setTextColor(Color.WHITE);
        }
        void start(){
            String block=blocked();diagnostic("explicit-start");
            if(block!=null){diagnostic("start-rejected:"+block);stop(block);return;}
            if(!bannerVisible()){diagnostic("start-rejected:banner-outside-safe-window");stop("banner-outside-safe-window");return;}
            long token=SecurityGate.token(),now=SystemClock.elapsedRealtime();
            if(!session.begin(now,token,SecurityGate.ownerQaRemainingMs(token))||!valid()){diagnostic("start-rejected:session");stop("session");return;}
            armed=true;final long generation=++attempt;update(); // Show conspicuous warning before any attempt to clear the window.
            // Leave a frame for the warning to render, then verify it is fully visible.
            button.postOnAnimation(()->button.postOnAnimation(()->{
                if(pages.get(a)!=this||generation!=attempt){diagnostic("start-retired-before-warning-frame");return;}
                String blockedNow=blocked();
                if(!armed||blockedNow!=null||!valid()||!bannerVisible()){
                    stop(blockedNow!=null?blockedNow:!bannerVisible()?"banner-not-fully-visible":"session-expired");return;
                }
                a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
                diagnostic("capture-open-after-warning");
                MAIN.removeCallbacks(tick);MAIN.post(tick);
            }));
        }
        void stop(String reason){
            protect(a.getWindow()); // Always protect before changing UI/state.
            boolean wasArmed=armed;
            attempt++;armed=false;session.stop();MAIN.removeCallbacks(tick);update();
            if(wasArmed)diagnostic("capture-closed:"+reason);
        }
        void dispose(){
            resumed=false;stop("page-replaced-or-destroyed");
            ViewTreeObserver observer=decor.getViewTreeObserver();
            if(observer.isAlive())observer.removeOnWindowFocusChangeListener(focus);
        }
    }
    /** Fixed first child of the explicitly reviewed outer vertical container; no content overlay. */
    static void attach(Activity a,LinearLayout screen){
        if(!enabled()||!allowed(a))return;
        Page old=pages.remove(a);boolean resumed=old!=null&&old.resumed;
        if(old!=null)old.dispose();
        protectActivity(a);
        // QA-only outer screen layout; the standard secure build and ordinary app roots are untouched.
        // Reuse already-tested API35 immutable-padding system-bar inset helper, before setContentView.
        R03FocusWindowInsets.protect(a,screen);
        Button warning=new Button(a);warning.setTag("nexa_owner_qa_capture_warning");warning.setAllCaps(false);warning.setTextSize(13f);
        warning.setMaxLines(2);warning.setMinHeight(UiKit.dp(a,48));
        warning.setContentDescription("تست موقت تصویر QA، فقط در همین صفحه");
        screen.addView(warning,0,new LinearLayout.LayoutParams(-1,-2));
        Page page=new Page(a,warning);pages.put(a,page);page.resumed=resumed;
        page.decor.getViewTreeObserver().addOnWindowFocusChangeListener(page.focus);
        warning.setOnClickListener(v->{if(page.armed)page.stop("explicit-stop");else page.start();});
        page.update();
    }
    static void resumed(Activity a){
        if(!enabled())return;
        for(Page p:new ArrayList<>(pages.values()))if(p.a!=a)p.stop("another-page-resumed");
        Page page=pages.get(a);if(page!=null){page.resumed=true;page.update();}
    }
    static void paused(Activity a){
        if(!enabled())return;
        Page page=pages.get(a);if(page!=null){page.resumed=false;page.stop("activity-paused");}
        protectActivity(a);
    }
    static void destroyed(Activity a){
        Page page=pages.remove(a);if(page!=null)page.dispose();
    }
    static void check(Activity a){
        if(!enabled())return;Page p=pages.get(a);
        if(p!=null&&p.armed&&!p.valid())p.stop("security-check");
    }
    static void revokeAll(){
        if(!enabled())return;
        if(Looper.myLooper()!=Looper.getMainLooper()){MAIN.post(NexaOwnerQaPilotCapture::revokeAll);return;}
        for(Page p:new ArrayList<>(pages.values()))p.stop("authentication-or-lock");
    }
}
