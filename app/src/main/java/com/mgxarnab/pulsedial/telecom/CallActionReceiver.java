package com.mgxarnab.pulsedial.telecom;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.mgxarnab.pulsedial.InCallActivity;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;

public class CallActionReceiver extends BroadcastReceiver {

    public static final String ACTION_ANSWER = "com.mgxarnab.pulsedial.ACTION_ANSWER";
    public static final String ACTION_DECLINE = "com.mgxarnab.pulsedial.ACTION_DECLINE";
    public static final String ACTION_HANG_UP = "com.mgxarnab.pulsedial.ACTION_HANG_UP";
    public static final String ACTION_TOGGLE_MUTE = "com.mgxarnab.pulsedial.ACTION_TOGGLE_MUTE";
    public static final String ACTION_TOGGLE_SPEAKER = "com.mgxarnab.pulsedial.ACTION_TOGGLE_SPEAKER";
    public static final String ACTION_CALLBACK_MISSED = "com.mgxarnab.pulsedial.ACTION_CALLBACK_MISSED";
    public static final String ACTION_CALL_FROM_REMINDER = "com.mgxarnab.pulsedial.ACTION_CALL_FROM_REMINDER";
    public static final String EXTRA_NUMBER = "extra_number";
    public static final String EXTRA_NOTIF_ID = "extra_notif_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (ACTION_ANSWER.equals(action)) {
            CallManager.getInstance().answerPrimary();
            Intent ui = new Intent(context, InCallActivity.class);
            ui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            try {
                context.startActivity(ui);
            } catch (Exception ignored) {
            }
        } else if (ACTION_DECLINE.equals(action) || ACTION_HANG_UP.equals(action)) {
            CallManager.getInstance().declineOrHangUpPrimary();
        } else if (ACTION_TOGGLE_MUTE.equals(action)) {
            CallManager.getInstance().toggleMute();
        } else if (ACTION_TOGGLE_SPEAKER.equals(action)) {
            CallManager.getInstance().toggleSpeakerQuick();
        } else if (ACTION_CALLBACK_MISSED.equals(action)) {
            CallNotificationManager.cancelMissed(context);
            String num = intent.getStringExtra(EXTRA_NUMBER);
            if (num != null && !num.trim().isEmpty()) {
                DevicePhoneRepository.placeCall(context, num, SimManager.resolveSimHandleForNumber(context, num));
            }
        } else if (ACTION_CALL_FROM_REMINDER.equals(action)) {
            int notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1);
            if (notifId >= 0) {
                NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    try { nm.cancel(notifId); } catch (Exception ignored) {}
                }
            }
            String num = intent.getStringExtra(EXTRA_NUMBER);
            if (num != null && !num.trim().isEmpty()) {
                DevicePhoneRepository.placeCall(context, num, SimManager.resolveSimHandleForNumber(context, num));
            }
        }
    }
}
