package com.example.silenttimer;

/** One native prompt per activity; a retired/cancelled callback cannot authorize a new attempt. */
final class BiometricAttemptPolicy {
    private long generation,active;
    static boolean ready(boolean live,boolean visible,boolean resumed,boolean focused,boolean enabled,boolean supported){
        return live&&visible&&resumed&&focused&&enabled&&supported;
    }
    long begin(){
        if(active!=0)return 0;
        generation++;
        if(generation==0)generation++;
        return active=generation;
    }
    boolean isCurrent(long attempt){return attempt!=0&&attempt==active;}
    boolean consume(long attempt){
        if(!isCurrent(attempt))return false;
        active=0;return true;
    }
    boolean cancel(){boolean pending=active!=0;active=0;return pending;}
    boolean pending(){return active!=0;}
}
