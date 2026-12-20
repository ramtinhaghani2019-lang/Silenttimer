package com.example.silenttimer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.googlecode.leptonica.android.Pix;
import com.googlecode.leptonica.android.ReadFile;
import com.googlecode.tesseract.android.TessBaseAPI;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import android.util.Base64;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class OcrNativeParityTest {
    private static Bitmap image(String text) {
        Bitmap b=Bitmap.createBitmap(1450,300,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        c.drawColor(Color.WHITE);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        p.setTextSize(100f);
        c.drawText(text,80f,185f,p);
        return b;
    }
    private static String digits(String s) {
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();i++){
            int n=Character.digit(s.charAt(i),10);
            if(n>=0)out.append(n);
        }
        return out.toString();
    }
    private static String ocr(File root,String lang,Bitmap b) {
        TessBaseAPI api=new TessBaseAPI();
        try {
            assertTrue("Native model initialization",api.init(root.getAbsolutePath(),lang));
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_LINE);
            api.setImage(b);
            String text=api.getUTF8Text();
            assertNotNull(text);
            return text.trim().replaceAll("\\s+"," ");
        } finally { api.recycle(); }
    }
    private static void copyModel(Context ctx,File folder,String name)throws Exception {
        try(InputStream in=ctx.getAssets().open("tessdata/"+name);
            FileOutputStream out=new FileOutputStream(new File(folder,name))){
            byte[] buffer=new byte[8192];
            int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
    }
    private static void cleanup(File f) {
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)cleanup(child);
        f.delete();
    }
    private static String encode(String s){
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);
    }
    @Test public void nativePngAndSyntheticOcrParity() throws Exception {
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File root=new File(ctx.getCacheDir(),"nexa-ocr-synthetic-parity");
        cleanup(root);
        File folder=new File(root,"tessdata");
        assertTrue(folder.mkdirs());
        Bitmap eng=image("1234567890"), fas=image("۱۲۳۴۵۶۷۸۹۰");
        Pix pix=null;
        try {
            copyModel(ctx,folder,"eng.traineddata");
            copyModel(ctx,folder,"fas.traineddata");
            String english=ocr(root,"eng",eng);
            String persian=ocr(root,"fas",fas);
            assertEquals("Synthetic English digits","1234567890",digits(english));
            assertFalse("Persian model must produce recognized text",persian.isEmpty());
            File png=new File(root,"synthetic.png");
            try(FileOutputStream out=new FileOutputStream(png)) {
                assertTrue(eng.compress(Bitmap.CompressFormat.PNG,100,out));
            }
            pix=ReadFile.readFile(png);
            assertNotNull("PNG native/compatibility read",pix);
            assertEquals(eng.getWidth(),pix.getWidth());
            assertEquals(eng.getHeight(),pix.getHeight());
            Bundle result=new Bundle();
            result.putString("nexa_ocr_english",encode(english));
            result.putString("nexa_ocr_persian",encode(persian));
            result.putString("nexa_ocr_png",pix.getWidth()+"x"+pix.getHeight());
            InstrumentationRegistry.getInstrumentation().sendStatus(2,result);
        } finally {
            if(pix!=null)pix.recycle();
            eng.recycle();fas.recycle();cleanup(root);
        }
    }
}
