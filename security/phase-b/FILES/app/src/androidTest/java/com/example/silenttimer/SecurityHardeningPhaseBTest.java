package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(AndroidJUnit4.class)
public class SecurityHardeningPhaseBTest {
    private Context base,c;
    private String prefix;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="phase_b_"+java.util.UUID.randomUUID()+"_";
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
    }
    @After public void cleanup(){for(String name:new String[]{"nexa_store","nexa_auth_attempts_v1","silent_timer_prefs","nexa_annual_occasions"})base.deleteSharedPreferences(prefix+name);}
    @Test public void actualPinLockoutAndRecoveryIndependent(){
        assertTrue(NexaStore.setPin(c,"1234"));assertTrue(NexaStore.setRecoveryCode(c,"ABCD-EFGH-IJKL-MNOP"));
        for(int i=0;i<5;i++)assertFalse(NexaStore.verifyPin(c,"0000"));
        assertFalse(NexaStore.verifyPin(c,"1234"));assertTrue(NexaStore.verifyRecoveryCode(c,"ABCD-EFGH-IJKL-MNOP"));
        assertFalse(NexaStore.verifyPin(c,"1234"));
    }
    @Test public void validPinClearsOnlyItsOwnCounter(){
        assertTrue(NexaStore.setPin(c,"1234"));
        for(int i=0;i<4;i++)assertFalse(NexaStore.verifyPin(c,"0000"));
        assertTrue(NexaStore.verifyPin(c,"1234"));
        for(int i=0;i<4;i++)assertFalse(NexaStore.verifyPin(c,"0000"));
        assertTrue(NexaStore.verifyPin(c,"1234"));
    }
    @Test public void recoveryLockout(){
        assertTrue(NexaStore.setRecoveryCode(c,"ABCD-EFGH-IJKL-MNOP"));
        for(int i=0;i<5;i++)assertFalse(NexaStore.verifyRecoveryCode(c,"wrong"));
        assertFalse(NexaStore.verifyRecoveryCode(c,"ABCD-EFGH-IJKL-MNOP"));
    }
    @Test public void persistedCooldownAndReboot(){
        AuthAttemptLimiter.Channel k=AuthAttemptLimiter.Channel.PIN;
        for(int i=0;i<5;i++)assertTrue(AuthAttemptLimiter.reserveAt(c,k,10000,1));
        assertEquals(30000,AuthAttemptLimiter.remainingAt(c,k,10000,1));
        assertFalse(AuthAttemptLimiter.reserveAt(c,k,10001,1));
        assertFalse(AuthAttemptLimiter.reserveAt(c,k,100,2));
        assertEquals(30000,AuthAttemptLimiter.remainingAt(c,k,100,2));
        assertTrue(AuthAttemptLimiter.reserveAt(c,k,30100,2));
        assertEquals(60000,AuthAttemptLimiter.remainingAt(c,k,30100,2));
    }
    @Test public void simultaneousReservationsBounded()throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(8);
        AtomicInteger accepted=new AtomicInteger();CountDownLatch start=new CountDownLatch(1);
        try{
            Future<?>[] futures=new Future<?>[20];
            for(int i=0;i<futures.length;i++)futures[i]=pool.submit(()->{try{start.await();if(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.PIN,15000,3))accepted.incrementAndGet();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            start.countDown();for(Future<?> f:futures)f.get(15,TimeUnit.SECONDS);
            assertEquals(5,accepted.get());
        }finally{pool.shutdownNow();}
    }
    @Test public void emailSendAndVerifyHaveSeparateLimits(){
        assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_SEND,1000,1));
        assertFalse(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_SEND,60999,1));
        assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_SEND,61000,1));
        assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_VERIFY,1000,1));
    }
    @Test public void throttleNotPortable()throws Exception{
        for(int i=0;i<5;i++)assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.PIN,10000,1));
        String raw=NexaStore.exportJson(c);assertFalse(raw.contains("nexa_auth_attempts_v1"));assertFalse(raw.contains("PINcount"));
        assertTrue(NexaStore.importJson(c,raw));assertFalse(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.PIN,10001,1));
    }
    @Test public void sessionDeadlineAndStaleGeneration(){
        SessionState s=new SessionState();assertEquals(0,s.token(100));s.unlock(100,500);
        long first=s.token(100);assertTrue(s.matches(first,599));assertEquals(0,s.token(600));
        s.unlock(601,500);assertFalse(s.matches(first,602));assertTrue(s.matches(s.token(602),602));
        s.lock();assertEquals(0,s.token(603));assertEquals(0,new SessionState().token(603));
    }
    @Test public void secureProviderOriginOnly()throws Exception{
        assertEquals("https://example.invalid/auth/v1/otp",EmailRecoveryClient.endpoint("https://example.invalid/","otp").toString());
        for(String invalid:new String[]{"http://example.invalid","https://user@example.invalid","https://example.invalid/path","https://example.invalid/?x=1","https://example.invalid/#x"}){
            try{EmailRecoveryClient.endpoint(invalid,"verify");fail("Unsafe origin accepted");}catch(IllegalArgumentException expected){}
        }
    }
}
