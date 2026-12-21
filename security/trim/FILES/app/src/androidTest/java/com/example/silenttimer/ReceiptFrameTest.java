package com.example.silenttimer;
import android.graphics.*;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.File;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReceiptFrameTest {
    private Bitmap sample(int color){
        Bitmap b=Bitmap.createBitmap(800,1000,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);canvas.drawColor(Color.WHITE);
        Paint p=new Paint();p.setColor(color);
        for(int i=0;i<5;i++)canvas.drawRect(200,300+70*i,600,310+70*i,p);
        return b;
    }
    @Test public void preservesSmallMarksAndOriginal(){
        Bitmap b=sample(Color.BLACK);
        b.setPixel(36,83,Color.rgb(254,254,254));
        b.setPixel(770,911,Color.BLACK);
        Rect area=ReceiptFrame.inspect(b).area;
        assertTrue(area.contains(36,83));assertTrue(area.contains(770,911));
        assertEquals(Color.BLACK,b.getPixel(770,911));
    }
    @Test public void smallerRasterSameGlyphSize(){
        Bitmap b=sample(Color.BLACK);
        ReceiptFrame f=ReceiptFrame.inspect(b);
        Bitmap out=f.render(b);
        assertTrue(out.getWidth()*out.getHeight()<800*1000);
        int x=(400-f.area.left)*2,y=(300-f.area.top)*2;
        assertTrue(Color.red(out.getPixel(x,y+10))<10);
        assertTrue(Color.red(out.getPixel(x,y+22))>245);
        assertEquals(800,b.getWidth());assertFalse(b.isRecycled());
        out.recycle();b.recycle();
    }
    @Test public void improveFaintText(){
        Bitmap b=sample(Color.rgb(237,237,237));
        ReceiptFrame f=ReceiptFrame.inspect(b);
        Bitmap out=f.render(b);
        int x=(400-f.area.left)*2,y=(305-f.area.top)*2;
        assertTrue(Color.red(out.getPixel(x,y+40))-Color.red(out.getPixel(x,y))>55);
        assertEquals(237,Color.red(b.getPixel(400,305)));
    }
    @Test public void preserveDarkBlankAndTransparent(){
        Bitmap b=sample(Color.BLACK);
        Rect all=new Rect(0,0,800,1000);
        b.setPixel(410,101,Color.TRANSPARENT);
        assertEquals(all,ReceiptFrame.inspect(b).area);
        b.eraseColor(Color.WHITE);assertEquals(all,ReceiptFrame.inspect(b).area);
        b.eraseColor(Color.BLACK);assertEquals(all,ReceiptFrame.inspect(b).area);
    }
    @Test public void noCropWhenInkReachesEdges(){
        Bitmap b=sample(Color.BLACK);
        b.setPixel(0,1,Color.BLACK);b.setPixel(799,999,Color.BLACK);
        assertEquals(new Rect(0,0,800,1000),ReceiptFrame.inspect(b).area);
    }
    @Test public void ignoreNearBlankNoise(){
        Bitmap b=sample(Color.rgb(252,252,252));
        assertEquals(1.2f,ReceiptFrame.inspect(b).gain,0.001f);
    }
    @Test public void compareWarmOcr()throws Exception{
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File root=new File(c.getCacheDir(),"frame-test"),data=new File(root,"tessdata");
        assertTrue(data.isDirectory()||data.mkdirs());
        AssetReceiptOcr.copyModel(c,data,"eng.traineddata");
        Bitmap b=Bitmap.createBitmap(1080,1440,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);canvas.drawColor(Color.WHITE);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.BLACK);p.setTextSize(72f);
        for(int i=0;i<3;i++)canvas.drawText("1234567890",320,600+i*112,p);
        long[][] durations=new long[2][5];
        int[] pixels=new int[2],correct=new int[2];
        TessBaseAPI api=new TessBaseAPI();
        try{
            assertTrue(api.init(root.getAbsolutePath(),"eng"));
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
            for(int round=0;round<=5;round++)for(int pass=0;pass<2;pass++){
                int mode=(round+pass)%2;
                long begin=System.nanoTime();
                Bitmap img=(mode==0?ReceiptFrame.baseline(b):ReceiptFrame.inspect(b)).render(b);
                api.setImage(img);
                String text=api.getUTF8Text();
                long elapsed=System.nanoTime()-begin;
                assertNotNull(text);assertFalse(text.trim().isEmpty());
                pixels[mode]=img.getWidth()*img.getHeight();
                if(round>0){
                    durations[mode][round-1]=elapsed/1000;
                    if(text.replaceAll("\\s+","").equals("123456789012345678901234567890"))correct[mode]++;
                }
                img.recycle();
            }
            for(long[] times:durations)Arrays.sort(times);
            android.util.Log.i("NexaFrameBench","pixels="+Arrays.toString(pixels)+" correct="+Arrays.toString(correct)
                +" baseline_us="+Arrays.toString(durations[0])+" adaptive_us="+Arrays.toString(durations[1]));
            assertTrue(pixels[1]<pixels[0]);assertTrue(correct[1]>=correct[0]);
        }finally{api.recycle();b.recycle();}
    }
}
