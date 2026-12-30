package com.example.silenttimer;
import java.util.Objects;

/**
 * Local policy proof only, process-memory continuation, no Activity/Intent/persistence.
 * Source screen returns a typed route; never copy arbitrary request extras, URLs or commands.
 */
final class ResumeRoutePolicy {
    enum Page { ASSETS, FINANCE, TODAY, MODULES, TIMELINE, REMINDERS, OCCASIONS, LEDGER,
                DOCS, CASES, BILLS, VEHICLES, HOME_CARE, WEATHER, HISTORY, SEARCH, FILES, SETTINGS, LISTS, SHARED, MEDICINE, BATTERY, PROFILES, SILENT, CALLS, EMERGENCY }
    enum AssetTab { OVERVIEW, HOLDINGS, HISTORY, REPORTS, SETTINGS, CASH_FUNDS, RECEIPTS, MARKET }
    static final class Route {
        final Page page;
        final AssetTab tab;
        final int scroll;
        private Route(Page p,AssetTab t,int scroll){
            this.page=Objects.requireNonNull(p);this.tab=t;
            if(scroll<0)throw new IllegalArgumentException("scroll");
            if(p==Page.ASSETS&&t==null)throw new IllegalArgumentException("asset tab");
            if(p!=Page.ASSETS&&t!=null)throw new IllegalArgumentException("wrong tab");
            this.scroll=scroll;
        }
        static Route page(Page p,int scroll){return new Route(p,null,scroll);}
        static Route assets(AssetTab tab,int scroll){return new Route(Page.ASSETS,tab,scroll);}
    }
    private Route route;
    private long owner,attempt,previousSession;
    private boolean pending;
    // The topmost expired activity wins; cascading finishes must not overwrite it.
    boolean capture(Route r,long sourceOwner,long expiredToken){
        if(r==null||sourceOwner<=0||route!=null||pending)return false;
        route=r;owner=sourceOwner;previousSession=expiredToken;
        return true;
    }
    boolean start(long hostAttempt) {
        if(route==null||pending||hostAttempt<=0)return false;
        attempt=hostAttempt;pending=true;return true;
    }
    boolean pending(){return pending;}
    // An expired RESULT_OK is not authentication. Keep route for a fresh attempt.
    Route consume(long hostAttempt,boolean ok,long validatedCurrentToken){
        if(!pending||hostAttempt!=attempt)return null;
        pending=false;attempt=0;
        if(!ok){discard();return null;}
        if(validatedCurrentToken==0||validatedCurrentToken==previousSession)return null;
        Route r=route;discard();return r;
    }
    boolean hasRoute(){return route!=null;}
    void invalidateOwner(long sourceOwner){if(owner==sourceOwner)discard();}
    void discard(){route=null;owner=0;attempt=0;previousSession=0;pending=false;}
}
