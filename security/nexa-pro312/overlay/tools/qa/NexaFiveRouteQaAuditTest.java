package com.example.silenttimer;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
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

/** Actual native route audit on a separately fresh regression emulator.
 * Product data, security and callbacks are untouched. Only synthetic app-local fixtures.
 * No screenshot/draw of any secure window, no permissions, external data, or system settings.
 * Visual findings are measurements, not a declaration that all screens pass accessibility. */
public class NexaFiveRouteQaAuditTest {
    private static final String PKG="com.example.silenttimer.regression";
    private static final String PIN="2468";
    private static final String VAULT_TITLE="نمونه محرمانه آزمایشی الف";
    private static final String VAULT_GROUP="گروه آزمایشی";
    private static final String VAULT_SECRET="synthetic-secret-never-render";
    private static final String SELLER_A="فروشنده آزمایشی الف",SELLER_B="فروشنده آزمایشی ب";
    private static final String RECEIPT_A="فاکتور آزمایشی الف",RECEIPT_B="فاکتور آزمایشی ب";
    private static final String CITY="مکان فرضی آزمایش";
    private final JSONArray routes=new JSONArray();
    private Context base;private Instrumentation inst;private SharedPreferences store;
    private String assetsBefore,receiptsBefore,vaultBefore;private long marketAttemptBefore;
    private String stem;private int entries;

