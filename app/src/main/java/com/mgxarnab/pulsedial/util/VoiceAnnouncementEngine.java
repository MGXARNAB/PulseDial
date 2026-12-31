package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.DialerSettings;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

public final class VoiceAnnouncementEngine {

    public interface CompletionCallback {
        void onFinished(boolean didSpeak, String errorReason);
    }

    public static class EngineOption {
        public final String packageName;
        public final String label;

        public EngineOption(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
        }
    }

    public static class VoiceOption {
        public final String name;
        public final String displayLabel;
        public final String subtitle;

        public VoiceOption(String name, String displayLabel, String subtitle) {
            this.name = name;
            this.displayLabel = displayLabel;
            this.subtitle = subtitle;
        }
    }

    public interface CapabilitiesCallback {
        void onLoaded(boolean available, List<EngineOption> engines, List<VoiceOption> voices);
    }

    public static final int ROUTE_MEDIA = 0;
    public static final int ROUTE_EARPIECE = 1;
    public static final int ROUTE_CALL_SPEAKER_BRIDGE = 2;

    private static final AtomicLong GENERATION = new AtomicLong(0L);
    private static int savedBoostStream = -1;
    private static int savedBoostVolume = -1;
    private static Context volumeRestoreContext = null;
    private static TextToSpeech activeTts;
    private static MediaPlayer activePlayer;
    private static MediaRecorder voiceRecorder;
    private static File activeRecordingFile;
    private static File activeTempWavFile;
    private static Context audioModeContext;
    private static boolean modifiedAudioMode = false;

    private VoiceAnnouncementEngine() {}

