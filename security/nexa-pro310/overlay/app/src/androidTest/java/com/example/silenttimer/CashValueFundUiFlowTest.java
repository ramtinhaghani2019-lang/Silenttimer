package com.example.silenttimer;

import android.app.Instrumentation;
import android.content.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual native regression activity and dialogs; no operation on a user installation. */
public class CashValueFundUiFlowTest {
    private Context c;
    private Instrumentation inst;
    private SharedPreferences prefs;
    private AssetsActivity page;
    private final Map<String,Object> prior=new HashMap<>();
    private String legacyAssets,financeBefore;
    private boolean wasUnlocked;
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();
        prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        for(String key:new String[]{CashValueFundCodec.KEY,"assets",PersonalFinanceStore.KEY,"history","ledger_entries"}){
            if(prefs.contains(key))prior.put(key,prefs.getAll().get(key));
        }
        wasUnlocked=SecurityGate.isUnlocked();SecurityGate.unlock();
        assertTrue(prefs.edit().putString(CashValueFundCodec.KEY,"[]").putString("assets","[]")
            .putString(PersonalFinanceStore.KEY,PersonalFinanceStore.empty()).putString("history","[]").putString("ledger_entries","[]").commit());
        NexaStore.AssetEntry lot=new NexaStore.AssetEntry();
        lot.name="دارایی واحدی آزمایشی";lot.type="سایر";lot.amount=2;lot.buyUnitPrice=100;lot.currentUnitPrice=200;lot.autoPrice=false;
        NexaStore.saveAssets(c,Collections.singletonList(lot));
        legacyAssets=prefs.getString("assets",null);financeBefore=prefs.getString(PersonalFinanceStore.KEY,null);
    }
    @After public void clean(){
        if(inst!=null&&page!=null){inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
        if(prefs!=null){
            SharedPreferences.Editor ed=prefs.edit();
            for(String key:new String[]{CashValueFundCodec.KEY,"assets",PersonalFinanceStore.KEY,"history","ledger_entries"}){
                if(!prior.containsKey(key))ed.remove(key);else ed.putString(key,(String)prior.get(key));
            }
            assertTrue(ed.commit());
        }
        if(!wasUnlocked)SecurityGate.lock();
    }
    private void start(){
        page=(AssetsActivity)inst.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        inst.waitForIdleSync();waitText("ارزش روز دارایی‌های واحدی (بدون صندوق مبلغی)",false);
    }
    private void reopen(){
        inst.runOnMainSync(page::finish);inst.waitForIdleSync();start();
    }
    private static AccessibilityNodeInfo textNode(AccessibilityNodeInfo root,String text,boolean prefix){
        if(root==null)return null;
        CharSequence s=root.getText();
        if(s!=null&&(prefix?s.toString().startsWith(text):text.contentEquals(s)))return root;
        for(int i=0;i<root.getChildCount();i++){
            AccessibilityNodeInfo result=textNode(root.getChild(i),text,prefix);if(result!=null)return result;
        }
        return null;
    }
    private static AccessibilityNodeInfo scrollNode(AccessibilityNodeInfo root,boolean forward){
        if(root==null)return null;
        int action=forward?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        if(root.isScrollable()&&(root.getActions()&action)!=0)return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo r=scrollNode(root.getChild(i),forward);if(r!=null)return r;}
        return null;
    }
    private AccessibilityNodeInfo root(){return inst.getUiAutomation().getRootInActiveWindow();}
    private void scroll(boolean forward){
        AccessibilityNodeInfo n=scrollNode(root(),forward);
        if(n!=null)n.performAction(forward?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        SystemClock.sleep(100);
    }
    private AccessibilityNodeInfo waitText(String text,boolean prefix){
        long end=SystemClock.elapsedRealtime()+8000;int i=0;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=textNode(root(),text,prefix);
            if(n!=null)return n;
            if(++i%4==0)scroll(i%32<20);
            SystemClock.sleep(100);
        }
        throw new AssertionError("Missing UI control: "+text);
    }
    private void click(String text){click(text,false);}
    private void click(String text,boolean prefix){
        AccessibilityNodeInfo n=waitText(text,prefix);
        if(!n.isVisibleToUser())n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
        assertTrue(text,n.performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();
    }
    private static void editNodes(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> out){
        if(root==null)return;
        if("android.widget.EditText".contentEquals(root.getClassName()))out.add(root);
        for(int i=0;i<root.getChildCount();i++)editNodes(root.getChild(i),out);
    }
    private AccessibilityNodeInfo edit(int index){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            List<AccessibilityNodeInfo> list=new ArrayList<>();editNodes(root(),list);
            if(list.size()>index)return list.get(index);
            SystemClock.sleep(100);
        }
        throw new AssertionError("Missing field "+index);
    }
    private void type(int index,String value){
        AccessibilityNodeInfo n=edit(index);
        if(!n.isVisibleToUser())n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue("set raw field",n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b));
        inst.waitForIdleSync();assertEquals(value,String.valueOf(edit(index).getText()));
    }
    private List<CashValueFund> funds()throws Exception{return CashValueFundCodec.decode(NexaStore.cashFundsRaw(c));}
    private void assertLegacy(){
        assertEquals(legacyAssets,prefs.getString("assets",null));assertEquals(financeBefore,prefs.getString(PersonalFinanceStore.KEY,null));
        assertEquals("[]",prefs.getString("ledger_entries",null));assertEquals(400d,AssetFinanceEngine.totalMarketValue(NexaStore.assets(c)),0d);
    }
    private static View title(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){
            View found=title(g.getChildAt(i),label);if(found!=null)return found;
        }}
        return null;
    }
    private String actualUnitHero(){
        String[] value={null};
        inst.runOnMainSync(()->{
            View label=title(page.getWindow().getDecorView(),"ارزش روز دارایی‌های واحدی (بدون صندوق مبلغی)");
            assertNotNull(label);
            ViewGroup card=(ViewGroup)label.getParent();
            value[0]=((TextView)card.getChildAt(1)).getText().toString();
        });
        return value[0];
    }
    private void reviewCommit(boolean repeat){
        click("بررسی ثبت");waitText("تأیید ثبت",false);
        AccessibilityNodeInfo save=waitText("ثبت قطعی",false);
        assertTrue(save.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        if(repeat)save.performAction(AccessibilityNodeInfo.ACTION_CLICK); // repeat same stale node without idle wait
        inst.waitForIdleSync();waitText("مجموع صندوق‌های مبلغی",false);
    }
    private void ensureDate(){
        click("تاریخ و ساعت: ",true);waitText("تاریخ و ساعت رویداد",false);
        click("تأیید");waitText("تاریخ و ساعت: ",true);
    }
    private void route(){click("صندوق درآمد ثابت مبلغی");waitText("مجموع صندوق‌های مبلغی",false);}
    private void event(String button,String amount,String value,boolean duplicate)throws Exception{
        click(button);
        if(amount!=null){type(0,amount);type(1,value);}else type(0,value);
        reviewCommit(duplicate);
    }
    @Test public void actualFundFlowExactDateCashflowsValidationAndReopen()throws Exception{
        start();String hero=actualUnitHero();assertTrue(hero.contains(PersianFinancialDisplay.amount2(4000d)));route();
        click("＋ ثبت صندوق جدید");type(0,"صندوق تست ۳۱۰");type(1,"-100");type(2,"1001");click("بررسی ثبت");
        assertEquals("-100",String.valueOf(edit(1).getText()));assertTrue(funds().isEmpty());
        type(1,"۱٫۵");click("بررسی ثبت");assertEquals("۱٫۵",String.valueOf(edit(1).getText()));assertTrue(funds().isEmpty());
        type(1,"۱۰۰۱");type(2,"1001");
        long before=System.currentTimeMillis();ensureDate();reviewCommit(true);
        CashValueFund f=funds().get(0);assertEquals(1,f.events.size());assertEquals(1001,f.last().amountRial);assertEquals(1001,f.last().valueRial);
        assertEquals(0L,f.last().time%60000);assertTrue(f.last().time>=before-60000L&&f.last().time<=System.currentTimeMillis());
        event("واریز سرمایه","٢٠٠١","3002",false);
        event("برداشت خالص","301","2701",false);
        event("سود نقدی دریافتی","91","2610",false);
        event("به‌روزرسانی ارزش",null,"2500",true);
        f=funds().get(0);assertEquals(5,f.events.size());assertEquals("3002",f.sum(CashValueFund.Kind.CONTRIBUTION).toString());
        assertEquals("301",f.sum(CashValueFund.Kind.WITHDRAWAL).toString());assertEquals("91",f.sum(CashValueFund.Kind.DISTRIBUTION).toString());assertEquals("-110",f.profit().toString());
        assertLegacy();
        String persisted=NexaStore.cashFundsRaw(c);reopen();assertEquals(hero,actualUnitHero());route();waitText("صندوق تست ۳۱۰",false);
        assertEquals(persisted,NexaStore.cashFundsRaw(c));assertEquals(5,funds().get(0).events.size());
        click("تاریخچه صندوق");waitText("صندوق تست ۳۱۰ • تاریخچه",false);click("بستن");assertLegacy();
    }
    private static void noHorizontalOverflow(View v){
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View child=group.getChildAt(i);
                assertTrue(child.getClass().getSimpleName(),child.getLeft()>=0&&child.getRight()<=group.getWidth());
                noHorizontalOverflow(child);
            }
        }
        if(v instanceof TextView){TextView t=(TextView)v;
            if(t.getLayout()!=null)for(int i=0;i<t.getLayout().getLineCount();i++)assertEquals(0,t.getLayout().getEllipsisCount(i));
        }
    }
    @Test public void themedRtlNativePanelFitsReducedWidths()throws Exception{
        start();CashValueFund fund=new CashValueFund(CashValueFund.id(),"صندوق آزمایشی با عنوان نسبتاً طولانی",
            Collections.singletonList(new CashValueFund.Event(CashValueFund.id(),CashValueFund.Kind.CONTRIBUTION,1700000000000L,Long.MAX_VALUE,Long.MAX_VALUE)));
        assertTrue(NexaStore.replaceCashFunds(c,"[]",CashValueFundCodec.encode(Collections.singletonList(fund)),SecurityGate.token()));
        inst.runOnMainSync(()->{
            for(int dp:new int[]{280,320,360,440}){
                LinearLayout nativePanel=new LinearLayout(page);nativePanel.setOrientation(LinearLayout.VERTICAL);
                new CashValueFundUi(page,nativePanel).render();assertEquals(View.LAYOUT_DIRECTION_RTL,nativePanel.getLayoutDirection());
                int width=UiKit.dp(page,dp);nativePanel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                nativePanel.layout(0,0,width,nativePanel.getMeasuredHeight());noHorizontalOverflow(nativePanel);
            }
        });
        assertLegacy();
    }
}
