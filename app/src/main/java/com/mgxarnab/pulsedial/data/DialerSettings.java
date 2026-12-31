package com.mgxarnab.pulsedial.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

public final class DialerSettings {

    public static final int GESTURE_SWIPE = 0;
    public static final int GESTURE_SINGLE_TAP = 1;

    public static final int SORT_FIRST_NAME = 0;
    public static final int SORT_LAST_NAME = 1;

    public static final int DIALPAD_SOFT_GLASS = 0;
    public static final int DIALPAD_CIRCLES = 1;
    public static final int DIALPAD_MINIMAL = 2;
    public static final int DIALPAD_SQUIRCLE = 3;

    public static final int ANSWER_ANIM_RIPPLE = 0;
    public static final int ANSWER_ANIM_FLASH = 1;
    public static final int ANSWER_ANIM_BLOOM = 2;
    public static final int ANSWER_ANIM_FADE = 3;

    private static final String PREFS = "pulsedial_settings_v1";

    private DialerSettings() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int getDialpadStyle(Context c) {
        return prefs(c).getInt("dialpad_style", DIALPAD_SOFT_GLASS);
    }

    public static void setDialpadStyle(Context c, int style) {
        prefs(c).edit().putInt("dialpad_style", style).apply();
    }

    public static String getDialpadStyleLabel(int style) {
        switch (style) {
            case DIALPAD_CIRCLES: return "Circles";
            case DIALPAD_MINIMAL: return "Minimal";
            case DIALPAD_SQUIRCLE: return "Squircle";
            case DIALPAD_SOFT_GLASS:
            default: return "Rounded Pills";
        }
    }

    public static int getAnswerAnimation(Context c) {
        return prefs(c).getInt("answer_animation", ANSWER_ANIM_RIPPLE);
    }

    public static void setAnswerAnimation(Context c, int anim) {
        prefs(c).edit().putInt("answer_animation", anim).apply();
    }

    public static String getAnswerAnimationLabel(int anim) {
        switch (anim) {
            case ANSWER_ANIM_FLASH: return "Radial Flash";
            case ANSWER_ANIM_BLOOM: return "Spring Bloom";
            case ANSWER_ANIM_FADE: return "Clean Fade";
            case ANSWER_ANIM_RIPPLE:
            default: return "Ripple Burst";
        }
    }

    public static boolean isFocusAutoAnswerVoiceEnabled(Context c) {
        return prefs(c).getBoolean("focus_auto_answer_voice", true);
    }

    public static void setFocusAutoAnswerVoiceEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("focus_auto_answer_voice", enabled).apply();
    }

    public static int getFocusAutoAnswerDelaySec(Context c) {
        return prefs(c).getInt("focus_auto_answer_delay_sec", 3);
    }

    public static void setFocusAutoAnswerDelaySec(Context c, int sec) {
        prefs(c).edit().putInt("focus_auto_answer_delay_sec", Math.max(1, Math.min(15, sec))).apply();
    }

    public static boolean isFocusAutoSmsEnabled(Context c) {
        return prefs(c).getBoolean("focus_auto_sms", false);
    }

    public static void setFocusAutoSmsEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("focus_auto_sms", enabled).apply();
    }

    public static boolean isFocusAllowFavourites(Context c) {
        return prefs(c).getBoolean("focus_allow_favourites", true);
    }

    public static void setFocusAllowFavourites(Context c, boolean allow) {
        prefs(c).edit().putBoolean("focus_allow_favourites", allow).apply();
    }

    public static boolean isBlockUnknownEnabled(Context c) {
        return prefs(c).getBoolean("block_unknown", false);
    }

    public static void setBlockUnknownEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("block_unknown", enabled).apply();
    }

    public static boolean isBlockNonContactsEnabled(Context c) {
        return prefs(c).getBoolean("block_non_contacts", false);
    }

    public static void setBlockNonContactsEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("block_non_contacts", enabled).apply();
    }

    public static boolean isAutoRecordUnknown(Context c) {
        return prefs(c).getBoolean("auto_record_unknown", false);
    }

    public static void setAutoRecordUnknown(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("auto_record_unknown", enabled).apply();
    }

    public static int getContactSortOrder(Context c) {
        return prefs(c).getInt("contact_sort", SORT_FIRST_NAME);
    }

    public static void setContactSortOrder(Context c, int order) {
        prefs(c).edit().putInt("contact_sort", order).apply();
    }

    public static int getIncomingGestureMode(Context c) {
        return prefs(c).getInt("incoming_gesture", GESTURE_SWIPE);
    }

    public static void setIncomingGestureMode(Context c, int mode) {
        prefs(c).edit().putInt("incoming_gesture", mode).apply();
    }

    public static boolean isFlipToSilenceEnabled(Context c) {
        return prefs(c).getBoolean("flip_to_silence", false);
    }

    public static void setFlipToSilenceEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("flip_to_silence", enabled).apply();
    }

    public static boolean isParallax3DEnabled(Context c) {
        return prefs(c).getBoolean("parallax_3d_cards", true);
    }

    public static void setParallax3DEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("parallax_3d_cards", enabled).apply();
    }

    public static boolean isChromaticCardTintEnabled(Context c) {
        return prefs(c).getBoolean("chromatic_card_tint", true);
    }

    public static void setChromaticCardTintEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("chromatic_card_tint", enabled).apply();
    }

    public static boolean isDialpadTonesEnabled(Context c) {
        return prefs(c).getBoolean("dialpad_tones", true);
    }

    public static void setDialpadTonesEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("dialpad_tones", enabled).apply();
    }

    public static boolean isDialpadHapticsEnabled(Context c) {
        return prefs(c).getBoolean("dialpad_haptics", true);
    }

    public static void setDialpadHapticsEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("dialpad_haptics", enabled).apply();
    }

    public static boolean isVibrateOnConnectEnabled(Context c) {
        return prefs(c).getBoolean("vibrate_on_connect", true);
    }

    public static void setVibrateOnConnectEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("vibrate_on_connect", enabled).apply();
    }

    public static boolean isKeepScreenOnCall(Context c) {
        return prefs(c).getBoolean("keep_screen_on_call", true);
    }

    public static void setKeepScreenOnCall(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("keep_screen_on_call", enabled).apply();
    }

    public static int getAppIconIndex(Context c) {
        return prefs(c).getInt("app_icon_idx", 0);
    }

    public static void setAppIconIndex(Context c, int idx) {
        prefs(c).edit().putInt("app_icon_idx", idx).apply();
    }

    public static String getTtsEnginePackage(Context c) {
        return prefs(c).getString("tts_engine_pkg", "");
    }

    public static void setTtsEnginePackage(Context c, String pkg) {
        prefs(c).edit().putString("tts_engine_pkg", pkg == null ? "" : pkg.trim()).apply();
    }

    public static String getTtsVoiceName(Context c) {
        return prefs(c).getString("tts_voice_name", "");
    }

    public static void setTtsVoiceName(Context c, String name) {
        prefs(c).edit().putString("tts_voice_name", name == null ? "" : name.trim()).apply();
    }

    public static float getTtsSpeechRate(Context c) {
        return prefs(c).getFloat("tts_speech_rate", 0.96f);
    }

    public static void setTtsSpeechRate(Context c, float rate) {
        prefs(c).edit().putFloat("tts_speech_rate", Math.max(0.5f, Math.min(1.8f, rate))).apply();
    }

    public static float getTtsPitch(Context c) {
        return prefs(c).getFloat("tts_pitch", 1.0f);
    }

    public static void setTtsPitch(Context c, float pitch) {
        prefs(c).edit().putFloat("tts_pitch", Math.max(0.6f, Math.min(1.6f, pitch))).apply();
    }

    public static boolean isFlashOnRingEnabled(Context c) {
        return prefs(c).getBoolean("flash_on_ring", false);
    }

    public static void setFlashOnRingEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("flash_on_ring", enabled).apply();
    }

    public static boolean isPostCallSheetEnabled(Context c) {
        return prefs(c).getBoolean("post_call_sheet", true);
    }

    public static void setPostCallSheetEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("post_call_sheet", enabled).apply();
    }

    public static boolean isAutoSpeakerEarAwayEnabled(Context c) {
        return prefs(c).getBoolean("auto_speaker_ear_away", false);
    }

    public static void setAutoSpeakerEarAwayEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("auto_speaker_ear_away", enabled).apply();
    }

    public static boolean isAnnounceCallerNameEnabled(Context c) {
        return prefs(c).getBoolean("announce_caller_name", false);
    }

    public static void setAnnounceCallerNameEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("announce_caller_name", enabled).apply();
    }

    public static boolean isCallMilestoneBuzzEnabled(Context c) {
        return prefs(c).getBoolean("call_milestone_buzz", false);
    }

    public static void setCallMilestoneBuzzEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("call_milestone_buzz", enabled).apply();
    }

    public static boolean isRememberContactSimEnabled(Context c) {
        return prefs(c).getBoolean("remember_contact_sim", true);
    }

    public static void setRememberContactSimEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("remember_contact_sim", enabled).apply();
    }

    public static JSONObject exportCoreSettingsJson(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("dialpad_style", getDialpadStyle(c));
            o.put("answer_animation", getAnswerAnimation(c));
            o.put("focus_auto_answer_voice", isFocusAutoAnswerVoiceEnabled(c));
            o.put("focus_auto_answer_delay_sec", getFocusAutoAnswerDelaySec(c));
            o.put("focus_auto_sms", isFocusAutoSmsEnabled(c));
            o.put("focus_allow_favourites", isFocusAllowFavourites(c));
            o.put("block_unknown", isBlockUnknownEnabled(c));
            o.put("block_non_contacts", isBlockNonContactsEnabled(c));
            o.put("auto_record_unknown", isAutoRecordUnknown(c));
            o.put("contact_sort", getContactSortOrder(c));
            o.put("incoming_gesture", getIncomingGestureMode(c));
            o.put("flip_to_silence", isFlipToSilenceEnabled(c));
            o.put("parallax_3d_cards", isParallax3DEnabled(c));
            o.put("chromatic_card_tint", isChromaticCardTintEnabled(c));
            o.put("dialpad_tones", isDialpadTonesEnabled(c));
            o.put("dialpad_haptics", isDialpadHapticsEnabled(c));
            o.put("vibrate_on_connect", isVibrateOnConnectEnabled(c));
            o.put("keep_screen_on_call", isKeepScreenOnCall(c));
            o.put("flash_on_ring", isFlashOnRingEnabled(c));
            o.put("post_call_sheet", isPostCallSheetEnabled(c));
            o.put("auto_speaker_ear_away", isAutoSpeakerEarAwayEnabled(c));
            o.put("announce_caller_name", isAnnounceCallerNameEnabled(c));
            o.put("call_milestone_buzz", isCallMilestoneBuzzEnabled(c));
            o.put("remember_contact_sim", isRememberContactSimEnabled(c));
            o.put("tts_speech_rate", (double) getTtsSpeechRate(c));
            o.put("tts_pitch", (double) getTtsPitch(c));
        } catch (Exception ignored) {
        }
        return o;
    }

    public static void importCoreSettingsJson(Context c, JSONObject o) {
        if (o == null) return;
        if (o.has("dialpad_style")) setDialpadStyle(c, o.optInt("dialpad_style", DIALPAD_SOFT_GLASS));
        if (o.has("answer_animation")) setAnswerAnimation(c, o.optInt("answer_animation", ANSWER_ANIM_RIPPLE));
        if (o.has("focus_auto_answer_voice")) setFocusAutoAnswerVoiceEnabled(c, o.optBoolean("focus_auto_answer_voice", true));
        if (o.has("focus_auto_answer_delay_sec")) setFocusAutoAnswerDelaySec(c, o.optInt("focus_auto_answer_delay_sec", 3));
        if (o.has("focus_auto_sms")) setFocusAutoSmsEnabled(c, o.optBoolean("focus_auto_sms", false));
        if (o.has("focus_allow_favourites")) setFocusAllowFavourites(c, o.optBoolean("focus_allow_favourites", true));
        if (o.has("block_unknown")) setBlockUnknownEnabled(c, o.optBoolean("block_unknown", false));
        if (o.has("block_non_contacts")) setBlockNonContactsEnabled(c, o.optBoolean("block_non_contacts", false));
        if (o.has("auto_record_unknown")) setAutoRecordUnknown(c, o.optBoolean("auto_record_unknown", false));
        if (o.has("contact_sort")) setContactSortOrder(c, o.optInt("contact_sort", SORT_FIRST_NAME));
        if (o.has("incoming_gesture")) setIncomingGestureMode(c, o.optInt("incoming_gesture", GESTURE_SWIPE));
        if (o.has("flip_to_silence")) setFlipToSilenceEnabled(c, o.optBoolean("flip_to_silence", false));
        if (o.has("parallax_3d_cards")) setParallax3DEnabled(c, o.optBoolean("parallax_3d_cards", true));
        if (o.has("chromatic_card_tint")) setChromaticCardTintEnabled(c, o.optBoolean("chromatic_card_tint", true));
        if (o.has("dialpad_tones")) setDialpadTonesEnabled(c, o.optBoolean("dialpad_tones", true));
        if (o.has("dialpad_haptics")) setDialpadHapticsEnabled(c, o.optBoolean("dialpad_haptics", true));
        if (o.has("vibrate_on_connect")) setVibrateOnConnectEnabled(c, o.optBoolean("vibrate_on_connect", true));
        if (o.has("keep_screen_on_call")) setKeepScreenOnCall(c, o.optBoolean("keep_screen_on_call", true));
        if (o.has("flash_on_ring")) setFlashOnRingEnabled(c, o.optBoolean("flash_on_ring", false));
        if (o.has("post_call_sheet")) setPostCallSheetEnabled(c, o.optBoolean("post_call_sheet", true));
        if (o.has("auto_speaker_ear_away")) setAutoSpeakerEarAwayEnabled(c, o.optBoolean("auto_speaker_ear_away", false));
        if (o.has("announce_caller_name")) setAnnounceCallerNameEnabled(c, o.optBoolean("announce_caller_name", false));
        if (o.has("call_milestone_buzz")) setCallMilestoneBuzzEnabled(c, o.optBoolean("call_milestone_buzz", false));
        if (o.has("remember_contact_sim")) setRememberContactSimEnabled(c, o.optBoolean("remember_contact_sim", true));
        if (o.has("tts_speech_rate")) setTtsSpeechRate(c, (float) o.optDouble("tts_speech_rate", 0.96));
        if (o.has("tts_pitch")) setTtsPitch(c, (float) o.optDouble("tts_pitch", 1.0));
    }
}
