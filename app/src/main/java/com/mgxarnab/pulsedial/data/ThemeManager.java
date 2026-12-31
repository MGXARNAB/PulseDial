package com.mgxarnab.pulsedial.data;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.mgxarnab.pulsedial.R;

public final class ThemeManager {

    public static final int MODE_DYNAMIC = 0;
    public static final int MODE_CYBER_MINT = 1;
    public static final int MODE_SAKURA_SILK = 2;
    public static final int MODE_MIDNIGHT_INDIGO = 3;
    public static final int MODE_SOLAR_AMBER = 4;
    public static final int MODE_AMOLED = 5;

    public static final int APPEARANCE_SYSTEM = 0;
    public static final int APPEARANCE_LIGHT = 1;
    public static final int APPEARANCE_DARK = 2;

    private static final String PREFS = "pulsedial_theme_prefs";
    private static final String KEY_MODE = "theme_mode_v2";
    private static final String KEY_APPEARANCE = "appearance_mode_v1";

    private ThemeManager() {}

    public static int getThemeMode(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int val = sp.getInt(KEY_MODE, MODE_DYNAMIC);
        return (val < 0 || val > MODE_AMOLED) ? MODE_DYNAMIC : val;
    }

    public static void setThemeMode(Context context, int mode) {
        int clamped = (mode < 0 || mode > MODE_AMOLED) ? MODE_DYNAMIC : mode;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_MODE, clamped)
                .apply();
        applyNightMode(context);
    }

    public static int getAppearanceMode(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int val = sp.getInt(KEY_APPEARANCE, APPEARANCE_SYSTEM);
        return (val < 0 || val > APPEARANCE_DARK) ? APPEARANCE_SYSTEM : val;
    }

    public static void setAppearanceMode(Context context, int appearance) {
        int clamped = (appearance < 0 || appearance > APPEARANCE_DARK) ? APPEARANCE_SYSTEM : appearance;
        SharedPreferences.Editor ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        ed.putInt(KEY_APPEARANCE, clamped);
        // AMOLED is dark-only; switch back to Dynamic when leaving Dark appearance.
        if (clamped != APPEARANCE_DARK && getThemeMode(context) == MODE_AMOLED) {
            ed.putInt(KEY_MODE, MODE_DYNAMIC);
        }
        ed.apply();
        applyNightMode(context);
    }

    public static void applyNightMode(Context context) {
        int pack = getThemeMode(context);
        if (pack == MODE_AMOLED) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            return;
        }
        int appearance = getAppearanceMode(context);
        if (appearance == APPEARANCE_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (appearance == APPEARANCE_DARK) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static void applyActivityTheme(Activity activity) {
        int mode = getThemeMode(activity);
        switch (mode) {
            case MODE_CYBER_MINT:
                activity.setTheme(R.style.Theme_PulseDial_CyberMint);
                break;
            case MODE_SAKURA_SILK:
                activity.setTheme(R.style.Theme_PulseDial_SakuraSilk);
                break;
            case MODE_MIDNIGHT_INDIGO:
                activity.setTheme(R.style.Theme_PulseDial_MidnightIndigo);
                break;
            case MODE_SOLAR_AMBER:
                activity.setTheme(R.style.Theme_PulseDial_SolarAmber);
                break;
            case MODE_AMOLED:
                activity.setTheme(R.style.Theme_PulseDial_Amoled);
                break;
            case MODE_DYNAMIC:
            default:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    activity.setTheme(R.style.Theme_PulseDial_Dynamic);
                    DynamicColors.applyToActivityIfAvailable(activity);
                } else {
                    activity.setTheme(R.style.Theme_PulseDial_Expressive);
                }
                break;
        }
    }

    public static String getThemeLabel(int mode) {
        switch (mode) {
            case MODE_CYBER_MINT: return "Mint";
            case MODE_SAKURA_SILK: return "Rose";
            case MODE_MIDNIGHT_INDIGO: return "Indigo";
            case MODE_SOLAR_AMBER: return "Amber";
            case MODE_AMOLED: return "AMOLED Black";
            case MODE_DYNAMIC:
            default: return "Dynamic";
        }
    }

    public static String getAppearanceLabel(int appearance) {
        switch (appearance) {
            case APPEARANCE_LIGHT: return "Light";
            case APPEARANCE_DARK: return "Dark";
            case APPEARANCE_SYSTEM:
            default: return "System";
        }
    }

    public static String getCombinedSummary(Context context) {
        int pack = getThemeMode(context);
        if (pack == MODE_AMOLED) return "AMOLED Black · Dark";
        return getThemeLabel(pack) + " · " + getAppearanceLabel(getAppearanceMode(context));
    }

    public static String[] getAllThemeLabels() {
        return new String[]{
                getThemeLabel(MODE_DYNAMIC),
                getThemeLabel(MODE_CYBER_MINT),
                getThemeLabel(MODE_SAKURA_SILK),
                getThemeLabel(MODE_MIDNIGHT_INDIGO),
                getThemeLabel(MODE_SOLAR_AMBER),
                getThemeLabel(MODE_AMOLED)
        };
    }
}
