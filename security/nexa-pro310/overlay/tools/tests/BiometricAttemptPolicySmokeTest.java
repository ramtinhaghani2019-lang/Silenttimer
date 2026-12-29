package com.example.silenttimer;

/** Pure lifecycle/callback-generation diagnostic, no biometric, credential, or Android device access. */
public final class BiometricAttemptPolicySmokeTest {
    private static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    private static boolean ready(boolean live,boolean visible,boolean resumed,boolean focused,boolean enabled,boolean supported){
        return BiometricAttemptPolicy.ready(live,visible,resumed,focused,enabled,supported);
    }
    public static void main(String[] args){
        require(ready(true,true,true,true,true,true),"foreground focused eligible");
        require(!ready(false,true,true,true,true,true),"retired owner");
        require(!ready(true,false,true,true,true,true),"stopped");
        require(!ready(true,true,false,true,true,true),"paused");
        require(!ready(true,true,true,false,true,true),"unfocused");
        require(!ready(true,true,true,true,false,true),"disabled biometric untouched");
        require(!ready(true,true,true,true,true,false),"unsupported API");
        BiometricAttemptPolicy p=new BiometricAttemptPolicy();
        long first=p.begin();require(first!=0&&p.pending()&&p.isCurrent(first),"first prompt");
        require(p.begin()==0,"double tap cannot replace an active prompt");
        require(!p.consume(first+1)&&p.pending(),"wrong callback can't reset active prompt");
        require(p.cancel()&&!p.pending(),"stop/cancel retires generation");
        long second=p.begin();require(second!=0&&second!=first,"fresh return has new generation");
        require(!p.consume(first)&&p.isCurrent(second),"delayed error or success from first can't affect second");
        require(p.consume(second)&&!p.pending(),"real current success accepted once");
        require(!p.consume(second),"duplicate success rejected");
        require(!p.cancel(),"terminal cleanup idempotent");
        long third=p.begin();require(third!=0&&third!=second,"manual retry obtains new generation");
        require(!p.consume(second)&&p.pending(),"old prompt cannot cancel retry");
        require(p.cancel(),"background transition retires retry");
        require(!p.consume(third),"late success after background rejected");
        // The outstanding real framework request is saved/restored with the caller.
        AppUnlockRequestPolicy parent=new AppUnlockRequestPolicy();
        require(parent.begin()&&!parent.begin(),"one caller request");
        AppUnlockRequestPolicy recreated=new AppUnlockRequestPolicy();
        recreated.restore(parent.pending());
        require(recreated.pending()&&!recreated.begin(),"recreated caller doesn't launch duplicate");
        require(recreated.consume()&&!recreated.pending(),"first result accepted exactly once");
        require(!recreated.consume(),"late duplicated result cannot finish authenticated home");
        require(recreated.begin()&&recreated.consume(),"next background/foreground request independent");
        System.out.println("BiometricAttemptPolicySmokeTest PASS: 7 eligibility states; duplicate/cancel/return/old callback/one-shot success/cleanup/background + saved/restored caller result states.");
    }
}
