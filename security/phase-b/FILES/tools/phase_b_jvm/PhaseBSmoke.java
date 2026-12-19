package com.example.silenttimer;
public class PhaseBSmoke {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        AuthThrottlePolicy.State s=new AuthThrottlePolicy.State(0,-1,0,0,0);
        for(int i=0;i<5;i++){check(AuthThrottlePolicy.remaining(s,100)==0,"attempt "+(i+1));s=AuthThrottlePolicy.reserve(s,100,1,false);}
        check(AuthThrottlePolicy.remaining(s,100)==30000,"fifth cooldown");
        s=AuthThrottlePolicy.normalize(s,10,2);check(AuthThrottlePolicy.remaining(s,10)==30000,"reboot bounded rebase");
        s=AuthThrottlePolicy.reserve(s,30010,2,false);check(AuthThrottlePolicy.remaining(s,30010)==60000,"progressive cooldown");
        for(int i=0;i<20;i++)s=AuthThrottlePolicy.reserve(s,s.until,2,false);
        check(s.delay==300000,"delay ceiling");
        SessionState state=new SessionState();check(state.token(10)==0,"cold locked");state.unlock(10,100);
        long token=state.token(10);check(state.matches(token,109),"valid session");check(!state.matches(token,110),"deadline exact");
        state.unlock(110,100);check(!state.matches(token,111),"stale generation");state.lock();check(state.token(111)==0,"manual lock");
    }
}
