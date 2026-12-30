package com.example.silenttimer;
import android.content.Context;
import android.os.SystemClock;
public final class SecurityGate {
    private SecurityGate(){}
    private static final SessionState session=new SessionState();
    private static boolean authenticationInProgress=false;
    public static void unlock(){session.unlock(SystemClock.elapsedRealtime(),300000L);}
    public static void unlock(Context c){int min=NexaStore.securityAutoLockMinutes(c);if(min<=0)min=5;
        session.unlock(SystemClock.elapsedRealtime(),Math.min(30,min)*60000L);}
    public static void lock(){session.lock();}
    public static synchronized boolean beginAuthentication(){if(authenticationInProgress)return false;authenticationInProgress=true;return true;}
    public static synchronized void endAuthentication(){authenticationInProgress=false;}
    public static synchronized boolean isAuthenticationInProgress(){return authenticationInProgress;}
    public static long token(){return session.token(SystemClock.elapsedRealtime());}
    static long expiredToken(){return session.expiredToken(SystemClock.elapsedRealtime());}
    static long invalidation(){return session.invalidation();}
    public static boolean matches(long token){return session.matches(token,SystemClock.elapsedRealtime());}
    public static boolean isUnlocked(){return token()!=0;}
}
