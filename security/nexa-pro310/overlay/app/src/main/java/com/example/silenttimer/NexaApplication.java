package com.example.silenttimer;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Application-wide five-minute active polling, independent of current Nexa screen. */
public final class NexaApplication extends Application implements Application.ActivityLifecycleCallbacks {
    private final Handler main=new Handler(Looper.getMainLooper());
    private int visibleActivities;
    private final Runnable foregroundTick=new Runnable(){
        @Override public void run(){
            if(visibleActivities<=0)return;
            MarketRefreshScheduler.sync(NexaApplication.this);
            MarketRefreshScheduler.refreshIfDue(NexaApplication.this);
            main.postDelayed(this,MarketRefreshScheduler.FOREGROUND_PERIOD_MS);
        }
    };
    @Override public void onCreate(){super.onCreate();
        // Recovery must finish before any activity, service or market initialization reads portable data.
        if(!RestoreJournal.recover(this))throw new IllegalStateException("Nexa restore recovery pending");
        registerActivityLifecycleCallbacks(this);NexaStore.migrateAutoMarketRefresh237(this);MarketRefreshScheduler.sync(this);if(BackupSchedule.enabled(this))BackupSchedule.sync(this);}
    @Override public void onActivityStarted(Activity a){
        if(++visibleActivities==1){main.removeCallbacks(foregroundTick);main.post(foregroundTick);}
    }
    @Override public void onActivityStopped(Activity a){
        visibleActivities=Math.max(0,visibleActivities-1);
        if(visibleActivities==0)main.removeCallbacks(foregroundTick);
    }
    @Override public void onActivityCreated(Activity a,Bundle b){
        // Keep ordinary private records out of screenshots/recent-app images.
        if(a instanceof AssetsActivity||a instanceof LedgerActivity||a instanceof DocsActivity||
           a instanceof CaseActivity||a instanceof MedicineActivity||a instanceof FileCenterActivity||
           a instanceof HistoryActivity||a instanceof SearchActivity||a instanceof SharedEntitiesActivity||
           a instanceof HomeCareActivity||a instanceof NexaListActivity)
            a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
    private final java.util.Set<Activity> resumed=new java.util.HashSet<>();
    private boolean waiting(Activity a){
        return (a instanceof MainActivity&&((MainActivity)a).waitingForSecurityUnlock())||
                (a instanceof AssetsActivity&&((AssetsActivity)a).waitingForSecurityUnlock())||
                (a instanceof SettingsActivity&&((SettingsActivity)a).waitingForSecurityUnlock())||
                (a instanceof VaultActivity&&((VaultActivity)a).waitingForSecurityUnlock());
    }
    private boolean needsSession(Activity a){
        // Alert handling must remain available even while Nexa is locked.
        if(a instanceof UnlockActivity||a instanceof TheftAlarmActivity||a instanceof ReminderRingActivity||
                a instanceof MedicineRingActivity||a instanceof MissedCallLockActivity)return false;
        return NexaStore.lockEnabled(a)||(NexaStore.pinConfigured(a)&&
                (a instanceof SecurityActivity||a instanceof SettingsActivity||a instanceof AppearanceActivity||a instanceof AccountSetupActivity||a instanceof VaultActivity));
    }
    private void enforce(Activity a){
        if(a.isFinishing()||a.isDestroyed()||waiting(a))return;
        if(needsSession(a)&&(!SecurityGate.isUnlocked()||(a instanceof VaultActivity&&!((VaultActivity)a).hasVaultSession()))){
            a.getWindow().getDecorView().setVisibility(android.view.View.INVISIBLE);
            // Home can perform its own authentication round trip; keep every other
            // private screen fail-closed exactly as before.
            if(a instanceof MainActivity){((MainActivity)a).requestSecurityUnlock();}
            else a.finish();
        }
    }
    private final Runnable securityTick=new Runnable(){public void run(){
        for(Activity a:new java.util.ArrayList<>(resumed))enforce(a);
        if(!resumed.isEmpty())main.postDelayed(this,250L);
    }};
    @Override public void onActivityResumed(Activity a){resumed.add(a);enforce(a);main.removeCallbacks(securityTick);main.postDelayed(securityTick,250L);}
    @Override public void onActivityPaused(Activity a){resumed.remove(a);if(resumed.isEmpty())main.removeCallbacks(securityTick);}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle out){}
    @Override public void onActivityDestroyed(Activity a){resumed.remove(a);}
}
