package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

public class SpeedDialRepository {

    public static class SpeedDialEntry {
        public final int slot;
        public final String name;
        public final String number;

        public SpeedDialEntry(int slot, String name, String number) {
            this.slot = slot;
            this.name = name;
            this.number = number;
        }
    }

    private static final String PREFS = "pulsedial_speed_dial_v1";
    private final Context appContext;

    public SpeedDialRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public SpeedDialEntry getSlot(int digit) {
        if (digit < 2 || digit > 9) return null;
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String number = sp.getString("slot_num_" + digit, "");
        if (number == null || number.trim().isEmpty()) return null;
        String name = sp.getString("slot_name_" + digit, number);
        return new SpeedDialEntry(digit, name, number);
    }

    public void assignSlot(int digit, String name, String number) {
        if (digit < 2 || digit > 9) return;
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("slot_name_" + digit, (name == null || name.isEmpty()) ? number : name)
                .putString("slot_num_" + digit, number.trim())
                .apply();
    }

    public void clearSlot(int digit) {
        if (digit < 2 || digit > 9) return;
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove("slot_name_" + digit)
                .remove("slot_num_" + digit)
                .apply();
    }
}
