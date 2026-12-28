package com.example.silenttimer;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Runs without Android or real weather/location data. */
public final class WeatherHourlyPolicySmokeTest {
    private static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    private static long at(String time){return Instant.parse(time).toEpochMilli();}
    public static void main(String[] args){
        long now=at("2026-12-28T00:02:00Z");
        long midnight=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Tehran")).toLocalDate()
                .atStartOfDay(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli();
        ArrayList<WeatherHourlyPolicy.Hour> hours=new ArrayList<>();
        for(int i=0;i<72;i++)hours.add(new WeatherHourlyPolicy.Hour(midnight+i*3600000L,i<5?61:i==5?85:i==25?96:0,i<6?65:i==25?40:0,i==6?55.0:7.0));
        WeatherHourlyPolicy.Window w=WeatherHourlyPolicy.select(hours,"Asia/Tehran",now,now,now);
        require(w.complete&&w.hourCount==36&&w.alerts.size()==4,"complete 36h, no earlier midnight");
        require(w.alerts.get(0).at==at("2026-12-28T00:30:00Z"),"first valid 04:00 Tehran");
        require(w.alerts.get(1).type.equals("snow"),"showers snow codes 85/86");
        require(w.alerts.get(2).type.equals("wind"),"gust alert");
        require(w.alerts.get(3).type.equals("hail"),"hail alert");
        require(WeatherHourlyPolicy.labelAt(w.alerts.get(3).at,"Asia/Tehran").equals("2026/12/29  01:00  +03:30"),"next-day label");
        List<WeatherHourlyPolicy.Hour> partial=new ArrayList<>(hours);
        partial.set(7,new WeatherHourlyPolicy.Hour(midnight+7*3600000L,0,null,7.0));
        require(!WeatherHourlyPolicy.select(partial,"Asia/Tehran",now,now,now).complete,"missing precipitation is not dry");
        require(!WeatherHourlyPolicy.select(hours,"invalid",now,now,now).complete,"unknown timezone");
        require(!WeatherHourlyPolicy.select(hours,"Asia/Tehran",now,now-3*3600000L,now).complete,"stale observation");
        require(WeatherHourlyPolicy.select(hours,"Asia/Tehran",now,now,now+16*60000L).alerts.isEmpty(),"stale downloaded forecast");
        require(!WeatherHourlyPolicy.select(hours,"Asia/Tehran",now,now,now+16*60000L).complete,"stale is not no hazard");
        require(WeatherHourlyPolicy.absoluteMillis(1798417800L)==1798417800000L,"epoch seconds");
        require(WeatherHourlyPolicy.absoluteMillis(1798417800.5)==0&&WeatherHourlyPolicy.absoluteMillis("1798417800")==0&&WeatherHourlyPolicy.absoluteMillis(1798417800000L)==0,"invalid time rejects");
        String x=WeatherHourlyPolicy.labelAt(at("2026-10-25T00:00:00Z"),"Europe/Berlin");
        String y=WeatherHourlyPolicy.labelAt(at("2026-10-25T01:00:00Z"),"Europe/Berlin");
        require(!x.equals(y)&&x.contains("02:00")&&y.contains("02:00"),"repeated DST label offset");
        require(WeatherLocationPolicy.usable(35.7123,51.4123,1000,2000),"valid coarse fix");
        require(!WeatherLocationPolicy.usable(35,51,1000,121001),"old fix rejected");
        require(!WeatherLocationPolicy.usable(Double.NaN,51,1000,2000),"invalid fix rejected");
        require(WeatherLocationPolicy.approximate(35.7123)==35.71&&WeatherLocationPolicy.approximate(51.4123)==51.41,"two decimal coordinates");
        System.out.println("Weather policy smoke test: chronological, 36h window, stale/partial/DST, approximate location PASS");
    }
}
