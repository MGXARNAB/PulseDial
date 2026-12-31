package com.mgxarnab.pulsedial.telecom;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.CallEndpoint;
import android.telecom.DisconnectCause;
import android.telecom.InCallService;
import android.telecom.TelecomManager;
import android.telecom.VideoProfile;
import android.telephony.TelephonyManager;

import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;

import com.mgxarnab.pulsedial.PulseDialApp;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.ContactItem;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.FocusModeRepository;
import android.widget.Toast;
import com.mgxarnab.pulsedial.util.FlashlightAlertManager;
import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;
import com.mgxarnab.pulsedial.util.VoiceAnnouncementEngine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class CallManager {

    public static final int PHASE_RINGING = 1;
    public static final int PHASE_DIALING = 2;
    public static final int PHASE_ACTIVE = 3;
    public static final int PHASE_HOLDING = 4;
    public static final int PHASE_DISCONNECTING = 5;
    public static final int PHASE_DISCONNECTED = 6;

    public static final int FAKE_DURATION_AFTER_VOICE = -1;

    public static class CallInfo {
        public final String callerName;
        public final String phoneNumber;
        public final int phase;
        public final long durationSeconds;
        public final boolean isConference;
        public final boolean canHold;
        public final boolean canMerge;
        public final boolean canSwap;
        public final boolean isHdAudio;

        public CallInfo(String callerName, String phoneNumber, int phase, long durationSeconds,
                        boolean isConference, boolean canHold, boolean canMerge, boolean canSwap, boolean isHdAudio) {
            this.callerName = callerName;
            this.phoneNumber = phoneNumber;
            this.phase = phase;
            this.durationSeconds = durationSeconds;
            this.isConference = isConference;
            this.canHold = canHold;
            this.canMerge = canMerge;
            this.canSwap = canSwap;
            this.isHdAudio = isHdAudio;
        }
    }

    public static class LastEndedCall {
        public final String callerName;
        public final String phoneNumber;
        public final long durationSeconds;
        public final long endedAtMs;

        public LastEndedCall(String callerName, String phoneNumber, long durationSeconds, long endedAtMs) {
            this.callerName = callerName;
            this.phoneNumber = phoneNumber;
            this.durationSeconds = durationSeconds;
            this.endedAtMs = endedAtMs;
        }
    }

    public static class CallUiSnapshot {
        public final CallInfo primary;
        public final CallInfo secondary;
        public final boolean isMuted;
        public final int activeAudioRoute;
        public final String activeAudioLabel;
        public final List<AudioRouteOption> audioOptions;
        public final boolean isRecording;
        public final boolean isPreviewMode;
        public final boolean isFakeCall;
        public final String modeVoiceBanner;
        public final CallingCard previewCard;

        public CallUiSnapshot(CallInfo primary, CallInfo secondary, boolean isMuted,
                              int activeAudioRoute, String activeAudioLabel,
                              List<AudioRouteOption> audioOptions, boolean isRecording,
                              boolean isPreviewMode, boolean isFakeCall,
                              String modeVoiceBanner, CallingCard previewCard) {
            this.primary = primary;
            this.secondary = secondary;
            this.isMuted = isMuted;
            this.activeAudioRoute = activeAudioRoute;
            this.activeAudioLabel = activeAudioLabel;
            this.audioOptions = audioOptions;
            this.isRecording = isRecording;
            this.isPreviewMode = isPreviewMode;
            this.isFakeCall = isFakeCall;
            this.modeVoiceBanner = modeVoiceBanner;
            this.previewCard = previewCard;
        }
    }

    public interface Listener {
        void onCallSnapshotChanged(CallUiSnapshot snapshot);
    }

    private static final CallManager INSTANCE = new CallManager();

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final List<Call> calls = new CopyOnWriteArrayList<>();
    private final Map<Call, Long> connectedAtMap = new ConcurrentHashMap<>();
    private final Map<Call, String> resolvedNameCache = new ConcurrentHashMap<>();
    private final Set<Call> wasEverRingingSet = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Call> inFlightNameLookups = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final CallRecorderManager recorderManager = new CallRecorderManager();

    private volatile PulseInCallService service;
    private volatile Context appContextRef;
    private boolean muted = false;
    private int activeAudioRoute = AudioRouteOption.ROUTE_EARPIECE;
    private String activeAudioLabel = "Earpiece";
    private List<AudioRouteOption> audioOptions = new ArrayList<>();
    private volatile boolean inCallUiVisible = false;

    private volatile boolean previewMode = false;
    private volatile boolean fakeCallMode = false;
    private String previewName = "";
    private String previewNumber = "";
    private int previewPhase = PHASE_RINGING;
    private long previewConnectedAt = 0L;
    private int fakeMaxDurationSec = FAKE_DURATION_AFTER_VOICE;
    private String fakeVoiceScript = "";
    private String fakeVoiceAudioUri = "";
    private CallingCard previewCard = null;
    private MediaPlayer fakeRingPlayer = null;
    private Vibrator fakeVibrator = null;
    private Ringtone fakeRingtone = null;
    private Runnable fakeRingTimeoutTask = null;
    private Runnable fakeAutoHangupTask = null;

    private Runnable pendingFocusAutoAnswerTask = null;
    private Runnable pendingFocusSpeechTask = null;
    private Runnable pendingFocusDisconnectTask = null;
    private Runnable pendingStopDtmfTask = null;
    private Runnable pendingCallerAnnounceTask = null;
    private Call pendingFocusCall = null;
    private FocusModeRepository.FocusModeItem pendingFocusModeItem = null;
    private boolean focusAnnouncementActive = false;
    private String modeVoiceBanner = "";

    private CallUiSnapshot lastSnapshot = null;
    private volatile LastEndedCall pendingPostCallSummary = null;
    private boolean tickerRunning = false;

    private final Runnable durationTicker = new Runnable() {
        @Override
        public void run() {
            if (!tickerRunning) return;
            if (!calls.isEmpty() || previewMode) {
                publishSnapshot(service, false);
                AppExecutors.mainDelayed(this, 1000L);
            } else {
                tickerRunning = false;
            }
        }
    };

    private final Call.Callback callCallback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            if (state == Call.STATE_RINGING) {
                wasEverRingingSet.add(call);
                PulseInCallService svc = service;
                if (svc != null && !inCallUiVisible) {
                    svc.launchCallScreenWithWatchdog(true);
                }
            }
            if (state == Call.STATE_ACTIVE) {
                FlashlightAlertManager.stop(service);
                cancelCallerAnnouncer();
            }
            if (state == Call.STATE_ACTIVE && !connectedAtMap.containsKey(call)) {
                connectedAtMap.put(call, System.currentTimeMillis());
                wasEverRingingSet.remove(call);
                PulseInCallService svc = service;
                String num = extractNumber(call);

                if (svc != null && svc.getApplicationContext() instanceof PulseDialApp && !num.isEmpty()) {
                    CallingCard card = ((PulseDialApp) svc.getApplicationContext())
                            .getCallingCardRepository().resolveCardForNumber(num);
                    if (card != null && card.autoSpeaker
                            && activeAudioRoute != AudioRouteOption.ROUTE_BLUETOOTH
                            && activeAudioRoute != AudioRouteOption.ROUTE_WIRED_HEADSET
                            && activeAudioRoute != AudioRouteOption.ROUTE_SPEAKER) {
                        toggleSpeakerQuick();
                    }
                }

                if (svc != null && DialerSettings.isAutoRecordUnknown(svc) && !recorderManager.isRecording()) {
                    final Context appCtx = svc.getApplicationContext();
                    AppExecutors.io(() -> {
                        String knownName = DevicePhoneRepository.lookupContactName(appCtx, num);
                        if (knownName == null || knownName.trim().isEmpty()) {
                            AppExecutors.main(() -> {
                                PulseInCallService activeSvc = service;
                                if (activeSvc != null && getCallStateCompat(call) == Call.STATE_ACTIVE && !recorderManager.isRecording()) {
                                    activeSvc.promoteMicrophoneForRecording(true);
                                    CallRecorderManager.RecordResult res = recorderManager.startRecording(
                                            activeSvc, num.isEmpty() ? "Unknown" : num
                                    );
                                    if (!res.started) {
                                        activeSvc.promoteMicrophoneForRecording(false);
                                    }
                                    publishSnapshot(activeSvc, true);
                                }
                            });
                        }
                    });
                }

                if (pendingFocusCall == call && focusAnnouncementActive && svc != null && pendingFocusModeItem != null) {
                    runFocusModeVoiceAnnouncement(svc, call, pendingFocusModeItem);
                }
            }
            if (state == Call.STATE_DISCONNECTED) {
                FlashlightAlertManager.stop(service);
                Long startedAt = connectedAtMap.get(call);
                long dur = (startedAt != null && startedAt > 0L) ? (System.currentTimeMillis() - startedAt) / 1000L : 0L;
                String num = extractNumber(call);
                String cachedLabel = resolvedNameCache.get(call);
                if (!num.isEmpty()) {
                    String initialLabel = (cachedLabel != null && !cachedLabel.trim().isEmpty()) ? cachedLabel.trim() : num;
                    long endedNow = System.currentTimeMillis();
                    pendingPostCallSummary = new LastEndedCall(initialLabel, num, dur, endedNow);
                    if (cachedLabel == null && appContextRef != null) {
                        final Context appCtx = appContextRef;
                        AppExecutors.io(() -> {
                            String resolved = DevicePhoneRepository.lookupContactName(appCtx, num);
                            if (resolved != null && !resolved.trim().isEmpty()) {
                                LastEndedCall cur = pendingPostCallSummary;
                                if (cur != null && cur.endedAtMs == endedNow) {
                                    pendingPostCallSummary = new LastEndedCall(resolved.trim(), num, dur, endedNow);
                                }
                            }
                        });
                    }
                }
                cancelCallerAnnouncer();
                cancelPendingFocusAutoAnswer();
                if (pendingFocusCall == call) {
                    stopFocusVoiceAnnouncement();
                }
                PulseInCallService svc = service;
                if (svc != null && wasEverRingingSet.remove(call)) {
                    DisconnectCause dc = call.getDetails() != null ? call.getDetails().getDisconnectCause() : null;
                    int code = dc != null ? dc.getCode() : DisconnectCause.UNKNOWN;
                    if (code != DisconnectCause.REJECTED && code != DisconnectCause.LOCAL) {
                        if (cachedLabel != null && !cachedLabel.trim().isEmpty()) {
                            CallNotificationManager.showMissedCallNotification(svc, cachedLabel.trim(), num);
                        } else {
                            final Context appCtx = svc.getApplicationContext();
                            AppExecutors.io(() -> {
                                String resolved = DevicePhoneRepository.lookupContactName(appCtx, num);
                                String label = (resolved != null && !resolved.trim().isEmpty()) ? resolved.trim() : num;
                                AppExecutors.main(() -> CallNotificationManager.showMissedCallNotification(appCtx, label, num));
                            });
                        }
                    }
                }
            }
            publishSnapshot(service, true);
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {

            publishSnapshot(service, getCallStateCompat(call) != Call.STATE_RINGING);
        }

        @Override
        public void onChildrenChanged(Call call, List<Call> children) {
            publishSnapshot(service, true);
        }
    };

    private CallManager() {
        rebuildDefaultAudioOptions();
    }

    public static CallManager getInstance() {
        return INSTANCE;
    }

    public void addListener(Listener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
        listener.onCallSnapshotChanged(lastSnapshot);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public LastEndedCall consumePendingPostCallSummary() {
        LastEndedCall out = pendingPostCallSummary;
        pendingPostCallSummary = null;
        if (out != null && (System.currentTimeMillis() - out.endedAtMs) > 25_000L) {
            return null;
        }
        return out;
    }

    public boolean hasLiveRingingOrActiveCall() {
        if (previewMode) return true;
        for (Call c : calls) {
            int s = getCallStateCompat(c);
            if (s != Call.STATE_DISCONNECTED && s != Call.STATE_DISCONNECTING) return true;
        }
        return false;
    }

    public void forceRefreshNotification() {
        PulseInCallService svc = service;
        if (!previewMode && svc != null && !calls.isEmpty()) {
            publishSnapshot(svc, true);
        }
    }

    public void onMuteStateChanged(boolean isMuted) {
        if (this.muted != isMuted) {
            this.muted = isMuted;
            publishSnapshot(service, true);
        }
    }

    public boolean isFakeCallRunning() {
        return previewMode && fakeCallMode;
    }

    @SuppressLint("MissingPermission")
    @SuppressWarnings("deprecation")
    public boolean isRealCallInProgress(Context context) {
        for (Call c : calls) {
            int s = getCallStateCompat(c);
            if (s != Call.STATE_DISCONNECTED) return true;
        }
        Context ctx = context != null ? context.getApplicationContext() : appContextRef;
        if (ctx == null) return false;

        boolean hasPhoneState = DevicePhoneRepository.hasPermission(ctx, Manifest.permission.READ_PHONE_STATE);
        if (hasPhoneState) {
            try {
                TelecomManager tm = (TelecomManager) ctx.getSystemService(Context.TELECOM_SERVICE);
                if (tm != null && tm.isInCall()) return true;
            } catch (Exception ignored) {
            }
            try {
                TelephonyManager telephony = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
                if (telephony != null && telephony.getCallState() != TelephonyManager.CALL_STATE_IDLE) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int mode = am.getMode();
                if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_RINGTONE) {
                    return true;
                }

                if (mode == AudioManager.MODE_IN_COMMUNICATION && !isFakeCallRunning()) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    public synchronized void abortFakeCallForRealCall(Context context) {
        Context ctx = context != null ? context.getApplicationContext() : appContextRef;
        if (ctx != null) {
            FakeCallReceiver.cancelPendingAlarmOnly(ctx);
            FakeCallService.stopServiceNow(ctx);
        }
        boolean wasFakeOrPreview = previewMode || fakeCallMode;
        if (wasFakeOrPreview) {
            stopFakeCallMedia();
            previewMode = false;
            fakeCallMode = false;
            previewCard = null;
            modeVoiceBanner = "";
            if (calls.isEmpty()) {
                stopTicker();
                lastSnapshot = null;
                notifyListeners(null);
            }
        }
    }

    public CallUiSnapshot getCurrentSnapshot() {
        return lastSnapshot;
    }

    public long getPrimaryActiveStartMs() {
        Call primary = getPrimaryCall();
        if (primary == null) return 0L;
        Long ts = connectedAtMap.get(primary);
        return ts != null ? ts : 0L;
    }

    public long getFakeConnectedTimestampMs() {
        return previewConnectedAt;
    }

    public boolean isInCallUiVisible() {
        return inCallUiVisible;
    }

    public void setInCallUiVisible(boolean visible) {
        boolean changed = (this.inCallUiVisible != visible);
        this.inCallUiVisible = visible;
        if (changed && !previewMode && service != null && !calls.isEmpty()) {
            publishSnapshot(service, true);
        } else if (changed && fakeCallMode && appContextRef != null) {

            FakeCallService.refreshFakeNotification(appContextRef);
        }
    }

    public void attachService(PulseInCallService inCallService) {
        this.service = inCallService;
        if (inCallService != null) this.appContextRef = inCallService.getApplicationContext();
    }

    public void detachService(PulseInCallService inCallService) {
        if (this.service == inCallService) this.service = null;
    }

    public boolean onCallAdded(Context context, Call call) {
        this.appContextRef = context.getApplicationContext();
        FakeCallReceiver.cancelPendingAlarmOnly(appContextRef);
        FakeCallService.stopServiceNow(appContextRef);
        stopFakeCallMedia();
        previewMode = false;
        fakeCallMode = false;
        previewCard = null;

        String rawNumber = extractNumber(call);
        if (getCallStateCompat(call) == Call.STATE_RINGING && context.getApplicationContext() instanceof PulseDialApp) {
            PulseDialApp app = (PulseDialApp) context.getApplicationContext();
            if (app.getBlockedNumbersRepository().shouldBlockIncoming(rawNumber)) {
                try { call.reject(false, null); } catch (Exception ignored) {}
                return false;
            }
            wasEverRingingSet.add(call);
            if (DialerSettings.isFlashOnRingEnabled(context)) FlashlightAlertManager.start(context);
            maybeScheduleCallerAnnouncer(context, call, rawNumber);
            maybeScheduleFocusAutoAnswer(context, call, rawNumber);
        }

        if (!calls.contains(call)) {
            calls.add(call);
            call.registerCallback(callCallback);
        }
        if (getCallStateCompat(call) == Call.STATE_ACTIVE && !connectedAtMap.containsKey(call)) {
            connectedAtMap.put(call, System.currentTimeMillis());
        }
        startTicker();
        publishSnapshot(context, true);
        return true;
    }

    public void onCallRemoved(Context context, Call call) {
        try { call.unregisterCallback(callCallback); } catch (Exception ignored) {}
        calls.remove(call);
        connectedAtMap.remove(call);
        resolvedNameCache.remove(call);
        inFlightNameLookups.remove(call);
        wasEverRingingSet.remove(call);
        if (pendingFocusCall == call) {
            cancelPendingFocusAutoAnswer();
            stopFocusVoiceAnnouncement();
        }
        if (calls.isEmpty()) {
            FlashlightAlertManager.stop(context);
            stopRecording();
            stopTicker();
            cancelPendingDtmfStop();
            muted = false;
            activeAudioRoute = AudioRouteOption.ROUTE_EARPIECE;
            activeAudioLabel = "Earpiece";
            rebuildDefaultAudioOptions();
            try {
                Context ctx = context != null ? context : appContextRef;
                if (ctx != null) {
                    AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                    if (am != null) am.setMicrophoneMute(false);
                }
            } catch (Exception ignored) {
            }
            PulseInCallService svc = service;
            if (svc != null) svc.stopCallForegroundAndClear();
            else CallNotificationManager.cancelCallNotifications(context);
        }
        publishSnapshot(context, true);
    }

    private void maybeScheduleFocusAutoAnswer(Context context, Call call, String rawNumber) {
        cancelPendingFocusAutoAnswer();
        if (!(context.getApplicationContext() instanceof PulseDialApp)) return;
        PulseDialApp app = (PulseDialApp) context.getApplicationContext();
        FocusModeRepository.FocusModeItem activeMode = app.getFocusModeRepository().getActiveMode();
        if (activeMode == null || !DialerSettings.isFocusAutoAnswerVoiceEnabled(context)) return;
        if (!calls.isEmpty()) return;

        final boolean allowFavs = DialerSettings.isFocusAllowFavourites(context);
        final int delaySec = DialerSettings.getFocusAutoAnswerDelaySec(context);
        AppExecutors.io(() -> {
            if (allowFavs && isFavouriteContact(context, rawNumber)) return;
            AppExecutors.main(() -> {
                if (getCallStateCompat(call) != Call.STATE_RINGING) return;
                pendingFocusCall = call;
                pendingFocusModeItem = activeMode;
                pendingFocusAutoAnswerTask = () -> {
                    if (getCallStateCompat(call) == Call.STATE_RINGING) {
                        focusAnnouncementActive = true;
                        modeVoiceBanner = "Auto-answering (" + activeMode.name + " mode)...";
                        publishSnapshot(service, false);
                        try {
                            call.answer(VideoProfile.STATE_AUDIO_ONLY);
                        } catch (Exception ignored) {
                            focusAnnouncementActive = false;
                            modeVoiceBanner = "";
                        }
                    }
                };
                AppExecutors.mainDelayed(pendingFocusAutoAnswerTask, delaySec * 1000L);
            });
        });
    }

    private void runFocusModeVoiceAnnouncement(Context context, Call call, FocusModeRepository.FocusModeItem mode) {
        modeVoiceBanner = "Speaking " + mode.name + " mode message...";

        muted = false;
        PulseInCallService svc = service;
        if (svc != null) {
            try { svc.setMuted(false); } catch (Exception ignored) {}
        }
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.setMicrophoneMute(false);
        } catch (Exception ignored) {}

        publishSnapshot(service, false);

        AudioRouteOption speakerOpt = new AudioRouteOption(AudioRouteOption.ROUTE_SPEAKER, "Speaker", true, null, null);
        for (AudioRouteOption o : audioOptions) {
            if (o.isSpeaker()) { speakerOpt = o; break; }
        }
        selectAudioRoute(speakerOpt);
        applyAudioManagerSpeakerFallback(context, AudioRouteOption.ROUTE_SPEAKER);

        if (pendingFocusSpeechTask != null) AppExecutors.removeMainCallbacks(pendingFocusSpeechTask);
        pendingFocusSpeechTask = () -> {
            pendingFocusSpeechTask = null;
            if (!focusAnnouncementActive || getCallStateCompat(call) != Call.STATE_ACTIVE) return;
            applyAudioManagerSpeakerFallback(context, AudioRouteOption.ROUTE_SPEAKER);
            VoiceAnnouncementEngine.CompletionCallback finishAndAutoEnd = (didSpeak, errReason) -> {
                if (!focusAnnouncementActive) return;
                focusAnnouncementActive = false;
                modeVoiceBanner = "";
                if (DialerSettings.isFocusAutoSmsEnabled(context) && !mode.script.isEmpty()) {
                    String num = extractNumber(call);
                    if (!num.isEmpty()) DevicePhoneRepository.sendQuickReplySms(context, num, mode.script);
                }

                if (pendingFocusDisconnectTask != null) AppExecutors.removeMainCallbacks(pendingFocusDisconnectTask);
                pendingFocusDisconnectTask = () -> {
                    pendingFocusDisconnectTask = null;
                    if (getCallStateCompat(call) == Call.STATE_ACTIVE) {
                        try { call.disconnect(); } catch (Exception ignored) {}
                    }
                };
                AppExecutors.mainDelayed(pendingFocusDisconnectTask, 800L);
            };

            if (mode.hasRecordedAudio()) {
                VoiceAnnouncementEngine.playAudioFileOrUri(
                        context, mode.recordedAudioPath, VoiceAnnouncementEngine.ROUTE_CALL_SPEAKER_BRIDGE, finishAndAutoEnd
                );
            } else {
                VoiceAnnouncementEngine.speakText(
                        context, mode.script, VoiceAnnouncementEngine.ROUTE_CALL_SPEAKER_BRIDGE, finishAndAutoEnd
                );
            }
        };
        AppExecutors.mainDelayed(pendingFocusSpeechTask, 1100L);
    }

    private void maybeScheduleCallerAnnouncer(Context context, Call call, String rawNumber) {
        cancelCallerAnnouncer();
        if (!DialerSettings.isAnnounceCallerNameEnabled(context)) return;
        if (!calls.isEmpty()) return;
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        } catch (Exception ignored) {
        }
        final Context appCtx = context.getApplicationContext();
        pendingCallerAnnounceTask = () -> {
            if (getCallStateCompat(call) != Call.STATE_RINGING) return;
            AppExecutors.io(() -> {
                String contactName = (rawNumber != null && !rawNumber.trim().isEmpty())
                        ? DevicePhoneRepository.lookupContactName(appCtx, rawNumber) : null;
                String spokenName = (contactName != null && !contactName.trim().isEmpty())
                        ? contactName.trim()
                        : ((rawNumber == null || rawNumber.trim().isEmpty()) ? "a private number" : "an unknown caller");
                AppExecutors.main(() -> {
                    if (getCallStateCompat(call) == Call.STATE_RINGING && !focusAnnouncementActive) {
                        VoiceAnnouncementEngine.speakText(appCtx, "Incoming call from " + spokenName, false, null);
                    }
                });
            });
        };
        AppExecutors.mainDelayed(pendingCallerAnnounceTask, 1100L);
    }

    private void cancelCallerAnnouncer() {
        if (pendingCallerAnnounceTask != null) {
            AppExecutors.removeMainCallbacks(pendingCallerAnnounceTask);
            pendingCallerAnnounceTask = null;
        }
    }

    private void cancelPendingFocusAutoAnswer() {
        if (pendingFocusAutoAnswerTask != null) {
            AppExecutors.removeMainCallbacks(pendingFocusAutoAnswerTask);
            pendingFocusAutoAnswerTask = null;
        }
    }

    private void stopFocusVoiceAnnouncement() {
        focusAnnouncementActive = false;
        pendingFocusCall = null;
        pendingFocusModeItem = null;
        modeVoiceBanner = "";
        if (pendingFocusSpeechTask != null) {
            AppExecutors.removeMainCallbacks(pendingFocusSpeechTask);
            pendingFocusSpeechTask = null;
        }
        if (pendingFocusDisconnectTask != null) {
            AppExecutors.removeMainCallbacks(pendingFocusDisconnectTask);
            pendingFocusDisconnectTask = null;
        }
        VoiceAnnouncementEngine.stop();
    }

    private static boolean isFavouriteContact(Context context, String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return false;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        for (ContactItem c : DevicePhoneRepository.loadContacts(context)) {
            if (c.starred && CallingCard.normalizePhoneKey(c.number).equals(key)) return true;
        }
        return false;
    }

    public synchronized boolean startFakeIncomingCall(
            Context context,
            String name,
            String number,
            CallingCard card,
            int maxDurationSec,
            String voiceScript,
            String voiceAudioUri
    ) {
        Context appCtx = context != null ? context.getApplicationContext() : appContextRef;
        this.appContextRef = appCtx;

        if (isRealCallInProgress(appCtx)) {
            if (appCtx != null) FakeCallReceiver.cancelPendingAlarmOnly(appCtx);
            return false;
        }

        if (isFakeCallRunning()) {
            return false;
        }

        if (appCtx != null) {
            FakeCallReceiver.cancelPendingAlarmOnly(appCtx);
        }
        stopFakeCallMedia();
        previewMode = true;
        fakeCallMode = true;
        previewName = (name == null || name.trim().isEmpty()) ? "Incoming Caller" : name.trim();
        previewNumber = PhoneNumberInputFilter.normalizeOrDefault(number);
        previewCard = card != null ? card.copy() : new CallingCard();
        previewPhase = PHASE_RINGING;
        previewConnectedAt = 0L;
        fakeMaxDurationSec = maxDurationSec;
        fakeVoiceScript = voiceScript == null ? "" : voiceScript.trim();
        fakeVoiceAudioUri = voiceAudioUri == null ? "" : voiceAudioUri.trim();
        modeVoiceBanner = "";
        muted = false;
        activeAudioRoute = AudioRouteOption.ROUTE_EARPIECE;
        activeAudioLabel = "Earpiece";
        rebuildDefaultAudioOptions();

        if (appCtx != null) {
            startFakeRingtone(appCtx);
            if (DialerSettings.isFlashOnRingEnabled(appCtx)) FlashlightAlertManager.start(appCtx);
        }
        startTicker();
        publishSnapshot(null, false);
        return true;
    }

    public synchronized boolean startPreviewCall(String name, String number, CallingCard card, boolean outgoing) {
        if (isRealCallInProgress(appContextRef) || isFakeCallRunning()) {
            return false;
        }
        stopFakeCallMedia();
        previewMode = true;
        fakeCallMode = false;
        previewName = (name == null || name.trim().isEmpty()) ? "Arnab" : name;
        previewNumber = PhoneNumberInputFilter.normalizeOrDefault(number);
        previewCard = card != null ? card.copy() : new CallingCard();
        previewPhase = outgoing ? PHASE_DIALING : PHASE_RINGING;
        previewConnectedAt = 0L;
        fakeMaxDurationSec = 0;
        fakeVoiceScript = "";
        fakeVoiceAudioUri = "";
        modeVoiceBanner = "";
        muted = false;
        activeAudioRoute = AudioRouteOption.ROUTE_EARPIECE;
        activeAudioLabel = "Earpiece";
        rebuildDefaultAudioOptions();
        startTicker();
        publishSnapshot(null, false);
        return true;
    }

    private void startFakeRingtone(Context context) {
        stopFakeRingtone();
        Context appCtx = context.getApplicationContext();

        int ringerMode = AudioManager.RINGER_MODE_NORMAL;
        try {
            AudioManager am = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) ringerMode = am.getRingerMode();
        } catch (Exception ignored) {
        }

        if (ringerMode == AudioManager.RINGER_MODE_NORMAL || ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            startFakeRingingVibration(appCtx);
        }

        if (ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            Uri ringUri = RingtoneManager.getActualDefaultRingtoneUri(appCtx, RingtoneManager.TYPE_RINGTONE);
            if (ringUri == null) ringUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            if (ringUri != null) {
                boolean startedLocal = false;
                MediaPlayer mp = null;
                try {
                    mp = new MediaPlayer();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        mp.setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build());
                    }
                    mp.setDataSource(appCtx, ringUri);
                    mp.setLooping(true);
                    mp.prepare();
                    mp.start();
                    fakeRingPlayer = mp;
                    startedLocal = true;
                } catch (Exception ignored) {
                    if (mp != null && mp != fakeRingPlayer) {
                        try { mp.reset(); } catch (Exception ignored2) {}
                        try { mp.release(); } catch (Exception ignored2) {}
                    }
                    releaseFakeMediaPlayer();
                }

                if (!startedLocal) {
                    try {
                        fakeRingtone = RingtoneManager.getRingtone(appCtx, ringUri);
                        if (fakeRingtone != null) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                fakeRingtone.setAudioAttributes(new AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                        .build());
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) fakeRingtone.setLooping(true);
                            fakeRingtone.play();
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        fakeRingTimeoutTask = () -> {
            if (previewMode && fakeCallMode && previewPhase == PHASE_RINGING) {
                declineOrHangUpPrimary();
            }
        };
        AppExecutors.mainDelayed(fakeRingTimeoutTask, 35_000L);
    }

    private void startFakeRingingVibration(Context appCtx) {
        stopFakeRingingVibration();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) fakeVibrator = vm.getDefaultVibrator();
            } else {
                @SuppressWarnings("deprecation")
                Vibrator v = (Vibrator) appCtx.getSystemService(Context.VIBRATOR_SERVICE);
                fakeVibrator = v;
            }
            if (fakeVibrator != null && fakeVibrator.hasVibrator()) {
                long[] pattern = new long[]{0L, 650L, 850L};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    fakeVibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                } else {
                    @SuppressWarnings("deprecation")
                    int repeat = 0;
                    fakeVibrator.vibrate(pattern, repeat);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void stopFakeRingingVibration() {
        if (fakeVibrator != null) {
            try { fakeVibrator.cancel(); } catch (Exception ignored) {}
            fakeVibrator = null;
        }
    }

    private void releaseFakeMediaPlayer() {
        if (fakeRingPlayer != null) {
            try { if (fakeRingPlayer.isPlaying()) fakeRingPlayer.stop(); } catch (Exception ignored) {}
            try { fakeRingPlayer.reset(); } catch (Exception ignored) {}
            try { fakeRingPlayer.release(); } catch (Exception ignored) {}
            fakeRingPlayer = null;
        }
    }

    public synchronized void stopFakeRingtone() {
        FlashlightAlertManager.stop(appContextRef);
        stopFakeRingingVibration();
        if (fakeRingTimeoutTask != null) {
            AppExecutors.removeMainCallbacks(fakeRingTimeoutTask);
            fakeRingTimeoutTask = null;
        }
        releaseFakeMediaPlayer();
        if (fakeRingtone != null) {
            try { fakeRingtone.stop(); } catch (Exception ignored) {}
            fakeRingtone = null;
        }
    }

    private void stopFakeCallMedia() {
        stopFakeRingtone();
        VoiceAnnouncementEngine.stop();
        if (fakeAutoHangupTask != null) {
            AppExecutors.removeMainCallbacks(fakeAutoHangupTask);
            fakeAutoHangupTask = null;
        }
    }

    @SuppressLint("MissingPermission")
    public void onCallAudioStateChanged(CallAudioState state) {
        if (state == null) return;
        muted = state.isMuted();
        int route = state.getRoute();
        activeAudioRoute = route;
        activeAudioLabel = routeName(route);

        List<AudioRouteOption> opts = new ArrayList<>();
        int mask = state.getSupportedRouteMask();
        if ((mask & CallAudioState.ROUTE_EARPIECE) != 0) opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_EARPIECE, "Earpiece", route == CallAudioState.ROUTE_EARPIECE, null, null));
        if ((mask & CallAudioState.ROUTE_WIRED_HEADSET) != 0) opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_WIRED_HEADSET, "Headset", route == CallAudioState.ROUTE_WIRED_HEADSET, null, null));
        if ((mask & CallAudioState.ROUTE_SPEAKER) != 0) opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_SPEAKER, "Speaker", route == CallAudioState.ROUTE_SPEAKER, null, null));
        if ((mask & CallAudioState.ROUTE_BLUETOOTH) != 0) {
            boolean addedBtDevice = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    Collection<BluetoothDevice> btDevices = state.getSupportedBluetoothDevices();
                    BluetoothDevice activeBt = state.getActiveBluetoothDevice();
                    if (btDevices != null && !btDevices.isEmpty()) {
                        for (BluetoothDevice dev : btDevices) {
                            String name = null;
                            try { name = dev.getName(); } catch (SecurityException ignored) {}
                            if (name == null || name.isEmpty()) name = "Bluetooth";
                            boolean isAct = (route == CallAudioState.ROUTE_BLUETOOTH) && dev.equals(activeBt);
                            if (isAct) activeAudioLabel = name;
                            opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_BLUETOOTH, name, isAct, dev, null));
                            addedBtDevice = true;
                        }
                    }
                } catch (Exception ignored) {}
            }
            if (!addedBtDevice) opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_BLUETOOTH, "Bluetooth", route == CallAudioState.ROUTE_BLUETOOTH, null, null));
        }
        if (!opts.isEmpty()) audioOptions = opts;
        publishSnapshot(service, true);
    }

    public void onCallEndpointsUpdated(Object activeEndpointObj, List<?> availableEndpoints) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return;
        CallEndpoint activeEp = (activeEndpointObj instanceof CallEndpoint) ? (CallEndpoint) activeEndpointObj : null;
        if (activeEp != null) {
            activeAudioRoute = endpointTypeToMask(activeEp.getEndpointType());
            CharSequence epName = activeEp.getEndpointName();
            activeAudioLabel = (epName != null && epName.length() > 0) ? epName.toString() : routeName(activeAudioRoute);
        }
        if (availableEndpoints != null && !availableEndpoints.isEmpty()) {
            List<AudioRouteOption> opts = new ArrayList<>();
            for (Object item : availableEndpoints) {
                if (!(item instanceof CallEndpoint)) continue;
                CallEndpoint ep = (CallEndpoint) item;
                int mask = endpointTypeToMask(ep.getEndpointType());
                String name = ep.getEndpointName() != null && ep.getEndpointName().length() > 0 ? ep.getEndpointName().toString() : routeName(mask);
                boolean isAct = activeEp != null && ep.getIdentifier().equals(activeEp.getIdentifier());
                opts.add(new AudioRouteOption(mask, name, isAct, null, ep));
            }
            if (!opts.isEmpty()) audioOptions = opts;
        }
        publishSnapshot(service, true);
    }

    public void answerPrimary() {
        if (previewMode) {
            stopFakeRingtone();
            previewPhase = PHASE_ACTIVE;
            previewConnectedAt = System.currentTimeMillis();
            publishSnapshot(null, false);
            if (fakeCallMode && appContextRef != null) {
                FakeCallService.refreshFakeNotification(appContextRef);
            }

            if (fakeCallMode && appContextRef != null) {
                boolean hasVoice = !fakeVoiceAudioUri.isEmpty() || !fakeVoiceScript.isEmpty();
                VoiceAnnouncementEngine.CompletionCallback onVoiceDone = (didSpeak, errReason) -> {
                    if (!didSpeak) {
                        if (errReason != null && !errReason.isEmpty() && appContextRef != null) {
                            Toast.makeText(appContextRef, errReason, Toast.LENGTH_LONG).show();
                        }

                        return;
                    }
                    if (previewMode && fakeCallMode && previewPhase == PHASE_ACTIVE
                            && fakeMaxDurationSec == FAKE_DURATION_AFTER_VOICE) {
                        if (fakeAutoHangupTask != null) AppExecutors.removeMainCallbacks(fakeAutoHangupTask);
                        fakeAutoHangupTask = () -> {
                            if (previewMode && fakeCallMode && previewPhase == PHASE_ACTIVE) {
                                declineOrHangUpPrimary();
                            }
                        };
                        AppExecutors.mainDelayed(fakeAutoHangupTask, 900L);
                    }
                };
                if (!fakeVoiceAudioUri.isEmpty()) {
                    VoiceAnnouncementEngine.playAudioFileOrUri(appContextRef, fakeVoiceAudioUri, true, onVoiceDone);
                } else if (!fakeVoiceScript.isEmpty()) {
                    VoiceAnnouncementEngine.speakText(appContextRef, fakeVoiceScript, true, onVoiceDone);
                }
                if (fakeMaxDurationSec > 0) {
                    fakeAutoHangupTask = () -> {
                        if (previewMode && fakeCallMode && previewPhase == PHASE_ACTIVE) {
                            declineOrHangUpPrimary();
                        }
                    };
                    AppExecutors.mainDelayed(fakeAutoHangupTask, fakeMaxDurationSec * 1000L);
                } else if (!hasVoice && fakeMaxDurationSec == FAKE_DURATION_AFTER_VOICE) {

                    fakeAutoHangupTask = () -> {
                        if (previewMode && fakeCallMode && previewPhase == PHASE_ACTIVE) declineOrHangUpPrimary();
                    };
                    AppExecutors.mainDelayed(fakeAutoHangupTask, 30_000L);
                }
            }
            return;
        }

        cancelPendingFocusAutoAnswer();
        focusAnnouncementActive = false;
        modeVoiceBanner = "";

        Call ringing = findRingingCall();
        if (ringing != null) {
            Call active = findActiveCall();
            if (active != null && active != ringing) {
                try { active.hold(); } catch (Exception ignored) {}
            }
            try { ringing.answer(VideoProfile.STATE_AUDIO_ONLY); } catch (Exception ignored) {}
        }
    }

    public void answerSecondaryAndHoldPrimary() {
        Call secondary = getSecondaryCall();
        Call primary = getPrimaryCall();
        if (secondary == null) return;
        int secState = getCallStateCompat(secondary);
        if (secState == Call.STATE_RINGING) {
            if (primary != null && getCallStateCompat(primary) == Call.STATE_ACTIVE) {
                try { primary.hold(); } catch (Exception ignored) {}
            }
            try { secondary.answer(VideoProfile.STATE_AUDIO_ONLY); } catch (Exception ignored) {}
        } else {
            swapCalls();
        }
    }

    public void declineSecondary() {
        Call secondary = getSecondaryCall();
        if (secondary == null) return;
        try {
            if (getCallStateCompat(secondary) == Call.STATE_RINGING) secondary.reject(false, null);
            else secondary.disconnect();
        } catch (Exception ignored) {}
    }

    public void declineOrHangUpPrimary() {
        if (previewMode) {
            stopFakeCallMedia();
            if (appContextRef != null) FakeCallService.stopServiceNow(appContextRef);
            previewMode = false;
            fakeCallMode = false;
            previewCard = null;
            modeVoiceBanner = "";
            stopRecording();
            stopTicker();
            lastSnapshot = null;
            notifyListeners(null);
            return;
        }
        cancelPendingFocusAutoAnswer();
        stopFocusVoiceAnnouncement();
        Call primary = getPrimaryCall();
        if (primary == null) {
            PulseInCallService svc = service;
            if (svc != null) svc.stopCallForegroundAndClear();
            return;
        }
        wasEverRingingSet.remove(primary);
        try {
            if (getCallStateCompat(primary) == Call.STATE_RINGING) primary.reject(false, null);
            else primary.disconnect();
        } catch (Exception ignored) {}
    }

    public void toggleMute() {
        muted = !muted;
        PulseInCallService svc = service;
        if (!previewMode) {
            if (svc != null) {
                try { svc.setMuted(muted); } catch (Exception ignored) {}
            }

            Context ctx = svc != null ? svc : appContextRef;
            if (ctx != null) {
                try {
                    AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                    if (am != null) am.setMicrophoneMute(muted);
                } catch (Exception ignored) {}
            }
        } else if (fakeCallMode) {
            VoiceAnnouncementEngine.setFakeMute(muted);
            if (appContextRef != null) FakeCallService.refreshFakeNotification(appContextRef);
        }
        publishSnapshot(svc, true);
    }

    public void selectAudioRoute(AudioRouteOption option) {
        if (option == null) return;
        activeAudioRoute = option.routeMask;
        activeAudioLabel = option.label;

        List<AudioRouteOption> updated = new ArrayList<>();
        for (AudioRouteOption o : audioOptions) {
            boolean match = (option.callEndpointObj != null && option.callEndpointObj.equals(o.callEndpointObj))
                    || (option.callEndpointObj == null && o.routeMask == option.routeMask);
            updated.add(new AudioRouteOption(o.routeMask, o.label, match, o.bluetoothDevice, o.callEndpointObj));
        }
        if (!updated.isEmpty()) audioOptions = updated;

        PulseInCallService svc = service;
        if (!previewMode && svc != null) {
            boolean requestedViaApi34 = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                CallEndpoint targetEp = (option.callEndpointObj instanceof CallEndpoint)
                        ? (CallEndpoint) option.callEndpointObj
                        : findCachedEndpointForMask(svc, option.routeMask);
                if (targetEp != null) {
                    requestedViaApi34 = Api34EndpointHelper.requestChange(svc, targetEp, option.routeMask);
                }
            }
            if (!requestedViaApi34) {
                applyLegacyRouteAndAudioManager(svc, option);
            }
        } else if (!previewMode && appContextRef != null) {
            applyAudioManagerSpeakerFallback(appContextRef, option.routeMask);
        } else if (fakeCallMode && appContextRef != null) {
            VoiceAnnouncementEngine.updateLiveFakeSpeakerRoute(appContextRef, option.isSpeaker());
            FakeCallService.refreshFakeNotification(appContextRef);
        }
        publishSnapshot(svc, true);
    }

    public void toggleSpeakerQuick() {
        boolean nextSpeaker = activeAudioRoute != AudioRouteOption.ROUTE_SPEAKER;
        if (nextSpeaker) {
            for (AudioRouteOption o : audioOptions) {
                if (o.routeMask == AudioRouteOption.ROUTE_SPEAKER) { selectAudioRoute(o); return; }
            }
            selectAudioRoute(new AudioRouteOption(AudioRouteOption.ROUTE_SPEAKER, "Speaker", true, null, null));
        } else {

            for (AudioRouteOption o : audioOptions) {
                if (o.routeMask == AudioRouteOption.ROUTE_WIRED_HEADSET) { selectAudioRoute(o); return; }
            }
            for (AudioRouteOption o : audioOptions) {
                if (o.routeMask == AudioRouteOption.ROUTE_EARPIECE) { selectAudioRoute(o); return; }
            }
            selectAudioRoute(new AudioRouteOption(AudioRouteOption.ROUTE_EARPIECE, "Earpiece", true, null, null));
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private static CallEndpoint findCachedEndpointForMask(PulseInCallService svc, int routeMask) {
        List<CallEndpoint> eps = svc.getCachedEndpoints();
        if (eps == null) return null;
        int wantType;
        if (routeMask == AudioRouteOption.ROUTE_SPEAKER) wantType = CallEndpoint.TYPE_SPEAKER;
        else if (routeMask == AudioRouteOption.ROUTE_BLUETOOTH) wantType = CallEndpoint.TYPE_BLUETOOTH;
        else if (routeMask == AudioRouteOption.ROUTE_WIRED_HEADSET) wantType = CallEndpoint.TYPE_WIRED_HEADSET;
        else wantType = CallEndpoint.TYPE_EARPIECE;
        for (CallEndpoint ep : eps) {
            if (ep != null && ep.getEndpointType() == wantType) return ep;
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacyRouteAndAudioManager(PulseInCallService svc, AudioRouteOption option) {
        try {
            if (option.isBluetooth() && option.bluetoothDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                svc.requestBluetoothAudio(option.bluetoothDevice);
            } else {
                svc.setAudioRoute(option.routeMask);
            }
        } catch (Exception ignored) {
        }
        applyAudioManagerSpeakerFallback(svc, option.routeMask);
    }

    @SuppressWarnings("deprecation")
    private static void applyAudioManagerSpeakerFallback(Context ctx, int routeMask) {
        if (ctx == null) return;
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    List<AudioDeviceInfo> devices = am.getAvailableCommunicationDevices();
                    AudioDeviceInfo target = null;
                    for (AudioDeviceInfo d : devices) {
                        int t = d.getType();
                        if (routeMask == AudioRouteOption.ROUTE_SPEAKER && t == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                            target = d;
                            break;
                        } else if (routeMask == AudioRouteOption.ROUTE_WIRED_HEADSET
                                && (t == AudioDeviceInfo.TYPE_WIRED_HEADSET || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_USB_HEADSET)) {
                            target = d;
                            break;
                        } else if (routeMask == AudioRouteOption.ROUTE_EARPIECE && t == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
                            target = d;
                            break;
                        }
                    }
                    if (target != null) {
                        am.setCommunicationDevice(target);
                    } else if (routeMask == AudioRouteOption.ROUTE_EARPIECE) {
                        am.clearCommunicationDevice();
                    }
                } catch (Exception ignored) {
                }
            }
            if (routeMask == AudioRouteOption.ROUTE_SPEAKER) {
                am.setSpeakerphoneOn(true);
            } else if (routeMask == AudioRouteOption.ROUTE_EARPIECE || routeMask == AudioRouteOption.ROUTE_WIRED_HEADSET) {
                am.setSpeakerphoneOn(false);
            }
        } catch (Exception ignored) {
        }
    }

    public void toggleHold() {
        if (previewMode) {
            previewPhase = (previewPhase == PHASE_HOLDING) ? PHASE_ACTIVE : PHASE_HOLDING;
            publishSnapshot(null, false);
            return;
        }
        Call primary = getPrimaryCall();
        if (primary == null) return;
        try {
            if (getCallStateCompat(primary) == Call.STATE_HOLDING) primary.unhold();
            else primary.hold();
        } catch (Exception ignored) {}
    }

    public void swapCalls() {
        if (calls.size() < 2) return;
        Call active = findActiveCall();
        Call held = findHeldCall();
        try {
            if (held != null) held.unhold();
            else if (active != null) active.hold();
        } catch (Exception ignored) {}
    }

    public void mergeCalls() {
        if (calls.size() < 2) return;
        Call primary = getPrimaryCall();
        Call secondary = getSecondaryCall();
        if (primary == null || secondary == null) return;
        try {
            int caps = primary.getDetails() != null ? primary.getDetails().getCallCapabilities() : 0;
            if ((caps & Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0) primary.mergeConference();
            else primary.conference(secondary);
        } catch (Exception ignored) {}
    }

    public void playDtmf(char digit) {
        if (previewMode) return;
        Call primary = getPrimaryCall();
        if (primary == null) return;
        cancelPendingDtmfStop();
        try {
            primary.stopDtmfTone();
        } catch (Exception ignored) {
        }
        try {
            primary.playDtmfTone(digit);
            pendingStopDtmfTask = () -> {
                pendingStopDtmfTask = null;
                try { primary.stopDtmfTone(); } catch (Exception ignored) {}
            };
            AppExecutors.mainDelayed(pendingStopDtmfTask, 180L);
        } catch (Exception ignored) {}
    }

    private void cancelPendingDtmfStop() {
        if (pendingStopDtmfTask != null) {
            AppExecutors.removeMainCallbacks(pendingStopDtmfTask);
            pendingStopDtmfTask = null;
        }
    }

    public CallRecorderManager.RecordResult toggleRecording(Context context) {
        PulseInCallService svc = service;
        if (recorderManager.isRecording()) {
            String file = recorderManager.stopRecording();
            if (svc != null) svc.promoteMicrophoneForRecording(false);
            publishSnapshot(svc, true);
            return new CallRecorderManager.RecordResult(false, file.isEmpty() ? "Recording stopped" : "Saved: " + file);
        }
        if (svc != null) svc.promoteMicrophoneForRecording(true);
        String label = (lastSnapshot != null && lastSnapshot.primary != null) ? lastSnapshot.primary.callerName : "Call";
        CallRecorderManager.RecordResult res = recorderManager.startRecording(context, label);
        if (!res.started && svc != null) {
            svc.promoteMicrophoneForRecording(false);
        }
        publishSnapshot(svc, true);
        return res;
    }

    public void stopRecording() {
        if (recorderManager.isRecording()) {
            recorderManager.stopRecording();
            PulseInCallService svc = service;
            if (svc != null) svc.promoteMicrophoneForRecording(false);
        }
    }

    private void publishSnapshot(Context context, boolean updateNotification) {
        if (previewMode) {
            long dur = (previewConnectedAt > 0L) ? (System.currentTimeMillis() - previewConnectedAt) / 1000L : 0L;
            CallInfo info = new CallInfo(previewName, previewNumber, previewPhase, dur, false, true, false, false, true);
            lastSnapshot = new CallUiSnapshot(info, null, muted, activeAudioRoute, activeAudioLabel,
                    audioOptions, recorderManager.isRecording(), !fakeCallMode, fakeCallMode, modeVoiceBanner, previewCard);
            notifyListeners(lastSnapshot);
            return;
        }

        if (calls.isEmpty()) {
            lastSnapshot = null;
            PulseInCallService svc = service;
            if (updateNotification && svc != null) svc.stopCallForegroundAndClear();
            notifyListeners(null);
            return;
        }

        Call primaryCall = getPrimaryCall();
        if (primaryCall == null) return;
        Call secondaryCall = getSecondaryCall();
        CallInfo primaryInfo = buildCallInfo(context, primaryCall, secondaryCall != null);
        CallInfo secondaryInfo = secondaryCall != null ? buildCallInfo(context, secondaryCall, true) : null;

        lastSnapshot = new CallUiSnapshot(
                primaryInfo, secondaryInfo, muted, activeAudioRoute, activeAudioLabel,
                new ArrayList<>(audioOptions), recorderManager.isRecording(),
                false, false, modeVoiceBanner, null
        );

        PulseInCallService svc = service;
        if (updateNotification && svc != null) {
            Long startedAt = connectedAtMap.get(primaryCall);
            long startMs = startedAt != null ? startedAt : 0L;
            svc.updateForegroundNotification(lastSnapshot, startMs, inCallUiVisible);
        }
        notifyListeners(lastSnapshot);
    }

    private CallInfo buildCallInfo(Context context, Call call, boolean hasSecondCall) {
        String number = extractNumber(call);
        boolean isConf = call.getDetails() != null && call.getDetails().hasProperty(Call.Details.PROPERTY_CONFERENCE);
        String name;
        if (isConf) {
            name = "Conference (" + Math.max(2, call.getChildren().size()) + ")";
        } else {
            String cached = resolvedNameCache.get(call);
            if (cached != null) {
                name = cached;
            } else {
                String callerDisplay = call.getDetails() != null ? call.getDetails().getCallerDisplayName() : null;
                if (callerDisplay != null && !callerDisplay.trim().isEmpty()) name = callerDisplay.trim();
                else if (!number.isEmpty()) name = number;
                else name = "Unknown Caller";

                if (context != null && !number.isEmpty() && inFlightNameLookups.add(call)) {
                    final Context appCtx = context.getApplicationContext();
                    AppExecutors.io(() -> {
                        try {
                            String contactName = DevicePhoneRepository.lookupContactName(appCtx, number);
                            if (contactName != null && !contactName.trim().isEmpty()) {
                                resolvedNameCache.put(call, contactName.trim());
                                AppExecutors.main(() -> publishSnapshot(service, true));
                            } else {
                                resolvedNameCache.put(call, name);
                            }
                        } finally {
                            inFlightNameLookups.remove(call);
                        }
                    });
                }
            }
        }

        int state = getCallStateCompat(call);
        int phase = mapStateToPhase(state);
        Long startedAt = connectedAtMap.get(call);
        long durSec = (startedAt != null && startedAt > 0L) ? (System.currentTimeMillis() - startedAt) / 1000L : 0L;

        int caps = call.getDetails() != null ? call.getDetails().getCallCapabilities() : 0;
        boolean isHd = call.getDetails() != null && call.getDetails().hasProperty(Call.Details.PROPERTY_HIGH_DEF_AUDIO);
        boolean canHold = (caps & Call.Details.CAPABILITY_SUPPORT_HOLD) != 0 || (caps & Call.Details.CAPABILITY_HOLD) != 0;
        boolean canMerge = hasSecondCall && ((caps & Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0
                || (call.getConferenceableCalls() != null && !call.getConferenceableCalls().isEmpty()));
        return new CallInfo(name, number, phase, durSec, isConf, canHold, canMerge, hasSecondCall, isHd);
    }

    private Call getPrimaryCall() {
        if (calls.isEmpty()) return null;
        if (calls.size() == 1) return calls.get(0);
        Call active = findActiveCall();
        if (active != null) return active;
        for (Call c : calls) {
            int s = getCallStateCompat(c);
            if (s == Call.STATE_DIALING || s == Call.STATE_CONNECTING) return c;
        }
        Call held = findHeldCall();
        if (held != null) return held;
        return calls.isEmpty() ? null : calls.get(0);
    }

    private Call getSecondaryCall() {
        if (calls.size() < 2) return null;
        Call primary = getPrimaryCall();
        for (Call c : calls) {
            if (c != primary && getCallStateCompat(c) == Call.STATE_RINGING) return c;
        }
        for (Call c : calls) {
            if (c != primary) return c;
        }
        return null;
    }

    private Call findRingingCall() {
        for (Call c : calls) if (getCallStateCompat(c) == Call.STATE_RINGING) return c;
        return null;
    }

    private Call findActiveCall() {
        for (Call c : calls) if (getCallStateCompat(c) == Call.STATE_ACTIVE) return c;
        return null;
    }

    private Call findHeldCall() {
        for (Call c : calls) if (getCallStateCompat(c) == Call.STATE_HOLDING) return c;
        return null;
    }

    private static String extractNumber(Call call) {
        if (call == null || call.getDetails() == null || call.getDetails().getHandle() == null) return "";
        String part = call.getDetails().getHandle().getSchemeSpecificPart();
        return part == null ? "" : part;
    }

    @SuppressWarnings("deprecation")
    private static int getCallStateCompat(Call call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && call.getDetails() != null) return call.getDetails().getState();
        return call.getState();
    }

    private static int mapStateToPhase(int state) {
        switch (state) {
            case Call.STATE_RINGING: return PHASE_RINGING;
            case Call.STATE_DIALING:
            case Call.STATE_CONNECTING:
            case Call.STATE_NEW: return PHASE_DIALING;
            case Call.STATE_ACTIVE: return PHASE_ACTIVE;
            case Call.STATE_HOLDING: return PHASE_HOLDING;
            case Call.STATE_DISCONNECTING: return PHASE_DISCONNECTING;
            default: return PHASE_DISCONNECTED;
        }
    }

    private static int endpointTypeToMask(int endpointType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (endpointType == CallEndpoint.TYPE_SPEAKER) return AudioRouteOption.ROUTE_SPEAKER;
            if (endpointType == CallEndpoint.TYPE_BLUETOOTH) return AudioRouteOption.ROUTE_BLUETOOTH;
            if (endpointType == CallEndpoint.TYPE_WIRED_HEADSET) return AudioRouteOption.ROUTE_WIRED_HEADSET;
        }
        return AudioRouteOption.ROUTE_EARPIECE;
    }

    private static String routeName(int routeMask) {
        switch (routeMask) {
            case AudioRouteOption.ROUTE_SPEAKER: return "Speaker";
            case AudioRouteOption.ROUTE_BLUETOOTH: return "Bluetooth";
            case AudioRouteOption.ROUTE_WIRED_HEADSET: return "Headset";
            case AudioRouteOption.ROUTE_EARPIECE:
            default: return "Earpiece";
        }
    }

    private void rebuildDefaultAudioOptions() {
        List<AudioRouteOption> opts = new ArrayList<>();
        opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_EARPIECE, "Earpiece", activeAudioRoute == AudioRouteOption.ROUTE_EARPIECE, null, null));
        opts.add(new AudioRouteOption(AudioRouteOption.ROUTE_SPEAKER, "Speaker", activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER, null, null));
        audioOptions = opts;
    }

    private void startTicker() {
        if (!tickerRunning) {
            tickerRunning = true;
            AppExecutors.mainDelayed(durationTicker, 1000L);
        }
    }

    private void stopTicker() {
        tickerRunning = false;
        AppExecutors.removeMainCallbacks(durationTicker);
    }

    private void notifyListeners(CallUiSnapshot snapshot) {
        AppExecutors.main(() -> {
            for (Listener l : listeners) {
                try { l.onCallSnapshotChanged(snapshot); } catch (Exception ignored) {}
            }
        });
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private static final class Api34EndpointHelper {
        static boolean requestChange(InCallService service, CallEndpoint endpoint, int fallbackRouteMask) {
            try {
                service.requestCallEndpointChange(
                        endpoint,
                        ContextCompat.getMainExecutor(service),
                        new android.os.OutcomeReceiver<Void, android.telecom.CallEndpointException>() {
                            @Override
                            public void onResult(Void result) {}

                            @Override
                            public void onError(android.telecom.CallEndpointException error) {
                                try {
                                    @SuppressWarnings("deprecation")
                                    int r = fallbackRouteMask;
                                    service.setAudioRoute(r);
                                } catch (Exception ignored) {}
                                applyAudioManagerSpeakerFallback(service, fallbackRouteMask);
                            }
                        }
                );
                return true;
            } catch (Exception ignored) {
                return false;
            }
        }
    }
}
