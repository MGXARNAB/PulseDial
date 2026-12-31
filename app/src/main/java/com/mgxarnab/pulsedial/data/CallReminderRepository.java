package com.mgxarnab.pulsedial.data;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.mgxarnab.pulsedial.telecom.CallReminderReceiver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CallReminderRepository {

    public static class ReminderItem {
        public final int id;
        public final String name;
        public final String number;
        public final String note;
        public final long triggerAtMs;

        public ReminderItem(int id, String name, String number, String note, long triggerAtMs) {
            this.id = id;
            this.name = name;
            this.number = number;
            this.note = note == null ? "" : note;
            this.triggerAtMs = triggerAtMs;
        }
    }

    private static final String PREFS = "pulsedial_reminders_v1";
    private static final String KEY_LIST = "reminders_json";
    private static final String KEY_NEXT_ID = "next_reminder_id";

    private final Context appContext;

    public CallReminderRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public synchronized List<ReminderItem> getUpcomingReminders() {
        List<ReminderItem> list = new ArrayList<>();
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_LIST, "");
        if (raw == null || raw.isEmpty()) return list;
        long now = System.currentTimeMillis();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                long at = o.optLong("triggerAtMs", 0L);
                if (at > now - 60_000L) {
                    list.add(new ReminderItem(
                            o.optInt("id", i + 1),
                            o.optString("name", ""),
                            o.optString("number", ""),
                            o.optString("note", ""),
                            at
                    ));
                }
            }
        } catch (Exception ignored) {
        }
        Collections.sort(list, (a, b) -> Long.compare(a.triggerAtMs, b.triggerAtMs));
        return list;
    }

    public synchronized ReminderItem scheduleReminder(String name, String number, String note, long triggerAtMs) {
        int id = allocateNextId();
        String cleanNum = number == null ? "" : number.trim();
        String label = (name == null || name.trim().isEmpty()) ? cleanNum : name.trim();
        ReminderItem item = new ReminderItem(id, label, cleanNum, note == null ? "" : note.trim(), triggerAtMs);

        List<ReminderItem> list = getUpcomingReminders();
        list.add(item);
        persist(list);
        armAlarm(item);
        return item;
    }

    public synchronized void cancelReminder(int id) {
        List<ReminderItem> list = getUpcomingReminders();
        List<ReminderItem> kept = new ArrayList<>();
        for (ReminderItem r : list) {
            if (r.id != id) kept.add(r);
        }
        persist(kept);
        disarmAlarm(id);
    }

    private void armAlarm(ReminderItem item) {
        AlarmManager am = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = buildPendingIntent(item.id, item.name, item.number, item.note);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMs, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMs, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, item.triggerAtMs, pi);
            }
        } catch (Exception ignored) {
            am.set(AlarmManager.RTC_WAKEUP, item.triggerAtMs, pi);
        }
    }

    private void disarmAlarm(int id) {
        AlarmManager am = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(buildPendingIntent(id, "", "", ""));
        }
    }

    private PendingIntent buildPendingIntent(int id, String name, String number, String note) {
        Intent i = new Intent(appContext, CallReminderReceiver.class);
        i.putExtra(CallReminderReceiver.EXTRA_ID, id);
        i.putExtra(CallReminderReceiver.EXTRA_NAME, name);
        i.putExtra(CallReminderReceiver.EXTRA_NUMBER, number);
        i.putExtra(CallReminderReceiver.EXTRA_NOTE, note);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(appContext, id, i, flags);
    }

    private void persist(List<ReminderItem> list) {
        try {
            JSONArray arr = new JSONArray();
            for (ReminderItem r : list) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("name", r.name);
                o.put("number", r.number);
                o.put("note", r.note);
                o.put("triggerAtMs", r.triggerAtMs);
                arr.put(o);
            }
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LIST, arr.toString())
                    .apply();
        } catch (Exception ignored) {
        }
    }

    private int allocateNextId() {
        SharedPreferences sp = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int next = sp.getInt(KEY_NEXT_ID, 100);
        if (next < 100 || next > 2_000_000_000) next = 100;
        sp.edit().putInt(KEY_NEXT_ID, next + 1).apply();
        return next;
    }

    public synchronized void markFiredAndRemove(int id) {
        List<ReminderItem> list = getUpcomingReminders();
        List<ReminderItem> kept = new ArrayList<>();
        for (ReminderItem r : list) {
            if (r.id != id) kept.add(r);
        }
        persist(kept);
    }
}
