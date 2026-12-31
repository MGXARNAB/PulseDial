package com.mgxarnab.pulsedial.data;

import android.graphics.Color;

import java.io.File;

public class CallingCard {

    public static final String DEFAULT_KEY = "DEFAULT";

    public static final int MEDIA_NONE = 0;
    public static final int MEDIA_PHOTO = 1;
    public static final int MEDIA_VIDEO = 2;

    public static final int LAYOUT_TOP = 0;
    public static final int LAYOUT_CENTER = 1;
    public static final int LAYOUT_BOTTOM = 2;

    public static final int FONT_POSTER_BOLD = 0;
    public static final int FONT_EDITORIAL = 1;
    public static final int FONT_MONO = 2;
    public static final int FONT_CONDENSED = 3;

    public static final int FILTER_NATURAL = 0;
    public static final int FILTER_NOIR = 1;
    public static final int FILTER_WARM = 2;
    public static final int FILTER_COOL = 3;
    public static final int FILTER_VIVID = 4;
    public static final int FILTER_DIM = 5;

    public static final int ANIM_NONE = 0;
    public static final int ANIM_BREATHING_GLOW = 1;
    public static final int ANIM_KINETIC_FLOAT = 2;
    public static final int ANIM_SHIMMER_PULSE = 3;

    public static final int THEME_AUTO = 0;
    public static final int THEME_MONET_VIOLET = 1;
    public static final int THEME_CYBER_MINT = 2;
    public static final int THEME_SAKURA_ROSE = 3;
    public static final int THEME_OCEAN_CYAN = 4;
    public static final int THEME_SOLAR_GOLD = 5;
    public static final int THEME_OBSIDIAN_ICE = 6;

    public static final int VIBE_DEFAULT = 0;
    public static final int VIBE_HEARTBEAT = 1;
    public static final int VIBE_RAPID = 2;
    public static final int VIBE_WAVE = 3;
    public static final int VIBE_SILENT = 4;

    public String phoneKey;
    public String displayLabel;
    public int mediaType;
    public String localPath;
    public String fallbackPhotoPath;
    public long trimStartMs;
    public long trimEndMs;
    public int layoutStyle;
    public int fontStyle;
    public int filterStyle;
    public int nameAnimStyle;
    public int contactTheme;
    public int vibrationPattern;
    public float scrimIntensity;
    public boolean autoSpeaker;

    public CallingCard() {
        this.phoneKey = DEFAULT_KEY;
        this.displayLabel = "Default";
        this.mediaType = MEDIA_NONE;
        this.localPath = "";
        this.fallbackPhotoPath = "";
        this.trimStartMs = 0L;
        this.trimEndMs = 0L;
        this.layoutStyle = LAYOUT_TOP;
        this.fontStyle = FONT_POSTER_BOLD;
        this.filterStyle = FILTER_NATURAL;
        this.nameAnimStyle = ANIM_NONE;
        this.contactTheme = THEME_AUTO;
        this.vibrationPattern = VIBE_DEFAULT;
        this.scrimIntensity = 0.55f;
        this.autoSpeaker = false;
    }

    public CallingCard copy() {
        CallingCard c = new CallingCard();
        c.phoneKey = this.phoneKey;
        c.displayLabel = this.displayLabel;
        c.mediaType = this.mediaType;
        c.localPath = this.localPath;
        c.fallbackPhotoPath = this.fallbackPhotoPath;
        c.trimStartMs = this.trimStartMs;
        c.trimEndMs = this.trimEndMs;
        c.layoutStyle = this.layoutStyle;
        c.fontStyle = this.fontStyle;
        c.filterStyle = this.filterStyle;
        c.nameAnimStyle = this.nameAnimStyle;
        c.contactTheme = this.contactTheme;
        c.vibrationPattern = this.vibrationPattern;
        c.scrimIntensity = this.scrimIntensity;
        c.autoSpeaker = this.autoSpeaker;
        return c;
    }

    public boolean hasValidMediaFile() {
        return mediaType != MEDIA_NONE && localPath != null && !localPath.isEmpty() && new File(localPath).exists();
    }

    public boolean hasValidFallbackPhoto() {
        return fallbackPhotoPath != null && !fallbackPhotoPath.isEmpty() && new File(fallbackPhotoPath).exists();
    }

    public String getMediaSummary() {
        if (mediaType == MEDIA_VIDEO && hasValidMediaFile()) return "Looping video";
        if (mediaType == MEDIA_PHOTO && hasValidMediaFile()) return "Photo card";
        return "Dynamic backdrop";
    }

    public static String getThemeName(int t) {
        switch (t) {
            case THEME_MONET_VIOLET: return "Violet";
            case THEME_CYBER_MINT: return "Cyber Mint";
            case THEME_SAKURA_ROSE: return "Sakura";
            case THEME_OCEAN_CYAN: return "Ocean";
            case THEME_SOLAR_GOLD: return "Solar Gold";
            case THEME_OBSIDIAN_ICE: return "Ice White";
            case THEME_AUTO:
            default: return "Auto";
        }
    }

    public static int getThemeAccentColor(int t) {
        switch (t) {
            case THEME_MONET_VIOLET: return Color.parseColor("#C9B2FF");
            case THEME_CYBER_MINT: return Color.parseColor("#4EE2BA");
            case THEME_SAKURA_ROSE: return Color.parseColor("#FFB1C8");
            case THEME_OCEAN_CYAN: return Color.parseColor("#7DD3FC");
            case THEME_SOLAR_GOLD: return Color.parseColor("#FCD34D");
            case THEME_OBSIDIAN_ICE: return Color.parseColor("#E2E8F0");
            default: return 0;
        }
    }

    public static String getVibrationName(int v) {
        switch (v) {
            case VIBE_HEARTBEAT: return "Heartbeat";
            case VIBE_RAPID: return "Rapid";
            case VIBE_WAVE: return "Wave";
            case VIBE_SILENT: return "Silent";
            case VIBE_DEFAULT:
            default: return "Default";
        }
    }

    public static long[] getVibrationTimings(int v) {
        switch (v) {
            case VIBE_HEARTBEAT: return new long[]{0, 140, 110, 220, 680};
            case VIBE_RAPID: return new long[]{0, 120, 120, 120, 120, 120, 500};
            case VIBE_WAVE: return new long[]{0, 380, 260, 520, 420};
            default: return null;
        }
    }

    public static String normalizePhoneKey(String rawNumber) {
        if (rawNumber == null) return DEFAULT_KEY;
        String trimmed = rawNumber.trim();
        if (trimmed.isEmpty()) return DEFAULT_KEY;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isDigit(ch)) digits.append(ch);
        }
        if (digits.length() == 0) return DEFAULT_KEY;
        if (digits.length() > 10) return digits.substring(digits.length() - 10);
        return digits.toString();
    }
}
