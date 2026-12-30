package com.example.silenttimer;

/** Local-only prototype: retain exact historical instant if displayed fields are unchanged. */
final class FinancialDateMinutePolicy {
    private final long original;
    private final int year, month, day, hour, minute;
    FinancialDateMinutePolicy(long original, int year, int month, int day, int hour, int minute) {
        this.original=original;this.year=year;this.month=month;this.day=day;this.hour=hour;this.minute=minute;
    }
    long resolve(int y,int m,int d,int h,int min) {
        return y==year && m==month && d==day && h==hour && min==minute
            ? original : PersianDateUtil.toMillis(y,m,d,h,min);
    }
}
