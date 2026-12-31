package com.mgxarnab.pulsedial.telecom;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import com.mgxarnab.pulsedial.data.DevicePhoneRepository;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CallRecorderManager {

    public static class RecordResult {
        public final boolean started;
        public final String message;

        public RecordResult(boolean started, String message) {
            this.started = started;
            this.message = message;
        }
    }

    public static class RecordingFile {
        public final String displayName;
        public final String pathOrUri;
        public final long dateMs;
        public final long sizeBytes;
        public final boolean isMediaStoreUri;

        public RecordingFile(String displayName, String pathOrUri, long dateMs, long sizeBytes, boolean isMediaStoreUri) {
            this.displayName = displayName;
            this.pathOrUri = pathOrUri;
            this.dateMs = dateMs;
            this.sizeBytes = sizeBytes;
            this.isMediaStoreUri = isMediaStoreUri;
        }
    }

    private static final String PREFS = "pulsedial_record_prefs";
    private static final String KEY_LAW_ACK = "law_consent_ack";

    private MediaRecorder recorder;
    private ParcelFileDescriptor activePfd;
    private Uri activeMediaStoreUri;
    private File activeLocalFile;
    private Context activeAppContext;
    private boolean recording = false;
    private String currentOutputLabel = "";
    private String lastFailureDetail = "";

    public static boolean hasUserAcknowledgedLaw(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_LAW_ACK, false);
    }

    public static void setUserAcknowledgedLaw(Context context, boolean ack) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LAW_ACK, ack)
                .apply();
    }

    public boolean isRecording() {
        return recording;
    }

    public synchronized RecordResult startRecording(Context context, String callerLabel) {
        if (recording) {
            return new RecordResult(true, "Already recording");
        }
        if (!DevicePhoneRepository.hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
            return new RecordResult(false, "Microphone permission is required");
        }

        String safeName = (callerLabel == null ? "Call" : callerLabel).replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safeName.length() > 22) safeName = safeName.substring(0, 22);
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String fileName = "PulseDial_" + safeName + "_" + stamp + ".m4a";
        lastFailureDetail = "";
        activeAppContext = context.getApplicationContext();

        int[] sources = new int[]{
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.DEFAULT
        };

        int[][] profiles = new int[][]{
                {16000, 32000},
                {44100, 96000}
        };

        for (int source : sources) {
            for (int[] prof : profiles) {
                if (tryStart(activeAppContext, source, fileName, prof[0], prof[1], true)) {
                    recording = true;
                    currentOutputLabel = fileName;
                    return buildSuccessResult(source, fileName);
                }
                if (tryStart(activeAppContext, source, fileName, prof[0], prof[1], false)) {
                    recording = true;
                    currentOutputLabel = fileName;
                    return buildSuccessResult(source, fileName);
                }
            }
        }
        String extra = lastFailureDetail.isEmpty() ? "" : (" (" + lastFailureDetail + ")");
        return new RecordResult(false, "Android blocked call recording on this ROM" + extra);
    }

    private RecordResult buildSuccessResult(int source, String fileName) {
        if (source == MediaRecorder.AudioSource.VOICE_CALL) {
            return new RecordResult(true, "Recording both sides · " + fileName);
        }
        return new RecordResult(true, "Recording via mic (use Speaker for both sides)");
    }

    private boolean tryStart(Context context, int audioSource, String fileName, int sampleRate, int bitRate, boolean useMediaStore) {
        releaseQuietly();
        cleanupActiveOutput(context);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                recorder = new MediaRecorder(context);
            } else {
                recorder = new MediaRecorder();
            }
            recorder.setAudioSource(audioSource);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioChannels(1);
            recorder.setAudioSamplingRate(sampleRate);
            recorder.setAudioEncodingBitRate(bitRate);

            if (useMediaStore && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentResolver resolver = context.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.Audio.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4");
                values.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/PulseDialRecordings");
                values.put(MediaStore.Audio.Media.IS_PENDING, 1);
                Uri uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
                activeMediaStoreUri = uri;
                if (uri == null) {
                    releaseQuietly();
                    return false;
                }
                activePfd = resolver.openFileDescriptor(uri, "w");
                if (activePfd == null) {
                    cleanupActiveOutput(context);
                    releaseQuietly();
                    return false;
                }
                recorder.setOutputFile(activePfd.getFileDescriptor());
            } else {
                File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "PulseDialRecordings");
                if (!dir.exists()) dir.mkdirs();
                File outFile = new File(dir, fileName);
                activeLocalFile = outFile;
                recorder.setOutputFile(outFile.getAbsolutePath());
            }

            recorder.prepare();
            recorder.start();
            return true;
        } catch (Throwable e) {
            lastFailureDetail = e.getClass().getSimpleName();
            releaseQuietly();
            cleanupActiveOutput(context);
            return false;
        }
    }

    private void cleanupActiveOutput(Context context) {
        if (activeMediaStoreUri != null && context != null) {
            try { context.getContentResolver().delete(activeMediaStoreUri, null, null); } catch (Exception ignored) {}
            activeMediaStoreUri = null;
        }
        if (activeLocalFile != null) {
            try { activeLocalFile.delete(); } catch (Exception ignored) {}
            activeLocalFile = null;
        }
    }

    private void finalizeMediaStorePending(Context context) {
        if (activeMediaStoreUri != null && context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Audio.Media.IS_PENDING, 0);
                context.getContentResolver().update(activeMediaStoreUri, done, null, null);
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized String stopRecording() {
        if (!recording) return "";
        String saved = currentOutputLabel;
        recording = false;
        boolean stoppedCleanly = false;
        try {
            if (recorder != null) {
                recorder.stop();
                stoppedCleanly = true;
            }
        } catch (Exception ignored) {
            stoppedCleanly = false;
        }
        releaseQuietly();
        if (stoppedCleanly) {
            finalizeMediaStorePending(activeAppContext);

            if (activeLocalFile != null && (!activeLocalFile.exists() || activeLocalFile.length() <= 512L)) {
                cleanupActiveOutput(activeAppContext);
                saved = "";
            } else {
                activeMediaStoreUri = null;
                activeLocalFile = null;
            }
        } else {
            cleanupActiveOutput(activeAppContext);
            saved = "";
        }
        currentOutputLabel = "";
        return saved;
    }

    private void releaseQuietly() {
        if (recorder != null) {
            try { recorder.reset(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (activePfd != null) {
            try { activePfd.close(); } catch (Exception ignored) {}
            activePfd = null;
        }
    }

    public static Uri buildShareUri(Context context, RecordingFile item) {
        if (context == null || item == null) return null;
        try {
            if (item.isMediaStoreUri) {
                return Uri.parse(item.pathOrUri);
            }
            File f = new File(item.pathOrUri);
            if (!f.exists()) return null;
            return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", f);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static List<RecordingFile> listSavedRecordings(Context context) {
        List<RecordingFile> list = new ArrayList<>();

        File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "PulseDialRecordings");
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.length() > 512L) {
                        list.add(new RecordingFile(f.getName(), f.getAbsolutePath(), f.lastModified(), f.length(), false));
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String[] proj = new String[]{
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.RELATIVE_PATH
            };
            try (Cursor c = context.getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj,
                    MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ? AND " + MediaStore.Audio.Media.IS_PENDING + " = 0",
                    new String[]{"%PulseDialRecordings%"},
                    MediaStore.Audio.Media.DATE_MODIFIED + " DESC"
            )) {
                if (c != null) {
                    int idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                    int nameIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
                    int dateIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED);
                    int sizeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);
                    while (c.moveToNext()) {
                        long sz = c.getLong(sizeIdx);
                        if (sz <= 512L) continue;
                        Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idIdx));
                        list.add(new RecordingFile(c.getString(nameIdx), uri.toString(), c.getLong(dateIdx) * 1000L, sz, true));
                    }
                }
            } catch (Exception ignored) {
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(b.dateMs, a.dateMs));
        return list;
    }

    public static boolean deleteRecording(Context context, RecordingFile item) {
        if (item == null) return false;
        try {
            if (item.isMediaStoreUri) {
                return context.getContentResolver().delete(Uri.parse(item.pathOrUri), null, null) > 0;
            } else {
                return new File(item.pathOrUri).delete();
            }
        } catch (Exception ignored) {
            return false;
        }
    }
}
