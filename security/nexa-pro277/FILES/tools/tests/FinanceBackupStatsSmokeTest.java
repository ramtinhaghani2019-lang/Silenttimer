package com.example.silenttimer;
import java.util.*;
public class FinanceBackupStatsSmokeTest {
    private static int n;
    private static void ok(boolean b){if(!b)throw new AssertionError(++n);n++;}
    public static void main(String[] args){
        PersonalFinance.Book b=new PersonalFinance.Book();b.addName(true,"a","Private account");b.addName(false,"c","Private category");
        b.setBudget("1405/09",4800000000L);
        b.put(new PersonalFinance.Entry("e","a","c",PersonalFinance.EXPENSE,1234567L,200,"private note"));
        b.put(new PersonalFinance.Entry("f","a","c",PersonalFinance.INCOME,9876543L,200,"hidden note"));
        List<FinanceBackupStats.Link> l=Arrays.asList(
            new FinanceBackupStats.Link(FinanceReminderPolicy.key("e"),true,101),
            new FinanceBackupStats.Link(FinanceReminderPolicy.key("e"),false,101),
            new FinanceBackupStats.Link(FinanceReminderPolicy.key("f"),true,100),
            new FinanceBackupStats.Link(FinanceReminderPolicy.key("missing"),true,999),
            new FinanceBackupStats.Link("doc:e",true,999));
        FinanceBackupStats s=new FinanceBackupStats(b,l,100);
        ok(s.entries==2);ok(s.accounts==1);ok(s.categories==1);ok(s.budgets==1);
        ok(s.links==4);ok(s.future==1);ok(s.other==2);ok(s.orphans==1);ok(s.duplicates==1);
        ok(s.ledgerSummary().contains("2 تراکنش"));ok(s.reminderSummary().contains("1 بدون تراکنش"));
        String summary=s.ledgerSummary()+s.reminderSummary();
        ok(!summary.contains("Private")&&!summary.contains("1234567")&&!summary.contains("9876543")&&!summary.contains("note"));
        FinanceBackupStats empty=new FinanceBackupStats(new PersonalFinance.Book(),Collections.emptyList(),100);
        ok(empty.entries==0&&empty.links==0&&empty.orphans==0);
        System.out.println("Finance backup count checks: "+n);
    }
}
