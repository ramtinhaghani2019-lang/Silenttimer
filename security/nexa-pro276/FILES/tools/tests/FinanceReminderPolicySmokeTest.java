package com.example.silenttimer;
public final class FinanceReminderPolicySmokeTest {
    private static int n;
    private static void ok(boolean b){if(!b)throw new AssertionError(++n);n++;}
    private static void reject(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException ex){n++;}}
    public static void main(String[] args){
        ok(FinanceReminderPolicy.key("a-b_1").equals("personal_finance:a-b_1"));
        ok(FinanceReminderPolicy.owned(FinanceReminderPolicy.key("a")));
        ok(!FinanceReminderPolicy.owned("doc:a"));ok(!FinanceReminderPolicy.owned("bill:a"));
        reject(()->FinanceReminderPolicy.key("x:y"));reject(()->FinanceReminderPolicy.key(null));
        FinanceReminderPolicy.validateDue(true,null,10);n++;
        FinanceReminderPolicy.validateDue(false,null,10);n++;
        FinanceReminderPolicy.validateDue(true,11L,10);n++;
        reject(()->FinanceReminderPolicy.validateDue(false,11L,10));
        reject(()->FinanceReminderPolicy.validateDue(true,10L,10));
        reject(()->FinanceReminderPolicy.validateDue(true,9L,10));
        reject(()->FinanceReminderPolicy.validateDue(true,253402300800000L,10));
        System.out.println("Finance reminder policy checks: "+n);
    }
}
