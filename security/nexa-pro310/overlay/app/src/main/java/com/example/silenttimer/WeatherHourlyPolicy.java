package com.example.silenttimer;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/** Dated hourly forecast only. Absolute instants are independent of device time zone. */
final class WeatherHourlyPolicy {
    static final long HOUR_MS=3600000L;
    static final long HORIZON_MS=36*HOUR_MS;
    static final long CACHE_BUFFER_MS=HOUR_MS;
    static final long OBSERVATION_TOLERANCE_MS=2*HOUR_MS;
    private WeatherHourlyPolicy(){}
    static final class Hour {
        final long at;
        final Integer code,probability;
        final Double gust;
        Hour(long at,Integer code,Integer probability,Double gust){
            this.at=at;this.code=code;this.probability=probability;this.gust=gust;
        }
        boolean complete(){return knownCode(code)&&probability!=null&&probability>=0&&probability<=100&&gust!=null&&Double.isFinite(gust)&&gust>=0;}
    }
    static final class Alert {
        final long at; final String type; final int probability; final double value;
        Alert(long at,String type,int probability,double value){this.at=at;this.type=type;this.probability=probability;this.value=value;}
    }
    static final class Window {
        final List<Alert> alerts;
        final boolean complete;
        final int hourCount;
        Window(List<Alert> alerts,boolean complete,int hourCount){this.alerts=Collections.unmodifiableList(alerts);this.complete=complete;this.hourCount=hourCount;}
    }
    static ZoneId zone(String zone){
        if(zone==null||zone.trim().isEmpty())return null;
        try{return ZoneId.of(zone);}catch(RuntimeException invalid){return null;}
    }
    /** Open-Meteo timeformat=unixtime is seconds since epoch UTC, not local wall time. */
    static long absoluteMillis(Object raw){
        if(!(raw instanceof Number))return 0;
        double value=((Number)raw).doubleValue();
        // Reject non-integral values and millis in place of seconds, including overflow.
        if(!Double.isFinite(value)||value!=Math.rint(value)||value<946684800L||value>4102444800L)return 0;
        return ((long)value)*1000L;
    }
    static boolean currentObservation(long observedAt,long now){
        return observedAt>0&&observedAt<=now+60000L&&now-observedAt<=OBSERVATION_TOLERANCE_MS;
    }
    static boolean knownCode(Integer code){
        if(code==null)return false;
        int c=code;
        return c==0||c==1||c==2||c==3||c==45||c==48
            ||c==51||c==53||c==55||c==56||c==57||c==61||c==63||c==65||c==66||c==67
            ||c==71||c==73||c==75||c==77||c==80||c==81||c==82||c==85||c==86||c==95||c==96||c==99;
    }
    static String precipitationType(Integer code){
        if(!knownCode(code))return null;
        int c=code;
        if(c==96||c==99)return "hail";
        if((c>=71&&c<=77)||c==85||c==86)return "snow";
        if((c>=51&&c<=67)||(c>=80&&c<=82)||c==95)return "rain";
        return null;
    }
    static boolean fresh(long fetchedAt,long now){
        return fetchedAt>0&&fetchedAt<=now+60000L&&now-fetchedAt<=15*60*1000L;
    }
    static Window select(List<Hour> hours,String timezone,long fetchedAt,long observedAt,long now){
        ArrayList<Alert> alerts=new ArrayList<>();
        if(zone(timezone)==null||!fresh(fetchedAt,now)||!currentObservation(observedAt,fetchedAt)||hours==null)
            return new Window(alerts,false,0);
        TreeMap<Long,Hour> rows=new TreeMap<>();
        boolean duplicate=false;
        for(Hour h:hours){
            if(h==null||h.at<=now||h.at>now+HORIZON_MS)continue;
            if(rows.containsKey(h.at)){duplicate=true;rows.put(h.at,new Hour(h.at,null,null,null));}
            else rows.put(h.at,h);
        }
        boolean complete=!duplicate&&!rows.isEmpty();
        long previous=0;
        int validCount=0;
        for(Hour h:rows.values()){
            if(!h.complete())complete=false;
            else validCount++;
            if(previous==0){if(h.at-now>HOUR_MS)complete=false;}
            else if(h.at-previous!=HOUR_MS)complete=false;
            previous=h.at;
            String type=precipitationType(h.code);
            if(type!=null&&h.probability!=null&&h.probability>=20&&h.probability<=100)
                alerts.add(new Alert(h.at,type,h.probability,0));
            if(h.gust!=null&&Double.isFinite(h.gust)&&h.gust>=50)
                alerts.add(new Alert(h.at,"wind",0,h.gust));
        }
        if(previous==0||now+HORIZON_MS-previous>=HOUR_MS)complete=false;
        return new Window(alerts,complete,validCount);
    }
    /** The provider's precipitation and gust records end at the indicated UTC instant. */
    static String intervalLabelAt(long end,String timezone){
        if(end<=HOUR_MS||zone(timezone)==null)return "";
        return labelAt(end-HOUR_MS,timezone)+" →\n"+labelAt(end,timezone);
    }
    static boolean intervalInProgress(long end,long now){
        return end>HOUR_MS&&end-HOUR_MS<=now&&now<end;
    }
    /** The percent is total-precipitation probability for the full hour, not a type-specific probability. */
    static String precipitationProbabilityLabel(int probability){
        return "احتمال هر نوع بارش در کل بازه: "+probability+"٪";
    }
    static String labelAt(long at,String timezone){
        ZoneId zone=zone(timezone);
        if(at<=0||zone==null)return "";
        // Include date and offset, so midnight/repeated DST hours are not ambiguous.
        return DateTimeFormatter.ofPattern("yyyy/MM/dd  HH:mm  XXX",Locale.ROOT).withZone(zone).format(Instant.ofEpochMilli(at));
    }
}
