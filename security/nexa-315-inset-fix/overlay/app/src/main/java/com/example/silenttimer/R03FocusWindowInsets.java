package com.example.silenttimer;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ScrollView;

/** Only the three measured focus/emergency roots. No window/security or data policy changes. */
final class R03FocusWindowInsets {
    private R03FocusWindowInsets() {}

    static void protect(Activity activity, View outer) {
        if (Build.VERSION.SDK_INT < 35 || activity.getApplicationInfo().targetSdkVersion < 35) return;
        // Install once on each newly constructed outer root, before setContentView.
        final int left = outer.getPaddingLeft(), top = outer.getPaddingTop();
        final int right = outer.getPaddingRight(), bottom = outer.getPaddingBottom();
        if (outer instanceof ScrollView) ((ScrollView) outer).setClipToPadding(true);
        outer.setOnApplyWindowInsetsListener((view, incoming) -> {
            if (Build.VERSION.SDK_INT < 35) return incoming;
            android.graphics.Insets safe = incoming.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            // Base padding is immutable across repeated dispatch, rotations and bar changes.
            int l = left + safe.left, t = top + safe.top, r = right + safe.right, b = bottom + safe.bottom;
            if (view.getPaddingLeft() != l || view.getPaddingTop() != t
                    || view.getPaddingRight() != r || view.getPaddingBottom() != b) view.setPadding(l, t, r, b);
            return incoming; // do not consume or alter the platform inset dispatch
        });
        if (outer.isAttachedToWindow()) outer.requestApplyInsets();
        else outer.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                view.requestApplyInsets();
            }
            @Override public void onViewDetachedFromWindow(View view) {}
        });
    }
}
