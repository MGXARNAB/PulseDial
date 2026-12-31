package com.mgxarnab.pulsedial.data;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.BlockedNumberContract;

import com.mgxarnab.pulsedial.util.NumberClassifier;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class BlockedNumbersRepository {

    private static final String PREFS = "pulsedial_blocked_v1";
    private static final String KEY_SET = "blocked_numbers";
    private static final String KEY_PREFIXES = "blocked_prefixes";

    private final Context appContext;

    public BlockedNumbersRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public synchronized List<String> getBlockedNumbers() {
        return new ArrayList<>(readSet(KEY_SET));
    }

    public synchronized List<String> getBlockedPrefixes() {
        return new ArrayList<>(readSet(KEY_PREFIXES));
    }

    public synchronized void addBlockedPrefix(String prefix) {
        if (prefix == null) return;
        String clean = prefix.trim().replaceAll("[^0-9+]", "");
        if (clean.length() < 2) return;
        Set<String> set = readSet(KEY_PREFIXES);
        set.add(clean);
        writeSet(KEY_PREFIXES, set);
    }

    public synchronized void removeBlockedPrefix(String prefix) {
        if (prefix == null) return;
        Set<String> set = readSet(KEY_PREFIXES);
        set.remove(prefix.trim());
        writeSet(KEY_PREFIXES, set);
    }

    public synchronized boolean shouldBlockIncoming(String rawNumber) {
        boolean isPrivate = (rawNumber == null || rawNumber.trim().isEmpty());
        if (isPrivate) {
            return DialerSettings.isBlockUnknownEnabled(appContext);
        }
        if (isBlocked(rawNumber)) return true;

        String cleanDigits = rawNumber.trim().replaceAll("[^0-9+]", "");
        String noPlus = cleanDigits.startsWith("+") ? cleanDigits.substring(1) : cleanDigits;
        for (String pref : readSet(KEY_PREFIXES)) {
            String pNoPlus = pref.startsWith("+") ? pref.substring(1) : pref;
            if (cleanDigits.startsWith(pref) || noPlus.startsWith(pNoPlus)) {
                return true;
            }
        }

        if (DialerSettings.isBlockNonContactsEnabled(appContext)) {
            String known = DevicePhoneRepository.lookupContactName(appContext, rawNumber);
            if (known == null || known.trim().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean isBlocked(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return false;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        for (String existing : readSet(KEY_SET)) {
            if (CallingCard.normalizePhoneKey(existing).equals(key)) {
                return true;
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                if (BlockedNumberContract.canCurrentUserBlockNumbers(appContext)) {
                    return BlockedNumberContract.isBlocked(appContext, rawNumber);
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public synchronized void blockNumber(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return;
        String clean = rawNumber.trim();
        Set<String> set = readSet(KEY_SET);
        set.add(clean);
        writeSet(KEY_SET, set);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                if (BlockedNumberContract.canCurrentUserBlockNumbers(appContext)) {
                    ContentValues values = new ContentValues();
                    values.put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, clean);
                    appContext.getContentResolver().insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized void unblockNumber(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return;
        String key = CallingCard.normalizePhoneKey(rawNumber);
        Set<String> set = readSet(KEY_SET);
        Set<String> kept = new LinkedHashSet<>();
        for (String n : set) {
            if (!CallingCard.normalizePhoneKey(n).equals(key)) {
                kept.add(n);
            }
        }
        writeSet(KEY_SET, kept);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                if (BlockedNumberContract.canCurrentUserBlockNumbers(appContext)) {
                    BlockedNumberContract.unblock(appContext, rawNumber);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private Set<String> readSet(String key) {
        Set<String> result = new LinkedHashSet<>();
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(key, "");
        if (raw == null || raw.isEmpty()) return result;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String n = arr.optString(i, "");
                if (!n.isEmpty()) result.add(n);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private void writeSet(String key, Set<String> set) {
        JSONArray arr = new JSONArray();
        for (String n : set) arr.put(n);
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(key, arr.toString())
                .apply();
    }

    public static class BlockEvaluation {
        public final boolean blocked;
        public final String reason;

        public BlockEvaluation(boolean blocked, String reason) {
            this.blocked = blocked;
            this.reason = reason;
        }
    }

    public synchronized BlockEvaluation evaluateIncoming(String rawNumber) {
        boolean isPrivate = (rawNumber == null || rawNumber.trim().isEmpty());
        if (isPrivate) {
            if (DialerSettings.isBlockUnknownEnabled(appContext)) {
                return new BlockEvaluation(true, "Blocked by 'Block unknown / private' rule");
            }
            return new BlockEvaluation(false, "Allowed (unknown/private blocking is off)");
        }
        if (isBlocked(rawNumber)) {
            return new BlockEvaluation(true, "Blocked by exact number blocklist");
        }
        String cleanDigits = rawNumber.trim().replaceAll("[^0-9+]", "");
        String noPlus = cleanDigits.startsWith("+") ? cleanDigits.substring(1) : cleanDigits;
        for (String pref : readSet(KEY_PREFIXES)) {
            String pNoPlus = pref.startsWith("+") ? pref.substring(1) : pref;
            if (cleanDigits.startsWith(pref) || noPlus.startsWith(pNoPlus)) {
                return new BlockEvaluation(true, "Blocked by prefix rule '" + pref + "*'");
            }
        }
        if (DialerSettings.isBlockNonContactsEnabled(appContext)) {
            String known = DevicePhoneRepository.lookupContactName(appContext, rawNumber);
            if (known == null || known.trim().isEmpty()) {
                return new BlockEvaluation(true, "Blocked by 'Block non-contacts' rule");
            }
            return new BlockEvaluation(false, "Allowed · Saved contact (" + known + ")");
        }
        String cls = NumberClassifier.classify(rawNumber);
        if (!cls.isEmpty()) {
            return new BlockEvaluation(false, "Allowed · Classified as " + cls);
        }
        return new BlockEvaluation(false, "Allowed · No matching block rules");
    }
}
