package com.example.silenttimer;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spanned;
import android.text.method.PasswordTransformationMethod;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

/** Adaptive release audit plus actual full-wrap regression on a provisioned disposable Android 14 emulator.
 * Product source unchanged; no screenshots, drawings, external permissions, enrollment or scheduling.
 * All text/records are synthetic; findings are measurements, not release acceptance. */
public class NexaAdaptiveReleaseAuditTest {
    private static final String PKG="com.example.silenttimer.regression";
    private Context base;private Instrumentation inst;private String stem,profile;
    private int expectedWidth,entries,quickDialogs,agendaRoutes;private float expectedFont;
    private final JSONArray routes=new JSONArray(),dialogs=new JSONArray(),flows=new JSONArray();
    private static final String LONG_TITLE="نمونه کار ساختگی بلند برای بررسی نمایش فارسی بدون اطلاعات واقعی",TODO_ID="adaptive-synthetic-todo",DISTRACTOR_ID="adaptive-synthetic-distractor";
    private java.util.List<java.util.Map<String,?>> snapshotAll(){
        java.util.List<java.util.Map<String,?>> out=new java.util.ArrayList<>();
        for(int i=0;i<5;i++)out.add(new java.util.HashMap<>(NexaStore.portableStore(base,i).getAll()));
        out.add(new java.util.HashMap<>(base.getSharedPreferences(R03Appearance.STORE,0).getAll()));
        out.add(new java.util.HashMap<>(base.getSharedPreferences(R03HomeUi.STORE,0).getAll()));
        return out;
    }
    private void unchanged(java.util.List<java.util.Map<String,?>> before){
        java.util.List<java.util.Map<String,?>> after=snapshotAll();assertEquals(before.size(),after.size());
        for(int i=0;i<before.size();i++){
            java.util.Set<String> keys=new java.util.TreeSet<>(before.get(i).keySet());keys.addAll(after.get(i).keySet());java.util.List<String> diff=new java.util.ArrayList<>();
            for(String k:keys)if(before.get(i).containsKey(k)!=after.get(i).containsKey(k)||!java.util.Objects.equals(before.get(i).get(k),after.get(i).get(k)))diff.add(k);
            assertTrue("Unexpected keys changed in isolated domain "+i+": "+diff,diff.isEmpty());
        }
        assertFalse(AppPrefs.isMonitoringEnabled(base));assertEquals(0,NexaStore.marketRefreshMode(base));assertEquals(0L,NexaStore.marketLastAttempt(base));
    }
    private void config(Context c){
        android.content.res.Configuration cfg=c.getResources().getConfiguration();android.util.DisplayMetrics dm=c.getResources().getDisplayMetrics();
        assertEquals(34,android.os.Build.VERSION.SDK_INT);assertEquals(360,dm.densityDpi);
        assertEquals(expectedWidth,cfg.screenWidthDp);assertEquals(expectedFont,cfg.fontScale,0.01f);
        assertEquals(expectedWidth,dm.widthPixels/dm.density,1.0f);
        assertTrue("Real window orientation portrait",cfg.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT);
    }
    private Activity start(Class<? extends Activity> cls){
        Activity a=inst.startActivitySync(new Intent(base,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(a);return a;
    }
    private Activity follow(Activity origin,Class<? extends Activity> cls,String description,boolean partial){
        Instrumentation.ActivityMonitor m=inst.addMonitor(cls.getName(),null,false);
        try{revealAndClick(awaitDescription(origin,description,partial));Activity a=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(cls.getSimpleName(),a);assertSame(cls,a.getClass());return a;}finally{inst.removeMonitor(m);}
    }
    private void selected(Activity a,String label){assertNotNull(awaitDescription(a,label+"، برگه انتخاب‌شده",false));}
    private void back(Activity a){View v=optionalDescription(a,"بازگشت",false);if(v==null)v=awaitText(a,"بازگشت",false);revealAndClick(v);}
    private JSONObject measure(Activity a,String role,String heading,boolean requireSecure)throws Exception{
        awaitFocus(a);config(a);assertEquals(View.LAYOUT_DIRECTION_RTL,a.getWindow().getDecorView().getLayoutDirection());
        if(requireSecure)assertTrue("Actual secure surface",secure(a));reveal(awaitText(a,heading,false));
        View root=a.findViewById(android.R.id.content);float density=a.getResources().getDisplayMetrics().density;
        JSONObject row=new JSONObject().put("mode",stem).put("role",role).put("activity",a.getClass().getSimpleName()).put("secure",secure(a))
            .put("actualWidthDp",a.getResources().getConfiguration().screenWidthDp).put("actualFontScale",a.getResources().getConfiguration().fontScale)
            .put("contentWidthDp",root.getWidth()/density).put("contentHeightDp",root.getHeight()/density)
            .put("rtl",true).put("statusBarColor",a.getWindow().getStatusBarColor()).put("headingObserved",true)
            .put("metrics",audit(a,"laid-out"));
        assertTrue(root.getWidth()>0&&root.getHeight()>0);if(Arrays.asList("directory","today","quick","finance").contains(role))assertEquals(R03OrbitHomeUi.bg(a),a.getWindow().getStatusBarColor());
        assertEquals(R03OrbitHomeUi.bg(a),R03HomeUi.bg(a));assertEquals(R03OrbitHomeUi.panelColor(a),R03HomeUi.cardColor(a));routes.put(row);entries++;return row;
    }
    private void recordDialog(Activity origin,String title,String cancel,String kind)throws Exception{
        assertNotNull(awaitPopupOption(title));Rect r=cancelFocusedDialog(title,cancel);assertNotNull(r);
        float density=origin.getResources().getDisplayMetrics().density;
        dialogs.put(new JSONObject().put("mode",stem).put("kind",kind).put("actualTitle",true).put("oneActualNegativeAction",true)
            .put("cancelWidthDp",r.width()/density).put("cancelHeightDp",r.height()/density));
        awaitFocus(origin);
    }
    private JSONObject assertAgendaTitle(Activity page,String desc,boolean partial)throws Exception{
        View row=awaitDescription(page,desc,partial);View[] found={null};
        inst.runOnMainSync(()->found[0]=lookup(row,LONG_TITLE,false,false));assertTrue(found[0] instanceof TextView);TextView title=(TextView)found[0];reveal(title);
        final JSONObject[] result={null};final Exception[] error={null};
        inst.runOnMainSync(()->{try{
            assertEquals(LONG_TITLE,title.getText().toString());android.text.Layout l=title.getLayout();assertNotNull(l);assertTrue(title.getMaxLines()>2);assertTrue(l.getLineCount()>0);
            assertEquals(LONG_TITLE.length(),l.getLineEnd(l.getLineCount()-1));for(int i=0;i<l.getLineCount();i++)assertEquals(0,l.getEllipsisCount(i));
            int available=title.getHeight()-title.getCompoundPaddingTop()-title.getCompoundPaddingBottom();assertTrue(available>0&&l.getHeight()<=available+1);
            Rect r=new Rect();assertTrue(title.getGlobalVisibleRect(r)&&r.width()>=title.getWidth()-1&&r.height()>=title.getHeight()-1);
            float density=page.getResources().getDisplayMetrics().density;assertTrue(row.getHeight()>=UiKit.dp(base,76));
            if(expectedFont>=1.5f){assertTrue("Actual long title must genuinely require >2 lines",l.getLineCount()>2);assertTrue("Actual event row expands for large font",row.getHeight()>UiKit.dp(base,76));}
            result[0]=new JSONObject().put("completeExactText",true).put("maxLines",title.getMaxLines()).put("lineCount",l.getLineCount()).put("layoutHeightPx",l.getHeight())
                .put("availableHeightPx",available).put("eventRowHeightDp",row.getHeight()/density).put("fullyVisibleAfterReveal",true).put("noEllipsis",true);
        }catch(Exception e){error[0]=e;}});if(error[0]!=null)throw error[0];return result[0];
    }
    private void exactTodoRoute(Activity origin,String desc,boolean partial)throws Exception{
        Activity dest=null;try{
            dest=follow(origin,NexaListActivity.class,desc,partial);awaitFocus(dest);
            // The unchanged production onCreate consumes the focus extra before this Activity resumes.
            assertFalse("Expected consumed exact-focus extra",dest.getIntent().hasExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID));
            final Activity d=dest;long end=SystemClock.elapsedRealtime()+6000;boolean selected=false;
            while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->{View root=d.findViewById(android.R.id.content);View target=root.findViewWithTag("nexa_todo_row_"+TODO_ID),other=root.findViewWithTag("nexa_todo_row_"+DISTRACTOR_ID);
                java.util.Set<String> ids=new java.util.HashSet<>(),chosen=new java.util.HashSet<>();collectTodoSelections(root,ids,chosen);
                ok[0]=target!=null&&other!=null&&target.isAttachedToWindow()&&other.isAttachedToWindow()&&target.isShown()&&other.isShown()&&target.isSelected()&&!other.isSelected()
                    &&ids.equals(new java.util.HashSet<>(Arrays.asList(TODO_ID,DISTRACTOR_ID)))&&chosen.equals(Collections.singleton(TODO_ID))
                    &&target.getContentDescription()!=null&&target.getContentDescription().toString().contains("مورد انتخاب‌شده")
                    &&other.getContentDescription()!=null&&other.getContentDescription().toString().contains("نمایش عملیات");});if(ok[0]){selected=true;break;}SystemClock.sleep(80);}
            assertTrue("Actual exact unique synthetic todo selected, not the distractor",selected);back(dest);awaitFocus(origin);agendaRoutes++;
        }finally{finish(dest);}
    }
    private static void collectTodoSelections(View v,java.util.Set<String> ids,java.util.Set<String> chosen){
        if(v==null||v.getVisibility()!=View.VISIBLE)return;Object tag=v.getTag();
        if(tag instanceof String&&((String)tag).startsWith("nexa_todo_row_")){String id=((String)tag).substring("nexa_todo_row_".length());assertTrue("Unique actual todo row tag",ids.add(id));if(v.isSelected())chosen.add(id);}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collectTodoSelections(g.getChildAt(i),ids,chosen);}
    }
    private Activity openTimeline(Activity today){
        Instrumentation.ActivityMonitor m=inst.addMonitor(TimelineActivity.class.getName(),null,false);
        try{revealAndClick(awaitText(today,"خط زمانی",false));Activity a=inst.waitForMonitorWithTimeout(m,9000);assertNotNull("Actual Today timeline action",a);assertSame(TimelineActivity.class,a.getClass());awaitFocus(a);return a;}finally{inst.removeMonitor(m);}
    }
    private void directoryAndCore()throws Exception{
        Activity dir=null,today=null,timeline=null,quick=null,finance=null,shopping=null;
        java.util.List<java.util.Map<String,?>> before=snapshotAll();
        try{
            dir=start(ModulesActivity.class);selected(dir,"بخش‌ها");JSONObject d=measure(dir,"directory","همهٔ بخش‌ها",false);
            assertEquals(23,NexaTaskCatalog.all().size());
            int n=0;for(NexaTaskCatalog.Entry e:NexaTaskCatalog.all()){View tile=awaitDescription(dir,e.title+"، "+e.detail+"، باز کردن",false);reveal(tile);n++;}
            d.put("reachableCatalogTiles",n);
            today=follow(dir,TodayActivity.class,"امروز، باز کردن",false);awaitFocus(today);selected(today,"امروز");
            JSONObject t=measure(today,"today","برنامه امروز",false);String todayDesc="، "+LONG_TITLE+"، ";
            t.put("syntheticLongRecordReachable",true).put("agendaTitleFit",assertAgendaTitle(today,todayDesc,true));
            exactTodoRoute(today,todayDesc,true);t.put("exactOriginalTodoRoute",true).put("consumedExtraAbsent",true).put("exactUniqueSelectedRow",true);unchanged(before);
            timeline=openTimeline(today);JSONObject ti=measure(timeline,"timeline","خط زمانی",false);String timelineDesc="باز کردن "+LONG_TITLE;
            ti.put("syntheticLongRecordReachable",true).put("agendaTitleFit",assertAgendaTitle(timeline,timelineDesc,false));
            exactTodoRoute(timeline,timelineDesc,false);ti.put("exactOriginalTodoRoute",true).put("consumedExtraAbsent",true).put("exactUniqueSelectedRow",true);unchanged(before);
            back(timeline);awaitFocus(today);timeline=null;
            quick=follow(today,QuickAddActivity.class,"ثبت سریع، باز کردن",false);awaitFocus(quick);selected(quick,"ثبت سریع");
            JSONObject q=measure(quick,"quick","ثبت سریع",false);assertEquals(14,QuickAddActivity.routes().length);
            int k=0;for(QuickAddActivity.Item r:QuickAddActivity.routes()){reveal(awaitDescription(quick,r.label+"، "+r.detail,false));k++;}q.put("reachableQuickChoices",k);
            View input=awaitDescription(quick,"جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی",false);assertTrue(input instanceof EditText);
            final View field=input;inst.runOnMainSync(()->((EditText)field).setText("قلم خرید جدید"));inst.waitForIdleSync();
            final Activity filteredQuick=quick;inst.runOnMainSync(()->assertEquals(1,countDescription(filteredQuick.findViewById(android.R.id.content),"قلم خرید جدید، افزودن به فهرست خرید")));
            shopping=follow(quick,NexaListActivity.class,"قلم خرید جدید، افزودن به فهرست خرید",false);
            recordDialog(shopping,"ساخت لیست و ثبت اولین قلم","انصراف","shopping");quickDialogs++;
            back(shopping);awaitFocus(quick);final Activity qq=quick;inst.runOnMainSync(()->assertEquals("قلم خرید جدید",((EditText)lookup(qq.findViewById(android.R.id.content),"جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی",true,false)).getText().toString()));
            finance=follow(quick,PersonalFinanceActivity.class,"مالی، باز کردن",false);awaitFocus(finance);selected(finance,"مالی");
            measure(finance,"finance","درآمد و هزینه",true);revealAndClick(awaitText(finance,"＋ ثبت درآمد یا هزینه",false));
            recordDialog(finance,"آماده‌سازی اولین ثبت","انصراف","finance");quickDialogs++;
            unchanged(before);flows.put(new JSONObject().put("mode",stem).put("primaryNavChain",true).put("shoppingSameQuery",true).put("domainUnchanged",true));
        }finally{finish(finance);finish(shopping);finish(quick);finish(timeline);finish(today);finish(dir);}
    }
    private void calls()throws Exception{
        java.util.List<java.util.Map<String,?>> before=snapshotAll();Activity a=null;
        try{a=start(AllowedCallsActivity.class);JSONObject row=measure(a,"allowed-calls","تماس‌های مجاز و اضطراری",false);
            reveal(awaitText(a,"نمایش اعلان تماس از دست‌رفته",false));android.app.role.RoleManager rm=base.getSystemService(android.app.role.RoleManager.class);
            boolean supported=rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING),held=supported&&rm.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING);
            reveal(awaitText(a,AllowedCallsActivity.roleActionLabel(held,supported),false));boolean fs=base.getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent();
            reveal(awaitText(a,AllowedCallsActivity.fullScreenActionLabel(fs,true),false));row.put("statusControlsReachable",true);unchanged(before);
        }finally{finish(a);}
    }
    private void unlock()throws Exception{
        java.util.List<java.util.Map<String,?>> before=snapshotAll();Activity a=null;
        assertFalse(NexaStore.biometricEnabled(base));assertFalse(SecurityGate.isAuthenticationInProgress());
        try{a=start(UnlockActivity.class);assertTrue(SecurityGate.isAuthenticationInProgress());
            JSONObject row=measure(a,"unlock",R03Appearance.isOrbit(base)?"ورود به نکسا":"NEXA",true);
            final Activity page=a;inst.runOnMainSync(()->{EditText f=find(page.findViewById(android.R.id.content),EditText.class);assertNotNull(f);assertFalse(f.isSaveEnabled());assertEquals(0,f.length());assertTrue(f.getTransformationMethod() instanceof PasswordTransformationMethod);});
            reveal(awaitText(a,R03Appearance.isOrbit(base)?"ورود امن":"ورود با PIN",false));row.put("emptyProtectedField",true);unchanged(before);
        }finally{finish(a);}
        long end=SystemClock.elapsedRealtime()+8000;while(SecurityGate.isAuthenticationInProgress()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(80);
        assertFalse(SecurityGate.isAuthenticationInProgress());assertFalse(SecurityGate.isUnlocked());unchanged(before);
    }
    private void settings()throws Exception{
        java.util.List<java.util.Map<String,?>> before=snapshotAll();Activity a=null;
        try{a=inst.startActivitySync(new Intent(base,SettingsActivity.class).putExtra(SettingsActivity.EXTRA_START_SETUP,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            assertNotNull(awaitPopupOption("دسترسی‌های Nexa"));assertNotNull(awaitPopupOption("برای اینکه تماس‌های مجاز، هشدارها، پیام اضطراری و زمان‌بندی‌ها درست کار کنند، Nexa فقط دسترسی‌های لازم را مرحله‌به‌مرحله درخواست می‌کند. اگر دسترسی‌ای را نخواهی، همان قابلیت محدود می‌شود و بعداً از تنظیمات می‌توانی فعالش کنی. اثر انگشت هم یک گزینهٔ اختیاری در پایان راه‌اندازی است."));
            recordDialog(a,"دسترسی‌های Nexa","فعلاً نه","initial-permissions");unchanged(before);
            JSONObject row=measure(a,"settings","تنظیمات",true);
            View heading=awaitText(a,"وضعیت دسترسی‌ها",false);final View[] section={null};inst.runOnMainSync(()->{View v=heading;while(v!=null&&!v.isClickable())v=v.getParent() instanceof View?(View)v.getParent():null;assertNotNull(v);assertTrue(v.getContentDescription()!=null&&v.getContentDescription().toString().contains("وضعیت دسترسی‌ها"));section[0]=v;});revealAndClick(section[0]);
            reveal(awaitText(a,BiometricSetupStatus.label(base),false));reveal(awaitText(a,"بررسی اثر انگشت در امنیت نکسا",false));
            row.put("visibleBiometricChecklist",true).put("expandedChecklistMetrics",audit(a,"expanded-checklist"));
            unchanged(before);assertFalse(AppPrefs.isSetupCompleted(base));assertFalse(NexaStore.biometricEnabled(base));
        }finally{finish(a);}
    }
    @Test public void actualAdaptiveReleaseReadiness()throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();assertEquals(PKG,base.getPackageName());
        profile=InstrumentationRegistry.getArguments().getString("nexa_profile");assertTrue("narrow".equals(profile)||"large".equals(profile));
        expectedWidth="narrow".equals(profile)?320:360;expectedFont="narrow".equals(profile)?1.0f:1.5f;config(base);
        assertFalse(NexaStore.pinConfigured(base));assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.lockEnabled(base));assertFalse(AppPrefs.isSetupCompleted(base));
        assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(NexaStore.medicines(base).isEmpty());assertTrue(NexaStore.todos(base).isEmpty());assertEquals(0,AttachmentStore.count(base));
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);assertEquals(0L,NexaStore.marketLastAttempt(base));AppPrefs.setMonitoringEnabled(base,false);
        assertTrue(AppPrefs.prefs(base).edit().putLong("alarm_ring_duration_ms",120_000L).putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        NexaStore.TodoItem task=new NexaStore.TodoItem();task.id=TODO_ID;task.title=LONG_TITLE;task.dueMillis=System.currentTimeMillis()-120_000L;task.done=false;
        NexaStore.TodoItem distractor=new NexaStore.TodoItem();distractor.id=DISTRACTOR_ID;distractor.title="نمونه مستقل دیگر";distractor.dueMillis=task.dueMillis-120_000L;distractor.done=false;
        NexaStore.saveTodos(base,Arrays.asList(distractor,task));
        SecurityGate.lock();UiAutomation auto=inst.getUiAutomation();AccessibilityServiceInfo ai=auto.getServiceInfo();int flags=ai.flags;ai.flags=flags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;auto.setServiceInfo(ai);
        try{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                stem=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
                directoryAndCore();calls();unlock();settings();
            }
            assertEquals(32,entries);assertEquals(8,agendaRoutes);assertEquals(8,quickDialogs);assertEquals(12,dialogs.length());assertEquals(4,flows.length());assertEquals(0L,NexaStore.marketLastAttempt(base));assertFalse(AppPrefs.isMonitoringEnabled(base));
        }finally{
            AccessibilityServiceInfo restore=auto.getServiceInfo();restore.flags=flags;auto.setServiceInfo(restore);SecurityGate.lock();
            JSONObject report=new JSONObject().put("schema",1).put("version",BuildConfig.VERSION_CODE).put("profile",profile).put("screenWidthDp",base.getResources().getConfiguration().screenWidthDp).put("screenHeightDp",base.getResources().getConfiguration().screenHeightDp).put("fontScale",base.getResources().getConfiguration().fontScale).put("densityDpi",base.getResources().getDisplayMetrics().densityDpi).put("displayWidthPixels",base.getResources().getDisplayMetrics().widthPixels).put("displayHeightPixels",base.getResources().getDisplayMetrics().heightPixels)
                .put("expectedEntrances",32).put("completedEntrances",entries).put("exactAgendaRoutes",agendaRoutes).put("routes",routes).put("dialogs",dialogs).put("flows",flows).put("screenshots",0).put("secureDraws",0)
                .put("limitations","No Home launch because it schedules midnight notification. No permission/biometric enrollment or positive setup action. No network, call, SMS or microphone. No screenshots/draw anywhere. Actual dialog accessible controls measured; dialog contrast unknown. Synthetic preconfigured dormant flags and nondefault duration; no user data. Separate local navigation recents excluded from portable-domain snapshots; no permission or security setting changed.");
            try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),"adaptive-release-audit.json"))){out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
        }
    }
    private boolean secure(Activity a){return (a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;}
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private void awaitFocus(Activity a){
        long end=SystemClock.elapsedRealtime()+9000;
        while(SystemClock.elapsedRealtime()<end){boolean[] okay={false};inst.runOnMainSync(()->okay[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(okay[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}
        fail("Actual activity never resumed: "+a.getClass().getSimpleName());
    }
    private static int countDescription(View v,String expected){
        if(v==null||v.getVisibility()!=View.VISIBLE)return 0;int n=expected.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())?1:0;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)n+=countDescription(g.getChildAt(i),expected);}return n;
    }
    private static <T extends View>T find(View v,Class<T> cls){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;if(cls.isInstance(v))return cls.cast(v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){T x=find(g.getChildAt(i),cls);if(x!=null)return x;}}return null;
    }
    private static View lookup(View v,String value,boolean description,boolean partial){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;
        CharSequence seq=description?v.getContentDescription():v instanceof TextView?((TextView)v).getText():null;
        if(seq!=null&&(partial?seq.toString().contains(value):value.contentEquals(seq)))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=lookup(g.getChildAt(i),value,description,partial);if(x!=null)return x;}}return null;
    }
    private View optionalDescription(Activity a,String label,boolean partial){View[] r={null};inst.runOnMainSync(()->r[0]=lookup(a.findViewById(android.R.id.content),label,true,partial));return r[0];}
    private View optionalText(Activity a,String value,boolean partial){View[] r={null};inst.runOnMainSync(()->r[0]=lookup(a.findViewById(android.R.id.content),value,false,partial));return r[0];}
    private View awaitDescription(Activity a,String label,boolean partial){long end=SystemClock.elapsedRealtime()+6000;while(SystemClock.elapsedRealtime()<end){View v=optionalDescription(a,label,partial);if(v!=null)return v;SystemClock.sleep(80);}fail("Missing synthetic actual description in "+a.getClass().getSimpleName());return null;}
    private View awaitText(Activity a,String label,boolean partial){long end=SystemClock.elapsedRealtime()+6000;while(SystemClock.elapsedRealtime()<end){View v=optionalText(a,label,partial);if(v!=null)return v;SystemClock.sleep(80);}fail("Missing synthetic title/control in "+a.getClass().getSimpleName());return null;}
    private void assertVisibleText(Activity a,String label){assertNotNull(awaitText(a,label,true));}
    private void reveal(View v){
        inst.runOnMainSync(()->{assertTrue(v.isShown());v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true);});
        inst.waitForIdleSync();
        final boolean[] visible={false};
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            inst.runOnMainSync(()->{Rect r=new Rect();visible[0]=v.getGlobalVisibleRect(r)&&r.width()>=Math.min(v.getWidth(),UiKit.dp(base,48))&&r.height()>=Math.min(v.getHeight(),UiKit.dp(base,48))&&v.isShown();});
            if(visible[0])return;SystemClock.sleep(80);
        }
        fail("Actual control could not be revealed");
    }
    private void revealAndClick(View v){reveal(v);inst.runOnMainSync(()->{assertTrue(v.isEnabled()&&v.isClickable());assertTrue(v.performClick());});inst.waitForIdleSync();}
    // One accessibility click on the real active, focused application dialog.
    // Wait for that window and its exact unique clickable button, not for a stale rectangle.
    private Rect cancelFocusedDialog(String title,String button){
        UiAutomation auto=inst.getUiAutomation();long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){
            for(AccessibilityWindowInfo window:auto.getWindows()){
                if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||!window.isActive()||!window.isFocused())continue;
                AccessibilityNodeInfo root=window.getRoot();if(findPopup(root,title)==null)continue;
                java.util.List<AccessibilityNodeInfo> controls=new java.util.ArrayList<>();
                collectClickable(root,button,controls);
                if(controls.size()==1){Rect measured=new Rect();controls.get(0).getBoundsInScreen(measured);assertTrue(measured.width()>0&&measured.height()>0);assertTrue("Actual focused dialog cancel action",controls.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();return measured;}
                assertTrue("Ambiguous active dialog cancel action",controls.isEmpty());
            }
            SystemClock.sleep(80);
        }
        fail("No unique clickable cancel in focused app dialog");return null;
    }
    private static void collectClickable(AccessibilityNodeInfo node,String expected,java.util.List<AccessibilityNodeInfo> result){
        if(node==null)return;
        if(PKG.contentEquals(node.getPackageName()==null?"":node.getPackageName())&&node.isVisibleToUser()&&node.isEnabled()&&node.isClickable()&&expected.contentEquals(node.getText()==null?"":node.getText()))result.add(node);
        for(int i=0;i<node.getChildCount();i++)collectClickable(node.getChild(i),expected,result);
    }
    private Rect awaitPopupOption(String expected){UiAutomation auto=inst.getUiAutomation();long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){
            for(AccessibilityWindowInfo window:auto.getWindows()){if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;Rect r=findPopup(window.getRoot(),expected);if(r!=null)return r;}
            Rect active=findPopup(auto.getRootInActiveWindow(),expected);if(active!=null)return active;SystemClock.sleep(80);
        }return null;
    }
    private static Rect findPopup(AccessibilityNodeInfo node,String expected){
        if(node==null)return null;
        if(PKG.contentEquals(node.getPackageName()==null?"":node.getPackageName())&&node.isVisibleToUser()&&expected.contentEquals(node.getText()==null?"":node.getText())){
            Rect r=new Rect();node.getBoundsInScreen(r);if(r.width()>0&&r.height()>0)return r;
        }
        for(int i=0;i<node.getChildCount();i++){Rect r=findPopup(node.getChild(i),expected);if(r!=null)return r;}return null;
    }
    private void scrollTop(Activity a){inst.runOnMainSync(()->{ScrollView s=find(a.findViewById(android.R.id.content),ScrollView.class);assertNotNull(s);s.scrollTo(0,0);});inst.waitForIdleSync();}
    private void scrollBottom(Activity a){inst.runOnMainSync(()->{ScrollView s=find(a.findViewById(android.R.id.content),ScrollView.class);assertNotNull(s);s.scrollTo(0,s.getChildAt(0).getHeight());});inst.waitForIdleSync();}
    private static final class Metrics {int controls,small,smallWithDelegate,unlabeled,texts,ellipsized,clipped,contrastChecked,contrastBelow,contrastUnknown,horizontalBounds,actionOverlap;final JSONArray findings=new JSONArray();}
    private JSONObject audit(Activity page,String stage)throws Exception{
        Metrics m=new Metrics();final Exception[] error={null};
        inst.runOnMainSync(()->{try{walk(page.findViewById(android.R.id.content),"root",page,m);}catch(Exception e){error[0]=e;}});
        if(error[0]!=null)throw error[0];
        return new JSONObject().put("stage",stage).put("controls",m.controls).put("under48dp",m.small).put("smallWithTouchDelegate",m.smallWithDelegate)
            .put("missingAccessibleLabel",m.unlabeled).put("textViews",m.texts).put("ellipsized",m.ellipsized).put("clipped",m.clipped)
            .put("contrastChecked",m.contrastChecked).put("contrastBelowThreshold",m.contrastBelow).put("contrastUnknown",m.contrastUnknown).put("horizontalBounds",m.horizontalBounds).put("actionOverlap",m.actionOverlap).put("findings",m.findings);
    }
    private static void finding(Metrics m,String path,View v,String issue,double value)throws Exception{
        m.findings.put(new JSONObject().put("path",path).put("class",v.getClass().getSimpleName()).put("issue",issue).put("value",Math.round(value*100.0)/100.0));
    }
    private static void walk(View v,String path,Activity a,Metrics m)throws Exception{
        if(v==null||v.getVisibility()!=View.VISIBLE||v.getAlpha()<=0f||v.getWidth()<=0||v.getHeight()<=0)return;
        float density=a.getResources().getDisplayMetrics().density,scale=a.getResources().getDisplayMetrics().scaledDensity;
        boolean actionable=v.isEnabled()&&(v.isClickable()||v instanceof Spinner||v instanceof EditText||v instanceof Switch)
            &&v.getImportantForAccessibility()!=View.IMPORTANT_FOR_ACCESSIBILITY_NO;
        if(actionable){
            m.controls++;double width=v.getWidth()/density,height=v.getHeight()/density;
            if(width<47.5||height<47.5){
                m.small++;boolean delegate=v.getParent() instanceof View&&((View)v.getParent()).getTouchDelegate()!=null;
                if(delegate)m.smallWithDelegate++;
                finding(m,path,v,delegate?"under48dp_delegate_unmeasured":"under48dp_measured",Math.min(width,height));
            }
            boolean label=hasOwnLabel(v);
            if(!label&&v instanceof ViewGroup)label=hasDescendantText((ViewGroup)v);
            if(!label){m.unlabeled++;finding(m,path,v,"accessible_label_missing",0);}
        }
        if(v instanceof TextView){
            TextView t=(TextView)v;CharSequence text=t.getText();if(text==null||text.length()==0)text=t.getHint();
            if(text!=null&&text.length()>0){
                m.texts++;Layout l=t.getLayout();
                if(l!=null){
                    boolean ellipsis=false;for(int i=0;i<l.getLineCount();i++)if(l.getEllipsisCount(i)>0)ellipsis=true;
                    if(ellipsis){m.ellipsized++;finding(m,path,v,"ellipsis_observed",l.getLineCount());}
                    int available=t.getHeight()-t.getCompoundPaddingTop()-t.getCompoundPaddingBottom();
                    if(available>0&&l.getHeight()>available+1&&!ellipsis){m.clipped++;finding(m,path,v,"text_layout_exceeds_visible_height",l.getHeight()-available);}
                }
                Integer bg=opaqueBackground(v);
                boolean span=text instanceof Spanned&&((Spanned)text).getSpans(0,text.length(),ForegroundColorSpan.class).length>0;
                if(bg==null||span){m.contrastUnknown++;}
                else{
                    m.contrastChecked++;int fg=t.getText()!=null&&t.getText().length()>0?t.getCurrentTextColor():t.getCurrentHintTextColor();
                    double ratio=contrast(fg,bg);float sp=android.os.Build.VERSION.SDK_INT>=34?android.util.TypedValue.deriveDimension(android.util.TypedValue.COMPLEX_UNIT_SP,t.getTextSize(),a.getResources().getDisplayMetrics()):t.getTextSize()/Math.max(.01f,scale);
                    boolean bold=t.getTypeface()!=null&&(t.getTypeface().getStyle()&Typeface.BOLD)!=0;
                    double min=(sp>=18f||(bold&&sp>=14f))?3.0:4.5;
                    if(ratio+0.01<min){m.contrastBelow++;finding(m,path,v,"measured_text_contrast_below_"+min,ratio);}
                }
            }
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){
            View child=g.getChildAt(i);
            if(!(g instanceof HorizontalScrollView)&&child.getVisibility()==View.VISIBLE&&child.getWidth()>0&&(child.getLeft()<-1||child.getRight()>g.getWidth()+1)){
                m.horizontalBounds++;finding(m,path+"/"+i,child,"child_horizontal_bounds_exceeded",Math.max(-child.getLeft(),child.getRight()-g.getWidth()));
            }
            if(child.getVisibility()==View.VISIBLE&&child.isEnabled()&&child.isClickable())for(int j=0;j<i;j++){View peer=g.getChildAt(j);if(peer.getVisibility()!=View.VISIBLE||!peer.isEnabled()||!peer.isClickable())continue;Rect overlap=new Rect(child.getLeft(),child.getTop(),child.getRight(),child.getBottom());if(overlap.intersect(peer.getLeft(),peer.getTop(),peer.getRight(),peer.getBottom())&&overlap.width()>2&&overlap.height()>2){m.actionOverlap++;finding(m,path+"/"+i,child,"sibling_action_bounds_overlap",Math.min(overlap.width(),overlap.height())/density);}}
            walk(child,path+"/"+i,a,m);
        }}
    }
    private static boolean hasOwnLabel(View v){
        if(v.getContentDescription()!=null&&v.getContentDescription().length()>0)return true;
        if(v instanceof TextView){TextView t=(TextView)v;if(t.getText()!=null&&t.getText().length()>0)return true;if(t.getHint()!=null&&t.getHint().length()>0)return true;}
        // Local View-created nodes are unsealed; service-only getLabeledBy() would crash.
        // Check real View labelFor association and local node text/description, without guessing.
        if(v.getId()!=View.NO_ID&&hasViewLabelFor(v.getRootView(),v.getId(),v))return true;
        AccessibilityNodeInfo n=v.createAccessibilityNodeInfo();if(n==null)return false;
        try{return (n.getText()!=null&&n.getText().length()>0)||(n.getContentDescription()!=null&&n.getContentDescription().length()>0)||(n.getHintText()!=null&&n.getHintText().length()>0);}finally{n.recycle();}
    }
    private static boolean hasViewLabelFor(View candidate,int id,View target){
        if(candidate==null||candidate.getVisibility()!=View.VISIBLE)return false;
        if(candidate!=target&&candidate.getLabelFor()==id){
            CharSequence d=candidate.getContentDescription();
            if(d!=null&&d.length()>0)return true;
            if(candidate instanceof TextView){CharSequence t=((TextView)candidate).getText();if(t!=null&&t.length()>0)return true;}
        }
        if(candidate instanceof ViewGroup){ViewGroup group=(ViewGroup)candidate;for(int i=0;i<group.getChildCount();i++)if(hasViewLabelFor(group.getChildAt(i),id,target))return true;}
        return false;
    }
    private static boolean hasDescendantText(ViewGroup g){for(int i=0;i<g.getChildCount();i++){View v=g.getChildAt(i);if(v.getVisibility()!=View.VISIBLE)continue;if(v instanceof TextView&&((TextView)v).getText()!=null&&((TextView)v).getText().length()>0)return true;if(v instanceof ViewGroup&&hasDescendantText((ViewGroup)v))return true;}return false;}
    private static Integer opaqueBackground(View v){
        View at=v;while(at!=null){Drawable d=at.getBackground();if(d!=null){Integer color=solid(d,at.getDrawableState());if(color==null)return null;if(Color.alpha(color)==255)return color;if(Color.alpha(color)!=0)return null;}at=at.getParent() instanceof View?(View)at.getParent():null;}return null;
    }
    private static Integer solid(Drawable d,int[] state){
        if(d instanceof ColorDrawable)return ((ColorDrawable)d).getColor();
        if(d instanceof RippleDrawable){RippleDrawable r=(RippleDrawable)d;return r.getNumberOfLayers()>0?solid(r.getDrawable(0),state):null;}
        if(d instanceof GradientDrawable){GradientDrawable g=(GradientDrawable)d;int[] colors=g.getColors();if(colors!=null&&colors.length>0){for(int c:colors)if(c!=colors[0])return null;return colors[0];}android.content.res.ColorStateList c=g.getColor();return c==null?null:c.getColorForState(state,c.getDefaultColor());}
        return null;
    }
    private static double channel(int c){double x=c/255.0;return x<=0.04045?x/12.92:Math.pow((x+0.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel(Color.red(c))+.7152*channel(Color.green(c))+.0722*channel(Color.blue(c));}
    private static double contrast(int fg,int bg){float alpha=Color.alpha(fg)/255f;int mixed=Color.rgb(Math.round(Color.red(fg)*alpha+Color.red(bg)*(1-alpha)),Math.round(Color.green(fg)*alpha+Color.green(bg)*(1-alpha)),Math.round(Color.blue(fg)*alpha+Color.blue(bg)*(1-alpha)));double a=lum(mixed),b=lum(bg);return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);}
}
