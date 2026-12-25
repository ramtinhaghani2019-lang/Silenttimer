package com.example.silenttimer;

/** Expiry is an exact instant; classify before rounding days for presentation. */
final class DocumentExpiryPolicy {
    static final long DAY_MS=86_400_000L;
    static final long SOON_MS=30L*DAY_MS;
    enum Status { UNKNOWN, EXPIRED, SOON, VALID }
    private DocumentExpiryPolicy(){}

    static Status status(long expiry,long now){
        if(expiry<=0)return Status.UNKNOWN;
        if(expiry<=now)return Status.EXPIRED;
        return expiry-now<=SOON_MS?Status.SOON:Status.VALID;
    }

    /** Complete elapsed days (or remaining days); exact time still drives status. */
    static long wholeDays(long expiry,long now){
        if(expiry<=0)return 0;
        return Math.abs(expiry-now)/DAY_MS;
    }

    /** Legacy dates are left intact when unrelated fields are edited. */
    static boolean canSave(long issue,long expiry,boolean editing,long oldIssue,long oldExpiry){
        if(editing&&issue==oldIssue&&expiry==oldExpiry)return true;
        return issue>=0&&expiry>0&&(issue==0||expiry>=issue);
    }

    static boolean hasFutureAlert(long expiry,String rules,long now){
        if(expiry<=now)return false;
        for(String rule:AlertRules.split(rules))if(AlertRules.trigger(expiry,rule)>now)return true;
        return false;
    }

    static boolean validAlertRules(long expiry,String rules){
        if(expiry<=0||AlertRules.split(rules).isEmpty())return false;
        for(String rule:AlertRules.split(rules))if(AlertRules.trigger(expiry,rule)<=0)return false;
        return true;
    }
}
