package com.example.silenttimer;
import android.graphics.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PersianIntegerReaderTest {
    private String read(String text,int size,int color,int style) {
        Bitmap b=Bitmap.createBitmap(1450,300,Bitmap.Config.ARGB_8888);
        try{
            Canvas c=new Canvas(b);c.drawColor(Color.WHITE);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);p.setTextSize(size);
            p.setTypeface(Typeface.create("sans-serif",style));c.drawText(text,80,185,p);
            return PersianIntegerReader.read(b);
        }finally{b.recycle();}
    }
    @Test public void originalFailedLine(){assertEquals("1234567890",read("۱۲۳۴۵۶۷۸۹۰",100,Color.BLACK,0));}
    @Test public void repeatedDigits(){assertEquals("121212",read("۱۲۱۲۱۲",86,Color.DKGRAY,0));}
    @Test public void boldAmount(){assertEquals("985632",read("۹۸۵۶۳۲",100,Color.BLACK,1));}
    @Test public void rejectUnclear(){
        for(String value:new String[]{"","۱۲۳","۰۱۲۳۴۵","۱۲۳۴٫۵۶","۱۲۳۴٬۵۶۷","۱۲۳۴ - ۵۶۷۸","۱۲۳۴۵۶۷۸۹۰۱۲۳۴۵۶"})
            assertEquals(value,"",read(value,90,Color.BLACK,0));
    }
}
