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
    private String legacyAssets,financeBefore,receiptBefore;
    private boolean wasUnlocked;
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();
        prefs=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);
        for(String key:new String[]{CashValueFundCodec.KEY,ReceiptLotCodec.KEY,"assets",PersonalFinanceStore.KEY,"history","ledger_entries"}){
            if(prefs.contains(key))prior.put(key,prefs.getAll().get(key));
        }
        wasUnlocked=SecurityGate.isUnlocked();SecurityGate.unlock();
        assertTrue(prefs.edit().putString(CashValueFundCodec.KEY,"[]").remove(ReceiptLotCodec.KEY).putString("assets","[]")
            .putString(PersonalFinanceStore.KEY,PersonalFinanceStore.empty()).putString("history","[]").putString("ledger_entries","[]").commit());
        NexaStore.AssetEntry lot=new NexaStore.AssetEntry();
        lot.name="دارایی واحدی آزمایشی";lot.type="سایر";lot.amount=2;lot.buyUnitPrice=100;lot.currentUnitPrice=200;lot.autoPrice=false;
        NexaStore.saveAssets(c,Collections.singletonList(lot));
        legacyAssets=prefs.getString("assets",null);financeBefore=prefs.getString(PersonalFinanceStore.KEY,null);
        ReceiptLotMath.Lot receipt=new ReceiptLotMath.Lot(new ReceiptLotMath.Purchase("qa-receipt-lot","2.5","1000","3","400",1700000000000L,1700000001000L));
        ReceiptLotMark mark=new ReceiptLotMark("qa-receipt-mark","7001","2.5",0,1700000002000L,1700000003000L);
        receiptBefore=ReceiptLotCodec.encode(Collections.singletonList(new ReceiptLotCodec.Entry("synthetic receipt group","receipt QA","fixture",receipt,Collections.singletonList(mark))));
        assertTrue(NexaStore.replaceReceiptLots(c,null,receiptBefore,SecurityGate.token()));
    }
    @After public void clean(){
        if(inst!=null&&page!=null){inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
        if(prefs!=null){
            SharedPreferences.Editor ed=prefs.edit();
            for(String key:new String[]{CashValueFundCodec.KEY,ReceiptLotCodec.KEY,"assets",PersonalFinanceStore.KEY,"history","ledger_entries"}){
                if(!prior.containsKey(key))ed.remove(key);else ed.putString(key,(String)prior.get(key));
            }
            assertTrue(ed.commit());
        }
        if(!wasUnlocked)SecurityGate.lock();
    }
    private void start(){
        page=(AssetsActivity)inst.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        inst.waitForIdleSync();
        try{waitText("ارزش روز خریدهای واحدی قبلی (بدون خرید مطابق رسید و صندوق مبلغی)",false);}
        catch(AssertionError original){NexaNativeLifecycleTestHarness.attachStartupDiagnostic(original,inst,page,"initial cash fund Assets");throw original;}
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
    private static final String NAME="نام صندوق", CONTRIBUTION="مبلغ واریزشده (ریال)",
        WITHDRAWAL="مبلغ خالص دریافت‌شده (ریال)", DISTRIBUTION="سود نقدی واقعاً دریافت‌شده (ریال)",
        VALUE="ارزش کل صندوق پس از رویداد (ریال)";
    private static AccessibilityNodeInfo editNode(AccessibilityNodeInfo root,String label){
        if(root==null)return null;
        if("android.widget.EditText".contentEquals(root.getClassName())&&label.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo n=editNode(root.getChild(i),label);if(n!=null)return n;}
        return null;
    }
    private static String describe(AccessibilityNodeInfo node,int depth){
        if(node==null||depth>5)return "";
        StringBuilder out=new StringBuilder().append(node.getClassName()).append("[").append(node.getContentDescription()).append("|").append(node.getText()).append("] ");
        for(int i=0;i<node.getChildCount()&&i<30;i++)out.append(describe(node.getChild(i),depth+1));
        return out.toString();
    }
    private AccessibilityNodeInfo edit(String label){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=editNode(root(),label);
            if(n!=null&&n.isVisibleToUser())return n;
            if(n!=null)n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
            SystemClock.sleep(100);
        }
        throw new AssertionError("Missing actual visible field "+label+"; active="+describe(root(),0));
    }
    private void assertRaw(String label,String value){
        long end=SystemClock.elapsedRealtime()+4000;String observed="";
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=editNode(root(),label);
            if(n!=null){
                observed=String.valueOf(n.getText());
                if(value.equals(observed)&&!n.isShowingHintText())return;
            }
            SystemClock.sleep(100);
        }
        assertEquals("raw field "+label+"; active="+describe(root(),0),value,observed);
        fail("still showing hint for "+label);
    }
    private void type(String label,String value){
        AccessibilityNodeInfo n=edit(label);
        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue("set raw field "+label,n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b));
        inst.waitForIdleSync();assertRaw(label,value); // one input action; only observe the actual value afterward
    }
    private List<CashValueFund> funds()throws Exception{return CashValueFundCodec.decode(NexaStore.cashFundsRaw(c));}
    private void assertLegacy(){
        assertEquals(legacyAssets,prefs.getString("assets",null));assertEquals(financeBefore,prefs.getString(PersonalFinanceStore.KEY,null));
        assertEquals("[]",prefs.getString("ledger_entries",null));assertEquals(400d,AssetFinanceEngine.totalMarketValue(NexaStore.assets(c)),0d);
        assertEquals(receiptBefore,NexaStore.receiptLotsRaw(c));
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
            View label=title(page.getWindow().getDecorView(),"ارزش روز خریدهای واحدی قبلی (بدون خرید مطابق رسید و صندوق مبلغی)");
            assertNotNull(label);
            ViewGroup card=(ViewGroup)label.getParent();
            value[0]=((TextView)card.getChildAt(1)).getText().toString();
        });
        return value[0];
    }
    private int eventCount()throws Exception{int count=0;for(CashValueFund f:funds())count+=f.events.size();return count;}
    private void reviewCommit(boolean repeat)throws Exception{
        int initial=eventCount();
        click("بررسی ثبت");waitText("تأیید ثبت",false);
        AccessibilityNodeInfo save=waitText("ثبت قطعی",false);
        assertTrue(save.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        if(repeat)save.performAction(AccessibilityNodeInfo.ACTION_CLICK); // repeat same stale node without idle wait
        inst.waitForIdleSync();
        long end=SystemClock.elapsedRealtime()+6000;
        while(eventCount()==initial&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);
        assertEquals("confirmed exactly one event; active="+describe(root(),0),initial+1,eventCount());
        waitText("مجموع صندوق‌های مبلغی",false);
    }
    private void ensureDate(){
        click("تاریخ و ساعت: ",true);waitText("تاریخ و ساعت رویداد",false);
        click("تأیید");waitText("تاریخ و ساعت: ",true);
    }
    private void route(){click("صندوق درآمد ثابت مبلغی");waitText("مجموع صندوق‌های مبلغی",false);}
    private void assertIndependentReceiptAndReturn(String hero){
        click("ثبت و سوابق خرید مطابق رسید");
        waitText("جمع خریدهای مطابق رسید",false);
        waitText("جمع آخرین ارزش ثبت‌شده: ۷٬۰۰۱ ریال",false);
        waitText("بهای تمام‌شده موجودی: ۱٬۰۰۳ ریال",false);
        assertEquals(receiptBefore,NexaStore.receiptLotsRaw(c));
        inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
        waitText("ارزش روز خریدهای واحدی قبلی (بدون خرید مطابق رسید و صندوق مبلغی)",false);
        assertEquals(hero,actualUnitHero());
    }
    private void event(String button,String amount,String value,boolean duplicate)throws Exception{
        click(button);
        if(amount!=null){
            String label=button.equals("واریز سرمایه")?CONTRIBUTION:button.equals("برداشت خالص")?WITHDRAWAL:DISTRIBUTION;
            type(label,amount);
        }
        type(VALUE,value);
        reviewCommit(duplicate);
    }
    @Test public void actualFundFlowExactDateCashflowsValidationAndReopen()throws Exception{
        start();String hero=actualUnitHero();assertTrue(hero.contains(PersianFinancialDisplay.amount2(4000d)));assertIndependentReceiptAndReturn(hero);route();
        click("＋ ثبت صندوق جدید");type(NAME,"صندوق تست ۳۱۰");type(CONTRIBUTION,"-100");type(VALUE,"1001");click("بررسی ثبت");
        assertRaw(CONTRIBUTION,"-100");assertTrue(funds().isEmpty());
        type(CONTRIBUTION,"۱٫۵");click("بررسی ثبت");assertRaw(CONTRIBUTION,"۱٫۵");assertTrue(funds().isEmpty());
        type(CONTRIBUTION,"۱۰۰۱");type(VALUE,"1001");
        long before=System.currentTimeMillis();ensureDate();reviewCommit(true);
        CashValueFund f=funds().get(0);assertEquals(1,f.events.size());assertEquals(1001,f.last().amountRial);assertEquals(1001,f.last().valueRial);
        assertEquals(0L,f.last().time%60000);assertTrue(f.last().time>=before-60000L&&f.last().time<=System.currentTimeMillis());
        event("واریز سرمایه","٢٠٠١","3002",false);
        event("برداشت خالص","301","2701",false);
        event("سود نقدی دریافتی","91","2610",false);
        event("به‌روزرسانی ارزش",null,"2500",true);
        f=funds().get(0);assertEquals(5,f.events.size());assertEquals("3002",f.sum(CashValueFund.Kind.CONTRIBUTION).toString());
        assertEquals("301",f.sum(CashValueFund.Kind.WITHDRAWAL).toString());assertEquals("91",f.sum(CashValueFund.Kind.DISTRIBUTION).toString());assertEquals("-110",f.profit().toString());
        waitText("آخرین ارزش‌های ثبت‌شده (ممکن است تاریخ‌ها متفاوت باشند): ۲٬۵۰۰ ریال",false);
        assertLegacy();
        String persisted=NexaStore.cashFundsRaw(c);reopen();assertEquals(hero,actualUnitHero());assertIndependentReceiptAndReturn(hero);route();waitText("صندوق تست ۳۱۰",false);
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
