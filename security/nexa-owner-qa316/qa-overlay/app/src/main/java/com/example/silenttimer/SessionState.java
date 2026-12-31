package com.example.silenttimer;
/** Process-local fixed deadline; session generation invalidates stale operations. */
final class SessionState {
    private long deadline, generation, expiredGeneration, invalidation;
    private boolean unlocked;
    synchronized void unlock(long now,long duration){generation++;if(generation==0)generation++;deadline=now+duration;unlocked=true;expiredGeneration=0;}
    synchronized void lock(){unlocked=false;deadline=0;expiredGeneration=0;invalidation++;}
    synchronized long token(long now){if(unlocked&&now>=deadline){unlocked=false;deadline=0;expiredGeneration=generation;}return unlocked?generation:0;}
    synchronized long expiredToken(long now){token(now);return expiredGeneration;}
    synchronized long remaining(long expected,long now){return matches(expected,now)?Math.max(0L,deadline-now):0L;}
    synchronized long invalidation(){return invalidation;}
    synchronized boolean matches(long token,long now){return token!=0&&token==token(now);}
}
