package com.mgxarnab.pulsedial;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.telecom.PhoneAccountHandle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.BlockedNumbersRepository;
import com.mgxarnab.pulsedial.data.CallNotesRepository;
import com.mgxarnab.pulsedial.data.CallReminderRepository;
import com.mgxarnab.pulsedial.data.CallerTagRepository;
import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.ContactItem;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.PrivateSpaceRepository;
import com.mgxarnab.pulsedial.data.QuickReplyRepository;
import com.mgxarnab.pulsedial.data.RecentCallItem;
import com.mgxarnab.pulsedial.data.SpeedDialRepository;
import com.mgxarnab.pulsedial.data.ThemeManager;
import com.mgxarnab.pulsedial.telecom.CallManager;
import com.mgxarnab.pulsedial.telecom.SimManager;
import com.mgxarnab.pulsedial.ui.ExpressiveSheetHelper;
import com.mgxarnab.pulsedial.ui.SpringAnimHelper;
import com.mgxarnab.pulsedial.ui.SuiteSheetsHelper;
import com.mgxarnab.pulsedial.util.CallInsightsCalculator;
import com.mgxarnab.pulsedial.util.NumberClassifier;
import com.mgxarnab.pulsedial.util.RichHapticEngine;
import com.mgxarnab.pulsedial.util.WhatsAppHelper;

