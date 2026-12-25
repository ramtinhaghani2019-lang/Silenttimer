package com.example.silenttimer;
public final class FocusHistoryPolicySmokeTest {
    private static int n;
    private static void ok(boolean b){if(!b)throw new AssertionError("case "+(++n));n++;}
    public static void main(String[] args){
        long now=1800000000000L;
        ok(FocusHistoryPolicy.kind("سایلنت","Silent فعال شد")==FocusHistoryPolicy.START);
        ok(FocusHistoryPolicy.kind("سایلنت","Vibrate فعال شد")==FocusHistoryPolicy.START);
        ok(FocusHistoryPolicy.kind("سایلنت","تایمر پایان یافت")==FocusHistoryPolicy.END);
        ok(FocusHistoryPolicy.kind("پروفایل","زمان‌بندی نمونه فعال شد")==FocusHistoryPolicy.PROFILE);
        ok(FocusHistoryPolicy.kind("یادآور","تایمر پایان یافت")==FocusHistoryPolicy.OTHER);
        ok(FocusHistoryPolicy.kind("سایلنت","فعال شد")==FocusHistoryPolicy.OTHER);
        ok(FocusHistoryPolicy.kind(null,null)==FocusHistoryPolicy.OTHER);
        ok(FocusHistoryPolicy.inMonth(now,now));
        ok(FocusHistoryPolicy.inMonth(now-FocusHistoryPolicy.MONTH_MS,now));
        ok(!FocusHistoryPolicy.inMonth(now-FocusHistoryPolicy.MONTH_MS-1,now));
        ok(!FocusHistoryPolicy.inMonth(now+1,now));
        ok(!FocusHistoryPolicy.inMonth(0,now));
        ok(HistoryScopePolicy.inWindow(HistoryScopePolicy.MONTH,now-FocusHistoryPolicy.MONTH_MS,now));
        ok(!HistoryScopePolicy.inWindow(HistoryScopePolicy.MONTH,now-FocusHistoryPolicy.MONTH_MS-1,now));
        FocusHistoryPolicy.Counts c=new FocusHistoryPolicy.Counts();
        c.accept(now,now,"سایلنت","Silent فعال شد");c.accept(now,now,"سایلنت","Vibrate فعال شد");
        c.accept(now,now,"سایلنت","تایمر پایان یافت");c.accept(now,now,"پروفایل","نمونه فعال شد");
        c.accept(now+1,now,"سایلنت","تایمر پایان یافت");c.accept(now,now,"یادآور","تایمر پایان یافت");
        ok(c.starts==2);ok(c.ends==1);ok(c.profiles==1);
        System.out.println("PASS: focus history "+n+" checks");
    }
}
