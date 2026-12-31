package com.mgxarnab.pulsedial.telecom;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;

import com.mgxarnab.pulsedial.InCallActivity;
import com.mgxarnab.pulsedial.MainActivity;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;

public final class CallNotificationManager {

    public static final String CHANNEL_INCOMING = "pulsedial_incoming_v2";
    public static final String CHANNEL_INCOMING_SHADE = "pulsedial_incoming_shade_v2";
    public static final String CHANNEL_ACTIVE = "pulsedial_active_v2";
    public static final String CHANNEL_MISSED = "pulsedial_missed_v2";

    public static final int NOTIF_ID_INCOMING = 4201;
    public static final int NOTIF_ID_ACTIVE = 4202;
    public static final int NOTIF_ID_MISSED = 4203;
    public static final int NOTIF_ID_FAKE_INCOMING = 4204;

    private CallNotificationManager() {}

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        try {
            nm.deleteNotificationChannel("pulsedial_calls_high_v1");
        } catch (Exception ignored) {
        }

        NotificationChannel incoming = new NotificationChannel(
                CHANNEL_INCOMING,
                "Incoming calls",
                NotificationManager.IMPORTANCE_HIGH
        );
        incoming.setDescription("Incoming call alerts over apps and lockscreen");
        incoming.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        incoming.setSound(null, null);
        incoming.enableVibration(false);
        incoming.setBypassDnd(true);

        NotificationChannel incomingShade = new NotificationChannel(
                CHANNEL_INCOMING_SHADE,
                "Incoming call (in-screen)",
                NotificationManager.IMPORTANCE_LOW
        );
        incomingShade.setDescription("Silent shade entry while calling card is visible");
        incomingShade.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        incomingShade.setSound(null, null);
        incomingShade.enableVibration(false);
        incomingShade.setShowBadge(false);

        NotificationChannel active = new NotificationChannel(
                CHANNEL_ACTIVE,
                "Ongoing calls",
                NotificationManager.IMPORTANCE_LOW
        );
        active.setDescription("Silent active call status chip and controls");
        active.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        active.setSound(null, null);
        active.enableVibration(false);
        active.setShowBadge(false);

        NotificationChannel missed = new NotificationChannel(
                CHANNEL_MISSED,
                "Missed calls",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        missed.setDescription("Missed call alerts with quick callback");

        nm.createNotificationChannel(incoming);
        nm.createNotificationChannel(incomingShade);
        nm.createNotificationChannel(active);
        nm.createNotificationChannel(missed);
    }

