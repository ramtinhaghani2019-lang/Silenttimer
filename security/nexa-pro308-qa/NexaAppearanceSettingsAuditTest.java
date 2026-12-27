package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

/** Disposable emulator only. No captures, view.draw, permission grants, or real user data. */
public class NexaAppearanceSettingsAuditTest {
    private Context base;private Instrumentation inst;
    private static final String[] STORES={R03Appearance.STORE,R03HomeUi.STORE,HomeLayout.STORE,HomeSchedule.STORE};
    private final JSONArray proof=new JSONArray();
    private void init(){
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(NexaStore.medicines(base).isEmpty());
        assertTrue(AppPrefs.prefs(base).edit().clear().putBoolean("monitoring_enabled",false)
            .putBoolean("setup_completed",true).putBoolean("launch_safety_migration_5423",true)
            .putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        assertTrue(NexaStore.portableStore(base,0).edit().clear().putInt("market_refresh_mode",0).putBoolean("market_refresh_migration_237",true).commit());
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);NexaStore.saveAccount(base,"نمونه آزمایشی","","");
        AppPrefs.setAlarmRingDurationMs(base,120000L);
        for(String store:STORES)assertTrue(base.getSharedPreferences(store,0).edit().clear().commit());
        assertTrue(NexaStore.setPin(base,"2468"));NexaStore.setLockEnabled(base,true);NexaStore.setBiometricEnabled(base,false);
        SecurityGate.lock();assertFalse(AppPrefs.isMonitoringEnabled(base));
    }
    private List<Map<String,?>> snapshot(){
        List<Map<String,?>> x=new ArrayList<>();
        for(int i=0;i<5;i++)x.add(new HashMap<>(NexaStore.portableStore(base,i).getAll()));
        x.add(new HashMap<>(base.getSharedPreferences(R03Appearance.STORE,0).getAll()));
        x.add(new HashMap<>(base.getSharedPreferences(R03HomeUi.STORE,0).getAll()));return x;
    }
    private void unchanged(List<Map<String,?>> before){only(before);}
    private void exact(Map<String,?> a,Map<String,?> b,int index){java.util.Set<String> keys=new java.util.HashSet<>(a.keySet());keys.addAll(b.keySet());List<String> changed=new ArrayList<>();for(String k:keys)if(a.containsKey(k)!=b.containsKey(k)||!java.util.Objects.equals(a.get(k),b.get(k)))changed.add(k);assertTrue("Unexpected raw domain "+index+" keys "+changed,changed.isEmpty());}
    private void dormant(){assertFalse(AppPrefs.isMonitoringEnabled(base));assertEquals(0,NexaStore.marketRefreshMode(base));assertEquals(0L,NexaStore.marketLastAttempt(base));}
    private void only(List<Map<String,?>> before,int...allowed){
        List<Map<String,?>> after=snapshot();
        for(int i=0;i<before.size();i++){boolean skip=false;for(int a:allowed)if(a==i)skip=true;if(!skip)exact(before.get(i),after.get(i),i);}
        dormant();
    }
    private boolean secure(Activity a){return (a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;}
    private void focus(Activity a){
        long end=SystemClock.elapsedRealtime()+10000;
        while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->ok[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(ok[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}
        fail("No actual resumed "+a.getClass().getSimpleName());
    }
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private static View find(View v,String value,int kind,boolean visible){
        if(v==null||(visible&&v.getVisibility()!=View.VISIBLE))return null;
        CharSequence s=kind==1?v.getContentDescription():kind==2&&v instanceof EditText?((EditText)v).getHint():v instanceof TextView?((TextView)v).getText():null;
        if(value.contentEquals(s==null?"":s))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View q=find(g.getChildAt(i),value,kind,visible);if(q!=null)return q;}}return null;
    }
    private View require(Activity a,String label,int kind,boolean visible){View[] r={null};inst.runOnMainSync(()->r[0]=find(a.findViewById(android.R.id.content),label,kind,visible));assertNotNull("Missing actual "+label,r[0]);return r[0];}
    private void click(Activity a,String label,int kind){
        View v=require(a,label,kind,true);inst.runOnMainSync(()->{assertTrue(v.isShown());v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true);});inst.waitForIdleSync();
        inst.runOnMainSync(()->{assertTrue(v.isShown()&&v.isClickable()&&v.isEnabled());assertTrue(v.performClick());});inst.waitForIdleSync();
    }
    private AccessibilityNodeInfo unique(AccessibilityNodeInfo root,String text,boolean desc){
        if(root==null)return null;ArrayList<AccessibilityNodeInfo> matches=new ArrayList<>();collect(root,text,desc,matches);
        if(matches.size()!=1)return null;return matches.get(0);
    }
    private void collect(AccessibilityNodeInfo n,String text,boolean desc,ArrayList<AccessibilityNodeInfo> matches){
        if(n==null)return;CharSequence s=desc?n.getContentDescription():n.getText();
        if(n.isVisibleToUser()&&text.contentEquals(s==null?"":s)&&n.isClickable()&&n.isEnabled())matches.add(n);
        for(int i=0;i<n.getChildCount();i++)collect(n.getChild(i),text,desc,matches);
    }
    private AccessibilityNodeInfo scrolling(AccessibilityNodeInfo n){if(n==null)return null;if(n.isVisibleToUser()&&n.isScrollable())return n;for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo q=scrolling(n.getChild(i));if(q!=null)return q;}return null;}
    private void dialog(String text){
        long end=SystemClock.elapsedRealtime()+8000;int scrolls=0;
        while(SystemClock.elapsedRealtime()<end){AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();AccessibilityNodeInfo n=unique(root,text,false);
            if(n!=null){Rect r=new Rect();n.getBoundsInScreen(r);assertTrue(r.width()>0&&r.height()>0);assertTrue(n.performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();return;}
            AccessibilityNodeInfo sc=scrolling(root);if(sc!=null&&scrolls<3&&sc.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)){scrolls++;inst.waitForIdleSync();}else SystemClock.sleep(80);}
        fail("No unique actual dialog action "+text);
    }
    private void enterPin(Activity a){
        focus(a);assertTrue(secure(a));
        View field=require(a,R03Appearance.isOrbit(base)?"رمز ورود (PIN)":"PIN",2,true);
        inst.runOnMainSync(()->((EditText)field).setText("2468"));
        click(a,R03Appearance.isOrbit(base)?"ورود امن":"ورود با PIN",0);
    }
    private Activity launchUnlocked(Class<? extends Activity> cls){
        Instrumentation.ActivityMonitor unlock=inst.addMonitor(UnlockActivity.class.getName(),null,false);
        Activity a=inst.startActivitySync(new Intent(base,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Activity login=inst.waitForMonitorWithTimeout(unlock,10000);inst.removeMonitor(unlock);assertNotNull("Real PIN screen",login);
        enterPin(login);if(cls==MainActivity.class)dialog("بعداً");focus(a);assertTrue(SecurityGate.isUnlocked());return a;
    }
    private Activity appearance(Activity parent){
        View field=require(parent,"جست‌وجو در همه گروه‌های تنظیمات Nexa",1,true);
        inst.runOnMainSync(()->((EditText)field).setText("تم"));inst.waitForIdleSync();
        Instrumentation.ActivityMonitor m=inst.addMonitor(AppearanceActivity.class.getName(),null,false);
        click(parent,"باز کردن ظاهر و چیدمان",1);
        Activity a=inst.waitForMonitorWithTimeout(m,8000);inst.removeMonitor(m);assertNotNull(a);focus(a);assertTrue(secure(a));
        require(a,"ظاهر و چیدمان",0,true);return a;
    }
    private void visual(Activity a,boolean orbit,boolean dark,boolean save){
        click(a,"تغییر سبک و حالت",0);
        dialog((orbit==R03Appearance.isOrbit(base)?"✓ ":"")+(orbit?"اوربیت مدرن":"سرمه‌ای و طلایی"));
        dialog((dark==R03HomeUi.dark(base)?"✓ ":"")+(dark?"تیره":"روشن"));
        dialog(save?"اعمال":"انصراف");focus(a);
    }
    private void choose(Activity a,HomePresets.Mode mode,boolean save){
        click(a,"انتخاب قالب",0);dialog((mode==HomePresets.active(base)?"✓ ":"")+mode.title);dialog(save?"اعمال":"انصراف");focus(a);
    }
    private void proof(String label)throws Exception{proof.put(new JSONObject().put("case",label).put("passed",true));}
    private List<Boolean> permissionState(){android.app.NotificationManager nm=base.getSystemService(android.app.NotificationManager.class);android.app.AlarmManager am=base.getSystemService(android.app.AlarmManager.class);android.os.PowerManager pm=base.getSystemService(android.os.PowerManager.class);return java.util.Arrays.asList(base.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED,am.canScheduleExactAlarms(),nm.canUseFullScreenIntent(),android.provider.Settings.canDrawOverlays(base),nm.isNotificationPolicyAccessGranted(),pm.isIgnoringBatteryOptimizations(base.getPackageName()));}
    private void output(String name)throws Exception{
        File f=new File(base.getCacheDir(),name);
        try(FileOutputStream s=new FileOutputStream(f)){s.write(new JSONObject().put("version",BuildConfig.VERSION_CODE).put("syntheticOnly",true).put("checks",proof).put("secureCapture",false).put("draw",false).put("permissionGrant",false).toString().getBytes(StandardCharsets.UTF_8));}
    }
    private void absentHome(Activity home){
        String[] absent={"نمای روشن","نمای تیره","سبک ظاهری: اوربیت","سبک ظاهری: سرمه‌ای و طلایی","چیدمان صفحهٔ اصلی","زمان‌بندی قالب‌ها","ویرایش چیدمان من"};
        inst.runOnMainSync(()->{
            View root=home.findViewById(android.R.id.content);
            for(String value:absent)assertNull("Removed Home selector "+value,find(root,value,0,true));
            assertNull(find(root,"انتخاب سبک ظاهری، اوربیت",1,true));
        });
        require(home,"نکسا پرو",0,true);require(home,"نمای امروز",0,true);
        require(home,"ثبت با صدا",1,true);require(home,"جست‌وجوی سراسری",1,true);
    }
    private PendingIntent midnight(){return PendingIntent.getBroadcast(base,9311,new Intent(base,TodaySummaryReceiver.class),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);}
    @Test public void actualHomeReturnsFromSettingsWithSelectorsGone()throws Exception{
        init();Activity home=null,parent=null,a=null;
        try{
            // Exact synthetic custom layout makes Settings reachable by its real Home shortcut.
            new HomeLayout("finance,day,attention,links,timer","settings,today,reminders,quick").save(base);
            assertNull(midnight());String reliability=BackgroundReliability.recent(base);List<Boolean> permissions=permissionState();
            assertFalse(permissions.stream().allMatch(Boolean::booleanValue));
            // Existing synthetic startup only: no monitor, no active timers/alerts, no permission grants.
            List<Map<String,?>> before=snapshot();home=launchUnlocked(MainActivity.class);
            // In a fresh API34 emulator critical permissions are intentionally not granted.
            focus(home);absentHome(home);
            assertNotNull(midnight());assertEquals(reliability,BackgroundReliability.recent(base));assertEquals(permissions,permissionState());
            assertNotNull(base.getSystemService(android.app.NotificationManager.class).getNotificationChannel("nexa_today_summary_v2"));unchanged(before);
            assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(NexaStore.medicines(base).isEmpty());
            assertEquals(0L,AppPrefs.getEndAt(base));proof("home-start-local-midnight-only");
            Instrumentation.ActivityMonitor m=inst.addMonitor(SettingsActivity.class.getName(),null,false);
            click(home,"باز کردن تنظیمات",1);
            parent=inst.waitForMonitorWithTimeout(m,8000);inst.removeMonitor(m);assertNotNull(parent);focus(parent);
            a=appearance(parent);before=snapshot();visual(a,false,true,true);only(before,5,6);
            choose(a,HomePresets.Mode.MINIMAL,true);only(before,3,4,5,6);
            before=snapshot();finish(a);a=null;focus(parent);unchanged(before);
            finish(parent);parent=null;focus(home);unchanged(before);
            absentHome(home);
            assertEquals(HomePresets.Mode.MINIMAL,HomePresets.active(base));
            assertEquals(R03OrbitHomeUi.bg(base),home.getWindow().getStatusBarColor());
            // The same Home Activity now uses new palette and new selected layout: settings shortcut gone
            // under Minimal, normal quick and module destinations remain reachable.
            Activity h=home;inst.runOnMainSync(()->assertNull(find(h.findViewById(android.R.id.content),"باز کردن تنظیمات",1,true)));
            require(home,"باز کردن ثبت سریع",1,true);require(home,"باز کردن بخش‌ها",1,true);
            assertNotNull(midnight());assertEquals(reliability,BackgroundReliability.recent(base));assertEquals(permissions,permissionState());proof("same-home-refresh-after-explicit-apply");
            output("appearance-home.json");
        }finally{finish(a);finish(parent);finish(home);SecurityGate.lock();}
    }
    @Test public void actualSettingsAppearanceDraftsAndSixPresets()throws Exception{
        init();Activity parent=null,a=null;
        try{
            parent=launchUnlocked(SettingsActivity.class);assertTrue(secure(parent));
            View draft=require(parent,"Supabase URL",2,false);
            inst.runOnMainSync(()->((EditText)draft).setText("https://synthetic.invalid")); // draft only, never save or connect
            List<Map<String,?>> before=snapshot();a=appearance(parent);unchanged(before);proof("search-open-raw");
            visual(a,false,true,false);unchanged(before);proof("visual-cancel");
            visual(a,true,false,true);unchanged(before);proof("visual-default-noop");
            for(boolean orbit:new boolean[]{false,true})for(boolean dark:new boolean[]{true,false}){
                before=snapshot();visual(a,orbit,dark,true);only(before,5,6);
                assertEquals(orbit,R03Appearance.isOrbit(base));assertEquals(dark,R03HomeUi.dark(base));
                assertEquals(R03OrbitHomeUi.bg(base),a.getWindow().getStatusBarColor());assertTrue(secure(a));
                Activity screen=a;inst.runOnMainSync(()->{
                    ViewGroup content=screen.findViewById(android.R.id.content);
                    android.widget.ScrollView sc=(android.widget.ScrollView)content.getChildAt(0);
                    android.graphics.drawable.GradientDrawable surface=(android.graphics.drawable.GradientDrawable)sc.getChildAt(0).getBackground();
                    assertEquals(R03HomeUi.bg(base),surface.getColor().getDefaultColor());
                    TextView title=(TextView)find(content,"ظاهر و چیدمان",0,true);assertNotNull(title);assertEquals(R03HomeUi.text(base),title.getCurrentTextColor());
                });proof("appearance-"+orbit+"-"+dark);
            }
            before=snapshot();choose(a,HomePresets.Mode.MONEY,false);unchanged(before);proof("preset-cancel");
            choose(a,HomePresets.Mode.CUSTOM,true);unchanged(before);proof("preset-default-noop");
            for(HomePresets.Mode m:HomePresets.Mode.values()){
                before=snapshot();choose(a,m,true);only(before,3,4);assertEquals(m,HomePresets.active(base));proof("preset-"+m.id);
            }
            // Current custom/schedule drafts cancel and no-op without materializing keys.
            choose(a,HomePresets.Mode.CUSTOM,true);before=snapshot();
            click(a,"ویرایش چیدمان من",0);dialog("انصراف");focus(a);unchanged(before);proof("custom-cancel");
            click(a,"ویرایش چیدمان من",0);dialog("ذخیره");focus(a);unchanged(before);proof("custom-noop");
            click(a,"زمان‌بندی قالب‌ها",0);dialog("انصراف");focus(a);unchanged(before);proof("schedule-cancel");
            click(a,"زمان‌بندی قالب‌ها",0);dialog("ذخیره");focus(a);unchanged(before);proof("schedule-noop");
            // Explicit custom edit and schedule toggle persist only through their real Save buttons.
            boolean financial=HomeLayout.load(base).cards.shown("finance");
            click(a,"ویرایش چیدمان من",0);dialog("وضعیت مالی");dialog("ذخیره");focus(a);
            only(before,3,4);assertEquals(!financial,HomeLayout.load(base).cards.shown("finance"));
            assertEquals(HomePresets.Mode.CUSTOM,HomePresets.active(base));proof("custom-explicit-save");
            before=snapshot();click(a,"زمان‌بندی قالب‌ها",0);dialog("بازه 1 • مدیریتی");dialog("ذخیره");focus(a);
            only(before,4);assertTrue(HomeSchedule.load(base).rules.get(0).on);proof("schedule-explicit-save");

            // Synthetic active occurrence, same exact manual override semantics.
            LocalDateTime now=LocalDateTime.now();int minute=now.getHour()*60+now.getMinute();
            String rows="127,"+((minute+1430)%1440)+","+((minute+10)%1440)+",money,1";
            assertTrue(base.getSharedPreferences(HomeSchedule.STORE,0).edit().putString("rows",rows).remove("manual").commit());
            before=snapshot();choose(a,HomePresets.Mode.CUSTOM,true);only(before,4);
            HomeSchedule h=HomeSchedule.load(base);assertEquals(rows,base.getSharedPreferences(HomeSchedule.STORE,0).getString("rows",""));
            assertTrue(h.overridden(LocalDateTime.now()));assertEquals(HomePresets.Mode.CUSTOM,h.effective(HomePresets.active(base),LocalDateTime.now()));proof("manual-override");
            // Stale synthetic visual plan must not replace the independently changed exact value.
            click(a,"تغییر سبک و حالت",0);dialog("سرمه‌ای و طلایی");
            assertTrue(base.getSharedPreferences(R03HomeUi.STORE,0).edit().putBoolean(R03HomeUi.MODE,true).commit());
            before=snapshot();dialog("اعمال");focus(a);unchanged(before);proof("stale-visual");
            // Back preserves the real Settings search field, hidden draft widget identity and value.
            before=snapshot();finish(a);a=null;focus(parent);unchanged(before);
            assertSame(draft,require(parent,"Supabase URL",2,false));assertEquals("https://synthetic.invalid",((EditText)draft).getText().toString());
            assertEquals("تم",((EditText)require(parent,"جست‌وجو در همه گروه‌های تنظیمات Nexa",1,true)).getText().toString());proof("parent-draft-preserved");
            a=appearance(parent);before=snapshot();click(a,"انتخاب قالب",0);dialog("مالی");
            SecurityGate.lock();long end=SystemClock.elapsedRealtime()+8000;boolean[] closed={false};
            while(SystemClock.elapsedRealtime()<end){Activity target=a;inst.runOnMainSync(()->closed[0]=target.isFinishing()||target.isDestroyed()||target.getWindow().getDecorView().getVisibility()!=View.VISIBLE);if(closed[0])break;SystemClock.sleep(80);}
            assertTrue("Revoked session closes secure appearance",closed[0]);unchanged(before);proof("revoked-no-write");
            output("appearance-settings.json");
        }finally{finish(a);finish(parent);SecurityGate.lock();}
    }
}
