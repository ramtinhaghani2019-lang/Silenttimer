package com.example.silenttimer;
/** Process-local fixed deadline; session generation invalidates stale operations. */
final class SessionState {
    private long deadline, generation;
    private boolean unlocked;
    synchronized void unlock(long now,long duration){generation++;if(generation==0)generation++;deadline=now+duration;unlocked=true;}
    synchronized void lock(){unlocked=false;deadline=0;}
    synchronized long token(long now){if(unlocked&&now>=deadline)lock();return unlocked?generation:0;}
    synchronized boolean matches(long token,long now){return token!=0&&token==token(now);}
}
