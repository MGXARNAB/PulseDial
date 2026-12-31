package com.mgxarnab.pulsedial.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import com.mgxarnab.pulsedial.data.DialerSettings;

public final class AppIconManager {

    private static final String[] ALIASES = new String[]{
            "com.mgxarnab.pulsedial.LauncherDefault",
            "com.mgxarnab.pulsedial.LauncherObsidian",
            "com.mgxarnab.pulsedial.LauncherEmerald",
            "com.mgxarnab.pulsedial.LauncherCrimson",
            "com.mgxarnab.pulsedial.LauncherOcean"
    };

    private static final String[] LABELS = new String[]{
            "Pulse Violet (Default)",
            "Obsidian Dark",
            "Emerald Mint",
            "Crimson Rose",
            "Ocean Blue"
    };

    private AppIconManager() {}

    public static String[] getIconLabels() {
        return LABELS;
    }

    public static String getCurrentIconLabel(Context context) {
        int idx = DialerSettings.getAppIconIndex(context);
        if (idx < 0 || idx >= LABELS.length) idx = 0;
        return LABELS[idx];
    }

    public static void applyIcon(Context context, int targetIndex) {
        if (targetIndex < 0 || targetIndex >= ALIASES.length) targetIndex = 0;
        PackageManager pm = context.getPackageManager();
        String pkg = context.getPackageName();

        // Enable target alias before disabling others so the launcher does not drop the app shortcut.
        pm.setComponentEnabledSetting(
                new ComponentName(pkg, ALIASES[targetIndex]),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
        );
        for (int i = 0; i < ALIASES.length; i++) {
            if (i == targetIndex) continue;
            pm.setComponentEnabledSetting(
                    new ComponentName(pkg, ALIASES[i]),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
            );
        }
        DialerSettings.setAppIconIndex(context, targetIndex);
    }
}
