package com.mgxarnab.pulsedial.telecom;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.PowerManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.CallEndpoint;
import android.telecom.InCallService;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import com.mgxarnab.pulsedial.InCallActivity;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.util.LockScreenCallPolicy;

import java.util.List;

public class PulseInCallService extends InCallService {

    private List<CallEndpoint> cachedEndpoints;
    private CallEndpoint cachedActiveEndpoint;
    private boolean foregroundRunning = false;
    private boolean microphonePromoted = false;
    private int activeForegroundId = 0;
    private String lastNotifFingerprint = "";
    private Runnable incomingUiWatchdog = null;
    private PowerManager.WakeLock incomingWakeLock = null;

    @Override
    public void onCreate() {
        super.onCreate();
        CallNotificationManager.ensureChannel(this);
        CallManager.getInstance().attachService(this);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cancelIncomingWatchdog();
        releaseWakeLockQuietly();
        stopCallForegroundAndClear();
        CallManager.getInstance().detachService(this);
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cancelIncomingWatchdog();
        releaseWakeLockQuietly();
        stopCallForegroundAndClear();
        CallManager.getInstance().detachService(this);
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        CallManager.getInstance().attachService(this);
        boolean acceptedForUi = CallManager.getInstance().onCallAdded(this, call);
        if (!acceptedForUi) {
            return;
        }
        launchCallScreenWithWatchdog(true);
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        cancelIncomingWatchdog();
        CallManager.getInstance().onCallRemoved(this, call);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onCallAudioStateChanged(CallAudioState audioState) {
        super.onCallAudioStateChanged(audioState);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                || cachedEndpoints == null || cachedEndpoints.isEmpty()) {
            CallManager.getInstance().onCallAudioStateChanged(audioState);
        } else if (audioState != null) {
            CallManager.getInstance().onMuteStateChanged(audioState.isMuted());
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Override
    public void onCallEndpointChanged(@NonNull CallEndpoint callEndpoint) {
        super.onCallEndpointChanged(callEndpoint);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            cachedActiveEndpoint = callEndpoint;
            CallManager.getInstance().onCallEndpointsUpdated(cachedActiveEndpoint, cachedEndpoints);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Override
    public void onAvailableCallEndpointsChanged(@NonNull List<CallEndpoint> availableEndpoints) {
        super.onAvailableCallEndpointsChanged(availableEndpoints);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            cachedEndpoints = availableEndpoints;
            CallManager.getInstance().onCallEndpointsUpdated(cachedActiveEndpoint, cachedEndpoints);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Override
    public void onMuteStateChanged(boolean isMuted) {
        super.onMuteStateChanged(isMuted);
        CallManager.getInstance().onMuteStateChanged(isMuted);
    }

    public List<CallEndpoint> getCachedEndpoints() {
        return cachedEndpoints;
    }

    @SuppressLint("WakelockTimeout")
    @SuppressWarnings("deprecation")
    public void launchCallScreenWithWatchdog(boolean scheduleWatchdog) {
        try {
            if (!LockScreenCallPolicy.isScreenInteractive(this)) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    releaseWakeLockQuietly();
                    incomingWakeLock = pm.newWakeLock(
                            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                            "PulseDial:IncomingWake"
                    );
                    incomingWakeLock.acquire(4500L);
                }
            }
        } catch (Exception ignored) {
        }

        Intent intent = new Intent(this, InCallActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        try {
            startActivity(intent);
        } catch (Exception ignored) {
        }

        if (scheduleWatchdog) {
            cancelIncomingWatchdog();
            incomingUiWatchdog = () -> {
                if (!CallManager.getInstance().isInCallUiVisible() && CallManager.getInstance().hasLiveRingingOrActiveCall()) {

                    lastNotifFingerprint = "";
                    CallManager.getInstance().forceRefreshNotification();
                    try {
                        Intent retry = new Intent(this, InCallActivity.class);
                        retry.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
                        startActivity(retry);
                    } catch (Exception ignored) {
                    }
                }
            };
            AppExecutors.mainDelayed(incomingUiWatchdog, 750L);
        }
    }

    private void cancelIncomingWatchdog() {
        if (incomingUiWatchdog != null) {
            AppExecutors.removeMainCallbacks(incomingUiWatchdog);
            incomingUiWatchdog = null;
        }
    }

    public synchronized void updateForegroundNotification(
            CallManager.CallUiSnapshot snapshot,
            long activeStartMs,
            boolean inCallUiVisible
    ) {
        if (snapshot == null || snapshot.primary == null || snapshot.primary.phase == CallManager.PHASE_DISCONNECTED) {
            stopCallForegroundAndClear();
            return;
        }
        if (!CallNotificationManager.canPostNotifications(this)) {
            return;
        }

        boolean isRinging = snapshot.primary.phase == CallManager.PHASE_RINGING;
        int notifId = isRinging ? CallNotificationManager.NOTIF_ID_INCOMING : CallNotificationManager.NOTIF_ID_ACTIVE;

        // Deduplicate identical updates so repeated startForeground() calls do not interrupt Telecom ringer.
        String fingerprint = notifId + "|" + snapshot.primary.phase + "|" + snapshot.primary.callerName
                + "|" + snapshot.isMuted + "|" + snapshot.activeAudioRoute + "|" + snapshot.isRecording + "|" + microphonePromoted + "|" + inCallUiVisible;
        if (fingerprint.equals(lastNotifFingerprint) && foregroundRunning) {
            return;
        }
        lastNotifFingerprint = fingerprint;

        Notification notif;
        if (isRinging) {

            boolean attachFsi = !inCallUiVisible;
            notif = CallNotificationManager.buildIncomingNotification(
                    this, snapshot.primary, inCallUiVisible, attachFsi
            );
        } else {
            notif = CallNotificationManager.buildActiveNotification(this, snapshot, activeStartMs);
        }

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (activeForegroundId != 0 && activeForegroundId != notifId && nm != null) {
            try {
                nm.cancel(activeForegroundId);
            } catch (Exception ignored) {
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                int fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL;
                if ((snapshot.isRecording || microphonePromoted)
                        && com.mgxarnab.pulsedial.data.DevicePhoneRepository.hasPermission(this, android.Manifest.permission.RECORD_AUDIO)) {
                    fgsType |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
                startForeground(notifId, notif, fgsType);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(notifId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL);
            } else {
                startForeground(notifId, notif);
            }
            foregroundRunning = true;
            activeForegroundId = notifId;
        } catch (Exception e) {
            if (nm != null) {
                try {
                    nm.notify(notifId, notif);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public synchronized void promoteMicrophoneForRecording(boolean enable) {
        this.microphonePromoted = enable;
        this.lastNotifFingerprint = "";
        CallManager.CallUiSnapshot snap = CallManager.getInstance().getCurrentSnapshot();
        if (snap != null && snap.primary != null && !snap.isFakeCall && !snap.isPreviewMode) {
            updateForegroundNotification(snap, CallManager.getInstance().getPrimaryActiveStartMs(), CallManager.getInstance().isInCallUiVisible());
        }
    }

    public synchronized void stopCallForegroundAndClear() {
        microphonePromoted = false;
        lastNotifFingerprint = "";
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
                activeForegroundId = 0;
            }
        } catch (Exception ignored) {
        }
        CallNotificationManager.cancelCallNotifications(this);
    }

    private void releaseWakeLockQuietly() {
        if (incomingWakeLock != null) {
            try {
                if (incomingWakeLock.isHeld()) incomingWakeLock.release();
            } catch (Exception ignored) {
            }
            incomingWakeLock = null;
        }
    }
}
