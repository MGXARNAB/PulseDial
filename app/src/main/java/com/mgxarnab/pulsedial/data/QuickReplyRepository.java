package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class QuickReplyRepository {

    private static final String PREFS = "pulsedial_quick_reply_v1";
    private static final String KEY_LIST = "replies";

    private static final List<String> DEFAULTS = Arrays.asList(
            "Can't talk right now. I'll call you back soon.",
            "In a class/meeting — please text me.",
            "On my way! Call you in a few minutes.",
            "Please message me on WhatsApp/SMS."
    );

    private final Context appContext;

    public QuickReplyRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public List<String> getTemplates() {
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_LIST, "");
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(DEFAULTS);
        }
        List<String> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) list.add(s);
            }
        } catch (Exception ignored) {
        }
        return list.isEmpty() ? new ArrayList<>(DEFAULTS) : list;
    }

    public void addTemplate(String message) {
        if (message == null || message.trim().isEmpty()) return;
        List<String> list = getTemplates();
        list.add(0, message.trim());
        saveTemplates(list);
    }

    public void removeTemplate(int index) {
        List<String> list = getTemplates();
        if (index >= 0 && index < list.size() && list.size() > 1) {
            list.remove(index);
            saveTemplates(list);
        }
    }

    private void saveTemplates(List<String> list) {
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LIST, arr.toString())
                .apply();
    }

    public void replaceAllTemplates(List<String> templates) {
        if (templates == null || templates.isEmpty()) return;
        List<String> clean = new ArrayList<>();
        for (String s : templates) {
            if (s != null && !s.trim().isEmpty()) clean.add(s.trim());
        }
        if (!clean.isEmpty()) saveTemplates(clean);
    }
}
