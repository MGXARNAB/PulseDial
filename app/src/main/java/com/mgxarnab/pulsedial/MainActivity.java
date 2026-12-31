package com.mgxarnab.pulsedial;

import android.Manifest;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.LruCache;
import androidx.core.graphics.ColorUtils;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CallLog;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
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
import com.mgxarnab.pulsedial.data.FocusModeRepository;
import com.mgxarnab.pulsedial.data.PrivateSpaceRepository;
import com.mgxarnab.pulsedial.data.QuickReplyRepository;
import com.mgxarnab.pulsedial.data.RecentCallItem;
import com.mgxarnab.pulsedial.data.SpeedDialRepository;
import com.mgxarnab.pulsedial.data.T9SearchEngine;
import com.mgxarnab.pulsedial.data.ThemeManager;
import com.mgxarnab.pulsedial.telecom.CallManager;
import com.mgxarnab.pulsedial.telecom.SimManager;
import com.mgxarnab.pulsedial.ui.AboutSheetHelper;
import com.mgxarnab.pulsedial.ui.ContactsAdapter;
import com.mgxarnab.pulsedial.ui.ExpressiveShapeHelper;
import com.mgxarnab.pulsedial.ui.FavouritesAdapter;
import com.mgxarnab.pulsedial.ui.RecentsAdapter;
import com.mgxarnab.pulsedial.ui.ExpressiveSheetHelper;
import com.mgxarnab.pulsedial.ui.SpringAnimHelper;
import com.mgxarnab.pulsedial.ui.SuiteSheetsHelper;
import com.mgxarnab.pulsedial.ui.SwipeActionCallback;
import com.mgxarnab.pulsedial.util.WhatsAppHelper;
import com.mgxarnab.pulsedial.ui.T9Adapter;
import com.mgxarnab.pulsedial.util.CallHistoryExporter;
import com.mgxarnab.pulsedial.util.VaultBackupManager;
import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements CallManager.Listener {

    private static final String STATE_TAB = "state_tab_idx";
    private static final String STATE_DIAL = "state_dial";
    private static final String STATE_RECENTS_FILTER = "state_recents_filter";

    private static final int TAB_KEYPAD = 0;
    private static final int TAB_RECENTS = 1;
    private static final int TAB_CONTACTS = 2;
    private static final int TAB_SUITE = 3;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MISSED = 1;
    private static final int FILTER_INCOMING = 2;
    private static final int FILTER_OUTGOING = 3;
    private static final int FILTER_UNKNOWN = 4;
    private static final int FILTER_TAGGED = 5;

    private CallingCardRepository cardRepo;
    private BlockedNumbersRepository blockedRepo;
    private CallNotesRepository notesRepo;
    private SpeedDialRepository speedDialRepo;
    private QuickReplyRepository quickReplyRepo;
    private PrivateSpaceRepository privateSpaceRepo;
    private CallReminderRepository reminderRepo;
    private FocusModeRepository focusModeRepo;
    private CallerTagRepository tagRepo;

    private View[] tabContainers;
    private View floatingNavBar;
    private View navActiveIndicator;
    private ImageView[] navIcons;
    private TextView[] navLabels;
    private int activeTabIndex = TAB_KEYPAD;
    private int appliedThemeMode = ThemeManager.MODE_DYNAMIC;
    private int appliedAppearanceMode = ThemeManager.APPEARANCE_SYSTEM;

    private MaterialCardView chipActiveFocusTop;
    private TextView tvActiveFocusTop;
    private MaterialCardView cardDefaultDialerBanner;
    private MaterialCardView cardReturnToCall;
    private TextView tvReturnToCall;
    private MaterialCardView btnSimPill;
    private TextView tvSimPillLabel;

    private final int[] dialKeyIds = new int[]{
            R.id.key1, R.id.key2, R.id.key3,
            R.id.key4, R.id.key5, R.id.key6,
            R.id.key7, R.id.key8, R.id.key9,
            R.id.keyStar, R.id.key0, R.id.keyHash
    };
    private MaterialCardView chipClipboardPaste;
    private TextView tvClipboardPaste;
    private MaterialCardView btnKeypadWhatsApp;
    private String clipboardDetectedNumber = "";
    private TextView tvDialNumber;
    private ImageButton btnBackspace;
    private MaterialCardView btnCallAction;
    private T9Adapter t9Adapter;
    private ToneGenerator toneGenerator;
    private final StringBuilder dialBuffer = new StringBuilder();

    private RecentsAdapter recentsAdapter;
    private View emptyRecentsState;
    private ChipGroup chipGroupRecentsFilter;
    private int currentRecentsFilter = FILTER_ALL;
    private List<RecentCallItem> allRecents = new ArrayList<>();

    private ContactsAdapter contactsAdapter;
    private FavouritesAdapter favouritesAdapter;
    private View favouritesSection;
    private View emptyContactsState;
    private EditText etSearchContacts;
    private List<ContactItem> allContacts = new ArrayList<>();

    private ChipGroup chipGroupFocusMode;
    private TextView tvFocusModeStatus;
    private View defaultCardBackdropPreview;
    private ImageView ivDefaultCardThumb;
    private TextView tvDefaultCardStatus;
    private TextView tvRemindersCount;
    private LinearLayout savedCardsListContainer;
    private View tileFakeCallView;

    private String pendingFakeAudioUri = "";
    private String lastFocusUiFingerprint = "";
    private String lastSuiteCardsFingerprint = "";
    private final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(2 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    private boolean exportAsCsv = false;

    private final ActivityResultLauncher<Intent> defaultDialerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                refreshDefaultDialerBanner();
                loadPhoneDataAsync();
                if (!isDefaultDialer() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ExpressiveSheetHelper.SheetFrame rf = ExpressiveSheetHelper.create(
                            this, R.drawable.ic_shield, "Allow Restricted Settings",
                            "Open App Info → ⋮ menu → Allow restricted settings, then set PulseDial as default phone."
                    );
                    ExpressiveSheetHelper.addPillButton(rf.body, "Open App Info", R.drawable.ic_settings, true, 8, () -> {
                        rf.dialog.dismiss();
                        Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null));
                        startActivity(i);
                    });
                    rf.show();
                }
            });

    private final ActivityResultLauncher<String> micPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    Toast.makeText(this, "Mic granted — tap Record Voice again", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Microphone permission is required to record voice clips", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                loadPhoneDataAsync();
                refreshSimUi();
            });

    private final ActivityResultLauncher<String[]> fakeAudioPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    pendingFakeAudioUri = uri.toString();
                    Toast.makeText(this, "Voice audio selected for Fake Call", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> exportFileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Uri dest = result.getData().getData();
                if (dest == null) return;
                final boolean csv = exportAsCsv;
                final List<RecentCallItem> snapshot = new ArrayList<>(allRecents);
                AppExecutors.io(() -> {
                    boolean ok = CallHistoryExporter.exportToUri(this, dest, snapshot, csv);
                    AppExecutors.main(() -> Toast.makeText(
                            this,
                            ok ? ("Exported " + snapshot.size() + " call records") : "Export failed",
                            Toast.LENGTH_SHORT
                    ).show());
                });
            });

    private final ActivityResultLauncher<Intent> vaultExportLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Uri dest = result.getData().getData();
                if (dest == null) return;
                AppExecutors.io(() -> {
                    VaultBackupManager.Result res = VaultBackupManager.exportVaultToUri(this, dest);
                    AppExecutors.main(() -> Toast.makeText(this, res.summary, Toast.LENGTH_LONG).show());
                });
            });

    private final ActivityResultLauncher<String[]> vaultImportLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                AppExecutors.io(() -> {
                    VaultBackupManager.Result res = VaultBackupManager.importVaultFromUri(this, uri);
                    AppExecutors.main(() -> {
                        Toast.makeText(this, res.summary, Toast.LENGTH_LONG).show();
                        if (res.success) {
                            lastFocusUiFingerprint = "";
                            applyDialpadVisualStyle();
                            refreshSimUi();
                            refreshSuiteHub();
                            applyRecentsFilter();
                            applyContactsFilter(etSearchContacts.getText() == null ? "" : etSearchContacts.getText().toString());
                        }
                    });
                });
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeMode = ThemeManager.getThemeMode(this);
        appliedAppearanceMode = ThemeManager.getAppearanceMode(this);
        ThemeManager.applyActivityTheme(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        PulseDialApp app = (PulseDialApp) getApplication();
        cardRepo = app.getCallingCardRepository();
        blockedRepo = app.getBlockedNumbersRepository();
        notesRepo = app.getCallNotesRepository();
        speedDialRepo = app.getSpeedDialRepository();
        quickReplyRepo = app.getQuickReplyRepository();
        privateSpaceRepo = app.getPrivateSpaceRepository();
        reminderRepo = app.getCallReminderRepository();
        focusModeRepo = app.getFocusModeRepository();
        tagRepo = app.getCallerTagRepository();

        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_DTMF, 60);
        } catch (Exception ignored) {
        }

        bindViews();
        applyEdgeToEdgeInsets();
        setupTopBar();
        setupKeypad();
        setupRecents();
        setupContacts();
        setupSuiteHub();
        setupFloatingNav();

        if (savedInstanceState != null) {
            activeTabIndex = savedInstanceState.getInt(STATE_TAB, TAB_KEYPAD);
            currentRecentsFilter = savedInstanceState.getInt(STATE_RECENTS_FILTER, FILTER_ALL);
            if (currentRecentsFilter == FILTER_MISSED) chipGroupRecentsFilter.check(R.id.chipFilterMissed);
            else if (currentRecentsFilter == FILTER_INCOMING) chipGroupRecentsFilter.check(R.id.chipFilterIncoming);
            else if (currentRecentsFilter == FILTER_OUTGOING) chipGroupRecentsFilter.check(R.id.chipFilterOutgoing);
            else if (currentRecentsFilter == FILTER_UNKNOWN) chipGroupRecentsFilter.check(R.id.chipFilterUnknown);
            else if (currentRecentsFilter == FILTER_TAGGED) chipGroupRecentsFilter.check(R.id.chipFilterTagged);
            else chipGroupRecentsFilter.check(R.id.chipFilterAll);

            String savedDial = savedInstanceState.getString(STATE_DIAL, "");
            if (savedDial != null && !savedDial.isEmpty()) {
                dialBuffer.setLength(0);
                dialBuffer.append(savedDial);
                updateDialDisplay();
            }
        }

        handleDialIntent(getIntent());
        selectTab(activeTabIndex, false);
        requestCorePermissionsIfNeeded();
    }

    @Override
    protected void onStart() {
        super.onStart();
        CallManager.getInstance().addListener(this);
    }

    @Override
    protected void onStop() {
        CallManager.getInstance().removeListener(this);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedThemeMode != ThemeManager.getThemeMode(this) || appliedAppearanceMode != ThemeManager.getAppearanceMode(this)) {
            recreate();
            return;
        }
        applyDialpadVisualStyle();
        refreshDefaultDialerBanner();
        refreshSimUi();
        refreshFocusModeUi();
        loadPhoneDataAsync();
        refreshSuiteHub();
        if (recentsAdapter != null && recentsAdapter.getItemCount() > 0) recentsAdapter.notifyDataSetChanged();
        if (contactsAdapter != null && contactsAdapter.getItemCount() > 0) contactsAdapter.notifyDataSetChanged();
        refreshClipboardPastePill();
        maybeShowPostCallSummary();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refreshClipboardPastePill();
    }

    @Override
    protected void onDestroy() {
        if (toneGenerator != null) {
            try {
                toneGenerator.release();
            } catch (Exception ignored) {
            }
            toneGenerator = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTabIndex);
        outState.putString(STATE_DIAL, dialBuffer.toString());
        outState.putInt(STATE_RECENTS_FILTER, currentRecentsFilter);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDialIntent(intent);
    }

    @Override
    public void onCallSnapshotChanged(CallManager.CallUiSnapshot snapshot) {
        if (snapshot != null && snapshot.primary != null) {
            cardReturnToCall.setVisibility(View.VISIBLE);
            tvReturnToCall.setText(snapshot.primary.callerName + " · Tap to return");
        } else {
            cardReturnToCall.setVisibility(View.GONE);
        }
        updateFakeCallTileAvailability();
    }

    private void bindViews() {
        tabContainers = new View[]{
                findViewById(R.id.tabKeypadContainer),
                findViewById(R.id.tabRecentsContainer),
                findViewById(R.id.tabContactsContainer),
                findViewById(R.id.tabSuiteContainer)
        };
        floatingNavBar = findViewById(R.id.floatingNavBar);
        navActiveIndicator = findViewById(R.id.navActiveIndicator);
        navIcons = new ImageView[]{
                findViewById(R.id.ivNavKeypad),
                findViewById(R.id.ivNavRecents),
                findViewById(R.id.ivNavContacts),
                findViewById(R.id.ivNavSuite)
        };
        navLabels = new TextView[]{
                findViewById(R.id.tvNavKeypad),
                findViewById(R.id.tvNavRecents),
                findViewById(R.id.tvNavContacts),
                findViewById(R.id.tvNavSuite)
        };

        chipActiveFocusTop = findViewById(R.id.chipActiveFocusTop);
        tvActiveFocusTop = findViewById(R.id.tvActiveFocusTop);
        cardDefaultDialerBanner = findViewById(R.id.cardDefaultDialerBanner);
        cardReturnToCall = findViewById(R.id.cardReturnToCall);
        tvReturnToCall = findViewById(R.id.tvReturnToCall);
        btnSimPill = findViewById(R.id.btnSimPill);
        tvSimPillLabel = findViewById(R.id.tvSimPillLabel);

        chipClipboardPaste = findViewById(R.id.chipClipboardPaste);
        tvClipboardPaste = findViewById(R.id.tvClipboardPaste);
        btnKeypadWhatsApp = findViewById(R.id.btnKeypadWhatsApp);
        tvDialNumber = findViewById(R.id.tvDialNumber);
        btnBackspace = findViewById(R.id.btnBackspace);
        btnCallAction = findViewById(R.id.btnCallAction);

        emptyRecentsState = findViewById(R.id.emptyRecentsState);
        chipGroupRecentsFilter = findViewById(R.id.chipGroupRecentsFilter);

        favouritesSection = findViewById(R.id.favouritesSection);
        emptyContactsState = findViewById(R.id.emptyContactsState);
        etSearchContacts = findViewById(R.id.etSearchContacts);

        chipGroupFocusMode = findViewById(R.id.chipGroupFocusMode);
        tvFocusModeStatus = findViewById(R.id.tvFocusModeStatus);
        defaultCardBackdropPreview = findViewById(R.id.defaultCardBackdropPreview);
        ivDefaultCardThumb = findViewById(R.id.ivDefaultCardThumb);
        tvDefaultCardStatus = findViewById(R.id.tvDefaultCardStatus);
        tvRemindersCount = findViewById(R.id.tvRemindersCount);
        savedCardsListContainer = findViewById(R.id.savedCardsListContainer);
    }

    private void applyEdgeToEdgeInsets() {
        View topBar = findViewById(R.id.topBar);
        View navWrapper = findViewById(R.id.floatingNavWrapper);
        float d = getResources().getDisplayMetrics().density;
        int topBase = Math.round(12 * d);
        int bottomBase = Math.round(12 * d);
        int navSide = Math.round(20 * d);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.mainRoot), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topBar.setPadding(topBar.getPaddingLeft(), bars.top + topBase, topBar.getPaddingRight(), topBar.getPaddingBottom());
            navWrapper.setPadding(navSide, 0, navSide, bars.bottom + bottomBase);
            return insets;
        });
    }

    private void setupTopBar() {
        findViewById(R.id.btnEnableDefaultDialer).setOnClickListener(v -> requestDefaultDialerRole());

        chipActiveFocusTop.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            selectTab(TAB_SUITE, true);
        });

        cardReturnToCall.setOnClickListener(v -> {
            Intent i = new Intent(this, InCallActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });

        findViewById(R.id.btnAboutInfo).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            AboutSheetHelper.show(this);
        });

        findViewById(R.id.btnSettingsSheet).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            startActivity(new Intent(this, SettingsActivity.class));
        });
    }

    private void setupFloatingNav() {
        int[] itemIds = new int[]{
                R.id.navItemKeypad,
                R.id.navItemRecents,
                R.id.navItemContacts,
                R.id.navItemSuite
        };
        for (int i = 0; i < itemIds.length; i++) {
            final int idx = i;
            findViewById(itemIds[i]).setOnClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
                selectTab(idx, true);
            });
        }

        int navSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.parseColor("#22202A"));
        int navStroke = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant, Color.parseColor("#33FFFFFF"));
        float d = getResources().getDisplayMetrics().density;
        GradientDrawable navBg = new GradientDrawable();
        navBg.setShape(GradientDrawable.RECTANGLE);
        navBg.setCornerRadius(34f * d);
        navBg.setColor(ColorUtils.setAlphaComponent(navSurface, 232));
        navBg.setStroke(Math.round(1f * d), ColorUtils.setAlphaComponent(navStroke, 145));
        floatingNavBar.setBackground(navBg);

        floatingNavBar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                positionNavIndicator(activeTabIndex, false));
    }

    private void selectTab(int index, boolean animate) {
        boolean changed = (activeTabIndex != index);
        activeTabIndex = index;

        int activeColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSecondaryContainer, 0xFFFFFFFF);
        int idleColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF999999);

        for (int i = 0; i < tabContainers.length; i++) {
            boolean sel = (i == index);
            tabContainers[i].setVisibility(sel ? View.VISIBLE : View.GONE);
            if (sel && animate && changed) {
                SpringAnimHelper.revealTab(tabContainers[i]);
            }
            int color = sel ? activeColor : idleColor;
            navIcons[i].setImageTintList(ColorStateList.valueOf(color));
            navLabels[i].setTextColor(color);
            if (sel && animate) SpringAnimHelper.bounce(navIcons[i]);
        }
        positionNavIndicator(index, animate);
        if (index == TAB_SUITE) {
            refreshSuiteHub();
        }
    }

    private void positionNavIndicator(int index, boolean animate) {
        int innerWidth = floatingNavBar.getWidth() - floatingNavBar.getPaddingLeft() - floatingNavBar.getPaddingRight();
        if (innerWidth <= 0) return;
        int slotWidth = innerWidth / 4;
        ViewGroup.LayoutParams lp = navActiveIndicator.getLayoutParams();
        if (lp.width != slotWidth) {
            lp.width = slotWidth;
            navActiveIndicator.setLayoutParams(lp);
        }
        float targetX = index * slotWidth;
        if (animate) SpringAnimHelper.springTranslationX(navActiveIndicator, targetX);
        else navActiveIndicator.setTranslationX(targetX);
    }

    private void setupKeypad() {
        RecyclerView rvT9 = findViewById(R.id.rvT9Matches);
        rvT9.setLayoutManager(new LinearLayoutManager(this));
        rvT9.setItemAnimator(null);
        t9Adapter = new T9Adapter(new T9Adapter.Callback() {
            @Override
            public void onSelect(ContactItem contact) {
                dialBuffer.setLength(0);
                dialBuffer.append(contact.number);
                updateDialDisplay();
            }

            @Override
            public void onCall(ContactItem contact) {
                initiateCall(contact.number);
            }
        });
        rvT9.setAdapter(t9Adapter);

        bindDialKey(R.id.key1, "1", "", ToneGenerator.TONE_DTMF_1, -1);
        bindDialKey(R.id.key2, "2", "ABC", ToneGenerator.TONE_DTMF_2, 2);
        bindDialKey(R.id.key3, "3", "DEF", ToneGenerator.TONE_DTMF_3, 3);
        bindDialKey(R.id.key4, "4", "GHI", ToneGenerator.TONE_DTMF_4, 4);
        bindDialKey(R.id.key5, "5", "JKL", ToneGenerator.TONE_DTMF_5, 5);
        bindDialKey(R.id.key6, "6", "MNO", ToneGenerator.TONE_DTMF_6, 6);
        bindDialKey(R.id.key7, "7", "PQRS", ToneGenerator.TONE_DTMF_7, 7);
        bindDialKey(R.id.key8, "8", "TUV", ToneGenerator.TONE_DTMF_8, 8);
        bindDialKey(R.id.key9, "9", "WXYZ", ToneGenerator.TONE_DTMF_9, 9);
        bindDialKey(R.id.keyStar, "*", "", ToneGenerator.TONE_DTMF_S, -1);
        bindDialKey(R.id.key0, "0", "+", ToneGenerator.TONE_DTMF_0, 0);
        bindDialKey(R.id.keyHash, "#", "", ToneGenerator.TONE_DTMF_P, -1);

        btnBackspace.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
            SpringAnimHelper.bounce(v);
            if (dialBuffer.length() > 0) {
                dialBuffer.deleteCharAt(dialBuffer.length() - 1);
                updateDialDisplay();
            }
        });
        btnBackspace.setOnLongClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_HEAVY_CLICK);
            dialBuffer.setLength(0);
            updateDialDisplay();
            return true;
        });

        chipClipboardPaste.setOnClickListener(v -> {
            if (!clipboardDetectedNumber.isEmpty()) {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
                SpringAnimHelper.bounce(v);
                dialBuffer.setLength(0);
                dialBuffer.append(PhoneNumberInputFilter.sanitizeDialpadInput(clipboardDetectedNumber));
                updateDialDisplay();
                chipClipboardPaste.setVisibility(View.GONE);
            }
        });

        btnKeypadWhatsApp.setOnClickListener(v -> {
            String num = dialBuffer.toString().trim();
            if (!num.isEmpty()) {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
                SpringAnimHelper.bounce(v);
                WhatsAppHelper.openChat(this, num);
            }
        });

        btnSimPill.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            showSimPreferenceDialog();
        });

        SpringAnimHelper.attachExpressivePress(btnCallAction, 31f, 18f);
        btnCallAction.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_SUCCESS);
            String num = dialBuffer.toString().trim();
            if (num.isEmpty() && !allRecents.isEmpty()) {
                dialBuffer.append(allRecents.get(0).number);
                updateDialDisplay();
            } else if (!num.isEmpty()) {
                initiateCall(num);
            }
        });
        applyDialpadVisualStyle();
    }

    private void applyDialpadVisualStyle() {
        int style = DialerSettings.getDialpadStyle(this);
        float d = getResources().getDisplayMetrics().density;
        int glassFill = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.parseColor("#24FFFFFF"));
        int glassStroke = ColorUtils.setAlphaComponent(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant, Color.parseColor("#28FFFFFF")), 120);

        float restCornerDp;
        float pressedCornerDp;
        int bg;
        int strokeWidthPx;

        if (style == DialerSettings.DIALPAD_MINIMAL) {
            restCornerDp = 24f;
            pressedCornerDp = 16f;
            bg = Color.TRANSPARENT;
            strokeWidthPx = 0;
        } else if (style == DialerSettings.DIALPAD_SQUIRCLE) {
            restCornerDp = 18f;
            pressedCornerDp = 10f;
            bg = glassFill;
            strokeWidthPx = Math.round(1f * d);
        } else if (style == DialerSettings.DIALPAD_CIRCLES) {
            restCornerDp = 32f;
            pressedCornerDp = 20f;
            bg = glassFill;
            strokeWidthPx = 0;
        } else {
            restCornerDp = 34f;
            pressedCornerDp = 16f;
            bg = glassFill;
            strokeWidthPx = Math.round(1f * d);
        }

        for (int id : dialKeyIds) {
            MaterialCardView keyCard = findViewById(id);
            keyCard.setCardBackgroundColor(bg);
            keyCard.setStrokeColor(glassStroke);
            keyCard.setStrokeWidth(strokeWidthPx);
            keyCard.setRadius(restCornerDp * d);
            SpringAnimHelper.attachExpressivePress(keyCard, restCornerDp, pressedCornerDp);
        }
    }

    private void bindDialKey(int viewId, String digit, String letters, int dtmfTone, int speedDialSlot) {
        View keyView = findViewById(viewId);
        TextView tvDigit = keyView.findViewById(R.id.tvKeyDigit);
        TextView tvLetters = keyView.findViewById(R.id.tvKeyLetters);
        tvDigit.setText(digit);
        tvLetters.setText(letters);
        tvLetters.setVisibility(letters.isEmpty() ? View.GONE : View.VISIBLE);

        keyView.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
            if (DialerSettings.isDialpadTonesEnabled(this) && toneGenerator != null) {
                try {
                    toneGenerator.startTone(dtmfTone, 75);
                } catch (Exception ignored) {
                }
            }
            if (PhoneNumberInputFilter.canAppendDialpadChar(dialBuffer, digit.charAt(0))) {
                dialBuffer.append(digit);
                updateDialDisplay();
            }
        });

        if (speedDialSlot == 0) {
            keyView.setOnLongClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_HEAVY_CLICK);
                if (PhoneNumberInputFilter.canAppendDialpadChar(dialBuffer, '+')) {
                    dialBuffer.append("+");
                    updateDialDisplay();
                }
                return true;
            });
        } else if (speedDialSlot >= 2 && speedDialSlot <= 9) {
            keyView.setOnLongClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_HEAVY_CLICK);
                SpeedDialRepository.SpeedDialEntry entry = speedDialRepo.getSlot(speedDialSlot);
                if (entry != null) {
                    initiateCall(entry.number);
                } else {
                    showAssignSpeedDialPrompt(speedDialSlot);
                }
                return true;
            });
        }
    }

    private void updateDialDisplay() {
        String text = dialBuffer.toString();
        tvDialNumber.setText(text);
        SpringAnimHelper.springShowHidePop(btnBackspace, !text.isEmpty());
        btnKeypadWhatsApp.setVisibility(text.replaceAll("[^0-9]", "").length() >= 7 ? View.VISIBLE : View.GONE);
        if (text.isEmpty()) {
            t9Adapter.submitList(new ArrayList<>());
        } else {
            t9Adapter.setQuery(text);
            List<ContactItem> visibleForT9 = new ArrayList<>(allContacts.size());
            for (ContactItem c : allContacts) {
                if (!privateSpaceRepo.isPrivateNumber(c.number)) visibleForT9.add(c);
            }
            t9Adapter.submitList(T9SearchEngine.search(visibleForT9, text, 6));
        }
    }

    private void setupRecents() {
        RecyclerView rvRecents = findViewById(R.id.rvRecents);
        rvRecents.setLayoutManager(new LinearLayoutManager(this));
        rvRecents.setItemAnimator(null);
        rvRecents.setItemViewCacheSize(20);
        recentsAdapter = new RecentsAdapter(new RecentsAdapter.Callback() {
            @Override
            public void onCall(RecentCallItem item) {
                if (item.number != null && !item.number.trim().isEmpty()) initiateCall(item.number);
            }

            @Override
            public void onMoreOptions(RecentCallItem item) {
                showNumberActionsDialog(item.getDisplayTitle(), item.number, null);
            }
        }, cardRepo, notesRepo, tagRepo);
        rvRecents.setAdapter(recentsAdapter);
        new ItemTouchHelper(new SwipeActionCallback(this, new SwipeActionCallback.Listener() {
            @Override
            public void onSwipeRightCall(int position) {
                if (position >= 0 && position < recentsAdapter.getCurrentList().size()) {
                    RecentCallItem item = recentsAdapter.getCurrentList().get(position);
                    if (item.number != null && !item.number.trim().isEmpty()) initiateCall(item.number);
                }
            }
            @Override
            public void onSwipeLeftMessage(int position) {
                if (position >= 0 && position < recentsAdapter.getCurrentList().size()) {
                    RecentCallItem item = recentsAdapter.getCurrentList().get(position);
                    if (item.number != null && !item.number.trim().isEmpty()) WhatsAppHelper.openChat(MainActivity.this, item.number);
                }
            }
        })).attachToRecyclerView(rvRecents);

        chipGroupRecentsFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipFilterMissed) currentRecentsFilter = FILTER_MISSED;
            else if (id == R.id.chipFilterIncoming) currentRecentsFilter = FILTER_INCOMING;
            else if (id == R.id.chipFilterOutgoing) currentRecentsFilter = FILTER_OUTGOING;
            else if (id == R.id.chipFilterUnknown) currentRecentsFilter = FILTER_UNKNOWN;
            else if (id == R.id.chipFilterTagged) currentRecentsFilter = FILTER_TAGGED;
            else currentRecentsFilter = FILTER_ALL;
            applyRecentsFilter();
        });

        findViewById(R.id.btnGrantRecentsPerm).setOnClickListener(v -> requestCorePermissions());
    }

    private void applyRecentsFilter() {
        List<RecentCallItem> filtered = new ArrayList<>();
        for (RecentCallItem item : allRecents) {
            if (currentRecentsFilter == FILTER_ALL) {
                filtered.add(item);
            } else if (currentRecentsFilter == FILTER_MISSED
                    && (item.type == CallLog.Calls.MISSED_TYPE || item.type == CallLog.Calls.REJECTED_TYPE)) {
                filtered.add(item);
            } else if (currentRecentsFilter == FILTER_INCOMING && item.type == CallLog.Calls.INCOMING_TYPE) {
                filtered.add(item);
            } else if (currentRecentsFilter == FILTER_OUTGOING && item.type == CallLog.Calls.OUTGOING_TYPE) {
                filtered.add(item);
            } else if (currentRecentsFilter == FILTER_UNKNOWN
                    && (item.name == null || item.name.trim().isEmpty())) {
                filtered.add(item);
            } else if (currentRecentsFilter == FILTER_TAGGED
                    && tagRepo != null && !tagRepo.getTag(item.number).isEmpty()) {
                filtered.add(item);
            }
        }
        recentsAdapter.submitList(filtered);
        emptyRecentsState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void setupContacts() {
        RecyclerView rvFavs = findViewById(R.id.rvFavourites);
        rvFavs.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        favouritesAdapter = new FavouritesAdapter(new FavouritesAdapter.Callback() {
            @Override public void onCall(ContactItem contact) { initiateCall(contact.number); }
            @Override public void onOpenProfile(ContactItem contact) {
                ContactProfileActivity.open(MainActivity.this, contact.name, contact.number, contact);
            }
        });
        rvFavs.setAdapter(favouritesAdapter);

        RecyclerView rvContacts = findViewById(R.id.rvContacts);
        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        rvContacts.setItemAnimator(null);
        rvContacts.setItemViewCacheSize(24);
        contactsAdapter = new ContactsAdapter(new ContactsAdapter.Callback() {
            @Override
            public void onCall(ContactItem contact) { initiateCall(contact.number); }

            @Override
            public void onEditCallingCard(ContactItem contact) {
                openCardEditor(CallingCard.normalizePhoneKey(contact.number), contact.name);
            }

            @Override
            public void onOptions(ContactItem contact) {
                showNumberActionsDialog(contact.name, contact.number, contact);
            }
        }, cardRepo);
        rvContacts.setAdapter(contactsAdapter);
        new ItemTouchHelper(new SwipeActionCallback(this, new SwipeActionCallback.Listener() {
            @Override
            public void onSwipeRightCall(int position) {
                if (position >= 0 && position < contactsAdapter.getCurrentList().size()) {
                    initiateCall(contactsAdapter.getCurrentList().get(position).number);
                }
            }
            @Override
            public void onSwipeLeftMessage(int position) {
                if (position >= 0 && position < contactsAdapter.getCurrentList().size()) {
                    WhatsAppHelper.openChat(MainActivity.this, contactsAdapter.getCurrentList().get(position).number);
                }
            }
        })).attachToRecyclerView(rvContacts);

        etSearchContacts.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                applyContactsFilter(s == null ? "" : s.toString());
            }
        });

        findViewById(R.id.btnGrantContactsPerm).setOnClickListener(v -> requestCorePermissions());
    }

    private void applyContactsFilter(String rawQuery) {
        String q = rawQuery.trim().toLowerCase(Locale.getDefault());
        List<ContactItem> filtered = new ArrayList<>();
        List<ContactItem> favs = new ArrayList<>();
        for (ContactItem c : allContacts) {
            if (privateSpaceRepo.isPrivateNumber(c.number)) continue;
            if (c.starred) favs.add(c);
            if (q.isEmpty() || c.name.toLowerCase(Locale.getDefault()).contains(q) || c.number.contains(q)) {
                filtered.add(c);
            }
        }
        if (DialerSettings.getContactSortOrder(this) == DialerSettings.SORT_LAST_NAME) {
            Collections.sort(filtered, (a, b) -> {
                int cmp = lastNameOf(a.name).compareToIgnoreCase(lastNameOf(b.name));
                return cmp != 0 ? cmp : a.name.compareToIgnoreCase(b.name);
            });
        }
        favouritesAdapter.submitList(favs);
        favouritesSection.setVisibility(favs.isEmpty() || !q.isEmpty() ? View.GONE : View.VISIBLE);
        contactsAdapter.submitList(filtered);
        emptyContactsState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static String lastNameOf(String fullName) {
        if (fullName == null) return "";
        String trimmed = fullName.trim();
        int sp = trimmed.lastIndexOf(' ');
        return (sp >= 0 && sp + 1 < trimmed.length()) ? trimmed.substring(sp + 1) : trimmed;
    }

    private void setupSuiteHub() {
        findViewById(R.id.btnVoiceEngine).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showVoiceEngineSheet(this);
        });

        findViewById(R.id.btnConfigureFocusMode).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showFocusModeConfigSheet(
                    this, focusModeRepo, this::refreshFocusModeUi,
                    () -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            );
        });

        findViewById(R.id.btnEditDefaultCard).setOnClickListener(v ->
                openCardEditor(CallingCard.DEFAULT_KEY, "Default"));

        findViewById(R.id.btnPreviewDefaultCard).setOnClickListener(v -> {
            CallingCard card = cardRepo.getCardByKey(CallingCard.DEFAULT_KEY);
            launchPreviewCall("Arnab", PhoneNumberInputFilter.DEFAULT_FAKE_NUMBER, card);
        });

        View tileFake = findViewById(R.id.tileFakeCall);
        tileFakeCallView = tileFake;
        View tilePrivate = findViewById(R.id.tilePrivateSpace);
        View tileInsights = findViewById(R.id.tileCallInsights);
        View tileReminders = findViewById(R.id.tileReminders);
        View tileBlocking = findViewById(R.id.tileBlockingRules);
        View tileBackup = findViewById(R.id.tileBackupExport);
        View tileSpeed = findViewById(R.id.tileSpeedDial);
        View tileQuick = findViewById(R.id.tileQuickReplies);
        View tileRecs = findViewById(R.id.tileRecordings);

        SpringAnimHelper.attachExpressivePress(tileFake, 24f, 16f);
        SpringAnimHelper.attachExpressivePress(tilePrivate, 24f, 16f);
        MaterialCardView[] toolRows = new MaterialCardView[]{
                (MaterialCardView) tileInsights,
                (MaterialCardView) tileReminders,
                (MaterialCardView) tileBlocking,
                (MaterialCardView) tileSpeed,
                (MaterialCardView) tileQuick,
                (MaterialCardView) tileRecs,
                (MaterialCardView) tileBackup
        };
        for (int i = 0; i < toolRows.length; i++) {
            ExpressiveShapeHelper.applyGroupedCorners(toolRows[i], i, toolRows.length);
        }

        tileFake.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            if (CallManager.getInstance().isRealCallInProgress(this)) {
                Toast.makeText(this, "Fake call is unavailable while a real call is in progress", Toast.LENGTH_SHORT).show();
                return;
            }
            SuiteSheetsHelper.showFakeCallStudioSheet(
                    this, focusModeRepo,
                    new SuiteSheetsHelper.FakeCallCallback() {
                        @Override public void onPickVoiceAudio() { fakeAudioPickerLauncher.launch(new String[]{"audio/*"}); }
                        @Override public String consumePickedAudioUri() { String u = pendingFakeAudioUri; pendingFakeAudioUri = ""; return u; }
                    },
                    () -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            );
        });
        tilePrivate.setOnClickListener(v -> { RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK); authenticateAndOpenPrivateSpace(); });
        tileInsights.setOnClickListener(v -> { RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK); SuiteSheetsHelper.showCallInsightsSheet(this, allRecents); });
        tileReminders.setOnClickListener(v -> { RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK); SuiteSheetsHelper.showRemindersSheet(this, reminderRepo, this::refreshSuiteHub); });
        tileBlocking.setOnClickListener(v -> { RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK); SuiteSheetsHelper.showBlockingRulesSheet(this, blockedRepo); });
        tileSpeed.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showSpeedDialManagerSheet(this, speedDialRepo, this::showAssignSpeedDialPrompt);
        });
        tileRecs.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showCallRecordingsSheet(this);
        });
        tileQuick.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showQuickRepliesManagerSheet(this, quickReplyRepo);
        });
        tileBackup.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showBackupExportSheet(this, allRecents.size(), new SuiteSheetsHelper.BackupVaultCallback() {
                @Override
                public void onBackupVault() {
                    String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/json");
                    i.putExtra(Intent.EXTRA_TITLE, "PulseDial_Backup_" + stamp + ".json");
                    vaultExportLauncher.launch(i);
                }

                @Override
                public void onRestoreVault() {
                    vaultImportLauncher.launch(new String[]{"application/json", "text/plain", "*/*"});
                }

                @Override
                public void onExportHistory(boolean asCsv) {
                    exportAsCsv = asCsv;
                    String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(exportAsCsv ? "text/csv" : "application/json");
                    i.putExtra(Intent.EXTRA_TITLE, "PulseDial_History_" + stamp + (exportAsCsv ? ".csv" : ".json"));
                    exportFileLauncher.launch(i);
                }
            });
        });
    }

    private void refreshFocusModeUi() {
        String activeId = focusModeRepo.getActiveModeId();
        List<FocusModeRepository.FocusModeItem> allModes = focusModeRepo.getAllModes();
        boolean autoFlag = DialerSettings.isFocusAutoAnswerVoiceEnabled(this);
        int delayFlag = DialerSettings.getFocusAutoAnswerDelaySec(this);

        StringBuilder fp = new StringBuilder(activeId).append('|').append(autoFlag).append('|').append(delayFlag);
        for (FocusModeRepository.FocusModeItem m : allModes) {
            fp.append('|').append(m.id).append(':').append(m.name);
        }
        String focusFp = fp.toString();
        if (focusFp.equals(lastFocusUiFingerprint) && chipGroupFocusMode.getChildCount() > 0) {
            return;
        }
        lastFocusUiFingerprint = focusFp;

        chipGroupFocusMode.removeAllViews();
        float d = getResources().getDisplayMetrics().density;

        Chip offChip = new Chip(this);
        offChip.setText("Off");
        offChip.setCheckable(true);
        offChip.setCheckedIconVisible(false);
        offChip.setChipCornerRadius(18f * d);
        offChip.setChecked(FocusModeRepository.MODE_OFF.equals(activeId));
        offChip.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            focusModeRepo.setActiveModeId(FocusModeRepository.MODE_OFF);
            refreshFocusModeUi();
        });
        chipGroupFocusMode.addView(offChip);

        for (FocusModeRepository.FocusModeItem m : allModes) {
            Chip chip = new Chip(this);
            chip.setText(m.name);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(false);
            chip.setChipCornerRadius(18f * d);
            chip.setChecked(m.id.equals(activeId));
            chip.setOnClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
                focusModeRepo.setActiveModeId(m.id);
                refreshFocusModeUi();
            });
            chip.setOnLongClickListener(v -> {
                focusModeRepo.setActiveModeId(m.id);
                refreshFocusModeUi();
                SuiteSheetsHelper.showFocusModeConfigSheet(
                        this, focusModeRepo, this::refreshFocusModeUi,
                        () -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                );
                return true;
            });
            chipGroupFocusMode.addView(chip);
        }

        Chip addChip = new Chip(this);
        addChip.setText("+ Add Mode");
        addChip.setCheckable(false);
        addChip.setChipCornerRadius(18f * d);
        addChip.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SuiteSheetsHelper.showAddCustomModeSheet(this, focusModeRepo, this::refreshFocusModeUi);
        });
        chipGroupFocusMode.addView(addChip);

        FocusModeRepository.FocusModeItem active = focusModeRepo.getActiveMode();
        if (active == null) {
            tvFocusModeStatus.setText("Off");
            chipActiveFocusTop.setVisibility(View.GONE);
        } else {
            boolean auto = DialerSettings.isFocusAutoAnswerVoiceEnabled(this);
            tvFocusModeStatus.setText(auto
                    ? (active.name + " · Auto-answer in " + DialerSettings.getFocusAutoAnswerDelaySec(this) + "s")
                    : (active.name + " · Paused"));
            tvActiveFocusTop.setText(active.name + " Mode");
            chipActiveFocusTop.setVisibility(View.VISIBLE);
        }
    }

    private void authenticateAndOpenPrivateSpace() {
        try {
            BiometricManager bm = BiometricManager.from(this);
            int authTypes = BiometricManager.Authenticators.BIOMETRIC_WEAK
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
            if (bm.canAuthenticate(authTypes) == BiometricManager.BIOMETRIC_SUCCESS) {
                BiometricPrompt prompt = new BiometricPrompt(
                        this,
                        ContextCompat.getMainExecutor(this),
                        new BiometricPrompt.AuthenticationCallback() {
                            @Override
                            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                                if (!isFinishing() && !isDestroyed()) openPrivateSpaceSheet();
                            }

                            @Override
                            public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                                if (isFinishing() || isDestroyed()) return;
                                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED
                                        && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                                    promptPrivateSpaceFallbackPin();
                                }
                            }
                        }
                );
                BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Private Space")
                        .setSubtitle("Use fingerprint or device lock")
                        .setAllowedAuthenticators(authTypes)
                        .build();
                prompt.authenticate(info);
                return;
            }
        } catch (Throwable ignored) {
        }
        promptPrivateSpaceFallbackPin();
    }

    private void openPrivateSpaceSheet() {
        SuiteSheetsHelper.showPrivateSpaceSheet(this, privateSpaceRepo, new SuiteSheetsHelper.PrivateSpaceCallback() {
            @Override public void onCallPrivate(String number) { initiateCall(number); }
            @Override public void onPrivateListChanged() {
                applyContactsFilter(etSearchContacts.getText() == null ? "" : etSearchContacts.getText().toString());
            }
        });
    }

    private void promptPrivateSpaceFallbackPin() {
        String savedPin = privateSpaceRepo.getFallbackPin();
        ExpressiveSheetHelper.showTextInputSheet(
                this,
                R.drawable.ic_lock,
                savedPin.isEmpty() ? "Create PIN" : "Unlock Private Space",
                savedPin.isEmpty() ? "Set a 4+ digit PIN to protect hidden contacts" : "Enter your Private Space PIN",
                "4-digit PIN",
                "",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD,
                savedPin.isEmpty() ? "Create & Open" : "Unlock",
                entered -> {
                    String clean = entered == null ? "" : entered.trim();
                    if (savedPin.isEmpty()) {
                        if (clean.length() < 4) {
                            Toast.makeText(this, "Enter at least 4 digits", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        privateSpaceRepo.setFallbackPin(clean);
                        openPrivateSpaceSheet();
                    } else if (savedPin.equals(clean)) {
                        openPrivateSpaceSheet();
                    } else {
                        Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void refreshSuiteHub() {
        refreshFocusModeUi();
        updateFakeCallTileAvailability();
        int remCount = reminderRepo.getUpcomingReminders().size();
        tvRemindersCount.setText(remCount == 0 ? "" : String.valueOf(remCount));

        CallingCard def = cardRepo.getCardByKey(CallingCard.DEFAULT_KEY);
        tvDefaultCardStatus.setText(def.getMediaSummary());

        String thumbPath = resolveCardThumbnailPath(def);
        if (thumbPath != null) {
            loadThumbnailInto(thumbPath, ivDefaultCardThumb, defaultCardBackdropPreview, 720);
        } else {
            ivDefaultCardThumb.setVisibility(View.GONE);
            defaultCardBackdropPreview.setVisibility(View.VISIBLE);
        }

        List<CallingCard> all = cardRepo.getAllCardsList();
        List<CallingCard> customs = new ArrayList<>();
        StringBuilder cardsFp = new StringBuilder();
        for (CallingCard c : all) {
            if (!CallingCard.DEFAULT_KEY.equals(c.phoneKey)) {
                customs.add(c);
                cardsFp.append(c.phoneKey).append('|').append(c.displayLabel).append('|')
                        .append(c.mediaType).append('|').append(c.localPath).append('|')
                        .append(c.contactTheme).append(';');
            }
        }
        String nextCardsFp = cardsFp.toString();
        if (nextCardsFp.equals(lastSuiteCardsFingerprint) && savedCardsListContainer.getChildCount() > 0) {
            return;
        }
        lastSuiteCardsFingerprint = nextCardsFp;
        savedCardsListContainer.removeAllViews();

        if (customs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No custom contact cards yet.");
            empty.setTextSize(13f);
            empty.setAlpha(0.70f);
            savedCardsListContainer.addView(empty);
            return;
        }

        float d = getResources().getDisplayMetrics().density;
        int surfaceColor = MaterialColors.getColor(this, R.attr.pulseSurfaceGlass, 0xCC1E1E24);
        int strokeColor = MaterialColors.getColor(this, R.attr.pulseSurfaceStroke, 0x26FFFFFF);

        for (int i = 0; i < customs.size(); i++) {
            final CallingCard card = customs.get(i);
            MaterialCardView rowCard = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(3 * d);
            rowCard.setLayoutParams(lp);
            rowCard.setCardBackgroundColor(surfaceColor);
            rowCard.setCardElevation(0f);
            rowCard.setStrokeColor(strokeColor);
            rowCard.setStrokeWidth(Math.round(1f * d));
            ExpressiveShapeHelper.applyGroupedCorners(rowCard, i, customs.size());

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int pad = Math.round(12 * d);
            row.setPadding(pad, pad, pad, pad);

            MaterialCardView thumbFrame = new MaterialCardView(this);
            int thumbSize = Math.round(48 * d);
            thumbFrame.setLayoutParams(new LinearLayout.LayoutParams(thumbSize, thumbSize));
            thumbFrame.setRadius(16 * d);
            thumbFrame.setCardElevation(0f);
            thumbFrame.setStrokeWidth(0);

            ImageView ivThumb = new ImageView(this);
            ivThumb.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            String cThumb = resolveCardThumbnailPath(card);
            if (cThumb != null) {
                loadThumbnailInto(cThumb, ivThumb, null, 200);
            } else {
                ivThumb.setImageResource(R.drawable.ic_sparkle);
                int iconPad = Math.round(12 * d);
                ivThumb.setPadding(iconPad, iconPad, iconPad, iconPad);
            }
            thumbFrame.addView(ivThumb);
            row.addView(thumbFrame);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colLp.leftMargin = Math.round(14 * d);
            col.setLayoutParams(colLp);

            TextView tvName = new TextView(this);
            tvName.setText(card.displayLabel);
            tvName.setTextSize(15f);
            tvName.setTypeface(tvName.getTypeface(), android.graphics.Typeface.BOLD);
            col.addView(tvName);

            TextView tvSub = new TextView(this);
            tvSub.setText(card.getMediaSummary() + " · " + CallingCard.getThemeName(card.contactTheme));
            tvSub.setTextSize(12f);
            tvSub.setAlpha(0.72f);
            col.addView(tvSub);

            row.addView(col);
            rowCard.addView(row);

            rowCard.setOnClickListener(v -> openCardEditor(card.phoneKey, card.displayLabel));
            rowCard.setOnLongClickListener(v -> {
                ExpressiveSheetHelper.SheetFrame df = ExpressiveSheetHelper.create(
                        this, R.drawable.ic_delete, "Remove Calling Card?", "Delete custom card for " + card.displayLabel
                );
                ExpressiveSheetHelper.addPillButton(df.body, "Delete Card", R.drawable.ic_delete, true, 6, () -> {
                    cardRepo.deleteCard(card.phoneKey);
                    refreshSuiteHub();
                    recentsAdapter.notifyDataSetChanged();
                    contactsAdapter.notifyDataSetChanged();
                    df.dialog.dismiss();
                });
                df.show();
                return true;
            });
            savedCardsListContainer.addView(rowCard);
        }
    }

    private String resolveCardThumbnailPath(CallingCard card) {
        if (card == null) return null;
        if (card.mediaType == CallingCard.MEDIA_PHOTO && card.hasValidMediaFile()) return card.localPath;
        if (card.mediaType == CallingCard.MEDIA_VIDEO && card.hasValidFallbackPhoto()) return card.fallbackPhotoPath;
        return null;
    }

    private void loadThumbnailInto(String path, ImageView target, View fallbackToHide, int maxDim) {
        String cacheKey = path + "@" + maxDim;
        Bitmap cached = thumbCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            target.setVisibility(View.VISIBLE);
            if (fallbackToHide != null) fallbackToHide.setVisibility(View.GONE);
            return;
        }
        AppExecutors.io(() -> {
            Bitmap bm = decodeSampledFile(path, maxDim);
            if (bm != null) {
                thumbCache.put(cacheKey, bm);
            }
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (bm != null) {
                    target.setImageBitmap(bm);
                    target.setVisibility(View.VISIBLE);
                    if (fallbackToHide != null) fallbackToHide.setVisibility(View.GONE);
                }
            });
        });
    }

    private static Bitmap decodeSampledFile(String path, int maxTarget) {
        try {
            File f = new File(path);
            if (!f.exists()) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int max = Math.max(o.outWidth, o.outHeight);
            int sample = 1;
            while (max / sample > maxTarget) sample *= 2;
            BitmapFactory.Options load = new BitmapFactory.Options();
            load.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, load);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void handleDialIntent(Intent intent) {
        if (intent == null) return;
        Uri data = intent.getData();
        if (data != null && "tel".equalsIgnoreCase(data.getScheme())) {
            String num = data.getSchemeSpecificPart();
            if (num != null && !num.trim().isEmpty()) {
                dialBuffer.setLength(0);
                dialBuffer.append(num.trim());
                updateDialDisplay();
                selectTab(TAB_KEYPAD, false);
            }
        }
    }

    private void initiateCall(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) return;
        final String dialNumber = rawNumber.trim();
        List<SimManager.SimOption> sims = SimManager.getAvailableSims(this);
        PhoneAccountHandle resolved = SimManager.resolveSimHandleForNumber(this, dialNumber);
        if (sims.size() >= 2 && resolved == null) {
            String[] labels = new String[sims.size()];
            for (int i = 0; i < sims.size(); i++) labels[i] = sims.get(i).label;
            ExpressiveSheetHelper.showSimpleChoiceSheet(
                    this, R.drawable.ic_sim, "Choose SIM", dialNumber, labels, null, null, -1,
                    which -> {
                        if (DialerSettings.isRememberContactSimEnabled(this)) {
                            SimManager.rememberContactSim(this, dialNumber, which);
                        }
                        DevicePhoneRepository.placeCall(this, dialNumber, sims.get(which).handle);
                    }
            );
        } else {
            DevicePhoneRepository.placeCall(this, dialNumber, resolved);
        }
    }

    private void openCardEditor(String phoneKey, String label) {
        Intent i = new Intent(this, CardEditorActivity.class);
        i.putExtra(CardEditorActivity.EXTRA_PHONE_KEY, phoneKey);
        i.putExtra(CardEditorActivity.EXTRA_DISPLAY_LABEL, label);
        startActivity(i);
    }

    private void launchPreviewCall(String name, String number, CallingCard card) {
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this, R.drawable.ic_play, "Preview Card", null,
                new String[]{"Incoming call", "Outgoing call"},
                null,
                null, -1,
                which -> {
                    if (CallManager.getInstance().startPreviewCall(name, number, card, which == 1)) {
                        startActivity(new Intent(this, InCallActivity.class));
                    } else {
                        Toast.makeText(this, "Finish the current call before previewing", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void showNumberActionsDialog(String displayName, String rawNumber, ContactItem contactOrNull) {
        ContactItem matched = contactOrNull;
        if (matched == null && rawNumber != null && !rawNumber.trim().isEmpty()) {
            String key = CallingCard.normalizePhoneKey(rawNumber);
            for (ContactItem c : allContacts) {
                if (CallingCard.normalizePhoneKey(c.number).equals(key)) {
                    matched = c;
                    break;
                }
            }
        }
        String cleanName = (matched != null && !matched.name.isEmpty()) ? matched.name : displayName;

        if (cleanName != null) {
            cleanName = cleanName.replaceAll("\\s+\\(\\d+\\)$", "").trim();
        }
        ContactProfileActivity.open(this, cleanName, rawNumber, matched);
    }

    private void showCallNoteSheet(String displayName, String rawNumber) {
        ExpressiveSheetHelper.showTextInputSheet(
                this, R.drawable.ic_note, "Call Note", displayName,
                "Write a note shown during live calls", notesRepo.getNote(rawNumber),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, "Save Note",
                text -> {
                    notesRepo.saveNote(rawNumber, text);
                    recentsAdapter.notifyDataSetChanged();
                }
        );
    }

    private void showAssignSpeedDialPrompt(int slot) {
        SpeedDialRepository.SpeedDialEntry existing = speedDialRepo.getSlot(slot);
        ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                this, R.drawable.ic_speed, "Speed Dial · Key " + slot, "Long-press " + slot + " on keypad to call instantly"
        );
        EditText et = ExpressiveSheetHelper.addPillInput(frame.body, "Phone number", existing != null ? existing.number : "", InputType.TYPE_CLASS_PHONE, 8);
        et.setFilters(new InputFilter[]{new PhoneNumberInputFilter()});
        ExpressiveSheetHelper.addPillButton(frame.body, "Save", R.drawable.ic_check, true, 4, () -> {
            String num = et.getText().toString().trim();
            if (!num.isEmpty()) {
                frame.dialog.dismiss();
                AppExecutors.io(() -> {
                    String contactName = DevicePhoneRepository.lookupContactName(this, num);
                    speedDialRepo.assignSlot(slot, contactName != null ? contactName : num, num);
                });
            }
        });
        if (existing != null) {
            ExpressiveSheetHelper.addPillButton(frame.body, "Clear Key " + slot, R.drawable.ic_delete, false, 8, () -> {
                speedDialRepo.clearSlot(slot);
                frame.dialog.dismiss();
            });
        }
        frame.show();
    }

    private void showQuickReplySendSheet(String number) {
        List<String> templates = quickReplyRepo.getTemplates();
        String[] items = templates.toArray(new String[0]);
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this, R.drawable.ic_sms, "Quick-Reply SMS", number, items, null, null, -1,
                which -> DevicePhoneRepository.sendQuickReplySms(this, number, items[which])
        );
    }

    private void showSimPreferenceDialog() {
        List<SimManager.SimOption> sims = SimManager.getAvailableSims(this);
        if (sims.isEmpty()) return;
        String[] labels = new String[sims.size() + 1];
        labels[0] = "Ask every time";
        for (int i = 0; i < sims.size(); i++) labels[i + 1] = sims.get(i).label;
        int current = SimManager.getPreferredSimIndex(this) + 1;
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this, R.drawable.ic_sim, "Calling SIM", "Choose default SIM for outgoing calls",
                labels, null, null, current,
                which -> {
                    SimManager.setPreferredSimIndex(this, which - 1);
                    refreshSimUi();
                }
        );
    }

    private void refreshSimUi() {
        List<SimManager.SimOption> sims = SimManager.getAvailableSims(this);
        if (sims.size() >= 2) {
            btnSimPill.setVisibility(View.VISIBLE);
            int pref = SimManager.getPreferredSimIndex(this);
            tvSimPillLabel.setText((pref >= 0 && pref < sims.size()) ? ("SIM " + (pref + 1)) : "Ask");
        } else {
            btnSimPill.setVisibility(View.GONE);
        }
    }

    private boolean isDefaultDialer() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
            return rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER);
        }
        TelecomManager tm = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
        return tm != null && getPackageName().equals(tm.getDefaultDialerPackage());
    }

    private void refreshDefaultDialerBanner() {
        cardDefaultDialerBanner.setVisibility(isDefaultDialer() ? View.GONE : View.VISIBLE);
    }

    @SuppressWarnings("deprecation")
    private void requestDefaultDialerRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                defaultDialerLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER));
            }
        } else {
            Intent intent = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER);
            intent.putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, getPackageName());
            defaultDialerLauncher.launch(intent);
        }
    }

    private void requestCorePermissionsIfNeeded() {
        List<String> needed = buildMissingPermissions();
        if (!needed.isEmpty()) permissionLauncher.launch(needed.toArray(new String[0]));
    }

    private void requestCorePermissions() {
        List<String> perms = buildMissingPermissions();
        if (!perms.isEmpty()) permissionLauncher.launch(perms.toArray(new String[0]));
        else loadPhoneDataAsync();
    }

    private List<String> buildMissingPermissions() {
        List<String> perms = new ArrayList<>();
        String[] base = new String[]{
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.WRITE_CONTACTS
        };
        for (String p : base) {
            if (!DevicePhoneRepository.hasPermission(this, p)) perms.add(p);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !DevicePhoneRepository.hasPermission(this, Manifest.permission.ANSWER_PHONE_CALLS)) {
            perms.add(Manifest.permission.ANSWER_PHONE_CALLS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !DevicePhoneRepository.hasPermission(this, Manifest.permission.BLUETOOTH_CONNECT)) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !DevicePhoneRepository.hasPermission(this, Manifest.permission.POST_NOTIFICATIONS)) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        return perms;
    }

    private void loadPhoneDataAsync() {
        AppExecutors.io(() -> {
            List<RecentCallItem> recents = DevicePhoneRepository.loadRecentCalls(this, 100);
            List<ContactItem> contacts = DevicePhoneRepository.loadContacts(this);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                allRecents = recents;
                allContacts = contacts;
                applyRecentsFilter();
                String query = etSearchContacts.getText() == null ? "" : etSearchContacts.getText().toString();
                applyContactsFilter(query);
                updateDialDisplay();
            });
        });
    }

    private void refreshClipboardPastePill() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) {
                chipClipboardPaste.setVisibility(View.GONE);
                return;
            }
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                chipClipboardPaste.setVisibility(View.GONE);
                return;
            }
            CharSequence cs = clip.getItemAt(0).coerceToText(this);
            if (cs == null) {
                chipClipboardPaste.setVisibility(View.GONE);
                return;
            }
            String raw = cs.toString().trim();
            String digits = raw.replaceAll("[^0-9]", "");
            boolean looksLikePhone = raw.length() <= 22
                    && digits.length() >= 7 && digits.length() <= 15
                    && raw.matches("[+0-9\\s()\\-]+");
            if (looksLikePhone && !raw.equals(dialBuffer.toString().trim())) {
                clipboardDetectedNumber = raw;
                tvClipboardPaste.setText("Paste " + raw);
                chipClipboardPaste.setVisibility(View.VISIBLE);
            } else {
                chipClipboardPaste.setVisibility(View.GONE);
            }
        } catch (Exception ignored) {
            chipClipboardPaste.setVisibility(View.GONE);
        }
    }

    private void maybeShowPostCallSummary() {
        if (!DialerSettings.isPostCallSheetEnabled(this)) return;
        CallManager.LastEndedCall ended = CallManager.getInstance().consumePendingPostCallSummary();
        if (ended == null) return;
        boolean blocked = blockedRepo.isBlocked(ended.phoneNumber);
        String note = notesRepo.getNote(ended.phoneNumber);
        SuiteSheetsHelper.showPostCallSummarySheet(
                this, ended, note, blocked,
                new SuiteSheetsHelper.CallerActionsCallback() {
                    @Override public void onCall(String number) { initiateCall(number); }
                    @Override public void onEditCard(String name, String number) {
                        openCardEditor(CallingCard.normalizePhoneKey(number), name);
                    }
                    @Override public void onScheduleReminder(String name, String number) {
                        SuiteSheetsHelper.showCreateReminderSheet(MainActivity.this, reminderRepo, name, number, MainActivity.this::refreshSuiteHub);
                    }
                    @Override public void onToggleFavourite(ContactItem contact) {}
                    @Override public void onEditNote(String name, String number) { showCallNoteSheet(name, number); }
                    @Override public void onMoveToPrivate(String name, String number, String n) {}
                    @Override public void onAssignSpeedDial(String name, String number) {}
                    @Override public void onSendQuickReply(String number) { showQuickReplySendSheet(number); }
                    @Override public void onToggleBlock(String number, boolean currentlyBlocked) {
                        if (currentlyBlocked) blockedRepo.unblockNumber(number);
                        else blockedRepo.blockNumber(number);
                        Toast.makeText(MainActivity.this, currentlyBlocked ? "Unblocked" : "Blocked", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onAssignTag(String name, String number) {
                        String[] presets = CallerTagRepository.PRESET_TAGS;
                        ExpressiveSheetHelper.showSimpleChoiceSheet(
                                MainActivity.this, R.drawable.ic_tag, "Tag Caller", name,
                                presets, null, null, -1,
                                which -> {
                                    tagRepo.setTag(number, presets[which]);
                                    applyRecentsFilter();
                                    recentsAdapter.notifyDataSetChanged();
                                    Toast.makeText(MainActivity.this, "Tagged as " + presets[which], Toast.LENGTH_SHORT).show();
                                }
                        );
                    }
                }
        );
    }

    private void updateFakeCallTileAvailability() {
        if (tileFakeCallView == null) return;
        boolean realCallActive = CallManager.getInstance().isRealCallInProgress(this);
        tileFakeCallView.setAlpha(realCallActive ? 0.48f : 1.0f);
    }
}
