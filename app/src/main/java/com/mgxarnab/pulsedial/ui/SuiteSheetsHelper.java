package com.mgxarnab.pulsedial.ui;

import android.app.TimePickerDialog;
import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.BlockedNumbersRepository;
import com.mgxarnab.pulsedial.data.CallReminderRepository;
import com.mgxarnab.pulsedial.data.ContactItem;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.FocusModeRepository;
import com.mgxarnab.pulsedial.telecom.CallManager;
import com.mgxarnab.pulsedial.telecom.CallNotificationManager;
import com.mgxarnab.pulsedial.telecom.CallRecorderManager;
import com.mgxarnab.pulsedial.data.PrivateSpaceRepository;
import com.mgxarnab.pulsedial.data.QuickReplyRepository;
import com.mgxarnab.pulsedial.data.SpeedDialRepository;
import com.mgxarnab.pulsedial.data.RecentCallItem;
import com.mgxarnab.pulsedial.telecom.FakeCallReceiver;
import com.mgxarnab.pulsedial.util.CallInsightsCalculator;
import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;
import com.mgxarnab.pulsedial.util.RichHapticEngine;
import com.mgxarnab.pulsedial.util.VoiceAnnouncementEngine;
import com.mgxarnab.pulsedial.util.WhatsAppHelper;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class SuiteSheetsHelper {

    public interface FakeCallCallback {
        void onPickVoiceAudio();
        String consumePickedAudioUri();
    }

    public interface BackupVaultCallback {
        void onBackupVault();
        void onRestoreVault();
        void onExportHistory(boolean asCsv);
    }

    public interface PrivateSpaceCallback {
        void onCallPrivate(String number);
        void onPrivateListChanged();
    }

    public interface CallerActionsCallback {
        void onCall(String number);
        void onEditCard(String name, String number);
        void onScheduleReminder(String name, String number);
        void onToggleFavourite(ContactItem contact);
        void onEditNote(String name, String number);
        void onMoveToPrivate(String name, String number, String existingNote);
        void onAssignSpeedDial(String name, String number);
        void onSendQuickReply(String number);
        void onToggleBlock(String number, boolean currentlyBlocked);
        default void onAssignTag(String name, String number) {}
    }

    private SuiteSheetsHelper() {}

    public static void showBlockingRulesSheet(Context context, BlockedNumbersRepository blockedRepo) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_block, "Blocked & Rules", null
        );

        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Block unknown / private",
                "Reject hidden caller IDs",
                DialerSettings.isBlockUnknownEnabled(context),
                0, 2,
                checked -> DialerSettings.setBlockUnknownEnabled(context, checked)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Block non-contacts",
                "Only saved contacts ring",
                DialerSettings.isBlockNonContactsEnabled(context),
                1, 2,
                checked -> DialerSettings.setBlockNonContactsEnabled(context, checked)
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Add Rule", 16);

        final int[] ruleType = new int[]{0};
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"Prefix (e.g. 140)", "Exact number"},
                0,
                idx -> ruleType[0] = idx
        );

        EditText etInput = ExpressiveSheetHelper.addPillInput(
                frame.body, "Enter prefix or phone number", "", InputType.TYPE_CLASS_PHONE, 8
        );

        LinearLayout chipsHolder = new LinearLayout(context);
        chipsHolder.setOrientation(LinearLayout.VERTICAL);

        Runnable rebuildChips = () -> rebuildBlockedChips(context, chipsHolder, blockedRepo);

        ExpressiveSheetHelper.addPillButton(frame.body, "Add Blocking Rule", R.drawable.ic_check, true, 2, () -> {
            String val = etInput.getText().toString().trim();
            if (val.isEmpty()) {
                Toast.makeText(context, "Enter a number or prefix first", Toast.LENGTH_SHORT).show();
                return;
            }
            if (ruleType[0] == 0) {
                blockedRepo.addBlockedPrefix(val);
            } else {
                blockedRepo.blockNumber(val);
            }
            etInput.setText("");
            rebuildChips.run();
        });

        frame.body.addView(chipsHolder);
        rebuildChips.run();

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Test Number Against Rules", 16);
        EditText etTest = ExpressiveSheetHelper.addPillInput(
                frame.body, "Enter any number (or leave blank for private)", "", InputType.TYPE_CLASS_PHONE, 6
        );
        TextView tvVerdict = new TextView(context);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.bottomMargin = ExpressiveSheetHelper.dp(context, 8);
        vlp.leftMargin = ExpressiveSheetHelper.dp(context, 4);
        tvVerdict.setLayoutParams(vlp);
        tvVerdict.setTextSize(13f);
        tvVerdict.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvVerdict.setVisibility(View.GONE);
        frame.body.addView(tvVerdict);

        ExpressiveSheetHelper.addPillButton(frame.body, "Test Rule Now", R.drawable.ic_shield, false, 2, () -> {
            String sample = etTest.getText().toString().trim();
            BlockedNumbersRepository.BlockEvaluation eval = blockedRepo.evaluateIncoming(sample);
            tvVerdict.setText((eval.blocked ? "BLOCKED · " : "ALLOWED · ") + eval.reason);
            tvVerdict.setTextColor(ContextCompat.getColor(
                    context, eval.blocked ? R.color.pulse_missed_red : R.color.pulse_accept_green
            ));
            tvVerdict.setVisibility(View.VISIBLE);
        });

        frame.show();
    }

    private static void rebuildBlockedChips(Context c, LinearLayout holder, BlockedNumbersRepository repo) {
        holder.removeAllViews();
        List<String> prefixes = repo.getBlockedPrefixes();
        List<String> exacts = repo.getBlockedNumbers();
        if (prefixes.isEmpty() && exacts.isEmpty()) {
            TextView empty = new TextView(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = ExpressiveSheetHelper.dp(c, 14);
            lp.leftMargin = ExpressiveSheetHelper.dp(c, 4);
            empty.setLayoutParams(lp);
            empty.setText("No custom prefix or number rules yet.");
            empty.setTextSize(12.5f);
            empty.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            holder.addView(empty);
            return;
        }

        ExpressiveSheetHelper.addSectionLabel(holder, "Active Rules (tap × to remove)", 14);
        ChipGroup cg = new ChipGroup(c);
        cg.setChipSpacingHorizontal(ExpressiveSheetHelper.dp(c, 8));
        cg.setChipSpacingVertical(ExpressiveSheetHelper.dp(c, 4));

        for (String p : prefixes) {
            Chip chip = new Chip(c);
            chip.setText("Prefix " + p + "*");
            chip.setCloseIconVisible(true);
            chip.setChipCornerRadius(ExpressiveSheetHelper.dp(c, 18));
            chip.setOnCloseIconClickListener(v -> {
                repo.removeBlockedPrefix(p);
                rebuildBlockedChips(c, holder, repo);
            });
            chip.setOnClickListener(v -> {
                repo.removeBlockedPrefix(p);
                rebuildBlockedChips(c, holder, repo);
            });
            cg.addView(chip);
        }
        for (String n : exacts) {
            Chip chip = new Chip(c);
            chip.setText(n);
            chip.setCloseIconVisible(true);
            chip.setChipCornerRadius(ExpressiveSheetHelper.dp(c, 18));
            chip.setOnCloseIconClickListener(v -> {
                repo.unblockNumber(n);
                rebuildBlockedChips(c, holder, repo);
            });
            chip.setOnClickListener(v -> {
                repo.unblockNumber(n);
                rebuildBlockedChips(c, holder, repo);
            });
            cg.addView(chip);
        }
        holder.addView(cg);
    }

    public static void showFakeCallStudioSheet(
            Context context,
            FocusModeRepository focusRepo,
            FakeCallCallback callback,
            Runnable onRequestMicPermission
    ) {
        if (CallManager.getInstance().isRealCallInProgress(context)) {
            Toast.makeText(context, "Fake call is unavailable while a real call is in progress", Toast.LENGTH_SHORT).show();
            return;
        }

        if (CallManager.getInstance().isFakeCallRunning()) {
            ExpressiveSheetHelper.SheetFrame activeFrame = ExpressiveSheetHelper.create(
                    context, R.drawable.ic_fake_call, "Fake Call Active", "End the current fake call before starting another"
            );
            ExpressiveSheetHelper.addPillButton(activeFrame.body, "Return to Fake Call", R.drawable.ic_call, true, 6, () -> {
                activeFrame.dialog.dismiss();
                Intent i = new Intent(context, com.mgxarnab.pulsedial.InCallActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                try { context.startActivity(i); } catch (Exception ignored) {}
            });
            ExpressiveSheetHelper.addPillButton(activeFrame.body, "End Fake Call", R.drawable.ic_call_end, false, 8, () -> {
                FakeCallReceiver.cancelScheduledFakeCall(context);
                activeFrame.dialog.dismiss();
                Toast.makeText(context, "Fake call ended", Toast.LENGTH_SHORT).show();
            });
            activeFrame.show();
            return;
        }

        int pendingSec = FakeCallReceiver.getRemainingScheduledSeconds(context);
        String pendingSubtitle = null;
        if (pendingSec > 0) {
            String schedName = FakeCallReceiver.getScheduledCallerName(context);
            pendingSubtitle = "Scheduled: " + (schedName.isEmpty() ? "Fake call" : schedName) + " in ~" + pendingSec + "s (new schedule replaces it)";
        }

        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_fake_call, "Fake Call", pendingSubtitle
        );

        if (!CallNotificationManager.canUseFullScreenIntent(context)) {
            ExpressiveSheetHelper.addActionCard(
                    frame.body,
                    R.drawable.ic_shield,
                    "Allow full-screen calls",
                    "Required on Android 14+ so calls pop over lockscreen",
                    0, 1,
                    () -> CallNotificationManager.openFullScreenIntentSettings(context)
            );
            View spacer = new View(context);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(1, ExpressiveSheetHelper.dp(context, 10)));
            frame.body.addView(spacer);
        }

        EditText etName = ExpressiveSheetHelper.addPillInput(frame.body, "Caller name", "Mom", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 8);
        EditText etNumber = ExpressiveSheetHelper.addPillInput(frame.body, "Phone number (max 10 digits or +code)", PhoneNumberInputFilter.DEFAULT_FAKE_NUMBER, InputType.TYPE_CLASS_PHONE, 6);
        etNumber.setFilters(new InputFilter[]{new PhoneNumberInputFilter()});

        final int[] delayOptions = new int[]{0, 5, 15, 30, -99};
        final int[] selectedDelaySec = new int[]{5};
        final boolean[] isCustomDelay = new boolean[]{false};
        ExpressiveSheetHelper.addSectionLabel(frame.body, "Ring After", 6);
        final EditText[] etCustomDelayHolder = new EditText[1];
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"Now", "5s", "15s", "30s", "Custom"},
                1,
                idx -> {
                    if (delayOptions[idx] == -99) {
                        isCustomDelay[0] = true;
                        if (etCustomDelayHolder[0] != null) {
                            ((View) etCustomDelayHolder[0].getParent()).setVisibility(View.VISIBLE);
                            etCustomDelayHolder[0].requestFocus();
                        }
                    } else {
                        isCustomDelay[0] = false;
                        selectedDelaySec[0] = delayOptions[idx];
                        if (etCustomDelayHolder[0] != null) {
                            ((View) etCustomDelayHolder[0].getParent()).setVisibility(View.GONE);
                        }
                    }
                }
        );
        etCustomDelayHolder[0] = ExpressiveSheetHelper.addPillInput(
                frame.body, "Ring delay in seconds (e.g. 45)", "45", InputType.TYPE_CLASS_NUMBER, 8
        );
        ((View) etCustomDelayHolder[0].getParent()).setVisibility(View.GONE);

        final int[] durOptions = new int[]{CallManager.FAKE_DURATION_AFTER_VOICE, 15, 30, 60, -99, 0};
        final int[] selectedDurSec = new int[]{CallManager.FAKE_DURATION_AFTER_VOICE};
        final boolean[] isCustomDur = new boolean[]{false};
        ExpressiveSheetHelper.addSectionLabel(frame.body, "Call Duration", 2);
        final EditText[] etCustomDurHolder = new EditText[1];
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"After voice", "15s", "30s", "1 min", "Custom", "Manual"},
                0,
                idx -> {
                    if (durOptions[idx] == -99) {
                        isCustomDur[0] = true;
                        if (etCustomDurHolder[0] != null) {
                            ((View) etCustomDurHolder[0].getParent()).setVisibility(View.VISIBLE);
                            etCustomDurHolder[0].requestFocus();
                        }
                    } else {
                        isCustomDur[0] = false;
                        selectedDurSec[0] = durOptions[idx];
                        if (etCustomDurHolder[0] != null) {
                            ((View) etCustomDurHolder[0].getParent()).setVisibility(View.GONE);
                        }
                    }
                }
        );
        etCustomDurHolder[0] = ExpressiveSheetHelper.addPillInput(
                frame.body, "Call duration in seconds (e.g. 90)", "90", InputType.TYPE_CLASS_NUMBER, 8
        );
        ((View) etCustomDurHolder[0].getParent()).setVisibility(View.GONE);

        final boolean[] voiceEnabled = new boolean[]{true};
        final String[] recordedFakePath = new String[]{""};
        EditText etScript = ExpressiveSheetHelper.addPillInput(
                frame.body,
                "Voice script",
                "Hey, can you step outside for a minute? It's urgent.",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                8
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Voice output on answer",
                "Uses TTS or recorded audio",
                true,
                0, 1,
                checked -> {
                    voiceEnabled[0] = checked;
                    ((View) etScript.getParent()).setVisibility(checked ? View.VISIBLE : View.GONE);
                }
        );

        LinearLayout audioRow = new LinearLayout(context);
        audioRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.topMargin = ExpressiveSheetHelper.dp(context, 10);
        audioRow.setLayoutParams(arLp);

        MaterialButton btnRec = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonTonalStyle);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 44), 1f);
        rLp.rightMargin = ExpressiveSheetHelper.dp(context, 8);
        btnRec.setLayoutParams(rLp);
        btnRec.setText("Record");
        btnRec.setIconResource(R.drawable.ic_mic);
        btnRec.setInsetTop(0);
        btnRec.setInsetBottom(0);
        btnRec.setCornerRadius(ExpressiveSheetHelper.dp(context, 22));
        btnRec.setOnClickListener(v -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) {
                java.io.File saved = VoiceAnnouncementEngine.stopVoiceClipRecording();
                if (saved != null) {
                    recordedFakePath[0] = saved.getAbsolutePath();
                    btnRec.setText("Recorded");
                    Toast.makeText(context, "Voice clip saved", Toast.LENGTH_SHORT).show();
                } else {
                    btnRec.setText("Record");
                }
            } else {
                if (!DevicePhoneRepository.hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
                    if (onRequestMicPermission != null) onRequestMicPermission.run();
                    return;
                }
                java.io.File out = focusRepo.createVoiceClipFile("fake");
                if (VoiceAnnouncementEngine.startVoiceClipRecording(context, out)) {
                    btnRec.setText("Stop");
                    Toast.makeText(context, "Recording...", Toast.LENGTH_SHORT).show();
                }
            }
        });

        MaterialButton btnPick = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonTonalStyle);
        btnPick.setLayoutParams(new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 44), 1f));
        btnPick.setText("Audio File");
        btnPick.setIconResource(R.drawable.ic_ringtone);
        btnPick.setInsetTop(0);
        btnPick.setInsetBottom(0);
        btnPick.setCornerRadius(ExpressiveSheetHelper.dp(context, 22));
        btnPick.setOnClickListener(v -> {
            if (callback != null) callback.onPickVoiceAudio();
        });

        audioRow.addView(btnRec);
        audioRow.addView(btnPick);
        frame.body.addView(audioRow);

        frame.dialog.setOnDismissListener(d -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) {
                VoiceAnnouncementEngine.stopVoiceClipRecording();
            }
        });

        ExpressiveSheetHelper.addPillButton(frame.body, "Schedule Call", R.drawable.ic_call, true, 12, () -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) {
                java.io.File saved = VoiceAnnouncementEngine.stopVoiceClipRecording();
                if (saved != null) recordedFakePath[0] = saved.getAbsolutePath();
            }
            int finalDelay = selectedDelaySec[0];
            if (isCustomDelay[0]) {
                try {
                    finalDelay = Math.max(0, Integer.parseInt(etCustomDelayHolder[0].getText().toString().trim()));
                } catch (Exception e) {
                    Toast.makeText(context, "Enter a valid delay in seconds", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            int finalDur = selectedDurSec[0];
            if (isCustomDur[0]) {
                try {
                    finalDur = Math.max(5, Integer.parseInt(etCustomDurHolder[0].getText().toString().trim()));
                } catch (Exception e) {
                    Toast.makeText(context, "Enter a valid duration in seconds", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            String name = etName.getText().toString().trim();
            String num = PhoneNumberInputFilter.normalizeOrDefault(etNumber.getText().toString());
            String script = voiceEnabled[0] ? etScript.getText().toString().trim() : "";
            String pickedUri = (voiceEnabled[0] && callback != null) ? callback.consumePickedAudioUri() : "";
            String finalAudio = !recordedFakePath[0].isEmpty() ? recordedFakePath[0] : pickedUri;

            int res = FakeCallReceiver.scheduleFakeCall(
                    context, finalDelay * 1000L, name, num, finalDur, script, finalAudio
            );
            frame.dialog.dismiss();
            if (res == FakeCallReceiver.RESULT_BLOCKED_REAL_CALL) {
                Toast.makeText(context, "Blocked: a real call is currently in progress", Toast.LENGTH_SHORT).show();
            } else if (res == FakeCallReceiver.RESULT_BLOCKED_FAKE_ACTIVE) {
                Toast.makeText(context, "A fake call is already active", Toast.LENGTH_SHORT).show();
            } else if (res == FakeCallReceiver.RESULT_STARTED_NOW) {
                Toast.makeText(context, "Starting fake call", Toast.LENGTH_SHORT).show();
            } else if (res == FakeCallReceiver.RESULT_REPLACED_SCHEDULED) {
                Toast.makeText(context, "Replaced previous schedule · Ringing in " + finalDelay + "s", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(context, "Ringing in " + finalDelay + "s", Toast.LENGTH_SHORT).show();
            }
        });

        ExpressiveSheetHelper.addPillButton(frame.body, "Cancel Scheduled", R.drawable.ic_call_end, false, 8, () -> {
            FakeCallReceiver.cancelScheduledFakeCall(context);
            frame.dialog.dismiss();
            Toast.makeText(context, "Cancelled", Toast.LENGTH_SHORT).show();
        });

        frame.show();
    }

    public static void showFocusModeConfigSheet(
            Context context,
            FocusModeRepository focusRepo,
            Runnable onUpdated,
            Runnable onRequestMicPermission
    ) {
        FocusModeRepository.FocusModeItem active = focusRepo.getActiveMode();
        if (active == null) active = focusRepo.getModeById(FocusModeRepository.MODE_STUDY);
        if (active == null) return;
        final FocusModeRepository.FocusModeItem mode = active;

        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_focus, mode.name + " Mode", "Auto-answers and ends after speaking"
        );

        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Auto-answer & speak mode",
                "Picks up and speaks message",
                DialerSettings.isFocusAutoAnswerVoiceEnabled(context),
                0, 3,
                c -> { DialerSettings.setFocusAutoAnswerVoiceEnabled(context, c); if (onUpdated != null) onUpdated.run(); }
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Allow Favourites",
                "Starred contacts still ring",
                DialerSettings.isFocusAllowFavourites(context),
                1, 3,
                c -> DialerSettings.setFocusAllowFavourites(context, c)
        );
        ExpressiveSheetHelper.addToggleCard(
                frame.body,
                "Also send SMS reply",
                "Follow up with SMS",
                DialerSettings.isFocusAutoSmsEnabled(context),
                2, 3,
                c -> DialerSettings.setFocusAutoSmsEnabled(context, c)
        );

        int[] delays = new int[]{2, 3, 5, 8, 12};
        int curDelay = DialerSettings.getFocusAutoAnswerDelaySec(context);
        int selIdx = 1;
        for (int i = 0; i < delays.length; i++) if (delays[i] == curDelay) selIdx = i;
        ExpressiveSheetHelper.addSectionLabel(frame.body, "Ring Delay Before Auto-Pickup", 14);
        ExpressiveSheetHelper.addChoiceChips(
                frame.body,
                new String[]{"2s", "3s", "5s", "8s", "12s"},
                selIdx,
                idx -> {
                    DialerSettings.setFocusAutoAnswerDelaySec(context, delays[idx]);
                    if (onUpdated != null) onUpdated.run();
                }
        );

        EditText etModeName = null;
        if (!mode.builtIn) {
            ExpressiveSheetHelper.addSectionLabel(frame.body, "Mode Name", 4);
            etModeName = ExpressiveSheetHelper.addPillInput(
                    frame.body, "Mode name", mode.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 6
            );
        }
        final EditText finalEtName = etModeName;

        ExpressiveSheetHelper.addSectionLabel(frame.body, mode.name + " Spoken Script", 4);
        EditText etScript = ExpressiveSheetHelper.addPillInput(
                frame.body,
                "Message spoken when answering",
                mode.script,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                8
        );

        final String[] modeAudioPath = new String[]{mode.recordedAudioPath};
        ExpressiveSheetHelper.addSectionLabel(frame.body, "Optional Recorded Human Voice", 4);
        LinearLayout recRow = new LinearLayout(context);
        recRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        recLp.bottomMargin = ExpressiveSheetHelper.dp(context, 10);
        recRow.setLayoutParams(recLp);

        MaterialButton btnRecordClip = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonTonalStyle);
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 44), 1f);
        b1Lp.rightMargin = ExpressiveSheetHelper.dp(context, 8);
        btnRecordClip.setLayoutParams(b1Lp);
        btnRecordClip.setText(mode.hasRecordedAudio() ? "Re-record Clip" : "Record Voice");
        btnRecordClip.setIconResource(R.drawable.ic_mic);
        btnRecordClip.setInsetTop(0);
        btnRecordClip.setInsetBottom(0);
        btnRecordClip.setCornerRadius(ExpressiveSheetHelper.dp(context, 22));

        MaterialButton btnClearClip = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnClearClip.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ExpressiveSheetHelper.dp(context, 44)));
        btnClearClip.setText("Use TTS");
        btnClearClip.setInsetTop(0);
        btnClearClip.setInsetBottom(0);
        btnClearClip.setCornerRadius(ExpressiveSheetHelper.dp(context, 22));
        btnClearClip.setVisibility(mode.hasRecordedAudio() ? View.VISIBLE : View.GONE);

        btnRecordClip.setOnClickListener(v -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) {
                java.io.File saved = VoiceAnnouncementEngine.stopVoiceClipRecording();
                if (saved != null) {
                    modeAudioPath[0] = saved.getAbsolutePath();
                    btnRecordClip.setText("Recorded");
                    btnClearClip.setVisibility(View.VISIBLE);
                    Toast.makeText(context, "Mode voice clip saved", Toast.LENGTH_SHORT).show();
                } else {
                    btnRecordClip.setText("Record Voice");
                }
            } else {
                if (!DevicePhoneRepository.hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
                    if (onRequestMicPermission != null) onRequestMicPermission.run();
                    return;
                }
                java.io.File out = focusRepo.createVoiceClipFile(mode.id);
                if (VoiceAnnouncementEngine.startVoiceClipRecording(context, out)) {
                    btnRecordClip.setText("Stop");
                    Toast.makeText(context, "Speak your mode message... tap again to stop", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnClearClip.setOnClickListener(v -> {
            modeAudioPath[0] = "";
            btnRecordClip.setText("Record Voice");
            btnClearClip.setVisibility(View.GONE);
            Toast.makeText(context, "Switched back to Voice Engine TTS", Toast.LENGTH_SHORT).show();
        });

        recRow.addView(btnRecordClip);
        recRow.addView(btnClearClip);
        frame.body.addView(recRow);

        frame.dialog.setOnDismissListener(d -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) VoiceAnnouncementEngine.stopVoiceClipRecording();
        });

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton btnTest = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonTonalStyle);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 48), 1f);
        lpL.rightMargin = ExpressiveSheetHelper.dp(context, 8);
        btnTest.setLayoutParams(lpL);
        btnTest.setText("Test Voice");
        btnTest.setInsetTop(0);
        btnTest.setInsetBottom(0);
        btnTest.setCornerRadius(ExpressiveSheetHelper.dp(context, 24));
        btnTest.setOnClickListener(v -> {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            if (!modeAudioPath[0].isEmpty() && new java.io.File(modeAudioPath[0]).exists()) {
                VoiceAnnouncementEngine.playAudioFileOrUri(context, modeAudioPath[0], false, null);
            } else {
                VoiceAnnouncementEngine.speakText(context, etScript.getText().toString(), false, (ok, err) -> {
                    if (!ok && err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show();
                });
            }
        });

        MaterialButton btnSave = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonStyle);
        btnSave.setLayoutParams(new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 48), 1f));
        btnSave.setText("Save Mode");
        btnSave.setInsetTop(0);
        btnSave.setInsetBottom(0);
        btnSave.setCornerRadius(ExpressiveSheetHelper.dp(context, 24));
        btnSave.setOnClickListener(v -> {
            if (VoiceAnnouncementEngine.isRecordingVoiceClip()) {
                java.io.File saved = VoiceAnnouncementEngine.stopVoiceClipRecording();
                if (saved != null) modeAudioPath[0] = saved.getAbsolutePath();
            }
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_SUCCESS);
            String newName = finalEtName != null ? finalEtName.getText().toString() : mode.name;
            focusRepo.updateMode(mode.id, newName, etScript.getText().toString(), modeAudioPath[0]);
            if (onUpdated != null) onUpdated.run();
            frame.dialog.dismiss();
            Toast.makeText(context, "Mode saved", Toast.LENGTH_SHORT).show();
        });

        btnRow.addView(btnTest);
        btnRow.addView(btnSave);
        frame.body.addView(btnRow);

        if (!mode.builtIn) {
            ExpressiveSheetHelper.addPillButton(frame.body, "Delete Custom Mode", R.drawable.ic_delete, false, 8, () -> {
                focusRepo.deleteCustomMode(mode.id);
                if (onUpdated != null) onUpdated.run();
                frame.dialog.dismiss();
                Toast.makeText(context, "Deleted " + mode.name, Toast.LENGTH_SHORT).show();
            });
        }

        frame.show();
    }

    public static void showAddCustomModeSheet(
            Context context,
            FocusModeRepository focusRepo,
            Runnable onCreated
    ) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_add, "New Custom Mode", null
        );
        EditText etName = ExpressiveSheetHelper.addPillInput(
                frame.body, "Mode name (e.g. Driving, Gaming, Tuition)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 8
        );
        EditText etScript = ExpressiveSheetHelper.addPillInput(
                frame.body,
                "Voice message spoken to callers",
                "Hi, the owner is busy right now and cannot take your call. Please text or call back later.",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                10
        );
        ExpressiveSheetHelper.addPillButton(frame.body, "Create & Activate Mode", R.drawable.ic_check, true, 4, () -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(context, "Enter a mode name", Toast.LENGTH_SHORT).show();
                return;
            }
            FocusModeRepository.FocusModeItem created = focusRepo.addCustomMode(name, etScript.getText().toString(), "");
            focusRepo.setActiveModeId(created.id);
            if (onCreated != null) onCreated.run();
            frame.dialog.dismiss();
            Toast.makeText(context, created.name + " mode created & active", Toast.LENGTH_SHORT).show();
        });
        frame.show();
    }

    public static void showVoiceEngineSheet(Context context) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_voice, "Voice", "TTS engine, voice, pitch & speed"
        );

        ExpressiveSheetHelper.addSliderCard(
                frame.body, "Speech Speed", 0.5f, 1.8f, DialerSettings.getTtsSpeechRate(context), "x", 0, 2,
                val -> DialerSettings.setTtsSpeechRate(context, val)
        );
        ExpressiveSheetHelper.addSliderCard(
                frame.body, "Voice Pitch", 0.6f, 1.6f, DialerSettings.getTtsPitch(context), "x", 1, 2,
                val -> DialerSettings.setTtsPitch(context, val)
        );

        LinearLayout dynamicLists = new LinearLayout(context);
        dynamicLists.setOrientation(LinearLayout.VERTICAL);

        TextView tvLoading = new TextView(context);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = ExpressiveSheetHelper.dp(context, 12);
        tvLoading.setLayoutParams(llp);
        tvLoading.setText("Loading installed speech engines & voices...");
        tvLoading.setTextSize(12.5f);
        tvLoading.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
        dynamicLists.addView(tvLoading);
        frame.body.addView(dynamicLists);

        ExpressiveSheetHelper.addPillButton(frame.body, "Preview Voice", R.drawable.ic_play, true, 14, () -> {
            VoiceAnnouncementEngine.speakText(
                    context,
                    "Hi, this is PulseDial. The owner is currently studying and will call you back soon.",
                    false,
                    (ok, err) -> {
                        if (!ok && err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show();
                    }
            );
        });

        ExpressiveSheetHelper.addPillButton(frame.body, "Android System TTS Settings", R.drawable.ic_settings, false, 8, () -> {
            try {
                Intent i = new Intent("com.android.settings.TTS_SETTINGS");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
            } catch (Exception e) {
                Toast.makeText(context, "Open Settings → System → Text-to-speech output", Toast.LENGTH_LONG).show();
            }
        });

        VoiceAnnouncementEngine.queryEnginesAndVoices(context, (available, engines, voices) -> {
            if (!frame.dialog.isShowing()) return;
            dynamicLists.removeAllViews();

            if (!available && engines.isEmpty()) {
                TextView warn = new TextView(context);
                warn.setText("No system TTS engine detected. Install Google Speech Services / RHVoice, or record your own human voice clip inside any Focus Mode or Fake Call.");
                warn.setTextSize(12.5f);
                warn.setPadding(ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 10),
                        ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 4));
                warn.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                dynamicLists.addView(warn);
                return;
            }

            if (!engines.isEmpty()) {
                ExpressiveSheetHelper.addSectionLabel(dynamicLists, "Speech Engine", 12);
                String currentPkg = DialerSettings.getTtsEnginePackage(context);
                for (int i = 0; i < engines.size(); i++) {
                    final VoiceAnnouncementEngine.EngineOption eng = engines.get(i);
                    boolean sel = currentPkg.equals(eng.packageName) || (currentPkg.isEmpty() && i == 0);
                    ExpressiveSheetHelper.addChoiceCard(
                            dynamicLists, eng.label, eng.packageName, sel, 0, R.drawable.ic_voice, i, engines.size(),
                            () -> {
                                DialerSettings.setTtsEnginePackage(context, eng.packageName);
                                DialerSettings.setTtsVoiceName(context, "");
                                frame.dialog.dismiss();
                                showVoiceEngineSheet(context);
                            }
                    );
                }
            }

            if (!voices.isEmpty()) {
                ExpressiveSheetHelper.addSectionLabel(dynamicLists, "Voice Profile", 12);
                String currentVoice = DialerSettings.getTtsVoiceName(context);
                int selIdx = 0;
                String[] chipLabels = new String[voices.size() + 1];
                chipLabels[0] = "System Default";
                for (int i = 0; i < voices.size(); i++) {
                    chipLabels[i + 1] = voices.get(i).displayLabel;
                    if (voices.get(i).name.equals(currentVoice)) selIdx = i + 1;
                }
                ExpressiveSheetHelper.addChoiceChips(dynamicLists, chipLabels, selIdx, idx -> {
                    if (idx == 0) DialerSettings.setTtsVoiceName(context, "");
                    else DialerSettings.setTtsVoiceName(context, voices.get(idx - 1).name);
                });
            }
        });

        frame.show();
    }

    public static void showCallInsightsSheet(Context context, List<RecentCallItem> recents) {
        CallInsightsCalculator.InsightsSummary s = CallInsightsCalculator.compute(recents);
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_insights, "Call Insights", null
        );

        LinearLayout row1 = new LinearLayout(context);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(buildStatTile(context, String.valueOf(s.totalCalls), "Total Calls", true));
        row1.addView(buildStatTile(context, CallInsightsCalculator.formatTalkTime(s.totalTalkSeconds), "Talk Time", false));
        frame.body.addView(row1);

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = ExpressiveSheetHelper.dp(context, 8);
        row2.setLayoutParams(r2Lp);
        row2.addView(buildStatTile(context, String.valueOf(s.missedCalls), "Missed", true));
        row2.addView(buildStatTile(context, CallInsightsCalculator.formatTalkTime(s.longestCallSeconds),
                s.longestCallSeconds > 0 ? ("Longest · " + s.longestCaller) : "Longest Call", false));
        frame.body.addView(row2);

        if (s.totalCalls > 0) {
            ExpressiveSheetHelper.addSectionLabel(frame.body, "Call Mix", 16);
            MaterialCardView barCard = new MaterialCardView(context);
            barCard.setRadius(ExpressiveSheetHelper.dp(context, 20));
            barCard.setCardElevation(0f);
            barCard.setStrokeWidth(0);
            barCard.setCardBackgroundColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.DKGRAY));

            LinearLayout barWrap = new LinearLayout(context);
            barWrap.setOrientation(LinearLayout.VERTICAL);
            barWrap.setPadding(ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 14),
                    ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 14));

            LinearLayout bar = new LinearLayout(context);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ExpressiveSheetHelper.dp(context, 12)));

            addBarSegment(context, bar, s.incomingCalls, ContextCompat.getColor(context, R.color.pulse_incoming_teal));
            addBarSegment(context, bar, s.outgoingCalls, ContextCompat.getColor(context, R.color.pulse_outgoing_violet));
            addBarSegment(context, bar, s.missedCalls, ContextCompat.getColor(context, R.color.pulse_missed_red));
            barWrap.addView(bar);

            TextView legend = new TextView(context);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = ExpressiveSheetHelper.dp(context, 10);
            legend.setLayoutParams(llp);
            legend.setText("In " + s.incomingCalls + "   ·   Out " + s.outgoingCalls + "   ·   Missed " + s.missedCalls);
            legend.setTextSize(12.5f);
            legend.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            barWrap.addView(legend);

            barCard.addView(barWrap);
            frame.body.addView(barCard);
        }

        if (!s.topContacts.isEmpty()) {
            ExpressiveSheetHelper.addSectionLabel(frame.body, "Top Contacts", 16);
            for (int i = 0; i < s.topContacts.size(); i++) {
                CallInsightsCalculator.TopContactStat t = s.topContacts.get(i);
                MaterialCardView card = ExpressiveSheetHelper.buildGroupedCard(context, i, s.topContacts.size(), false);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 11),
                        ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 11));

                TextView rank = new TextView(context);
                rank.setText("#" + (i + 1));
                rank.setTextSize(14f);
                rank.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                rank.setTextColor(MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.WHITE));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ExpressiveSheetHelper.dp(context, 30), ViewGroup.LayoutParams.WRAP_CONTENT);
                rank.setLayoutParams(rlp);
                row.addView(rank);

                TextView name = new TextView(context);
                name.setText(t.label);
                name.setTextSize(14.5f);
                name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                name.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
                name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(name);

                TextView meta = new TextView(context);
                meta.setText(t.callCount + " · " + CallInsightsCalculator.formatTalkTime(t.totalDurationSec));
                meta.setTextSize(12f);
                meta.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                row.addView(meta);

                card.addView(row);
                frame.body.addView(card);
            }
        }

        frame.show();
    }

    private static MaterialCardView buildStatTile(Context c, String value, String label, boolean endMargin) {
        MaterialCardView card = new MaterialCardView(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (endMargin) lp.rightMargin = ExpressiveSheetHelper.dp(c, 8);
        card.setLayoutParams(lp);
        card.setRadius(ExpressiveSheetHelper.dp(c, 22));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.DKGRAY));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ExpressiveSheetHelper.dp(c, 16), ExpressiveSheetHelper.dp(c, 14),
                ExpressiveSheetHelper.dp(c, 16), ExpressiveSheetHelper.dp(c, 14));

        TextView tvVal = new TextView(c);
        tvVal.setText(value);
        tvVal.setTextSize(22f);
        tvVal.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvVal.setTextColor(MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, Color.WHITE));
        col.addView(tvVal);

        TextView tvLab = new TextView(c);
        tvLab.setText(label);
        tvLab.setTextSize(12f);
        tvLab.setMaxLines(1);
        tvLab.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
        col.addView(tvLab);

        card.addView(col);
        return card;
    }

    private static void addBarSegment(Context c, LinearLayout bar, int count, int color) {
        if (count <= 0) return;
        View seg = new View(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, (float) count);
        lp.rightMargin = ExpressiveSheetHelper.dp(c, 3);
        seg.setLayoutParams(lp);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(ExpressiveSheetHelper.dp(c, 6));
        gd.setColor(color);
        seg.setBackground(gd);
        bar.addView(seg);
    }

    public static void showPrivateSpaceSheet(Context context, PrivateSpaceRepository repo, PrivateSpaceCallback cb) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_lock, "Private Space", null
        );
        LinearLayout listHolder = new LinearLayout(context);
        listHolder.setOrientation(LinearLayout.VERTICAL);

        Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = () -> {
            listHolder.removeAllViews();
            List<PrivateSpaceRepository.PrivateContact> contacts = repo.getPrivateContacts();
            if (contacts.isEmpty()) {
                TextView empty = new TextView(context);
                empty.setText("No hidden contacts yet. Add a contact below or move one from your contacts.");
                empty.setTextSize(13f);
                empty.setPadding(ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 4),
                        ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 12));
                empty.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                listHolder.addView(empty);
                return;
            }
            for (int i = 0; i < contacts.size(); i++) {
                final PrivateSpaceRepository.PrivateContact item = contacts.get(i);
                MaterialCardView card = ExpressiveSheetHelper.buildGroupedCard(context, i, contacts.size(), false);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 12),
                        ExpressiveSheetHelper.dp(context, 10), ExpressiveSheetHelper.dp(context, 12));

                LinearLayout col = new LinearLayout(context);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvName = new TextView(context);
                tvName.setText(item.name);
                tvName.setTextSize(15f);
                tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                tvName.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
                col.addView(tvName);

                TextView tvSub = new TextView(context);
                tvSub.setText(item.privateNote.isEmpty() ? item.number : (item.number + " · " + item.privateNote));
                tvSub.setTextSize(12f);
                tvSub.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                col.addView(tvSub);
                row.addView(col);

                ImageButton btnDel = new ImageButton(context);
                btnDel.setLayoutParams(new LinearLayout.LayoutParams(ExpressiveSheetHelper.dp(context, 38), ExpressiveSheetHelper.dp(context, 38)));
                btnDel.setBackground(null);
                btnDel.setImageResource(R.drawable.ic_delete);
                btnDel.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)));
                btnDel.setOnClickListener(v -> {
                    repo.remove(item.id);
                    if (cb != null) cb.onPrivateListChanged();
                    rebuildRef[0].run();
                });
                row.addView(btnDel);

                ImageButton btnCall = new ImageButton(context);
                btnCall.setLayoutParams(new LinearLayout.LayoutParams(ExpressiveSheetHelper.dp(context, 40), ExpressiveSheetHelper.dp(context, 40)));
                btnCall.setBackgroundResource(R.drawable.bg_circle_primary_tonal);
                btnCall.setImageResource(R.drawable.ic_call);
                btnCall.setPadding(ExpressiveSheetHelper.dp(context, 10), ExpressiveSheetHelper.dp(context, 10),
                        ExpressiveSheetHelper.dp(context, 10), ExpressiveSheetHelper.dp(context, 10));
                btnCall.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSecondaryContainer, Color.WHITE)));
                btnCall.setOnClickListener(v -> {
                    frame.dialog.dismiss();
                    if (cb != null) cb.onCallPrivate(item.number);
                });
                row.addView(btnCall);

                card.addView(row);
                card.setOnClickListener(v -> ExpressiveSheetHelper.showTextInputSheet(
                        context, R.drawable.ic_note, "Private Note", item.name,
                        "Write private note", item.privateNote, InputType.TYPE_CLASS_TEXT, "Save",
                        note -> {
                            repo.addOrUpdate(item.name, item.number, note);
                            rebuildRef[0].run();
                        }
                ));
                listHolder.addView(card);
            }
        };

        frame.body.addView(listHolder);
        rebuildRef[0].run();

        ExpressiveSheetHelper.addPillButton(frame.body, "Add Hidden Contact", R.drawable.ic_lock, true, 12, () -> {
            ExpressiveSheetHelper.SheetFrame addFrame = ExpressiveSheetHelper.create(
                    context, R.drawable.ic_lock, "Hide Contact", "Stored strictly inside Private Space"
            );
            EditText etName = ExpressiveSheetHelper.addPillInput(addFrame.body, "Contact name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 8);
            EditText etNum = ExpressiveSheetHelper.addPillInput(addFrame.body, "Phone number", "", InputType.TYPE_CLASS_PHONE, 8);
            etNum.setFilters(new InputFilter[]{new PhoneNumberInputFilter()});
            EditText etNote = ExpressiveSheetHelper.addPillInput(addFrame.body, "Private note (optional)", "", InputType.TYPE_CLASS_TEXT, 10);
            ExpressiveSheetHelper.addPillButton(addFrame.body, "Save", R.drawable.ic_check, true, 4, () -> {
                String num = etNum.getText().toString().trim();
                if (num.isEmpty()) return;
                repo.addOrUpdate(etName.getText().toString(), num, etNote.getText().toString());
                if (cb != null) cb.onPrivateListChanged();
                addFrame.dialog.dismiss();
                rebuildRef[0].run();
            });
            addFrame.show();
        });

        frame.show();
    }

    public static void showRemindersSheet(Context context, CallReminderRepository repo, Runnable onChanged) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_alarm, "Reminders", null
        );
        LinearLayout listHolder = new LinearLayout(context);
        listHolder.setOrientation(LinearLayout.VERTICAL);

        SimpleDateFormat fmt = new SimpleDateFormat("MMM d · h:mm a", Locale.getDefault());
        Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = () -> {
            listHolder.removeAllViews();
            List<CallReminderRepository.ReminderItem> items = repo.getUpcomingReminders();
            if (items.isEmpty()) {
                TextView empty = new TextView(context);
                empty.setText("No upcoming call reminders.");
                empty.setTextSize(13f);
                empty.setPadding(ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 4),
                        ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 10));
                empty.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                listHolder.addView(empty);
                return;
            }
            for (int i = 0; i < items.size(); i++) {
                final CallReminderRepository.ReminderItem r = items.get(i);
                String sub = fmt.format(new Date(r.triggerAtMs)) + (r.note.isEmpty() ? "" : (" · " + r.note));
                ExpressiveSheetHelper.addActionCard(listHolder, R.drawable.ic_alarm, r.name, sub, i, items.size(), () -> {
                    repo.cancelReminder(r.id);
                    if (onChanged != null) onChanged.run();
                    rebuildRef[0].run();
                    Toast.makeText(context, "Reminder cancelled", Toast.LENGTH_SHORT).show();
                });
            }
        };

        frame.body.addView(listHolder);
        rebuildRef[0].run();

        ExpressiveSheetHelper.addPillButton(frame.body, "New Call Reminder", R.drawable.ic_alarm, true, 12, () -> {
            frame.dialog.dismiss();
            showCreateReminderSheet(context, repo, "", "", onChanged);
        });
        frame.show();
    }

    public static void showCreateReminderSheet(
            Context context,
            CallReminderRepository repo,
            String presetName,
            String presetNumber,
            Runnable onChanged
    ) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_alarm, "New Reminder", null
        );
        EditText etName = ExpressiveSheetHelper.addPillInput(frame.body, "Contact name", presetName, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 8);
        EditText etNum = ExpressiveSheetHelper.addPillInput(frame.body, "Phone number", presetNumber, InputType.TYPE_CLASS_PHONE, 8);
        etNum.setFilters(new InputFilter[]{new PhoneNumberInputFilter()});
        EditText etNote = ExpressiveSheetHelper.addPillInput(frame.body, "Reminder note (optional)", "", InputType.TYPE_CLASS_TEXT, 10);

        ExpressiveSheetHelper.addPillButton(frame.body, "Remind in 15 Minutes", R.drawable.ic_alarm, false, 2, () -> {
            String num = etNum.getText().toString().trim();
            if (num.isEmpty()) return;
            repo.scheduleReminder(etName.getText().toString(), num, etNote.getText().toString(), System.currentTimeMillis() + 15 * 60_000L);
            if (onChanged != null) onChanged.run();
            frame.dialog.dismiss();
            Toast.makeText(context, "Reminder set for 15 minutes", Toast.LENGTH_SHORT).show();
        });

        ExpressiveSheetHelper.addPillButton(frame.body, "Pick Custom Time", R.drawable.ic_check, true, 8, () -> {
            String num = etNum.getText().toString().trim();
            if (num.isEmpty()) return;
            String name = etName.getText().toString().trim();
            String note = etNote.getText().toString().trim();
            Calendar cal = Calendar.getInstance();
            new TimePickerDialog(context, (view, hour, minute) -> {
                Calendar target = Calendar.getInstance();
                target.set(Calendar.HOUR_OF_DAY, hour);
                target.set(Calendar.MINUTE, minute);
                target.set(Calendar.SECOND, 0);
                if (target.getTimeInMillis() <= System.currentTimeMillis()) target.add(Calendar.DAY_OF_YEAR, 1);
                repo.scheduleReminder(name, num, note, target.getTimeInMillis());
                if (onChanged != null) onChanged.run();
                frame.dialog.dismiss();
                Toast.makeText(context, "Call reminder scheduled", Toast.LENGTH_SHORT).show();
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show();
        });
        frame.show();
    }

    public static void showBackupExportSheet(Context context, int callCount, BackupVaultCallback cb) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_backup, "Backup & Export", "Portable settings & call history"
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "PulseDial Backup (Settings, Rules, Tags & Notes)", 2);
        ExpressiveSheetHelper.addActionCard(
                frame.body, R.drawable.ic_backup, "Export Backup (JSON)",
                "Speed dial, quick replies, block rules, focus modes, tags, notes & SIM memory",
                0, 2, () -> { frame.dialog.dismiss(); if (cb != null) cb.onBackupVault(); }
        );
        ExpressiveSheetHelper.addActionCard(
                frame.body, R.drawable.ic_check, "Restore Backup from File",
                "Import a previously saved PulseDial JSON backup",
                1, 2, () -> { frame.dialog.dismiss(); if (cb != null) cb.onRestoreVault(); }
        );

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Call History (" + callCount + " entries)", 14);
        ExpressiveSheetHelper.addActionCard(
                frame.body, R.drawable.ic_backup, "Export History as JSON", "Structured call log archive",
                0, 2, () -> { frame.dialog.dismiss(); if (cb != null) cb.onExportHistory(false); }
        );
        ExpressiveSheetHelper.addActionCard(
                frame.body, R.drawable.ic_note, "Export History as CSV", "Spreadsheet compatible format",
                1, 2, () -> { frame.dialog.dismiss(); if (cb != null) cb.onExportHistory(true); }
        );
        frame.show();
    }

    public static void showPostCallSummarySheet(
            Context context,
            CallManager.LastEndedCall ended,
            String existingNote,
            boolean isBlocked,
            CallerActionsCallback cb
    ) {
        if (ended == null) return;
        String durText = ended.durationSeconds > 0
                ? ("Call ended · " + CallInsightsCalculator.formatTalkTime(ended.durationSeconds))
                : "Call ended";
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_call, ended.callerName, durText + " · " + ended.phoneNumber
        );

        LinearLayout heroRow = new LinearLayout(context);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = ExpressiveSheetHelper.dp(context, 12);
        heroRow.setLayoutParams(hlp);

        MaterialButton btnCallAgain = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonStyle);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 48), 1f);
        lp1.rightMargin = ExpressiveSheetHelper.dp(context, 8);
        btnCallAgain.setLayoutParams(lp1);
        btnCallAgain.setText("Call Again");
        btnCallAgain.setIconResource(R.drawable.ic_call);
        btnCallAgain.setInsetTop(0);
        btnCallAgain.setInsetBottom(0);
        btnCallAgain.setCornerRadius(ExpressiveSheetHelper.dp(context, 24));
        btnCallAgain.setOnClickListener(v -> { frame.dialog.dismiss(); cb.onCall(ended.phoneNumber); });

        MaterialButton btnWa = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonTonalStyle);
        btnWa.setLayoutParams(new LinearLayout.LayoutParams(0, ExpressiveSheetHelper.dp(context, 48), 1f));
        btnWa.setText("WhatsApp");
        btnWa.setIconResource(R.drawable.ic_whatsapp);
        btnWa.setInsetTop(0);
        btnWa.setInsetBottom(0);
        btnWa.setCornerRadius(ExpressiveSheetHelper.dp(context, 24));
        btnWa.setOnClickListener(v -> { frame.dialog.dismiss(); WhatsAppHelper.openChat(context, ended.phoneNumber); });

        heroRow.addView(btnCallAgain);
        heroRow.addView(btnWa);
        frame.body.addView(heroRow);

        ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_tag, "Tag caller", "Mark as VIP, Family, Work, Delivery or Spam", 0, 5, () -> {
            frame.dialog.dismiss(); cb.onAssignTag(ended.callerName, ended.phoneNumber);
        });
        ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_note,
                existingNote.isEmpty() ? "Add call note" : "Edit call note",
                existingNote.isEmpty() ? "Save a quick note about this call" : existingNote, 1, 5, () -> {
                    frame.dialog.dismiss(); cb.onEditNote(ended.callerName, ended.phoneNumber);
                });
        ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_alarm, "Set callback reminder", "Remind me to follow up", 2, 5, () -> {
            frame.dialog.dismiss(); cb.onScheduleReminder(ended.callerName, ended.phoneNumber);
        });
        ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_sparkle, "Customize calling card", "Photo, video or contact theme", 3, 5, () -> {
            frame.dialog.dismiss(); cb.onEditCard(ended.callerName, ended.phoneNumber);
        });
        ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_block, isBlocked ? "Unblock caller" : "Block caller", null, 4, 5, () -> {
            frame.dialog.dismiss(); cb.onToggleBlock(ended.phoneNumber, isBlocked);
        });

        frame.show();
    }

    public static void showSpeedDialManagerSheet(
            Context context,
            SpeedDialRepository repo,
            java.util.function.IntConsumer onEditSlot
    ) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_speed, "Speed Dial", "Long-press keys 2–9"
        );
        for (int slot = 2; slot <= 9; slot++) {
            final int s = slot;
            SpeedDialRepository.SpeedDialEntry e = repo.getSlot(s);
            String title = "Key " + s + (e != null ? (" · " + e.name) : "");
            String sub = e != null ? e.number : "Tap to assign number";
            ExpressiveSheetHelper.addActionCard(frame.body, R.drawable.ic_speed, title, sub, slot - 2, 8, () -> {
                frame.dialog.dismiss();
                if (onEditSlot != null) onEditSlot.accept(s);
            });
        }
        frame.show();
    }

    public static void showQuickRepliesManagerSheet(Context context, QuickReplyRepository repo) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_sms, "Quick Replies", null
        );
        EditText etNew = ExpressiveSheetHelper.addPillInput(frame.body, "Write a new quick reply message", "", InputType.TYPE_CLASS_TEXT, 8);
        LinearLayout listHolder = new LinearLayout(context);
        listHolder.setOrientation(LinearLayout.VERTICAL);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            listHolder.removeAllViews();
            List<String> list = repo.getTemplates();
            ExpressiveSheetHelper.addSectionLabel(listHolder, "Saved Templates (tap to delete)", 12);
            for (int i = 0; i < list.size(); i++) {
                final int idx = i;
                ExpressiveSheetHelper.addActionCard(listHolder, R.drawable.ic_sms, list.get(i),
                        list.size() > 1 ? "Tap to remove" : "Default template", i, list.size(), () -> {
                            if (list.size() <= 1) {
                                Toast.makeText(context, "Keep at least one template", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            repo.removeTemplate(idx);
                            rebuild[0].run();
                        });
            }
        };

        ExpressiveSheetHelper.addPillButton(frame.body, "Add Quick Reply", R.drawable.ic_add, true, 2, () -> {
            String msg = etNew.getText().toString().trim();
            if (msg.isEmpty()) return;
            repo.addTemplate(msg);
            etNew.setText("");
            rebuild[0].run();
        });

        frame.body.addView(listHolder);
        rebuild[0].run();
        frame.show();
    }

    public static void showCallRecordingsSheet(Context context) {
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                context, R.drawable.ic_record, "Call Recordings", null
        );
        LinearLayout listHolder = new LinearLayout(context);
        listHolder.setOrientation(LinearLayout.VERTICAL);

        final String[] playingPath = new String[]{""};
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d · h:mm a", Locale.getDefault());

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            listHolder.removeAllViews();
            List<CallRecorderManager.RecordingFile> files = CallRecorderManager.listSavedRecordings(context);
            if (files.isEmpty()) {
                TextView empty = new TextView(context);
                empty.setText("No call recordings saved yet. Tap Record during any active call.");
                empty.setTextSize(13f);
                empty.setPadding(ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 4),
                        ExpressiveSheetHelper.dp(context, 4), ExpressiveSheetHelper.dp(context, 8));
                empty.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                listHolder.addView(empty);
                return;
            }
            for (int i = 0; i < files.size(); i++) {
                final CallRecorderManager.RecordingFile rf = files.get(i);
                boolean isPlaying = rf.pathOrUri.equals(playingPath[0]);
                MaterialCardView card = ExpressiveSheetHelper.buildGroupedCard(context, i, files.size(), isPlaying);

                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ExpressiveSheetHelper.dp(context, 14), ExpressiveSheetHelper.dp(context, 12),
                        ExpressiveSheetHelper.dp(context, 10), ExpressiveSheetHelper.dp(context, 12));

                ImageView ivPlay = new ImageView(context);
                int sz = ExpressiveSheetHelper.dp(context, 22);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
                ilp.rightMargin = ExpressiveSheetHelper.dp(context, 12);
                ivPlay.setLayoutParams(ilp);
                ivPlay.setImageResource(isPlaying ? R.drawable.ic_hold : R.drawable.ic_play);
                ivPlay.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.WHITE)));
                row.addView(ivPlay);

                LinearLayout col = new LinearLayout(context);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvName = new TextView(context);
                tvName.setText(rf.displayName.replace("PulseDial_", "").replace(".m4a", ""));
                tvName.setTextSize(14.5f);
                tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                tvName.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
                col.addView(tvName);

                TextView tvMeta = new TextView(context);
                long kb = Math.max(1L, rf.sizeBytes / 1024L);
                tvMeta.setText(fmt.format(new Date(rf.dateMs)) + " · " + kb + " KB");
                tvMeta.setTextSize(12f);
                tvMeta.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                col.addView(tvMeta);
                row.addView(col);

                ImageButton btnShare = new ImageButton(context);
                btnShare.setLayoutParams(new LinearLayout.LayoutParams(ExpressiveSheetHelper.dp(context, 38), ExpressiveSheetHelper.dp(context, 38)));
                btnShare.setBackground(null);
                btnShare.setImageResource(R.drawable.ic_share);
                btnShare.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)));
                btnShare.setOnClickListener(v -> {
                    RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
                    android.net.Uri shareUri = CallRecorderManager.buildShareUri(context, rf);
                    if (shareUri == null) {
                        Toast.makeText(context, "Unable to share recording", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("audio/mp4");
                        share.putExtra(Intent.EXTRA_STREAM, shareUri);
                        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        context.startActivity(Intent.createChooser(share, "Share recording"));
                    } catch (Exception e) {
                        Toast.makeText(context, "No app available to share audio", Toast.LENGTH_SHORT).show();
                    }
                });
                row.addView(btnShare);

                ImageButton btnDel = new ImageButton(context);
                btnDel.setLayoutParams(new LinearLayout.LayoutParams(ExpressiveSheetHelper.dp(context, 38), ExpressiveSheetHelper.dp(context, 38)));
                btnDel.setBackground(null);
                btnDel.setImageResource(R.drawable.ic_delete);
                btnDel.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)));
                btnDel.setOnClickListener(v -> {
                    if (rf.pathOrUri.equals(playingPath[0])) {
                        VoiceAnnouncementEngine.stop();
                        playingPath[0] = "";
                    }
                    CallRecorderManager.deleteRecording(context, rf);
                    rebuild[0].run();
                });
                row.addView(btnDel);

                card.addView(row);
                card.setOnClickListener(v -> {
                    RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
                    if (rf.pathOrUri.equals(playingPath[0])) {
                        VoiceAnnouncementEngine.stop();
                        playingPath[0] = "";
                        rebuild[0].run();
                    } else {
                        playingPath[0] = rf.pathOrUri;
                        rebuild[0].run();
                        VoiceAnnouncementEngine.playAudioFileOrUri(context, rf.pathOrUri, VoiceAnnouncementEngine.ROUTE_MEDIA, (ok, err) -> {
                            playingPath[0] = "";
                            if (frame.dialog.isShowing()) rebuild[0].run();
                        });
                    }
                });
                listHolder.addView(card);
            }
        };

        frame.dialog.setOnDismissListener(d -> {
            if (!playingPath[0].isEmpty()) {
                VoiceAnnouncementEngine.stop();
                playingPath[0] = "";
            }
        });

        frame.body.addView(listHolder);
        rebuild[0].run();
        frame.show();
    }
}
