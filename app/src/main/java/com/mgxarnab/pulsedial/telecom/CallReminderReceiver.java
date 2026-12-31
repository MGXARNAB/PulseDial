package com.mgxarnab.pulsedial.telecom;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.mgxarnab.pulsedial.PulseDialApp;
import com.mgxarnab.pulsedial.MainActivity;
import com.mgxarnab.pulsedial.R;

public class CallReminderReceiver extends BroadcastReceiver {

    public static final String EXTRA_ID = "rem_id";
    public static final String EXTRA_NAME = "rem_name";
    public static final String EXTRA_NUMBER = "rem_number";
    public static final String EXTRA_NOTE = "rem_note";

    private static final String CHANNEL_REMINDERS = "pulsedial_reminders_v1";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        int id = intent.getIntExtra(EXTRA_ID, 5100);
        if (context.getApplicationContext() instanceof PulseDialApp) {
            ((PulseDialApp) context.getApplicationContext())
                    .getCallReminderRepository()
                    .markFiredAndRemove(id);
        }

        if (!CallNotificationManager.canPostNotifications(context)) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_REMINDERS,
                    "Call reminders",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("Callback and scheduled call reminders");
            nm.createNotificationChannel(ch);
        }

        String name = intent.getStringExtra(EXTRA_NAME);
        String number = intent.getStringExtra(EXTRA_NUMBER);
        String note = intent.getStringExtra(EXTRA_NOTE);

        int notifId = 5000 + Math.abs(id % 1000);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(context, notifId, openIntent, piFlags);

        String title = "Call reminder: " + ((name != null && !name.isEmpty()) ? name : number);
        String text = (note != null && !note.isEmpty()) ? note : ("Scheduled call to " + number);

        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_alarm)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi);

        if (number != null && !number.trim().isEmpty()) {
            Intent callNow = new Intent(context, CallActionReceiver.class)
                    .setAction(CallActionReceiver.ACTION_CALL_FROM_REMINDER)
                    .putExtra(CallActionReceiver.EXTRA_NUMBER, number.trim())
                    .putExtra(CallActionReceiver.EXTRA_NOTIF_ID, notifId);
            PendingIntent callPi = PendingIntent.getBroadcast(context, notifId + 1000, callNow, piFlags);
            b.addAction(R.drawable.ic_call, "Call now", callPi);
        }

        try {
            nm.notify(notifId, b.build());
        } catch (Exception ignored) {
        }
    }
}