    @Test public void actualTwentyDirectoryEntrancesAcrossFourAppearances()throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();
        assertEquals(PKG,base.getPackageName());
        assertFalse("fresh synthetic app only",NexaStore.pinConfigured(base));
        assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.lockEnabled(base));
        store=base.getSharedPreferences("nexa_store",0);
        // Never open an existing Vault or media store on a real/data-bearing device.
        assertFalse(store.contains("vault"));assertTrue(NexaStore.assets(base).isEmpty());
        assertTrue(NexaStore.sellers(base).isEmpty());assertTrue(NexaStore.shoppingReceipts(base).isEmpty());
        assertEquals(0,AttachmentStore.count(base));
        UiAutomation automation=inst.getUiAutomation();
        AccessibilityServiceInfo info=automation.getServiceInfo();int oldFlags=info.flags;
        info.flags=oldFlags|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;automation.setServiceInfo(info);
        try{
            seedOnlySynthetic();
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                stem=(orbit?"orbit":"classic")+"-"+(dark?"dark":"light");
                R03Appearance.choose(base,orbit);R03HomeUi.setDark(base,dark);
                for(Class<? extends Activity> target:Arrays.<Class<? extends Activity>>asList(AssetsActivity.class,WeatherActivity.class,BatteryGuardActivity.class,FileCenterActivity.class,VaultActivity.class)){
                    if(target==WeatherActivity.class)seedWeather();
                    if(target==BatteryGuardActivity.class)assertTrue(AppPrefs.prefs(base).edit().putInt("low_battery_threshold",12).putBoolean("low_battery_alarm_latched",true).commit());
                    if(target==VaultActivity.class)SecurityGate.lock();
                    actualRoute(target);
                }
            }
            assertEquals(20,entries);
            assertEquals(assetsBefore,store.getString("assets",null));
            assertEquals(receiptsBefore,store.getString("shopping_receipts",null));
            assertEquals(vaultBefore,store.getString("vault",null));
            assertFalse(AppPrefs.isMonitoringEnabled(base));assertFalse(WeatherAlertReceiver.isEnabled(base));
            assertEquals(0,NexaStore.marketRefreshMode(base));
            assertEquals(marketAttemptBefore,NexaStore.marketLastAttempt(base));
        }finally{
            AccessibilityServiceInfo restore=automation.getServiceInfo();restore.flags=oldFlags;automation.setServiceInfo(restore);
            SecurityGate.lock();
            JSONObject report=new JSONObject().put("schema",1).put("scope","Fresh disposable synthetic regression app; audit only")
                .put("version",BuildConfig.VERSION_CODE).put("expectedEntrances",20).put("completedEntrances",entries)
                .put("secureScreenshots",0).put("routes",routes).put("limitations","Actual emulator width/font scale only. Unknown/gradient backgrounds are not claimed accessible. Measured view bounds are not equivalent to touch delegates. Label findings mean no direct or visible View labelFor association; custom service-only relations are not evaluated.");
            try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),"five-route-audit.json"))){out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
        }
        // The entire app and emulator are disposable; never restore fixture state onto a person's device.
    }
    private void seedOnlySynthetic()throws Exception{
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);marketAttemptBefore=NexaStore.marketLastAttempt(base);
        AppPrefs.setMonitoringEnabled(base,false);
        assertTrue(AppPrefs.prefs(base).edit().putBoolean("low_battery_alarm_enabled",false)
            .putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        WeatherAlertReceiver.setEnabled(base,false);
        NexaStore.AssetEntry a=new NexaStore.AssetEntry();a.id="qa-asset-a";a.name="موجودی آزمایشی الف";a.type="طلای ۱۸ عیار";a.amount=2;a.buyUnitPrice=1000;a.currentUnitPrice=1250;a.autoPrice=false;
        NexaStore.AssetEntry b=new NexaStore.AssetEntry();b.id="qa-asset-b";b.name="موجودی آزمایشی ب";b.type="دلار";b.amount=3;b.buyUnitPrice=200;b.currentUnitPrice=250;b.autoPrice=false;
        NexaStore.saveAssets(base,Arrays.asList(a,b));
        NexaStore.ShoppingSeller sa=new NexaStore.ShoppingSeller();sa.id="qa-seller-a";sa.name=SELLER_A;
        NexaStore.ShoppingSeller sb=new NexaStore.ShoppingSeller();sb.id="qa-seller-b";sb.name=SELLER_B;
        NexaStore.saveShoppingSellers(base,Arrays.asList(sa,sb));
        File owned=new File(AttachmentStore.moduleDir(base,"shopping"),"qa-owned.img");
        Bitmap bitmap=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.BLUE);
        try(FileOutputStream out=new FileOutputStream(owned)){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}finally{bitmap.recycle();}
        NexaStore.ShoppingReceipt ra=new NexaStore.ShoppingReceipt();ra.id="qa-receipt-a";ra.title=RECEIPT_A;ra.sellerId=sa.id;ra.sellerName=sa.name;ra.localPath=owned.getPath();ra.sha256=ReceiptMedia.digest(owned);ra.amount=1200;
        NexaStore.ShoppingReceipt rb=new NexaStore.ShoppingReceipt();rb.id="qa-receipt-b";rb.title=RECEIPT_B;rb.sellerId=sb.id;rb.sellerName=sb.name;rb.localPath="";rb.amount=2300;
        NexaStore.saveShoppingReceipts(base,Arrays.asList(ra,rb));
        // Seed an encrypted, entirely fictional record only in this freshly empty test package.
        assertTrue(NexaStore.setPin(base,PIN));
        NexaStore.VaultEntry v=new NexaStore.VaultEntry();v.id="qa-vault-a";v.type=VAULT_GROUP;v.title=VAULT_TITLE;
        v.usernameEncrypted=VaultCrypto.encryptStrict("synthetic-login");v.secretEncrypted=VaultCrypto.encryptStrict(VAULT_SECRET);v.noteEncrypted=VaultCrypto.encryptStrict("synthetic note");
        assertTrue(NexaStore.replaceVault(base,Collections.singletonList(v)));
        assetsBefore=store.getString("assets",null);receiptsBefore=store.getString("shopping_receipts",null);vaultBefore=store.getString("vault",null);
        assertNotNull(assetsBefore);assertNotNull(receiptsBefore);assertNotNull(vaultBefore);
        assertFalse(NexaStore.lockEnabled(base));assertFalse(NexaStore.biometricEnabled(base));
        SecurityGate.lock();
    }
    private void seedWeather(){
        WeatherRepository.Data d=new WeatherRepository.Data();d.city=CITY;d.source="synthetic offline QA";d.summary="نمونه هواشناسی";d.temp=18;d.feels=16;d.wind=7;d.humidity=40;d.min=12;d.max=21;d.precip=35;d.updatedAt=System.currentTimeMillis();
        d.timezone="Asia/Tehran";d.observedAt=d.updatedAt;
        d.dailyAvailable=true;d.dailyDate=java.time.Instant.ofEpochMilli(d.updatedAt).atZone(java.time.ZoneId.of(d.timezone)).toLocalDate().toString();
        long first=((d.updatedAt/3600000L)+1)*3600000L;
        for(int i=0;i<36;i++)d.hourly.add(new WeatherHourlyPolicy.Hour(first+i*3600000L,i==0?61:0,i==0?35:0,i==1?55.0:7.0));
        WeatherRepository.save(base,d);
        assertTrue(WeatherRepository.matchesCity(WeatherRepository.cached(base),CITY));
    }
    private void actualRoute(Class<? extends Activity> target)throws Exception{
        NexaTaskCatalog.Entry route=NexaTaskCatalog.byClassName(target.getName());assertNotNull(route);
        Activity directory=null,page=null,unlock=null;
        Instrumentation.ActivityMonitor m=inst.addMonitor(target.getName(),null,false);
        Instrumentation.ActivityMonitor auth=target==VaultActivity.class?inst.addMonitor(UnlockActivity.class.getName(),null,false):null;
        JSONObject current=new JSONObject().put("route",target.getSimpleName()).put("mode",stem).put("directoryTitle",route.title);
        JSONArray stages=new JSONArray();current.put("stages",stages);
        boolean recorded=false;
        try{
            directory=inst.startActivitySync(new Intent(base,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            awaitFocus(directory);
            final Activity d=directory;
            inst.runOnMainSync(()->{
                EditText search=d.findViewById(android.R.id.content).findViewWithTag("nexa_directory_search_field");
                assertNotNull(search);search.setText(route.title);
            });
            inst.waitForIdleSync();
            View card=awaitDescription(d,route.title+"، "+route.detail+"، باز کردن",false);
            revealAndClick(card);
            page=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(target.getSimpleName(),page);
            assertSame(target,page.getClass());
            if(target==VaultActivity.class){
                unlock=inst.waitForMonitorWithTimeout(auth,9000);assertNotNull("Vault-specific real login",unlock);
                awaitFocus(unlock);assertTrue(secure(unlock));assertFalse(((VaultActivity)page).hasVaultSession());
                final Activity u=unlock;
                inst.runOnMainSync(()->{
                    EditText input=find(u.findViewById(android.R.id.content),EditText.class);
                    assertNotNull(input);assertTrue(input.getTransformationMethod() instanceof PasswordTransformationMethod);
                    assertFalse(input.isSaveEnabled());input.setText(PIN);
                });
                View submit=awaitText(u,R03Appearance.isOrbit(base)?"ورود امن":"ورود با PIN",false);
                revealAndClick(submit);
                awaitFocus(page);
                assertTrue(((VaultActivity)page).hasVaultSession());assertTrue(SecurityGate.isUnlocked());
                current.put("actualVaultUnlock",true);
            }else awaitFocus(page);
            boolean shouldSecure=target==AssetsActivity.class||target==FileCenterActivity.class||target==VaultActivity.class;
            assertEquals("Actual window security "+target.getSimpleName(),shouldSecure,secure(page));
            current.put("secure",shouldSecure);
            current.put("widthDp",page.getResources().getDisplayMetrics().widthPixels/page.getResources().getDisplayMetrics().density);
            current.put("fontScale",page.getResources().getConfiguration().fontScale);
            View root=page.findViewById(android.R.id.content);
            assertTrue(root.getWidth()>0&&root.getHeight()>0);
            assertEquals(View.LAYOUT_DIRECTION_RTL,page.getWindow().getDecorView().getLayoutDirection());
            if(target==AssetsActivity.class)assets(page,stages);
            if(target==WeatherActivity.class)weather((WeatherActivity)page,stages);
            if(target==BatteryGuardActivity.class)battery(page,stages);
            if(target==FileCenterActivity.class)files(page,stages);
            if(target==VaultActivity.class)vault((VaultActivity)page,stages);
            current.put("actualTitleAndRole",true);
            View back=awaitDescription(page,target==AssetsActivity.class?"بازگشت از بخش دارایی‌ها":"بازگشت",false);
            revealAndClick(back);
            awaitFocus(directory);
            final Activity dd=directory;
            inst.runOnMainSync(()->{
                EditText search=dd.findViewById(android.R.id.content).findViewWithTag("nexa_directory_search_field");
                assertNotNull(search);assertEquals(route.title,search.getText().toString());
            });
            current.put("returnedToSameDirectoryQuery",true);
            current.put("completed",true);entries++;routes.put(current);recorded=true;
        }finally{
            if(!recorded){current.put("completed",false);routes.put(current);}
            inst.removeMonitor(m);if(auth!=null)inst.removeMonitor(auth);
            finish(page);finish(unlock);finish(directory);
            if(target==VaultActivity.class)SecurityGate.lock();
        }
    }
    private void assets(Activity page,JSONArray stages)throws Exception{
        assertVisibleText(page,"دارایی‌های من");assertNotNull(awaitText(page,"ارزش روز خریدهای واحدی قبلی (بدون خرید مطابق رسید و صندوق مبلغی)",false));
        assertNotNull(awaitDescription(page,"ثبت خرید جدید دارایی",false));
        assertNav(page);stages.put(audit(page,"overview"));
        revealAndClick(awaitDescription(page,"سبد دارایی؛ موجودی و خریدها",false));
        assertVisibleText(page,"سبد دارایی‌ها");
        View list=optionalDescription(page,"نمای لیستی",false);
        if(list!=null)revealAndClick(list);
        assertNotNull(awaitDescription(page,"نمای لیستی، انتخاب‌شده",false));
        assertVisibleText(page,"طلای ۱۸ عیار");assertVisibleText(page,"دلار");
        stages.put(audit(page,"holdings"));
        assertEquals(assetsBefore,store.getString("assets",null));
        revealAndClick(awaitDescription(page,"بازگشت از بخش دارایی‌ها",false));
        assertVisibleText(page,"دارایی‌های من");
    }
    private void weather(WeatherActivity page,JSONArray stages)throws Exception{
        assertVisibleText(page,"هواشناسی هوشمند");
        assertVisibleText(page,CITY);assertVisibleText(page,"ذخیره معتبر");assertVisibleText(page,"باد شدید");
        assertEquals("No online request from fresh exact cache",0,page.requestSequence);
        assertFalse(page.alerts.isChecked());
        stages.put(audit(page,"fresh-cache"));captureNonsecure(page,"weather-top");
        scrollBottom(page);captureNonsecure(page,"weather-bottom");scrollTop(page);
        assertEquals(0,page.requestSequence);
    }
    private void battery(Activity page,JSONArray stages)throws Exception{
        assertVisibleText(page,"باتری و شارژ");assertVisibleText(page,"وضعیت فعلی");assertNav(page);
        assertEquals(12,AppPrefs.getLowBatteryThreshold(base));assertTrue(AppPrefs.isLowBatteryAlarmLatched(base));
        assertFalse(AppPrefs.isChargeAlarmEnabled(base));assertFalse(AppPrefs.isTheftGuardEnabled(base));assertFalse(AppPrefs.isLowBatteryAlarmEnabled(base));
        stages.put(audit(page,"collapsed"));captureNonsecure(page,"battery-top");
        revealAndClick(awaitText(page,"جزئیات فنی باتری",true));
        assertVisibleText(page,"دما");assertVisibleText(page,"ولتاژ");
        stages.put(audit(page,"expanded"));scrollBottom(page);captureNonsecure(page,"battery-bottom");scrollTop(page);
        assertEquals(12,AppPrefs.getLowBatteryThreshold(base));assertTrue(AppPrefs.isLowBatteryAlarmLatched(base));
    }
    private void files(Activity page,JSONArray stages)throws Exception{
        assertVisibleText(page,"فایل‌ها و فاکتورها");assertVisibleText(page,"فایل‌ها بر اساس بخش");
        assertVisibleText(page,RECEIPT_A);assertVisibleText(page,RECEIPT_B);
        assertNotNull(awaitDescription(page,"نمایش فاکتور "+RECEIPT_A,false));assertNotNull(awaitDescription(page,"حذف فاکتور "+RECEIPT_B,false));
        stages.put(audit(page,"all-sellers"));
        Spinner spinner=find(page.findViewById(android.R.id.content),Spinner.class);assertNotNull(spinner);
        reveal(spinner);tap(screenBounds(spinner));
        Rect choice=awaitPopupOption(SELLER_A);assertNotNull("Visible exact synthetic seller option",choice);tap(choice);
        awaitFocus(page);
        assertEquals(SELLER_A,String.valueOf(spinner.getSelectedItem()));assertVisibleText(page,RECEIPT_A);
        assertNull(optionalText(page,RECEIPT_B,true));stages.put(audit(page,"filtered"));
        assertEquals(receiptsBefore,store.getString("shopping_receipts",null));
    }
    private void vault(VaultActivity page,JSONArray stages)throws Exception{
        assertTrue(secure(page));assertTrue(page.hasVaultSession());
        assertVisibleText(page,"صندوق امن");
        EditText search=find(page.findViewById(android.R.id.content),EditText.class);assertNotNull(search);
        inst.runOnMainSync(()->search.setText(VAULT_TITLE));inst.waitForIdleSync();
        View group=optionalDescription(page,"باز کردن بخش "+VAULT_GROUP,true);
        if(group!=null)revealAndClick(group);
        assertVisibleText(page,VAULT_TITLE);assertVisibleText(page,"••••••••");
        assertNull(optionalText(page,VAULT_SECRET,true));assertNull(optionalText(page,"synthetic-login",true));
        stages.put(audit(page,"unlocked-masked"));
        inst.runOnMainSync(()->search.setText("not-a-real-fixture-xyz"));inst.waitForIdleSync();
        assertVisibleText(page,"موردی مطابق جستجو پیدا نشد.");
        assertNull(optionalText(page,VAULT_TITLE,true));stages.put(audit(page,"no-match"));
        assertTrue(secure(page));assertEquals(vaultBefore,store.getString("vault",null));
        // Do not display/copy/edit a secret, and never capture/draw this screen.
    }
    private void assertNav(Activity page){
        for(NexaPrimaryNav.Tab tab:NexaPrimaryNav.Tab.values())assertNotNull(awaitDescription(page,tab.label+"، باز کردن",false));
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
    private void captureNonsecure(Activity page,String name)throws Exception{
        awaitFocus(page);assertFalse(secure(page));
        assertTrue(page instanceof WeatherActivity||page instanceof BatteryGuardActivity);
        AccessibilityNodeInfo active=inst.getUiAutomation().getRootInActiveWindow();assertNotNull(active);
        assertEquals(PKG,String.valueOf(active.getPackageName()));
        Bitmap image=inst.getUiAutomation().takeScreenshot();assertNotNull(image);
        try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),"audit-"+name+"-"+stem+".png"))){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}finally{image.recycle();}
    }

    /** Count actual measured view issues without exposing any label text or secret. */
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
