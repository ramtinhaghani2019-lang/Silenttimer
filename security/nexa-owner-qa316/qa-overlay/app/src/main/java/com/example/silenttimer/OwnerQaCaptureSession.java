package com.example.silenttimer;

/** Process-memory consent only. No preference, authentication or deadline mutation. */
final class OwnerQaCaptureSession {
    private static final long CAP_MS=10*60*1000L;
    private long token,until;
    boolean begin(long now,long current,long authRemaining){
        stop();
        if(current==0||authRemaining<=0)return false;
        token=current;until=now+Math.min(CAP_MS,authRemaining);
        return true;
    }
    boolean active(long now,long current,boolean eligible){
        if(!eligible||token==0||token!=current||now>=until){stop();return false;}
        return true;
    }
    long remaining(long now){return token==0?0:Math.max(0,until-now);}
    void stop(){token=0;until=0;}
}
