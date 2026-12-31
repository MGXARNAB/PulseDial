package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PrivateSpaceRepository {

    public static class PrivateContact {
        public final String id;
        public final String name;
        public final String number;
        public final String privateNote;

        public PrivateContact(String id, String name, String number, String privateNote) {
            this.id = id;
            this.name = name;
            this.number = number;
            this.privateNote = privateNote == null ? "" : privateNote;
        }
    }

    private static final String PREFS = "pulsedial_private_space_v1";
    private static final String KEY_CONTACTS = "private_contacts_json";
    private static final String KEY_FALLBACK_PIN = "private_pin";

    private final Context appContext;
    private List<PrivateContact> cachedContacts;
    private Set<String> cachedKeys;

    public PrivateSpaceRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    private void ensureLoaded() {
        if (cachedContacts != null) return;
        List<PrivateContact> list = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_CONTACTS, "");
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String num = o.optString("number", "");
                    list.add(new PrivateContact(
                            o.optString("id", String.valueOf(i)),
                            o.optString("name", "Private"),
                            num,
                            o.optString("note", "")
                    ));
                    String k = CallingCard.normalizePhoneKey(num);
                    if (!CallingCard.DEFAULT_KEY.equals(k)) keys.add(k);
                }
            } catch (Exception ignored) {
            }
        }
        cachedContacts = list;
        cachedKeys = keys;
    }

    public synchronized List<PrivateContact> getPrivateContacts() {
        ensureLoaded();
        return new ArrayList<>(cachedContacts);
    }

    public synchronized void addOrUpdate(String name, String number, String note) {
        if (number == null || number.trim().isEmpty()) return;
        ensureLoaded();
        String cleanNum = number.trim();
        String key = CallingCard.normalizePhoneKey(cleanNum);
        List<PrivateContact> next = new ArrayList<>();
        for (PrivateContact c : cachedContacts) {
            if (!CallingCard.normalizePhoneKey(c.number).equals(key)) next.add(c);
        }
        String label = (name == null || name.trim().isEmpty()) ? cleanNum : name.trim();
        next.add(0, new PrivateContact(key, label, cleanNum, note == null ? "" : note.trim()));
        cachedContacts = next;
        rebuildKeys();
        persist(next);
    }

    public synchronized void remove(String id) {
        ensureLoaded();
        List<PrivateContact> next = new ArrayList<>();
        for (PrivateContact c : cachedContacts) {
            if (!c.id.equals(id)) next.add(c);
        }
        cachedContacts = next;
        rebuildKeys();
        persist(next);
    }

    public synchronized boolean isPrivateNumber(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return false;
        ensureLoaded();
        if (cachedKeys.isEmpty()) return false;
        return cachedKeys.contains(CallingCard.normalizePhoneKey(rawNumber));
    }

    private void rebuildKeys() {
        Set<String> keys = new HashSet<>();
        for (PrivateContact c : cachedContacts) {
            String k = CallingCard.normalizePhoneKey(c.number);
            if (!CallingCard.DEFAULT_KEY.equals(k)) keys.add(k);
        }
        cachedKeys = keys;
    }

    public String getFallbackPin() {
        return appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FALLBACK_PIN, "");
    }

    public void setFallbackPin(String pin) {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FALLBACK_PIN, pin == null ? "" : pin.trim())
                .apply();
    }

    private void persist(List<PrivateContact> list) {
        try {
            JSONArray arr = new JSONArray();
            for (PrivateContact c : list) {
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("name", c.name);
                o.put("number", c.number);
                o.put("note", c.privateNote);
                arr.put(o);
            }
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_CONTACTS, arr.toString())
                    .apply();
        } catch (Exception ignored) {
        }
    }
}
