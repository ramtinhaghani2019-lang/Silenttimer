package com.example.silenttimer;
import android.graphics.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReceiptQualityTest {
    private Bitmap rows(float tilt,int color,int count){
        Bitmap b=Bitmap.createBitmap(480,600,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(Color.WHITE);c.rotate(tilt,240,300);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);
        for(int i=0;i<count;i++)c.drawRect(55,65+i*55,425,73+i*55,p);
        return b;
    }
    private void verifySlope(float degrees){
        Bitmap src=rows(degrees,Color.BLACK,9);
        ReceiptQuality q=ReceiptQuality.inspect(src);
        assertEquals(degrees,q.slope,.5f);
        Bitmap corrected=q.straighten(src);
        assertNotSame(src,corrected);assertFalse(src.isRecycled());
        assertTrue(corrected.getWidth()>=src.getWidth());
        assertEquals(0f,ReceiptQuality.inspect(corrected).slope,.01f);
        assertEquals(Color.WHITE,corrected.getPixel(0,0));
        corrected.recycle();src.recycle();
    }
    @Test public void clockwise(){verifySlope(4);}
    @Test public void counterClockwise(){verifySlope(-3);}
    @Test public void uprightSameBitmap(){
        Bitmap b=rows(0,Color.BLACK,9);
        ReceiptQuality q=ReceiptQuality.inspect(b);
        assertSame(b,q.straighten(b));assertTrue(q.issue.isEmpty());b.recycle();
    }
    @Test public void excessiveTilt(){
        Bitmap b=rows(8,Color.BLACK,9);
        ReceiptQuality q=ReceiptQuality.inspect(b);
        assertSame(b,q.straighten(b));assertFalse(q.issue.isEmpty());b.recycle();
    }
    @Test public void noGuessFromSingleLine(){
        Bitmap b=rows(4,Color.BLACK,1);
        assertEquals(0f,ReceiptQuality.inspect(b).slope,.01f);b.recycle();
    }
    @Test public void lowContrastAndBlank(){
        for(int n:new int[]{0,9}){
            Bitmap b=rows(3,Color.rgb(224,224,224),n);
            ReceiptQuality q=ReceiptQuality.inspect(b);
            assertFalse(q.issue.isEmpty());assertSame(b,q.straighten(b));b.recycle();
        }
    }
    @Test public void softEdges(){
        Bitmap b=Bitmap.createBitmap(480,600,Bitmap.Config.ARGB_8888);
        for(int y=0;y<600;y++){
            int v=Math.abs(100-y%200)*2+40;
            for(int x=0;x<480;x++)b.setPixel(x,y,Color.rgb(v,v,v));
        }
        assertTrue(ReceiptQuality.inspect(b).issue.contains("لبه"));b.recycle();
    }
    @Test public void smallImage(){
        Bitmap b=Bitmap.createBitmap(120,90,Bitmap.Config.ARGB_8888);
        assertFalse(ReceiptQuality.inspect(b).issue.isEmpty());b.recycle();
    }
    @Test public void reviewRequired(){
        assertEquals("",ReceiptQuality.warning("",true,4));
        assertEquals("weak",ReceiptQuality.warning("weak",true,4));
        assertFalse(ReceiptQuality.warning("",false,0).isEmpty());
        assertFalse(ReceiptQuality.warning("",false,3).isEmpty());
    }
}
