package com.example.silenttimer;
/** No I/O, network, location request, or storage mutation. */
final class HomeWeatherPreview {
    private HomeWeatherPreview(){}
    static String text(String selected,String cachedCity,String label,int code,double temp,long fetched,long observed,long now){
        String city=selected==null?"":selected.trim();
        if(city.isEmpty())return "انتخاب شهر و مشاهده پیش‌بینی";
        if(cachedCity==null||!city.equalsIgnoreCase(cachedCity.trim())||!WeatherHourlyPolicy.fresh(fetched,now)||
            !WeatherHourlyPolicy.currentObservation(observed,now)||!WeatherHourlyPolicy.knownCode(code)||!Double.isFinite(temp)||label==null||label.trim().isEmpty())
            return city+" • پیش‌بینی را باز کنید";
        String degrees=String.format(java.util.Locale.US,"%.1f",temp);
        return city+" • "+label+" • "+degrees+"°C\nذخیرهٔ اخیر؛ برای جزئیات باز کنید";
    }
}
