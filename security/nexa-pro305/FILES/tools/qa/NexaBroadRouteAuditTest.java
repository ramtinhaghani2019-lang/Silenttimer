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
import android.view.InputDevice;
import android.view.MotionEvent;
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

/** Audit-only, fresh disposable regression app, independent literal route expectations.
 * No capture/draw, no settings/permission toggles, no record writes after synthetic fixture.
 * Measure each unique laid-out hierarchy once; top/bottom reachability separately. */
public class NexaBroadRouteAuditTest {
    private static final String PKG="com.example.silenttimer.regression",PIN="2468";
    private Context base;private Instrumentation inst;private SharedPreferences store;private String stem;private int entries;
    private final JSONArray routes=new JSONArray();
    private static final String RING_PREF="alarm_ring_duration_ms";
    private static final class R {
        final Class<? extends Activity> target;final int group;final String directory,title;
        R(Class<? extends Activity> t,int g,String d,String h){target=t;group=g;directory=d;title=h;}
    }
    private static final R[] A={
        new R(PersonalFinanceActivity.class,1,"درآمد و هزینه","درآمد و هزینه"),
        new R(LedgerActivity.class,1,"بدهی و طلب","⚖ بدهی‌ها و طلب‌ها"),
        new R(BillsActivity.class,1,"قبض و قسط","💳 قبوض و اقساط"),
        new R(DocsActivity.class,4,"مدارک و انقضا","اسناد و مدارک"),
        new R(SharedEntitiesActivity.class,4,"اشخاص و حساب‌ها","دفتر مشترک نِکسا"),
        new R(CaseActivity.class,4,"پرونده‌های حقوقی","⚖️ پرونده‌ها و امور حقوقی")};
    private static final R[] B={
        new R(RemindersActivity.class,2,"یادآورها","یادآورها"),
        new R(AnnualOccasionsActivity.class,2,"مناسبت‌ها","مناسبت‌ها"),
        new R(NexaListActivity.class,2,"کارها و خرید","لیست‌های نِکسا"),
        new R(TimelineActivity.class,2,"خط زمانی","خط زمانی"),
        new R(MedicineActivity.class,3,"دارو و سلامت","دارو و سلامت"),
        new R(GarageActivity.class,3,"خودرو و سرویس","گاراژ نِکسا"),
        new R(HomeCareActivity.class,3,"نگهداری خانه","خانه و نگهداری")};
    private static final R[] C={
        new R(SilentHubActivity.class,5,"سکوت و تمرکز","سایلنت و تمرکز"),
        new R(EmergencyActivity.class,5,"کارت اضطراری","کارت اضطراری"),
        new R(SearchActivity.class,4,"جست‌وجوی سراسری","جستجوی نِکسا"),
        new R(HistoryActivity.class,5,"تاریخچهٔ فعالیت","تاریخچه فعالیت‌ها"),
        new R(SettingsActivity.class,5,"تنظیمات","تنظیمات")};
    private static final String[] GROUPS={"همه","مالی و پرداخت","برنامه و کارها","زندگی روزمره","اسناد و پرونده‌ها","گوشی و حریم خصوصی"};
    @Test public void actualFinanceDocs()throws Exception{runPartition("finance-docs",A);}
    @Test public void actualPlanningLife()throws Exception{runPartition("planning-life",B);}
    @Test public void actualTools()throws Exception{runPartition("tools",C);}
    private void init(boolean auth)throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();assertEquals(PKG,base.getPackageName());
        assertFalse("fresh synthetic package only",NexaStore.pinConfigured(base));assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.lockEnabled(base));
        store=base.getSharedPreferences("nexa_store",0);assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(NexaStore.bills(base).isEmpty());assertTrue(NexaStore.ledgerParties(base).isEmpty());assertTrue(NexaStore.medicines(base).isEmpty());assertFalse(store.contains("vault"));assertEquals(0,AttachmentStore.count(base));
        NexaStore.setMarketRefreshMode(base,0);assertEquals(0,NexaStore.marketRefreshMode(base));
        AppPrefs.setMonitoringEnabled(base,false);
        assertTrue(AppPrefs.prefs(base).edit().putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        if(auth){
            assertTrue(NexaStore.setPin(base,PIN));
            // Exact R01 first-open finding: fresh SilentHub initialized these documented four built-ins.
            // Prepare that synthetic default state before no-write snapshots; no scheduling or active profile changes.
            java.util.Map<String,?> p0=snapshot(store);
            assertFalse(p0.containsKey("profiles"));assertFalse(p0.containsKey("profiles_initialized"));
            java.util.List<NexaStore.Profile> builtins=NexaStore.profiles(base);
            assertEquals(4,builtins.size());String[] names={"جلسه","خواب","مطالعه","کار"};int[] minutes={60,480,90,120};
            for(int i=0;i<4;i++){NexaStore.Profile p=builtins.get(i);assertEquals(names[i],p.name);assertEquals(minutes[i],p.minutes);assertEquals(0,p.mode);assertEquals(i<2,p.allowedCalls);}
            java.util.Map<String,?> p1=snapshot(store);java.util.Set<String> changed=new java.util.TreeSet<>(p1.keySet());changed.removeAll(p0.keySet());
            assertEquals(new java.util.TreeSet<>(Arrays.asList("profiles","profiles_initialized")),changed);
            for(String key:p0.keySet())assertEquals("existing synthetic key unchanged",p0.get(key),p1.get(key));
            assertTrue(NexaStore.schedules(base).isEmpty());assertFalse(AppPrefs.isMonitoringEnabled(base));
        }SecurityGate.lock();
    }
    private void runPartition(String name,R[] partition)throws Exception{
        init(partition==C);
        UiAutomation auto=inst.getUiAutomation();AccessibilityServiceInfo info=auto.getServiceInfo();int oldFlags=info.flags;
        info.flags=oldFlags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;auto.setServiceInfo(info);
        try{
            assertEquals(23,NexaTaskCatalog.all().size());
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                stem=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
                for(R r:partition){
                    if(r.target==SettingsActivity.class){
                        assertTrue(AppPrefs.prefs(base).edit().remove(RING_PREF).commit());actualRoute(r,"missing-default");
                        assertTrue(AppPrefs.prefs(base).edit().putLong(RING_PREF,120_000L).commit());actualRoute(r,"existing-nondefault");
                    }else actualRoute(r,"ordinary");
                }
            }
            assertEquals(partition.length*4+(partition==C?4:0),entries);
        }finally{
            AccessibilityServiceInfo restore=auto.getServiceInfo();restore.flags=oldFlags;auto.setServiceInfo(restore);SecurityGate.lock();
            writeReport(name,partition.length*4+(partition==C?4:0));
        }
    }
    private void writeReport(String partition,int expected)throws Exception{
        JSONObject report=new JSONObject().put("schema",1).put("scope","Fresh synthetic native view audit only").put("version",BuildConfig.VERSION_CODE)
          .put("partition",partition).put("syntheticBuiltInProfilesPrepared",partition.equals("tools")).put("expectedEntrances",expected).put("completedEntrances",entries).put("screenshots",0).put("secureDraws",0).put("routes",routes)
          .put("limitations","One measured laid-out hierarchy per distinct route/mode, no screenshots, no private text sampled, empty-record sections except isolated synthetic fixtures. Unknown gradient/span contrast not claimed. No device permissions, settings switches, network, mic, calls or SMS exercised. Settings uses two controlled synthetic duration states; absence materialization is explicitly NOT zero-write, and existing nondefault must stay exact. Legacy Integer and String representations were not tested. Local navigation recents in separate prefs are excluded from business-domain comparison.");
        File dir=new File(base.getCacheDir(),"broad-route-proof");assertTrue(dir.isDirectory()||dir.mkdirs());
        try(FileOutputStream out=new FileOutputStream(new File(dir,partition+".json"))){out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
    }
    private java.util.Map<String,?> snapshot(SharedPreferences p){return new java.util.HashMap<>(p.getAll());}
    private void sameDomain(java.util.Map<String,?> before,SharedPreferences p,String role)throws Exception{
        java.util.Map<String,?> after=snapshot(p);java.util.Set<String> keys=new java.util.TreeSet<>(before.keySet());keys.addAll(after.keySet());
        java.util.List<String> diff=new java.util.ArrayList<>();for(String k:keys)if(!java.util.Objects.equals(before.get(k),after.get(k))||before.containsKey(k)!=after.containsKey(k))diff.add(k);
        assertTrue("Unexpected keys changed in "+role+": "+diff,diff.isEmpty());
    }
    private void actualRoute(R r,String scenario)throws Exception{
        NexaTaskCatalog.Entry route=NexaTaskCatalog.byClassName(r.target.getName());assertNotNull(route);assertEquals(r.directory,route.title);assertEquals(r.group,route.group);
        Activity directory=null,page=null,unlock=null;
        Instrumentation.ActivityMonitor m=inst.addMonitor(r.target.getName(),null,false);
        Instrumentation.ActivityMonitor auth=r.target==SettingsActivity.class?inst.addMonitor(UnlockActivity.class.getName(),null,false):null;
        JSONObject current=new JSONObject().put("route",r.target.getSimpleName()).put("mode",stem).put("scenario",scenario).put("directoryTitle",r.directory).put("expectedPageTitle",r.title);
        java.util.List<String> prefChanges=java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        SharedPreferences.OnSharedPreferenceChangeListener observer=(p,k)->prefChanges.add(k);boolean observing=false;
        JSONArray stages=new JSONArray();current.put("stages",stages);boolean recorded=false;
        try{
            if(auth!=null)SecurityGate.lock();
            java.util.Map<String,?> before=snapshot(store),prefsBefore=snapshot(AppPrefs.prefs(base));
            if(auth!=null){
                if("missing-default".equals(scenario))assertFalse(prefsBefore.containsKey(RING_PREF));
                else assertEquals(Long.valueOf(120_000L),prefsBefore.get(RING_PREF));
                AppPrefs.prefs(base).registerOnSharedPreferenceChangeListener(observer);observing=true;
            }
            directory=inst.startActivitySync(new Intent(base,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(directory);
            final Activity d=directory;
            revealAndClick(awaitDescription(d,GROUPS[r.group]+"، نمایش دسته",false));
            inst.runOnMainSync(()->{EditText search=d.findViewById(android.R.id.content).findViewWithTag("nexa_directory_search_field");assertNotNull(search);search.setText(r.directory);});inst.waitForIdleSync();
            String expected=r.directory+"، "+route.detail+"، باز کردن";
            View card=awaitDescription(d,expected,false);
            final int[] matches={0};inst.runOnMainSync(()->matches[0]=countDescription(d.findViewById(android.R.id.content),expected));assertEquals("unique filtered destination",1,matches[0]);
            revealAndClick(card);page=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(r.target.getSimpleName(),page);assertSame(r.target,page.getClass());
            if(auth!=null){
                unlock=inst.waitForMonitorWithTimeout(auth,9000);assertNotNull("real Settings unlock",unlock);awaitFocus(unlock);assertTrue(secure(unlock));
                final Activity u=unlock;inst.runOnMainSync(()->{EditText input=find(u.findViewById(android.R.id.content),EditText.class);assertNotNull(input);assertTrue(input.getTransformationMethod() instanceof PasswordTransformationMethod);assertFalse(input.isSaveEnabled());input.setText(PIN);});
                revealAndClick(awaitText(u,R03Appearance.isOrbit(base)?"ورود امن":"ورود با PIN",false));awaitFocus(page);assertTrue(SecurityGate.isUnlocked());current.put("actualSettingsUnlock",true);
            }else awaitFocus(page);
            current.put("secure",secure(page));if(r.target==PersonalFinanceActivity.class||r.target==SettingsActivity.class)assertTrue(secure(page));
            current.put("widthDp",page.getResources().getDisplayMetrics().widthPixels/page.getResources().getDisplayMetrics().density);current.put("fontScale",page.getResources().getConfiguration().fontScale);
            assertEquals(View.LAYOUT_DIRECTION_RTL,page.getWindow().getDecorView().getLayoutDirection());
            reveal(awaitText(page,r.title,false));current.put("actualTitleAndRole",true);
            if(auth!=null){assertRingSelection(page,"missing-default".equals(scenario)?"تا تأیید من زنگ بزند":"۲ دقیقه");current.put("selectedDurationMatchesScenario",true);}
            // The two Settings cases test distinct preference states; measure the hierarchy only once per mode.
            if(!"missing-default".equals(scenario))stages.put(audit(page,"initial"));
            final Activity p=page;final int[] extent={0,0};inst.runOnMainSync(()->{ScrollView sc=find(p.findViewById(android.R.id.content),ScrollView.class);if(sc!=null&&sc.getChildCount()>0){extent[0]=Math.max(0,sc.getChildAt(0).getHeight()-sc.getHeight());sc.scrollTo(0,sc.getChildAt(0).getHeight());extent[1]=sc.getScrollY();}});inst.waitForIdleSync();
            current.put("bottomScrollY",extent[1]).put("scrollExtentApprox",extent[0]);if(extent[0]>UiKit.dp(base,48))assertTrue("scrollable destination reaches further content",extent[1]>0);
            View back=optionalDescription(page,"بازگشت",false);if(back==null)back=awaitText(page,"بازگشت",false);revealAndClick(back);awaitFocus(directory);
            final Activity dd=directory;inst.runOnMainSync(()->{EditText search=dd.findViewById(android.R.id.content).findViewWithTag("nexa_directory_search_field");assertNotNull(search);assertEquals(r.directory,search.getText().toString());assertNotNull(lookup(dd.findViewById(android.R.id.content),GROUPS[r.group]+"، انتخاب‌شده",true,false));});
            current.put("returnedToSameDirectoryQueryAndCategory",true);
            sameDomain(before,store,"nexa_store");
            if("missing-default".equals(scenario)){
                java.util.Map<String,Object> expectedPrefs=new java.util.HashMap<>();expectedPrefs.putAll(prefsBefore);expectedPrefs.put(RING_PREF,Long.valueOf(0L));
                sameDomain(expectedPrefs,AppPrefs.prefs(base),"exact absent-to-default representation only");
                assertEquals(Collections.singletonList(RING_PREF),new java.util.ArrayList<>(prefChanges));
                current.put("domainReadOnly",false).put("defaultMaterialization",true).put("onlyEffectivePreferenceChange",RING_PREF);
            }else{
                sameDomain(prefsBefore,AppPrefs.prefs(base),"AppPrefs");current.put("domainReadOnly",true);
                if(auth!=null){assertTrue("nondefault must not generate effective preference changes",prefChanges.isEmpty());current.put("existingNondefaultPreserved",true);}
            }
            current.put("completed",true);entries++;routes.put(current);recorded=true;
        }finally{if(observing)AppPrefs.prefs(base).unregisterOnSharedPreferenceChangeListener(observer);if(!recorded){current.put("completed",false);routes.put(current);}inst.removeMonitor(m);if(auth!=null)inst.removeMonitor(auth);finish(page);finish(unlock);finish(directory);if(auth!=null)SecurityGate.lock();}
    }
    private void assertRingSelection(Activity page,String expected){
        inst.runOnMainSync(()->{java.util.List<Spinner> matches=new java.util.ArrayList<>();collectRingSpinners(page.findViewById(android.R.id.content),matches);assertEquals("unique real duration spinner",1,matches.size());Spinner s=matches.get(0);assertNotNull(s.getSelectedItem());assertEquals(expected,String.valueOf(s.getSelectedItem()));});
    }
    private static void collectRingSpinners(View v,java.util.List<Spinner> out){
        if(v==null)return;if(v instanceof Spinner){Spinner s=(Spinner)v;android.widget.SpinnerAdapter a=s.getAdapter();if(a!=null&&a.getCount()==5&&"تا تأیید من زنگ بزند".equals(String.valueOf(a.getItem(0))))out.add(s);}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collectRingSpinners(g.getChildAt(i),out);}
    }
    private static int countDescription(View v,String expected){if(v==null||v.getVisibility()!=View.VISIBLE)return 0;int n=expected.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())?1:0;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)n+=countDescription(g.getChildAt(i),expected);}return n;}
    private static final class Q {
        final String id,label,detail,form;final Class<? extends Activity> target;final boolean dialog;
        Q(String i,String l,String d,Class<? extends Activity> t,String f,boolean popup){id=i;label=l;detail=d;target=t;form=f;dialog=popup;}
    }
    private static final Q[] QUICK={
        new Q("personal_finance","ثبت درآمد یا هزینه","مبلغ، حساب و دستهٔ تراکنش",PersonalFinanceActivity.class,"آماده‌سازی اولین ثبت",true),
        new Q("bills","ثبت قبض یا قسط","مبلغ و سررسید پرداخت",BillsActivity.class,"سررسید جدید",true),
        new Q("ledger","بدهی یا طلب","انتخاب طرف‌حساب و ورود مستقیم به فرم ثبت",LedgerActivity.class,"طرف‌حساب تراکنش جدید",true),
        new Q("assets","ثبت دارایی","اضافه کردن سرمایه و اموال",AssetsActivity.class,"ثبت خرید",true),
        new Q("reminder","یادآور جدید","تاریخ، ساعت و تکرار",ReminderEditActivity.class,"یادآور جدید",false),
        new Q("todo","کار جدید","افزودن کار انجام‌دادنی",NexaListActivity.class,"کار جدید",true),
        new Q("shopping","قلم خرید جدید","افزودن به فهرست خرید",NexaListActivity.class,"ساخت لیست و ثبت اولین قلم",true),
        new Q("occasion","مناسبت جدید","تولد و سالگرد",OccasionEditActivity.class,"افزودن مناسبت",false),
        new Q("medicine","داروی جدید","باز کردن فرم دارو و هشدار مصرف",MedicineActivity.class,"💊 داروی جدید",true),
        new Q("docs","مدرک جدید","اسناد و انقضا",DocsActivity.class,"مدرک جدید",true),
        new Q("case","پرونده جدید","امور حقوقی",CaseActivity.class,"پرونده جدید",true),
        new Q("homecare","سرویس خانه","نگهداری دوره‌ای",HomeCareActivity.class,"سرویس جدید منزل",true),
        new Q("vehicle","وسیله نقلیه جدید","ثبت خودرو؛ سرویس و سوخت از دفترچه خودرو",GarageActivity.class,"وسیله جدید",true),
        new Q("voice","ثبت صوتی","ثبت فرمان با گفتار",VoiceQuickAddActivity.class,"ثبت صوتی نکسا",false)
    };
    private final JSONArray navFlows=new JSONArray(),todayFlows=new JSONArray(),financeFlows=new JSONArray();
    @Test public void actualQuickAndUserFlows()throws Exception{
        init(false);UiAutomation auto=inst.getUiAutomation();AccessibilityServiceInfo info=auto.getServiceInfo();int oldFlags=info.flags;
        info.flags=oldFlags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;auto.setServiceInfo(info);
        try{
            assertEquals(14,QuickAddActivity.routes().length);
            // Only raw local synthetic fixtures. No scheduling service/permission request is invoked.
            long when=System.currentTimeMillis()-120000L;
            NexaStore.Reminder reminder=new NexaStore.Reminder();reminder.id="audit303-reminder";reminder.title="نمونه زمان‌بندی ۳۰۳";reminder.whenMillis=when;reminder.active=true;reminder.done=false;reminder.sourceKey="";
            NexaStore.saveReminders(base,Collections.singletonList(reminder));
            NexaStore.TodoItem task=new NexaStore.TodoItem();task.id="audit303-todo";task.title="نمونه کار ۳۰۳";task.dueMillis=when;task.done=false;NexaStore.saveTodos(base,Collections.singletonList(task));
            NexaStore.BillItem bill=new NexaStore.BillItem();bill.id="audit303-bill";bill.title="نمونه سررسید ۳۰۳";bill.amount=1234L;bill.dueDate=when;bill.paid=false;bill.recurrence="none";NexaStore.saveBills(base,Collections.singletonList(bill));
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                stem=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
                for(Q q:QUICK)actualQuick(q);
                actualNavTodayFinance();
            }
            assertEquals(56,entries);assertEquals(4,navFlows.length());assertEquals(12,todayFlows.length());assertEquals(4,financeFlows.length());
        }finally{
            AccessibilityServiceInfo restore=auto.getServiceInfo();restore.flags=oldFlags;auto.setServiceInfo(restore);
            JSONObject report=new JSONObject().put("schema",1).put("scope","Fresh synthetic native user-flow audit only").put("version",BuildConfig.VERSION_CODE)
                .put("expectedEntrances",56).put("completedEntrances",entries).put("screenshots",0).put("secureDraws",0)
                .put("quickRoutes",routes).put("primaryNavFlows",navFlows).put("todayFlows",todayFlows).put("financeFlows",financeFlows)
                .put("limitations","No Home launch: fresh application startup opens account/permission setup; earlier Build302 actual Home evidence remains separate. Dialog title/negative control observed through real app accessibility window, no dialog contrast claim. No microphone, network, payment, save, permissions, device setting or active scheduler action.");
            File dir=new File(base.getCacheDir(),"broad-route-proof");assertTrue(dir.isDirectory()||dir.mkdirs());
            try(FileOutputStream out=new FileOutputStream(new File(dir,"user-flows.json"))){out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
        }
    }
    private void actualQuick(Q q)throws Exception{
        Activity root=null,page=null;Instrumentation.ActivityMonitor m=inst.addMonitor(q.target.getName(),null,false);
        JSONObject row=new JSONObject().put("mode",stem).put("id",q.id).put("target",q.target.getSimpleName()).put("label",q.label).put("actualFormTitle",q.form);
        boolean recorded=false;
        try{
            java.util.Map<String,?> before=snapshot(store),prefsBefore=snapshot(AppPrefs.prefs(base));
            root=inst.startActivitySync(new Intent(base,QuickAddActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(root);final Activity r=root;
            View input=awaitDescription(root,"جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی",false);assertTrue(input instanceof EditText);
            inst.runOnMainSync(()->((EditText)input).setText(q.label));inst.waitForIdleSync();
            String desc=q.label+"، "+q.detail;View entry=awaitDescription(root,desc,false);
            final int[] matches={0};inst.runOnMainSync(()->matches[0]=countDescription(r.findViewById(android.R.id.content),desc));assertEquals(1,matches[0]);revealAndClick(entry);
            page=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(q.id,page);assertSame(q.target,page.getClass());
            if(q.dialog){
                Rect title=awaitPopupOption(q.form);assertNotNull("Actual form title missing: "+q.id,title);
                Rect cancel=cancelFocusedDialog(q.form);assertNotNull("Actual cancel missing: "+q.id,cancel);row.put("cancelWidthDp",cancel.width()/base.getResources().getDisplayMetrics().density);row.put("cancelHeightDp",cancel.height()/base.getResources().getDisplayMetrics().density);
                awaitFocus(page);
            }else{
                awaitFocus(page);reveal(awaitText(page,q.form,false));
                if("voice".equals(q.id)){assertTrue(secure(page));assertNotNull(awaitDescription(page,"متن فرمان قابل ویرایش",false));}
            }
            row.put("formRoleMatchesLabel",true);if("shopping".equals(q.id))row.put("emptyListCombinedItemForm",true);
            row.put("secureActivity",secure(page));returnByHeader(page,q.target==AssetsActivity.class?"بازگشت از بخش دارایی‌ها":"بازگشت");awaitFocus(root);
            final Activity rr=root;inst.runOnMainSync(()->assertEquals(q.label,((EditText)lookup(rr.findViewById(android.R.id.content),"جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی",true,false)).getText().toString()));
            sameDomain(before,store,"quick "+q.id);sameDomain(prefsBefore,AppPrefs.prefs(base),"quick AppPrefs "+q.id);
            row.put("sameQuery",true).put("domainReadOnly",true).put("completed",true);routes.put(row);entries++;recorded=true;
        }finally{if(!recorded){row.put("completed",false);routes.put(row);}inst.removeMonitor(m);finish(page);finish(root);}
    }
    private void returnByHeader(Activity page,String desc){View back=optionalDescription(page,desc,false);if(back==null)back=awaitText(page,"بازگشت",false);revealAndClick(back);}
    private Activity follow(Activity origin,Class<? extends Activity> target,String description,boolean partial){
        Instrumentation.ActivityMonitor m=inst.addMonitor(target.getName(),null,false);
        try{revealAndClick(awaitDescription(origin,description,partial));Activity next=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(target.getSimpleName(),next);assertSame(target,next.getClass());return next;}finally{inst.removeMonitor(m);}
    }
    private void selected(Activity a,String label){assertNotNull(awaitDescription(a,label+"، برگه انتخاب‌شده",false));}
    private void actualNavTodayFinance()throws Exception{
        Activity dir=null,today=null,quick=null,finance=null;
        JSONObject nav=new JSONObject().put("mode",stem).put("homeLaunchTested",false).put("homeExclusion","Fresh Home startup includes account/permission setup; not triggered");
        JSONArray measured=new JSONArray();nav.put("measuredTabs",measured);
        java.util.Map<String,?> before=snapshot(store),prefsBefore=snapshot(AppPrefs.prefs(base));
        try{
            dir=inst.startActivitySync(new Intent(base,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(dir);selected(dir,"بخش‌ها");measured.put(audit(dir,"directory"));
            today=follow(dir,TodayActivity.class,"امروز، باز کردن",false);awaitFocus(today);selected(today,"امروز");measured.put(audit(today,"today"));
            directToday(today,ReminderEditActivity.class,"، نمونه زمان‌بندی ۳۰۳، ","reminder");
            directToday(today,NexaListActivity.class,"، نمونه کار ۳۰۳، ","todo");
            directToday(today,BillsActivity.class,"، نمونه سررسید ۳۰۳، ","bill");
            quick=follow(today,QuickAddActivity.class,"ثبت سریع، باز کردن",false);awaitFocus(quick);selected(quick,"ثبت سریع");measured.put(audit(quick,"quick"));
            finance=follow(quick,PersonalFinanceActivity.class,"مالی، باز کردن",false);awaitFocus(finance);selected(finance,"مالی");measured.put(audit(finance,"finance"));
            View create=awaitText(finance,"＋ ثبت درآمد یا هزینه",false);revealAndClick(create);assertNotNull(awaitPopupOption("آماده‌سازی اولین ثبت"));Rect cancel=awaitPopupOption("انصراف");assertNotNull(cancel);tap(cancel);awaitFocus(finance);
            sameDomain(before,store,"nav/Today/finance");sameDomain(prefsBefore,AppPrefs.prefs(base),"nav AppPrefs");
            financeFlows.put(new JSONObject().put("mode",stem).put("firstRegistrationFromPrimaryFinance",true).put("cancelledNoWrite",true));
            nav.put("completedTabs",new JSONArray(Arrays.asList("بخش‌ها","امروز","ثبت سریع","مالی"))).put("domainReadOnly",true);navFlows.put(nav);
        }finally{finish(finance);finish(quick);finish(today);finish(dir);}
    }
    private void directToday(Activity today,Class<? extends Activity> target,String desc,String kind)throws Exception{
        Activity dest=null;java.util.Map<String,?> before=snapshot(store);
        try{
            dest=follow(today,target,desc,true);final Activity page=dest;
            if("reminder".equals(kind)){awaitFocus(dest);assertEquals("audit303-reminder",dest.getIntent().getStringExtra("edit_id"));returnByHeader(dest,"بازگشت");}
            else if("todo".equals(kind)){awaitFocus(dest);long end=SystemClock.elapsedRealtime()+6000;boolean ready=false;while(SystemClock.elapsedRealtime()<end){final boolean[] ok={false};inst.runOnMainSync(()->{View v=page.findViewById(android.R.id.content).findViewWithTag("nexa_todo_row_audit303-todo");ok[0]=v!=null&&v.isAttachedToWindow()&&v.isSelected();});if(ok[0]){ready=true;break;}SystemClock.sleep(80);}assertTrue("exact selected todo",ready);returnByHeader(dest,"بازگشت");}
            else {assertNotNull(awaitPopupOption("نمونه سررسید ۳۰۳"));assertNotNull(awaitPopupOption("پرداخت شد"));inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);awaitFocus(dest);returnByHeader(dest,"بازگشت");}
            awaitFocus(today);sameDomain(before,store,"Today "+kind);todayFlows.put(new JSONObject().put("mode",stem).put("kind",kind).put("exactSyntheticRecord",true).put("domainReadOnly",true));
        }finally{finish(dest);}
    }
    private boolean secure(Activity a){return (a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;}
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private void awaitFocus(Activity a){
        long end=SystemClock.elapsedRealtime()+9000;
        while(SystemClock.elapsedRealtime()<end){boolean[] okay={false};inst.runOnMainSync(()->okay[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(okay[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}
        fail("Actual activity never resumed: "+a.getClass().getSimpleName());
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
    private Rect screenBounds(View v){Rect[] r={null};inst.runOnMainSync(()->{Rect visible=new Rect();assertTrue(v.getGlobalVisibleRect(visible)&&v.isShown()&&v.isEnabled());assertTrue(visible.width()>=v.getWidth()-1&&visible.height()>=v.getHeight()-1);int[] at=new int[2];v.getLocationOnScreen(at);r[0]=new Rect(at[0],at[1],at[0]+v.getWidth(),at[1]+v.getHeight());});return r[0];}
    private void tap(Rect r){
        assertNotNull(r);assertTrue(r.width()>0&&r.height()>0);long down=SystemClock.uptimeMillis();
        MotionEvent press=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,r.exactCenterX(),r.exactCenterY(),0);press.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(press);}finally{press.recycle();}
        SystemClock.sleep(60);MotionEvent release=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,r.exactCenterX(),r.exactCenterY(),0);release.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(release);}finally{release.recycle();}inst.waitForIdleSync();
    }
    // One accessibility click on the real active, focused application dialog.
    // Wait for that window and its exact unique clickable button, not for a stale rectangle.
    private Rect cancelFocusedDialog(String title){
        UiAutomation auto=inst.getUiAutomation();long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){
            for(AccessibilityWindowInfo window:auto.getWindows()){
                if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||!window.isActive()||!window.isFocused())continue;
                AccessibilityNodeInfo root=window.getRoot();if(findPopup(root,title)==null)continue;
                java.util.List<AccessibilityNodeInfo> controls=new java.util.ArrayList<>();
                collectClickable(root,"انصراف",controls);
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
    private static final class Metrics {int controls,small,smallWithDelegate,unlabeled,texts,ellipsized,clipped,contrastChecked,contrastBelow,contrastUnknown;final JSONArray findings=new JSONArray();}
    private JSONObject audit(Activity page,String stage)throws Exception{
        Metrics m=new Metrics();final Exception[] error={null};
        inst.runOnMainSync(()->{try{walk(page.findViewById(android.R.id.content),"root",page,m);}catch(Exception e){error[0]=e;}});
        if(error[0]!=null)throw error[0];
        return new JSONObject().put("stage",stage).put("controls",m.controls).put("under48dp",m.small).put("smallWithTouchDelegate",m.smallWithDelegate)
            .put("missingAccessibleLabel",m.unlabeled).put("textViews",m.texts).put("ellipsized",m.ellipsized).put("clipped",m.clipped)
            .put("contrastChecked",m.contrastChecked).put("contrastBelowThreshold",m.contrastBelow).put("contrastUnknown",m.contrastUnknown).put("findings",m.findings);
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
                    double ratio=contrast(fg,bg);float sp=t.getTextSize()/Math.max(.01f,scale);
                    boolean bold=t.getTypeface()!=null&&(t.getTypeface().getStyle()&Typeface.BOLD)!=0;
                    double min=(sp>=18f||(bold&&sp>=14f))?3.0:4.5;
                    if(ratio+0.01<min){m.contrastBelow++;finding(m,path,v,"measured_text_contrast_below_"+min,ratio);}
                }
            }
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){
            View child=g.getChildAt(i);
            if(!(g instanceof HorizontalScrollView)&&child.getVisibility()==View.VISIBLE&&child.getWidth()>0&&(child.getLeft()<-1||child.getRight()>g.getWidth()+1)){
                finding(m,path+"/"+i,child,"child_horizontal_bounds_exceeded",Math.max(-child.getLeft(),child.getRight()-g.getWidth()));
            }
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
