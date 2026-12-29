package com.example.silenttimer;

import android.app.Instrumentation;
import android.content.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.graphics.Rect;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import java.util.*;
import org.json.*;
import static org.junit.Assert.*;

/** Actual regression AssetsActivity -> lot details -> native dated sale dialog. */
public class AssetDatedSaleUiTest {
    private Context c;private Instrumentation inst;private SharedPreferences prefs;
    private AssetsActivity activity;private String priorAssets,priorHistory;
    private boolean priorUnlock;
    @Before public void setup(){
        c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefs=c.getSharedPreferences("nexa_store",0);
        priorAssets=prefs.getString("assets",null);priorHistory=prefs.getString("history",null);
        priorUnlock=SecurityGate.isUnlocked();SecurityGate.unlock();
        // Regression fixture only. Directly seed a disposable asset so guard never touches earlier test state.
        assertTrue(prefs.edit().putString("assets","[]").putString("history","[]").commit());
        NexaStore.AssetEntry x=new NexaStore.AssetEntry();x.name="دارایی فروش آزمایشی";x.type="سایر";
        x.amount=5;x.buyUnitPrice=100;x.currentUnitPrice=120;x.fee=5;
        x.buyDate=System.currentTimeMillis()-3L*365*86400000L;NexaStore.saveAssets(c,Collections.singletonList(x));
    }
    @After public void clean(){
        if(activity!=null){inst.runOnMainSync(activity::finish);inst.waitForIdleSync();}
        if(prefs!=null){SharedPreferences.Editor ed=prefs.edit();if(priorAssets==null)ed.remove("assets");else ed.putString("assets",priorAssets);if(priorHistory==null)ed.remove("history");else ed.putString("history",priorHistory);assertTrue(ed.commit());}
        if(!priorUnlock)SecurityGate.lock();
    }
    private void start(){activity=(AssetsActivity)inst.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();}
    private AccessibilityNodeInfo root(){return inst.getUiAutomation().getRootInActiveWindow();}
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo node,String text,boolean desc,boolean prefix){
        if(node==null)return null;CharSequence s=desc?node.getContentDescription():node.getText();
        if(s!=null&&(prefix?s.toString().startsWith(text):text.contentEquals(s)))return node;
        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo r=find(node.getChild(i),text,desc,prefix);if(r!=null)return r;}return null;
    }
    private static AccessibilityNodeInfo scrollable(AccessibilityNodeInfo node){
        if(node==null)return null;if(node.isScrollable()&&(node.getActions()&AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)!=0)return node;
        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo r=scrollable(node.getChild(i));if(r!=null)return r;}return null;
    }
    private AccessibilityNodeInfo waitNode(String s,boolean desc,boolean prefix){
        long end=SystemClock.elapsedRealtime()+8000;int attempt=0;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=find(root(),s,desc,prefix);if(n!=null)return n;
            if(++attempt%5==0){AccessibilityNodeInfo scroll=scrollable(root());if(scroll!=null)scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);}
            SystemClock.sleep(100);
        }throw new AssertionError("missing "+s);
    }
    private void click(String s){click(s,false,false);}
    private void click(String s,boolean desc,boolean prefix){
        AccessibilityNodeInfo node=waitNode(s,desc,prefix);
        if(!node.isVisibleToUser())node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
        while(node!=null&&!node.isClickable())node=node.getParent();
        assertNotNull(s,node);assertTrue(s,node.performAction(AccessibilityNodeInfo.ACTION_CLICK));inst.waitForIdleSync();
    }
    private static void collect(AccessibilityNodeInfo n,String type,List<AccessibilityNodeInfo> out){
        if(n==null)return;
        if(type.contentEquals(n.getClassName()))out.add(n);
        for(int i=0;i<n.getChildCount();i++)collect(n.getChild(i),type,out);
    }
    private List<AccessibilityNodeInfo> nodes(String type){List<AccessibilityNodeInfo> out=new ArrayList<>();collect(root(),type,out);return out;}
    private static final String QUANTITY="مقدار فروش", PRICE="قیمت فروش هر واحد (ریال)";
    private static AccessibilityNodeInfo field(AccessibilityNodeInfo n,String label){
        if(n==null)return null;
        if("android.widget.EditText".contentEquals(n.getClassName())&&label.contentEquals(n.getContentDescription()==null?"":n.getContentDescription()))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo x=field(n.getChild(i),label);if(x!=null)return x;}
        return null;
    }
    private static String describe(AccessibilityNodeInfo n,int depth){
        if(n==null||depth>5)return "";
        StringBuilder out=new StringBuilder().append(n.getClassName()).append("[").append(n.getContentDescription()).append("|").append(n.getText()).append("] ");
        for(int i=0;i<n.getChildCount()&&i<30;i++)out.append(describe(n.getChild(i),depth+1));
        return out.toString();
    }
    private AccessibilityNodeInfo edit(String label){
        long end=SystemClock.elapsedRealtime()+6000;
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=field(root(),label);
            if(n!=null&&n.isVisibleToUser())return n;
            if(n!=null)n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
            SystemClock.sleep(100);
        }
        throw new AssertionError("Missing visible sale field "+label+"; active="+describe(root(),0));
    }
    private void assertRaw(String label,String value){
        long end=SystemClock.elapsedRealtime()+4000;String observed="";
        while(SystemClock.elapsedRealtime()<end){
            AccessibilityNodeInfo n=field(root(),label);
            if(n!=null){
                observed=String.valueOf(n.getText());
                if(value.equals(observed)&&!n.isShowingHintText())return;
            }
            SystemClock.sleep(100);
        }
        assertEquals("raw field "+label+"; active="+describe(root(),0),value,observed);
        fail("still showing hint for "+label);
    }
    private void type(String label,String raw){
        AccessibilityNodeInfo n=edit(label);
        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,raw);
        assertTrue("set "+label,n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b));inst.waitForIdleSync();
        assertRaw(label,raw);
    }
    private AssetSaleHistory.History details()throws Exception{return AssetSaleHistory.history(new JSONArray(NexaStore.assetSalesRaw(c)).getJSONObject(0));}
    private void lot(){click("جزئیات خرید سایر",true,false);click("ثبت فروش این خرید");}
    private int eventCount()throws Exception{AssetSaleHistory.History h=details();return h==null?0:h.records.size();}
    private static View title(View v,String text){
        if(v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){View found=title(group.getChildAt(i),text);if(found!=null)return found;}}
        return null;
    }
    private void assertHistoryWindow(){
        long end=SystemClock.elapsedRealtime()+8000;
        boolean[] shown={false},focus={false};
        while(SystemClock.elapsedRealtime()<end){
            inst.runOnMainSync(()->{
                View heading=title(activity.getWindow().getDecorView(),"سوابق دارایی‌ها");
                focus[0]=activity.hasWindowFocus();
                shown[0]=heading!=null&&heading.isShown()&&heading.getGlobalVisibleRect(new Rect());
            });
            if(focus[0]&&shown[0])return;
            SystemClock.sleep(100);
        }
        fail("History native header visible="+shown[0]+", activity window focused="+focus[0]+"; active="+describe(root(),0));
    }
    private void save()throws Exception{
        int initial=eventCount();
        click("بررسی فروش");waitNode("تأیید فروش",false,false);
        AccessibilityNodeInfo n=waitNode("ثبت قطعی فروش",false,false);
        assertTrue(n.performAction(AccessibilityNodeInfo.ACTION_CLICK));n.performAction(AccessibilityNodeInfo.ACTION_CLICK);inst.waitForIdleSync();
        long end=SystemClock.elapsedRealtime()+6000;
        while(eventCount()==initial&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);
        assertEquals("Confirmed exactly one sale; active="+describe(root(),0),initial+1,eventCount());
        // Check the real visible native header AND foreground window focus, not a potentially stale accessibility root.
        assertHistoryWindow();
    }
    @Test public void actualOldDatePartialAndFullSalePersistsHistory()throws Exception{
        start();click("سوابق");lot();
        String raw=NexaStore.assetSalesRaw(c);type(QUANTITY,"-2");type(PRICE,"1500");click("بررسی فروش");
        assertRaw(QUANTITY,"-2");assertEquals(raw,NexaStore.assetSalesRaw(c));
        type(QUANTITY,"۲");type(PRICE,"۱۵۰۰");
        click("تاریخ واقعی فروش: ",false,true);waitNode("تاریخ و ساعت واقعی فروش",false,false);
        List<AccessibilityNodeInfo> pickers=nodes("android.widget.NumberPicker");assertEquals(3,pickers.size());
        // The year spinner is last in the real LTR day/month/year row; select preceding year.
        assertTrue(pickers.get(2).performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD));inst.waitForIdleSync();
        click("تأیید");save();
        AssetSaleHistory.History h=details();assertEquals(1,h.records.size());
        long actual=h.records.get(0).actual,now=System.currentTimeMillis();
        assertTrue("historical date persisted",actual<now-330L*86400000L&&actual>now-400L*86400000L);
        assertEquals(2d,h.records.get(0).quantity,0d);assertEquals(150d,h.records.get(0).price,0d);assertEquals(3d,NexaStore.assets(c).get(0).amount,0d);
        lot();click("فروش تمام موجودی");assertRaw(QUANTITY,"3");type(PRICE,"۱۷۰۰");save();
        h=details();assertEquals(2,h.records.size());assertEquals(0d,NexaStore.assets(c).get(0).amount,0d);
        assertEquals(actual,h.byDate().get(1).actual);
        String persisted=NexaStore.assetSalesRaw(c);inst.runOnMainSync(activity::finish);inst.waitForIdleSync();start();click("سوابق");
        waitNode("تاریخ واقعی فروش: "+PersianDateUtil.pretty(actual),false,false);
        assertEquals(persisted,NexaStore.assetSalesRaw(c));assertEquals("[]",prefs.getString("history",null)); // no fake current-date event
    }
}
