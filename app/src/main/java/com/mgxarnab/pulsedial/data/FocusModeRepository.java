package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FocusModeRepository {

    public static final String MODE_OFF = "OFF";
    public static final String MODE_STUDY = "STUDY";
    public static final String MODE_WORK = "WORK";
    public static final String MODE_SLEEP = "SLEEP";

    public static class FocusModeItem {
        public final String id;
        public final String name;
        public final String script;
        public final String recordedAudioPath;
        public final boolean builtIn;

        public FocusModeItem(String id, String name, String script, String recordedAudioPath, boolean builtIn) {
            this.id = id;
            this.name = name;
            this.script = script == null ? "" : script;
            this.recordedAudioPath = recordedAudioPath == null ? "" : recordedAudioPath;
            this.builtIn = builtIn;
        }

        public boolean hasRecordedAudio() {
            return recordedAudioPath != null && !recordedAudioPath.isEmpty() && new File(recordedAudioPath).exists();
        }
    }

    private static final String PREFS = "pulsedial_focus_modes_v1";
    private static final String KEY_MODES = "modes_json";
    private static final String KEY_ACTIVE_ID = "active_mode_id";

    private final Context appContext;
    private final File voiceClipsDir;
    private List<FocusModeItem> cache;

    public FocusModeRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.voiceClipsDir = new File(appContext.getFilesDir(), "voice_clips");
        if (!voiceClipsDir.exists()) voiceClipsDir.mkdirs();
    }

    public File createVoiceClipFile(String prefix) {
        if (!voiceClipsDir.exists()) voiceClipsDir.mkdirs();
        String safe = (prefix == null ? "clip" : prefix).replaceAll("[^a-zA-Z0-9_-]", "_");
        return new File(voiceClipsDir, safe + "_" + System.currentTimeMillis() + ".m4a");
    }

    private void ensureLoaded() {
        if (cache != null) return;
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_MODES, "");
        List<FocusModeItem> list = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    list.add(new FocusModeItem(
                            o.optString("id", UUID.randomUUID().toString()),
                            o.optString("name", "Mode"),
                            o.optString("script", ""),
                            o.optString("audioPath", ""),
                            o.optBoolean("builtIn", false)
                    ));
                }
            } catch (Exception ignored) {
            }
        }
        if (list.isEmpty()) {
            list.add(new FocusModeItem(
                    MODE_STUDY,
                    "Study",
                    "Hi, the owner is currently studying and cannot talk right now. Please leave a message or call back later.",
                    "",
                    true
            ));
            list.add(new FocusModeItem(
                    MODE_WORK,
                    "Work",
                    "Hi, the owner is currently busy with work and unavailable right now. They will get back to you soon.",
                    "",
                    true
            ));
            list.add(new FocusModeItem(
                    MODE_SLEEP,
                    "Sleep",
                    "Hi, the owner is currently sleeping right now. Please message or call again later.",
                    "",
                    true
            ));
            persist(list);
        }
        cache = list;
    }

    public synchronized List<FocusModeItem> getAllModes() {
        ensureLoaded();
        return new ArrayList<>(cache);
    }

    public synchronized String getActiveModeId() {
        return appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_ID, MODE_OFF);
    }

    public synchronized void setActiveModeId(String id) {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIVE_ID, (id == null || id.isEmpty()) ? MODE_OFF : id)
                .apply();
    }

    public synchronized FocusModeItem getActiveMode() {
        String id = getActiveModeId();
        if (MODE_OFF.equals(id)) return null;
        return getModeById(id);
    }

    public synchronized FocusModeItem getModeById(String id) {
        if (id == null || MODE_OFF.equals(id)) return null;
        ensureLoaded();
        for (FocusModeItem m : cache) {
            if (m.id.equals(id)) return m;
        }
        return null;
    }

    public synchronized FocusModeItem addCustomMode(String name, String script, String audioPath) {
        ensureLoaded();
        String cleanName = (name == null || name.trim().isEmpty()) ? "Custom Mode" : name.trim();
        String cleanScript = (script == null || script.trim().isEmpty())
                ? ("Hi, the owner is currently in " + cleanName + " mode and cannot talk right now.")
                : script.trim();
        FocusModeItem item = new FocusModeItem(
                "CUSTOM_" + UUID.randomUUID().toString().substring(0, 8),
                cleanName,
                cleanScript,
                audioPath == null ? "" : audioPath,
                false
        );
        cache.add(item);
        persist(cache);
        return item;
    }

    public synchronized void updateMode(String id, String name, String script, String audioPath) {
        ensureLoaded();
        for (int i = 0; i < cache.size(); i++) {
            FocusModeItem old = cache.get(i);
            if (old.id.equals(id)) {
                if (old.recordedAudioPath != null && !old.recordedAudioPath.isEmpty()
                        && !old.recordedAudioPath.equals(audioPath)) {
                    try { new File(old.recordedAudioPath).delete(); } catch (Exception ignored) {}
                }
                String nextName = old.builtIn ? old.name : ((name == null || name.trim().isEmpty()) ? old.name : name.trim());
                String nextScript = script == null ? old.script : script.trim();
                cache.set(i, new FocusModeItem(old.id, nextName, nextScript, audioPath == null ? "" : audioPath, old.builtIn));
                persist(cache);
                return;
            }
        }
    }

    public synchronized boolean deleteCustomMode(String id) {
        ensureLoaded();
        for (int i = 0; i < cache.size(); i++) {
            FocusModeItem m = cache.get(i);
            if (m.id.equals(id) && !m.builtIn) {
                if (m.recordedAudioPath != null && !m.recordedAudioPath.isEmpty()) {
                    try { new File(m.recordedAudioPath).delete(); } catch (Exception ignored) {}
                }
                cache.remove(i);
                if (id.equals(getActiveModeId())) setActiveModeId(MODE_OFF);
                persist(cache);
                return true;
            }
        }
        return false;
    }

    private void persist(List<FocusModeItem> list) {
        try {
            JSONArray arr = new JSONArray();
            for (FocusModeItem m : list) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("name", m.name);
                o.put("script", m.script);
                o.put("audioPath", m.recordedAudioPath);
                o.put("builtIn", m.builtIn);
                arr.put(o);
            }
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_MODES, arr.toString())
                    .apply();
        } catch (Exception ignored) {
        }
    }
}
