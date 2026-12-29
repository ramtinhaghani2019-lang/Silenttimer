package com.example.silenttimer;
import java.time.Instant;

public final class WeatherNotificationTextSmokeTest {
    private static long at(String time){return Instant.parse(time).toEpochMilli();}
    private static void equal(String actual,String expected){
        if(!actual.equals(expected))throw new AssertionError(actual+" != "+expected);
    }
    private static String text(int code,String label,long fetched,long observed,long now,boolean available,boolean conflict,int probability){
        return WeatherNotificationText.format("شهر نمونه",code,label,fetched,observed,now,available,conflict,probability);
    }
    public static void main(String[] args){
        long now=at("2026-12-28T00:02:00Z");
        String snow="شهر نمونه • برآورد فعلی مدل: برفی\n";
        String rain="شهر نمونه • برآورد فعلی مدل: بارانی\n";
        String clear="شهر نمونه • برآورد فعلی مدل: صاف\n";
        String unknown="شهر نمونه • برآورد فعلی معتبر در دسترس نیست\n";
        String dailyMissing="بیشترین احتمال ساعتی مجموع بارش امروز: نامشخص";
        String dailyPrefix="بیشترین احتمال ساعتی مجموع بارش امروز: ";
        equal(text(73,"برفی",now,now,now,false,false,0),snow+dailyMissing); // missing is not 0%
        equal(text(73,"برفی",now,now,now,true,false,0),snow+dailyPrefix+"0٪"); // real provider zero
        equal(text(0,"صاف",now,now,now,true,false,70),clear+dailyPrefix+"70٪"); // clear now, daily max 70
        equal(text(61,"بارانی",now,now,now,true,true,15),rain+"احتمال روزانه با داده‌های ساعتی ناسازگار است");
        equal(text(73,"برفی",now,now-3*3600000L,now,true,false,60),unknown+dailyPrefix+"60٪"); // old provider current only
        equal(text(73,"برفی",now-16*60000L,now-16*60000L,now,true,false,60),unknown+dailyMissing); // old fetched
        equal(text(73,"برفی",now,now+60001L,now,true,false,60),unknown+dailyPrefix+"60٪"); // future provider time
        equal(text(99,"رعدوبرق",now,now,now,true,false,-1),"شهر نمونه • برآورد فعلی مدل: رعدوبرق\n"+dailyMissing); // bad daily number
        equal(text(999,"متغیر",now,now,now,true,false,80),unknown+dailyPrefix+"80٪"); // invalid code
        equal(text(-1,"وضعیت فعلی",now,0,now,false,false,0),unknown+dailyMissing); // MET fallback wording no fabricated 0
        equal(text(73,"برفی",now,now,now,false,true,15),snow+dailyMissing); // conflict from a different/unavailable day not implied current
        System.out.println("WeatherNotificationTextSmokeTest PASS: 11 fixed-clock body cases (saved-city preserved, known/fresh current, real zero vs missing, daily-only/conflict, stale/future/unknown/invalid).");
    }
}
