package com.example.silenttimer;
import android.app.job.JobService;
import android.app.job.JobParameters;

/** Local metadata check only. No reading, creating or uploading backups. */
public final class BackupReminderJob extends JobService {
    @Override public boolean onStartJob(JobParameters params){
        try{BackupSchedule.notifyIfDue(this);}catch(RuntimeException ignored){}
        return false;
    }
    @Override public boolean onStopJob(JobParameters params){return false;}
}
