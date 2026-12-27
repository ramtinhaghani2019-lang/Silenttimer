package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;

/** Final proof on a fresh disposable regression emulator, never on a personal device.
 * No contact, call, medication, payment, authentication attempt or permission action. */
public class NexaFinalActualScreenTest {
    private static View findDescription(View v,String text){
        CharSequence d=v.getContentDescription();if(d!=null&&text.contentEquals(d))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=findDescription(g.getChildAt(i),text);if(r!=null)return r;}}
        return null;
    }
    private static boolean hasText(View v,String text){
        if(v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),text))return true;}
        return false;
    }
    private static ScrollView scroll(View v){
        if(v instanceof ScrollView)return (ScrollView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){ScrollView x=scroll(g.getChildAt(i));if(x!=null)return x;}}
        return null;
    }
    private static void capture(Context c,View view,String filename)throws Exception{
        assertTrue(view.getWidth()>0&&view.getHeight()>0);
        Bitmap bmp=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bmp));
        try(FileOutputStream out=new FileOutputStream(new File(c.getCacheDir(),filename+".png"))){assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,out));}finally{bmp.recycle();}
    }
    private static void captureOnMain(Instrumentation inst,Context c,View view,String file){
        inst.runOnMainSync(()->{try{capture(c,view,file);}catch(Exception e){throw new AssertionError(e);}});
    }
    private static boolean clickLater(AccessibilityNodeInfo root){
        if(root==null)return false;
        if(root.getText()!=null&&"بعداً".contentEquals(root.getText())&&root.isClickable())
            return root.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        for(int i=0;i<root.getChildCount();i++)if(clickLater(root.getChild(i)))return true;
        return false;
    }
    private static void dismissOnlyLater(Instrumentation inst,Activity a){
        long end=SystemClock.elapsedRealtime()+5000;
        while(SystemClock.elapsedRealtime()<end){
            if(clickLater(inst.getUiAutomation().getRootInActiveWindow())){inst.waitForIdleSync();return;}
            if(a.hasWindowFocus()&&SystemClock.elapsedRealtime()>end-3500)return;
            SystemClock.sleep(120);
        }
    }
    @Test public void actualHomeAndAllowedCallsFourAppearanceModes()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        assertFalse("fresh QA app with no account",NexaStore.accountConfigured(c));
        assertFalse("fresh QA app has no configured PIN",NexaStore.pinConfigured(c));
        assertTrue(NexaStore.reminders(c).isEmpty());assertTrue(NexaStore.medicines(c).isEmpty());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        // This is a throwaway emulator with an empty store. Synthetic setup only; no permission granted.
        NexaStore.saveAccount(c,"نمونه آزمایشی","","");
        AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);
        for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{false,true}){
            String stem=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");
            R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
            Activity home=null,calls=null;
            try{
                home=inst.startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                inst.waitForIdleSync();dismissOnlyLater(inst,home);inst.waitForIdleSync();
                final View hr=home.findViewById(android.R.id.content);
                inst.runOnMainSync(()->{
                    assertTrue(hasText(hr,"نکسا پرو"));assertTrue(hasText(hr,"نمای امروز"));
                    assertNotNull(findDescription(hr,"جست‌وجوی سراسری"));
                    assertNotNull(findDescription(hr,"خانه، برگه انتخاب‌شده"));
                    assertNotNull(findDescription(hr,"بخش‌ها، باز کردن"));assertNotNull(scroll(hr));
                    scroll(hr).scrollTo(0,0);
                    for(HomePresets.Mode m:HomePresets.Mode.values()){
                        View chip=findDescription(hr,"قالب "+m.title+(m==HomePresets.Mode.CUSTOM?"، فعال":""));
                        assertNotNull(m.title,chip);
                        android.graphics.Rect visible=new android.graphics.Rect();
                        assertTrue(m.title,chip.getGlobalVisibleRect(visible));
                        assertTrue(m.title,visible.width()>=chip.getWidth()-1&&visible.height()>=chip.getHeight()-1);
                    }
                });
                inst.waitForIdleSync();captureOnMain(inst,c,hr,"final-home-"+stem);
                inst.runOnMainSync(()->{ScrollView s=scroll(hr);s.scrollTo(0,Math.max(0,s.getChildAt(0).getHeight()-s.getHeight()));});
                inst.waitForIdleSync();captureOnMain(inst,c,hr,"final-home-bottom-"+stem);
                final Activity h=home;inst.runOnMainSync(h::finish);inst.waitForIdleSync();home=null;
                calls=inst.startActivitySync(new Intent(c,AllowedCallsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                inst.waitForIdleSync();final View cr=calls.findViewById(android.R.id.content);
                inst.runOnMainSync(()->{
                    assertTrue(hasText(cr,"تماس‌های مجاز و اضطراری"));
                    assertTrue(hasText(cr,"نمایش اعلان تماس از دست‌رفته"));
                    android.app.role.RoleManager rm=c.getSystemService(android.app.role.RoleManager.class);
                    boolean supported=android.os.Build.VERSION.SDK_INT>=29&&rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING);
                    boolean held=supported&&rm.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING);
                    assertTrue(hasText(cr,AllowedCallsActivity.roleActionLabel(held,supported)));
                    boolean fs=android.os.Build.VERSION.SDK_INT<34||c.getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent();
                    assertTrue(hasText(cr,AllowedCallsActivity.fullScreenActionLabel(fs,android.os.Build.VERSION.SDK_INT>=34)));
                    assertNotNull(findDescription(cr,"بخش‌ها، باز کردن"));assertNotNull(scroll(cr));
                    scroll(cr).scrollTo(0,0);
                });
                inst.waitForIdleSync();captureOnMain(inst,c,cr,"final-calls-"+stem);
                inst.runOnMainSync(()->{ScrollView s=scroll(cr);s.scrollTo(0,Math.max(0,s.getChildAt(0).getHeight()-s.getHeight()));});
                inst.waitForIdleSync();captureOnMain(inst,c,cr,"final-calls-bottom-"+stem);
                final Activity cc=calls;inst.runOnMainSync(cc::finish);inst.waitForIdleSync();calls=null;
                for(Class<? extends Activity> cls:java.util.Arrays.asList(TodayActivity.class,PersonalFinanceActivity.class,ModulesActivity.class,QuickAddActivity.class)){
                    Activity page=inst.startActivitySync(new Intent(c,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    try{
                        inst.waitForIdleSync();final View view=page.findViewById(android.R.id.content);
                        String name=cls==TodayActivity.class?"today":cls==PersonalFinanceActivity.class?"finance":cls==ModulesActivity.class?"directory":"quick";
                        String heading=cls==TodayActivity.class?"برنامه امروز":cls==PersonalFinanceActivity.class?"درآمد و هزینه":cls==ModulesActivity.class?"همهٔ بخش‌ها":"ثبت سریع";
                        inst.runOnMainSync(()->{
                            assertTrue(name,hasText(view,heading));assertNotNull(scroll(view));
                            assertEquals(R03OrbitHomeUi.bg(c),page.getWindow().getStatusBarColor());
                            assertEquals(R03OrbitHomeUi.bg(c),R03HomeUi.bg(c));
                            assertEquals(R03OrbitHomeUi.panelColor(c),R03HomeUi.cardColor(c));
                            if(cls==ModulesActivity.class){for(NexaTaskCatalog.Entry e:NexaTaskCatalog.all()){View tile=findDescription(view,e.title+"، "+e.detail+"، باز کردن");assertNotNull(e.title,tile);assertTrue(e.title+" tile must have real height",tile.getHeight()>=UiKit.dp(c,48));}}
                            scroll(view).scrollTo(0,0);
                        });
                        inst.waitForIdleSync();captureOnMain(inst,c,view,"final-"+name+"-"+stem);
                        inst.runOnMainSync(()->{ScrollView sv=scroll(view);sv.scrollTo(0,Math.max(0,sv.getChildAt(0).getHeight()-sv.getHeight()));});
                        inst.waitForIdleSync();captureOnMain(inst,c,view,"final-"+name+"-bottom-"+stem);
                    }finally{inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
                }
                Activity settings=inst.startActivitySync(new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                try{
                    inst.waitForIdleSync();View root=settings.findViewById(android.R.id.content);
                    inst.runOnMainSync(()->{
                        assertTrue(hasText(root,BiometricSetupStatus.label(c)));
                        assertTrue(hasText(root,"بررسی اثر انگشت در امنیت نکسا"));
                    });
                }finally{inst.runOnMainSync(settings::finish);inst.waitForIdleSync();}

            }finally{
                if(calls!=null){final Activity a=calls;inst.runOnMainSync(a::finish);}
                if(home!=null){final Activity a=home;inst.runOnMainSync(a::finish);}
                inst.waitForIdleSync();
            }
        }
        assertTrue(NexaStore.reminders(c).isEmpty());assertTrue(NexaStore.medicines(c).isEmpty());
        assertFalse(AppPrefs.isMonitoringEnabled(c));
    }
}
