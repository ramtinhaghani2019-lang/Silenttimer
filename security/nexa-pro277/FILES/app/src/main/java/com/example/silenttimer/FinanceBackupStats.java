package com.example.silenttimer;
import java.util.*;

/** Counts only; deliberately no names, amounts, notes, identifiers or notification text in a report. */
final class FinanceBackupStats {
    final int accounts,categories,entries,budgets,links,future,other,orphans,duplicates;
    static final class Link {
        final String source;final boolean pending;final long when;
        Link(String source,boolean pending,long when){this.source=source;this.pending=pending;this.when=when;}
    }
    FinanceBackupStats(PersonalFinance.Book book,List<Link> rows,long now){
        accounts=book.accounts.size();categories=book.categories.size();entries=book.entries.size();budgets=book.budgets.size();
        Set<String> valid=new HashSet<>(),seen=new HashSet<>();for(PersonalFinance.Entry e:book.entries)valid.add(FinanceReminderPolicy.key(e.id));
        int l=0,f=0,o=0,bad=0,dup=0;
        for(Link row:rows)if(FinanceReminderPolicy.owned(row.source)){
            l++;
            if(!valid.contains(row.source)){bad++;continue;}
            if(!seen.add(row.source))dup++;
            if(row.pending&&row.when>now)f++;else o++;
        }
        links=l;future=f;other=o;orphans=bad;duplicates=dup;
    }
    String ledgerSummary(){return entries+" تراکنش، "+accounts+" حساب، "+categories+" دسته، "+budgets+" بودجه";}
    String reminderSummary(){return links+" یادآور وابسته ("+future+" فعال با تاریخ آینده، "+other+" سایر، "+orphans+" بدون تراکنش)";}
}
