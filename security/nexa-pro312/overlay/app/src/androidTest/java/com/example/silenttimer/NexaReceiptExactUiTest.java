package com.example.silenttimer;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.math.BigInteger;
import java.util.*;
import static org.junit.Assert.*;

/** Actual native receipt entry/review/commit path, disposable regression package only. */
public class NexaReceiptExactUiTest {
    private static View find(View v,String value,boolean description,boolean prefix,Class<?> kind){
        if(v==null||!v.isShown())return null;
        CharSequence s=description?v.getContentDescription():v instanceof TextView?((TextView)v).getText():null;
        if(kind.isInstance(v)&&s!=null&&(prefix?s.toString().startsWith(value):value.contentEquals(s)))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View n=find(g.getChildAt(i),value,description,prefix,kind);if(n!=null)return n;}}
        return null;
    }
    private static View node(Activity a,String label,boolean desc,Class<?> kind){
        View v=find(a.findViewById(android.R.id.content),label,desc,false,kind);assertNotNull(label,v);return v;
    }
    private static void click(Activity a,String label){
        View v=node(a,label,false,View.class);
        if(v instanceof CompoundButton){v.performClick();assertTrue(label,((CompoundButton)v).isChecked());}
        else assertTrue(label,v.performClick());
    }
    private static void value(Activity a,String label,String raw){
        EditText e=(EditText)node(a,label,true,EditText.class);e.setText(raw);assertEquals(raw,e.getText().toString());
    }
    private static void restore(SharedPreferences p,String k,String v){SharedPreferences.Editor ed=p.edit();if(v==null)ed.remove(k);else ed.putString(k,v);assertTrue(ed.commit());}
    @Test public void actualReceiptPurchaseAndPartialSaleExactRialAmountsAfterReview()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences prefs=c.getSharedPreferences("nexa_store",0);
        String previous=prefs.getString(ReceiptLotCodec.KEY,null),assets=prefs.getString("assets",null),finance=prefs.getString(PersonalFinanceStore.KEY,null);
        boolean unlocked=SecurityGate.isUnlocked();SecurityGate.unlock(c);Activity a=null;
        try{
            assertTrue(prefs.edit().remove(ReceiptLotCodec.KEY).commit());
            a=inst.startActivitySync(new Intent(c,AssetsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();final Activity page=a;
            inst.runOnMainSync(()->{
                boolean secure=(page.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;
                assertEquals(!BuildConfig.NEXA_QA_CAPTURE,secure);
                click(page,"ثبت و سوابق خرید مطابق رسید");click(page,"＋ ثبت خرید مطابق رسید");
                value(page,"نوع دارایی / نام گروه","گروه ساختگی");value(page,"عنوان خرید (اختیاری)","رسید ساختگی");
                value(page,"مقدار دقیق واحد","۲٫۵");click(page,"کل مبلغ پرداختی (با کارمزد)");
                value(page,"مبلغ مطابق گزینه بالا (ریال)","-1003");value(page,"کارمزد همان معامله (ریال)","۳");
                click(page,"این یک خرید جدید است و قبلاً در دارایی‌ها ثبت نشده است.");
                click(page,"بررسی پیش از ثبت");
                assertNull(find(page.findViewById(android.R.id.content),"ثبت قطعی",false,false,View.class));
                assertNull(NexaStore.receiptLotsRaw(c));
                value(page,"مبلغ مطابق گزینه بالا (ریال)","۱۰۰۳");click(page,"بررسی پیش از ثبت");
                assertNull(NexaStore.receiptLotsRaw(c));
                View save=node(page,"ثبت قطعی",false,View.class);assertTrue(save.performClick());save.performClick();
            });inst.waitForIdleSync();
            List<ReceiptLotCodec.Entry> rows=ReceiptLotDraft.read(NexaStore.receiptLotsRaw(c));assertEquals(1,rows.size());ReceiptLotMath.Lot lot=rows.get(0).lot;
            assertEquals(new BigInteger("1000"),lot.purchase.principal);assertEquals(new BigInteger("3"),lot.purchase.fee);assertEquals(new BigInteger("1003"),lot.purchase.gross);
            assertEquals("2.5",ReceiptLotMath.quantityText(lot.remaining));String beforeSale=NexaStore.receiptLotsRaw(c);
            inst.runOnMainSync(()->{
                click(page,"ثبت فروش مطابق رسید");value(page,"مقدار دقیق واحد","۱٫۲۵");
                click(page,"ارزش ناخالص فروش (پیش از کارمزد)");value(page,"مبلغ مطابق گزینه بالا (ریال)","۷۰۰");value(page,"کارمزد همان معامله (ریال)","۲");
                click(page,"بررسی پیش از ثبت");assertEquals(beforeSale,NexaStore.receiptLotsRaw(c));
                View save=node(page,"ثبت قطعی",false,View.class);assertTrue(save.performClick());save.performClick();
            });inst.waitForIdleSync();
            rows=ReceiptLotDraft.read(NexaStore.receiptLotsRaw(c));assertEquals(1,rows.size());lot=rows.get(0).lot;assertEquals(1,lot.events.size());
            ReceiptLotMath.Applied sale=lot.events.get(0);
            assertEquals(new BigInteger("698"),sale.sale.net);assertEquals(new BigInteger("500"),sale.principal);assertEquals(new BigInteger("2"),sale.fee);assertEquals(new BigInteger("196"),sale.profit);
            assertEquals(new BigInteger("501"),lot.openCost());assertEquals("1.25",ReceiptLotMath.quantityText(lot.remaining));
            assertEquals(assets,prefs.getString("assets",null));assertEquals(finance,prefs.getString(PersonalFinanceStore.KEY,null));
        }finally{
            if(a!=null){final Activity page=a;inst.runOnMainSync(page::finish);inst.waitForIdleSync();}
            restore(prefs,ReceiptLotCodec.KEY,previous);if(!unlocked)SecurityGate.lock();
        }
    }
}