    public static void queryEnginesAndVoices(Context context, CapabilitiesCallback callback) {
        if (context == null || callback == null) return;
        final Context appCtx = context.getApplicationContext();
        final String preferredEngine = DialerSettings.getTtsEnginePackage(appCtx);
        final TextToSpeech[] probeHolder = new TextToSpeech[1];

        TextToSpeech.OnInitListener initListener = status -> AppExecutors.main(() -> {
            TextToSpeech probe = probeHolder[0];
            List<EngineOption> engines = new ArrayList<>();
            List<VoiceOption> voices = new ArrayList<>();
            boolean ok = (status == TextToSpeech.SUCCESS && probe != null);

            if (probe != null) {
                try {
                    List<TextToSpeech.EngineInfo> rawEngines = probe.getEngines();
                    if (rawEngines != null) {
                        for (TextToSpeech.EngineInfo info : rawEngines) {
                            String label = (info.label != null && !info.label.isEmpty()) ? info.label : info.name;
                            engines.add(new EngineOption(info.name, label));
                        }
                    }
                    if (ok) {
                        Set<Voice> rawVoices = probe.getVoices();
                        if (rawVoices != null) {
                            List<Voice> sorted = new ArrayList<>(rawVoices);
                            Collections.sort(sorted, (a, b) -> {
                                boolean aDef = Locale.getDefault().getLanguage().equals(a.getLocale().getLanguage());
                                boolean bDef = Locale.getDefault().getLanguage().equals(b.getLocale().getLanguage());
                                if (aDef != bDef) return aDef ? -1 : 1;
                                if (a.isNetworkConnectionRequired() != b.isNetworkConnectionRequired()) {
                                    return a.isNetworkConnectionRequired() ? 1 : -1;
                                }
                                return a.getName().compareToIgnoreCase(b.getName());
                            });
                            int cap = Math.min(28, sorted.size());
                            for (int i = 0; i < cap; i++) {
                                Voice v = sorted.get(i);
                                Locale loc = v.getLocale();
                                String langName = loc != null ? loc.getDisplayName() : "Default";
                                String shortId = v.getName();
                                if (shortId.length() > 18) shortId = shortId.substring(shortId.length() - 18);
                                String sub = (v.isNetworkConnectionRequired() ? "Online · " : "Offline · ") + shortId;
                                voices.add(new VoiceOption(v.getName(), langName + " #" + (i + 1), sub));
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try { probe.shutdown(); } catch (Exception ignored) {}
                }
            }
            callback.onLoaded(ok, engines, voices);
        });

        try {
            if (preferredEngine != null && !preferredEngine.isEmpty()) {
                probeHolder[0] = new TextToSpeech(appCtx, initListener, preferredEngine);
            } else {
                probeHolder[0] = new TextToSpeech(appCtx, initListener);
            }
        } catch (Exception e) {
            AppExecutors.main(() -> callback.onLoaded(false, Collections.emptyList(), Collections.emptyList()));
        }
    }

    public static synchronized void speakText(
            Context context,
            String text,
            boolean routeToEarpiece,
            CompletionCallback onDone
    ) {
        speakText(context, text, routeToEarpiece ? ROUTE_EARPIECE : ROUTE_MEDIA, onDone);
    }

    public static synchronized void speakText(
            Context context,
            String text,
            int routeMode,
            CompletionCallback onDone
    ) {
        stop();
        if (context == null || text == null || text.trim().isEmpty()) {
            fireDone(onDone, false, "Empty script");
            return;
        }
        final long myGen = GENERATION.incrementAndGet();
        final Context appCtx = context.getApplicationContext();
        final String enginePkg = DialerSettings.getTtsEnginePackage(appCtx);
        initAndSpeakInternal(appCtx, text.trim(), routeMode, enginePkg, true, myGen, onDone);
    }

    private static void initAndSpeakInternal(
            Context appCtx,
            String message,
            int routeMode,
            String enginePkg,
            boolean allowDefaultRetry,
            long myGen,
            CompletionCallback onDone
    ) {
        final TextToSpeech[] holder = new TextToSpeech[1];
        final String preferredVoice = DialerSettings.getTtsVoiceName(appCtx);
        final float rate = DialerSettings.getTtsSpeechRate(appCtx);
        final float pitch = DialerSettings.getTtsPitch(appCtx);

        TextToSpeech.OnInitListener listener = status -> AppExecutors.main(() -> {
            synchronized (VoiceAnnouncementEngine.class) {
                TextToSpeech engine = holder[0];
                if (GENERATION.get() != myGen) {
                    if (engine != null) {
                        try { engine.shutdown(); } catch (Exception ignored) {}
                    }
                    return;
                }
                if (status != TextToSpeech.SUCCESS || engine == null) {
                    if (engine != null) {
                        try { engine.shutdown(); } catch (Exception ignored) {}
                    }
                    activeTts = null;
                    if (allowDefaultRetry && enginePkg != null && !enginePkg.isEmpty()) {

                        initAndSpeakInternal(appCtx, message, routeMode, "", false, myGen, onDone);
                    } else {
                        fireDone(onDone, false, "No system Text-to-Speech engine available. Install Google Speech Services / RHVoice or record a voice clip.");
                    }
                    return;
                }

                activeTts = engine;
                try {
                    configureBestLanguageAndVoice(engine, preferredVoice);
                    engine.setSpeechRate(rate);
                    engine.setPitch(pitch);

                    File wavFile = new File(appCtx.getCacheDir(), "pulsedial_tts_" + myGen + ".wav");
                    activeTempWavFile = wavFile;
                    final String synthId = "synth_" + myGen;
                    final String directId = "direct_" + myGen;

                    engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String utteranceId) {}

                        @Override
                        public void onDone(String utteranceId) {
                            if (GENERATION.get() != myGen) return;
                            if (synthId.equals(utteranceId)) {
                                if (wavFile.exists() && wavFile.length() > 64L) {
                                    AppExecutors.main(() -> {
                                        synchronized (VoiceAnnouncementEngine.class) {
                                            if (GENERATION.get() != myGen) return;
                                            cleanupTtsOnly();
                                            playFileWithAudioRouting(appCtx, wavFile.getAbsolutePath(), routeMode, myGen, onDone);
                                        }
                                    });
                                } else {

                                    AppExecutors.main(() -> speakDirectFallback(appCtx, message, routeMode, directId, myGen, onDone));
                                }
                            } else if (directId.equals(utteranceId)) {
                                AppExecutors.main(() -> {
                                    synchronized (VoiceAnnouncementEngine.class) {
                                        if (GENERATION.get() != myGen) return;
                                        restoreAudioMode();
                                        cleanupTtsOnly();
                                    }
                                    fireDone(onDone, true, null);
                                });
                            }
                        }

                        @Override
                        public void onError(String utteranceId) {
                            handleError(utteranceId);
                        }

                        @Override
                        public void onError(String utteranceId, int errorCode) {
                            handleError(utteranceId);
                        }

                        private void handleError(String utteranceId) {
                            if (GENERATION.get() != myGen) return;
                            if (synthId.equals(utteranceId)) {
                                AppExecutors.main(() -> speakDirectFallback(appCtx, message, routeMode, directId, myGen, onDone));
                            } else {
                                AppExecutors.main(() -> {
                                    synchronized (VoiceAnnouncementEngine.class) {
                                        restoreAudioMode();
                                        cleanupTtsOnly();
                                    }
                                    fireDone(onDone, false, "Voice engine could not speak text. Download offline voice data in TTS settings or record a voice clip.");
                                });
                            }
                        }
                    });

                    int synthResult = engine.synthesizeToFile(message, new Bundle(), wavFile, synthId);
                    if (synthResult != TextToSpeech.SUCCESS) {
                        speakDirectFallback(appCtx, message, routeMode, directId, myGen, onDone);
                    }
                } catch (Exception e) {
                    cleanupTtsOnly();
                    fireDone(onDone, false, "TTS error: " + e.getMessage());
                }
            }
        });

        try {
            if (enginePkg != null && !enginePkg.isEmpty()) {
                holder[0] = new TextToSpeech(appCtx, listener, enginePkg);
            } else {
                holder[0] = new TextToSpeech(appCtx, listener);
            }
        } catch (Exception e) {
            if (allowDefaultRetry && enginePkg != null && !enginePkg.isEmpty()) {
                initAndSpeakInternal(appCtx, message, routeMode, "", false, myGen, onDone);
            } else {
                fireDone(onDone, false, "Unable to start Text-to-Speech engine.");
            }
        }
    }

