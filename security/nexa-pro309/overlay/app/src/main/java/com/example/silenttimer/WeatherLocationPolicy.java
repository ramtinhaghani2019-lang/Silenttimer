package com.example.silenttimer;

/** A single voluntary coarse-location request; no storage or settings changes. */
final class WeatherLocationPolicy {
    private WeatherLocationPolicy(){}
    static final long MAX_LAST_KNOWN_AGE_MS=2*60*1000L;
    static boolean usable(double lat,double lon,long fixElapsedMs,long nowElapsedMs){
        return Double.isFinite(lat)&&Double.isFinite(lon)&&lat>=-90&&lat<=90&&lon>=-180&&lon<=180
                &&fixElapsedMs>0&&fixElapsedMs<=nowElapsedMs&&nowElapsedMs-fixElapsedMs<=MAX_LAST_KNOWN_AGE_MS;
    }
    /** Weather grid does not need precise coordinates. Never transmit more than 2 decimals. */
    static double approximate(double coordinate){return Math.round(coordinate*100.0)/100.0;}
}
