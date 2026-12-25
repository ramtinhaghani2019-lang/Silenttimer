package com.example.silenttimer;
public final class FinanceCategorySuggestionSmokeTest {
    private static int n;
    private static void ok(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
    private static PersonalFinance.Entry row(String id,String a,String c,String kind,String note){return new PersonalFinance.Entry(id,a,c,kind,1,1,note);}
    private static FinanceCategorySuggestion.Hint hint(PersonalFinance.Book b,String note,String account,String kind,String exclude){return FinanceCategorySuggestion.find(b,account,kind,note,exclude);}
    public static void main(String[] args){
        PersonalFinance.Book b=new PersonalFinance.Book();b.addName(true,"a","حساب الف");b.addName(true,"b","حساب ب");b.addName(false,"c","خرید کتاب");b.addName(false,"d","خوراک");
        ok(hint(b,"پرداخت خرید کتاب","a",PersonalFinance.EXPENSE,null).categoryId.equals("c"));
        ok(!hint(b,"پرداخت خرید کتاب","a",PersonalFinance.EXPENSE,null).fromHistory);
        ok(hint(b,"خوراکی","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"خرید کتاب و خوراک","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"۱۲۳۴۵","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"خوراک","unknown",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"خوراک","a","other",null)==null);
        b.put(row("e","a","c",PersonalFinance.EXPENSE,"آزمايش ۱۲"));
        b.put(row("f","b","d",PersonalFinance.EXPENSE,"آزمایش 12"));
        b.put(row("g","a","d",PersonalFinance.INCOME,"آزمایش 12"));
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.EXPENSE,null).categoryId.equals("c"));
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.EXPENSE,null).fromHistory);
        ok(hint(b,"ازمایش ١٢","b",PersonalFinance.EXPENSE,null).categoryId.equals("d"));
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.INCOME,null).categoryId.equals("d"));
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.EXPENSE,"e")==null);
        b.put(row("h","a","d",PersonalFinance.EXPENSE,"آزمایش 12"));
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"ازمایش ١٢","a",PersonalFinance.EXPENSE,"h").categoryId.equals("c"));
        ok(b.entries.size()==4&&b.entries.get(0).category.equals("c"));ok(b.categories.size()==2);
        b.rename(false,"d","خوراک و غذا");
        ok(hint(b,"خوراک","a",PersonalFinance.EXPENSE,null)==null);
        ok(hint(b,"خوراک و غذا","a",PersonalFinance.EXPENSE,null).categoryId.equals("d"));
        System.out.println("PASS: "+n+" finance suggestion checks");
    }
}
