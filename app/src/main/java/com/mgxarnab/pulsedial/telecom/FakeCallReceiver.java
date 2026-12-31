package com.mgxarnab.pulsedial.telecom;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;

public class FakeCallReceiver extends BroadcastReceiver {

    public static final String EXTRA_NAME = "fake_name";
    public static final String EXTRA_NUMBER = "fake_number";
    public static final String EXTRA_DURATION_SEC = "fake_duration_sec";
    public static final String EXTRA_VOICE_SCRIPT = "fake_voice_script";
    public static final String EXTRA_VOICE_URI = "fake_voice_uri";

    public static final int RESULT_STARTED_NOW = 0;
    public static final int RESULT_SCHEDULED = 1;
    public static final int RESULT_REPLACED_SCHEDULED = 2;
    public static final int RESULT_BLOCKED_REAL_CALL = 3;
    public static final int RESULT_BLOCKED_FAKE_ACTIVE = 4;

    private static final int FAKE_ALARM_REQ_CODE = 8890;
    private static final String PREFS = "pulsedial_fake_alarm_prefs";
    private static final String KEY_TRIGGER_AT = "scheduled_trigger_at_ms";
    private static final String KEY_SCHEDULED_NAME = "scheduled_caller_name";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        clearScheduledState(context);

        if (CallManager.getInstance().isRealCallInProgress(context)) {
            return;
        }

        if (CallManager.getInstance().isFakeCallRunning()) {
            return;
        }

        String name = intent.getStringExtra(EXTRA_NAME);
        String number = PhoneNumberInputFilter.normalizeOrDefault(intent.getStringExtra(EXTRA_NUMBER));
        int durationSec = intent.getIntExtra(EXTRA_DURATION_SEC, CallManager.FAKE_DURATION_AFTER_VOICE);
        String voiceScript = intent.getStringExtra(EXTRA_VOICE_SCRIPT);
        String voiceUri = intent.getStringExtra(EXTRA_VOICE_URI);

        FakeCallService.startFakeCall(context, name, number, durationSec, voiceScript, voiceUri, true);
    }

    public static int scheduleFakeCall(
            Context context,
            long delayMillis,
            String name,
            String number,
            int maxDurationSec,
            String voiceScript,
            String voiceAudioUri
    ) {
        if (context == null) return RESULT_BLOCKED_REAL_CALL;

        if (CallManager.getInstance().isRealCallInProgress(context)) {
            cancelPendingAlarmOnly(context);
            return RESULT_BLOCKED_REAL_CALL;
        }

        if (CallManager.getInstance().isFakeCallRunning()) {
            return RESULT_BLOCKED_FAKE_ACTIVE;
        }

        boolean hadPending = getRemainingScheduledSeconds(context) > 0;

        cancelPendingAlarmOnly(context);

        if (delayMillis <= 0L) {
            FakeCallService.startFakeCall(context, name, PhoneNumberInputFilter.normalizeOrDefault(number), maxDurationSec, voiceScript, voiceAudioUri, false);
            return RESULT_STARTED_NOW;
        }

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return RESULT_BLOCKED_REAL_CALL;

        Intent i = new Intent(context, FakeCallReceiver.class);
        i.putExtra(EXTRA_NAME, name);
        i.putExtra(EXTRA_NUMBER, PhoneNumberInputFilter.normalizeOrDefault(number));
        i.putExtra(EXTRA_DURATION_SEC, maxDurationSec);
        i.putExtra(EXTRA_VOICE_SCRIPT, voiceScript);
        i.putExtra(EXTRA_VOICE_URI, voiceAudioUri);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, FAKE_ALARM_REQ_CODE, i, flags);

        long triggerAt = System.currentTimeMillis() + delayMillis;
        saveScheduledState(context, triggerAt, name);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } catch (Throwable e) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } catch (Throwable ignored) {
            }
        }
        return hadPending ? RESULT_REPLACED_SCHEDULED : RESULT_SCHEDULED;
    }

    public static void cancelPendingAlarmOnly(Context context) {
        if (context == null) return;
        clearScheduledState(context);
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                Intent i = new Intent(context, FakeCallReceiver.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
                PendingIntent pi = PendingIntent.getBroadcast(context, FAKE_ALARM_REQ_CODE, i, flags);
                am.cancel(pi);
            }
        } catch (Exception ignored) {
        }
    }

    public static void cancelScheduledFakeCall(Context context) {
        if (context == null) return;
        cancelPendingAlarmOnly(context);
        FakeCallService.stopServiceNow(context);

        if (CallManager.getInstance().isFakeCallRunning()) {
            CallManager.getInstance().declineOrHangUpPrimary();
        }
    }

    public static int getRemainingScheduledSeconds(Context context) {
        if (context == null) return 0;
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long at = sp.getLong(KEY_TRIGGER_AT, 0L);
        long diff = at - System.currentTimeMillis();
        if (diff <= 0L) return 0;
        return (int) Math.ceil(diff / 1000.0);
    }

    public static String getScheduledCallerName(Context context) {
        if (context == null) return "";
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String name = sp.getString(KEY_SCHEDULED_NAME, "");
        return name == null ? "" : name.trim();
    }

    private static void saveScheduledState(Context context, long triggerAtMs, String name) {
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_TRIGGER_AT, triggerAtMs)
                .putString(KEY_SCHEDULED_NAME, name == null ? "" : name.trim())
                .apply();
    }

    private static void clearScheduledState(Context context) {
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_TRIGGER_AT)
                .remove(KEY_SCHEDULED_NAME)
                .apply();
    }
}
