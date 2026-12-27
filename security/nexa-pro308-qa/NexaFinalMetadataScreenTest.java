package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;

/** Actual normal-width primary routes, replacing prior direct-view PNG proof with metadata.
 * Home excluded because its production onResume schedules midnight summary. No captures/draw,
 * no personal data, no permissions, no account, no contact actions, monitor/market dormant. */
public class NexaFinalMetadataScreenTest {
    private Context base;private Instrumentation inst;private String mode;
    private final JSONArray states=new JSONArray(),settings=new JSONArray();
    private List<Map<String,?>> snapshot(){
        List<Map<String,?>> out=new ArrayList<>();for(int i=0;i<5;i++)out.add(new HashMap<>(NexaStore.portableStore(base,i).getAll()));
        out.add(new HashMap<>(base.getSharedPreferences(R03Appearance.STORE,0).getAll()));out.add(new HashMap<>(base.getSharedPreferences(R03HomeUi.STORE,0).getAll()));return out;
    }
    private void unchanged(List<Map<String,?>> before){
        List<Map<String,?>> after=snapshot();assertEquals(before.size(),after.size());
        for(int i=0;i<before.size();i++){Set<String> keys=new HashSet<>(before.get(i).keySet());keys.addAll(after.get(i).keySet());List<String> changed=new ArrayList<>();
            for(String k:keys)if(before.get(i).containsKey(k)!=after.get(i).containsKey(k)||!java.util.Objects.equals(before.get(i).get(k),after.get(i).get(k)))changed.add(k);
            assertTrue("Unexpected domain keys "+i+": "+changed,changed.isEmpty());}
        assertFalse(AppPrefs.isMonitoringEnabled(base));assertEquals(0,NexaStore.marketRefreshMode(base));assertEquals(0L,NexaStore.marketLastAttempt(base));
    }
    private void awaitFocus(Activity a){
        long end=SystemClock.elapsedRealtime()+9000;
        while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->ok[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(ok[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}
        fail("Actual activity never resumed: "+a.getClass().getSimpleName());
    }
    private Activity start(Class<? extends Activity> cls){Activity a=inst.startActivitySync(new Intent(base,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(a);return a;}
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private static View find(View v,String value,boolean description){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;CharSequence s=description?v.getContentDescription():v instanceof TextView?((TextView)v).getText():null;
        if(value.contentEquals(s==null?"":s))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View q=find(g.getChildAt(i),value,description);if(q!=null)return q;}}return null;
    }
    private View require(Activity a,String label,boolean desc){View[] r={null};inst.runOnMainSync(()->r[0]=find(a.findViewById(android.R.id.content),label,desc));assertNotNull("Actual expected control in "+a.getClass().getSimpleName(),r[0]);return r[0];}
    private void reveal(View v){
        inst.runOnMainSync(()->{assertTrue(v.isShown());v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true);});inst.waitForIdleSync();
        long end=SystemClock.elapsedRealtime()+6000;while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->{Rect r=new Rect();ok[0]=v.getGlobalVisibleRect(r)&&r.width()>=Math.min(v.getWidth(),UiKit.dp(base,48))&&r.height()>=Math.min(v.getHeight(),UiKit.dp(base,48));});if(ok[0])return;SystemClock.sleep(80);}fail("Actual control unreachable");
    }
    private static ScrollView scroll(View v){if(v instanceof ScrollView)return (ScrollView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){ScrollView q=scroll(g.getChildAt(i));if(q!=null)return q;}}return null;}
    private boolean secure(Activity a){return (a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;}
    private void state(Activity a,String role,String stage,String heading)throws Exception{
        View root=a.findViewById(android.R.id.content);ScrollView sc=scroll(root);assertNotNull(sc);final JSONObject[] out={null};final Exception[] error={null};
        inst.runOnMainSync(()->{try{
            if("top".equals(stage))sc.scrollTo(0,0);else sc.scrollTo(0,sc.getChildAt(0).getHeight());
        }catch(Exception e){error[0]=e;}});inst.waitForIdleSync();
        inst.runOnMainSync(()->{try{
            if("top".equals(stage))assertFalse(sc.canScrollVertically(-1));else assertFalse(sc.canScrollVertically(1));
            assertTrue(root.getWidth()>0&&root.getHeight()>0);assertEquals(View.LAYOUT_DIRECTION_RTL,a.getWindow().getDecorView().getLayoutDirection());
            out[0]=new JSONObject().put("mode",mode).put("role",role).put("stage",stage).put("headingObserved",true).put("secure",secure(a))
              .put("contentWidth",root.getWidth()).put("contentHeight",root.getHeight()).put("scrollY",sc.getScrollY()).put("edgeReached",true);
        }catch(Exception e){error[0]=e;}});if(error[0]!=null)throw error[0];states.put(out[0]);
    }
    private void page(Class<? extends Activity> cls,String role,String heading)throws Exception{
        List<Map<String,?>> before=snapshot();Activity a=null;
        try{
            a=start(cls);reveal(require(a,heading,false));if(cls==PersonalFinanceActivity.class)assertTrue(secure(a));
            if(cls==AllowedCallsActivity.class){
                reveal(require(a,"نمایش اعلان تماس از دست‌رفته",false));android.app.role.RoleManager rm=base.getSystemService(android.app.role.RoleManager.class);
                boolean supported=android.os.Build.VERSION.SDK_INT>=29&&rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING);
                boolean held=supported&&rm.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING);reveal(require(a,AllowedCallsActivity.roleActionLabel(held,supported),false));
                boolean fs=android.os.Build.VERSION.SDK_INT<34||base.getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent();
                reveal(require(a,AllowedCallsActivity.fullScreenActionLabel(fs,android.os.Build.VERSION.SDK_INT>=34),false));assertNotNull(require(a,"بخش‌ها، باز کردن",true));
            }else{
                assertEquals(R03OrbitHomeUi.bg(base),a.getWindow().getStatusBarColor());assertEquals(R03OrbitHomeUi.bg(base),R03HomeUi.bg(base));assertEquals(R03OrbitHomeUi.panelColor(base),R03HomeUi.cardColor(base));
                if(cls==ModulesActivity.class){assertEquals(23,NexaTaskCatalog.all().size());for(NexaTaskCatalog.Entry e:NexaTaskCatalog.all()){View tile=require(a,e.title+"، "+e.detail+"، باز کردن",true);reveal(tile);assertTrue(tile.getHeight()>=UiKit.dp(base,48));}}
                if(cls==QuickAddActivity.class){assertEquals(14,QuickAddActivity.routes().length);for(QuickAddActivity.Item e:QuickAddActivity.routes())reveal(require(a,e.label+"، "+e.detail,true));}
            }
            state(a,role,"top",heading);state(a,role,"bottom",heading);unchanged(before);
        }finally{finish(a);}
    }
    private void checklist()throws Exception{
        List<Map<String,?>> before=snapshot();Activity a=null;
        try{a=start(SettingsActivity.class);assertTrue(secure(a));View heading=require(a,"وضعیت دسترسی‌ها",false);View[] row={null};
            inst.runOnMainSync(()->{View v=heading;while(v!=null&&!v.isClickable())v=v.getParent() instanceof View?(View)v.getParent():null;assertNotNull(v);row[0]=v;});
            reveal(row[0]);inst.runOnMainSync(()->assertTrue(row[0].performClick()));inst.waitForIdleSync();reveal(require(a,BiometricSetupStatus.label(base),false));reveal(require(a,"بررسی اثر انگشت در امنیت نکسا",false));
            unchanged(before);settings.put(new JSONObject().put("mode",mode).put("visibleBiometricChecklist",true).put("secure",true).put("readOnly",true));
        }finally{finish(a);}
    }
    @Test public void actualNormalWidthMetadataNoCapture()throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();assertEquals("com.example.silenttimer.regression",base.getPackageName());
        assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.pinConfigured(base));assertFalse(AppPrefs.isSetupCompleted(base));assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(NexaStore.medicines(base).isEmpty());
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);assertEquals(0L,NexaStore.marketLastAttempt(base));AppPrefs.setMonitoringEnabled(base,false);
        assertTrue(AppPrefs.prefs(base).edit().putLong("alarm_ring_duration_ms",120_000L).putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        try{for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
            mode=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
            page(AllowedCallsActivity.class,"allowed-calls","تماس‌های مجاز و اضطراری");page(TodayActivity.class,"today","برنامه امروز");page(PersonalFinanceActivity.class,"finance","درآمد و هزینه");page(ModulesActivity.class,"directory","همهٔ بخش‌ها");page(QuickAddActivity.class,"quick","ثبت سریع");checklist();
        }assertEquals(40,states.length());assertEquals(4,settings.length());}
        finally{
            JSONObject report=new JSONObject().put("version",BuildConfig.VERSION_CODE).put("expectedStates",40).put("completedStates",states.length()).put("states",states).put("settings",settings).put("screenshots",0).put("secureDraws",0).put("homeLaunchExcluded",true).put("inheritedHomeCommit","40a6c847663a0c5b87804305bf1ddabbf217f44d")
                .put("limitations","No Home launch: its unchanged onResume schedules midnight summary; accepted305 synthetic normal-width evidence inherited. All current five actual routes plus Settings visible checklist, metadata only, no screenshot/draw anywhere.");
            try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),"final-screen-metadata.json"))){out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
        }
    }
}
