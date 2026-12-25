package com.example.silenttimer;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public final class PersonalFinanceReportSmokeTest {
 static int checks=0;
 static void ok(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
    PersonalFinance.Book b=new PersonalFinance.Book();b.addName(true,"one","حساب & <الف>");b.addName(true,"two","دوم");b.addName(false,"c","=نام");b.addName(false,"d","حقوق");long t=PersianDateUtil.toMillis(1405,10,5,12,0),other=PersianDateUtil.toMillis(1405,11,1,1,0);String month=PersonalFinance.month(t);
    b.put(new PersonalFinance.Entry("a","one","c",PersonalFinance.EXPENSE,1_000_000_000_000_000L,t,"=1+1 & <tag>\n💡"));b.put(new PersonalFinance.Entry("b","two","d",PersonalFinance.INCOME,999999999999999L,t+60000,"نام"));b.put(new PersonalFinance.Entry("c","two","d",PersonalFinance.INCOME,1_000_000_000_000_000L,t+120000,"=HYPERLINK(\"x\")"));b.put(new PersonalFinance.Entry("d","one","c",PersonalFinance.EXPENSE,22,other,"خارج ماه"));b.setBudget(month,999999999999999L);
    PersonalFinanceReport r=new PersonalFinanceReport(b,month);ok(r.rows.size()==3);ok(r.total.income==1999999999999999L);ok(r.total.expense==1000000000000000L);ok(r.remaining()==-1);ok(r.total.net()==999999999999999L);ok(r.accounts.get(0).totals.count==1);ok(r.categories.get(1).totals.income==1999999999999999L);ok(r.rows.get(0).id.equals("c"));ok(PersonalFinanceReport.exactToman(-1).equals("-0.1"));ok(PersonalFinance.amount("۱۰۰۰۰۰۰۰۰۰۰۰۰۰۰۰",false)==PersonalFinance.MAX_AMOUNT);try{PersonalFinance.amount("1000000000000001",false);throw new AssertionError();}catch(IllegalArgumentException ex){checks++;}
    ByteArrayOutputStream out=new ByteArrayOutputStream();r.writeXlsx(out);byte[] bytes=out.toByteArray();Map<String,String> parts=new HashMap<>();DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
    try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){ZipEntry entry;while((entry=zip.getNextEntry())!=null){ByteArrayOutputStream part=new ByteArrayOutputStream();byte[] buf=new byte[4096];int read;while((read=zip.read(buf))!=-1)part.write(buf,0,read);factory.newDocumentBuilder().parse(new ByteArrayInputStream(part.toByteArray()));ok(parts.put(entry.getName(),part.toString("UTF-8"))==null);}}
    ok(parts.size()==9);ok(parts.get("xl/workbook.xml").contains("تراکنش‌ها"));String sheet=parts.get("xl/worksheets/sheet4.xml");ok(sheet.contains("rightToLeft=\"1\""));ok(sheet.contains("1000000000000000"));ok(sheet.contains("=1+1 &amp; &lt;tag&gt;"));ok(sheet.contains("=HYPERLINK("));ok(!sheet.contains("<f>"));ok(!sheet.contains("خارج ماه"));ok(sheet.contains("A1:G4"));ok(parts.get("xl/worksheets/sheet1.xml").contains("1999999999999999"));ok(parts.get("xl/worksheets/sheet1.xml").contains("-0.1"));ok(PersonalFinanceReport.xml("\u0000<&").equals("�&lt;&amp;"));
    if(args.length>0)Files.write(Paths.get(args[0]),bytes);
    PersonalFinanceReport empty=new PersonalFinanceReport(new PersonalFinance.Book(),month);ok(empty.rows.isEmpty());ok(empty.summary().get(6)[0].equals("بودجه تعیین نشده است"));System.out.println("PASS PersonalFinanceReport: "+checks+" checks (XLSX parts XML parsed)");
 }
}
