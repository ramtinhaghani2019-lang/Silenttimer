package com.example.silenttimer;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

/** Process-only continuation of an expired ordinary page. Never replays an Intent or an editor. */
final class NexaResumeCoordinator {
    private static final ResumeRoutePolicy policy=new ResumeRoutePolicy();
    private static int task=-1;
    private static long epoch,sequence,attempt;
    private static ResumeUnlockActivity host;
    private static ResumeRoutePolicy.Route launching;
    private static long launchToken;
    private static Class<? extends Activity> destination;
    private NexaResumeCoordinator(){}
    // Diagnostic branch only: debug regression process-local enum/boolean trace, no keys,
    // values, actual token numbers, user data, persistence or network. Remove before release.
    private static final StringBuilder trace=new StringBuilder();
    static void diagnostic(Activity a,String event){
        if(!BuildConfig.DEBUG||!a.getPackageName().endsWith(".regression"))return;
        if(trace.length()<8000)trace.append(a.getClass().getSimpleName()).append(':').append(event).append(';');
    }
    static void resetDiagnostic(){trace.setLength(0);}
    static String diagnosticSnapshot(){return trace.toString();}
    static boolean begin(Activity a,long expired){
        if(a.isFinishing()||a.isDestroyed()||expired==0||SecurityGate.expiredToken()!=expired)return false;
        if(epoch!=SecurityGate.invalidation()||(launching!=null&&!SecurityGate.matches(launchToken)))clear();
        if(policy.hasRoute()||host!=null||launching!=null)return false;
        ResumeRoutePolicy.Route route=capture(a);
        if(route==null){diagnostic(a,"begin-no-route");return false;}
        diagnostic(a,"begin-route="+route.page+"/"+route.tab);
        epoch=SecurityGate.invalidation();task=a.getTaskId();
        if(!policy.capture(route,++sequence,expired))return false;
        // The source is retired: its modal windows/drafts are never reattached to a fresh session.
        a.getWindow().getDecorView().setVisibility(View.INVISIBLE);
        try{
            a.startActivity(new Intent(a,ResumeUnlockActivity.class));
            a.finish();return true;
        }catch(RuntimeException unavailable){clear();return false;}
    }
    static boolean claim(ResumeUnlockActivity a){
        if(epoch!=SecurityGate.invalidation()){clear();return false;}
        if(host!=null||task!=a.getTaskId()||SecurityGate.isUnlocked()||!policy.hasRoute())return false;
        attempt=++sequence;if(!policy.start(attempt))return false;
        host=a;diagnostic(a,"claim");return true;
    }
    static void authenticated(ResumeUnlockActivity a){
        diagnostic(a,"authenticated host="+(host==a)+" task="+(task==a.getTaskId())+" epoch="+(epoch==SecurityGate.invalidation()));
        if(host!=a||task!=a.getTaskId()||epoch!=SecurityGate.invalidation()){clear();return;}
        long token=SecurityGate.token();
        ResumeRoutePolicy.Route route=policy.consume(attempt,true,token);
        host=null;attempt=0;
        if(route==null||!SecurityGate.matches(token)){clear();return;}
        Class<? extends Activity> target=target(route.page);
        if(target==null){clear();return;}
        launching=route;destination=target;launchToken=token;
        diagnostic(a,"launch="+route.page+"/"+route.tab);
        try{a.startActivity(new Intent(a,target));}catch(RuntimeException unavailable){clear();}
    }
    static void cancelled(ResumeUnlockActivity a){if(host==a)clear();}
    static void apply(Activity a,long token){
        if(launching==null)return;
        diagnostic(a,"apply candidate="+(a.getClass()==destination)+" task="+(task==a.getTaskId())+" epoch="+(epoch==SecurityGate.invalidation())+" current="+(token==launchToken&&SecurityGate.matches(token)));
        if(task!=a.getTaskId()||epoch!=SecurityGate.invalidation()||token!=launchToken||!SecurityGate.matches(token)){clear();return;}
        if(a.getClass()!=destination)return;
        ResumeRoutePolicy.Route route=launching;clear();
        if(a instanceof AssetsActivity){((AssetsActivity)a).applyExpiredRoute(route,token);diagnostic(a,"applied-tab="+((AssetsActivity)a).captureExpiredRoute().tab);return;}
        ScrollView s=findScroll(a.findViewById(android.R.id.content));
        if(s!=null)s.post(()->{if(!a.isFinishing()&&!a.isDestroyed()&&SecurityGate.matches(token))s.scrollTo(0,route.scroll);});
    }
    private static void clear(){policy.discard();task=-1;host=null;attempt=0;launching=null;destination=null;launchToken=0;}
    private static ScrollView findScroll(View v){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;
        if(v instanceof ScrollView)return (ScrollView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){ScrollView found=findScroll(g.getChildAt(i));if(found!=null)return found;}}
        return null;
    }
    private static ResumeRoutePolicy.Route capture(Activity a){
        if(a instanceof AssetsActivity)return ((AssetsActivity)a).captureExpiredRoute();
        for(ResumeRoutePolicy.Page page:ResumeRoutePolicy.Page.values()){
            if(a.getClass()==target(page)){
                ScrollView scroll=findScroll(a.findViewById(android.R.id.content));
                return ResumeRoutePolicy.Route.page(page,scroll==null?0:Math.max(0,scroll.getScrollY()));
            }
        }
        return null;
    }
    private static Class<? extends Activity> target(ResumeRoutePolicy.Page p){
        switch(p){
            case ASSETS:return AssetsActivity.class;
            case FINANCE:return PersonalFinanceActivity.class;
            case TODAY:return TodayActivity.class;
            case MODULES:return ModulesActivity.class;
            case TIMELINE:return TimelineActivity.class;
            case REMINDERS:return RemindersActivity.class;
            case OCCASIONS:return AnnualOccasionsActivity.class;
            case LEDGER:return LedgerActivity.class;
            case DOCS:return DocsActivity.class;
            case CASES:return CaseActivity.class;
            case BILLS:return BillsActivity.class;
            case VEHICLES:return GarageActivity.class;
            case HOME_CARE:return HomeCareActivity.class;
            case WEATHER:return WeatherActivity.class;
            case HISTORY:return HistoryActivity.class;
            case SEARCH:return SearchActivity.class;
            case FILES:return FileCenterActivity.class;
            case SETTINGS:return SettingsActivity.class;
            case LISTS:return NexaListActivity.class;
            case SHARED:return SharedEntitiesActivity.class;
            case MEDICINE:return MedicineActivity.class;
            case BATTERY:return BatteryGuardActivity.class;
            case PROFILES:return ProfilesActivity.class;
            case SILENT:return SilentHubActivity.class;
            case CALLS:return AllowedCallsActivity.class;
            case EMERGENCY:return EmergencyActivity.class;
            default:return null;
        }
    }
}
