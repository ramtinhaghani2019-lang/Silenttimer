package com.example.silenttimer;
import java.util.List;
public final class UnifiedRecordSearchSmokeTest {
    private static int n;
    private static void ok(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
    public static void main(String[] args){
        PersonalFinance.Book b=new PersonalFinance.Book();
        b.addName(true,"a","حساب بانکی");b.addName(false,"c","خرید کتاب");
        long date=PersianDateUtil.toMillis(1405,10,5,12,0);
        b.put(new PersonalFinance.Entry("e","a","c",PersonalFinance.EXPENSE,123451,date,"یادداشت خصوصی"));
        ok(UnifiedRecordSearch.finance(b,"").isEmpty());
        List<UnifiedRecordSearch.Hit> hits=UnifiedRecordSearch.finance(b,"حساب بانكي");ok(hits.size()==2);
        ok(hits.stream().anyMatch(h->h.id.equals("a")&&h.kind.equals("account")&&h.score==4));
        hits=UnifiedRecordSearch.finance(b,"خريد كتاب");ok(hits.size()==2);
        ok(hits.stream().anyMatch(h->h.id.equals("c")&&h.kind.equals("category")));
        hits=UnifiedRecordSearch.finance(b,"یادداشت خصوصی");ok(hits.size()==1&&hits.get(0).id.equals("e"));
        ok(!hits.get(0).detail.contains("خصوصی")&&!hits.get(0).title.contains("خصوصی"));
        ok(UnifiedRecordSearch.finance(b,"۱۲۳۴۵۱ ریال").size()==1);
        ok(UnifiedRecordSearch.finance(b,"۱۲۳٬۴۵۱ ریال").size()==1);
        ok(UnifiedRecordSearch.finance(b,"۱۲۳۴۵٫۱ تومان").size()==1);
        ok(UnifiedRecordSearch.finance(b,"۱۲۳۴۵ تومان").isEmpty());
        ok(UnifiedRecordSearch.finance(b,"۱۲۳ ریال").isEmpty());
        ok(UnifiedRecordSearch.finance(b,"۱۴۰۵/۱۰").size()==1);
        ok(UnifiedRecordSearch.finance(b,"هزینه کتاب بانکی").size()==1);
        ok(UnifiedRecordSearch.finance(b,"غایب").isEmpty());
        UnifiedRecordSearch.Hit d=UnifiedRecordSearch.document("doc","گواهی","مدرک","ABC۱۲۳","یادداشت حساس",date+1,date,"ABC123");
        ok(d!=null&&d.score==4&&d.id.equals("doc"));
        ok(!d.detail.contains("ABC")&&!d.detail.contains("حساس"));
        ok(UnifiedRecordSearch.document("doc","گواهی","مدرک","ABC۱۲۳","یادداشت حساس",date+1,date,"یادداشت حساس")!=null);
        ok(UnifiedRecordSearch.document("doc","گواهی","مدرک","","",date+1,date,"نزدیک انقضا")!=null);
        ok(UnifiedRecordSearch.document("doc","گواهی","مدرک","","",date,date,"منقضی شده")!=null);
        ok(UnifiedRecordSearch.document("doc","گواهی","مدرک","","",0,date,"بدون تاریخ انقضا")!=null);
        ok(!UnifiedRecordSearch.document("doc","گواهی","مدرک","","",0,date,"گواهی").detail.contains("1348"));
        ok(UnifiedRecordSearch.document("doc","گواهی","مدرک","","",date,date,"بی‌ربط")==null);
        ok(b.entries.size()==1&&b.entries.get(0).rial==123451&&b.entries.get(0).note.equals("یادداشت خصوصی"));
        System.out.println("PASS: UnifiedRecordSearch "+n+" checks");
    }
}
