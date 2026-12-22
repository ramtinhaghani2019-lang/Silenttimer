package com.example.silenttimer;

/** Pure time gate for the home dashboard. The live timer is never throttled. */
public final class HomeRefreshGate {
    private HomeRefreshGate() {}
    public static final long OVERVIEW_MS=30_000L;
    public static final long FINANCE_MS=60_000L;

    // Keep scheduled home changes aligned with the next wall-clock minute.
    static long delay(long now,long end,long overview,long finance){
        if(end>now)return Math.min(1000L,end-now);
        return Math.min(60_000L-Math.floorMod(now,60_000L),
            Math.min(remaining(now,overview,OVERVIEW_MS),remaining(now,finance,FINANCE_MS)));
    }
    private static long remaining(long now,long last,long interval){
        return due(now,last,interval)?OVERVIEW_MS:interval-(now-last);
    }

    public static boolean due(long now,long last,long interval) {
        if(interval<=0) throw new IllegalArgumentException("Invalid refresh interval");
        // Force refresh for first render, returning from a feature page and clock rollback.
        return last<=0 || now<last || now-last>=interval;
    }
}
