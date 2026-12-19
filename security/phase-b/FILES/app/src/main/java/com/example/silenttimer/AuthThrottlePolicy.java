package com.example.silenttimer;

/** Device-local attempt reservation. Time is elapsed realtime, never wall clock. */
final class AuthThrottlePolicy {
    static final class State {
        final int count, boot;
        final long last, until, delay;
        State(int count,int boot,long last,long until,long delay){this.count=count;this.boot=boot;this.last=last;this.until=until;this.delay=delay;}
    }
    static State normalize(State s,long now,int boot){
        if(s.count==0)return s;
        if(now<s.last || (boot>=0 && s.boot>=0 && boot!=s.boot)){
            long wait=s.until>s.last?s.delay:0;
            return new State(s.count,boot,now,now+wait,wait);
        }
        return s;
    }
    static long remaining(State s,long now){return Math.max(0,s.until-now);}
    static State reserve(State s,long now,int boot,boolean send){
        int count=Math.min(15,s.count+1);
        long delay=send?60000L:count<5?0:Math.min(300000L,30000L << Math.min(4,count-5));
        return new State(count,boot,now,now+delay,delay);
    }
}
