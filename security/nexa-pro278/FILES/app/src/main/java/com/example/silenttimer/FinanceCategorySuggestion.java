package com.example.silenttimer;

/** Explicitly requested, read-only local category hint. No persistence or network. */
final class FinanceCategorySuggestion {
    private FinanceCategorySuggestion(){}
    static final class Hint {
        final String categoryId;
        final boolean fromHistory;
        Hint(String categoryId,boolean fromHistory){this.categoryId=categoryId;this.fromHistory=fromHistory;}
    }
    private static String words(String text){
        return SearchQueryPolicy.normalize(text).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    private static boolean meaningful(String s){
        int letters=0;
        for(int i=0;i<s.length();i++)if(Character.isLetter(s.charAt(i)))letters++;
        return letters>=2;
    }
    /** Exact matching history only within the selected account and transaction kind.
     * Conflicting matches are deliberately unresolved. Label cues use whole words. */
    static Hint find(PersonalFinance.Book book,String account,String kind,String note,String excludedId){
        if(book==null||PersonalFinance.Book.label(book.accounts,account).isEmpty()
                ||(!PersonalFinance.EXPENSE.equals(kind)&&!PersonalFinance.INCOME.equals(kind)))return null;
        String q=words(note);
        if(!meaningful(q)||q.length()>280)return null;
        String same=null;
        for(PersonalFinance.Entry e:book.entries){
            if(e.id.equals(excludedId)||!e.account.equals(account)||!e.kind.equals(kind)||!q.equals(words(e.note)))continue;
            if(PersonalFinance.Book.label(book.categories,e.category).isEmpty())return null;
            if(same!=null&&!same.equals(e.category))return null;
            same=e.category;
        }
        if(same!=null)return new Hint(same,true);
        String cue=null;
        String padded=" "+q+" ";
        for(PersonalFinance.Named n:book.categories){
            String label=words(n.name);
            if(!meaningful(label)||!padded.contains(" "+label+" "))continue;
            if(cue!=null&&!cue.equals(n.id))return null;
            cue=n.id;
        }
        return cue==null?null:new Hint(cue,false);
    }
}
