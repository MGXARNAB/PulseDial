package com.mgxarnab.pulsedial.telecom;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SimManager {

    public static class SimOption {
        public final int slotIndex;
        public final String label;
        public final PhoneAccountHandle handle;

        public SimOption(int slotIndex, String label, PhoneAccountHandle handle) {
            this.slotIndex = slotIndex;
            this.label = label;
            this.handle = handle;
        }
    }

    private static final String PREFS = "pulsedial_sim_prefs";
    private static final String KEY_PREFERRED_INDEX = "preferred_sim_idx";
    private static final String CONTACT_SIM_PREFIX = "contact_sim_";

    private SimManager() {}

    @SuppressLint("MissingPermission")
    public static List<SimOption> getAvailableSims(Context context) {
        List<SimOption> list = new ArrayList<>();
        if (!DevicePhoneRepository.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
            return list;
        }
        try {
            TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
            if (tm == null) return list;
            List<PhoneAccountHandle> handles = tm.getCallCapablePhoneAccounts();
            if (handles == null) return list;
            int idx = 0;
            for (PhoneAccountHandle handle : handles) {
                PhoneAccount account = tm.getPhoneAccount(handle);
                String label = "SIM " + (idx + 1);
                if (account != null && account.getLabel() != null && account.getLabel().length() > 0) {
                    label = "SIM " + (idx + 1) + " • " + account.getLabel().toString();
                }
                list.add(new SimOption(idx, label, handle));
                idx++;
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static int getPreferredSimIndex(Context context) {
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getInt(KEY_PREFERRED_INDEX, -1);
    }

    public static void setPreferredSimIndex(Context context, int index) {
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_PREFERRED_INDEX, index)
                .apply();
    }

    public static int getRememberedSimIndex(Context context, String rawNumber) {
        if (context == null || rawNumber == null || rawNumber.trim().isEmpty()) return -1;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return -1;
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(CONTACT_SIM_PREFIX + key, -1);
    }

    public static void rememberContactSim(Context context, String rawNumber, int slotIndex) {
        if (context == null || rawNumber == null || rawNumber.trim().isEmpty() || slotIndex < 0) return;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(CONTACT_SIM_PREFIX + key, slotIndex)
                .apply();
    }

    public static void clearContactSim(Context context, String rawNumber) {
        if (context == null || rawNumber == null || rawNumber.trim().isEmpty()) return;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(key)) return;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(CONTACT_SIM_PREFIX + key)
                .apply();
    }

    public static Map<String, Integer> getAllContactSimPreferences(Context context) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (context == null) return out;
        Map<String, ?> all = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith(CONTACT_SIM_PREFIX) && e.getValue() instanceof Integer) {
                int idx = (Integer) e.getValue();
                if (idx >= 0) out.put(e.getKey().substring(CONTACT_SIM_PREFIX.length()), idx);
            }
        }
        return out;
    }

    public static void putNormalizedContactSimIndex(Context context, String phoneKey, int slotIndex) {
        if (context == null || phoneKey == null || phoneKey.isEmpty() || slotIndex < 0) return;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(CONTACT_SIM_PREFIX + phoneKey, slotIndex)
                .apply();
    }

    public static PhoneAccountHandle resolvePreferredSimHandle(Context context) {
        List<SimOption> sims = getAvailableSims(context);
        if (sims.isEmpty()) return null;
        if (sims.size() == 1) return sims.get(0).handle;
        int pref = getPreferredSimIndex(context);
        if (pref >= 0 && pref < sims.size()) {
            return sims.get(pref).handle;
        }
        return null;
    }

    public static PhoneAccountHandle resolveSimHandleForNumber(Context context, String rawNumber) {
        List<SimOption> sims = getAvailableSims(context);
        if (sims.isEmpty()) return null;
        if (sims.size() == 1) return sims.get(0).handle;
        if (DialerSettings.isRememberContactSimEnabled(context)) {
            int rem = getRememberedSimIndex(context, rawNumber);
            if (rem >= 0 && rem < sims.size()) {
                return sims.get(rem).handle;
            }
        }
        return resolvePreferredSimHandle(context);
    }
}
