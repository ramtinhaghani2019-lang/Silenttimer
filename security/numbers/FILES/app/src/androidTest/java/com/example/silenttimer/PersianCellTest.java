package com.example.silenttimer;
import android.graphics.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class PersianCellTest {
    private static String read(String label,String field,int shade,int size){
        Bitmap b=Bitmap.createBitmap(1200,220,Bitmap.Config.ARGB_8888);
        try{
            Canvas c=new Canvas(b); c.drawColor(Color.rgb(242,242,242));
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(Color.rgb(shade,shade,shade));
            p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(size);
            c.drawText(label,50,145,p);
            return PersianIntegerReader.readCell(b,field);
        }finally{b.recycle();}
    }
    @Test public void groupedRials(){assertEquals("12345678",read("۱۲٬۳۴۵٬۶۷۸","amount",20,100));}
    @Test public void decimalWeight(){assertEquals("12.3456",read("۱۲٫۳۴۵۶","gross",0,100));}
    @Test public void fractionalFee(){assertEquals("0.005",read("۰٫۰۰۵","gramFee",0,100));}
    @Test public void fadedPrice(){assertEquals("985632",read("۹۸۵۶۳۲","price",185,80));}
    @Test public void fadedGroupedFee(){assertEquals("12500",read("۱۲٬۵۰۰","cashFee",175,100));}
    @Test public void rejectUncertain(){
        assertEquals("",read("۱۲٫۳۴۵","amount",0,100));
        assertEquals("",read("۱۲٬۳۴","amount",0,100));
        assertEquals("",read("۱۲٬۳۴۵","gross",0,100));
        assertEquals("",read("۱۲۳۴۵۶","gross",0,100));
        assertEquals("",read("۱۲۳۴۵۶","amount",230,100));
    }
    @Test public void boundsAndSyntax(){
        for(String t:new String[]{"1,2,345","123,45","01,234","1234.56","1234-","1,000,000,000,000,000"})
            assertEquals("",PersianIntegerReader.normalize(t,"amount"));
        for(String t:new String[]{"0.0",".25","12.","1.2.3","12,345","1.1234567890"})
            assertEquals("",PersianIntegerReader.normalize(t,"gross"));
        assertEquals("1234567",PersianIntegerReader.normalize("1,234,567","price"));
    }
}
