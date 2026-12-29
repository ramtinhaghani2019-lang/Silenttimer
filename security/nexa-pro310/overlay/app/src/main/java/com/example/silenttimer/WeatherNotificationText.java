package com.example.silenttimer;

/** Notification body only; trigger, dedupe, request source and alert delivery remain unchanged. */
final class WeatherNotificationText {
    private WeatherNotificationText(){}
    static String format(String savedCity,int code,String modelLabel,long fetchedAt,long observedAt,long now,
            boolean dailyForToday,boolean dailyHourlyConflict,int dailyProbability){
        boolean fresh=WeatherHourlyPolicy.fresh(fetchedAt,now);
        boolean currentValid=fresh&&WeatherHourlyPolicy.knownCode(code)
                &&WeatherHourlyPolicy.currentObservation(observedAt,now)
                &&modelLabel!=null&&!modelLabel.trim().isEmpty();
        String current=currentValid?"برآورد فعلی مدل: "+modelLabel:"برآورد فعلی معتبر در دسترس نیست";
        String daily;
        if(!fresh||!dailyForToday||dailyProbability<0||dailyProbability>100)
            daily="بیشترین احتمال ساعتی مجموع بارش امروز: نامشخص";
        else if(dailyHourlyConflict)
            daily="احتمال روزانه با داده‌های ساعتی ناسازگار است";
        else
            daily="بیشترین احتمال ساعتی مجموع بارش امروز: "+dailyProbability+"٪";
        // Preserve the existing saved-city display, no new location or coordinates.
        return savedCity+" • "+current+"\n"+daily;
    }
}
