package com.example.silenttimer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SilentTimerService extends Service {
    public static final String ACTION_MONITOR = "com.example.silenttimer.MONITOR";
    public static final String ACTION_START = "com.example.silenttimer.START";
    public static final String ACTION_STOP = "com.example.silenttimer.STOP";
    public static final String ACTION_ADD_5 = "com.example.silenttimer.ADD_5";
    public static final String ACTION_TOGGLE_ALLOWED = "com.example.silenttimer.TOGGLE_ALLOWED";
    public static final String ACTION_EXPIRE = "com.example.silenttimer.EXPIRE";

    public static final String EXTRA_MINUTES = "minutes";
    public static final String EXTRA_END_AT = "end_at";
    public static final String EXTRA_TARGET_MODE = "target_mode";
    public static final String EXTRA_RESTORE_PREVIOUS = "restore_previous";

    private static final String CHANNEL_ID = "silent_timer_status_v4";
    private static final int NOTIFICATION_ID = 7001;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean foregroundReady;
    private long lastTickerNotificationAt;
    private AudioManager audioManager;
    private WindowManager windowManager;
    private PowerManager.WakeLock wakeLock;

    private TextView timerBubble;
    private WindowManager.LayoutParams bubbleParams;
    private boolean bubbleCollapsed = false;
    private float bubbleDownX;
    private float bubbleDownY;
    private int bubbleStartX;
    private int bubbleStartY;

    private LinearLayout manualPrompt;
    private WindowManager.LayoutParams promptParams;
    private TextView promptTime;
    private int promptMinutes = 30;
    private int promptMode = AudioManager.RINGER_MODE_SILENT;
    private int promptPreviousRingerMode = AudioManager.RINGER_MODE_NORMAL;

    private long endAt = 0L;
    private int targetRingerMode = AudioManager.RINGER_MODE_SILENT;
    private long ignoreRingerChangesUntil = 0L;
    private long monitorReadyAt = 0L;
    private int lastObservedRingerMode = -1;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (endAt <= 0L) return;

            long remaining = endAt - System.currentTimeMillis();

            if (remaining <= 0L) {
                BackgroundReliability.run(SilentTimerService.this, "service.ticker-expire", () -> finishTimer(true));
                return;
            }

            BackgroundReliability.run(SilentTimerService.this, "service.ticker", () -> {
                updateBubble(remaining);
                long now = System.currentTimeMillis();
                // The notification only shows end time/mode, not seconds remaining.
                // Avoid 60 needless notification-manager transactions per minute.
                if (now - lastTickerNotificationAt >= 60_000L) {
                    updateNotification();
                    lastTickerNotificationAt = now;
                }
            });
            handler.postDelayed(this, 1000L);
        }
    };

    private final BroadcastReceiver batteryAlertReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            BackgroundReliability.run(SilentTimerService.this, "service.battery", () -> {
                if (intent != null && Intent.ACTION_POWER_DISCONNECTED.equals(intent.getAction())) {
                    BatteryAlertManager.onChargerDisconnected(SilentTimerService.this);
                } else if (intent != null && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                    BatteryAlertManager.onBatteryChanged(SilentTimerService.this, intent);
                }
            });
        }
    };

    private final BroadcastReceiver ringerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            BackgroundReliability.run(SilentTimerService.this, "service.ringer", () -> handleRingerChanged(intent));
        }
    };

    private void handleRingerChanged(Intent intent) {
            if (intent == null || !AudioManager.RINGER_MODE_CHANGED_ACTION.equals(intent.getAction())) return;

            int mode = intent.getIntExtra(
                    AudioManager.EXTRA_RINGER_MODE,
                    audioManager.getRingerMode()
            );

            long now = System.currentTimeMillis();
            int previousMode=lastObservedRingerMode;
            lastObservedRingerMode=mode;
            // Starting/restarting Nexa must never be interpreted as a manual
            // ringer change. Only a real mode transition after the monitor is
            // fully ready can open the timer overlay.
            if(now < monitorReadyAt) return;
            if(previousMode==mode) return;

            if (now < ignoreRingerChangesUntil) return;
            if (now < AppPrefs.getIgnoreManualUntil(SilentTimerService.this)) return;
            if (AppPrefs.isBypassActive(SilentTimerService.this)) return;

            if (timerActive()) {
                if (mode != targetRingerMode) {
                    // A new manual mode must not overwrite the original mode
                    // saved before the active Nexa session began.
                    int beforeTimer = AppPrefs.hasTimerPreviousRingerMode(this)
                            ? AppPrefs.getTimerPreviousRingerMode(this) : previousMode;
                    cancelTimerWithoutRestoring();

                    if (mode == AudioManager.RINGER_MODE_SILENT ||
                            mode == AudioManager.RINGER_MODE_VIBRATE) {
                        showManualModePrompt(mode, beforeTimer);
                    }
                }
                return;
            }

            if (!AppPrefs.isMonitoringEnabled(SilentTimerService.this)) return;

            if (mode == AudioManager.RINGER_MODE_SILENT ||
                    mode == AudioManager.RINGER_MODE_VIBRATE) {
                // Manual Silent is already applied when this broadcast arrives.
                // Capture the mode BEFORE that transition, not the current Silent.
                showManualModePrompt(mode, previousMode);
            } else {
                removeManualPrompt();
            }
    }

    @Override
    public void onCreate() {
        super.onCreate();

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (audioManager == null || windowManager == null) {
            BackgroundReliability.record(this, "service.required-system-service",
                    new IllegalStateException("Required service unavailable"));
            stopSelf();
            return;
        }
        try {
            lastObservedRingerMode=audioManager.getRingerMode();
        } catch (RuntimeException error) {
            BackgroundReliability.record(this, "service.audio-init", error);
            stopSelf();
            return;
        }
        monitorReadyAt=System.currentTimeMillis()+2500L;

        try {
            createChannel();
            startForeground(NOTIFICATION_ID, buildNotification());
            foregroundReady = true;
        } catch (RuntimeException error) {
            // Android 12+ / 14+ can reject foreground promotion depending on
            // state, permission or type. Do not leave an unpromoted FGS running.
            BackgroundReliability.record(this, "service.foreground", error);
            stopSelf();
            return;
        }

        BackgroundReliability.run(this, "service.ringer-register", this::registerRingerReceiver);
        BackgroundReliability.run(this, "service.battery-register", this::registerBatteryAlertReceiver);
        BackgroundReliability.run(this, "service.restore", this::restoreTimerState);

        if (timerActive()) {
            BackgroundReliability.run(this, "service.restore-ui", () -> {
                acquireWakeLock();
                createOrRefreshTimerBubble();
                handler.post(ticker);
            });
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!foregroundReady) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        String action = intent == null ? ACTION_MONITOR : intent.getAction();
        if (action == null) action = ACTION_MONITOR;

        try {
        switch (action) {
            case ACTION_START:
                handleStart(intent);
                break;

            case ACTION_STOP:
                finishTimer(intent == null || intent.getBooleanExtra(EXTRA_RESTORE_PREVIOUS, true));
                break;

            case ACTION_ADD_5:
                extendTimer(5);
                break;

            case ACTION_TOGGLE_ALLOWED:
                AppPrefs.setAllowedCallsEnabled(
                        this,
                        !AppPrefs.isAllowedCallsEnabled(this)
                );
                updateNotification();
                break;

            case ACTION_EXPIRE:
                // The broadcast receiver may have restored audio immediately;
                // clean up the service overlay without touching the mode again.
                if (AppPrefs.getEndAt(this) <= 0L) {
                    if (endAt > 0L) cancelTimerWithoutRestoring();
                    break;
                }
                // Do not call restoreTimerState() first here: for an expired timer
                // it clears endAt, which used to skip finishTimer(true) and therefore
                // skipped the automatic-exit confirmation sound.
                endAt = AppPrefs.getEndAt(this);
                targetRingerMode = AppPrefs.getTargetRingerMode(this);
                if (endAt > 0L &&
                        System.currentTimeMillis() >= endAt - 1500L) {
                    finishTimer(true);
                } else if (endAt > System.currentTimeMillis()) {
                    scheduleEndAlarm();
                }
                break;

            case ACTION_MONITOR:
            default:
                monitorReadyAt=Math.max(monitorReadyAt,System.currentTimeMillis()+1500L);
                lastObservedRingerMode=audioManager.getRingerMode();
                restoreTimerState();
                if (timerActive()) {
                    createOrRefreshTimerBubble();
                    handler.removeCallbacks(ticker);
                    handler.post(ticker);
                }
                updateNotification();
                break;
        }

        } catch (RuntimeException error) {
            BackgroundReliability.record(this, "service.command", error);
        }
        requestTileRefresh();
        return START_STICKY;
    }

    private void handleStart(Intent intent) {
        int minutes = intent == null
                ? AppPrefs.getMinutes(this)
                : intent.getIntExtra(EXTRA_MINUTES, AppPrefs.getMinutes(this));

        long requestedEndAt = intent == null
                ? 0L
                : intent.getLongExtra(EXTRA_END_AT, 0L);

        int requestedMode = intent == null
                ? AudioManager.RINGER_MODE_SILENT
                : intent.getIntExtra(EXTRA_TARGET_MODE, AudioManager.RINGER_MODE_SILENT);

        if (requestedMode != AudioManager.RINGER_MODE_SILENT &&
                requestedMode != AudioManager.RINGER_MODE_VIBRATE) {
            requestedMode = AudioManager.RINGER_MODE_SILENT;
        }

        startTimer(minutes, requestedEndAt, requestedMode);
    }

    private void startTimer(int minutes, long requestedEndAt, int requestedMode) {
        startTimer(minutes, requestedEndAt, requestedMode, -1);
    }

    private void startTimer(int minutes, long requestedEndAt, int requestedMode,
                            int observedModeBeforeManualChange) {
        removeManualPrompt();

        // A manually selected Silent/Vibrate state is already applied BEFORE the
        // prompt's Start button is pressed. Capturing the current state here used
        // to save SILENT as the "previous" mode, making expiry stay Silent forever.
        // If restoration was previously denied, an expired-but-persisted session
        // still owns its original mode; never replace that pending restoration.
        if (AppPrefs.getEndAt(this) <= 0L || !AppPrefs.hasTimerPreviousRingerMode(this)) {
            int beforeTimer = observedModeBeforeManualChange >= 0
                    ? ManualTimerRestorePolicy.originalMode(observedModeBeforeManualChange,
                            requestedMode)
                    : NexaAudioController.getRingerMode(this);
            AppPrefs.setTimerPreviousRingerMode(this, beforeTimer);
        }

        targetRingerMode = requestedMode;

        long startAt = System.currentTimeMillis();

        if (requestedEndAt > startAt) {
            endAt = requestedEndAt;
        } else {
            minutes = Math.max(5, Math.min(720, ((minutes + 4) / 5) * 5));
            endAt = startAt + minutes * 60_000L;
            AppPrefs.setMinutes(this, minutes);
        }

        // Do not publish a running timer if the requested Silent/Vibrate mode
        // could not actually be applied (for example DND policy was revoked).
        // Preserve an already running session when a restart request fails.
        if (!setRingerModeInternal(targetRingerMode)) {
            BackgroundReliability.record(this, "timer.start.ringer",
                    new IllegalStateException("Ringer change was not applied"));
            if (AppPrefs.getEndAt(this) <= 0L) {
                AppPrefs.clearTimer(this);
                endAt = 0L;
            } else {
                // An expired session may still be awaiting successful restoration.
                // A denied restart must never discard that original restore mode.
                endAt = AppPrefs.getEndAt(this);
                targetRingerMode = AppPrefs.getTargetRingerMode(this);
                TimerExpiryRecovery.scheduleRetry(this);
            }
            updateNotification();
            return;
        }
        AppPrefs.setStartAt(this, startAt);
        AppPrefs.setTargetRingerMode(this, targetRingerMode);
        AppPrefs.setEndAt(this, endAt);
        NexaStore.addHistory(this, "سایلنت", (targetRingerMode == AudioManager.RINGER_MODE_VIBRATE ? "Vibrate" : "Silent") + " فعال شد");

        scheduleEndAlarm();
        acquireWakeLock();
        createOrRefreshTimerBubble();

        handler.removeCallbacks(ticker);
        handler.post(ticker);

        updateNotification();
        requestTileRefresh();
    }

    private void extendTimer(int minutes) {
        if (!timerActive()) return;

        long candidate = endAt + minutes * 60_000L;
        long max = System.currentTimeMillis() + 12L * 60L * 60L * 1000L;

        endAt = Math.min(candidate, max);
        AppPrefs.setEndAt(this, endAt);

        scheduleEndAlarm();
        acquireWakeLock();
        updateBubble(endAt - System.currentTimeMillis());
        updateNotification();
    }

    private void finishTimer(boolean restorePreviousMode) {
        // STOP is also exposed on widgets/quick settings while the monitor is idle.
        // Never restore NORMAL, sound a beep or alter user audio unless this
        // process (or its persisted state after a service restart) owns a timer.
        long persistedEnd = AppPrefs.getEndAt(this);
        // The expiry receiver can already have restored the phone while our
        // foreground monitor was alive. Only clean the UI; never restore twice.
        if (persistedEnd <= 0L) {
            if (endAt > 0L) cancelTimerWithoutRestoring();
            return;
        }
        if (!TimerSessionGuard.hasSession(endAt, persistedEnd)) return;
        handler.removeCallbacks(ticker);

        int restoreMode = AppPrefs.hasTimerPreviousRingerMode(this)
                ? AppPrefs.getTimerPreviousRingerMode(this)
                : AudioManager.RINGER_MODE_NORMAL;

        boolean modeRestored = !restorePreviousMode || setRingerModeInternal(restoreMode);
        if (!TimerExpiryPolicy.mayClearSession(restorePreviousMode, modeRestored)) {
                // Retain persisted session; otherwise a denied DND change would
                // leave the handset silent with nothing left to retry.
                BackgroundReliability.record(this, "timer.finish.restore",
                        new IllegalStateException("Ringer restoration failed"));
                TimerExpiryRecovery.scheduleRetry(this);
                handler.postDelayed(ticker, 30_000L);
                updateNotification();
                return;
        }
        if (restorePreviousMode && restoreMode == AudioManager.RINGER_MODE_NORMAL) {
            // Audible confirmation only after a successful return to NORMAL.
            playSilentExitConfirmation();
        }

        cancelEndAlarm();
        AppPrefs.clearTimer(this);
        endAt = 0L;
        NexaStore.addHistory(this, "سایلنت", "تایمر پایان یافت");

        removeTimerBubble();
        removeManualPrompt();
        releaseWakeLock();

        updateNotification();
        requestTileRefresh();
    }

    private void cancelTimerWithoutRestoring() {
        handler.removeCallbacks(ticker);
        cancelEndAlarm();
        AppPrefs.clearTimer(this);
        endAt = 0L;
        removeTimerBubble();
        releaseWakeLock();
        updateNotification();
        requestTileRefresh();
    }

    private void restoreTimerState() {
        endAt = AppPrefs.getEndAt(this);
        targetRingerMode = AppPrefs.getTargetRingerMode(this);

        if (endAt > 0L &&
                endAt <= System.currentTimeMillis()) {
            // This is also a genuine automatic expiry (for example after the
            // service/process was recreated), so use the same completion path.
            finishTimer(true);
        } else if (endAt > System.currentTimeMillis()) {
            scheduleEndAlarm();
        }
    }

    private boolean timerActive() {
        return endAt > System.currentTimeMillis();
    }

    private void playSilentExitConfirmation() {
        // Restore NORMAL first, then play a short, level-controlled confirmation.
        handler.postDelayed(() -> BackgroundReliability.run(SilentTimerService.this,
                "service.exit-sound", () -> {
            if(!AlarmSoundSelection.canPreview(NexaAudioController.getActivePriority()))return;
            int percent=AlarmSoundSelection.volumePercent(getApplicationContext(),
                NexaAudioController.SOUND_SILENT_EXIT);
            if(percent<=0)return; // User explicitly muted the confirmation sound.
            android.net.Uri selected=AlarmSoundSelection.readableOrFallback(getApplicationContext(),
                NexaAudioController.SOUND_SILENT_EXIT);
            android.net.Uri fallback=AlarmSoundSelection.fallback(getApplicationContext(),
                NexaAudioController.SOUND_SILENT_EXIT);
            for(android.net.Uri uri:new android.net.Uri[]{selected,fallback}){
                if(uri==null)continue;
                android.media.MediaPlayer player=new android.media.MediaPlayer();
                try{
                    player.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                    player.setDataSource(getApplicationContext(),uri);
                    float gain=percent/100f;
                    player.setVolume(gain,gain);
                    player.prepare();
                    player.start();
                    handler.postDelayed(()->{
                        try{player.stop();}catch(Exception ignored){}
                        try{player.release();}catch(Exception ignored){}
                    },900L);
                    return;
                }catch(Exception ignored){try{player.release();}catch(Exception ignored2){}}
            }
            try{
                ToneGenerator tg=new ToneGenerator(AudioManager.STREAM_NOTIFICATION,percent);
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2,320);
                handler.postDelayed(() -> BackgroundReliability.run(SilentTimerService.this,
                        "service.exit-tone-release", tg::release),600L);
            }catch(Exception ignored){}
        }),450L);
    }

    private boolean setRingerModeInternal(int mode) {
        long until = System.currentTimeMillis() + 3000L;
        ignoreRingerChangesUntil = until;
        AppPrefs.setIgnoreManualUntil(this, until);
        return NexaAudioController.setRingerMode(this, mode)
                && NexaAudioController.getRingerMode(this) == mode;
    }

    private PendingIntent timerEndPendingIntent() {
        Intent i = new Intent(this, TimerEndReceiver.class);

        return PendingIntent.getBroadcast(
                this,
                9001,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );
    }

    private void scheduleEndAlarm() {
        if (endAt <= System.currentTimeMillis()) return;

        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = timerEndPendingIntent();

        try {
            if (Build.VERSION.SDK_INT >= 31) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            endAt,
                            pi
                    );
                } else {
                    am.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            endAt,
                            pi
                    );
                }
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pi
                );
            } else {
                am.setExact(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pi
                );
            }
        } catch (SecurityException e) {
            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pi
                );
            } else {
                am.set(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pi
                );
            }
        }
    }

    private void cancelEndAlarm() {
        try {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            am.cancel(timerEndPendingIntent());
        } catch (Exception ignored) {}
    }

    private void registerRingerReceiver() {
        IntentFilter filter = new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION);

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                    ringerReceiver,
                    filter,
                    Context.RECEIVER_EXPORTED
            );
        } else {
            registerReceiver(ringerReceiver, filter);
        }
    }

    private void registerBatteryAlertReceiver() {
        IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        // ACTION_BATTERY_CHANGED alone may lag behind or never reach this
        // process after cable removal. Listen for the unplug edge explicitly.
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        Intent sticky;
        if(Build.VERSION.SDK_INT>=33) sticky=registerReceiver(batteryAlertReceiver,filter,Context.RECEIVER_NOT_EXPORTED);
        else sticky=registerReceiver(batteryAlertReceiver,filter);
        if(sticky!=null) BatteryAlertManager.onBatteryChanged(this,sticky);
    }

    private void showManualModePrompt(int mode, int beforeMode) {
        if (!Settings.canDrawOverlays(this)) return;
        if (!AppPrefs.isMonitoringEnabled(this)) return;

        removeManualPrompt();

        promptMode = mode;
        promptPreviousRingerMode = ManualTimerRestorePolicy.originalMode(beforeMode, mode);
        promptMinutes = 30;

        manualPrompt = new LinearLayout(this);
        manualPrompt.setOrientation(LinearLayout.VERTICAL);
        manualPrompt.setPadding(dp(16), dp(14), dp(16), dp(16));

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFC06120E, 0xFC0B2118}
        );
        bg.setCornerRadius(dp(28));
        bg.setStroke(dp(1), 0x99D7B44A);
        manualPrompt.setBackground(bg);
        manualPrompt.setElevation(dp(14));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        manualPrompt.addView(top);

        TextView title = new TextView(this);
        title.setText(
                mode == AudioManager.RINGER_MODE_VIBRATE
                        ? "Vibrate فعال شد"
                        : "Silent فعال شد"
        );
        title.setTextColor(Color.WHITE);
        title.setTextSize(17f);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        LinearLayout.LayoutParams titleLp =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(title, titleLp);

        Button close = overlayIconButton("×");
        close.setOnClickListener(v -> removeManualPrompt());
        top.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView hint = new TextView(this);
        hint.setText("چه زمانی دوباره صدا روشن شود؟");
        hint.setTextColor(0xFFC8CEC9);
        hint.setTextSize(13f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(7), 0, dp(10));
        manualPrompt.addView(hint);

        promptTime = new TextView(this);
        promptTime.setTextColor(Color.WHITE);
        promptTime.setTextSize(32f);
        promptTime.setGravity(Gravity.CENTER);
        promptTime.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        promptTime.setPadding(0, 0, 0, dp(10));
        manualPrompt.addView(promptTime);

        LinearLayout stepRow = new LinearLayout(this);
        stepRow.setOrientation(LinearLayout.HORIZONTAL);
        stepRow.setGravity(Gravity.CENTER);
        manualPrompt.addView(stepRow);

        Button minus = overlayButton("− 5");
        Button plus = overlayButton("+ 5");

        LinearLayout.LayoutParams stepLp =
                new LinearLayout.LayoutParams(0, dp(46), 1f);
        stepLp.setMargins(dp(4), 0, dp(4), 0);
        stepRow.addView(minus, stepLp);
        stepRow.addView(plus, stepLp);

        minus.setOnClickListener(v -> {
            promptMinutes = Math.max(5, promptMinutes - 5);
            updatePromptTime();
        });

        plus.setOnClickListener(v -> {
            promptMinutes = Math.min(720, promptMinutes + 5);
            updatePromptTime();
        });

        LinearLayout presets1 = new LinearLayout(this);
        presets1.setOrientation(LinearLayout.HORIZONTAL);
        presets1.setGravity(Gravity.CENTER);
        presets1.setPadding(0, dp(8), 0, 0);
        manualPrompt.addView(presets1);

        addPromptPreset(presets1, 5);
        addPromptPreset(presets1, 10);
        addPromptPreset(presets1, 15);
        addPromptPreset(presets1, 30);

        LinearLayout presets2 = new LinearLayout(this);
        presets2.setOrientation(LinearLayout.HORIZONTAL);
        presets2.setGravity(Gravity.CENTER);
        presets2.setPadding(0, dp(6), 0, dp(10));
        manualPrompt.addView(presets2);

        addPromptPreset(presets2, 45);
        addPromptPreset(presets2, 60);
        addPromptPreset(presets2, 90);
        addPromptPreset(presets2, 120);

        Button start = overlayPrimaryButton("فعال کردن تایمر");
        start.setOnClickListener(v -> {
            int savedBeforeManual = promptPreviousRingerMode;
            int selectedMinutes = promptMinutes;
            int selectedMode = promptMode;
            removeManualPrompt();
            startTimer(selectedMinutes, 0L, selectedMode, savedBeforeManual);
        });
        manualPrompt.addView(
                start,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(50)
                )
        );

        Button noTimer = overlayButton("بدون تایمر؛ همین حالت بماند");
        noTimer.setOnClickListener(v -> removeManualPrompt());
        LinearLayout.LayoutParams noTimerLp =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(46)
                );
        noTimerLp.topMargin = dp(8);
        manualPrompt.addView(noTimer, noTimerLp);

        Button exactTime = overlayButton("خروج در ساعت مشخص");
        exactTime.setOnClickListener(v -> {
            removeManualPrompt();

            Intent open = new Intent(
                    SilentTimerService.this,
                    SmartSilentActivity.class
            );
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(open);
        });
        LinearLayout.LayoutParams exactLp =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(46)
                );
        exactLp.topMargin = dp(8);
        manualPrompt.addView(exactTime, exactLp);

        promptParams = new WindowManager.LayoutParams(
                dp(336),
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        promptParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        promptParams.y = dp(84);

        try {
            windowManager.addView(manualPrompt, promptParams);
        } catch (Exception ignored) {
            manualPrompt = null;
        }

        updatePromptTime();
    }

    private void updatePromptTime() {
        if (promptTime == null) return;

        if (promptMinutes < 60) {
            promptTime.setText(promptMinutes + " دقیقه");
        } else {
            int h = promptMinutes / 60;
            int m = promptMinutes % 60;
            promptTime.setText(
                    m == 0 ? h + " ساعت" : h + " ساعت و " + m + " دقیقه"
            );
        }
    }

    private void addPromptPreset(LinearLayout row, int minutes) {
        String presetLabel = minutes < 60 ? String.valueOf(minutes) : (minutes==60?"۱ ساعت":minutes==90?"۱.۵ ساعت":minutes==120?"۲ ساعت":(minutes/60)+" ساعت");
        Button b = overlayButton(
                presetLabel
        );

        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp);

        b.setOnClickListener(v -> {
            promptMinutes = minutes;
            updatePromptTime();
        });
    }

    private Button overlayButton(String text) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextSize(13f);
        b.setTextColor(Color.WHITE);
        b.setBackground(rounded(0xFF30303B, 15));
        return b;
    }

    private Button overlayIconButton(String text) {
        Button b = overlayButton(text);
        b.setTextSize(22f);
        return b;
    }

    private Button overlayPrimaryButton(String text) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextSize(14f);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF8B5CF6, 0xFF2DD4BF}
        );
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        return b;
    }

    private void removeManualPrompt() {
        if (manualPrompt != null) {
            try {
                windowManager.removeView(manualPrompt);
            } catch (Exception ignored) {}
            manualPrompt = null;
        }
    }

    private void createOrRefreshTimerBubble() {
        if (!Settings.canDrawOverlays(this)) return;

        if (timerBubble != null) {
            updateBubble(endAt - System.currentTimeMillis());
            return;
        }

        timerBubble = new TextView(this);
        timerBubble.setTextColor(Color.WHITE);
        timerBubble.setTextSize(15f);
        timerBubble.setGravity(Gravity.CENTER);
        timerBubble.setPadding(dp(15), dp(11), dp(15), dp(11));

        GradientDrawable bubbleBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF21C1C24, 0xF22B233E}
        );
        bubbleBg.setCornerRadius(dp(24));
        bubbleBg.setStroke(dp(1), 0x558B5CF6);
        timerBubble.setBackground(bubbleBg);
        timerBubble.setElevation(dp(8));

        bubbleParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        bubbleParams.gravity = Gravity.TOP | Gravity.END;
        bubbleParams.x = dp(10);
        bubbleParams.y = dp(120);

        timerBubble.setFocusable(true);
        timerBubble.setOnClickListener(v -> toggleBubble());
        timerBubble.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    bubbleStartX = bubbleParams.x;
                    bubbleStartY = bubbleParams.y;
                    bubbleDownX = event.getRawX();
                    bubbleDownY = event.getRawY();
                    return true;

                case MotionEvent.ACTION_MOVE:
                    bubbleParams.x = bubbleStartX +
                            Math.round(bubbleDownX - event.getRawX());
                    bubbleParams.y = bubbleStartY +
                            Math.round(event.getRawY() - bubbleDownY);

                    try {
                        windowManager.updateViewLayout(timerBubble, bubbleParams);
                    } catch (Exception ignored) {}
                    return true;

                case MotionEvent.ACTION_UP:
                    float dx = Math.abs(event.getRawX() - bubbleDownX);
                    float dy = Math.abs(event.getRawY() - bubbleDownY);

                    if (dx < dp(8) && dy < dp(8)) {
                        v.performClick();
                    }
                    return true;

                default:
                    return true;
            }
        });

        try {
            windowManager.addView(timerBubble, bubbleParams);
        } catch (Exception ignored) {
            timerBubble = null;
        }

        updateBubble(endAt - System.currentTimeMillis());
    }

    private void toggleBubble() {
        bubbleCollapsed = !bubbleCollapsed;

        if (bubbleParams != null) {
            bubbleParams.x = bubbleCollapsed ? -dp(2) : dp(10);
        }

        updateBubble(endAt - System.currentTimeMillis());

        if (timerBubble != null && bubbleParams != null) {
            try {
                windowManager.updateViewLayout(timerBubble, bubbleParams);
            } catch (Exception ignored) {}
        }
    }

    private void updateBubble(long remainingMs) {
        if (timerBubble == null) return;

        if (bubbleCollapsed) {
            timerBubble.setContentDescription(getString(R.string.nx_bubble_open));
            timerBubble.setText("◷");
            timerBubble.setPadding(dp(12), dp(12), dp(12), dp(12));
            return;
        }

        timerBubble.setPadding(dp(15), dp(11), dp(15), dp(11));

        long sec = Math.max(0L, remainingMs / 1000L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;

        String time = h > 0
                ? String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%02d:%02d", m, s);

        timerBubble.setContentDescription(getString(R.string.nx_bubble_close,time));
        timerBubble.setText(getString(R.string.nx_bubble_time,time));
    }

    private void removeTimerBubble() {
        if (timerBubble != null) {
            try {
                windowManager.removeView(timerBubble);
            } catch (Exception ignored) {}
            timerBubble = null;
        }

        bubbleCollapsed = false;
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                this,
                10,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        Intent add = new Intent(this, SilentTimerService.class);
        add.setAction(ACTION_ADD_5);
        PendingIntent addPi = PendingIntent.getService(
                this,
                11,
                add,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        Intent stop = new Intent(this, SilentTimerService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
                this,
                12,
                stop,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        Intent toggle = new Intent(this, SilentTimerService.class);
        toggle.setAction(ACTION_TOGGLE_ALLOWED);
        PendingIntent togglePi = PendingIntent.getService(
                this,
                13,
                toggle,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        String title;
        String text;

        if (endAt > 0L && endAt <= System.currentTimeMillis()
                && AppPrefs.getEndAt(this) > 0L) {
            title = "بازیابی صدای گوشی نیازمند بررسی است";
            text = "تایمر تمام شده، ولی بازگرداندن صدا موفق نبوده؛ دسترسی مزاحم نشوید را بررسی کنید";
        } else if (timerActive()) {
            title = "Nexa Silent فعال است";

            SimpleDateFormat f =
                    new SimpleDateFormat("HH:mm", Locale.getDefault());

            text = "پایان " + f.format(new Date(endAt)) + "  •  " +
                    (targetRingerMode == AudioManager.RINGER_MODE_VIBRATE
                            ? "Vibrate"
                            : "Silent");
        } else {
            title = "Nexa آماده است";
            text = "تشخیص Silent و Vibrate دستی فعال است";
        }

        return b
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
                .setOngoing(true)
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_input_add,
                        "+5 دقیقه",
                        addPi
                ).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        "پایان",
                        stopPi
                ).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_call,
                        AppPrefs.isAllowedCallsEnabled(this)
                                ? "تماس مجاز: روشن"
                                : "تماس مجاز: خاموش",
                        togglePi
                ).build())
                .build();
    }

    private void updateNotification() {
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

            nm.notify(NOTIFICATION_ID, buildNotification());
        } catch (RuntimeException error) {
            BackgroundReliability.record(this, "service.notification", error);
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Nexa Silent",
                    NotificationManager.IMPORTANCE_LOW
            );

            channel.setDescription("وضعیت سایلنت هوشمند و تایمر");
            channel.setSound(null, null);

            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

            nm.createNotificationChannel(channel);
        }
    }

    private void acquireWakeLock() {
        releaseWakeLock();

        PowerManager pm =
                (PowerManager) getSystemService(Context.POWER_SERVICE);

        wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SilentTimer:Timer"
        );

        long duration = Math.max(
                60_000L,
                endAt - System.currentTimeMillis() + 60_000L
        );

        try {
            wakeLock.acquire(duration);
        } catch (Exception ignored) {}
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            try {
                wakeLock.release();
            } catch (Exception ignored) {}
        }

        wakeLock = null;
    }

    private void requestTileRefresh() {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                TileService.requestListeningState(
                        this,
                        new ComponentName(
                                this,
                                SilentTimerTileService.class
                        )
                );
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(ticker);
        removeTimerBubble();
        removeManualPrompt();
        releaseWakeLock();

        try { unregisterReceiver(ringerReceiver); } catch (Exception ignored) {}
        try { unregisterReceiver(batteryAlertReceiver); } catch (Exception ignored) {}

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
