package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.net.Uri;

import com.mgxarnab.pulsedial.PulseDialApp;
import com.mgxarnab.pulsedial.data.BlockedNumbersRepository;
import com.mgxarnab.pulsedial.data.CallNotesRepository;
import com.mgxarnab.pulsedial.data.CallerTagRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.FocusModeRepository;
import com.mgxarnab.pulsedial.data.SpeedDialRepository;
import com.mgxarnab.pulsedial.telecom.SimManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class VaultBackupManager {

    public static class Result {
        public final boolean success;
        public final String summary;

        public Result(boolean success, String summary) {
            this.success = success;
            this.summary = summary;
        }
    }

    private VaultBackupManager() {}

    public static Result exportVaultToUri(Context context, Uri destUri) {
        if (context == null || destUri == null || !(context.getApplicationContext() instanceof PulseDialApp)) {
            return new Result(false, "Invalid backup destination");
        }
        PulseDialApp app = (PulseDialApp) context.getApplicationContext();
        try {
            JSONObject root = new JSONObject();
            root.put("app", "PulseDial");
            root.put("schemaVersion", 1);
            root.put("exportedAt", System.currentTimeMillis());

            root.put("settings", DialerSettings.exportCoreSettingsJson(app));

            JSONArray speedArr = new JSONArray();
            SpeedDialRepository sdRepo = app.getSpeedDialRepository();
            for (int slot = 2; slot <= 9; slot++) {
                SpeedDialRepository.SpeedDialEntry e = sdRepo.getSlot(slot);
                if (e != null) {
                    JSONObject o = new JSONObject();
                    o.put("slot", e.slot);
                    o.put("name", e.name);
                    o.put("number", e.number);
                    speedArr.put(o);
                }
            }
            root.put("speedDials", speedArr);

            JSONArray qrArr = new JSONArray();
            for (String t : app.getQuickReplyRepository().getTemplates()) qrArr.put(t);
            root.put("quickReplies", qrArr);

            BlockedNumbersRepository blockRepo = app.getBlockedNumbersRepository();
            JSONArray blockedNums = new JSONArray();
            for (String n : blockRepo.getBlockedNumbers()) blockedNums.put(n);
            JSONArray blockedPrefs = new JSONArray();
            for (String p : blockRepo.getBlockedPrefixes()) blockedPrefs.put(p);
            root.put("blockedNumbers", blockedNums);
            root.put("blockedPrefixes", blockedPrefs);

            JSONArray modesArr = new JSONArray();
            for (FocusModeRepository.FocusModeItem m : app.getFocusModeRepository().getAllModes()) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("name", m.name);
                o.put("script", m.script);
                o.put("builtIn", m.builtIn);
                modesArr.put(o);
            }
            root.put("focusModes", modesArr);

            JSONObject notesObj = new JSONObject();
            for (Map.Entry<String, String> e : app.getCallNotesRepository().getAllNotes().entrySet()) {
                notesObj.put(e.getKey(), e.getValue());
            }
            root.put("callNotes", notesObj);

            JSONObject tagsObj = new JSONObject();
            for (Map.Entry<String, String> e : app.getCallerTagRepository().getAllTags().entrySet()) {
                tagsObj.put(e.getKey(), e.getValue());
            }
            root.put("callerTags", tagsObj);

            JSONObject simMapObj = new JSONObject();
            for (Map.Entry<String, Integer> e : SimManager.getAllContactSimPreferences(app).entrySet()) {
                simMapObj.put(e.getKey(), e.getValue());
            }
            root.put("contactSims", simMapObj);

            try (OutputStream out = context.getContentResolver().openOutputStream(destUri)) {
                if (out == null) return new Result(false, "Unable to write backup file");
                out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                out.flush();
            }

            int totalItems = speedArr.length() + blockedNums.length() + blockedPrefs.length()
                    + notesObj.length() + tagsObj.length() + modesArr.length();
            return new Result(true, "Backup saved (" + totalItems + " items & settings)");
        } catch (Exception e) {
            return new Result(false, "Backup failed: " + e.getMessage());
        }
    }

    public static Result importVaultFromUri(Context context, Uri srcUri) {
        if (context == null || srcUri == null || !(context.getApplicationContext() instanceof PulseDialApp)) {
            return new Result(false, "Invalid backup file");
        }
        PulseDialApp app = (PulseDialApp) context.getApplicationContext();
        try {
            String raw;
            try (InputStream in = context.getContentResolver().openInputStream(srcUri)) {
                if (in == null) return new Result(false, "Unable to open backup file");
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int len;
                while ((len = in.read(buf)) > 0) baos.write(buf, 0, len);
                raw = baos.toString(StandardCharsets.UTF_8.name());
            }
            JSONObject root = new JSONObject(raw);
            // Accept both PulseDial and legacy AuraDial backups for seamless migration.
            String appTag = root.optString("app", "");
            if (!"PulseDial".equals(appTag) && !"AuraDial".equals(appTag)) {
                return new Result(false, "Not a valid PulseDial backup");
            }

            int restored = 0;

            if (root.has("settings")) {
                DialerSettings.importCoreSettingsJson(app, root.optJSONObject("settings"));
                restored++;
            }

            JSONArray speedArr = root.optJSONArray("speedDials");
            if (speedArr != null) {
                SpeedDialRepository sdRepo = app.getSpeedDialRepository();
                for (int i = 0; i < speedArr.length(); i++) {
                    JSONObject o = speedArr.optJSONObject(i);
                    if (o == null) continue;
                    int slot = o.optInt("slot", -1);
                    String num = o.optString("number", "");
                    String name = o.optString("name", num);
                    if (slot >= 2 && slot <= 9 && !num.isEmpty()) {
                        sdRepo.assignSlot(slot, name, num);
                        restored++;
                    }
                }
            }

            JSONArray qrArr = root.optJSONArray("quickReplies");
            if (qrArr != null && qrArr.length() > 0) {
                List<String> templates = new ArrayList<>();
                for (int i = 0; i < qrArr.length(); i++) {
                    String s = qrArr.optString(i, "").trim();
                    if (!s.isEmpty()) templates.add(s);
                }
                if (!templates.isEmpty()) {
                    app.getQuickReplyRepository().replaceAllTemplates(templates);
                    restored += templates.size();
                }
            }

            BlockedNumbersRepository blockRepo = app.getBlockedNumbersRepository();
            JSONArray blockedNums = root.optJSONArray("blockedNumbers");
            if (blockedNums != null) {
                for (int i = 0; i < blockedNums.length(); i++) {
                    String n = blockedNums.optString(i, "").trim();
                    if (!n.isEmpty()) {
                        blockRepo.blockNumber(n);
                        restored++;
                    }
                }
            }
            JSONArray blockedPrefs = root.optJSONArray("blockedPrefixes");
            if (blockedPrefs != null) {
                for (int i = 0; i < blockedPrefs.length(); i++) {
                    String p = blockedPrefs.optString(i, "").trim();
                    if (p.length() >= 2) {
                        blockRepo.addBlockedPrefix(p);
                        restored++;
                    }
                }
            }

            JSONArray modesArr = root.optJSONArray("focusModes");
            if (modesArr != null) {
                FocusModeRepository fRepo = app.getFocusModeRepository();
                for (int i = 0; i < modesArr.length(); i++) {
                    JSONObject o = modesArr.optJSONObject(i);
                    if (o == null) continue;
                    String id = o.optString("id", "");
                    String name = o.optString("name", "");
                    String script = o.optString("script", "");
                    boolean builtIn = o.optBoolean("builtIn", false);
                    if (builtIn && fRepo.getModeById(id) != null) {
                        fRepo.updateMode(id, name, script, fRepo.getModeById(id).recordedAudioPath);
                        restored++;
                    } else if (!builtIn && !name.isEmpty()) {
                        boolean exists = false;
                        for (FocusModeRepository.FocusModeItem ex : fRepo.getAllModes()) {
                            if (ex.name.equalsIgnoreCase(name)) {
                                fRepo.updateMode(ex.id, name, script, ex.recordedAudioPath);
                                exists = true;
                                break;
                            }
                        }
                        if (!exists) fRepo.addCustomMode(name, script, "");
                        restored++;
                    }
                }
            }

            JSONObject notesObj = root.optJSONObject("callNotes");
            if (notesObj != null) {
                CallNotesRepository nRepo = app.getCallNotesRepository();
                Iterator<String> it = notesObj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    nRepo.putNormalizedNote(k, notesObj.optString(k, ""));
                    restored++;
                }
            }

            JSONObject tagsObj = root.optJSONObject("callerTags");
            if (tagsObj != null) {
                CallerTagRepository tRepo = app.getCallerTagRepository();
                Iterator<String> it = tagsObj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    tRepo.putNormalizedTag(k, tagsObj.optString(k, ""));
                    restored++;
                }
            }

            JSONObject simMapObj = root.optJSONObject("contactSims");
            if (simMapObj != null) {
                Iterator<String> it = simMapObj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    int idx = simMapObj.optInt(k, -1);
                    if (idx >= 0) {
                        SimManager.putNormalizedContactSimIndex(app, k, idx);
                        restored++;
                    }
                }
            }

            return new Result(true, "Backup restored (" + restored + " items applied)");
        } catch (Exception e) {
            return new Result(false, "Restore failed: " + e.getMessage());
        }
    }
}
