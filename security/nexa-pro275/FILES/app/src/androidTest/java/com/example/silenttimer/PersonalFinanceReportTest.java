package com.example.silenttimer;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import androidx.test.core.app.ApplicationProvider;
import java.io.*;
import java.util.zip.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic-only reports; no Activity launch, no real financial records or external storage. */
public class PersonalFinanceReportTest {
    private PersonalFinanceReport report(){
        PersonalFinance.Book b=new PersonalFinance.Book();b.addName(true,"one","حساب نمونه");b.addName(false,"c","خوراک");long t=PersianDateUtil.toMillis(1405,10,5,12,0);
        for(int i=0;i<80;i++)b.put(new PersonalFinance.Entry("e"+i,"one","c",i%2==0?PersonalFinance.INCOME:PersonalFinance.EXPENSE,1_000_000_000_000_000L-i,t+60000L*i,"شرح نمونه & < > =1+1؛ توضیح فارسی"));
        b.put(new PersonalFinance.Entry("not_month","one","c",PersonalFinance.EXPENSE,42,PersianDateUtil.toMillis(1405,11,1,12,0),"خارج ماه"));b.setBudget("1405/10",123456789);return new PersonalFinanceReport(b,"1405/10");
    }
    @Test public void actualXlsxAndroid()throws Exception{
        PersonalFinanceReport r=report();assertEquals(80,r.total.count);assertEquals(40,r.total.net());ByteArrayOutputStream out=new ByteArrayOutputStream();r.writeXlsx(out);int n=0;boolean tx=false;try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry e;while((e=zip.getNextEntry())!=null){n++;ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int read;while((read=zip.read(buffer))!=-1)data.write(buffer,0,read);if(e.getName().equals("xl/worksheets/sheet4.xml")){String xml=data.toString("UTF-8");assertTrue(xml.contains("=1+1"));assertFalse(xml.contains("<f>"));assertTrue(xml.contains("1000000000000000"));assertFalse(xml.contains("خارج ماه"));tx=true;}}}assertEquals(9,n);assertTrue(tx);
    }
    @Test public void actualPdfAndroid()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();File f=File.createTempFile("finance_report_synthetic_",".pdf",c.getCacheDir());
        try{int pages;try(OutputStream out=new FileOutputStream(f)){pages=PersonalFinanceReportPdf.write(report(),out);}assertTrue(pages>1);assertTrue(f.length()>1000);
            try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer renderer=new PdfRenderer(fd)){
                assertEquals(pages,renderer.getPageCount());for(int i:new int[]{0,pages-1}){try(PdfRenderer.Page page=renderer.openPage(i)){assertEquals(595,page.getWidth());assertEquals(842,page.getHeight());Bitmap bm=Bitmap.createBitmap(298,421,Bitmap.Config.ARGB_8888);try{bm.eraseColor(Color.WHITE);page.render(bm,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);boolean ink=false;for(int y=10;y<bm.getHeight()-5&&!ink;y+=2)for(int x=5;x<bm.getWidth()-5;x+=2)if(bm.getPixel(x,y)!=Color.WHITE){ink=true;break;}assertTrue(ink);}finally{bm.recycle();}}}
            }
        }finally{assertTrue(f.delete()||!f.exists());}
    }
}
