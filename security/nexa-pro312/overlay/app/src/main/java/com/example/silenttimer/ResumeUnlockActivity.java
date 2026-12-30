package com.example.silenttimer;
import android.os.Bundle;

/** Internal authentication host. No exported route extras, secret or draft state. */
public final class ResumeUnlockActivity extends UnlockActivity {
    private boolean claimed;
    @Override protected void onCreate(Bundle b){
        claimed=NexaResumeCoordinator.claim(this);
        super.onCreate(b);
        if(!claimed)finish();
    }
    @Override protected void afterAuthentication(){if(claimed)NexaResumeCoordinator.authenticated(this);}
    @Override public void finish(){if(claimed)NexaResumeCoordinator.cancelled(this);super.finish();}
    @Override protected void onDestroy(){if(claimed)NexaResumeCoordinator.cancelled(this);super.onDestroy();}
}
