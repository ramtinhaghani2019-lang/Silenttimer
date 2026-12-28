package com.example.silenttimer;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import java.time.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import static org.junit.Assert.*;

/** Synthetic dated provider fixtures and actual weather-page cancellation/denial; no external location request. */
public class NexaWeatherTimeLocationTest {
    private static long at(String time){return Instant.parse(time).toEpochMilli();}
    private static JSONObject fixture(long now,boolean missing)throws Exception{
        ZoneId zone=ZoneId.of("Asia/Tehran");
        ZonedDateTime midnight=Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone);
        JSONObject j=new JSONObject().put("timezone","Asia/Tehran");
        j.put("current",new JSONObject().put("time",now/1000).put("temperature_2m",-1.4)
            .put("apparent_temperature",-4.6).put("relative_humidity_2m",80).put("weather_code",0).put("wind_speed_10m",3.1));
        JSONArray day=new JSONArray().put(midnight.toEpochSecond());
        j.put("daily",new JSONObject().put("time",day).put("temperature_2m_min",new JSONArray().put(-2.1))
            .put("temperature_2m_max",new JSONArray().put(7.7)).put("precipitation_probability_max",new JSONArray().put(15)));
        JSONArray times=new JSONArray(),codes=new JSONArray(),prob=new JSONArray(),wind=new JSONArray();
        for(int i=0;i<72;i++){
            times.put(midnight.toEpochSecond()+i*3600);
            codes.put(i<5?61:i==5?85:i==25?96:0);
            if(missing&&i==7)prob.put(JSONObject.NULL);else prob.put(i<6?65:i==25?40:0);
            wind.put(i==6?55:7);
        }
        j.put("hourly",new JSONObject().put("time",times).put("weather_code",codes).put("precipitation_probability",prob).put("wind_gusts_10m",wind));
        return j;
    }
    @Test public void actualProviderParserSelectsOnlyFutureHoursAcrossMidnight()throws Exception{
        long now=at("2026-12-28T00:02:00Z"); // Tehran 03:32.
        WeatherRepository.Data d=WeatherRepository.parseOpenMeteo("تهران",35.7,51.4,fixture(now,false),now);
        WeatherHourlyPolicy.Window w=WeatherRepository.futureWindow(d,now);
        assertTrue(w.complete);assertEquals(36,w.hourCount);
        assertEquals(4,w.alerts.size());
        assertEquals(at("2026-12-28T00:30:00Z"),w.alerts.get(0).at);
        assertEquals("rain",w.alerts.get(0).type);
        assertEquals("snow",w.alerts.get(1).type);
        assertEquals("wind",w.alerts.get(2).type);
        assertEquals("hail",w.alerts.get(3).type);
        assertTrue(WeatherHourlyPolicy.labelAt(w.alerts.get(3).at,d.timezone).startsWith("2026/12/29  01:00"));
        assertTrue(WeatherRepository.dailyForToday(d,now));assertEquals(15,d.precip);assertTrue(d.dailyHourlyConflict);
        assertEquals("2026-12-28",d.dailyDate);
        // Current hour still in past: 03:00 never shown. 04:00 disappears even while the cache is fresh.
        long closeToFour=at("2026-12-28T00:25:00Z");
        WeatherRepository.Data near=WeatherRepository.parseOpenMeteo("تهران",35.7,51.4,fixture(closeToFour,false),closeToFour);
        WeatherHourlyPolicy.Window after=WeatherRepository.futureWindow(near,closeToFour+6*60*1000L);
        assertEquals(3,after.alerts.size());assertEquals("snow",after.alerts.get(0).type);assertTrue(after.complete);
        WeatherHourlyPolicy.Window expired=WeatherRepository.futureWindow(d,now+31*60*1000L);
        assertTrue(expired.alerts.isEmpty());assertFalse(expired.complete);
    }
    @Test public void malformedAndUnknownOrOldProviderDataNeverProveNoHazards()throws Exception{
        long now=at("2026-12-28T00:02:00Z");
        WeatherRepository.Data partial=WeatherRepository.parseOpenMeteo("تهران",35,51,fixture(now,true),now);
        assertFalse(WeatherRepository.futureWindow(partial,now).complete);
        assertEquals(35,WeatherRepository.futureWindow(partial,now).hourCount);
        JSONObject badZone=fixture(now,false).put("timezone","bad/zone");
        assertFalse(WeatherRepository.futureWindow(WeatherRepository.parseOpenMeteo("x",0,0,badZone,now),now).complete);
        JSONObject stale=fixture(now,false);
        stale.getJSONObject("current").put("time",now/1000-5*3600);
        WeatherHourlyPolicy.Window old=WeatherRepository.futureWindow(WeatherRepository.parseOpenMeteo("x",0,0,stale,now),now);
        assertFalse(old.complete);assertTrue(old.alerts.isEmpty());
        assertEquals(0,WeatherHourlyPolicy.absoluteMillis("1798417800"));
        assertEquals(0,WeatherHourlyPolicy.absoluteMillis(1798417800000L));
        assertEquals(0,WeatherHourlyPolicy.absoluteMillis(1798417800.5));
    }
    @Test public void dstRepeatedHourHasDistinctOffsetAndDuplicateSlotFailsClosed(){
        long a=at("2026-10-25T00:00:00Z"),b=at("2026-10-25T01:00:00Z");
        String x=WeatherHourlyPolicy.labelAt(a,"Europe/Berlin"),y=WeatherHourlyPolicy.labelAt(b,"Europe/Berlin");
        assertTrue(x.contains("02:00"));assertTrue(y.contains("02:00"));assertNotEquals(x,y);
        long now=a-1000;
        ArrayList<WeatherHourlyPolicy.Hour> hours=new ArrayList<>(Arrays.asList(
            new WeatherHourlyPolicy.Hour(a,61,80,7.0),new WeatherHourlyPolicy.Hour(a,0,0,7.0)));
        WeatherHourlyPolicy.Window w=WeatherHourlyPolicy.select(hours,"Europe/Berlin",now,now,now);
        assertFalse(w.complete);assertTrue(w.alerts.isEmpty());
    }
    @Test public void oldUndatedCacheAndDatedCacheRoundTripDoNotChangeSavedPlaces()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        SharedPreferences p=c.getSharedPreferences("nexa_weather",0);
        Map<String,?> previous=p.getAll();
        try{
            long now=at("2026-12-28T00:02:00Z");
            p.edit().putString("places","تهران|قم").putString("city","تهران")
              .putString("last",new JSONObject().put("city","تهران").put("source","Open-Meteo").put("updated",now)
                .put("hazards",new JSONArray().put(new JSONObject().put("time","05:00").put("type","rain").put("probability",70))).toString()).commit();
            WeatherRepository.Data legacy=WeatherRepository.cached(c);
            assertNotNull(legacy);assertTrue(WeatherRepository.needsDatedRefresh(legacy));assertFalse(WeatherRepository.futureWindow(legacy,now).complete);assertTrue(WeatherRepository.futureWindow(legacy,now).alerts.isEmpty());
            WeatherRepository.Data parsed=WeatherRepository.parseOpenMeteo("تهران",35,51,fixture(now,false),now);
            WeatherRepository.save(c,parsed);
            WeatherRepository.Data read=WeatherRepository.cached(c);
            assertTrue(WeatherRepository.futureWindow(read,now).complete);assertTrue(read.dailyHourlyConflict);assertFalse(WeatherRepository.needsDatedRefresh(read));
            assertEquals(4,WeatherRepository.futureWindow(read,now).alerts.size());
            assertEquals(Arrays.asList("تهران","قم"),WeatherRepository.savedPlaces(c));
            assertEquals("تهران",WeatherRepository.savedCity(c));
        }finally{
            SharedPreferences.Editor e=p.edit().clear();
            for(Map.Entry<String,?> entry:previous.entrySet())if(entry.getValue() instanceof String)e.putString(entry.getKey(),(String)entry.getValue());
            e.commit();
        }
    }
    @Test public void currentLocationPolicyRejectsInvalidOrOldFixes(){
        assertFalse(WeatherLocationPolicy.usable(Double.NaN,51,1000,2000));
        assertFalse(WeatherLocationPolicy.usable(91,51,1000,2000));
        assertFalse(WeatherLocationPolicy.usable(35,181,1000,2000));
        assertFalse(WeatherLocationPolicy.usable(35,51,1000,121001));
        assertFalse(WeatherLocationPolicy.usable(35,51,3000,2000));
        assertTrue(WeatherLocationPolicy.usable(35.7123,51.4123,1000,2000));
        assertEquals(35.71,WeatherLocationPolicy.approximate(35.7123),0.00001);
        assertEquals(51.41,WeatherLocationPolicy.approximate(51.4123),0.00001);
    }
    @Test public void actualPageHasExplicitOptionalButtonAndManualCityUnchanged()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        String[] permissions=c.getPackageManager().getPackageInfo(c.getPackageName(),PackageManager.GET_PERMISSIONS).requestedPermissions;
        assertTrue(Arrays.asList(permissions).contains(Manifest.permission.ACCESS_COARSE_LOCATION));
        assertFalse(Arrays.asList(permissions).contains(Manifest.permission.ACCESS_FINE_LOCATION));
        assertFalse(Arrays.asList(permissions).contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION));
        // Empty manual city prevents real network calls on opening. No OS permission is granted/requested here.
        SharedPreferences p=c.getSharedPreferences("nexa_weather",0);
        String old=p.getString("city",null);boolean oldAlerts=WeatherAlertReceiver.isEnabled(c);p.edit().remove("city").commit();
        android.app.Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Activity a=null;
        try{
            a=inst.startActivitySync(new Intent(c,WeatherActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            final WeatherActivity weather=(WeatherActivity)a;
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                Button b=((ViewGroup)weather.findViewById(android.R.id.content)).findViewWithTag("nexa_weather_current_location");
                assertNotNull(b);assertEquals("موقعیت فعلی من",b.getText().toString());assertTrue(b.isEnabled());
                assertEquals("",weather.city.getText().toString());
                weather.city.setText("تهران");
                weather.cancelLocationRequest();
                weather.handleLocationPermissionResult(false); // Same callback branch as denied OS prompt, no OS mutation.
                assertTrue(weather.status.getText().toString().contains("دسترسی موقعیت داده نشد"));
                assertEquals("تهران",weather.city.getText().toString());
                assertEquals("",WeatherRepository.savedCity(c));
                assertEquals(oldAlerts,WeatherAlertReceiver.isEnabled(c));
                assertTrue(b.isEnabled());
            });
        }finally{
            if(a!=null){final Activity f=a;inst.runOnMainSync(f::finish);}
            SharedPreferences.Editor e=p.edit();if(old==null)e.remove("city");else e.putString("city",old);e.commit();
        }
    }
}
