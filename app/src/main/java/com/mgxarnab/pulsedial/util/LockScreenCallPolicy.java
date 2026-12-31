package com.mgxarnab.pulsedial.util;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.view.WindowManager;

public final class LockScreenCallPolicy {

    private LockScreenCallPolicy() {}

    public static boolean isDeviceLocked(Context context) {
        KeyguardManager km = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        return km != null && km.isKeyguardLocked();
    }

    public static boolean isScreenInteractive(Context context) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    @SuppressWarnings("deprecation")
    public static void applyWindowFlags(Activity activity, boolean showWhenLocked, boolean keepScreenOn, boolean turnScreenOn) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                activity.setShowWhenLocked(showWhenLocked);
                activity.setTurnScreenOn(turnScreenOn);
            }
            if (showWhenLocked) {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            } else {
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            }
            if (turnScreenOn) {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
            } else {
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
            }
            if (keepScreenOn) {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        } catch (Exception ignored) {
        }
    }

    public static void requestUnlockThen(Activity activity, Runnable onUnlocked) {
        KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
        if (km == null || !km.isKeyguardLocked()) {
            onUnlocked.run();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                km.requestDismissKeyguard(activity, new KeyguardManager.KeyguardDismissCallback() {
                    @Override
                    public void onDismissSucceeded() {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            activity.runOnUiThread(onUnlocked);
                        }
                    }

                    @Override
                    public void onDismissError() {
                        if (!km.isKeyguardLocked() && !activity.isFinishing() && !activity.isDestroyed()) {
                            activity.runOnUiThread(onUnlocked);
                        }
                    }
                });
            } catch (Exception ignored) {
                if (!km.isKeyguardLocked()) onUnlocked.run();
            }
        } else {
            onUnlocked.run();
        }
    }
}
