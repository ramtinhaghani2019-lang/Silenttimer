package com.example.silenttimer;

import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import java.io.*;

/** A4 monthly report. Native StaticLayout provides Persian shaping, word wrapping and RTL alignment. */
final class PersonalFinanceReportPdf {
    private static final int W=595,H=842,M=35,CONTENT_W=W-2*M,END=H-62;
    private final PdfDocument doc=new PdfDocument();
    private final PersonalFinanceReport report;
    private final TextPaint text=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private PdfDocument.Page page;private int y,pageNo;
    private PersonalFinanceReportPdf(PersonalFinanceReport report){this.report=report;text.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));}
    static int write(PersonalFinanceReport report,OutputStream out)throws IOException{
        PersonalFinanceReportPdf pdf=new PersonalFinanceReportPdf(report);
        try{pdf.render();pdf.doc.writeTo(out);return pdf.pageNo;}finally{try{if(pdf.page!=null)pdf.finish();}finally{pdf.doc.close();}}
    }
    private StaticLayout layout(String value,boolean heading){
        TextPaint p=new TextPaint(text);p.setTextSize(heading?15:11.5f);p.setColor(heading?0xff322475:0xff20202d);if(heading)p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        return StaticLayout.Builder.obtain(value,0,value.length(),p,CONTENT_W-14).setTextDirection(TextDirectionHeuristics.RTL).setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(true).setLineSpacing(2,1.08f).build();
    }
    private void start(){page=doc.startPage(new PdfDocument.PageInfo.Builder(W,H,++pageNo).create());y=M;block("گزارش درآمد و هزینه نکسا • ماه "+report.month,true,false);block("دفتر مستقل شخصی | همه حساب‌ها و دسته‌های ماه | مبالغ دقیق ریال و تومان",false,false);y+=5;}
    private void finish(){if(page==null)return;Canvas c=page.getCanvas();StaticLayout footer=layout("صفحه "+pageNo+" • اطلاعات مالی شخصی",false);c.save();c.translate(M+7,H-43);footer.draw(c);c.restore();doc.finishPage(page);page=null;}
    private void block(String value,boolean heading,boolean stripe){StaticLayout l=layout(value,heading);int height=l.getHeight()+14;if(height>END-M-90)throw new IllegalArgumentException("اندازه سطر گزارش نامعتبر است.");if(y+height>END){finish();start();}Canvas c=page.getCanvas();if(stripe){Paint bg=new Paint();bg.setColor(0xfff0effb);c.drawRect(M,y,W-M,y+height,bg);}c.save();c.translate(M+7,y+6);l.draw(c);c.restore();y+=height+3;}
    private String amount(long r){return PersonalFinance.rial(r)+" | "+PersonalFinance.toman(r);}
    private void render(){start();block("خلاصه مالی ماه",true,true);block("تعداد تراکنش: "+report.total.count+"\nدرآمد: "+amount(report.total.income)+"\nهزینه: "+amount(report.total.expense)+"\nخالص گردش: "+amount(report.total.net()),false,false);block(report.budget==0?"بودجه تعیین نشده است.":"بودجه: "+amount(report.budget)+"\nمانده بودجه: "+amount(report.remaining()),false,false);
        block("گزارش تفکیکی حساب‌ها",true,true);groups(report.accounts);block("گزارش تفکیکی دسته‌ها",true,true);groups(report.categories);block("ریز تراکنش‌ها (جدیدترین ابتدا)",true,true);if(report.rows.isEmpty())block("تراکنشی در این ماه ثبت نشده است.",false,false);int n=0;for(PersonalFinanceReport.Row r:report.rows){String detail=(++n)+" • "+r.kindLabel()+" • "+amount(r.rial)+"\n"+r.date+"\nحساب: "+clean(r.account)+" | دسته: "+clean(r.category);if(!r.note.isEmpty())detail+="\nشرح: "+clean(r.note);block(detail,false,n%2==0);}finish();}
    private void groups(java.util.List<PersonalFinanceReport.Group> groups){if(groups.isEmpty())block("موردی تعریف نشده است.",false,false);int n=0;for(PersonalFinanceReport.Group g:groups){PersonalFinance.Totals t=g.totals;block(clean(g.name)+" • تعداد: "+t.count+"\nدرآمد: "+amount(t.income)+"\nهزینه: "+amount(t.expense)+"\nخالص: "+amount(t.net()),false,++n%2==0);}}
    private static String clean(String s){return s.replace('\r',' ').replace('\n',' ').replace('\t',' ');}
}