    private static synchronized void speakDirectFallback(
            Context appCtx,
            String message,
            int routeMode,
            String utteranceId,
            long myGen,
            CompletionCallback onDone
    ) {
        if (GENERATION.get() != myGen || activeTts == null) return;
        try {
            applyVoiceAudioMode(appCtx, routeMode);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                activeTts.setAudioAttributes(buildAudioAttributes(routeMode));
            }
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            int res = activeTts.speak(message, TextToSpeech.QUEUE_FLUSH, params, utteranceId);
            if (res == TextToSpeech.ERROR) {
                restoreAudioMode();
                cleanupTtsOnly();
                fireDone(onDone, false, "Speech synthesis unavailable on this device.");
            }
        } catch (Exception e) {
            restoreAudioMode();
            cleanupTtsOnly();
            fireDone(onDone, false, "Speech playback failed.");
        }
    }

    private static void configureBestLanguageAndVoice(TextToSpeech engine, String preferredVoice) {
        try {
            if (preferredVoice != null && !preferredVoice.isEmpty()) {
                Set<Voice> voices = engine.getVoices();
                if (voices != null) {
                    for (Voice v : voices) {
                        if (preferredVoice.equals(v.getName())) {
                            engine.setVoice(v);
                            return;
                        }
                    }
                }
            }
            int res = engine.setLanguage(Locale.getDefault());
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return;
            }
            res = engine.setLanguage(Locale.US);
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return;
            }
            res = engine.setLanguage(Locale.ENGLISH);
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return;
            }

            Set<Voice> voices = engine.getVoices();
            if (voices != null) {
                for (Voice v : voices) {
                    if (!v.isNetworkConnectionRequired()) {
                        engine.setVoice(v);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static synchronized void playAudioFileOrUri(
            Context context,
            String pathOrUri,
            boolean routeToEarpiece,
            CompletionCallback onDone
    ) {
        playAudioFileOrUri(context, pathOrUri, routeToEarpiece ? ROUTE_EARPIECE : ROUTE_MEDIA, onDone);
    }

    public static synchronized void playAudioFileOrUri(
            Context context,
            String pathOrUri,
            int routeMode,
            CompletionCallback onDone
    ) {
        stop();
        if (context == null || pathOrUri == null || pathOrUri.trim().isEmpty()) {
            fireDone(onDone, false, "No audio file");
            return;
        }
        final long myGen = GENERATION.incrementAndGet();
        playFileWithAudioRouting(context.getApplicationContext(), pathOrUri.trim(), routeMode, myGen, onDone);
    }

    private static synchronized void playFileWithAudioRouting(
            Context appCtx,
            String pathOrUri,
            int routeMode,
            long myGen,
            CompletionCallback onDone
    ) {
        if (GENERATION.get() != myGen) return;
        MediaPlayer mp = null;
        try {
            applyVoiceAudioMode(appCtx, routeMode);
            mp = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mp.setAudioAttributes(buildAudioAttributes(routeMode));
            }
            if (pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://")) {
                mp.setDataSource(appCtx, Uri.parse(pathOrUri));
            } else {
                mp.setDataSource(pathOrUri);
            }
            mp.setVolume(1.0f, 1.0f);
            mp.setOnCompletionListener(p -> {
                synchronized (VoiceAnnouncementEngine.class) {
                    if (GENERATION.get() != myGen) return;
                    cleanupPlayerAndTemp();
                    restoreAudioMode();
                }
                fireDone(onDone, true, null);
            });
            mp.setOnErrorListener((p, what, extra) -> {
                synchronized (VoiceAnnouncementEngine.class) {
                    if (GENERATION.get() != myGen) return true;
                    cleanupPlayerAndTemp();
                    restoreAudioMode();
                }
                fireDone(onDone, false, "Audio playback error");
                return true;
            });
            mp.prepare();
            mp.start();
            activePlayer = mp;
        } catch (Exception e) {
            if (mp != null && mp != activePlayer) {
                try { mp.reset(); } catch (Exception ignored) {}
                try { mp.release(); } catch (Exception ignored) {}
            }
            cleanupPlayerAndTemp();
            restoreAudioMode();
            fireDone(onDone, false, "Could not play audio clip");
        }
    }

    @SuppressWarnings("deprecation")
    public static synchronized void updateLiveFakeSpeakerRoute(Context context, boolean speakerOn) {
        if (context == null || !modifiedAudioMode) return;
        try {
            AudioManager am = (AudioManager) context.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setSpeakerphoneOn(speakerOn);
            }
        } catch (Exception ignored) {
        }
    }

    private static AudioAttributes buildAudioAttributes(int routeMode) {
        int usage;
        if (routeMode == ROUTE_EARPIECE) {
            usage = AudioAttributes.USAGE_VOICE_COMMUNICATION;
        } else if (routeMode == ROUTE_CALL_SPEAKER_BRIDGE) {

            // USAGE_ALARM bypasses MODE_IN_CALL telephony HAL ducking for acoustic speakerphone bridge.
            usage = AudioAttributes.USAGE_ALARM;
        } else {
            usage = AudioAttributes.USAGE_MEDIA;
        }
        return new AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
    }

    @SuppressWarnings("deprecation")
    private static void applyVoiceAudioMode(Context appCtx, int routeMode) {
        try {
            AudioManager am = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (routeMode == ROUTE_EARPIECE) {
                am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                am.setSpeakerphoneOn(false);
                audioModeContext = appCtx;
                modifiedAudioMode = true;
            } else if (routeMode == ROUTE_CALL_SPEAKER_BRIDGE) {

                int maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                int curVol = am.getStreamVolume(AudioManager.STREAM_ALARM);
                int targetVol = Math.max(curVol, Math.round(maxVol * 0.92f));
                if (targetVol > curVol) {
                    savedBoostStream = AudioManager.STREAM_ALARM;
                    savedBoostVolume = curVol;
                    volumeRestoreContext = appCtx;
                    am.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private static void restoreAudioMode() {
        if (savedBoostStream >= 0 && volumeRestoreContext != null) {
            try {
                AudioManager am = (AudioManager) volumeRestoreContext.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) am.setStreamVolume(savedBoostStream, savedBoostVolume, 0);
            } catch (Exception ignored) {
            }
            savedBoostStream = -1;
            savedBoostVolume = -1;
            volumeRestoreContext = null;
        }
        if (!modifiedAudioMode || audioModeContext == null) return;
        try {
            AudioManager am = (AudioManager) audioModeContext.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setSpeakerphoneOn(false);
                am.setMode(AudioManager.MODE_NORMAL);
            }
        } catch (Exception ignored) {
        }
        modifiedAudioMode = false;
        audioModeContext = null;
    }

    public static synchronized void setFakeMute(boolean muted) {
        if (activePlayer != null) {
            try {
                float vol = muted ? 0f : 1.0f;
                activePlayer.setVolume(vol, vol);
            } catch (Exception ignored) {
            }
        }
    }

    public static synchronized boolean startVoiceClipRecording(Context context, File outputFile) {
        stopVoiceClipRecording();
        try {
            MediaRecorder mr = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    ? new MediaRecorder(context)
                    : new MediaRecorder();
            mr.setAudioSource(MediaRecorder.AudioSource.MIC);
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mr.setAudioEncodingBitRate(96000);
            mr.setAudioSamplingRate(44100);
            mr.setOutputFile(outputFile.getAbsolutePath());
            mr.prepare();
            mr.start();
            voiceRecorder = mr;
            activeRecordingFile = outputFile;
            return true;
        } catch (Exception e) {
            stopVoiceClipRecording();
            return false;
        }
    }

    public static synchronized File stopVoiceClipRecording() {
        File saved = activeRecordingFile;
        activeRecordingFile = null;
        if (voiceRecorder != null) {
            try { voiceRecorder.stop(); } catch (Exception ignored) { saved = null; }
            try { voiceRecorder.reset(); } catch (Exception ignored) {}
            try { voiceRecorder.release(); } catch (Exception ignored) {}
            voiceRecorder = null;
        }
        return (saved != null && saved.exists() && saved.length() > 0) ? saved : null;
    }

    public static synchronized boolean isRecordingVoiceClip() {
        return voiceRecorder != null;
    }

    public static synchronized void stop() {
        GENERATION.incrementAndGet();
        cleanupTtsOnly();
        cleanupPlayerAndTemp();
        restoreAudioMode();
    }

    private static void cleanupTtsOnly() {
        if (activeTts != null) {
            try { activeTts.stop(); } catch (Exception ignored) {}
            try { activeTts.shutdown(); } catch (Exception ignored) {}
            activeTts = null;
        }
    }

    private static void cleanupPlayerAndTemp() {
        if (activePlayer != null) {
            try { if (activePlayer.isPlaying()) activePlayer.stop(); } catch (Exception ignored) {}
            try { activePlayer.reset(); } catch (Exception ignored) {}
            try { activePlayer.release(); } catch (Exception ignored) {}
            activePlayer = null;
        }
        if (activeTempWavFile != null) {
            try { activeTempWavFile.delete(); } catch (Exception ignored) {}
            activeTempWavFile = null;
        }
    }

    private static void fireDone(CompletionCallback cb, boolean didSpeak, String error) {
        if (cb != null) {
            AppExecutors.main(() -> cb.onFinished(didSpeak, error));
        }
    }
}
