package com.example.silenttimer;

import java.util.ArrayList;
import java.util.List;

/** Read-only projections: finance notes and document numbers may be searched but never previewed. */
final class UnifiedRecordSearch {
    static final String FINANCE_ID="nexa.search.finance_id",FINANCE_KIND="nexa.search.finance_kind",DOCUMENT_ID="nexa.search.document_id";
    private UnifiedRecordSearch(){}
    static final class Hit {
        final String id,kind,title,detail;
        final int score;
        Hit(String id,String kind,String title,String detail,int score){
            this.id=id;this.kind=kind;this.title=title;this.detail=detail;this.score=score;
        }
    }
    static List<Hit> finance(PersonalFinance.Book book,String query){
        List<Hit> hits=new ArrayList<>();
        if(SearchQueryPolicy.normalize(query).isEmpty())return hits;
        for(boolean account:new boolean[]{true,false}){
            String kind=account?"account":"category",label=account?"حساب":"دسته";
            for(PersonalFinance.Named n:book.names(account)){
                int score=best(n.name,n.name+" "+label+" مالی درآمد هزینه",query);
                if(score>0)hits.add(new Hit(n.id,kind,n.name,label+" • دفتر درآمد و هزینه",score));
            }
        }
        for(PersonalFinance.Entry e:book.entries){
            String kind=PersonalFinance.INCOME.equals(e.kind)?"درآمد":"هزینه";
            String account=PersonalFinance.Book.label(book.accounts,e.account);
            String category=PersonalFinance.Book.label(book.categories,e.category);
            String date=PersianDateUtil.pretty(e.when),numeric=PersianDateUtil.format(e.when);
            String amountRial=e.rial+" ریال",amountToman=(e.rial/10)+(e.rial%10==0?"":"٫"+e.rial%10)+" تومان";
            String hay=kind+" "+account+" "+category+" "+date+" "+numeric+" "+e.note;
            String compactAmountQuery=compactNumberQuery(query);
            // Amount-only searches match the complete value, not prefixes/partial digits.
            int score=compactAmountQuery!=null?
                    amountScore(compactAmountQuery,amountRial,amountToman):best(kind+" "+account+" "+category,hay,query);
            if(score>0)hits.add(new Hit(e.id,"entry",kind+" • "+category,
                    account+" • "+date+" • "+PersonalFinance.rial(e.rial),score));
        }
        return hits;
    }
    private static int best(String title,String content,String query){
        return Math.max(SearchQueryPolicy.score(title,query),SearchQueryPolicy.score(content,query));
    }
    private static String compactNumberQuery(String raw){
        String q=SearchQueryPolicy.normalize(raw==null?"":raw.replace(",","").replace("٬",""));
        q=q.replace('.', '٫');
        return q.matches("[0-9]+(٫[0-9])?( (ریال|تومان))?")?q:null;
    }
    private static int amountScore(String query,String rial,String toman){
        if(query.endsWith(" ریال"))return query.equals(rial)?4:0;
        if(query.endsWith(" تومان"))return query.equals(toman)?4:0;
        return query.equals(rial.substring(0,rial.indexOf(' ')))||query.equals(toman.substring(0,toman.indexOf(' ')))?4:0;
    }
    static String expiryLabel(long expiry,long now){
        switch(DocumentExpiryPolicy.status(expiry,now)){
            case UNKNOWN:return "بدون تاریخ انقضا";
            case EXPIRED:return "منقضی شده";
            case SOON:return "نزدیک انقضا";
            default:return "معتبر";
        }
    }
    static Hit document(String id,String title,String type,String number,String note,long expiry,long now,String query){
        String status=expiryLabel(expiry,now);
        String date=expiry>0?PersianDateUtil.format(expiry):"";
        String displayDate=expiry>0?PersianDateUtil.pretty(expiry):"تاریخ ثبت نشده";
        String details=type+" • "+status+" • "+displayDate;
        String old=title+" "+type+" "+number+" "+note;
        // Preserve legacy matches while enriching date/status queries.
        String content=old+" "+status+" "+date+" "+displayDate+" انقضا";
        if(!SearchQueryPolicy.matches(content,query))return null;
        int score=best(title,content,query);
        if(!SearchQueryPolicy.normalize(number).isEmpty()&&SearchQueryPolicy.normalize(number).equals(SearchQueryPolicy.normalize(query)))score=4;
        return new Hit(id,"document",title,details,score);
    }
}