    public static boolean canUseFullScreenIntent(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true;
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm == null || nm.canUseFullScreenIntent();
        } catch (Exception ignored) {
            return true;
        }
    }

    public static void openFullScreenIntentSettings(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                i.setData(Uri.fromParts("package", context.getPackageName(), null));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        try {
            Intent fallback = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.getPackageName(), null));
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(fallback);
        } catch (Exception ignored) {
        }
    }

    public static boolean canPostNotifications(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || DevicePhoneRepository.hasPermission(context, Manifest.permission.POST_NOTIFICATIONS);
    }

    public static Notification buildIncomingNotification(
            Context context,
            CallManager.CallInfo primary,
            boolean inCallUiVisible,
            boolean attachFullScreenIntent
    ) {
        ensureChannel(context);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, InCallActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent contentPi = PendingIntent.getActivity(context, 100, openIntent, piFlags);

        // Use direct Activity PendingIntent for Answer to comply with Android 12+ BAL restrictions.
        Intent answerUiIntent = new Intent(context, InCallActivity.class);
        answerUiIntent.setAction(CallActionReceiver.ACTION_ANSWER);
        answerUiIntent.putExtra(InCallActivity.EXTRA_ANSWER_ON_LAUNCH, true);
        answerUiIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent answerPi = PendingIntent.getActivity(context, 101, answerUiIntent, piFlags);

        Intent declineIntent = new Intent(context, CallActionReceiver.class).setAction(CallActionReceiver.ACTION_DECLINE);
        PendingIntent declinePi = PendingIntent.getBroadcast(context, 102, declineIntent, piFlags);

        boolean demote = inCallUiVisible;
        String channelId = demote ? CHANNEL_INCOMING_SHADE : CHANNEL_INCOMING;
        int priority = demote ? NotificationCompat.PRIORITY_LOW : NotificationCompat.PRIORITY_MAX;
        boolean shouldAttachFsi = attachFullScreenIntent && !inCallUiVisible;

        String name = (primary != null && primary.callerName != null && !primary.callerName.trim().isEmpty())
                ? primary.callerName : "Unknown Caller";
        String key = (primary != null && primary.phoneNumber != null && !primary.phoneNumber.trim().isEmpty())
                ? primary.phoneNumber : name;

        try {
            Person caller = new Person.Builder()
                    .setName(name)
                    .setKey(key)
                    .setImportant(true)
                    .build();
            NotificationCompat.CallStyle style = NotificationCompat.CallStyle.forIncomingCall(caller, declinePi, answerPi);
            NotificationCompat.Builder b = new NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_call)
                    .setContentTitle(name)
                    .setContentText("Incoming call")
                    .addPerson(caller)
                    .setStyle(style)
                    .setPriority(priority)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setContentIntent(contentPi);
            if (shouldAttachFsi) b.setFullScreenIntent(contentPi, true);
            return b.build();
        } catch (Throwable ignored) {
            NotificationCompat.Builder fb = new NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_call)
                    .setContentTitle(name)
                    .setContentText("Incoming call")
                    .setPriority(priority)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setContentIntent(contentPi)
                    .addAction(R.drawable.ic_call_end, "Decline", declinePi)
                    .addAction(R.drawable.ic_call, "Answer", answerPi);
            if (shouldAttachFsi) fb.setFullScreenIntent(contentPi, true);
            return fb.build();
        }
    }

    public static void showFakeIncomingNotification(Context context, String callerName, String number, boolean inCallUiVisible) {
        if (!canPostNotifications(context)) return;
        ensureChannel(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        try {
            nm.cancel(NOTIF_ID_FAKE_INCOMING);
        } catch (Exception ignored) {
        }

        CallManager.CallInfo info = new CallManager.CallInfo(
                (callerName == null || callerName.trim().isEmpty()) ? "Incoming Caller" : callerName.trim(),
                number == null ? "" : number.trim(),
                CallManager.PHASE_RINGING,
                0L, false, false, false, false, false
        );
        Notification notif = buildIncomingNotification(context, info, inCallUiVisible, true);
        try {
            nm.notify(NOTIF_ID_FAKE_INCOMING, notif);
        } catch (Exception ignored) {
        }
    }

    public static void cancelFakeIncomingNotification(Context context) {
        if (context == null) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try { nm.cancel(NOTIF_ID_FAKE_INCOMING); } catch (Exception ignored) {}
        }
    }

    public static Notification buildActiveNotification(
            Context context,
            CallManager.CallUiSnapshot snapshot,
            long activeStartTimestampMs
    ) {
        ensureChannel(context);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, InCallActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(context, 200, openIntent, piFlags);

        PendingIntent hangUpPi = PendingIntent.getBroadcast(
                context, 201,
                new Intent(context, CallActionReceiver.class).setAction(CallActionReceiver.ACTION_HANG_UP),
                piFlags
        );
        PendingIntent mutePi = PendingIntent.getBroadcast(
                context, 202,
                new Intent(context, CallActionReceiver.class).setAction(CallActionReceiver.ACTION_TOGGLE_MUTE),
                piFlags
        );
        PendingIntent speakerPi = PendingIntent.getBroadcast(
                context, 203,
                new Intent(context, CallActionReceiver.class).setAction(CallActionReceiver.ACTION_TOGGLE_SPEAKER),
                piFlags
        );

        CallManager.CallInfo primary = snapshot.primary;
        String name = (primary != null && primary.callerName != null && !primary.callerName.trim().isEmpty())
                ? primary.callerName : "Ongoing call";
        String key = (primary != null && primary.phoneNumber != null && !primary.phoneNumber.trim().isEmpty())
                ? primary.phoneNumber : name;

        String status;
        if (primary != null && primary.phase == CallManager.PHASE_DIALING) status = "Calling...";
        else if (primary != null && primary.phase == CallManager.PHASE_HOLDING) status = "On hold";
        else status = "Ongoing call";
        if (snapshot.isRecording) status = status + " · Recording";

        String muteLabel = snapshot.isMuted ? "Unmute" : "Mute";
        String speakerLabel = snapshot.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER ? "Earpiece" : "Speaker";

        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ACTIVE)
                .setSmallIcon(R.drawable.ic_call)
                .setContentTitle(name)
                .setContentText(status)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(contentPi);

        if (primary != null && primary.phase == CallManager.PHASE_ACTIVE && activeStartTimestampMs > 0L) {
            b.setWhen(activeStartTimestampMs)
                    .setShowWhen(true)
                    .setUsesChronometer(true);
        } else {
            b.setShowWhen(false);
        }

        try {
            Person caller = new Person.Builder()
                    .setName(name)
                    .setKey(key)
                    .setImportant(true)
                    .build();
            NotificationCompat.CallStyle style = NotificationCompat.CallStyle.forOngoingCall(caller, hangUpPi);
            return b.addPerson(caller)
                    .setStyle(style)
                    .addAction(snapshot.isMuted ? R.drawable.ic_mic_off : R.drawable.ic_mic, muteLabel, mutePi)
                    .addAction(R.drawable.ic_speaker, speakerLabel, speakerPi)
                    .build();
        } catch (Throwable ignored) {
            return b.addAction(R.drawable.ic_call_end, "End", hangUpPi)
                    .addAction(R.drawable.ic_mic, muteLabel, mutePi)
                    .addAction(R.drawable.ic_speaker, speakerLabel, speakerPi)
                    .build();
        }
    }

    public static void showMissedCallNotification(Context context, String callerName, String number) {
        if (!canPostNotifications(context)) return;
        ensureChannel(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;

        Intent openRecents = new Intent(context, MainActivity.class);
        openRecents.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(context, 300, openRecents, piFlags);

        String title = (callerName != null && !callerName.trim().isEmpty()) ? callerName : "Unknown Caller";
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_MISSED)
                .setSmallIcon(R.drawable.ic_call_missed)
                .setContentTitle("Missed call")
                .setContentText(title)
                .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
                .setAutoCancel(true)
                .setContentIntent(contentPi);

        if (number != null && !number.trim().isEmpty()) {
            Intent cbIntent = new Intent(context, CallActionReceiver.class)
                    .setAction(CallActionReceiver.ACTION_CALLBACK_MISSED)
                    .putExtra(CallActionReceiver.EXTRA_NUMBER, number.trim());
            PendingIntent cbPi = PendingIntent.getBroadcast(context, 301, cbIntent, piFlags);
            b.addAction(R.drawable.ic_call, "Call back", cbPi);

            Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number.trim())));
            smsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent smsPi = PendingIntent.getActivity(context, 302, smsIntent, piFlags);
            b.addAction(R.drawable.ic_sms, "Message", smsPi);
        }

        try {
            nm.notify(NOTIF_ID_MISSED, b.build());
        } catch (Exception ignored) {
        }
    }

    public static void cancelCallNotifications(Context context) {
        if (context == null) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.cancel(NOTIF_ID_INCOMING);
            nm.cancel(NOTIF_ID_ACTIVE);
            nm.cancel(NOTIF_ID_FAKE_INCOMING);
        } catch (Exception ignored) {
        }
    }

    public static void cancelMissed(Context context) {
        if (context == null) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try { nm.cancel(NOTIF_ID_MISSED); } catch (Exception ignored) {}
        }
    }

    public static Notification buildSilentTransientCallNotification(Context context) {
        ensureChannel(context);
        return new NotificationCompat.Builder(context, CHANNEL_ACTIVE)
                .setSmallIcon(R.drawable.ic_call)
                .setContentTitle("PulseDial")
                .setContentText("Updating call state")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setSilent(true)
                .setOngoing(false)
                .build();
    }
}
