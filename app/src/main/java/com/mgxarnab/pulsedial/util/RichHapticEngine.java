package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import com.mgxarnab.pulsedial.data.DialerSettings;

public final class RichHapticEngine {

    public static final int STYLE_KEY_TICK = 0;
    public static final int STYLE_CLICK = 1;
    public static final int STYLE_HEAVY_CLICK = 2;
    public static final int STYLE_SUCCESS = 3;
    public static final int STYLE_WARNING = 4;
    public static final int STYLE_DETENT = 5;

    private static final long MIN_KEY_TICK_MS = 18L;
    private static final long MIN_CLICK_MS = 28L;
    private static final long MIN_PRIORITY_MS = 35L;

    private static volatile Vibrator cachedVibrator;
    private static volatile long lastKeyTickMs = -1000L;
    private static volatile long lastClickMs = -1000L;
    private static volatile long lastPriorityMs = -1000L;
    private static volatile int lastPriorityStyle = -1;

    private RichHapticEngine() {}

    public static void perform(Context context, int style) {
        if (context == null) return;
        if (style == STYLE_KEY_TICK && !DialerSettings.isDialpadHapticsEnabled(context)) return;

        long now = SystemClock.elapsedRealtime();
        if (shouldThrottle(style, now)) return;

        try {
            Vibrator vibrator = getVibrator(context);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            recordFired(style, now);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect effect = buildCompositionOrNull(vibrator, style);
                if (effect != null) {
                    vibrator.vibrate(effect);
                    return;
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                int predefined = mapPredefined(style);
                vibrator.vibrate(VibrationEffect.createPredefined(predefined));
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationForStyle(style), amplitudeForStyle(style)));
            } else {
                @SuppressWarnings("deprecation")
                long dur = durationForStyle(style);
                vibrator.vibrate(dur);
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean shouldThrottle(int style, long now) {
        if (style == STYLE_KEY_TICK || style == STYLE_DETENT) {
            long latest = Math.max(lastKeyTickMs, Math.max(lastClickMs, lastPriorityMs));
            return (now - latest) >= 0 && (now - latest) < MIN_KEY_TICK_MS;
        }
        if (style == STYLE_CLICK) {
            long latest = Math.max(lastClickMs, lastPriorityMs);
            return (now - latest) >= 0 && (now - latest) < MIN_CLICK_MS;
        }
        return lastPriorityStyle == style && (now - lastPriorityMs) >= 0 && (now - lastPriorityMs) < MIN_PRIORITY_MS;
    }

    private static void recordFired(int style, long now) {
        if (style == STYLE_KEY_TICK || style == STYLE_DETENT) {
            lastKeyTickMs = now;
        } else if (style == STYLE_CLICK) {
            lastClickMs = now;
        } else {
            lastPriorityMs = now;
            lastPriorityStyle = style;
        }
    }

    private static Vibrator getVibrator(Context context) {
        if (cachedVibrator != null) return cachedVibrator;
        Context app = context.getApplicationContext();
        Vibrator v = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            if (vm != null) v = vm.getDefaultVibrator();
        }
        if (v == null) {
            @SuppressWarnings("deprecation")
            Vibrator legacy = (Vibrator) app.getSystemService(Context.VIBRATOR_SERVICE);
            v = legacy;
        }
        cachedVibrator = v;
        return v;
    }

    private static VibrationEffect buildCompositionOrNull(Vibrator vibrator, int style) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null;
        try {
            if (style == STYLE_KEY_TICK && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                return VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
                        .compose();
            }
            if (style == STYLE_DETENT && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                return VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.78f)
                        .compose();
            }
            if (style == STYLE_CLICK && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                return VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f)
                        .compose();
            }
            if (style == STYLE_SUCCESS && vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK)) {
                return VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.65f)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 38)
                        .compose();
            }
            if ((style == STYLE_WARNING || style == STYLE_HEAVY_CLICK)
                    && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                return VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
                        .compose();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int mapPredefined(int style) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0;
        switch (style) {
            case STYLE_KEY_TICK:
            case STYLE_DETENT:
                return VibrationEffect.EFFECT_TICK;
            case STYLE_HEAVY_CLICK:
            case STYLE_WARNING:
                return VibrationEffect.EFFECT_HEAVY_CLICK;
            case STYLE_SUCCESS:
                return VibrationEffect.EFFECT_DOUBLE_CLICK;
            case STYLE_CLICK:
            default:
                return VibrationEffect.EFFECT_CLICK;
        }
    }

    private static long durationForStyle(int style) {
        switch (style) {
            case STYLE_KEY_TICK: return 10L;
            case STYLE_DETENT: return 14L;
            case STYLE_CLICK: return 18L;
            case STYLE_SUCCESS: return 32L;
            case STYLE_WARNING:
            case STYLE_HEAVY_CLICK:
            default: return 36L;
        }
    }

    private static int amplitudeForStyle(int style) {
        switch (style) {
            case STYLE_KEY_TICK: return 85;
            case STYLE_DETENT: return 130;
            case STYLE_CLICK: return 155;
            case STYLE_SUCCESS: return 210;
            case STYLE_WARNING:
            case STYLE_HEAVY_CLICK:
            default: return 235;
        }
    }
}
