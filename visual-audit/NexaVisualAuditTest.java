package com.example.silenttimer;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class NexaVisualAuditTest {
    @Test public void capturesModuleScreensWithoutUserData() throws Exception {
        Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
        Context context=instrumentation.getTargetContext();
        NexaStore.saveAccount(context,"آزمایش نکسا","","");
        AppPrefs.setSetupCompleted(context,true);
        NexaStore.setMarketRefreshMode(context,0);
        context.getSharedPreferences("nexa_store",Context.MODE_PRIVATE).edit()
                .putBoolean("market_auto_migration_237",true).commit();
        seedScreens(context);
        String profile=InstrumentationRegistry.getArguments().getString("nexaVisualProfile","normal");
        File folder=new File(context.getFilesDir(),"visual-audit/"+profile);
        assertTrue(folder.mkdirs()||folder.isDirectory());
        NexaStore.setPin(context,"2468");
        try(ActivityScenario<UnlockActivity> unlock=ActivityScenario.launch(UnlockActivity.class)){
            unlock.onActivity(activity->{
                View root=activity.findViewById(android.R.id.content);
                assertTrue(root.findViewWithTag("nexa_unlock_pin").isShown());
            });
            save(instrumentation,folder,"UnlockActivity");
        }
        context.getSharedPreferences("nexa_store",Context.MODE_PRIVATE).edit().remove("pin_secure").commit();
        try(ActivityScenario<AccountSetupActivity> account=ActivityScenario.launch(AccountSetupActivity.class)){
            save(instrumentation,folder,"AccountSetupActivity");
        }
        List<Class<? extends Activity>> pages=new ArrayList<>(Arrays.asList(
                MainActivity.class,TodayActivity.class,ModulesActivity.class,QuickAddActivity.class,
                ReminderEditActivity.class,OccasionEditActivity.class,VoiceQuickAddActivity.class,
                AllowedCallsActivity.class,ProfilesActivity.class,SmartSilentActivity.class));
        for(ModulesCatalog.Item item:ModulesCatalog.ALL){
            // The protected Vault intentionally redirects first-time users to the security setup.
            pages.add(item.destination==VaultActivity.class?SecurityActivity.class:item.destination);
        }
        for(Class<? extends Activity> page:pages){
            android.util.Log.i("NexaVisualAudit","Capturing "+page.getSimpleName()+" for "+profile);
            try(ActivityScenario<? extends Activity> scenario=ActivityScenario.launch(page)){
                instrumentation.waitForIdleSync();
                assertEquals(page.getSimpleName(),androidx.lifecycle.Lifecycle.State.RESUMED,scenario.getState());
                scenario.onActivity(activity->{
                    View root=activity.findViewById(android.R.id.content);
                    assertNotNull(page.getSimpleName(),root);
                    assertTrue(page.getSimpleName()+" root should be visible",root.isShown());
                });
                if(page==MainActivity.class)dismissPermissionNotice(instrumentation);
                save(instrumentation,folder,page.getSimpleName());
                if(page==BatteryGuardActivity.class){
                    scenario.onActivity(activity->{
                        View root=activity.findViewById(android.R.id.content);
                        View thresholds=root.findViewWithTag("battery_charge_thresholds");
                        assertNotNull(thresholds);
                        thresholds.requestRectangleOnScreen(new android.graphics.Rect(
                                0,0,thresholds.getWidth(),thresholds.getHeight()),true);
                        android.widget.TextView hundred=root.findViewWithTag("battery_charge_threshold_100");
                        assertEquals("۱۰۰٪",hundred.getText().toString());
                        assertTrue(hundred.getWidth()>hundred.getPaddingLeft()+hundred.getPaddingRight());
                        for(int line=0;line<hundred.getLayout().getLineCount();line++){
                            assertEquals(0,hundred.getLayout().getEllipsisCount(line));
                        }
                    });
                    save(instrumentation,folder,"BatteryThresholds");
                }
                if(page==ModulesActivity.class){
                    scenario.onActivity(activity->{
                        View root=activity.findViewById(android.R.id.content);
                        ArrayList<View> toggles=new ArrayList<>();
                        root.findViewsWithText(toggles,"نمای کاشی‌ها",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                        assertEquals(1,toggles.size());
                        View toggle=toggles.get(0);
                        assertNotNull(toggle);
                        assertTrue(toggle.performClick());
                        assertTrue(toggle.isSelected());
                        assertTrue(root.findViewWithTag("nexa_directory_tile").isShown());
                    });
                    instrumentation.waitForIdleSync();
                    save(instrumentation,folder,"ModulesTiles");
                }
                if(page==AssetsActivity.class){
                    scenario.onActivity(activity->{
                        View root=activity.findViewById(android.R.id.content);
                        ArrayList<View> links=new ArrayList<>();
                        root.findViewsWithText(links,"قیمت بازار",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                        View market=links.stream().filter(v->v.isShown()&&v.isClickable()).findFirst().orElse(null);
                        assertNotNull("The real market shortcut must be reachable",market);
                        assertTrue(market.performClick());
                        ArrayList<View> reference=new ArrayList<>();
                        root.findViewsWithText(reference,"نرخ مرجع بازار",View.FIND_VIEWS_WITH_TEXT);
                        assertTrue(reference.stream().anyMatch(View::isShown));
                    });
                    instrumentation.waitForIdleSync();
                    save(instrumentation,folder,"MarketReference");
                }
            }
        }
        android.content.Intent medicine=new android.content.Intent(context,MedicineActivity.class)
                .putExtra("quick_add",true);
        try(ActivityScenario<MedicineActivity> scenario=ActivityScenario.launch(medicine)){
            long deadline=android.os.SystemClock.uptimeMillis()+6000L;
            boolean visible=false;
            while(!visible&&android.os.SystemClock.uptimeMillis()<deadline){
                android.view.accessibility.AccessibilityNodeInfo window=instrumentation.getUiAutomation()
                        .getRootInActiveWindow();
                if(window!=null){
                    visible=window.findAccessibilityNodeInfosByText("داروی جدید").stream()
                            .anyMatch(android.view.accessibility.AccessibilityNodeInfo::isVisibleToUser);
                }
                if(!visible)android.os.SystemClock.sleep(80);
            }
            assertTrue("The medicine quick editor title should be visible",visible);
            save(instrumentation,folder,"MedicineQuickEditor");
        }
        assertEquals(38,folder.list().length);
    }

    private void save(Instrumentation instrumentation,File folder,String name) throws Exception {
        instrumentation.waitForIdleSync();
        android.os.SystemClock.sleep(230);
        Bitmap screenshot=instrumentation.getUiAutomation().takeScreenshot();
        assertNotNull("Could not capture "+name,screenshot);
        try(FileOutputStream file=new FileOutputStream(new File(folder,name+".png"))){
            assertTrue(name,screenshot.compress(Bitmap.CompressFormat.PNG,100,file));
        }finally{
            screenshot.recycle();
        }
    }

    private void dismissPermissionNotice(Instrumentation instrumentation){
        boolean[] dismissed={false};
        long deadline=android.os.SystemClock.uptimeMillis()+2500L;
        do{
            instrumentation.runOnMainSync(()->{
                for(View window:android.view.inspector.WindowInspector.getGlobalWindowViews()){
                    View cancel=window.findViewById(android.R.id.button2);
                    if(cancel instanceof android.widget.TextView&&cancel.isShown()
                            &&"بعداً".contentEquals(((android.widget.TextView)cancel).getText())){
                        dismissed[0]=cancel.performClick();
                        break;
                    }
                }
            });
            if(!dismissed[0])android.os.SystemClock.sleep(65L);
        }while(!dismissed[0]&&android.os.SystemClock.uptimeMillis()<deadline);
    }

    private void seedScreens(Context context) throws Exception{
        long now=System.currentTimeMillis();
        NexaStore.LedgerParty party=new NexaStore.LedgerParty();
        party.id="visual-party";
        party.name="نمونهٔ حساب";
        NexaStore.upsertLedgerParty(context,party);
        NexaStore.LedgerEntry tx=new NexaStore.LedgerEntry();
        tx.partyId=party.id;
        tx.kind="CREDIT";
        tx.amount=6_410_000;
        NexaStore.addLedgerEntry(context,tx);

        NexaStore.TodoItem task=new NexaStore.TodoItem();
        task.title="ارسال مدارک";
        task.dueMillis=now-20*60_000L;
        NexaStore.addTodo(context,task);
        NexaStore.BillItem bill=new NexaStore.BillItem();
        bill.title="قبض نمونه";
        bill.amount=910_000;
        bill.dueDate=AgendaDuePolicy.afterCalendarDays(AgendaDuePolicy.startOfDay(now),1)-1;
        NexaStore.addBill(context,bill);

        NexaStore.AssetEntry asset=new NexaStore.AssetEntry();
        asset.name="خرید نمونه";
        asset.type="سکه امامی";
        asset.amount=1;
        asset.buyUnitPrice=120_000_000;
        asset.currentUnitPrice=125_000_000;
        asset.quoteUpdatedAt=now;
        NexaStore.addAsset(context,asset);
        org.json.JSONObject rates=new org.json.JSONObject().put("dollar",250000).put("euro",270000)
                .put("gold",18000000).put("gold24",24000000).put("coin",125000000).put("silver",400000);
        org.json.JSONObject response=new org.json.JSONObject().put("rates",rates).put("ounce",3800)
                .put("timestamp",now-86_400_000L);
        assertFalse(MarketDataHelper.applyProviderResponse(context,response,now));
        assertNotNull(MarketReferenceStore.latest(context));
    }
}
