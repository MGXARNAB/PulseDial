package com.mgxarnab.pulsedial;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.ThemeManager;
import com.mgxarnab.pulsedial.telecom.CallNotificationManager;
import com.mgxarnab.pulsedial.telecom.SimManager;
import com.mgxarnab.pulsedial.ui.ExpressiveShapeHelper;
import com.mgxarnab.pulsedial.ui.ExpressiveSheetHelper;
import com.mgxarnab.pulsedial.ui.SpringAnimHelper;
import com.mgxarnab.pulsedial.util.AppIconManager;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyActivityTheme(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        listContainer = findViewById(R.id.settingsListContainer);
        findViewById(R.id.btnSettingsBack).setOnClickListener(v -> finish());

        applyInsets();
        buildEssentialRows(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (listContainer != null && listContainer.getChildCount() > 0) {
            buildEssentialRows(false);
        }
    }

    private void applyInsets() {
        View topBar = findViewById(R.id.settingsTopBar);
        View root = findViewById(R.id.settingsRoot);
        float d = getResources().getDisplayMetrics().density;
        int topBase = Math.round(10 * d);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topBar.setPadding(topBar.getPaddingLeft(), bars.top + topBase, topBar.getPaddingRight(), topBar.getPaddingBottom());
            root.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });
    }

    private static class RowSpec {
        final int iconRes;
        final String title;
        final String summary;
        final Runnable onClick;

        RowSpec(int iconRes, String title, String summary, Runnable onClick) {
            this.iconRes = iconRes;
            this.title = title;
            this.summary = summary;
            this.onClick = onClick;
        }
    }

    private void buildEssentialRows(boolean animate) {
        listContainer.removeAllViews();
        List<RowSpec> rows = new ArrayList<>();

        String sortLabel = DialerSettings.getContactSortOrder(this) == DialerSettings.SORT_LAST_NAME
                ? "Sort by last name" : "Sort by first name";
        String simSummary = (DialerSettings.isRememberContactSimEnabled(this) ? "Per-contact SIM on" : "Default SIM")
                + " · " + sortLabel;

        rows.add(new RowSpec(
                R.drawable.ic_palette,
                "Theme & Appearance",
                ThemeManager.getCombinedSummary(this),
                this::showThemePackSheet
        ));
        rows.add(new RowSpec(
                R.drawable.ic_dialpad,
                "Dialpad Style",
                DialerSettings.getDialpadStyleLabel(DialerSettings.getDialpadStyle(this)),
                this::showDialpadStyleSheet
        ));
        rows.add(new RowSpec(
                R.drawable.ic_app_icon,
                "App Icon",
                AppIconManager.getCurrentIconLabel(this),
                this::showAppIconSheet
        ));
        rows.add(new RowSpec(
                R.drawable.ic_gesture,
                "Gestures & Motion",
                DialerSettings.getAnswerAnimationLabel(DialerSettings.getAnswerAnimation(this)),
                this::showGesturesAndAnimsSheet
        ));
        rows.add(new RowSpec(
                R.drawable.ic_speaker,
                "Calls, Audio & Haptics",
                (DialerSettings.isDialpadTonesEnabled(this) ? "Tones on" : "Tones off")
                        + " · "
                        + (DialerSettings.isDialpadHapticsEnabled(this) ? "Haptics on" : "Haptics off"),
                this::showSoundsHapticsSheet
        ));
        rows.add(new RowSpec(
                R.drawable.ic_sim,
                "SIM, Contacts & Permissions",
                simSummary,
                this::showSimAndPermissionsSheet
        ));

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < rows.size(); i++) {
            RowSpec spec = rows.get(i);
            View v = inflater.inflate(R.layout.item_setting_row, listContainer, false);
            MaterialCardView card = v.findViewById(R.id.settingRowCard);
            ImageView icon = v.findViewById(R.id.ivSettingIcon);
            TextView title = v.findViewById(R.id.tvSettingTitle);
            TextView summary = v.findViewById(R.id.tvSettingSummary);

            icon.setImageResource(spec.iconRes);
            title.setText(spec.title);
            summary.setText(spec.summary);
            summary.setVisibility(View.VISIBLE);
            ExpressiveShapeHelper.applyGroupedCorners(card, i, rows.size());

            card.setOnClickListener(clicked -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
                SpringAnimHelper.bounce(clicked);
                spec.onClick.run();
            });
            listContainer.addView(v);
        }
        if (animate) {
            SpringAnimHelper.staggerChildren(listContainer);
        }
    }

    private void showThemePackSheet() {
        int currentPack = ThemeManager.getThemeMode(this);
        int currentAppearance = ThemeManager.getAppearanceMode(this);
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_palette, "Theme", null
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Appearance", 2);
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"System", "Light", "Dark"},
                currentPack == ThemeManager.MODE_AMOLED ? ThemeManager.APPEARANCE_DARK : currentAppearance,
                idx -> {
                    ThemeManager.setAppearanceMode(this, idx);
                    frame.dialog.dismiss();
                    recreate();
                }
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Color Palette", 8);
        int monetSwatch = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#6750A4"));
        String[] labels = ThemeManager.getAllThemeLabels();
        int[] swatches = new int[]{
                monetSwatch,
                Color.parseColor("#00A884"),
                Color.parseColor("#D45B84"),
                Color.parseColor("#3B82F6"),
                Color.parseColor("#D98A00"),
                Color.parseColor("#0A0A10")
        };
        String[] subs = new String[]{
                "Follows wallpaper",
                "Mint · Light & Dark",
                "Rose · Light & Dark",
                "Indigo · Light & Dark",
                "Amber · Light & Dark",
                "Pure black"
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            ExpressiveSheetHelper.addChoiceCard(
                    frame.body, labels[i], subs[i], i == currentPack, swatches[i], 0, i, labels.length,
                    () -> {
                        ThemeManager.setThemeMode(this, idx);
                        frame.dialog.dismiss();
                        recreate();
                    }
            );
        }
        frame.show();
    }

    private void showDialpadStyleSheet() {
        int cur = DialerSettings.getDialpadStyle(this);
        String[] styles = new String[]{
                DialerSettings.getDialpadStyleLabel(DialerSettings.DIALPAD_SOFT_GLASS),
                DialerSettings.getDialpadStyleLabel(DialerSettings.DIALPAD_CIRCLES),
                DialerSettings.getDialpadStyleLabel(DialerSettings.DIALPAD_MINIMAL),
                DialerSettings.getDialpadStyleLabel(DialerSettings.DIALPAD_SQUIRCLE)
        };
        String[] subs = new String[]{
                "Rounded keys",
                "Circular keys",
                "Borderless digits",
                "Squircle keys"
        };
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this,
                R.drawable.ic_dialpad,
                "Dialpad Style",
                "Applied live to your keypad",
                styles,
                subs,
                null,
                cur,
                which -> {
                    DialerSettings.setDialpadStyle(this, which);
                    buildEssentialRows(false);
                }
        );
    }

    private void showAppIconSheet() {
        int cur = DialerSettings.getAppIconIndex(this);
        int[] swatches = new int[]{
                Color.parseColor("#6D28D9"),
                Color.parseColor("#0B0B10"),
                Color.parseColor("#10B981"),
                Color.parseColor("#F43F5E"),
                Color.parseColor("#38BDF8")
        };
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this,
                R.drawable.ic_app_icon,
                "App Icon",
                "Switch your launcher icon style",
                AppIconManager.getIconLabels(),
                null,
                swatches,
                cur,
                which -> {
                    AppIconManager.applyIcon(this, which);
                    buildEssentialRows(false);
                    Toast.makeText(this, "Launcher icon updated", Toast.LENGTH_SHORT).show();
                }
        );
    }

    private void showGesturesAndAnimsSheet() {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_gesture, "Gestures & Motion", null
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Incoming Call Controls", 2);
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"Swipe dock", "Single-tap buttons"},
                DialerSettings.getIncomingGestureMode(this),
                idx -> {
                    DialerSettings.setIncomingGestureMode(this, idx);
                    buildEssentialRows(false);
                }
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Answer Animation", 4);
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"Ripple Burst", "Radial Flash", "Spring Bloom", "Clean Fade"},
                DialerSettings.getAnswerAnimation(this),
                idx -> {
                    DialerSettings.setAnswerAnimation(this, idx);
                    buildEssentialRows(false);
                }
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Sensors & Visuals", 6);
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Auto-speaker away from ear", "Switch to speaker when pulled from ear",
                DialerSettings.isAutoSpeakerEarAwayEnabled(this), 0, 5,
                c -> DialerSettings.setAutoSpeakerEarAwayEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Flip face-down to silence", "Silence ringer when phone is flipped",
                DialerSettings.isFlipToSilenceEnabled(this), 1, 5,
                c -> DialerSettings.setFlipToSilenceEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Parallax card depth", "Subtle tilt motion on calling cards",
                DialerSettings.isParallax3DEnabled(this), 2, 5,
                c -> DialerSettings.setParallax3DEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Match controls to card", "Tint call controls from card palette",
                DialerSettings.isChromaticCardTintEnabled(this), 3, 5,
                c -> DialerSettings.setChromaticCardTintEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Post-call action sheet", "Quick actions after a call ends",
                DialerSettings.isPostCallSheetEnabled(this), 4, 5,
                c -> DialerSettings.setPostCallSheetEnabled(this, c)
        );

        frame.show();
    }

    private void showSoundsHapticsSheet() {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_speaker, "Calls, Audio & Haptics", null
        );

        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Announce caller name", "Speaks caller name while ringing",
                DialerSettings.isAnnounceCallerNameEnabled(this), 0, 8,
                c -> DialerSettings.setAnnounceCallerNameEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Auto-record unknown callers", "Record active calls from unsaved numbers",
                DialerSettings.isAutoRecordUnknown(this), 1, 8,
                c -> DialerSettings.setAutoRecordUnknown(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "5-minute call pulse", "Subtle buzz every 5 minutes in call",
                DialerSettings.isCallMilestoneBuzzEnabled(this), 2, 8,
                c -> DialerSettings.setCallMilestoneBuzzEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Dialpad DTMF tones", null,
                DialerSettings.isDialpadTonesEnabled(this), 3, 8,
                c -> { DialerSettings.setDialpadTonesEnabled(this, c); buildEssentialRows(false); }
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Dialpad & UI haptics", null,
                DialerSettings.isDialpadHapticsEnabled(this), 4, 8,
                c -> { DialerSettings.setDialpadHapticsEnabled(this, c); buildEssentialRows(false); }
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Vibrate on answer & end", null,
                DialerSettings.isVibrateOnConnectEnabled(this), 5, 8,
                c -> DialerSettings.setVibrateOnConnectEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Flashlight blink on ring", null,
                DialerSettings.isFlashOnRingEnabled(this), 6, 8,
                c -> DialerSettings.setFlashOnRingEnabled(this, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body, "Keep screen awake in call", null,
                DialerSettings.isKeepScreenOnCall(this), 7, 8,
                c -> DialerSettings.setKeepScreenOnCall(this, c)
        );

        ExpressiveSheetHelper.addPillButton(frame.body, "System Ringtone & Sound", R.drawable.ic_ringtone, false, 14, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS));
            } catch (Exception ignored) {
            }
        });

        frame.show();
    }

    private void showSimAndPermissionsSheet() {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_sim, "SIM & Permissions", null
        );

        List<SimManager.SimOption> sims = SimManager.getAvailableSims(this);
        if (!sims.isEmpty()) {
            ExpressiveSheetHelper.addSectionLabel(frame.body, "Preferred Calling SIM", 2);
            int pref = SimManager.getPreferredSimIndex(this);
            int total = sims.size() + 1;
            ExpressiveSheetHelper.addChoiceCard(frame.body, "Ask every time", "Prompt before dialing", pref < 0, 0, R.drawable.ic_sim, 0, total, () -> {
                SimManager.setPreferredSimIndex(this, -1);
                buildEssentialRows(false);
                frame.dialog.dismiss();
            });
            for (int i = 0; i < sims.size(); i++) {
                final int idx = i;
                ExpressiveSheetHelper.addChoiceCard(frame.body, sims.get(i).label, null, pref == i, 0, R.drawable.ic_sim, i + 1, total, () -> {
                    SimManager.setPreferredSimIndex(this, idx);
                    buildEssentialRows(false);
                    frame.dialog.dismiss();
                });
            }
        }

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Per-Contact SIM", 10);
        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Remember SIM per contact",
                "Use last picked SIM for each number",
                DialerSettings.isRememberContactSimEnabled(this),
                0, 1,
                c -> {
                    DialerSettings.setRememberContactSimEnabled(this, c);
                    buildEssentialRows(false);
                }
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Sort Contacts By", 12);
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"First name", "Last name"},
                DialerSettings.getContactSortOrder(this),
                idx -> {
                    DialerSettings.setContactSortOrder(this, idx);
                    buildEssentialRows(false);
                }
        );

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            boolean fsiOk = CallNotificationManager.canUseFullScreenIntent(this);
            ExpressiveSheetHelper.addPillButton(
                    frame.body,
                    fsiOk ? "Full-Screen Call Access (Allowed)" : "Enable Full-Screen Call Access",
                    R.drawable.ic_call,
                    !fsiOk,
                    10,
                    () -> CallNotificationManager.openFullScreenIntentSettings(this)
            );
        }

        ExpressiveSheetHelper.addPillButton(frame.body, "Open App Info (Restricted Settings)", R.drawable.ic_shield, false, 10, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            } catch (Exception ignored) {
            }
        });

        frame.show();
    }
}
