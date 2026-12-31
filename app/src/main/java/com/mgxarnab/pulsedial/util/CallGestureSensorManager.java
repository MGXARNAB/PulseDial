package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

public class CallGestureSensorManager implements SensorEventListener {

    public interface Callback {
        void onProximityChanged(boolean isNear);
        void onFlipFaceDown();
        void onParallaxTilt(float normX, float normY);
    }

    private final SensorManager sensorManager;
    private final Sensor proximitySensor;
    private final Sensor accelerometer;
    private final Callback callback;

    private boolean listening = false;
    private boolean flipEnabled = false;
    private boolean parallaxEnabled = false;
    private boolean isNearEar = false;

    private boolean wasFaceUp = false;
    private long faceDownStartMs = 0L;
    private boolean flippedThisCall = false;

    private float smoothX = 0f;
    private float smoothY = 0f;
    private float baselineY = 5.5f;
    private boolean hasBaselineY = false;

    public CallGestureSensorManager(Context context, Callback callback) {
        this.sensorManager = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        this.proximitySensor = sensorManager != null ? sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) : null;
        this.accelerometer = sensorManager != null ? sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) : null;
        this.callback = callback;
    }

    public void start(boolean enableProximity, boolean enableFlip, boolean enableParallax) {
        stop();
        if (sensorManager == null) return;
        this.flipEnabled = enableFlip;
        this.parallaxEnabled = enableParallax;
        this.wasFaceUp = false;
        this.faceDownStartMs = 0L;
        this.flippedThisCall = false;
        this.hasBaselineY = false;
        this.smoothX = 0f;
        this.smoothY = 0f;

        boolean any = false;
        if (enableProximity && proximitySensor != null) {
            try {
                any |= sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL);
            } catch (Exception ignored) {
            }
        }
        if ((enableFlip || enableParallax) && accelerometer != null) {
            try {
                int rate = enableParallax ? SensorManager.SENSOR_DELAY_GAME : SensorManager.SENSOR_DELAY_UI;
                any |= sensorManager.registerListener(this, accelerometer, rate);
            } catch (Exception ignored) {
            }
        }
        listening = any;
    }

    public void stop() {
        if (!listening || sensorManager == null) return;
        try {
            sensorManager.unregisterListener(this);
        } catch (Exception ignored) {
        }
        listening = false;
        flipEnabled = false;
        parallaxEnabled = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.sensor == null || event.values == null) return;
        int type = event.sensor.getType();
        if (type == Sensor.TYPE_PROXIMITY && event.values.length > 0) {
            float dist = event.values[0];
            float maxRange = proximitySensor != null ? proximitySensor.getMaximumRange() : 5f;
            boolean near = (dist == 0f) || (dist < maxRange && dist < 5f);
            isNearEar = near;
            if (callback != null) callback.onProximityChanged(near);
        } else if (type == Sensor.TYPE_ACCELEROMETER && event.values.length >= 3) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            if (flipEnabled && !flippedThisCall) {
                if (z > 3.0f) {
                    wasFaceUp = true;
                    faceDownStartMs = 0L;
                } else if (wasFaceUp && z < -8.2f && Math.abs(x) < 3.0f && Math.abs(y) < 3.0f) {
                    long now = SystemClock.elapsedRealtime();
                    if (faceDownStartMs == 0L) {
                        faceDownStartMs = now;
                    } else if (now - faceDownStartMs >= 650L) {
                        flippedThisCall = true;
                        faceDownStartMs = 0L;
                        if (callback != null) callback.onFlipFaceDown();
                    }
                } else {
                    faceDownStartMs = 0L;
                }
            }

            if (parallaxEnabled && !isNearEar && callback != null) {
                if (!hasBaselineY) {
                    baselineY = Math.max(1.5f, Math.min(8.5f, y));
                    hasBaselineY = true;
                }
                float targetX = clamp(-x / 5.5f, -1f, 1f);
                float targetY = clamp((y - baselineY) / 4.5f, -1f, 1f);
                smoothX += (targetX - smoothX) * 0.14f;
                smoothY += (targetY - smoothY) * 0.14f;
                callback.onParallaxTilt(smoothX, smoothY);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
