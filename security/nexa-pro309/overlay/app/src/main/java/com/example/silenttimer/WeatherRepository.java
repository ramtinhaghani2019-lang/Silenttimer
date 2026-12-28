package com.example.silenttimer;

import android.content.Context;
import org.json.*;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;

public final class WeatherRepository {
    private WeatherRepository(){}
    public static final long FRESH_MS=15*60*1000L;
    public static class Hazard { public String type="",time=""; public int probability; public double value; }
    public static class Data {
        public String city="",source="",summary="",timezone="",dailyDate="";
        public double lat,lon,temp,feels,wind,humidity,min,max;
        public int code,precip;
        public long updatedAt,observedAt;
        public boolean dailyAvailable,dailyHourlyConflict;
        // Kept for legacy callers/cache reading; undated legacy rows are never rendered.
        public ArrayList<Hazard> hazards=new ArrayList<>();
        final ArrayList<WeatherHourlyPolicy.Hour> hourly=new ArrayList<>();
    }
    public interface Callback{void done(Data d,String error);}
    /** Only show offline forecasts for the location the user requested. */
    public static boolean matchesCity(Data data,String requested) {
        return data!=null && requested!=null
                && data.city!=null && data.city.trim().equalsIgnoreCase(requested.trim());
    }
    /** Reject forecasts with missing timestamps or from a future clock skew. */
    public static boolean usableCache(Data data,long now) {
        return data!=null && data.updatedAt>0 && data.updatedAt<=now+60000L;
    }
    public static void fetch(Context c,String city,Callback cb){new Thread(()->{Data d=null;String err=null;try{double[] ll=geocode(city);d=openMeteo(city,ll[0],ll[1]);}catch(Exception first){try{double[] ll=geocode(city);d=metNo(city,ll[0],ll[1]);}catch(Exception second){err=second.getMessage();}} if(d!=null)saveIfCurrentCity(c,d);Data out=d;String e=err;new android.os.Handler(android.os.Looper.getMainLooper()).post(()->cb.done(out,e));}).start();}
    private static double[] geocode(String city)throws Exception{String u="https://geocoding-api.open-meteo.com/v1/search?count=1&language=fa&format=json&name="+URLEncoder.encode(city,"UTF-8");JSONObject j=json(u,null);JSONArray a=j.optJSONArray("results");if(a==null||a.length()==0)throw new IOException("شهر یا محله پیدا نشد");JSONObject x=a.getJSONObject(0);return new double[]{x.getDouble("latitude"),x.getDouble("longitude")};}
    /** One-shot location forecast: never saves city, coordinates, or results to preferences. */
    public static void fetchApproximateLocation(double lat,double lon,Callback cb){
        final double a=WeatherLocationPolicy.approximate(lat),b=WeatherLocationPolicy.approximate(lon);
        new Thread(()->{
            Data d=null;String error=null;
            try{d=openMeteo("موقعیت فعلی من",a,b);}
            catch(Exception first){try{d=metNo("موقعیت فعلی من",a,b);}catch(Exception second){error="دریافت پیش‌بینی موقعیت فعلی ناموفق بود";}}
            Data result=d;String failure=error;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->cb.done(result,failure));
        }).start();
    }
    private static Data openMeteo(String city,double lat,double lon)throws Exception{
        String u="https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&hourly=weather_code,precipitation_probability,wind_gusts_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=3&timezone=auto&timeformat=unixtime";
        return parseOpenMeteo(city,lat,lon,json(u,null),System.currentTimeMillis());
    }
    static Data parseOpenMeteo(String city,double lat,double lon,JSONObject j,long now)throws JSONException{
        JSONObject cur=j.getJSONObject("current");
        Data d=new Data();d.city=city;d.lat=lat;d.lon=lon;
        d.temp=cur.optDouble("temperature_2m");d.feels=cur.optDouble("apparent_temperature");
        d.humidity=cur.optDouble("relative_humidity_2m");d.code=cur.optInt("weather_code",-1);d.wind=cur.optDouble("wind_speed_10m");
        d.source="Open-Meteo";d.summary=label(d.code);d.updatedAt=now;
        d.timezone=j.optString("timezone","");d.observedAt=WeatherHourlyPolicy.absoluteMillis(cur.opt("time"));
        java.time.ZoneId zone=WeatherHourlyPolicy.zone(d.timezone);
        JSONObject day=j.optJSONObject("daily");
        if(day!=null&&zone!=null){
            JSONArray times=day.optJSONArray("time"),max=day.optJSONArray("temperature_2m_max"),min=day.optJSONArray("temperature_2m_min"),prob=day.optJSONArray("precipitation_probability_max");
            java.time.LocalDate today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
            if(times!=null)for(int i=0;i<times.length()&&i<4;i++){
                long at=WeatherHourlyPolicy.absoluteMillis(times.opt(i));
                if(at==0||!java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate().equals(today))continue;
                Double lo=numberAt(min,i),hi=numberAt(max,i);
                Integer p=integerAt(prob,i);
                if(lo!=null&&hi!=null&&lo<=hi&&p!=null&&p>=0&&p<=100){
                    d.min=lo;d.max=hi;d.precip=p;d.dailyAvailable=true;d.dailyDate=today.toString();
                }
                break;
            }
        }
        JSONObject h=j.optJSONObject("hourly");
        if(h!=null&&zone!=null&&WeatherHourlyPolicy.currentObservation(d.observedAt,now)){
            JSONArray times=h.optJSONArray("time"),codes=h.optJSONArray("weather_code"),probs=h.optJSONArray("precipitation_probability"),gusts=h.optJSONArray("wind_gusts_10m");
            // Scan all provider slots (up to 3 days), not simply the first 36 from midnight.
            if(times!=null)for(int i=0;i<times.length()&&i<96;i++){
                long at=WeatherHourlyPolicy.absoluteMillis(times.opt(i));
                if(at<=now||at>now+WeatherHourlyPolicy.HORIZON_MS+WeatherHourlyPolicy.CACHE_BUFFER_MS)continue;
                Integer probability=integerAt(probs,i);
                d.hourly.add(new WeatherHourlyPolicy.Hour(at,integerAt(codes,i),probability,numberAt(gusts,i)));
                // Don't silently present internally inconsistent provider values as a reliable daily maximum.
                if(d.dailyAvailable&&probability!=null&&probability>=0&&probability<=100&&probability>d.precip
                        &&java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString().equals(d.dailyDate))
                    d.dailyHourlyConflict=true;
            }
        }
        return d;
    }
    private static Double numberAt(JSONArray array,int i){return array==null?null:finiteNumber(array.opt(i));}
    private static Double finiteNumber(Object raw){
        if(!(raw instanceof Number))return null;
        double v=((Number)raw).doubleValue();return Double.isFinite(v)?v:null;
    }
    private static Integer integer(Object raw){
        Double v=finiteNumber(raw);return v!=null&&v==Math.rint(v)&&v>=Integer.MIN_VALUE&&v<=Integer.MAX_VALUE?v.intValue():null;
    }
    private static Integer integerAt(JSONArray values,int i){return values==null?null:integer(values.opt(i));}
    static WeatherHourlyPolicy.Window futureWindow(Data d,long now){
        if(d==null)return WeatherHourlyPolicy.select(null,null,0,0,now);
        return WeatherHourlyPolicy.select(d.hourly,d.timezone,d.updatedAt,d.observedAt,now);
    }
    static boolean needsDatedRefresh(Data d){
        return d!=null&&"Open-Meteo".equals(d.source)&&(WeatherHourlyPolicy.zone(d.timezone)==null||d.observedAt<=0);
    }
    static boolean dailyForToday(Data d,long now){
        if(d==null||!d.dailyAvailable||!WeatherHourlyPolicy.fresh(d.updatedAt,now))return false;
        java.time.ZoneId zone=WeatherHourlyPolicy.zone(d.timezone);
        return zone!=null&&java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString().equals(d.dailyDate);
    }
    private static Data metNo(String city,double lat,double lon)throws Exception{String u="https://api.met.no/weatherapi/locationforecast/2.0/compact?lat="+lat+"&lon="+lon;JSONObject j=json(u,"Nexa/5.4 weather client");JSONObject ts=j.getJSONObject("properties").getJSONArray("timeseries").getJSONObject(0).getJSONObject("data");JSONObject det=ts.getJSONObject("instant").getJSONObject("details");Data d=new Data();d.city=city;d.lat=lat;d.lon=lon;d.temp=det.optDouble("air_temperature");d.feels=d.temp;d.humidity=det.optDouble("relative_humidity");d.wind=det.optDouble("wind_speed")*3.6;d.source="MET Norway";d.code=-1;d.summary="وضعیت فعلی";d.updatedAt=System.currentTimeMillis();return d;}
    private static JSONObject json(String url,String agent)throws Exception{HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();h.setConnectTimeout(8000);h.setReadTimeout(10000);h.setRequestProperty("Accept","application/json");if(agent!=null)h.setRequestProperty("User-Agent",agent);int code=h.getResponseCode();if(code<200||code>=300)throw new IOException("HTTP "+code);BufferedReader r=new BufferedReader(new InputStreamReader(h.getInputStream(),StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();String s;while((s=r.readLine())!=null&&b.length()<500000)b.append(s);r.close();return new JSONObject(b.toString());}
    public static String label(int c){if(c==0)return "صاف";if(c>=1&&c<=3)return "نیمه‌ابری";if(c==45||c==48)return "مه";if(c>=51&&c<=67)return "بارانی";if((c>=71&&c<=77)||c==85||c==86)return "برفی";if(c>=80&&c<=82)return "رگبار";if(c>=95)return "رعدوبرق";return "متغیر";}
    /** Do not allow a delayed weather response to overwrite a newer city selection. */
    public static boolean shouldSaveResult(String selectedCity,Data result) {
        return matchesCity(result,selectedCity) && !selectedCity.trim().isEmpty();
    }
    public static void saveIfCurrentCity(Context c,Data d) {
        if(c!=null && shouldSaveResult(savedCity(c),d)) save(c,d);
    }
    private static void putFinite(JSONObject j,String key,double value)throws JSONException{
        j.put(key,Double.isFinite(value)?value:JSONObject.NULL);
    }
    private static void putNumber(JSONObject j,String key,Number value)throws JSONException{
        j.put(key,value==null?JSONObject.NULL:value);
    }
    public static void save(Context c,Data d){
        try{
            JSONObject j=new JSONObject();j.put("city",d.city);j.put("source",d.source);j.put("summary",d.summary);
            putFinite(j,"lat",d.lat);putFinite(j,"lon",d.lon);putFinite(j,"temp",d.temp);putFinite(j,"feels",d.feels);putFinite(j,"humidity",d.humidity);putFinite(j,"wind",d.wind);putFinite(j,"min",d.min);putFinite(j,"max",d.max);
            j.put("precip",d.precip);j.put("code",d.code);j.put("updated",d.updatedAt);
            j.put("timezone",d.timezone);j.put("observedAt",d.observedAt);j.put("dailyAvailable",d.dailyAvailable);j.put("dailyDate",d.dailyDate);j.put("dailyHourlyConflict",d.dailyHourlyConflict);
            JSONArray hs=new JSONArray();
            for(WeatherHourlyPolicy.Hour h:d.hourly){
                JSONObject x=new JSONObject();x.put("at",h.at);putNumber(x,"code",h.code);putNumber(x,"probability",h.probability);putNumber(x,"gust",h.gust);hs.put(x);
            }
            j.put("hourlyDated",hs);
            c.getSharedPreferences("nexa_weather",0).edit().putString("last",j.toString()).putString("city",d.city).apply();
        }catch(Exception ignored){}
    }
    public static Data cached(Context c){
        try{
            String s=c.getSharedPreferences("nexa_weather",0).getString("last","");
            if(s.isEmpty())return null;
            JSONObject j=new JSONObject(s);Data d=new Data();d.city=j.optString("city");d.source=j.optString("source");d.summary=j.optString("summary");
            d.lat=j.optDouble("lat");d.lon=j.optDouble("lon");d.temp=j.optDouble("temp");d.feels=j.optDouble("feels");d.humidity=j.optDouble("humidity");d.wind=j.optDouble("wind");d.min=j.optDouble("min");d.max=j.optDouble("max");d.precip=j.optInt("precip");d.code=j.optInt("code",-1);d.updatedAt=j.optLong("updated");
            d.timezone=j.optString("timezone");d.observedAt=j.optLong("observedAt");d.dailyAvailable=j.optBoolean("dailyAvailable");d.dailyDate=j.optString("dailyDate");d.dailyHourlyConflict=j.optBoolean("dailyHourlyConflict");
            JSONArray hs=j.optJSONArray("hourlyDated");
            if(hs!=null)for(int i=0;i<hs.length()&&i<96;i++){
                JSONObject x=hs.optJSONObject(i);
                if(x!=null){
                    // Legacy "hazards" HH:mm-only cache entries are deliberately not inferred.
                    Double stored=finiteNumber(x.opt("at"));
                    long at=stored!=null&&stored==Math.rint(stored)&&stored%1000==0?WeatherHourlyPolicy.absoluteMillis((long)(stored/1000)):0;
                    if(at>0)d.hourly.add(new WeatherHourlyPolicy.Hour(at,integer(x.opt("code")),integer(x.opt("probability")),finiteNumber(x.opt("gust"))));
                }
            }
            return d;
        }catch(Exception e){return null;}
    }
    public static void saveCityOnly(Context c,String city){if(c!=null&&city!=null&&!city.trim().isEmpty())c.getSharedPreferences("nexa_weather",0).edit().putString("city",city.trim()).apply();}
    public static String savedCity(Context c){return c.getSharedPreferences("nexa_weather",0).getString("city","");}
    public static ArrayList<String> savedPlaces(Context c){ArrayList<String> out=new ArrayList<>();String raw=c.getSharedPreferences("nexa_weather",0).getString("places","");for(String s:raw.split("\\|"))if(!s.trim().isEmpty())out.add(s.trim());return out;}
    public static void addPlace(Context c,String place){place=place==null?"":place.trim();if(place.isEmpty())return;ArrayList<String> a=savedPlaces(c);if(!a.contains(place))a.add(place);StringBuilder b=new StringBuilder();for(String s:a){if(b.length()>0)b.append('|');b.append(s);}c.getSharedPreferences("nexa_weather",0).edit().putString("places",b.toString()).apply();}
    public static void removePlace(Context c,String place){ArrayList<String>a=savedPlaces(c);a.remove(place);StringBuilder b=new StringBuilder();for(String s:a){if(b.length()>0)b.append('|');b.append(s);}c.getSharedPreferences("nexa_weather",0).edit().putString("places",b.toString()).apply();}
}
