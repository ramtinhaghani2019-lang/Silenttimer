package com.example.silenttimer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Read-only snapshot for an entire Persian month; independent from legacy ledger and UI filters. */
final class PersonalFinanceReport {
    static final String XLSX_MIME="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    final String month;
    final PersonalFinance.Totals total=new PersonalFinance.Totals();
    final long budget;
    final List<Group> accounts=new ArrayList<>(),categories=new ArrayList<>();
    final List<Row> rows=new ArrayList<>();
    static final class Group {
        final String name;final PersonalFinance.Totals totals=new PersonalFinance.Totals();
        Group(String name){this.name=name;}
    }
    static final class Row {
        final String date,account,category,kind,note;final long rial,when;final String id;
        Row(PersonalFinance.Entry e,String account,String category){date=PersianDateUtil.pretty(e.when);this.account=account;this.category=category;kind=e.kind;note=e.note;rial=e.rial;when=e.when;id=e.id;}
        String kindLabel(){return PersonalFinance.INCOME.equals(kind)?"درآمد":"هزینه";}
    }
    PersonalFinanceReport(PersonalFinance.Book book,String month){
        PersonalFinance.validateMonth(month);this.month=month;budget=book.budget(month);
        Map<String,Group> ac=new LinkedHashMap<>(),ca=new LinkedHashMap<>();
        for(PersonalFinance.Named n:book.accounts){Group g=new Group(n.name);ac.put(n.id,g);accounts.add(g);}
        for(PersonalFinance.Named n:book.categories){Group g=new Group(n.name);ca.put(n.id,g);categories.add(g);}
        for(PersonalFinance.Entry e:book.entries){if(!month.equals(PersonalFinance.month(e.when)))continue;
            Group a=ac.get(e.account),c=ca.get(e.category);if(a==null||c==null)throw new IllegalArgumentException("دفتر نامعتبر است.");
            total.accept(e);a.totals.accept(e);c.totals.accept(e);rows.add(new Row(e,a.name,c.name));}
        rows.sort(Comparator.comparingLong((Row r)->r.when).reversed().thenComparing(r->r.id));
    }
    long remaining(){return Math.subtractExact(budget,total.expense);}
    static String exactToman(long r){long abs=Math.abs(r);return (r<0?"-":"")+(abs/10)+(abs%10==0?"":"."+abs%10);}
    private static String rial(long r){return Long.toString(r);}
    List<String[]> summary(){List<String[]> a=new ArrayList<>();a.add(new String[]{"شاخص","مقدار دقیق (ریال)","مقدار دقیق (تومان)"});
        a.add(new String[]{"ماه شمسی",month,""});a.add(new String[]{"تعداد تراکنش",Integer.toString(total.count),""});
        addAmount(a,"درآمد",total.income);addAmount(a,"هزینه",total.expense);addAmount(a,"خالص گردش",total.net());
        if(budget>0){addAmount(a,"بودجه",budget);addAmount(a,"مانده بودجه",remaining());}else a.add(new String[]{"بودجه تعیین نشده است","",""});
        a.add(new String[]{"دفتر مستقل شخصی؛ همه حساب‌ها و دسته‌های این ماه","",""});
        a.add(new String[]{"مبالغ به‌صورت متن دقیق ذخیره شده‌اند؛ برای جلوگیری از گرد شدن اکسل.","",""});return a;}
    private static void addAmount(List<String[]> a,String label,long r){a.add(new String[]{label,rial(r),exactToman(r)});}
    static List<String[]> groups(List<Group> gs){List<String[]> a=new ArrayList<>();a.add(new String[]{"نام","تعداد","درآمد (ریال)","هزینه (ریال)","خالص (ریال)","درآمد (تومان)","هزینه (تومان)","خالص (تومان)"});for(Group g:gs){PersonalFinance.Totals t=g.totals;a.add(new String[]{g.name,Integer.toString(t.count),rial(t.income),rial(t.expense),rial(t.net()),exactToman(t.income),exactToman(t.expense),exactToman(t.net())});}return a;}
    List<String[]> transactions(){List<String[]> a=new ArrayList<>();a.add(new String[]{"تاریخ و زمان شمسی","نوع","حساب","دسته","مبلغ (ریال)","مبلغ (تومان)","شرح"});for(Row r:rows)a.add(new String[]{r.date,r.kindLabel(),r.account,r.category,rial(r.rial),exactToman(r.rial),r.note});return a;}
    /** OOXML XLSX without dependencies. Inline strings guarantee exact amounts and never execute user formulas.
     * Excel is limited to 15 significant numeric digits; exact rial/toman are intentionally text. */
    void writeXlsx(OutputStream out)throws IOException{
        ZipOutputStream z=new ZipOutputStream(out,StandardCharsets.UTF_8);
        try{
            part(z,"[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"+sheetTypes()+"</Types>");
            part(z,"_rels/.rels","<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            StringBuilder wb=new StringBuilder("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");StringBuilder rel=new StringBuilder("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");String[] names={"خلاصه","حساب‌ها","دسته‌ها","تراکنش‌ها"};
            for(int i=1;i<=4;i++){wb.append("<sheet name=\"").append(names[i-1]).append("\" sheetId=\"").append(i).append("\" r:id=\"rId").append(i).append("\"/>");rel.append("<Relationship Id=\"rId").append(i).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet").append(i).append(".xml\"/>");}
            part(z,"xl/workbook.xml",wb.append("</sheets></workbook>").toString());part(z,"xl/_rels/workbook.xml.rels",rel.append("<Relationship Id=\"rId5\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>").toString());
            part(z,"xl/styles.xml","<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Arial\"/></font><font><b/><color rgb=\"FFFFFFFF\"/><sz val=\"11\"/><name val=\"Arial\"/></font></fonts><fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF43379C\"/><bgColor indexed=\"64\"/></patternFill></fill></fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"2\"><xf numFmtId=\"49\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/><xf numFmtId=\"49\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\"/></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            sheet(z,1,summary(),new int[]{75,27,27},false);sheet(z,2,groups(accounts),new int[]{34,12,24,24,24,24,24,24},true);sheet(z,3,groups(categories),new int[]{34,12,24,24,24,24,24,24},true);sheet(z,4,transactions(),new int[]{32,14,34,34,24,24,75},true);z.finish();
        }finally{z.close();}
    }
    private static String sheetTypes(){StringBuilder s=new StringBuilder();for(int i=1;i<=4;i++)s.append("<Override PartName=\"/xl/worksheets/sheet").append(i).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");return s.toString();}
    private static void part(ZipOutputStream z,String path,String body)throws IOException{z.putNextEntry(new ZipEntry(path));write(z,"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"+body);z.closeEntry();}
    private static void write(OutputStream z,String s)throws IOException{z.write(s.getBytes(StandardCharsets.UTF_8));}
    private static void sheet(ZipOutputStream z,int index,List<String[]> rows,int[] widths,boolean filter)throws IOException{
        z.putNextEntry(new ZipEntry("xl/worksheets/sheet"+index+".xml"));write(z,"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\" rightToLeft=\"1\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");for(int i=0;i<widths.length;i++)write(z,"<col min=\""+(i+1)+"\" max=\""+(i+1)+"\" width=\""+widths[i]+"\" customWidth=\"1\"/>");write(z,"</cols><sheetData>");
        for(int i=0;i<rows.size();i++){StringBuilder b=new StringBuilder("<row r=\"").append(i+1).append("\">");String[] row=rows.get(i);for(int j=0;j<row.length;j++)b.append("<c r=\"").append((char)('A'+j)).append(i+1).append("\" t=\"inlineStr\" s=\"").append(i==0?1:0).append("\"><is><t xml:space=\"preserve\">").append(xml(row[j])).append("</t></is></c>");write(z,b.append("</row>").toString());}write(z,"</sheetData>");if(filter&&rows.size()>1)write(z,"<autoFilter ref=\"A1:"+(char)('A'+widths.length-1)+rows.size()+"\"/>");write(z,"</worksheet>");z.closeEntry();
    }
    static String xml(String s){StringBuilder a=new StringBuilder();for(int i=0;i<s.length();){int cp=s.codePointAt(i);i+=Character.charCount(cp);if(cp=='&')a.append("&amp;");else if(cp=='<')a.append("&lt;");else if(cp=='>')a.append("&gt;");else if(cp=='\r')a.append("&#13;");else if(cp==9||cp==10||(cp>=0x20&&cp<=0xD7FF)||(cp>=0xE000&&cp<=0xFFFD)||(cp>=0x10000&&cp<=0x10FFFF))a.appendCodePoint(cp);else a.append('\uFFFD');}return a.toString();}
}
