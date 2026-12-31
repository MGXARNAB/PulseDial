package com.mgxarnab.pulsedial.telecom;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.telephony.TelephonyManager;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.mgxarnab.pulsedial.PulseDialApp;
import com.mgxarnab.pulsedial.InCallActivity;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;

public class FakeCallService extends Service {

    public static final String ACTION_START_FAKE_CALL = "com.mgxarnab.pulsedial.START_FAKE_CALL";
    public static final String ACTION_UPDATE_FAKE_NOTIFICATION = "com.mgxarnab.pulsedial.UPDATE_FAKE_NOTIF";
    public static final String ACTION_STOP_FAKE_CALL = "com.mgxarnab.pulsedial.STOP_FAKE_CALL";

    private boolean foregroundRunning = false;
    private boolean phoneStateReceiverRegistered = false;
    private PowerManager.WakeLock wakeLock = null;

    private final BroadcastReceiver realCallStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) {
                return;
            }
            String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
            if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)
                    || TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
                CallManager.getInstance().abortFakeCallForRealCall(FakeCallService.this);
                stopCleanly();
            }
        }
    };

    private final Runnable realCallMonitorTask = new Runnable() {
        @Override
        public void run() {
            if (!CallManager.getInstance().isFakeCallRunning()) {
                stopCleanly();
                return;
            }
            if (CallManager.getInstance().isRealCallInProgress(FakeCallService.this)) {
                CallManager.getInstance().abortFakeCallForRealCall(FakeCallService.this);
                stopCleanly();
                return;
            }
            AppExecutors.mainDelayed(this, 1000L);
        }
    };

    public static void startFakeCall(
            Context context,
            String name,
            String number,
            int durationSec,
            String voiceScript,
            String voiceUri,
            boolean fromBackgroundAlarm
    ) {
        if (context == null) return;

        if (CallManager.getInstance().isRealCallInProgress(context)
                || CallManager.getInstance().isFakeCallRunning()) {
            return;
        }
        Intent i = new Intent(context, FakeCallService.class);
        i.setAction(ACTION_START_FAKE_CALL);
        i.putExtra(FakeCallReceiver.EXTRA_NAME, name);
        i.putExtra(FakeCallReceiver.EXTRA_NUMBER, number);
        i.putExtra(FakeCallReceiver.EXTRA_DURATION_SEC, durationSec);
        i.putExtra(FakeCallReceiver.EXTRA_VOICE_SCRIPT, voiceScript);
        i.putExtra(FakeCallReceiver.EXTRA_VOICE_URI, voiceUri);
        i.putExtra("from_bg_alarm", fromBackgroundAlarm);
        try {
            ContextCompat.startForegroundService(context.getApplicationContext(), i);
        } catch (Throwable ignored) {
            try {
                context.getApplicationContext().startService(i);
            } catch (Throwable ignored2) {
            }
        }
    }

    public static void refreshFakeNotification(Context context) {
        if (context == null) return;
        Intent i = new Intent(context, FakeCallService.class);
        i.setAction(ACTION_UPDATE_FAKE_NOTIFICATION);
        try {
            context.getApplicationContext().startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void stopServiceNow(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext().stopService(new Intent(context, FakeCallService.class));
        } catch (Throwable ignored) {
        }
        CallNotificationManager.cancelFakeIncomingNotification(context);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registerRealCallMonitor();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @SuppressLint("WakelockTimeout")
    @SuppressWarnings("deprecation")
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) {
            ensureForegroundBeforeEarlyStop();
            stopCleanly();
            return START_NOT_STICKY;
        }
        String action = intent.getAction();
        if (ACTION_STOP_FAKE_CALL.equals(action)) {
            ensureForegroundBeforeEarlyStop();
            stopCleanly();
            return START_NOT_STICKY;
        }

        if (ACTION_START_FAKE_CALL.equals(action)) {

            if (CallManager.getInstance().isRealCallInProgress(this)) {
                FakeCallReceiver.cancelPendingAlarmOnly(this);
                ensureForegroundBeforeEarlyStop();
                stopCleanly();
                return START_NOT_STICKY;
            }
            if (CallManager.getInstance().isFakeCallRunning()) {

                if (!foregroundRunning) promoteCurrentFakeNotification(CallManager.getInstance().isInCallUiVisible());
                return START_NOT_STICKY;
            }

            String name = intent.getStringExtra(FakeCallReceiver.EXTRA_NAME);
            String number = PhoneNumberInputFilter.normalizeOrDefault(intent.getStringExtra(FakeCallReceiver.EXTRA_NUMBER));
            int durationSec = intent.getIntExtra(FakeCallReceiver.EXTRA_DURATION_SEC, CallManager.FAKE_DURATION_AFTER_VOICE);
            String voiceScript = intent.getStringExtra(FakeCallReceiver.EXTRA_VOICE_SCRIPT);
            String voiceUri = intent.getStringExtra(FakeCallReceiver.EXTRA_VOICE_URI);
            boolean fromBg = intent.getBooleanExtra("from_bg_alarm", true);

            CallingCard card = new CallingCard();
            if (getApplicationContext() instanceof PulseDialApp) {
                card = ((PulseDialApp) getApplicationContext()).getCallingCardRepository().resolveCardForNumber(number);
            }

            boolean started = CallManager.getInstance().startFakeIncomingCall(
                    getApplicationContext(), name, number, card, durationSec, voiceScript, voiceUri
            );
            if (!started) {
                ensureForegroundBeforeEarlyStop();
                stopCleanly();
                return START_NOT_STICKY;
            }

            try {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) {
                    releaseWakeLockQuietly();
                    wakeLock = pm.newWakeLock(
                            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                            "PulseDial:FakeCallWake"
                    );
                    wakeLock.acquire(4500L);
                }
            } catch (Exception ignored) {
            }

            promoteCurrentFakeNotification(!fromBg);
            AppExecutors.removeMainCallbacks(realCallMonitorTask);
            AppExecutors.mainDelayed(realCallMonitorTask, 1000L);

            Intent ui = new Intent(this, InCallActivity.class);
            ui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
            try {
                startActivity(ui);
            } catch (Exception ignored) {
            }
            return START_NOT_STICKY;
        }

        if (ACTION_UPDATE_FAKE_NOTIFICATION.equals(action)) {
            if (!CallManager.getInstance().isFakeCallRunning()
                    || CallManager.getInstance().isRealCallInProgress(this)) {
                stopCleanly();
                return START_NOT_STICKY;
            }
            promoteCurrentFakeNotification(CallManager.getInstance().isInCallUiVisible());
            return START_NOT_STICKY;
        }

        return START_NOT_STICKY;
    }

    private void registerRealCallMonitor() {
        if (phoneStateReceiverRegistered) return;
        try {
            IntentFilter filter = new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
            ContextCompat.registerReceiver(this, realCallStateReceiver, filter, ContextCompat.RECEIVER_EXPORTED);
            phoneStateReceiverRegistered = true;
        } catch (Exception ignored) {
        }
    }

    private void unregisterRealCallMonitor() {
        if (!phoneStateReceiverRegistered) return;
        try {
            unregisterReceiver(realCallStateReceiver);
        } catch (Exception ignored) {
        }
        phoneStateReceiverRegistered = false;
    }

    private void promoteCurrentFakeNotification(boolean inCallUiVisible) {
        CallManager.CallUiSnapshot snap = CallManager.getInstance().getCurrentSnapshot();
        if (snap == null || snap.primary == null || !snap.isFakeCall) {
            stopCleanly();
            return;
        }

        Notification notif;
        if (snap.primary.phase == CallManager.PHASE_RINGING) {
            notif = CallNotificationManager.buildIncomingNotification(
                    this, snap.primary, inCallUiVisible, !inCallUiVisible
            );
        } else {
            notif = CallNotificationManager.buildActiveNotification(
                    this, snap, CallManager.getInstance().getFakeConnectedTimestampMs()
            );
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                        CallNotificationManager.NOTIF_ID_FAKE_INCOMING,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                );
            } else {
                startForeground(CallNotificationManager.NOTIF_ID_FAKE_INCOMING, notif);
            }
            foregroundRunning = true;
        } catch (Throwable ignored) {
        }
    }

    private void ensureForegroundBeforeEarlyStop() {
        if (foregroundRunning) return;
        try {
            Notification n = CallNotificationManager.buildSilentTransientCallNotification(this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                        CallNotificationManager.NOTIF_ID_FAKE_INCOMING,
                        n,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                );
            } else {
                startForeground(CallNotificationManager.NOTIF_ID_FAKE_INCOMING, n);
            }
            foregroundRunning = true;
        } catch (Throwable ignored) {
        }
    }

    private void releaseWakeLockQuietly() {
        if (wakeLock != null) {
            try {
                if (wakeLock.isHeld()) wakeLock.release();
            } catch (Exception ignored) {
            }
            wakeLock = null;
        }
    }

    private void stopCleanly() {
        AppExecutors.removeMainCallbacks(realCallMonitorTask);
        releaseWakeLockQuietly();
        try {
            if (foregroundRunning) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(Service.STOP_FOREGROUND_REMOVE);
                } else {
                    @SuppressWarnings("deprecation")
                    boolean remove = true;
                    stopForeground(remove);
                }
                foregroundRunning = false;
            }
        } catch (Exception ignored) {
        }
        CallNotificationManager.cancelFakeIncomingNotification(this);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        AppExecutors.removeMainCallbacks(realCallMonitorTask);
        releaseWakeLockQuietly();
        unregisterRealCallMonitor();
        foregroundRunning = false;
        CallNotificationManager.cancelFakeIncomingNotification(this);
        super.onDestroy();
    }
}