import java.util.concurrent.atomic.AtomicLong;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ContactProfileActivity extends AppCompatActivity {

    public static final String EXTRA_DISPLAY_NAME = "extra_profile_name";
    public static final String EXTRA_PHONE_NUMBER = "extra_profile_number";
    public static final String EXTRA_CONTACT_ID = "extra_profile_contact_id";
    public static final String EXTRA_ROW_ID = "extra_profile_row_id";
    public static final String EXTRA_STARRED = "extra_profile_starred";

    private CallingCardRepository cardRepo;
    private BlockedNumbersRepository blockedRepo;
    private CallNotesRepository notesRepo;
    private SpeedDialRepository speedDialRepo;
    private QuickReplyRepository quickReplyRepo;
    private PrivateSpaceRepository privateSpaceRepo;
    private CallReminderRepository reminderRepo;
    private CallerTagRepository tagRepo;

    private String displayName = "";
    private String phoneNumber = "";
    private long contactId = -1L;
    private String rowId = "";
    private boolean isStarred = false;

    private View profileBackdropView;
    private ImageView ivProfileCardImage;
    private View profileFilterOverlay;
    private MaterialCardView chipProfileTag;
    private TextView tvProfileTag;
    private TextView tvProfileName;
    private TextView tvProfileNumber;
    private TextView tvProfileNotePill;
    private MaterialCardView btnProfileStar;
    private ImageView ivProfileStarIcon;
    private View profileHistorySection;
    private TextView tvProfileHistoryStats;
    private LinearLayout profileHistoryList;
    private LinearLayout profileOptionsList;

    private final SimpleDateFormat historyFmt = new SimpleDateFormat("MMM d · h:mm a", Locale.getDefault());
    private final AtomicLong heroLoadGen = new AtomicLong(0L);

    public static void open(Context context, String name, String number, ContactItem contactOrNull) {
        Intent i = new Intent(context, ContactProfileActivity.class);
        i.putExtra(EXTRA_DISPLAY_NAME, name == null ? "" : name);
        i.putExtra(EXTRA_PHONE_NUMBER, number == null ? "" : number);
        if (contactOrNull != null) {
            i.putExtra(EXTRA_CONTACT_ID, contactOrNull.contactId);
            i.putExtra(EXTRA_ROW_ID, contactOrNull.rowId);
            i.putExtra(EXTRA_STARRED, contactOrNull.starred);
        }
        context.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyActivityTheme(this);
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowManager.LayoutParams wlp = getWindow().getAttributes();
            wlp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getWindow().setAttributes(wlp);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams wlp = getWindow().getAttributes();
            wlp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(wlp);
        }
        setContentView(R.layout.activity_contact_profile);

        PulseDialApp app = (PulseDialApp) getApplication();
        cardRepo = app.getCallingCardRepository();
        blockedRepo = app.getBlockedNumbersRepository();
        notesRepo = app.getCallNotesRepository();
        speedDialRepo = app.getSpeedDialRepository();
        quickReplyRepo = app.getQuickReplyRepository();
        privateSpaceRepo = app.getPrivateSpaceRepository();
        reminderRepo = app.getCallReminderRepository();
        tagRepo = app.getCallerTagRepository();

        displayName = getIntent().getStringExtra(EXTRA_DISPLAY_NAME);
        phoneNumber = getIntent().getStringExtra(EXTRA_PHONE_NUMBER);
        contactId = getIntent().getLongExtra(EXTRA_CONTACT_ID, -1L);
        rowId = getIntent().getStringExtra(EXTRA_ROW_ID);
        isStarred = getIntent().getBooleanExtra(EXTRA_STARRED, false);

        if (phoneNumber == null) phoneNumber = "";
        phoneNumber = phoneNumber.trim();
        if (displayName == null || displayName.trim().isEmpty()) {
            displayName = phoneNumber.isEmpty() ? "Private Number" : phoneNumber;
        }
        if (rowId == null) rowId = "";

        bindViews();
        applyInsets();
        setupActions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProfileHero();
        rebuildOptionsList();
        loadContactCallHistory();
    }

    private void bindViews() {
        profileBackdropView = findViewById(R.id.profileBackdropView);
        ivProfileCardImage = findViewById(R.id.ivProfileCardImage);
        profileFilterOverlay = findViewById(R.id.profileFilterOverlay);
        chipProfileTag = findViewById(R.id.chipProfileTag);
        tvProfileTag = findViewById(R.id.tvProfileTag);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileNumber = findViewById(R.id.tvProfileNumber);
        tvProfileNotePill = findViewById(R.id.tvProfileNotePill);
        btnProfileStar = findViewById(R.id.btnProfileStar);
        ivProfileStarIcon = findViewById(R.id.ivProfileStarIcon);
        profileHistorySection = findViewById(R.id.profileHistorySection);
        tvProfileHistoryStats = findViewById(R.id.tvProfileHistoryStats);
        profileHistoryList = findViewById(R.id.profileHistoryList);
        profileOptionsList = findViewById(R.id.profileOptionsList);
    }

    private void applyInsets() {
        View topBar = findViewById(R.id.profileTopOverlayBar);
        View content = findViewById(R.id.profileContentContainer);
        float d = getResources().getDisplayMetrics().density;
        int topBase = Math.round(12 * d);
        int bottomBase = Math.round(32 * d);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topBar.setPadding(topBar.getPaddingLeft(), bars.top + topBase, topBar.getPaddingRight(), topBar.getPaddingBottom());
            content.setPadding(0, 0, 0, bars.bottom + bottomBase);
            return insets;
        });
    }

    private void setupActions() {
        View btnBack = findViewById(R.id.btnProfileBack);
        View btnPreview = findViewById(R.id.btnProfilePreviewCard);
        View btnCall = findViewById(R.id.btnProfileCall);
        View btnWa = findViewById(R.id.btnProfileWhatsApp);
        View btnSms = findViewById(R.id.btnProfileSms);
        View btnCard = findViewById(R.id.btnProfileCardStudio);

        SpringAnimHelper.attachExpressivePress(btnBack, 21f, 13f);
        SpringAnimHelper.attachExpressivePress(btnProfileStar, 21f, 13f);
        SpringAnimHelper.attachExpressivePress(btnPreview, 21f, 13f);
        SpringAnimHelper.attachExpressivePress(btnCall, 22f, 14f);
        SpringAnimHelper.attachExpressivePress(btnWa, 22f, 14f);
        SpringAnimHelper.attachExpressivePress(btnSms, 22f, 14f);
        SpringAnimHelper.attachExpressivePress(btnCard, 22f, 14f);

        btnBack.setOnClickListener(v -> finish());

        if (contactId > 0) {
            btnProfileStar.setVisibility(View.VISIBLE);
            updateStarIcon();
            btnProfileStar.setOnClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
                ContactItem item = new ContactItem(contactId, rowId, displayName, phoneNumber, isStarred);
                isStarred = !isStarred;
                updateStarIcon();
                AppExecutors.io(() -> DevicePhoneRepository.toggleFavourite(this, item));
            });
        }

        btnPreview.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            CallingCard card = cardRepo.resolveCardForNumber(phoneNumber);
            if (CallManager.getInstance().startPreviewCall(displayName, phoneNumber, card, false)) {
                startActivity(new Intent(this, InCallActivity.class));
            } else {
                Toast.makeText(this, "Finish the active call before previewing", Toast.LENGTH_SHORT).show();
            }
        });

        chipProfileTag.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            showCallerTagSheet();
        });

        btnCall.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_SUCCESS);
            initiateCall();
        });

        btnWa.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            if (phoneNumber.isEmpty()) {
                Toast.makeText(this, "Unavailable for private number", Toast.LENGTH_SHORT).show();
                return;
            }
            WhatsAppHelper.openChat(this, phoneNumber);
        });

        btnSms.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            if (phoneNumber.isEmpty()) {
            Toast.makeText(this, "Unavailable for private number", Toast.LENGTH_SHORT).show();
            return;
        }
            List<String> templates = quickReplyRepo.getTemplates();
            String[] items = new String[templates.size() + 1];
            items[0] = "Open Messages app";
            for (int i = 0; i < templates.size(); i++) items[i + 1] = templates.get(i);
            ExpressiveSheetHelper.showSimpleChoiceSheet(
                    this, R.drawable.ic_sms, "Message", displayName, items, null, null, -1,
                    which -> {
                        if (which == 0) {
                            try {
                                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phoneNumber)));
                                startActivity(i);
                            } catch (Exception ignored) {
                            }
                        } else {
                            DevicePhoneRepository.sendQuickReplySms(this, phoneNumber, items[which]);
                            Toast.makeText(this, "Sent", Toast.LENGTH_SHORT).show();
                        }
                    }
            );
        });

        btnCard.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            Intent i = new Intent(this, CardEditorActivity.class);
            i.putExtra(CardEditorActivity.EXTRA_PHONE_KEY, CallingCard.normalizePhoneKey(phoneNumber));
            i.putExtra(CardEditorActivity.EXTRA_DISPLAY_LABEL, displayName);
            startActivity(i);
        });
    }

    private void updateStarIcon() {
        ivProfileStarIcon.setImageResource(isStarred ? R.drawable.ic_star : R.drawable.ic_star_border);
        ivProfileStarIcon.setImageTintList(ColorStateList.valueOf(
                isStarred ? Color.parseColor("#FCD34D") : Color.WHITE
        ));
    }

    private void refreshProfileHero() {
        tvProfileName.setText(displayName);
        tvProfileNumber.setText(phoneNumber.isEmpty() ? "Private number" : phoneNumber);

        String customTag = tagRepo.getTag(phoneNumber);
        String autoBadge = NumberClassifier.classify(phoneNumber);
        String badgeText = !customTag.isEmpty() ? customTag : autoBadge;
        if (!badgeText.isEmpty()) {
            tvProfileTag.setText(badgeText);
            chipProfileTag.setVisibility(View.VISIBLE);
        } else {
            chipProfileTag.setVisibility(View.GONE);
        }

        String note = notesRepo.getNote(phoneNumber);
        if (!note.isEmpty()) {
            tvProfileNotePill.setText(note);
            tvProfileNotePill.setVisibility(View.VISIBLE);
        } else {
            tvProfileNotePill.setVisibility(View.GONE);
        }

        CallingCard card = cardRepo.resolveCardForNumber(phoneNumber);
        if (card.fontStyle == CallingCard.FONT_EDITORIAL) {
            tvProfileName.setTypeface(Typeface.SERIF, Typeface.BOLD);
        } else if (card.fontStyle == CallingCard.FONT_MONO) {
            tvProfileName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        } else if (card.fontStyle == CallingCard.FONT_CONDENSED) {
            tvProfileName.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        } else {
            tvProfileName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }

        applyHeroFilter(card.filterStyle);

        String imgPath = null;
        if (card.mediaType == CallingCard.MEDIA_PHOTO && card.hasValidMediaFile()) {
            imgPath = card.localPath;
        } else if (card.mediaType == CallingCard.MEDIA_VIDEO && card.hasValidFallbackPhoto()) {
            imgPath = card.fallbackPhotoPath;
        }
        final long gen = heroLoadGen.incrementAndGet();
        if (imgPath != null) {
            final String path = imgPath;
            AppExecutors.io(() -> {
                Bitmap bm = decodeHeroBitmap(path);
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed() || heroLoadGen.get() != gen) {
                        if (bm != null && !bm.isRecycled()) bm.recycle();
                        return;
                    }
                    if (bm != null) {
                        ivProfileCardImage.setImageBitmap(bm);
                        ivProfileCardImage.setVisibility(View.VISIBLE);
                        profileBackdropView.setVisibility(View.GONE);
                    } else {
                        ivProfileCardImage.setVisibility(View.GONE);
                        profileBackdropView.setVisibility(View.VISIBLE);
                    }
                });
            });
        } else {
            ivProfileCardImage.setVisibility(View.GONE);
            profileBackdropView.setVisibility(View.VISIBLE);
        }
    }

    private void applyHeroFilter(int filter) {
        ColorMatrix cm = new ColorMatrix();
        int wash = Color.TRANSPARENT;
        switch (filter) {
            case CallingCard.FILTER_NOIR:
                cm.setSaturation(0f);
                wash = Color.parseColor("#24000000");
                break;
            case CallingCard.FILTER_WARM:
                cm.setScale(1.12f, 1.02f, 0.88f, 1f);
                wash = Color.parseColor("#22FF8A3D");
                break;
            case CallingCard.FILTER_COOL:
                cm.setScale(0.90f, 1.02f, 1.16f, 1f);
                wash = Color.parseColor("#2238BDF8");
                break;
            case CallingCard.FILTER_VIVID:
                cm.setSaturation(1.42f);
                break;
            case CallingCard.FILTER_DIM:
                cm.setScale(0.70f, 0.70f, 0.74f, 1f);
                wash = Color.parseColor("#44080810");
                break;
            default:
                ivProfileCardImage.clearColorFilter();
                profileFilterOverlay.setBackgroundColor(Color.TRANSPARENT);
                return;
        }
        ivProfileCardImage.setColorFilter(new ColorMatrixColorFilter(cm));
        profileFilterOverlay.setBackgroundColor(wash);
    }

    private void loadContactCallHistory() {
        if (phoneNumber.isEmpty()) {
            profileHistorySection.setVisibility(View.GONE);
            return;
        }
        AppExecutors.io(() -> {
            List<RecentCallItem> history = DevicePhoneRepository.loadCallHistoryForNumber(this, phoneNumber, 8);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (history.isEmpty()) {
                    profileHistorySection.setVisibility(View.GONE);
                    return;
                }
                profileHistorySection.setVisibility(View.VISIBLE);
                long totalSec = 0L;
                for (RecentCallItem h : history) totalSec += Math.max(0L, h.durationSec);
                tvProfileHistoryStats.setText(history.size() + " calls · " + CallInsightsCalculator.formatTalkTime(totalSec));

                profileHistoryList.removeAllViews();
                for (int i = 0; i < history.size(); i++) {
                    RecentCallItem item = history.get(i);
                    MaterialCardView card = ExpressiveSheetHelper.buildGroupedCard(this, i, history.size(), false);
                    card.setClickable(true);
                    card.setFocusable(true);
                    card.setOnLongClickListener(v -> {
                        RichHapticEngine.perform(this, RichHapticEngine.STYLE_HEAVY_CLICK);
                        ExpressiveSheetHelper.SheetFrame df = ExpressiveSheetHelper.create(
                                this, R.drawable.ic_delete, "Delete Call Log Entry?",
                                historyFmt.format(new Date(item.dateMillis))
                        );
                        ExpressiveSheetHelper.addPillButton(df.body, "Delete Entry", R.drawable.ic_delete, true, 6, () -> {
                            df.dialog.dismiss();
                            AppExecutors.io(() -> {
                                int del = DevicePhoneRepository.deleteCallLogIds(this, item.groupedCallIds);
                                AppExecutors.main(() -> {
                                    Toast.makeText(this, del > 0 ? "Removed from Call Log" : "Call Log write permission needed", Toast.LENGTH_SHORT).show();
                                    loadContactCallHistory();
                                });
                            });
                        });
                        df.show();
                        return true;
                    });

                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(
                            ExpressiveSheetHelper.dp(this, 14),
                            ExpressiveSheetHelper.dp(this, 11),
                            ExpressiveSheetHelper.dp(this, 14),
                            ExpressiveSheetHelper.dp(this, 11)
                    );

                    ImageView ivType = new ImageView(this);
                    int sz = ExpressiveSheetHelper.dp(this, 18);
                    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
                    ilp.rightMargin = ExpressiveSheetHelper.dp(this, 12);
                    ivType.setLayoutParams(ilp);

                    String typeLabel;
                    int iconRes;
                    int tint;
                    if (item.type == CallLog.Calls.MISSED_TYPE || item.type == CallLog.Calls.REJECTED_TYPE) {
                        typeLabel = "Missed";
                        iconRes = R.drawable.ic_call_missed;
                        tint = ContextCompat.getColor(this, R.color.pulse_missed_red);
                    } else if (item.type == CallLog.Calls.OUTGOING_TYPE) {
                        typeLabel = "Outgoing";
                        iconRes = R.drawable.ic_call_made;
                        tint = ContextCompat.getColor(this, R.color.pulse_outgoing_violet);
                    } else {
                        typeLabel = "Incoming";
                        iconRes = R.drawable.ic_call_received;
                        tint = ContextCompat.getColor(this, R.color.pulse_incoming_teal);
                    }
                    ivType.setImageResource(iconRes);
                    ivType.setImageTintList(ColorStateList.valueOf(tint));
                    row.addView(ivType);

                    TextView tvDate = new TextView(this);
                    tvDate.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    tvDate.setText(typeLabel + " · " + historyFmt.format(new Date(item.dateMillis)));
                    tvDate.setTextSize(13.5f);
                    tvDate.setTextColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
                    row.addView(tvDate);

                    TextView tvDur = new TextView(this);
                    tvDur.setText(item.durationSec > 0 ? CallInsightsCalculator.formatTalkTime(item.durationSec) : "—");
                    tvDur.setTextSize(12.5f);
                    tvDur.setTextColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
                    row.addView(tvDur);

                    card.addView(row);
                    profileHistoryList.addView(card);
                }
            });
        });
    }

    private void rebuildOptionsList() {
        profileOptionsList.removeAllViews();
        boolean isBlocked = blockedRepo.isBlocked(phoneNumber);
        String existingNote = notesRepo.getNote(phoneNumber);
        String existingTag = tagRepo.getTag(phoneNumber);
        String speedSlotText = findAssignedSpeedSlot();

        List<SimManager.SimOption> availSims = SimManager.getAvailableSims(this);
        boolean hasDualSim = availSims.size() >= 2 && !phoneNumber.isEmpty();
        int total = hasDualSim ? 10 : 9;
        int idx = 0;

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_tag, "Caller Tag",
                existingTag.isEmpty() ? "Add VIP, Family, Work, or custom badge" : existingTag,
                idx++, total, this::showCallerTagSheet
        );

        if (hasDualSim) {
            int remSim = SimManager.getRememberedSimIndex(this, phoneNumber);
            String simSub = (remSim >= 0 && remSim < availSims.size())
                    ? availSims.get(remSim).label
                    : "Follow global SIM setting";
            ExpressiveSheetHelper.addActionCard(
                    profileOptionsList, R.drawable.ic_sim, "Preferred SIM for Contact",
                    simSub, idx++, total, () -> {
                        String[] labels = new String[availSims.size() + 1];
                        labels[0] = "Follow global setting";
                        for (int s = 0; s < availSims.size(); s++) labels[s + 1] = availSims.get(s).label;
                        ExpressiveSheetHelper.showSimpleChoiceSheet(
                                this, R.drawable.ic_sim, "Preferred SIM", displayName,
                                labels, null, null, remSim >= 0 ? remSim + 1 : 0,
                                which -> {
                                    if (which == 0) SimManager.clearContactSim(this, phoneNumber);
                                    else SimManager.rememberContactSim(this, phoneNumber, which - 1);
                                    rebuildOptionsList();
                                }
                        );
                    }
            );
        }

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_note, "Call Note",
                existingNote.isEmpty() ? "Shown during live calls" : existingNote,
                idx++, total, () -> ExpressiveSheetHelper.showTextInputSheet(
                        this, R.drawable.ic_note, "Call Note", displayName,
                        "Write a note", existingNote,
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, "Save",
                        text -> {
                            notesRepo.saveNote(phoneNumber, text);
                            refreshProfileHero();
                            rebuildOptionsList();
                        }
                )
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_alarm, "Callback Reminder",
                "Schedule a timed alert",
                idx++, total, () -> SuiteSheetsHelper.showCreateReminderSheet(this, reminderRepo, displayName, phoneNumber, null)
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_person_add,
                contactId > 0 ? "Edit in Contacts" : "Save to Contacts",
                contactId > 0 ? "Open system contact editor" : "Add number to phonebook",
                idx++, total, this::openSystemContactEditor
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_speed, "Speed Dial",
                speedSlotText,
                idx++, total, () -> {
                    String[] slots = new String[]{"Key 2", "Key 3", "Key 4", "Key 5", "Key 6", "Key 7", "Key 8", "Key 9"};
                    ExpressiveSheetHelper.showSimpleChoiceSheet(
                            this, R.drawable.ic_speed, "Assign Speed Dial", displayName, slots, null, null, -1,
                            which -> {
                                speedDialRepo.assignSlot(which + 2, displayName, phoneNumber);
                                Toast.makeText(this, "Assigned to Key " + (which + 2), Toast.LENGTH_SHORT).show();
                                rebuildOptionsList();
                            }
                    );
                }
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_share, "Share Contact",
                null,
                idx++, total, () -> {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(Intent.EXTRA_TEXT, displayName + "\n" + phoneNumber);
                    startActivity(Intent.createChooser(share, "Share contact"));
                }
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_copy, "Copy Number",
                null,
                idx++, total, () -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null && !phoneNumber.isEmpty()) {
                        cm.setPrimaryClip(ClipData.newPlainText("phone", phoneNumber));
                        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                    }
                }
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_lock, "Move to Private Space",
                "Hide contact in Private Space",
                idx++, total, () -> {
                    privateSpaceRepo.addOrUpdate(displayName, phoneNumber, existingNote);
                    Toast.makeText(this, "Moved to Private Space", Toast.LENGTH_SHORT).show();
                    finish();
                }
        );

        ExpressiveSheetHelper.addActionCard(
                profileOptionsList, R.drawable.ic_block,
                isBlocked ? "Unblock Number" : "Block Number",
                null,
                idx, total, () -> {
                    if (isBlocked) {
                        blockedRepo.unblockNumber(phoneNumber);
                        Toast.makeText(this, "Unblocked", Toast.LENGTH_SHORT).show();
                    } else {
                        blockedRepo.blockNumber(phoneNumber);
                        Toast.makeText(this, "Blocked", Toast.LENGTH_SHORT).show();
                    }
                    rebuildOptionsList();
                }
        );
    }

    private void showCallerTagSheet() {
        String current = tagRepo.getTag(phoneNumber);
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_tag, "Caller Tag", displayName
        );
        ExpressiveSheetHelper.addSectionLabel(frame.body, "Quick Tags", 2);
        String[] presets = CallerTagRepository.PRESET_TAGS;
        int selIdx = -1;
        for (int i = 0; i < presets.length; i++) {
            if (presets[i].equalsIgnoreCase(current)) selIdx = i;
        }
        ExpressiveSheetHelper.addChoiceChips(frame.body, presets, selIdx, idx -> {
            tagRepo.setTag(phoneNumber, presets[idx]);
            frame.dialog.dismiss();
            refreshProfileHero();
            rebuildOptionsList();
        });

        ExpressiveSheetHelper.addSectionLabel(frame.body, "Custom Tag", 4);
        android.widget.EditText et = ExpressiveSheetHelper.addPillInput(
                frame.body, "e.g. Tuition, Doctor, Courier", current, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 8
        );
        ExpressiveSheetHelper.addPillButton(frame.body, "Save Tag", R.drawable.ic_check, true, 4, () -> {
            tagRepo.setTag(phoneNumber, et.getText().toString());
            frame.dialog.dismiss();
            refreshProfileHero();
            rebuildOptionsList();
        });
        if (!current.isEmpty()) {
            ExpressiveSheetHelper.addPillButton(frame.body, "Clear Tag", R.drawable.ic_delete, false, 8, () -> {
                tagRepo.setTag(phoneNumber, "");
                frame.dialog.dismiss();
                refreshProfileHero();
                rebuildOptionsList();
            });
        }
        frame.show();
    }

    private void openSystemContactEditor() {
        try {
            if (contactId > 0) {
                Uri contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId);
                Intent edit = new Intent(Intent.ACTION_EDIT);
                edit.setDataAndType(contactUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE);
                startActivity(edit);
            } else {
                Intent insert = new Intent(Intent.ACTION_INSERT_OR_EDIT);
                insert.setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE);
                insert.putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber);
                if (!displayName.equals(phoneNumber)) {
                    insert.putExtra(ContactsContract.Intents.Insert.NAME, displayName);
                }
                startActivity(insert);
            }
        } catch (Exception e) {
            Toast.makeText(this, "No Contacts editor available", Toast.LENGTH_SHORT).show();
        }
    }

    private void initiateCall() {
        if (phoneNumber.isEmpty()) {
            Toast.makeText(this, "Unavailable for private number", Toast.LENGTH_SHORT).show();
            return;
        }
        List<SimManager.SimOption> sims = SimManager.getAvailableSims(this);
        PhoneAccountHandle resolved = SimManager.resolveSimHandleForNumber(this, phoneNumber);
        if (sims.size() >= 2 && resolved == null) {
            String[] labels = new String[sims.size()];
            for (int i = 0; i < sims.size(); i++) labels[i] = sims.get(i).label;
            ExpressiveSheetHelper.showSimpleChoiceSheet(
                    this, R.drawable.ic_sim, "Choose SIM", phoneNumber, labels, null, null, -1,
                    which -> {
                        if (DialerSettings.isRememberContactSimEnabled(this)) {
                            SimManager.rememberContactSim(this, phoneNumber, which);
                        }
                        DevicePhoneRepository.placeCall(this, phoneNumber, sims.get(which).handle);
                    }
            );
        } else {
            DevicePhoneRepository.placeCall(this, phoneNumber, resolved);
        }
    }

    private String findAssignedSpeedSlot() {
        String targetKey = CallingCard.normalizePhoneKey(phoneNumber);
        for (int slot = 2; slot <= 9; slot++) {
            SpeedDialRepository.SpeedDialEntry e = speedDialRepo.getSlot(slot);
            if (e != null && CallingCard.normalizePhoneKey(e.number).equals(targetKey)) {
                return "Assigned to Key " + slot;
            }
        }
        return "Not assigned";
    }

    private static Bitmap decodeHeroBitmap(String path) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int max = Math.max(o.outWidth, o.outHeight);
            int sample = 1;
            while (max / sample > 1280) sample *= 2;
            BitmapFactory.Options load = new BitmapFactory.Options();
            load.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, load);
        } catch (Exception ignored) {
            return null;
        }
    }
}
