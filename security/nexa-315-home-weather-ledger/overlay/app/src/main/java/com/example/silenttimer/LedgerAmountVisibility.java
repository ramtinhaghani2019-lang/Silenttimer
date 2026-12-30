package com.example.silenttimer;
/** Process-local display preference only; no persisted data or authentication mutation. */
final class LedgerAmountVisibility {
    static final String MASK="••••";
    private boolean revealed=false;
    private long token=0,invalidation=0;
    private boolean lockEnabled=false;
    synchronized boolean shown(boolean lock,long currentToken,long currentInvalidation){
        if(lock!=lockEnabled||currentToken!=token||currentInvalidation!=invalidation||(lock&&currentToken==0))revealed=false;
        lockEnabled=lock;token=currentToken;invalidation=currentInvalidation;
        return revealed;
    }
    synchronized boolean toggle(boolean lock,long currentToken,long currentInvalidation){
        shown(lock,currentToken,currentInvalidation);
        if(lock&&currentToken==0)return false;
        revealed=!revealed;return revealed;
    }
    synchronized void hide(){revealed=false;}
    static String display(boolean revealed,String exact){return revealed?exact:MASK;}
}
