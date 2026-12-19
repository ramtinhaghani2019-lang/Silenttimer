package com.example.silenttimer;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

/** Shared by every credential path; preference file is excluded from portable Nexa backups. */
final class AuthAttemptLimiter {
    enum Channel { PIN, RECOVERY, EMAIL_VERIFY, EMAIL_SEND }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("nexa_auth_attempts_v1",Context.MODE_PRIVATE);}
    private static int boot(Context c){
        try{return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
        catch(Exception e){return -1;}
    }
    private static AuthThrottlePolicy.State read(SharedPreferences p,String k){
        return new AuthThrottlePolicy.State(p.getInt(k+"count",0),p.getInt(k+"boot",-1),p.getLong(k+"last",0),
                p.getLong(k+"until",0),p.getLong(k+"delay",0));
    }
    private static boolean write(SharedPreferences p,String k,AuthThrottlePolicy.State s){
        return p.edit().putInt(k+"count",s.count).putInt(k+"boot",s.boot).putLong(k+"last",s.last)
                .putLong(k+"until",s.until).putLong(k+"delay",s.delay).commit();
    }
    static boolean reserve(Context c,Channel channel){return reserveAt(c,channel,SystemClock.elapsedRealtime(),boot(c));}
    static synchronized boolean reserveAt(Context c,Channel channel,long now,int boot){
        try{
            SharedPreferences p=prefs(c);String k=channel.name();AuthThrottlePolicy.State original=read(p,k);
            AuthThrottlePolicy.State s=AuthThrottlePolicy.normalize(original,now,boot);
            if(AuthThrottlePolicy.remaining(s,now)>0){if(s!=original)write(p,k,s);return false;}
            return write(p,k,AuthThrottlePolicy.reserve(s,now,boot,channel==Channel.EMAIL_SEND));
        }catch(Exception e){return false;}
    }
    static synchronized long remainingAt(Context c,Channel channel,long now,int boot){
        try{
            SharedPreferences p=prefs(c);String k=channel.name();AuthThrottlePolicy.State original=read(p,k);
            AuthThrottlePolicy.State s=AuthThrottlePolicy.normalize(original,now,boot);
            if(s!=original&&!write(p,k,s))return 300000L;
            return AuthThrottlePolicy.remaining(s,now);
        }catch(Exception e){return 300000L;}
    }
    static synchronized boolean clear(Context c,Channel channel){
        try{return write(prefs(c),channel.name(),new AuthThrottlePolicy.State(0,-1,0,0,0));}
        catch(Exception e){return false;}
    }
    static String message(Context c,Channel channel,String fallback){
        long ms=remainingAt(c,channel,SystemClock.elapsedRealtime(),boot(c));
        return ms>0?"تلاش‌های زیاد؛ "+((ms+999)/1000)+" ثانیه دیگر دوباره تلاش کنید.":fallback;
    }
}
