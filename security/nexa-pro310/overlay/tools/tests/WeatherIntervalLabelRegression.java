package com.example.silenttimer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
final class WeatherIntervalLabelRegression {
 static long at(String time){return Instant.parse(time).toEpochMilli();}
 static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
 static void equal(String a,String b){require(a.equals(b),a+" != "+b);}
 static void checkInterval(long end,String zone,String expected){equal(WeatherHourlyPolicy.intervalLabelAt(end,zone),expected);}
 public static void main(String[] args){
  String tehran="Asia/Tehran";
  long now=at("2026-12-28T00:02:00Z"), end=at("2026-12-28T00:30:00Z"), next=end+3600000L;
  ArrayList<WeatherHourlyPolicy.Hour> hourly=new ArrayList<>();
  hourly.add(new WeatherHourlyPolicy.Hour(end-3600000L,61,95,80.0)); // already expired
  hourly.add(new WeatherHourlyPolicy.Hour(end,61,60,55.0)); // partially elapsed
  hourly.add(new WeatherHourlyPolicy.Hour(next,73,70,7.0)); // entirely future
  hourly.add(new WeatherHourlyPolicy.Hour(end+2*3600000L,96,65,7.0)); // hail code
  WeatherHourlyPolicy.Window w=WeatherHourlyPolicy.select(hourly,tehran,now,now,now);
  require(w.alerts.size()==4,"unchanged rain+wind+snow+hail selection");
  require(w.alerts.get(0).at==end&&w.alerts.get(0).probability==60&&"rain".equals(w.alerts.get(0).type),"rain and total probability preserved");
  require(w.alerts.get(1).at==end&&w.alerts.get(1).value==55.0&&"wind".equals(w.alerts.get(1).type),"gust max preserved");
  require("snow".equals(w.alerts.get(2).type)&&w.alerts.get(2).probability==70,"snow forecast category, total probability unchanged");
  require("hail".equals(w.alerts.get(3).type)&&w.alerts.get(3).probability==65,"hail forecast category unchanged");
  checkInterval(end,tehran,"2026/12/28  03:00  +03:30 →\n2026/12/28  04:00  +03:30");
  require(WeatherHourlyPolicy.intervalInProgress(end,now),"03:32 part elapsed");
  require(!WeatherHourlyPolicy.intervalInProgress(next,now),"05:00 not yet started");
  require(!WeatherHourlyPolicy.intervalInProgress(end,end),"exact end expired");
  require(WeatherHourlyPolicy.intervalInProgress(next,end),"exact start active");
  WeatherHourlyPolicy.Window exactBoundary=WeatherHourlyPolicy.select(hourly,tehran,end,end,end);
  require(exactBoundary.alerts.size()==2&&exactBoundary.alerts.get(0).at==next,"strict future end excludes exact boundary");
  WeatherHourlyPolicy.Window stale=WeatherHourlyPolicy.select(hourly,tehran,now,now,now+16*60000L);
  require(stale.alerts.isEmpty()&&!stale.complete,"stale forecast does not claim dry");
  require(!w.complete,"partial horizon remains incomplete");
  long horizon=now+36*3600000L;
  ArrayList<WeatherHourlyPolicy.Hour> h=new ArrayList<>();
  h.add(new WeatherHourlyPolicy.Hour(horizon,61,80,7.0));h.add(new WeatherHourlyPolicy.Hour(horizon+1,61,81,7.0));
  WeatherHourlyPolicy.Window bound=WeatherHourlyPolicy.select(h,tehran,now,now,now);
  require(bound.alerts.size()==1&&bound.alerts.get(0).at==horizon,"36h end inclusive, beyond filtered");
  checkInterval(at("2026-12-28T20:30:00Z"),tehran,"2026/12/28  23:00  +03:30 →\n2026/12/29  00:00  +03:30");
  checkInterval(at("2026-10-25T01:00:00Z"),"Europe/Berlin","2026/10/25  02:00  +02:00 →\n2026/10/25  02:00  +01:00");
  checkInterval(at("2026-03-29T01:00:00Z"),"Europe/Berlin","2026/03/29  01:00  +01:00 →\n2026/03/29  03:00  +02:00");
  equal(WeatherHourlyPolicy.intervalLabelAt(end,"invalid/zone"),"");
  equal(WeatherHourlyPolicy.precipitationProbabilityLabel(70),"احتمال هر نوع بارش در کل بازه: 70٪");
  System.out.println("Weather interval regression PASS: fixed Tehran, selection, partial, exact boundary, stale, horizon, midnight, DST fall/spring, general full-hour probability");
 }
}
