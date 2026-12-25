package com.example.silenttimer;

/** Read-only interpretation of the existing local event log, not a session or duration estimator. */
final class FocusHistoryPolicy {
    private FocusHistoryPolicy(){}
    static final long MONTH_MS=30L*86_400_000L;
    static final int OTHER=0, START=1, END=2, PROFILE=3;
    static int kind(String type,String text){
        if("سایلنت".equals(type)){
            if("Silent فعال شد".equals(text)||"Vibrate فعال شد".equals(text))return START;
            if("تایمر پایان یافت".equals(text))return END;
        }
        // Profile records indicate the activation action was logged, not confirmed service success.
        if("پروفایل".equals(type)&&text!=null&&text.endsWith(" فعال شد"))return PROFILE;
        return OTHER;
    }
    static boolean inMonth(long time,long now){
        return time>0&&time<=now&&now-time<=MONTH_MS;
    }
    static final class Counts {
        int starts,ends,profiles;
        void accept(long time,long now,String type,String text){
            if(!inMonth(time,now))return;
            switch(kind(type,text)){
                case START:starts++;break;
                case END:ends++;break;
                case PROFILE:profiles++;break;
                default:break;
            }
        }
    }
}
