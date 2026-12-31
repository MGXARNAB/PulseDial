package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

public class CallNotesRepository {

    private static final String PREFS = "pulsedial_call_notes_v1";
    private final Context appContext;

    public CallNotesRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public String getNote(String rawNumber) {
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return "";
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getString("note_" + key, "");
    }

    public boolean hasNote(String rawNumber) {
        return !getNote(rawNumber).trim().isEmpty();
    }

    public void saveNote(String rawNumber, String noteText) {
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return;
        SharedPreferences.Editor ed = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        if (noteText == null || noteText.trim().isEmpty()) {
            ed.remove("note_" + key);
        } else {
            ed.putString("note_" + key, noteText.trim());
        }
        ed.apply();
    }

    public Map<String, String> getAllNotes() {
        Map<String, String> out = new LinkedHashMap<>();
        Map<String, ?> all = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith("note_") && e.getValue() instanceof String) {
                String k = e.getKey().substring(5);
                String v = ((String) e.getValue()).trim();
                if (!k.isEmpty() && !v.isEmpty()) out.put(k, v);
            }
        }
        return out;
    }

    public void putNormalizedNote(String phoneKey, String noteText) {
        if (phoneKey == null || phoneKey.isEmpty() || noteText == null || noteText.trim().isEmpty()) return;
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("note_" + phoneKey, noteText.trim()).apply();
    }
}
