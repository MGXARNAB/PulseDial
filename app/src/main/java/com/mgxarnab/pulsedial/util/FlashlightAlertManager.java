package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;

import com.mgxarnab.pulsedial.data.AppExecutors;

public final class FlashlightAlertManager {

    private static volatile boolean flashing = false;
    private static volatile boolean torchOn = false;
    private static String cachedCameraId = null;
    private static Context appCtx = null;

    private static final Runnable BLINK_TASK = new Runnable() {
        @Override
        public void run() {
            if (!flashing || appCtx == null) return;
            torchOn = !torchOn;
            setTorch(appCtx, torchOn);
            AppExecutors.mainDelayed(this, torchOn ? 240L : 520L);
        }
    };

    private FlashlightAlertManager() {}

    public static synchronized void start(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || context == null) return;
        stop(context);
        appCtx = context.getApplicationContext();
        cachedCameraId = resolveBackFlashCameraId(appCtx);
        if (cachedCameraId == null) return;
        flashing = true;
        torchOn = false;
        AppExecutors.main(BLINK_TASK);
    }

    public static synchronized void stop(Context context) {
        flashing = false;
        AppExecutors.removeMainCallbacks(BLINK_TASK);
        Context ctx = context != null ? context.getApplicationContext() : appCtx;
        if (torchOn && ctx != null) {
            setTorch(ctx, false);
        }
        torchOn = false;
    }

    private static String resolveBackFlashCameraId(Context context) {
        try {
            CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash) && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return id;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void setTorch(Context context, boolean on) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || cachedCameraId == null) return;
        try {
            CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) cm.setTorchMode(cachedCameraId, on);
        } catch (Exception ignored) {
        }
    }
}
