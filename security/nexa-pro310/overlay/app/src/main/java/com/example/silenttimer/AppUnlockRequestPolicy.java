package com.example.silenttimer;

/** One framework auth-result request; pending state survives caller recreation. */
final class AppUnlockRequestPolicy {
    private boolean pending;
    boolean pending(){return pending;}
    void restore(boolean saved){pending=saved;}
    boolean begin(){if(pending)return false;pending=true;return true;}
    boolean consume(){if(!pending)return false;pending=false;return true;}
}
