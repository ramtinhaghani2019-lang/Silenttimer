package com.example.silenttimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

public class CallStateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context==null || intent==null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) {
            return;
        }

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        String incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);

        // Missed-call detection needs all RINGING/OFFHOOK/IDLE transitions.
        MissedCallGuard.onPhoneState(context, state, incomingNumber);

        if (!TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            return;
        }

        if (!AppPrefs.isBypassActive(context)) {
            return;
        }

        int restoreMode;

        if (AppPrefs.isTimerActive(context)) {
            restoreMode = AppPrefs.getTargetRingerMode(context);
        } else {
            restoreMode = AppPrefs.getBypassRestoreMode(context);
        }

        AppPrefs.setIgnoreManualUntil(
                context,
                System.currentTimeMillis() + 12000L
        );

        NexaAudioController.restoreRingerMode(context, restoreMode);
        AppPrefs.setBypassActive(context, false);
    }
}
