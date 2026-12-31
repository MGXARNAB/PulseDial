package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

public class CallerTagRepository {

    public static final String[] PRESET_TAGS = new String[]{
            "Family", "VIP", "Friends", "Work", "School", "Delivery", "Spam"
    };

    private static final String PREFS = "pulsedial_caller_tags_v1";
    private final Context appContext;

    public CallerTagRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public String getTag(String rawNumber) {
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return "";
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String val = sp.getString("tag_" + key, "");
        return val == null ? "" : val.trim();
    }

    public void setTag(String rawNumber, String tag) {
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return;
        SharedPreferences.Editor ed = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        if (tag == null || tag.trim().isEmpty()) {
            ed.remove("tag_" + key);
        } else {
            ed.putString("tag_" + key, tag.trim());
        }
        ed.apply();
    }

    public Map<String, String> getAllTags() {
        Map<String, String> out = new LinkedHashMap<>();
        Map<String, ?> all = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith("tag_") && e.getValue() instanceof String) {
                String k = e.getKey().substring(4);
                String v = ((String) e.getValue()).trim();
                if (!k.isEmpty() && !v.isEmpty()) out.put(k, v);
            }
        }
        return out;
    }

    public void putNormalizedTag(String phoneKey, String tag) {
        if (phoneKey == null || phoneKey.isEmpty() || tag == null || tag.trim().isEmpty()) return;
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("tag_" + phoneKey, tag.trim()).apply();
    }
}
