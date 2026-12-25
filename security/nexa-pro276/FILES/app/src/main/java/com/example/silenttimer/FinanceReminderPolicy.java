package com.example.silenttimer;

/** Pure ownership and timing policy; no amount or private note enters a reminder. */
final class FinanceReminderPolicy {
    private FinanceReminderPolicy(){}
    static final String PREFIX="personal_finance:";
    static String key(String id){
        if(id==null||!id.matches("[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("شناسه نامعتبر است.");
        return PREFIX+id;
    }
    static boolean owned(String source){return source!=null&&source.startsWith(PREFIX);}
    static void validateDue(boolean entryExists,Long due,long now){
        if(due!=null&&(!entryExists||due<=now||due>253402300799999L))throw new IllegalArgumentException("زمان یادآور باید در آینده باشد.");
    }
}
