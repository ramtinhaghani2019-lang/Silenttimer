package com.example.silenttimer;

import android.app.Activity;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

/** Explicitly opt-in, isolated QA build only. Default builds protect windows as before. */
final class NexaQaCapturePolicy {
    private NexaQaCapturePolicy() {}
    static boolean allowCapture() { return BuildConfig.NEXA_QA_CAPTURE; }
    static void protect(Window window) {
        if (allowCapture()) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    static void protectRecentsForQa(Activity activity) {
        if (allowCapture() && Build.VERSION.SDK_INT >= 33)
            activity.setRecentsScreenshotEnabled(false);
    }
}
