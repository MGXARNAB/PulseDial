package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CallingCardRepository {

    private static final String PREFS = "pulsedial_cards_v1";
    private static final String KEY_JSON = "cards_json";

    private final Context appContext;
    private final File cardsDir;
    private Map<String, CallingCard> memoryCache;

    public CallingCardRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.cardsDir = new File(appContext.getFilesDir(), "calling_cards");
        if (!cardsDir.exists()) cardsDir.mkdirs();
    }

    public synchronized Map<String, CallingCard> getAllCardsMap() {
        if (memoryCache != null) {
            return new LinkedHashMap<>(memoryCache);
        }
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_JSON, "");
        Map<String, CallingCard> map = new LinkedHashMap<>();
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    CallingCard c = new CallingCard();
                    c.phoneKey = o.optString("phoneKey", CallingCard.DEFAULT_KEY);
                    c.displayLabel = o.optString("displayLabel", "Default");
                    c.mediaType = o.optInt("mediaType", CallingCard.MEDIA_NONE);
                    c.localPath = o.optString("localPath", "");
                    c.fallbackPhotoPath = o.optString("fallbackPhotoPath", "");
                    c.trimStartMs = o.optLong("trimStartMs", 0L);
                    c.trimEndMs = o.optLong("trimEndMs", 0L);
                    c.layoutStyle = o.optInt("layoutStyle", CallingCard.LAYOUT_TOP);
                    c.fontStyle = o.optInt("fontStyle", CallingCard.FONT_POSTER_BOLD);
                    c.filterStyle = o.optInt("filterStyle", CallingCard.FILTER_NATURAL);
                    c.nameAnimStyle = o.optInt("nameAnimStyle", CallingCard.ANIM_NONE);
                    c.contactTheme = o.optInt("contactTheme", CallingCard.THEME_AUTO);
                    c.vibrationPattern = o.optInt("vibrationPattern", CallingCard.VIBE_DEFAULT);
                    c.scrimIntensity = (float) o.optDouble("scrimIntensity", 0.55);
                    c.autoSpeaker = o.optBoolean("autoSpeaker", false);

                    if (c.mediaType != CallingCard.MEDIA_NONE && !c.hasValidMediaFile()) {
                        if (c.hasValidFallbackPhoto()) {
                            c.mediaType = CallingCard.MEDIA_PHOTO;
                            c.localPath = c.fallbackPhotoPath;
                        } else {
                            c.mediaType = CallingCard.MEDIA_NONE;
                            c.localPath = "";
                        }
                    }
                    map.put(c.phoneKey, c);
                }
            } catch (Exception ignored) {
            }
        }
        memoryCache = map;
        return new LinkedHashMap<>(memoryCache);
    }

    public List<CallingCard> getAllCardsList() {
        return new ArrayList<>(getAllCardsMap().values());
    }

    public synchronized CallingCard getCardByKey(String phoneKey) {
        if (memoryCache == null) getAllCardsMap();
        CallingCard c = memoryCache.get(phoneKey);
        if (c != null) return c;
        CallingCard empty = new CallingCard();
        empty.phoneKey = phoneKey == null ? CallingCard.DEFAULT_KEY : phoneKey;
        return empty;
    }

    public synchronized boolean hasCustomCard(String rawNumber) {
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return false;
        if (memoryCache == null) getAllCardsMap();
        return memoryCache.containsKey(key);
    }

    public synchronized CallingCard resolveCardForNumber(String rawNumber) {
        if (memoryCache == null) getAllCardsMap();
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (!CallingCard.DEFAULT_KEY.equals(key) && memoryCache.containsKey(key)) {
            return memoryCache.get(key);
        }
        if (memoryCache.containsKey(CallingCard.DEFAULT_KEY)) {
            return memoryCache.get(CallingCard.DEFAULT_KEY);
        }
        return new CallingCard();
    }

    public synchronized void saveCard(CallingCard card) {
        if (memoryCache == null) getAllCardsMap();
        CallingCard old = memoryCache.get(card.phoneKey);
        if (old != null) {
            if (old.localPath != null && !old.localPath.isEmpty() && !old.localPath.equals(card.localPath)) {
                deleteQuietly(old.localPath);
            }
            if (old.fallbackPhotoPath != null && !old.fallbackPhotoPath.isEmpty()
                    && !old.fallbackPhotoPath.equals(card.fallbackPhotoPath)
                    && !old.fallbackPhotoPath.equals(card.localPath)) {
                deleteQuietly(old.fallbackPhotoPath);
            }
        }
        memoryCache.put(card.phoneKey, card.copy());
        persistMap(memoryCache);
    }

    public synchronized void deleteCard(String phoneKey) {
        if (memoryCache == null) getAllCardsMap();
        CallingCard removed = memoryCache.remove(phoneKey);
        if (removed != null) {
            deleteQuietly(removed.localPath);
            deleteQuietly(removed.fallbackPhotoPath);
        }
        persistMap(memoryCache);
    }

    public String saveCroppedBitmap(Bitmap bitmap) throws Exception {
        File outFile = new File(cardsDir, "photo_" + UUID.randomUUID() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.flush();
        }
        return outFile.getAbsolutePath();
    }

    public String importVideoFromUri(Uri uri) throws Exception {
        String mime = appContext.getContentResolver().getType(uri);
        String ext = mime != null ? MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) : "mp4";
        if (ext == null || ext.isEmpty()) ext = "mp4";

        File rawFile = new File(cardsDir, "raw_" + UUID.randomUUID() + "." + ext);
        try (InputStream in = appContext.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(rawFile)) {
            if (in == null) throw new IllegalStateException("Unable to read selected video");
            byte[] buf = new byte[65536];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            out.flush();
        }

        File silentFile = new File(cardsDir, "video_" + UUID.randomUUID() + ".mp4");
        if (remuxVideoWithoutAudio(rawFile, silentFile)) {
            deleteQuietly(rawFile.getAbsolutePath());
            return silentFile.getAbsolutePath();
        } else {
            deleteQuietly(silentFile.getAbsolutePath());
            return rawFile.getAbsolutePath();
        }
    }

    public String ensureVideoHasNoAudio(String videoPath) {
        if (videoPath == null || videoPath.isEmpty()) return videoPath;
        File src = new File(videoPath);
        if (!src.exists() || !hasAudioTrack(src)) return videoPath;

        File silentFile = new File(cardsDir, "video_" + UUID.randomUUID() + ".mp4");
        if (remuxVideoWithoutAudio(src, silentFile)) {
            deleteQuietly(videoPath);
            return silentFile.getAbsolutePath();
        }
        deleteQuietly(silentFile.getAbsolutePath());
        return videoPath;
    }

    private static boolean hasAudioTrack(File file) {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(file.getAbsolutePath());
            int count = extractor.getTrackCount();
            for (int i = 0; i < count; i++) {
                MediaFormat fmt = extractor.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) return true;
            }
        } catch (Exception ignored) {
        } finally {
            try { extractor.release(); } catch (Exception ignored) {}
        }
        return false;
    }

    private static boolean remuxVideoWithoutAudio(File input, File output) {
        MediaExtractor extractor = new MediaExtractor();
        MediaMuxer muxer = null;
        boolean muxerStarted = false;
        try {
            extractor.setDataSource(input.getAbsolutePath());
            int videoTrackIdx = -1;
            MediaFormat videoFormat = null;
            int trackCount = extractor.getTrackCount();
            for (int i = 0; i < trackCount; i++) {
                MediaFormat fmt = extractor.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    videoTrackIdx = i;
                    videoFormat = fmt;
                    break;
                }
            }
            if (videoTrackIdx < 0 || videoFormat == null) return false;

            extractor.selectTrack(videoTrackIdx);
            muxer = new MediaMuxer(output.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(input.getAbsolutePath());
                String rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
                if (rot != null) {
                    int deg = Integer.parseInt(rot.trim());
                    if (deg == 0 || deg == 90 || deg == 180 || deg == 270) {
                        muxer.setOrientationHint(deg);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                try { retriever.release(); } catch (Exception ignored) {}
            }

            int dstTrack = muxer.addTrack(videoFormat);
            muxer.start();
            muxerStarted = true;

            int maxBuf = 4 * 1024 * 1024;
            if (videoFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                maxBuf = Math.max(maxBuf, videoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE));
            }
            ByteBuffer buffer = ByteBuffer.allocate(maxBuf);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (true) {
                info.offset = 0;
                int sampleSize;
                try {
                    sampleSize = extractor.readSampleData(buffer, 0);
                } catch (IllegalArgumentException tooSmall) {
                    if (buffer.capacity() >= 16 * 1024 * 1024) return false;
                    buffer = ByteBuffer.allocate(buffer.capacity() * 2);
                    sampleSize = extractor.readSampleData(buffer, 0);
                }
                info.size = sampleSize;
                if (info.size < 0) break;
                info.presentationTimeUs = extractor.getSampleTime();
                int sampleFlags = extractor.getSampleFlags();
                int codecFlags = 0;
                if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    codecFlags |= MediaCodec.BUFFER_FLAG_KEY_FRAME;
                }
                if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
                    codecFlags |= MediaCodec.BUFFER_FLAG_PARTIAL_FRAME;
                }
                info.flags = codecFlags;
                muxer.writeSampleData(dstTrack, buffer, info);
                extractor.advance();
            }

            muxer.stop();
            muxerStarted = false;
            return output.exists() && output.length() > 1024L;
        } catch (Exception ignored) {
            return false;
        } finally {
            try { extractor.release(); } catch (Exception ignored) {}
            if (muxer != null) {
                if (muxerStarted) {
                    try { muxer.stop(); } catch (Exception ignored) {}
                }
                try { muxer.release(); } catch (Exception ignored) {}
            }
        }
    }

    public String extractVideoFallbackFrame(String videoPath, long timeMs) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(videoPath);
            Bitmap frame = retriever.getFrameAtTime(Math.max(0L, timeMs) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame != null) {
                String path = saveCroppedBitmap(frame);
                frame.recycle();
                return path;
            }
        } catch (Exception ignored) {
        } finally {
            try { retriever.release(); } catch (Exception ignored) {}
        }
        return "";
    }

    public long getVideoDurationMs(String videoPath) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(videoPath);
            String dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (dur != null) return Long.parseLong(dur);
        } catch (Exception ignored) {
        } finally {
            try { retriever.release(); } catch (Exception ignored) {}
        }
        return 10000L;
    }

    private void persistMap(Map<String, CallingCard> map) {
        try {
            JSONArray arr = new JSONArray();
            for (CallingCard c : map.values()) {
                JSONObject o = new JSONObject();
                o.put("phoneKey", c.phoneKey);
                o.put("displayLabel", c.displayLabel);
                o.put("mediaType", c.mediaType);
                o.put("localPath", c.localPath == null ? "" : c.localPath);
                o.put("fallbackPhotoPath", c.fallbackPhotoPath == null ? "" : c.fallbackPhotoPath);
                o.put("trimStartMs", c.trimStartMs);
                o.put("trimEndMs", c.trimEndMs);
                o.put("layoutStyle", c.layoutStyle);
                o.put("fontStyle", c.fontStyle);
                o.put("filterStyle", c.filterStyle);
                o.put("nameAnimStyle", c.nameAnimStyle);
                o.put("contactTheme", c.contactTheme);
                o.put("vibrationPattern", c.vibrationPattern);
                o.put("scrimIntensity", c.scrimIntensity);
                o.put("autoSpeaker", c.autoSpeaker);
                arr.put(o);
            }
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_JSON, arr.toString())
                    .apply();
        } catch (Exception ignored) {
        }
    }

    private static void deleteQuietly(String path) {
        if (path != null && !path.isEmpty()) {
            try { new File(path).delete(); } catch (Exception ignored) {}
        }
    }
}
