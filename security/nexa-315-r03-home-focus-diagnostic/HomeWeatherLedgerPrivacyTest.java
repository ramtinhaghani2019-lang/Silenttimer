package com.example.silenttimer;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

/** Disposable regression fixture only. Actual native route and view accessibility, no transaction save. */
public class HomeWeatherLedgerPrivacyTest {
    private static final String SHOW="مبالغ پنهان هستند؛ نمایش مبالغ",HIDE="مبالغ نمایش داده می‌شوند؛ پنهان‌کردن مبالغ";
    private static final long[] VALUES={900701,170103,900203,160109,730598,740094,9496};
    private final Instrumentation i=InstrumentationRegistry.getInstrumentation();
    private final Context c=ApplicationProvider.getApplicationContext();
    private final Set<Activity> deferredHomeGuide=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final String GUIDE_TITLE="یک دسترسی Nexa غیرفعال شده",GUIDE_LATER="بعداً";
    private static String safeId(CharSequence v){return v!=null&&v.length()<=160&&v.toString().matches("[A-Za-z0-9._:/$-]+")?v.toString():"none";}
    private boolean homeFocused(Activity home){
        final boolean[] ok={false};i.runOnMainSync(()->{
            ArrayList<Activity> matches=new ArrayList<>();
            for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                if(a.getClass()==MainActivity.class&&!a.isFinishing()&&!a.isDestroyed())matches.add(a);
            ok[0]=matches.size()==1&&matches.get(0)==home&&home.hasWindowFocus()&&home.getWindow().getDecorView().isShown();
        });return ok[0];
    }
    private boolean homeResumedWithoutFocus(Activity home){
        final boolean[] ok={false};i.runOnMainSync(()->{
            ArrayList<Activity> matches=new ArrayList<>();
            for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                if(a.getClass()==MainActivity.class&&!a.isFinishing()&&!a.isDestroyed())matches.add(a);
            ok[0]=matches.size()==1&&matches.get(0)==home&&home.getWindow().getDecorView().isShown()&&!home.hasWindowFocus();
        });return ok[0];
    }
    private void collectGuideNodes(AccessibilityNodeInfo node,String value,List<AccessibilityNodeInfo> hits){
        if(node==null)return;
        try{
            if(value.equals(text(node.getText()))&&node.isVisibleToUser()&&c.getPackageName().contentEquals(text(node.getPackageName())))
                hits.add(AccessibilityNodeInfo.obtain(node));
            for(int n=0;n<node.getChildCount();n++)collectGuideNodes(node.getChild(n),value,hits);
        }finally{node.recycle();}
    }
    private AccessibilityNodeInfo appNode(String value){
        AccessibilityNodeInfo root=i.getUiAutomation().getRootInActiveWindow();
        if(root==null)return null;
        if(!c.getPackageName().contentEquals(text(root.getPackageName()))){root.recycle();return null;}
        List<AccessibilityNodeInfo> hits=new ArrayList<>();collectGuideNodes(root,value,hits);
        if(hits.size()==1)return hits.get(0);
        for(AccessibilityNodeInfo n:hits)n.recycle();return null;
    }
    private List<Boolean> permissionState(){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        AlarmManager am=c.getSystemService(AlarmManager.class);
        android.os.PowerManager pm=c.getSystemService(android.os.PowerManager.class);
        int granted=android.content.pm.PackageManager.PERMISSION_GRANTED;
        return Arrays.asList(android.os.Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==granted,
            android.os.Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms(),
            android.os.Build.VERSION.SDK_INT<34||nm.canUseFullScreenIntent(),
            pm.isIgnoringBatteryOptimizations(c.getPackageName()),nm.isNotificationPolicyAccessGranted(),
            c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==granted,
            c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==granted);
    }
    // Normal user action ONLY when exact visible Nexa permission guide is observed.
    // Never dismiss unknown windows or select the settings/enable option.
    private void deferKnownHomeGuideOnce(Activity home){
        if(deferredHomeGuide.contains(home)||!homeResumedWithoutFocus(home))return;
        AccessibilityNodeInfo title=appNode(GUIDE_TITLE);if(title==null)return;
        try{
            if(!title.refresh()||!title.isVisibleToUser()||!c.getPackageName().contentEquals(text(title.getPackageName())))return;
            AccessibilityNodeInfo later=appNode(GUIDE_LATER);if(later==null)return;
            try{
                if(!later.refresh()||!later.isVisibleToUser()||!later.isEnabled()||!later.isClickable()||title.getWindowId()!=later.getWindowId()||
                        !c.getPackageName().contentEquals(text(later.getPackageName()))||!homeResumedWithoutFocus(home))return;
                List<Boolean> before=permissionState();
                assertTrue("Actual known permission-guide Later action",later.performAction(AccessibilityNodeInfo.ACTION_CLICK));
                deferredHomeGuide.add(home);i.waitForIdleSync();assertEquals("No permission or system access status change",before,permissionState());
                android.util.Log.i("Nexa315HomeQA","Observed exact Nexa permission guide; selected Later once; no settings/permission action");
            }finally{later.recycle();}
        }finally{title.recycle();}
    }
    private String homeWindowMetadata(){
        java.util.concurrent.FutureTask<String> task=new java.util.concurrent.FutureTask<>(()->{
            StringBuilder b=new StringBuilder();android.app.UiAutomation u=i.getUiAutomation();
            AccessibilityNodeInfo active=u.getRootInActiveWindow();
            if(active!=null)try{
                b.append("activePackage=").append(safeId(active.getPackageName())).append(";activeClass=").append(safeId(active.getClassName()));
                android.view.accessibility.AccessibilityWindowInfo w=active.getWindow();
                if(w!=null)try{b.append(";activeType=").append(w.getType()).append(";focused=").append(w.isFocused());}finally{w.recycle();}
            }finally{active.recycle();}
            List<android.view.accessibility.AccessibilityWindowInfo> windows=u.getWindows();int n=0;
            if(windows!=null)for(android.view.accessibility.AccessibilityWindowInfo w:windows)try{
                if(n++>=16)continue;b.append(";windowType=").append(w.getType()).append(",focused=").append(w.isFocused());
                AccessibilityNodeInfo v=w.getRoot();if(v!=null)try{b.append(",package=").append(safeId(v.getPackageName())).append(",class=").append(safeId(v.getClassName()));}finally{v.recycle();}
            }finally{w.recycle();}
            // Narrow selected system window identity/type/owner UID, never raw title/text.
            java.util.regex.Pattern id=java.util.regex.Pattern.compile("Window\\{([0-9a-f]+)\\s+u[0-9]+\\s+([^}]+)\\}");
            java.util.regex.Pattern component=java.util.regex.Pattern.compile("((?:android|com\\.[A-Za-z0-9_.]+)/(?:[A-Za-z0-9_.$]+))");
            java.util.regex.Pattern owner=java.util.regex.Pattern.compile("mOwnerUid=([0-9]+)"),type=java.util.regex.Pattern.compile("\\bty=([A-Za-z0-9_-]+)");
            Map<String,String> owners=new HashMap<>(),types=new HashMap<>();String focus="none",focusComponent="none",current="none";
            try(android.os.ParcelFileDescriptor.AutoCloseInputStream input=new android.os.ParcelFileDescriptor.AutoCloseInputStream(u.executeShellCommand("dumpsys -t 4 window"));
                java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8))){
                int lines=0,chars=0;String line;
                while(lines++<8192&&chars<300000&&(line=reader.readLine())!=null){
                    chars+=line.length();String t=line.trim();java.util.regex.Matcher m=id.matcher(t);
                    if(t.startsWith("Window #"))current=m.find()?m.group(1):"none";
                    if(!"none".equals(current)){
                        java.util.regex.Matcher o=owner.matcher(t),ty=type.matcher(t);
                        if(o.find())owners.putIfAbsent(current,o.group(1));if(ty.find())types.putIfAbsent(current,ty.group(1));
                    }
                    if(t.startsWith("mCurrentFocus=")&&m.find()){
                        focus=m.group(1);java.util.regex.Matcher x=component.matcher(m.group(2));focusComponent=x.find()?x.group(1):"none";
                    }
                }
            }catch(Exception unavailable){b.append(";dumpsysStatus=").append(unavailable.getClass().getSimpleName());}
            return b.append(";focusComponent=").append(focusComponent).append(";focusOwnerUid=").append(owners.getOrDefault(focus,"none")).append(";focusType=").append(types.getOrDefault(focus,"none")).toString();
        });
        Thread reader=new Thread(task,"Nexa315HomeFocusMetadata");reader.setDaemon(true);reader.start();
        try{return task.get(6,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception unavailable){task.cancel(true);return "windowMetadata="+unavailable.getClass().getSimpleName();}
    }
    private MainActivity awaitHome(MainActivity home,String phase){
        long end=SystemClock.elapsedRealtime()+10000;
        while(SystemClock.elapsedRealtime()<end){
            if(homeFocused(home)){i.waitForIdleSync();if(homeFocused(home))return home;}
            deferKnownHomeGuideOnce(home);
            SystemClock.sleep(70);
        }
        throw new AssertionError(NexaNativeLifecycleTestHarness.describe(i,home,phase)+"; guideDeferred="+deferredHomeGuide.contains(home)+"; "+homeWindowMetadata());
    }
    private static String text(CharSequence s){return s==null?"":s.toString();}
    private static String digits(CharSequence s){return NumberFormatUtil.toLatin(text(s)).replace(",","").replace("٬","");}
    private static void assertNoAmounts(CharSequence s){String t=digits(s);for(long n:VALUES)assertFalse("Amount in ordinary display",t.contains(Long.toString(n)));}
    private static void assertMaskedTree(View v){
        if(v==null||!v.isShown())return;
        assertNoAmounts(v.getContentDescription());
        if(v instanceof TextView)assertNoAmounts(((TextView)v).getText());
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)assertMaskedTree(g.getChildAt(n));}
    }
    private static void assertMaskedAccessibility(AccessibilityNodeInfo node){
        if(node==null)return;
        try{assertNoAmounts(node.getText());assertNoAmounts(node.getContentDescription());for(int n=0;n<node.getChildCount();n++)assertMaskedAccessibility(node.getChild(n));}finally{node.recycle();}
    }
    private static boolean containsNumber(View v,long value){
        if(v==null||!v.isShown())return false;
        if(v instanceof TextView&&digits(((TextView)v).getText()).contains(Long.toString(value)))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)if(containsNumber(g.getChildAt(n),value))return true;}
        return false;
    }
    private static View find(View v,String value,boolean desc){
        if(v==null||!v.isShown())return null;
        if(value.equals(desc?text(v.getContentDescription()):v instanceof TextView?text(((TextView)v).getText()):""))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++){View hit=find(g.getChildAt(n),value,desc);if(hit!=null)return hit;}}
        return null;
    }
    private static AccessibilityNodeInfo findNode(AccessibilityNodeInfo v,String value,boolean desc){
        if(v==null)return null;
        if(value.equals(text(desc?v.getContentDescription():v.getText()))&&v.isVisibleToUser())return v;
        for(int n=0;n<v.getChildCount();n++){AccessibilityNodeInfo hit=findNode(v.getChild(n),value,desc);if(hit!=null){v.recycle();return hit;}}
        v.recycle();return null;
    }
    private static boolean nodeHasNumber(AccessibilityNodeInfo node,long amount){
        if(node==null)return false;
        try{
            if(node.isVisibleToUser()&&(digits(node.getText()).contains(Long.toString(amount))||digits(node.getContentDescription()).contains(Long.toString(amount))))return true;
            for(int n=0;n<node.getChildCount();n++)if(nodeHasNumber(node.getChild(n),amount))return true;
            return false;
        }finally{node.recycle();}
    }
    private void waitAmount(long amount){
        long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){if(nodeHasNumber(i.getUiAutomation().getRootInActiveWindow(),amount))return;SystemClock.sleep(70);}
        throw new AssertionError("Exact synthetic amount not visible: "+amount);
    }
    private AccessibilityNodeInfo waitNode(String value,boolean desc){
        long end=SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<end){AccessibilityNodeInfo hit=findNode(i.getUiAutomation().getRootInActiveWindow(),value,desc);if(hit!=null)return hit;SystemClock.sleep(70);}
        throw new AssertionError("Native accessible target absent: "+value);
    }
    private void nodeClick(String value,boolean desc){
        AccessibilityNodeInfo node=waitNode(value,desc);
        try{assertTrue(node.refresh()&&node.isVisibleToUser()&&node.isEnabled());assertTrue(value,node.performAction(AccessibilityNodeInfo.ACTION_CLICK));}finally{node.recycle();}
        i.waitForIdleSync();
    }
    private void tap(Activity a,String label,boolean desc){
        MainActivity home=a instanceof MainActivity?(MainActivity)a:null;
        if(home!=null)awaitHome(home,"home before visible action");
        for(int attempt=0;attempt<2;attempt++){
            final View[] target={null};i.runOnMainSync(()->{
                target[0]=find(a.findViewById(android.R.id.content),label,desc);assertNotNull(label,target[0]);
                target[0].requestRectangleOnScreen(new android.graphics.Rect(0,0,target[0].getWidth(),target[0].getHeight()),true);
            });i.waitForIdleSync();
            final boolean[] noFocus={false};
            final String action=SHOW.equals(label)?"show":HIDE.equals(label)?"hide":"other";
            i.runOnMainSync(()->{
                android.graphics.Rect box=new android.graphics.Rect();
                boolean focus=a.hasWindowFocus(),shown=target[0].isShown(),visible=target[0].getGlobalVisibleRect(box);
                boolean current=find(a.findViewById(android.R.id.content),label,desc)==target[0];
                if(home!=null&&!focus){
                    // No action has been sent. Only the exact known permission
                    // guide may be deferred before reacquiring the target.
                    noFocus[0]=true;
                    android.util.Log.i("NexaBackDiag","home-preclick-focus-lost[0] action="+action
                      +",shown="+shown+",visible="+visible+",current="+current+",width="+box.width()+",height="+box.height());
                    return;
                }
                assertTrue("preclick "+action+" focus="+focus+" shown="+shown+" visible="+visible+" current="+current
                    +" width="+box.width()+" height="+box.height(),focus&&shown&&visible&&box.width()>0&&box.height()>0&&current);
                assertTrue("performClick "+action,target[0].performClick());
            });
            if(!noFocus[0]){i.waitForIdleSync();return;}
            // Never retry a click, dismiss unknown windows, or accept a missing target.
            if(attempt!=0||home==null||deferredHomeGuide.contains(home))
                fail("Home action interrupted before click: "+action+"; "+homeWindowMetadata());
            deferKnownHomeGuideOnce(home);
            assertTrue("Exact known permission guide observed before any click: "+action,deferredHomeGuide.contains(home));
            android.util.Log.i("NexaBackDiag","home-preclick-guide-confirmed[0] action="+action+"; no prior click, known Later action");
            awaitHome(home,"known guide deferred before visible action");
        }
        fail("native visible action not completed");
    }
    private void checkMasked(Activity a){i.runOnMainSync(()->assertMaskedTree(a.findViewById(android.R.id.content)));}
    private void checkShown(Activity a,long... values){i.runOnMainSync(()->{for(long n:values)assertTrue("Exact amount visible "+n,containsNumber(a.findViewById(android.R.id.content),n));});}
    private static NexaStore.LedgerParty party(String id,String name){NexaStore.LedgerParty p=new NexaStore.LedgerParty();p.id=id;p.name=name;return p;}
    private static NexaStore.LedgerEntry entry(String id,String party,String kind,long amount){NexaStore.LedgerEntry e=new NexaStore.LedgerEntry();e.id=id;e.partyId=party;e.kind=kind;e.amount=amount;e.dateMillis=System.currentTimeMillis()-10000;e.note="synthetic amount "+amount;return e;}
    private static void restore(SharedPreferences p,Map<String,?> snap){
        SharedPreferences.Editor e=p.edit().clear();
        for(Map.Entry<String,?> x:snap.entrySet()){
            Object v=x.getValue();String k=x.getKey();if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Float)e.putFloat(k,(Float)v);else if(v instanceof Set)e.putStringSet(k,(Set<String>)v);
        }assertTrue(e.commit());
    }
    private final class Fixture {
        final SharedPreferences store=c.getSharedPreferences("nexa_store",0), app=AppPrefs.prefs(c), style=c.getSharedPreferences(R03Appearance.STORE,0),theme=c.getSharedPreferences(R03HomeUi.STORE,0),layout=c.getSharedPreferences(HomeLayout.STORE,0),schedule=c.getSharedPreferences(HomeSchedule.STORE,0),weather=c.getSharedPreferences("nexa_weather",0);
        final SharedPreferences[] prefs={store,app,style,theme,layout,schedule,weather};
        final List<Map<String,?>> old=new ArrayList<>();
        final Set<Activity> baseline=NexaNativeLifecycleTestHarness.snapshot(i);
        String parties,entries,history,reminders;
        Fixture(){assertEquals("com.example.silenttimer.regression",c.getPackageName());for(SharedPreferences p:prefs)old.add(new HashMap<>(p.getAll()));}
        void seed(){
            assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic home/privacy QA","","","753196"));
            assertTrue(NexaStore.saveSecuritySettings(c,"753196",false,5,false,false));
            AppPrefs.setMonitoringEnabled(c,false);AppPrefs.setSetupCompleted(c,true);SecurityGate.lock();LedgerPrivacyUi.hide();
            assertTrue(layout.edit().clear().commit());assertTrue(schedule.edit().clear().commit());HomePresets.select(c,HomePresets.Mode.CUSTOM);
            // Empty selected city means opening existing weather cannot start an automatic fetch.
            assertTrue(weather.edit().clear().commit());
            NexaStore.saveLedgerParties(c,Arrays.asList(party("qa-credit","نمونه طلب"),party("qa-debt","نمونه بدهی")));
            NexaStore.saveLedgerEntries(c,Arrays.asList(entry("qa-c","qa-credit","CREDIT",900701),entry("qa-r","qa-credit","RECEIPT",170103),entry("qa-d","qa-debt","DEBT",900203),entry("qa-p","qa-debt","PAYMENT",160109)));
            parties=store.getString("ledger_parties",null);entries=store.getString("ledger_entries",null);
            history=store.getString("history",null);reminders=store.getString("reminders",null);
        }
        void unchanged(){
            assertEquals(parties,store.getString("ledger_parties",null));assertEquals(entries,store.getString("ledger_entries",null));
            assertEquals(history,store.getString("history",null));assertEquals(reminders,store.getString("reminders",null));
            assertEquals(730598,NexaStore.ledgerBalance(c,"qa-credit"));assertEquals(-740094,NexaStore.ledgerBalance(c,"qa-debt"));
            assertTrue(weather.getAll().isEmpty());
        }
        void close(Throwable primary){
            ArrayList<Runnable> steps=new ArrayList<>();
            steps.add(()->NexaNativeLifecycleTestHarness.finishFixtureActivities(i,baseline,UnlockActivity.class,WeatherActivity.class,PersonalFinanceActivity.class,LedgerActivity.class,MainActivity.class));
            steps.add(SecurityGate::lock);steps.add(LedgerPrivacyUi::hide);
            for(int n=0;n<prefs.length;n++){final int k=n;steps.add(()->restore(prefs[k],old.get(k)));}
            NexaNativeLifecycleTestHarness.cleanup(primary,steps.toArray(new Runnable[0]));
        }
    }
    private <T extends Activity>T start(Class<T> cls,Fixture f)throws Exception{
        T a=cls.cast(i.startActivitySync(new Intent(c,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        if(a instanceof MainActivity)return cls.cast(awaitHome((MainActivity)a,"actual MainActivity focus"));
        return NexaNativeLifecycleTestHarness.awaitFocused(i,cls,a,f.baseline,"actual "+cls.getSimpleName()+" focus",10000);
    }
    @Test public void actualHomeWeatherAndDebtEyeAllFourThemes()throws Exception{
        Fixture f=new Fixture();Throwable primary=null;
        try{
            f.seed();boolean permission=c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);LedgerPrivacyUi.hide();
                MainActivity home=start(MainActivity.class,f);
                i.runOnMainSync(()->{View v=home.findViewById(android.R.id.content);
                    assertNotNull(find(v,"هواشناسی؛ مشاهده وضعیت و پیش‌بینی هوا",true));
                    assertNull(find(v,"درآمد و هزینه شخصی",false));assertNull(find(v,"هزینه‌های امروز؛ دفتر درآمد و هزینه",true));
                    assertNotNull(find(v,"مالی، باز کردن",true));assertNotNull(find(v,SHOW,true));assertMaskedTree(v);
                });
                tap(home,SHOW,true);checkShown(home,730598,740094,170103,160109);
                tap(home,HIDE,true);checkMasked(home);
                tap(home,"هواشناسی؛ مشاهده وضعیت و پیش‌بینی هوا",true);
                WeatherActivity w=NexaNativeLifecycleTestHarness.awaitFocused(i,WeatherActivity.class,null,f.baseline,"actual weather destination",10000);
                i.runOnMainSync(()->assertNotNull(find(w.findViewById(android.R.id.content),"موقعیت فعلی من",false)));
                assertEquals(permission,c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED);
                i.runOnMainSync(w::finish);i.waitForIdleSync();
                awaitHome(home,"weather back to home");
                checkMasked(home);f.unchanged();
                i.runOnMainSync(home::finish);i.waitForIdleSync();
            }
        }catch(Exception|Error fail){primary=fail;throw fail;}finally{f.close(primary);}
    }
    @Test public void actualLedgerSummaryDetailAndNoWriteAcrossRevealHide()throws Exception{
        Fixture f=new Fixture();Throwable primary=null;
        try{
            f.seed();LedgerActivity ledger=start(LedgerActivity.class,f);checkMasked(ledger);
            tap(ledger,SHOW,true);checkShown(ledger,730598,740094);
            tap(ledger,HIDE,true);checkMasked(ledger);
            tap(ledger,"گزارش و خروجی  ▾",false);checkMasked(ledger);
            tap(ledger,SHOW,true);checkShown(ledger,900701,170103,900203,160109);
            tap(ledger,HIDE,true);checkMasked(ledger);
            tap(ledger,"طرف‌حساب نمونه طلب؛ بستانکار • ••••؛ باز کردن گردش حساب",true);
            AccessibilityNodeInfo eye=waitNode(SHOW,true);eye.recycle();
            assertMaskedAccessibility(i.getUiAutomation().getRootInActiveWindow());
            nodeClick(SHOW,true);AccessibilityNodeInfo shown=waitNode(HIDE,true);shown.recycle();
            waitAmount(730598);waitAmount(900701);waitAmount(170103);
            nodeClick(HIDE,true);assertMaskedAccessibility(i.getUiAutomation().getRootInActiveWindow());
            // Explicit edit is the only intentional raw amount exposure while display is hidden.
            nodeClick("ویرایش "+LedgerPresentation.label("CREDIT"),true);
            AccessibilityNodeInfo warning=waitNode("مبلغ واقعی فقط در این فرم ثبت/ویرایش نمایش داده می‌شود؛ مبالغ گردش و خلاصه همچنان پنهان هستند.",false);warning.recycle();
            waitAmount(900701);nodeClick("انصراف",false);
            assertMaskedAccessibility(i.getUiAutomation().getRootInActiveWindow());
            nodeClick("بستن",false);checkMasked(ledger);f.unchanged();
            // A new activity and explicit lock invalidation must never restore revealed amounts.
            tap(ledger,SHOW,true);assertTrue(LedgerPrivacyUi.shown(c));SecurityGate.lock();
            assertFalse(LedgerPrivacyUi.shown(c));AccessibilityNodeInfo hidden=waitNode(SHOW,true);hidden.recycle();checkMasked(ledger);f.unchanged();
        }catch(Exception|Error fail){primary=fail;throw fail;}finally{f.close(primary);}
    }
}
