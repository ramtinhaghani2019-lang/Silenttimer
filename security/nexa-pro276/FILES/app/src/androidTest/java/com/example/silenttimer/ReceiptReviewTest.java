package com.example.silenttimer;
import android.graphics.Bitmap;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReceiptReviewTest {
    @Test public void localizedNumbers(){
        assertEquals("1234000",ReceiptReview.number("۱٬۲۳۴٬۰۰۰",0));
        assertEquals("0.125",ReceiptReview.number("٠٫١٢٥٠",1));
        assertEquals("0",ReceiptReview.number("۰",3));
        assertEquals("",ReceiptReview.number(" ",2));
    }
    @Test public void invalidNumbers(){
        for(String s:new String[]{"-1","1,2","12.3.4","0","۱۷x","1e4","1\n2","1.0000000001"})
            assertNull(s,ReceiptReview.number(s,1));
    }
    @Test public void totals(){
        assertFalse(ReceiptReview.mismatch(new String[]{"1000","2","500","5"}));
        assertTrue(ReceiptReview.mismatch(new String[]{"1000","2","500","6"}));
        assertFalse(ReceiptReview.mismatch(new String[]{"1000","","500","6"}));
    }
    @Test public void independentDraft(){
        AssetReceiptParser.Result trusted=new AssetReceiptParser.Result();
        trusted.amountRial="100";trusted.tracking="T";trusted.rawText="sample";
        AssetReceiptParser.Result result=ReceiptReview.draft(trusted,new String[]{"200","1","200","0"});
        assertEquals("100",trusted.amountRial);assertEquals("200",result.amountRial);
        assertEquals("T",result.tracking);assertFalse("sample".equals(result.rawText));
    }
    @Test public void confirmedMetadataOnly(){
        AssetReceiptParser.Result source=new AssetReceiptParser.Result();
        source.hasDate=true;source.jalaliYear=1405;source.jalaliMonth=10;source.jalaliDay=5;
        source.hour=12;source.minute=3;source.tracking="123456789";source.rawText="synthetic";
        String[] v={"1000","2","500","0"};
        AssetReceiptParser.Result declined=ReceiptReview.confirmedDraft(source,v,false,false);
        assertFalse(declined.hasDate);assertEquals(0,declined.jalaliYear);assertEquals("",declined.tracking);
        assertEquals("1000",declined.amountRial);assertTrue(source.hasDate);
        AssetReceiptParser.Result accepted=ReceiptReview.confirmedDraft(source,v,true,true);
        assertTrue(accepted.hasDate);assertEquals(5,accepted.jalaliDay);assertEquals("123456789",accepted.tracking);
        assertFalse("synthetic".equals(accepted.rawText));
        source.jalaliMonth=13;source.tracking="invalid";
        AssetReceiptParser.Result rejected=ReceiptReview.confirmedDraft(source,v,true,true);
        assertFalse(rejected.hasDate);assertEquals("",rejected.tracking);
    }
    @Test public void confirmationFieldsDefaultOff(){
        android.app.Instrumentation i=InstrumentationRegistry.getInstrumentation();
        i.runOnMainSync(()->{
            AssetReceiptParser.Result source=new AssetReceiptParser.Result();
            source.hasDate=true;source.jalaliYear=1405;source.jalaliMonth=10;source.jalaliDay=5;source.tracking="123456";
            ReceiptReview.Fields f=new ReceiptReview.Fields(new android.view.ContextThemeWrapper(i.getTargetContext(),android.R.style.Theme_Material),source,"","");
            assertTrue(f.confirmDate.isEnabled());assertTrue(f.confirmTracking.isEnabled());
            assertFalse(f.confirmDate.isChecked());assertFalse(f.confirmTracking.isChecked());
        });
    }
    @Test public void separateBitmap(){
        Bitmap image=Bitmap.createBitmap(1800,900,Bitmap.Config.ARGB_8888);
        Bitmap copy=ReceiptReview.preview(image);image.recycle();
        assertEquals(1440,copy.getWidth());assertEquals(720,copy.getHeight());
        assertNotSame(copy,ReceiptReview.preview(copy));
    }
    @Test public void editAndRecheck(){
        android.app.Instrumentation i=InstrumentationRegistry.getInstrumentation();
        i.runOnMainSync(()->{
            AssetReceiptParser.Result trusted=new AssetReceiptParser.Result();
            trusted.amountRial="1000";
            ReceiptReview.Fields f=new ReceiptReview.Fields(new android.view.ContextThemeWrapper(
                i.getTargetContext(),android.R.style.Theme_Material),trusted,"احتیاط","");
            assertEquals("نیاز به بررسی",f.marks[0].getText().toString());
            assertEquals("",f.inputs[1].getText().toString());
            f.inputs[1].setText("۲");f.inputs[2].setText("۴۹۰");f.inputs[3].setText("0");
            assertNull(f.checked());assertTrue(f.warning.length()>0);
            f.inputs[3].setText("۲۰");
            assertEquals("ویرایش دستی",f.marks[3].getText().toString());
            assertArrayEquals(new String[]{"1000","2","490","20"},f.checked());
            f.inputs[3].setText("1000");assertNull(f.checked());
        });
    }
}
