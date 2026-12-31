package com.mgxarnab.pulsedial;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.telecom.TelecomManager;
import android.view.KeyEvent;
import android.view.TextureView;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.PlayerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import android.text.InputType;
import com.mgxarnab.pulsedial.ui.ExpressiveSheetHelper;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.CallNotesRepository;
import com.mgxarnab.pulsedial.data.CallerTagRepository;
import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.DialerSettings;
import com.mgxarnab.pulsedial.data.QuickReplyRepository;
import com.mgxarnab.pulsedial.telecom.AudioRouteOption;
import com.mgxarnab.pulsedial.telecom.CallManager;
import com.mgxarnab.pulsedial.telecom.CallRecorderManager;
import com.mgxarnab.pulsedial.ui.AnswerEffectView;
import com.mgxarnab.pulsedial.ui.ExpressiveBackdropView;
import com.mgxarnab.pulsedial.ui.SoftGlassSwipeDockView;
import com.mgxarnab.pulsedial.ui.SpringAnimHelper;
import com.mgxarnab.pulsedial.util.CallGestureSensorManager;
import com.mgxarnab.pulsedial.util.CardPaletteExtractor;
import com.mgxarnab.pulsedial.util.ImageBlurHelper;
import com.mgxarnab.pulsedial.util.NumberClassifier;
import com.mgxarnab.pulsedial.util.LockScreenCallPolicy;
import com.mgxarnab.pulsedial.util.FlashlightAlertManager;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public class InCallActivity extends AppCompatActivity implements CallManager.Listener {

    public static final String EXTRA_ANSWER_ON_LAUNCH = "extra_answer_on_launch";
    private final Runnable finishCleanlyTask = this::finishCallScreenCleanly;

    private static class ControlSlot {
        final View root;
        final MaterialCardView circle;
        final ImageView icon;
        final TextView label;
        Boolean lastActive = null;

        ControlSlot(View root, int iconRes, String title) {
            this.root = root;
            this.circle = root.findViewById(R.id.ctrlCircle);
            this.icon = root.findViewById(R.id.ctrlIcon);
            this.label = root.findViewById(R.id.ctrlLabel);
            this.icon.setImageResource(iconRes);
            this.label.setText(title);
        }
    }

    private CallingCardRepository cardRepo;
    private CallNotesRepository notesRepo;
    private CallerTagRepository tagRepo;
    private QuickReplyRepository quickReplyRepo;

    private View parallaxMediaStage;
    private View parallaxHeaderGroup;
    private Space headerTopSpacer;
    private ExpressiveBackdropView backdropView;
    private ImageView ivCardPhoto;
    private PlayerView playerViewCard;
    private View videoFilterOverlay;
    private ImageView ivBlurredLastFrame;
    private View viewBlurGradientOverlay;
    private View scrimTop;
    private View scrimBottom;
    private AnswerEffectView answerEffectView;

    private MaterialCardView cardSecondaryCall;
    private TextView tvSecondaryStatus;
    private TextView tvSecondaryCaller;
    private ImageView ivSecondaryAcceptIcon;

    private TextView tvCallerTagPill;
    private TextView tvModeVoiceBanner;
    private View dotRecording;
    private TextView tvCallStatus;
    private TextView tvCallerName;
    private TextView tvCallerNumber;
    private TextView tvInCallMetaLine;
    private String lastBoundMetaLine = null;
    private TextView tvCallNotePreview;

    private View inCallDtmfContainer;
    private TextView tvDtmfBuffer;
    private GridLayout inCallDtmfGrid;

    private View incomingCallDock;
    private SoftGlassSwipeDockView softGlassSwipeDock;
    private View singleTapIncomingRow;

    private View activeCallDock;
    private View floatingControlsGrid;
    private ControlSlot ctrlMute;
    private ControlSlot ctrlKeypad;
    private ControlSlot ctrlAudio;
    private ControlSlot ctrlHold;
    private ControlSlot ctrlAddCall;
    private ControlSlot ctrlMerge;
    private ControlSlot ctrlNote;
    private MaterialCardView btnSwapMini;
    private MaterialCardView btnRecordMini;
    private ImageView ivRecordMiniIcon;
    private MaterialCardView btnEndCall;

    private ExoPlayer exoPlayer;
    private PowerManager.WakeLock proximityWakeLock;
    private CallGestureSensorManager gestureSensorManager;
    private ObjectAnimator nameAnimator;
    private Vibrator customRingVibrator;

    private String loadedCardKey = null;
    private CallingCard currentAppliedCard = new CallingCard();
    private CardPaletteExtractor.CardPalette activePalette = CardPaletteExtractor.defaultPalette();
    private int monetGlassSurface = Color.parseColor("#4512131E");
    private int monetGlassBase = Color.parseColor("#181822");
    private boolean keypadOpen = false;
    private boolean cinemaFocusMode = false;
    private long lastCinemaTapMs = 0L;
    private boolean lastWasRinging = false;
    private int lastPrimaryPhase = -1;
    private long lastActiveDurationSec = 0L;
    private boolean wasEverActive = false;
    private boolean finishingGracefully = false;
    private final AtomicLong photoLoadGen = new AtomicLong(0L);
    private boolean videoStoppedForActiveCall = false;
    private boolean isIncomingRingingState = false;
    private long lastMilestoneMinute = 0L;
    private Runnable pendingAutoSpeakerTask = null;
    private String lastBoundTag = null;
    private final AtomicLong blurRequestGen = new AtomicLong(0L);
    private String lastBoundCallerName = null;
    private String lastBoundCallerNumber = null;
    private String lastBoundNote = null;
    private Boolean lastBoundDockRinging = null;
    private Boolean lastBoundMuted = null;
    private Integer lastBoundAudioRoute = null;
    private String lastBoundAudioLabel = null;
    private Boolean lastBoundHeld = null;
    private Boolean lastBoundRecording = null;
    private Boolean lastBoundWasFake = null;
    private final StringBuilder dtmfBuffer = new StringBuilder();
    private CallManager.CallUiSnapshot latestSnapshot;

    private final ActivityResultLauncher<String> recordPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) toggleCallRecordingFlow();
                else Toast.makeText(this, "Microphone permission denied", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this);
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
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

        boolean wake = !LockScreenCallPolicy.isScreenInteractive(this);
        LockScreenCallPolicy.applyWindowFlags(this, true, DialerSettings.isKeepScreenOnCall(this), wake);
        setContentView(R.layout.activity_in_call);
        initMonetInCallColors();

        PulseDialApp app = (PulseDialApp) getApplication();
        cardRepo = app.getCallingCardRepository();
        notesRepo = app.getCallNotesRepository();
        tagRepo = app.getCallerTagRepository();
        quickReplyRepo = app.getQuickReplyRepository();

        bindViews();
        applyInsets();
        setupDtmfGrid();
        setupControls();
        initProximityWakeLock();
        initSensors();
        handleLaunchIntent(getIntent());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (keypadOpen) {
                    setKeypadVisible(false);
                } else if (latestSnapshot != null && latestSnapshot.isPreviewMode) {
                    CallManager.getInstance().declineOrHangUpPrimary();
                } else {
                    moveTaskToBack(true);
                }
            }
        });
    }

    private void bindViews() {
        parallaxMediaStage = findViewById(R.id.parallaxMediaStage);
        parallaxHeaderGroup = findViewById(R.id.parallaxHeaderGroup);
        headerTopSpacer = findViewById(R.id.headerTopSpacer);
        backdropView = findViewById(R.id.backdropView);
        ivCardPhoto = findViewById(R.id.ivCardPhoto);
        playerViewCard = findViewById(R.id.playerViewCard);
        videoFilterOverlay = findViewById(R.id.videoFilterOverlay);
        ivBlurredLastFrame = findViewById(R.id.ivBlurredLastFrame);
        viewBlurGradientOverlay = findViewById(R.id.viewBlurGradientOverlay);
        scrimTop = findViewById(R.id.scrimTop);
        scrimBottom = findViewById(R.id.scrimBottom);
        answerEffectView = findViewById(R.id.answerEffectView);

        cardSecondaryCall = findViewById(R.id.cardSecondaryCall);
        tvSecondaryStatus = findViewById(R.id.tvSecondaryStatus);
        tvSecondaryCaller = findViewById(R.id.tvSecondaryCaller);
        ivSecondaryAcceptIcon = findViewById(R.id.ivSecondaryAcceptIcon);

        tvCallerTagPill = findViewById(R.id.tvCallerTagPill);
        tvModeVoiceBanner = findViewById(R.id.tvModeVoiceBanner);
        dotRecording = findViewById(R.id.dotRecording);
        tvCallStatus = findViewById(R.id.tvCallStatus);
        tvCallerName = findViewById(R.id.tvCallerName);
        tvCallerNumber = findViewById(R.id.tvCallerNumber);
        tvInCallMetaLine = findViewById(R.id.tvInCallMetaLine);
        tvCallNotePreview = findViewById(R.id.tvCallNotePreview);

        inCallDtmfContainer = findViewById(R.id.inCallDtmfContainer);
        tvDtmfBuffer = findViewById(R.id.tvDtmfBuffer);
        inCallDtmfGrid = findViewById(R.id.inCallDtmfGrid);

        incomingCallDock = findViewById(R.id.incomingCallDock);
        softGlassSwipeDock = findViewById(R.id.softGlassSwipeDock);
        singleTapIncomingRow = findViewById(R.id.singleTapIncomingRow);

        activeCallDock = findViewById(R.id.activeCallDock);
        floatingControlsGrid = findViewById(R.id.floatingControlsGrid);
        ctrlKeypad = new ControlSlot(findViewById(R.id.ctrlKeypad), R.drawable.ic_dialpad, getString(R.string.action_keypad));
        ctrlMute = new ControlSlot(findViewById(R.id.ctrlMute), R.drawable.ic_mic, getString(R.string.action_mute));
        ctrlAudio = new ControlSlot(findViewById(R.id.ctrlAudio), R.drawable.ic_speaker, getString(R.string.action_audio));
        ctrlHold = new ControlSlot(findViewById(R.id.ctrlHold), R.drawable.ic_hold, getString(R.string.action_hold));
        ctrlAddCall = new ControlSlot(findViewById(R.id.ctrlAddCall), R.drawable.ic_add_call, getString(R.string.action_add_call));
        ctrlMerge = new ControlSlot(findViewById(R.id.ctrlMerge), R.drawable.ic_merge, getString(R.string.action_merge));
        ctrlNote = new ControlSlot(findViewById(R.id.ctrlNote), R.drawable.ic_note, getString(R.string.action_notes));
        btnSwapMini = findViewById(R.id.btnSwapMini);
        btnRecordMini = findViewById(R.id.btnRecordMini);
        ivRecordMiniIcon = findViewById(R.id.ivRecordMiniIcon);
        btnEndCall = findViewById(R.id.btnEndCall);
    }

    private void applyInsets() {
        View content = findViewById(R.id.inCallContent);
        int basePadH = Math.round(20 * getResources().getDisplayMetrics().density);
        int basePadV = Math.round(18 * getResources().getDisplayMetrics().density);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.inCallRoot), (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            content.setPadding(basePadH, bars.top + basePadV, basePadH, bars.bottom + basePadV);
            return windowInsets;
        });
    }

    private void initSensors() {
        float d = getResources().getDisplayMetrics().density;
        final float maxBgShiftCap = 7f * d;
        final float maxFgShiftPx = 4f * d;

        parallaxMediaStage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l;
            int h = b - t;
            if (w > 0 && h > 0) {
                v.setPivotX(w * 0.5f);
                v.setPivotY(h * 0.5f);
                if (DialerSettings.isParallax3DEnabled(this)) {
                    v.setScaleX(1.14f);
                    v.setScaleY(1.14f);
                } else {
                    v.setScaleX(1.0f);
                    v.setScaleY(1.0f);
                    v.setTranslationX(0f);
                    v.setTranslationY(0f);
                }
            }
        });

        gestureSensorManager = new CallGestureSensorManager(this, new CallGestureSensorManager.Callback() {
            @Override
            public void onProximityChanged(boolean isNear) {
                handleSmartProximityAutoSpeaker(isNear);
            }

            @Override
            public void onFlipFaceDown() {
                silenceRingerNow();
            }

            @Override
            public void onParallaxTilt(float normX, float normY) {
                if (!DialerSettings.isParallax3DEnabled(InCallActivity.this)) return;
                int w = parallaxMediaStage.getWidth();
                int h = parallaxMediaStage.getHeight();
                if (w <= 0 || h <= 0) return;

                float safeX = Math.min(maxBgShiftCap, w * 0.03f);
                float safeY = Math.min(maxBgShiftCap, h * 0.03f);
                parallaxMediaStage.setTranslationX(-normX * safeX);
                parallaxMediaStage.setTranslationY(-normY * safeY);
                parallaxHeaderGroup.setTranslationX(normX * maxFgShiftPx);
                parallaxHeaderGroup.setTranslationY(normY * maxFgShiftPx);
            }
        });
    }

    private void setupDtmfGrid() {
        char[] digits = new char[]{'1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '0', '#'};
        int margin = Math.round(4 * getResources().getDisplayMetrics().density);
        for (char d : digits) {
            MaterialButton btn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonTonalStyle);
            btn.setText(String.valueOf(d));
            btn.setTextSize(20f);
            btn.setTextColor(Color.WHITE);
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#2AFFFFFF")));
            btn.setCornerRadius(Math.round(22 * getResources().getDisplayMetrics().density));
            btn.setInsetTop(0);
            btn.setInsetBottom(0);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = Math.round(46 * getResources().getDisplayMetrics().density);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(margin, margin, margin, margin);
            btn.setLayoutParams(lp);

            btn.setOnClickListener(v -> {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
                SpringAnimHelper.bounce(v);
                dtmfBuffer.append(d);
                tvDtmfBuffer.setText(dtmfBuffer.toString());
                tvDtmfBuffer.setVisibility(View.VISIBLE);
                CallManager.getInstance().playDtmf(d);
            });
            inCallDtmfGrid.addView(btn);
        }
    }

    private void setupControls() {
        softGlassSwipeDock.setOnDecisionListener(new SoftGlassSwipeDockView.OnDecisionListener() {
            @Override
            public void onAnswer() {
                triggerAnswerAnimation();
                CallManager.getInstance().answerPrimary();
            }

            @Override
            public void onDecline() {
                CallManager.getInstance().declineOrHangUpPrimary();
            }
        });

        findViewById(R.id.btnQuickReplySms).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            showIncomingQuickReplyDialog();
        });

        View btnSingleDecline = findViewById(R.id.btnSingleTapDecline);
        View btnSingleAnswer = findViewById(R.id.btnSingleTapAnswer);
        SpringAnimHelper.attachExpressivePress(btnSingleDecline, 31f, 18f);
        SpringAnimHelper.attachExpressivePress(btnSingleAnswer, 31f, 18f);
        btnSingleDecline.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_WARNING);
            CallManager.getInstance().declineOrHangUpPrimary();
        });
        btnSingleAnswer.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_SUCCESS);
            triggerAnswerAnimation();
            CallManager.getInstance().answerPrimary();
        });

        findViewById(R.id.cinemaTapZone).setOnClickListener(v -> {
            if (latestSnapshot == null || latestSnapshot.primary == null
                    || latestSnapshot.primary.phase == CallManager.PHASE_RINGING) {
                return;
            }
            long now = System.currentTimeMillis();
            if (cinemaFocusMode) {
                setCinemaFocusMode(false);
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
                return;
            }
            if (now - lastCinemaTapMs <= 360L) {
                lastCinemaTapMs = 0L;
                setCinemaFocusMode(true);
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_KEY_TICK);
            } else {
                lastCinemaTapMs = now;
            }
        });

        findViewById(R.id.btnSecondaryAcceptSwap).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_SUCCESS);
            SpringAnimHelper.bounce(v);
            CallManager.getInstance().answerSecondaryAndHoldPrimary();
        });
        findViewById(R.id.btnSecondaryDecline).setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_WARNING);
            SpringAnimHelper.bounce(v);
            CallManager.getInstance().declineSecondary();
        });

        bindControlAction(ctrlMute, RichHapticEngine.STYLE_CLICK, () -> CallManager.getInstance().toggleMute());
        bindControlAction(ctrlKeypad, RichHapticEngine.STYLE_CLICK, () -> setKeypadVisible(!keypadOpen));
        bindControlAction(ctrlAudio, RichHapticEngine.STYLE_CLICK, this::handleAudioRouteClick);
        bindControlAction(ctrlHold, RichHapticEngine.STYLE_CLICK, () -> CallManager.getInstance().toggleHold());
        bindControlAction(ctrlAddCall, RichHapticEngine.STYLE_CLICK, () ->
                LockScreenCallPolicy.requestUnlockThen(this, () -> {
                    Intent i = new Intent(this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(i);
                })
        );
        bindControlAction(ctrlMerge, RichHapticEngine.STYLE_SUCCESS, () -> CallManager.getInstance().mergeCalls());
        bindControlAction(ctrlNote, RichHapticEngine.STYLE_CLICK, () ->
                LockScreenCallPolicy.requestUnlockThen(this, this::showInCallNoteDialog)
        );

        SpringAnimHelper.attachExpressivePress(btnSwapMini, 26f, 16f);
        btnSwapMini.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            CallManager.getInstance().swapCalls();
        });

        SpringAnimHelper.attachExpressivePress(btnRecordMini, 26f, 16f);
        btnRecordMini.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            toggleCallRecordingFlow();
        });

        SpringAnimHelper.attachExpressivePress(btnEndCall, 32f, 18f);
        btnEndCall.setOnClickListener(v -> {
            RichHapticEngine.perform(this, RichHapticEngine.STYLE_WARNING);
            CallManager.getInstance().declineOrHangUpPrimary();
        });
    }

    private void bindControlAction(ControlSlot slot, int hapticStyle, Runnable action) {
        View.OnClickListener clicker = v -> {
            if (cinemaFocusMode) setCinemaFocusMode(false);
            RichHapticEngine.perform(this, hapticStyle);
            SpringAnimHelper.bounce(slot.circle);
            action.run();
        };
        slot.root.setOnClickListener(clicker);
        slot.circle.setOnClickListener(clicker);
    }

    private void setCinemaFocusMode(boolean enabled) {
        cinemaFocusMode = enabled;
        if (enabled && keypadOpen) {
            setKeypadVisible(false);
        }
        floatingControlsGrid.animate()
                .alpha(enabled ? 0.14f : 1f)
                .translationY(enabled ? 20f : 0f)
                .setDuration(220L)
                .start();
    }

    private void triggerAnswerAnimation() {
        int animStyle = DialerSettings.getAnswerAnimation(this);
        answerEffectView.play(animStyle, activePalette.accentColor);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchIntent(intent);
    }

    private void handleLaunchIntent(Intent intent) {
        if (intent == null) return;
        if (intent.getBooleanExtra(EXTRA_ANSWER_ON_LAUNCH, false)
                || com.mgxarnab.pulsedial.telecom.CallActionReceiver.ACTION_ANSWER.equals(intent.getAction())) {
            intent.removeExtra(EXTRA_ANSWER_ON_LAUNCH);
            triggerAnswerAnimation();
            CallManager.getInstance().answerPrimary();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        CallManager.getInstance().setInCallUiVisible(true);
        CallManager.getInstance().addListener(this);
        if (exoPlayer != null && isIncomingRingingState && !videoStoppedForActiveCall) exoPlayer.setPlayWhenReady(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallManager.getInstance().setInCallUiVisible(true);
        if (exoPlayer != null && isIncomingRingingState && !videoStoppedForActiveCall) exoPlayer.setPlayWhenReady(true);
        startSensorsForCurrentPhase();
    }

    @Override
    protected void onPause() {
        CallManager.getInstance().setInCallUiVisible(false);
        if (gestureSensorManager != null) gestureSensorManager.stop();
        stopCustomVibration();
        super.onPause();
    }

    @Override
    protected void onStop() {
        CallManager.getInstance().setInCallUiVisible(false);
        CallManager.getInstance().removeListener(this);
        if (exoPlayer != null) exoPlayer.setPlayWhenReady(false);
        if (gestureSensorManager != null) gestureSensorManager.stop();
        stopCustomVibration();
        releaseProximityWakeLock();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        AppExecutors.removeMainCallbacks(finishCleanlyTask);
        cancelPendingAutoSpeaker();
        CallManager.getInstance().setInCallUiVisible(false);
        if (isFinishing() && latestSnapshot != null && latestSnapshot.isPreviewMode) {
            CallManager.getInstance().declineOrHangUpPrimary();
        }
        stopNameAnimation();
        stopCustomVibration();
        releasePlayer();
        releaseProximityWakeLock();
        super.onDestroy();
    }

    @Override
    public void onCallSnapshotChanged(CallManager.CallUiSnapshot snapshot) {
        latestSnapshot = snapshot;
        if (snapshot == null || snapshot.primary == null) {
            stopCustomVibration();
            if (!finishingGracefully) {
                finishingGracefully = true;
                if (wasEverActive) {
                    if (DialerSettings.isVibrateOnConnectEnabled(this)) {
                        RichHapticEngine.perform(this, RichHapticEngine.STYLE_WARNING);
                    }
                    tvCallStatus.setText("ENDED · " + formatDuration(lastActiveDurationSec));
                    incomingCallDock.setVisibility(View.GONE);
                    activeCallDock.setVisibility(View.GONE);
                    if (tvInCallMetaLine != null) tvInCallMetaLine.setVisibility(View.GONE);
                    AppExecutors.mainDelayed(finishCleanlyTask, 1500L);
                } else {
                    finishCallScreenCleanly();
                }
            }
            return;
        }
        AppExecutors.removeMainCallbacks(finishCleanlyTask);
        finishingGracefully = false;

        if (lastBoundWasFake != null && lastBoundWasFake != snapshot.isFakeCall) {
            softGlassSwipeDock.reset();
            lastBoundDockRinging = null;
            lastBoundCallerName = null;
            lastBoundCallerNumber = null;
            lastBoundNote = null;
            lastBoundTag = null;
            lastBoundMetaLine = null;
            lastBoundMuted = null;
            lastBoundAudioRoute = null;
            lastBoundHeld = null;
            lastBoundRecording = null;
            loadedCardKey = null;
            resetBlurredLastFrameLayer();
        }
        lastBoundWasFake = snapshot.isFakeCall;

        CallManager.CallInfo primary = snapshot.primary;
        if (!primary.callerName.equals(lastBoundCallerName)) {
            lastBoundCallerName = primary.callerName;
            tvCallerName.setText(primary.callerName);
        }

        String numText = (primary.phoneNumber == null || primary.phoneNumber.trim().isEmpty())
                ? "Private number"
                : primary.phoneNumber;
        if (snapshot.isPreviewMode) numText = numText + " · Preview";
        if (!numText.equals(lastBoundCallerNumber)) {
            lastBoundCallerNumber = numText;
            tvCallerNumber.setText(numText);
        }

        if (snapshot.modeVoiceBanner != null && !snapshot.modeVoiceBanner.isEmpty()) {
            tvModeVoiceBanner.setText(snapshot.modeVoiceBanner);
            tvModeVoiceBanner.setVisibility(View.VISIBLE);
        } else {
            tvModeVoiceBanner.setVisibility(View.GONE);
        }

        switch (primary.phase) {
            case CallManager.PHASE_RINGING: tvCallStatus.setText("INCOMING CALL"); break;
            case CallManager.PHASE_DIALING: tvCallStatus.setText("CALLING..."); break;
            case CallManager.PHASE_HOLDING:
                wasEverActive = true;
                lastActiveDurationSec = Math.max(lastActiveDurationSec, primary.durationSeconds);
                tvCallStatus.setText("ON HOLD · " + formatDuration(primary.durationSeconds));
                break;
            case CallManager.PHASE_DISCONNECTING: tvCallStatus.setText("ENDING..."); break;
            case CallManager.PHASE_DISCONNECTED:
                tvCallStatus.setText(wasEverActive ? ("ENDED · " + formatDuration(lastActiveDurationSec)) : "CALL ENDED");
                break;
            case CallManager.PHASE_ACTIVE:
            default:
                wasEverActive = true;
                lastActiveDurationSec = primary.durationSeconds;
                tvCallStatus.setText(formatDuration(primary.durationSeconds));
                break;
        }
        updateLiveStatusChips(snapshot);

        String note = notesRepo.getNote(primary.phoneNumber);
        if (!note.equals(lastBoundNote)) {
            lastBoundNote = note;
            if (!note.isEmpty()) {
                tvCallNotePreview.setText(note);
                tvCallNotePreview.setVisibility(View.VISIBLE);
            } else {
                tvCallNotePreview.setVisibility(View.GONE);
            }
        }

        String customTag = tagRepo.getTag(primary.phoneNumber);
        String autoTag = NumberClassifier.classify(primary.phoneNumber);
        String effectiveTag = !customTag.isEmpty() ? customTag : autoTag;
        if (!effectiveTag.equals(lastBoundTag)) {
            lastBoundTag = effectiveTag;
            if (!effectiveTag.isEmpty()) {
                tvCallerTagPill.setText(effectiveTag);
                tvCallerTagPill.setTextColor(
                        "Telemarketer".equals(effectiveTag) || "Spam".equalsIgnoreCase(effectiveTag)
                                ? ContextCompat.getColor(this, R.color.pulse_decline_red)
                                : Color.WHITE
                );
                tvCallerTagPill.setVisibility(View.VISIBLE);
            } else {
                tvCallerTagPill.setVisibility(View.GONE);
            }
        }

        if (primary.phase == CallManager.PHASE_ACTIVE && primary.durationSeconds > 0
                && primary.durationSeconds % 300L == 0L && DialerSettings.isCallMilestoneBuzzEnabled(this)) {
            long minMark = primary.durationSeconds / 60L;
            if (minMark != lastMilestoneMinute) {
                lastMilestoneMinute = minMark;
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
            }
        } else if (primary.phase != CallManager.PHASE_ACTIVE) {
            lastMilestoneMinute = 0L;
        }

        isIncomingRingingState = (primary.phase == CallManager.PHASE_RINGING);

        CallingCard resolved = (snapshot.isPreviewMode || snapshot.isFakeCall) && snapshot.previewCard != null
                ? snapshot.previewCard
                : cardRepo.resolveCardForNumber(primary.phoneNumber);
        String keyId = resolved.phoneKey + "|" + resolved.mediaType + "|" + resolved.localPath
                + "|" + resolved.trimStartMs + "|" + resolved.trimEndMs
                + "|" + resolved.layoutStyle + "|" + resolved.fontStyle + "|" + resolved.filterStyle
                + "|" + resolved.nameAnimStyle + "|" + resolved.contactTheme
                + "|" + resolved.vibrationPattern + "|" + Math.round(resolved.scrimIntensity * 100f);
        if (!keyId.equals(loadedCardKey)) {
            loadedCardKey = keyId;
            applyCallingCard(resolved);
        }

        if (!isIncomingRingingState
                && currentAppliedCard.mediaType == CallingCard.MEDIA_VIDEO
                && currentAppliedCard.hasValidMediaFile()
                && !videoStoppedForActiveCall) {
            boolean wasJustRinging = (lastPrimaryPhase == CallManager.PHASE_RINGING);
            stopVideoAndShowBlurredLastFrame(currentAppliedCard, wasJustRinging);
        } else if (isIncomingRingingState && videoStoppedForActiveCall) {
            resetBlurredLastFrameLayer();
            if (currentAppliedCard.mediaType == CallingCard.MEDIA_VIDEO && currentAppliedCard.hasValidMediaFile()) {
                startMutedLoopingVideo(currentAppliedCard);
            }
        }

        if (primary.phase == CallManager.PHASE_ACTIVE && lastPrimaryPhase != CallManager.PHASE_ACTIVE) {
            stopCustomVibration();
            if (DialerSettings.isVibrateOnConnectEnabled(this)) {
                RichHapticEngine.perform(this, RichHapticEngine.STYLE_SUCCESS);
            }
        }
        lastPrimaryPhase = primary.phase;

        boolean isRinging = primary.phase == CallManager.PHASE_RINGING;
        if (isRinging && !lastWasRinging) {
            softGlassSwipeDock.reset();
            cinemaFocusMode = false;
            floatingControlsGrid.setAlpha(1f);
            floatingControlsGrid.setTranslationY(0f);
            startCustomVibrationIfConfigured(currentAppliedCard.vibrationPattern);
        } else if (!isRinging && lastWasRinging) {
            stopCustomVibration();
        }
        if (isRinging != lastWasRinging) {
            lastWasRinging = isRinging;
            startSensorsForCurrentPhase();
        }

        transitionCallDocks(isRinging);

        boolean useSingleTap = DialerSettings.getIncomingGestureMode(this) == DialerSettings.GESTURE_SINGLE_TAP;
        softGlassSwipeDock.setVisibility(useSingleTap ? View.GONE : View.VISIBLE);
        singleTapIncomingRow.setVisibility(useSingleTap ? View.VISIBLE : View.GONE);

        if (isRinging && keypadOpen) {
            setKeypadVisible(false);
        }

        if (snapshot.secondary != null) {
            cardSecondaryCall.setVisibility(View.VISIBLE);
            boolean secRinging = snapshot.secondary.phase == CallManager.PHASE_RINGING;
            tvSecondaryStatus.setText(secRinging ? "CALL WAITING" : "ON HOLD");
            tvSecondaryCaller.setText(snapshot.secondary.callerName);
            ivSecondaryAcceptIcon.setImageResource(secRinging ? R.drawable.ic_call : R.drawable.ic_swap);
        } else {
            cardSecondaryCall.setVisibility(View.GONE);
        }

        if (lastBoundMuted == null || lastBoundMuted != snapshot.isMuted) {
            lastBoundMuted = snapshot.isMuted;
            updateControlVisual(ctrlMute, snapshot.isMuted, false);
            ctrlMute.icon.setImageResource(snapshot.isMuted ? R.drawable.ic_mic_off : R.drawable.ic_mic);
            ctrlMute.label.setText(snapshot.isMuted ? "Muted" : "Mute");
        }

        boolean audioChanged = lastBoundAudioRoute == null
                || lastBoundAudioRoute != snapshot.activeAudioRoute
                || !snapshot.activeAudioLabel.equals(lastBoundAudioLabel);
        if (audioChanged) {
            lastBoundAudioRoute = snapshot.activeAudioRoute;
            lastBoundAudioLabel = snapshot.activeAudioLabel;
            boolean audioActive = snapshot.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER
                    || snapshot.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH;
            updateControlVisual(ctrlAudio, audioActive, false);
            ctrlAudio.icon.setImageResource(snapshot.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH
                    ? R.drawable.ic_bluetooth : R.drawable.ic_speaker);
            ctrlAudio.label.setText(snapshot.activeAudioLabel);
        }

        boolean held = primary.phase == CallManager.PHASE_HOLDING;
        if (lastBoundHeld == null || lastBoundHeld != held) {
            lastBoundHeld = held;
            updateControlVisual(ctrlHold, held, false);
            ctrlHold.icon.setImageResource(held ? R.drawable.ic_play : R.drawable.ic_hold);
            ctrlHold.label.setText(held ? "Resume" : "Hold");
        }
        boolean holdReady = primary.phase == CallManager.PHASE_ACTIVE
                || primary.phase == CallManager.PHASE_HOLDING
                || snapshot.isPreviewMode || snapshot.isFakeCall;
        ctrlHold.circle.setEnabled(holdReady);
        ctrlHold.root.setEnabled(holdReady);
        ctrlHold.root.setAlpha(holdReady ? 1.0f : 0.45f);

        btnSwapMini.setVisibility(primary.canSwap ? View.VISIBLE : View.GONE);
        if (primary.canMerge) {
            ctrlMerge.root.setVisibility(View.VISIBLE);
            ctrlAddCall.root.setVisibility(View.GONE);
        } else {
            ctrlMerge.root.setVisibility(View.GONE);
            ctrlAddCall.root.setVisibility(View.VISIBLE);
        }

        if (lastBoundRecording == null || lastBoundRecording != snapshot.isRecording) {
            lastBoundRecording = snapshot.isRecording;
            dotRecording.setVisibility(snapshot.isRecording ? View.VISIBLE : View.GONE);
            btnRecordMini.setCardBackgroundColor(snapshot.isRecording
                    ? Color.parseColor("#D8FF3B5C")
                    : monetGlassSurface);
            ivRecordMiniIcon.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        }

        updateProximityLock(snapshot);
    }

    private void finishCallScreenCleanly() {
        loadedCardKey = null;
        lastWasRinging = false;
        lastPrimaryPhase = -1;
        wasEverActive = false;
        lastActiveDurationSec = 0L;
        stopNameAnimation();
        stopCustomVibration();
        releasePlayer();
        releaseProximityWakeLock();
        LockScreenCallPolicy.applyWindowFlags(this, false, false, false);
        if (!isFinishing() && !isDestroyed()) {
            try {
                finishAndRemoveTask();
            } catch (Exception e) {
                finish();
            }
        }
    }

    private void startSensorsForCurrentPhase() {
        if (gestureSensorManager == null) return;
        boolean flip = lastWasRinging && DialerSettings.isFlipToSilenceEnabled(this);
        boolean parallax = DialerSettings.isParallax3DEnabled(this);
        boolean autoSpeaker = !lastWasRinging && DialerSettings.isAutoSpeakerEarAwayEnabled(this);
        gestureSensorManager.start(autoSpeaker, flip, parallax);
    }

    private void updateControlVisual(ControlSlot slot, boolean active, boolean forcePaletteRefresh) {
        if (!forcePaletteRefresh && slot.lastActive != null && slot.lastActive == active) return;
        boolean firstBind = (slot.lastActive == null);
        slot.lastActive = active;

        float d = getResources().getDisplayMetrics().density;
        float targetRadiusPx = (active ? 20f : 30f) * d;
        if (firstBind || forcePaletteRefresh) {
            slot.circle.setRadius(targetRadiusPx);
        } else {
            SpringAnimHelper.morphCardCornerSpring(slot.circle, targetRadiusPx, 520f, 0.65f);
        }

        int bg = active ? activePalette.accentColor : monetGlassSurface;
        int fg = active ? activePalette.onAccentColor : Color.WHITE;
        slot.circle.setCardBackgroundColor(bg);
        slot.circle.setStrokeColor(active ? Color.TRANSPARENT : Color.parseColor("#33FFFFFF"));
        slot.icon.setImageTintList(ColorStateList.valueOf(fg));
    }

    private void applyExtractedPalette(CardPaletteExtractor.CardPalette palette) {
        this.activePalette = palette != null ? palette : buildMonetDefaultPalette();
        softGlassSwipeDock.setAccentPalette(activePalette.accentColor, activePalette.onAccentColor, monetGlassBase);
        if (latestSnapshot != null) {
            updateControlVisual(ctrlMute, latestSnapshot.isMuted, true);
            updateControlVisual(ctrlKeypad, keypadOpen, true);
            boolean audioActive = latestSnapshot.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER
                    || latestSnapshot.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH;
            updateControlVisual(ctrlAudio, audioActive, true);
            boolean held = latestSnapshot.primary != null && latestSnapshot.primary.phase == CallManager.PHASE_HOLDING;
            updateControlVisual(ctrlHold, held, true);
        }
    }

    private void applyCallingCard(CallingCard card) {
        currentAppliedCard = card != null ? card : new CallingCard();
        releasePlayer();

        LinearLayout.LayoutParams topLp = (LinearLayout.LayoutParams) headerTopSpacer.getLayoutParams();
        if (currentAppliedCard.layoutStyle == CallingCard.LAYOUT_CENTER) {
            topLp.weight = 0.65f;
        } else if (currentAppliedCard.layoutStyle == CallingCard.LAYOUT_BOTTOM) {
            topLp.weight = 1.25f;
        } else {
            topLp.weight = 0f;
        }
        headerTopSpacer.setLayoutParams(topLp);

        if (currentAppliedCard.fontStyle == CallingCard.FONT_EDITORIAL) {
            tvCallerName.setTypeface(Typeface.SERIF, Typeface.BOLD);
        } else if (currentAppliedCard.fontStyle == CallingCard.FONT_MONO) {
            tvCallerName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        } else if (currentAppliedCard.fontStyle == CallingCard.FONT_CONDENSED) {
            tvCallerName.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        } else {
            tvCallerName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }

        applyNameAnimation(currentAppliedCard.nameAnimStyle);

        applyCardFilter(currentAppliedCard.filterStyle);

        float scrimAlpha = Math.max(0.18f, Math.min(0.95f, currentAppliedCard.scrimIntensity + 0.08f));
        scrimTop.setAlpha(scrimAlpha);
        scrimBottom.setAlpha(Math.min(1.0f, scrimAlpha + 0.14f));

        int forcedAccent = CallingCard.getThemeAccentColor(currentAppliedCard.contactTheme);
        if (forcedAccent != 0) {
            double lum = (0.299 * Color.red(forcedAccent) + 0.587 * Color.green(forcedAccent) + 0.114 * Color.blue(forcedAccent)) / 255.0;
            int onAcc = lum > 0.55 ? Color.parseColor("#0B0B12") : Color.WHITE;
            applyExtractedPalette(new CardPaletteExtractor.CardPalette(forcedAccent, onAcc, Color.BLACK));
        } else {
            String paletteSource = null;
            if (currentAppliedCard.mediaType == CallingCard.MEDIA_PHOTO && currentAppliedCard.hasValidMediaFile()) {
                paletteSource = currentAppliedCard.localPath;
            } else if (currentAppliedCard.mediaType == CallingCard.MEDIA_VIDEO && currentAppliedCard.hasValidFallbackPhoto()) {
                paletteSource = currentAppliedCard.fallbackPhotoPath;
            }
            if (DialerSettings.isChromaticCardTintEnabled(this) && paletteSource != null) {
                final String p = paletteSource;
                AppExecutors.io(() -> {
                    CardPaletteExtractor.CardPalette pal = CardPaletteExtractor.extractFromPath(p);
                    AppExecutors.main(() -> { if (!isFinishing() && !isDestroyed()) applyExtractedPalette(pal); });
                });
            } else {
                applyExtractedPalette(buildMonetDefaultPalette());
            }
        }

        resetBlurredLastFrameLayer();
        if (currentAppliedCard.mediaType == CallingCard.MEDIA_VIDEO && currentAppliedCard.hasValidMediaFile()) {
            if (!isIncomingRingingState) {

                stopVideoAndShowBlurredLastFrame(currentAppliedCard, false);
            } else {
                showPhotoOrBackdropFallback(currentAppliedCard.fallbackPhotoPath);
                startMutedLoopingVideo(currentAppliedCard);
            }
        } else if (currentAppliedCard.mediaType == CallingCard.MEDIA_PHOTO && currentAppliedCard.hasValidMediaFile()) {
            playerViewCard.setAlpha(0f);
            showPhotoOrBackdropFallback(currentAppliedCard.localPath);
        } else {
            playerViewCard.setAlpha(0f);
            ivCardPhoto.setVisibility(View.GONE);
            backdropView.setVisibility(View.VISIBLE);
        }
    }

    private void applyCardFilter(int filter) {
        ColorMatrix cm = new ColorMatrix();
        int washColor = Color.TRANSPARENT;
        switch (filter) {
            case CallingCard.FILTER_NOIR:
                cm.setSaturation(0f);
                washColor = Color.parseColor("#24000000");
                break;
            case CallingCard.FILTER_WARM:
                cm.setScale(1.12f, 1.02f, 0.88f, 1f);
                washColor = Color.parseColor("#22FF8A3D");
                break;
            case CallingCard.FILTER_COOL:
                cm.setScale(0.90f, 1.02f, 1.16f, 1f);
                washColor = Color.parseColor("#2238BDF8");
                break;
            case CallingCard.FILTER_VIVID:
                cm.setSaturation(1.42f);
                washColor = Color.TRANSPARENT;
                break;
            case CallingCard.FILTER_DIM:
                cm.setScale(0.70f, 0.70f, 0.74f, 1f);
                washColor = Color.parseColor("#44080810");
                break;
            case CallingCard.FILTER_NATURAL:
            default:
                ivCardPhoto.clearColorFilter();
                videoFilterOverlay.setBackgroundColor(Color.TRANSPARENT);
                return;
        }
        ivCardPhoto.setColorFilter(new ColorMatrixColorFilter(cm));
        videoFilterOverlay.setBackgroundColor(washColor);
    }

    private void applyNameAnimation(int style) {
        stopNameAnimation();
        tvCallerName.setAlpha(1f);
        tvCallerName.setScaleX(1f);
        tvCallerName.setScaleY(1f);
        tvCallerName.setTranslationY(0f);

        if (style == CallingCard.ANIM_BREATHING_GLOW) {
            nameAnimator = ObjectAnimator.ofFloat(tvCallerName, View.ALPHA, 1f, 0.68f);
            nameAnimator.setDuration(1500L);
        } else if (style == CallingCard.ANIM_KINETIC_FLOAT) {
            float shift = 5f * getResources().getDisplayMetrics().density;
            nameAnimator = ObjectAnimator.ofFloat(tvCallerName, View.TRANSLATION_Y, -shift, shift);
            nameAnimator.setDuration(1900L);
        } else if (style == CallingCard.ANIM_SHIMMER_PULSE) {
            nameAnimator = ObjectAnimator.ofFloat(tvCallerName, View.SCALE_X, 0.97f, 1.03f);
            nameAnimator.setDuration(1400L);
        } else {
            return;
        }
        nameAnimator.setRepeatMode(ValueAnimator.REVERSE);
        nameAnimator.setRepeatCount(ValueAnimator.INFINITE);
        nameAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        nameAnimator.start();
    }

    private void stopNameAnimation() {
        if (nameAnimator != null) {
            nameAnimator.cancel();
            nameAnimator = null;
        }
    }

    private void startCustomVibrationIfConfigured(int vibePattern) {
        stopCustomVibration();
        long[] timings = CallingCard.getVibrationTimings(vibePattern);
        if (timings == null) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) customRingVibrator = vm.getDefaultVibrator();
            } else {
                @SuppressWarnings("deprecation")
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                customRingVibrator = v;
            }
            if (customRingVibrator != null && customRingVibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    customRingVibrator.vibrate(VibrationEffect.createWaveform(timings, 0));
                } else {
                    @SuppressWarnings("deprecation")
                    int repeat = 0;
                    customRingVibrator.vibrate(timings, repeat);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void stopCustomVibration() {
        if (customRingVibrator != null) {
            try {
                customRingVibrator.cancel();
            } catch (Exception ignored) {
            }
        }
    }

    private void startMutedLoopingVideo(CallingCard card) {
        try {
            playerViewCard.setVisibility(View.VISIBLE);
            playerViewCard.setAlpha(0f);

            // Disable ExoPlayer audio track so Media3 never claims audio focus or interrupts Telecom ringtone.
            DefaultTrackSelector trackSelector = new DefaultTrackSelector(this);
            trackSelector.setParameters(
                    trackSelector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            );
            exoPlayer = new ExoPlayer.Builder(this)
                    .setTrackSelector(trackSelector)
                    .build();
            AudioAttributes noFocusAttrs = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();
            exoPlayer.setAudioAttributes(noFocusAttrs, false);

            MediaItem.Builder itemBuilder = new MediaItem.Builder()
                    .setUri(Uri.fromFile(new File(card.localPath)));

            if (card.trimEndMs > card.trimStartMs + 300L) {
                itemBuilder.setClippingConfiguration(
                        new MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(Math.max(0L, card.trimStartMs))
                                .setEndPositionMs(card.trimEndMs)
                                .build()
                );
            }

            exoPlayer.setMediaItem(itemBuilder.build());
            exoPlayer.setRepeatMode(Player.REPEAT_MODE_ONE);
            exoPlayer.setVolume(0f);
            exoPlayer.addListener(new Player.Listener() {
                @Override
                public void onRenderedFirstFrame() {
                    if (videoStoppedForActiveCall || !isIncomingRingingState) return;
                    playerViewCard.animate()
                            .alpha(1f)
                            .setDuration(220L)
                            .withEndAction(() -> {
                                if (!videoStoppedForActiveCall) {
                                    ivCardPhoto.setVisibility(View.GONE);
                                    backdropView.setVisibility(View.GONE);
                                }
                            })
                            .start();
                }

                @Override
                public void onPlayerError(PlaybackException error) {
                    playerViewCard.setAlpha(0f);
                    showPhotoOrBackdropFallback(card.fallbackPhotoPath);
                }
            });
            playerViewCard.setPlayer(exoPlayer);
            exoPlayer.prepare();
            exoPlayer.setPlayWhenReady(true);
        } catch (Exception e) {
            playerViewCard.setAlpha(0f);
            showPhotoOrBackdropFallback(card.fallbackPhotoPath);
        }
    }

    private void showPhotoOrBackdropFallback(String photoPath) {
        final long gen = photoLoadGen.incrementAndGet();
        if (photoPath == null || photoPath.isEmpty() || !new File(photoPath).exists()) {
            ivCardPhoto.setVisibility(View.GONE);
            backdropView.setVisibility(View.VISIBLE);
            return;
        }
        AppExecutors.io(() -> {
            Bitmap bm = decodeScreenPhoto(photoPath);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed() || photoLoadGen.get() != gen) {
                    if (bm != null && !bm.isRecycled()) bm.recycle();
                    return;
                }
                if (bm != null) {
                    ivCardPhoto.setImageBitmap(bm);
                    ivCardPhoto.setVisibility(View.VISIBLE);
                    backdropView.setVisibility(View.GONE);
                } else {
                    ivCardPhoto.setVisibility(View.GONE);
                    backdropView.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private void updateLiveStatusChips(CallManager.CallUiSnapshot snapshot) {
        if (tvInCallMetaLine == null || snapshot == null || snapshot.primary == null) return;
        int phase = snapshot.primary.phase;
        boolean showHd = snapshot.primary.isHdAudio && (phase == CallManager.PHASE_ACTIVE || phase == CallManager.PHASE_HOLDING);
        boolean showRec = snapshot.isRecording;
        boolean showHold = phase == CallManager.PHASE_HOLDING;
        boolean showRoute = (phase == CallManager.PHASE_ACTIVE || phase == CallManager.PHASE_DIALING || phase == CallManager.PHASE_HOLDING)
                && (snapshot.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER
                || snapshot.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH
                || snapshot.activeAudioRoute == AudioRouteOption.ROUTE_WIRED_HEADSET);

        StringBuilder sb = new StringBuilder();
        if (showHd) sb.append("HD");
        if (showRec) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("Recording");
        }
        if (showHold) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("On hold");
        }
        if (showRoute) {
            if (sb.length() > 0) sb.append(" · ");
            if (snapshot.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH) {
                sb.append(snapshot.activeAudioLabel);
            } else if (snapshot.activeAudioRoute == AudioRouteOption.ROUTE_WIRED_HEADSET) {
                sb.append("Headset");
            } else {
                sb.append("Speaker");
            }
        }

        String text = sb.toString();
        if (!text.equals(lastBoundMetaLine)) {
            lastBoundMetaLine = text;
            if (!text.isEmpty()) {
                tvInCallMetaLine.setText(text);
                tvInCallMetaLine.setVisibility(View.VISIBLE);
            } else {
                tvInCallMetaLine.setVisibility(View.GONE);
            }
        }
    }

    private Bitmap decodeScreenPhoto(String path) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            int sample = 1;
            while (maxDim / sample > 1440) sample *= 2;
            BitmapFactory.Options load = new BitmapFactory.Options();
            load.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, load);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void releasePlayer() {
        if (exoPlayer != null) {
            try {
                playerViewCard.setPlayer(null);
                playerViewCard.setAlpha(0f);
                exoPlayer.release();
            } catch (Exception ignored) {
            }
            exoPlayer = null;
        }
    }

    private void handleAudioRouteClick() {
        if (latestSnapshot == null) return;
        List<AudioRouteOption> opts = latestSnapshot.audioOptions;
        if (opts == null || opts.size() <= 2) {
            CallManager.getInstance().toggleSpeakerQuick();
            return;
        }
        String[] labels = new String[opts.size()];
        int checked = 0;
        for (int i = 0; i < opts.size(); i++) {
            labels[i] = opts.get(i).label;
            if (opts.get(i).active) checked = i;
        }
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this, R.drawable.ic_speaker, "Audio Output", "Switch active call audio device",
                labels, null, null, checked,
                which -> CallManager.getInstance().selectAudioRoute(opts.get(which))
        );
    }

    private void showIncomingQuickReplyDialog() {
        if (latestSnapshot == null || latestSnapshot.primary == null) return;
        String number = latestSnapshot.primary.phoneNumber;
        if (number == null || number.trim().isEmpty()) {
            Toast.makeText(this, "Cannot reply to a private number", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> templates = quickReplyRepo.getTemplates();
        String[] items = templates.toArray(new String[0]);
        ExpressiveSheetHelper.showSimpleChoiceSheet(
                this, R.drawable.ic_sms, "Decline & Reply", number,
                items, null, null, -1,
                which -> {
                    DevicePhoneRepository.sendQuickReplySms(this, number, items[which]);
                    CallManager.getInstance().declineOrHangUpPrimary();
                }
        );
    }

    private void showInCallNoteDialog() {
        if (latestSnapshot == null || latestSnapshot.primary == null) return;
        String num = latestSnapshot.primary.phoneNumber;
        if (num == null || num.trim().isEmpty()) {
            Toast.makeText(this, "Unavailable for private number", Toast.LENGTH_SHORT).show();
            return;
        }
        ExpressiveSheetHelper.showTextInputSheet(
                this, R.drawable.ic_note, "Call Note", latestSnapshot.primary.callerName,
                "Write a quick note", notesRepo.getNote(num),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, "Save Note",
                text -> {
                    notesRepo.saveNote(num, text);
                    onCallSnapshotChanged(latestSnapshot);
                }
        );
    }

    private void toggleCallRecordingFlow() {
        if (latestSnapshot != null && latestSnapshot.isRecording) {
            CallRecorderManager.RecordResult res = CallManager.getInstance().toggleRecording(this);
            Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!CallRecorderManager.hasUserAcknowledgedLaw(this)) {
            ExpressiveSheetHelper.SheetFrame frame = ExpressiveSheetHelper.create(
                    this, R.drawable.ic_record, "Call Recording",
                    "Only record calls where Android and local consent laws allow it."
            );
            ExpressiveSheetHelper.addPillButton(frame.body, "Continue & Record", R.drawable.ic_record, true, 8, () -> {
                CallRecorderManager.setUserAcknowledgedLaw(this, true);
                frame.dialog.dismiss();
                toggleCallRecordingFlow();
            });
            frame.show();
            return;
        }
        if (!DevicePhoneRepository.hasPermission(this, Manifest.permission.RECORD_AUDIO)) {
            recordPermLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        CallRecorderManager.RecordResult res = CallManager.getInstance().toggleRecording(this);
        Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
    }

    @SuppressLint("MissingPermission")
    private void silenceRingerNow() {
        stopCustomVibration();
        FlashlightAlertManager.stop(this);
        CallManager.getInstance().stopFakeRingtone();
        try {
            TelecomManager tm = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
            if (tm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                tm.silenceRinger();
            }
        } catch (Exception ignored) {
        }
        RichHapticEngine.perform(this, RichHapticEngine.STYLE_CLICK);
    }

    @SuppressLint("RestrictedApi")
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null && event.getAction() == KeyEvent.ACTION_DOWN) {
            boolean isVolKey = event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN
                    || event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP;
            if (isVolKey && latestSnapshot != null && latestSnapshot.primary != null) {
                if (latestSnapshot.primary.phase == CallManager.PHASE_RINGING) {
                    silenceRingerNow();
                    return true;
                }
                if (latestSnapshot.primary.phase == CallManager.PHASE_ACTIVE) {
                    AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                    if (am != null) {
                        int dir = event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP
                                ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
                        am.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, dir, AudioManager.FLAG_SHOW_UI);
                        return true;
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void initProximityWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            proximityWakeLock = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "PulseDial:Proximity");
        }
    }

    @SuppressLint("WakelockTimeout")
    private void updateProximityLock(CallManager.CallUiSnapshot snapshot) {
        if (proximityWakeLock == null) return;
        boolean shouldLock = !snapshot.isPreviewMode
                && snapshot.primary != null
                && (snapshot.primary.phase == CallManager.PHASE_ACTIVE || snapshot.primary.phase == CallManager.PHASE_DIALING)
                && snapshot.activeAudioRoute == AudioRouteOption.ROUTE_EARPIECE;
        try {
            if (shouldLock && !proximityWakeLock.isHeld()) proximityWakeLock.acquire();
            else if (!shouldLock && proximityWakeLock.isHeld()) proximityWakeLock.release();
        } catch (Exception ignored) {
        }
    }

    private void releaseProximityWakeLock() {
        if (proximityWakeLock != null && proximityWakeLock.isHeld()) {
            try {
                proximityWakeLock.release();
            } catch (Exception ignored) {
            }
        }
    }

    private static String formatDuration(long sec) {
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%02d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    private void initMonetInCallColors() {
        monetGlassBase = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.parseColor("#181822"));
        monetGlassSurface = ColorUtils.setAlphaComponent(monetGlassBase, 128);
        activePalette = buildMonetDefaultPalette();
    }

    private CardPaletteExtractor.CardPalette buildMonetDefaultPalette() {
        int primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#D0BCFF"));
        int onPrimary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary, Color.parseColor("#24005A"));
        return new CardPaletteExtractor.CardPalette(primary, onPrimary, monetGlassBase);
    }

    private void resetBlurredLastFrameLayer() {
        blurRequestGen.incrementAndGet();
        videoStoppedForActiveCall = false;
        if (ivBlurredLastFrame != null) {
            ivBlurredLastFrame.animate().cancel();
            ivBlurredLastFrame.setAlpha(0f);
            ivBlurredLastFrame.setVisibility(View.GONE);
            ivBlurredLastFrame.setImageDrawable(null);
        }
        if (viewBlurGradientOverlay != null) {
            viewBlurGradientOverlay.animate().cancel();
            viewBlurGradientOverlay.setAlpha(0f);
            viewBlurGradientOverlay.setVisibility(View.GONE);
        }
    }

    private void stopVideoAndShowBlurredLastFrame(CallingCard card, boolean animate) {
        videoStoppedForActiveCall = true;
        final long myGen = blurRequestGen.incrementAndGet();

        Bitmap capturedFrame = null;
        if (playerViewCard != null && playerViewCard.getAlpha() > 0.1f) {
            View surface = playerViewCard.getVideoSurfaceView();
            if (surface instanceof TextureView) {
                TextureView tv = (TextureView) surface;
                if (tv.isAvailable() && tv.getWidth() > 0 && tv.getHeight() > 0) {
                    int targetW = Math.min(200, tv.getWidth());
                    int targetH = Math.max(8, Math.round(targetW * ((float) tv.getHeight() / (float) tv.getWidth())));
                    try {
                        capturedFrame = tv.getBitmap(targetW, targetH);
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        if (exoPlayer != null) {
            try {
                exoPlayer.setPlayWhenReady(false);
            } catch (Exception ignored) {
            }
        }

        final Bitmap initialCapture = capturedFrame;
        final String fallbackPath = card != null ? card.fallbackPhotoPath : "";
        final String videoPath = card != null ? card.localPath : "";
        final long trimStart = card != null ? Math.max(0L, card.trimStartMs) : 0L;

        AppExecutors.io(() -> {
            Bitmap source = initialCapture;
            if (source == null && fallbackPath != null && !fallbackPath.isEmpty() && new File(fallbackPath).exists()) {
                source = decodeSmallBitmap(fallbackPath, 220);
            }
            if (source == null && videoPath != null && !videoPath.isEmpty() && new File(videoPath).exists()) {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever();
                try {
                    mmr.setDataSource(videoPath);
                    source = mmr.getFrameAtTime(trimStart * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                } catch (Exception ignored) {
                } finally {
                    try { mmr.release(); } catch (Exception ignored) {}
                }
            }

            if (source == null) {
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed() || blurRequestGen.get() != myGen) return;
                    releasePlayer();
                    backdropView.setVisibility(View.VISIBLE);
                });
                return;
            }

            CardPaletteExtractor.CardPalette framePal = CardPaletteExtractor.extractFromBitmap(source);
            Bitmap blurred = ImageBlurHelper.blurBitmap(source, 22);
            if (source != blurred && !source.isRecycled()) {
                source.recycle();
            }

            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed() || blurRequestGen.get() != myGen || !videoStoppedForActiveCall) {
                    if (blurred != null && !blurred.isRecycled()) blurred.recycle();
                    return;
                }
                if (blurred == null) {
                    releasePlayer();
                    backdropView.setVisibility(View.VISIBLE);
                    return;
                }

                ivBlurredLastFrame.setImageBitmap(blurred);
                viewBlurGradientOverlay.setBackground(ImageBlurHelper.createAtmosphericGradient(framePal));

                if (CallingCard.getThemeAccentColor(currentAppliedCard.contactTheme) == 0
                        && DialerSettings.isChromaticCardTintEnabled(this)) {
                    applyExtractedPalette(framePal);
                }

                if (animate) {
                    ivBlurredLastFrame.animate().cancel();
                    viewBlurGradientOverlay.animate().cancel();
                    ivBlurredLastFrame.setAlpha(0f);
                    ivBlurredLastFrame.setVisibility(View.VISIBLE);
                    viewBlurGradientOverlay.setAlpha(0f);
                    viewBlurGradientOverlay.setVisibility(View.VISIBLE);

                    DecelerateInterpolator interp = new DecelerateInterpolator(1.5f);
                    ivBlurredLastFrame.animate()
                            .alpha(1f)
                            .setDuration(380L)
                            .setInterpolator(interp)
                            .withLayer()
                            .withEndAction(() -> {
                                if (videoStoppedForActiveCall) {
                                    releasePlayer();
                                    ivCardPhoto.setVisibility(View.GONE);
                                    backdropView.setVisibility(View.GONE);
                                }
                            })
                            .start();
                    viewBlurGradientOverlay.animate()
                            .alpha(1f)
                            .setDuration(380L)
                            .setInterpolator(interp)
                            .withLayer()
                            .start();
                } else {
                    ivBlurredLastFrame.setAlpha(1f);
                    ivBlurredLastFrame.setVisibility(View.VISIBLE);
                    viewBlurGradientOverlay.setAlpha(1f);
                    viewBlurGradientOverlay.setVisibility(View.VISIBLE);
                    releasePlayer();
                    ivCardPhoto.setVisibility(View.GONE);
                    backdropView.setVisibility(View.GONE);
                }
            });
        });
    }

    private Bitmap decodeSmallBitmap(String path, int maxTarget) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            int sample = 1;
            while (maxDim / sample > maxTarget) sample *= 2;
            BitmapFactory.Options load = new BitmapFactory.Options();
            load.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, load);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void transitionCallDocks(boolean isRinging) {
        if (lastBoundDockRinging == null) {
            lastBoundDockRinging = isRinging;
            incomingCallDock.setAlpha(1f);
            incomingCallDock.setTranslationY(0f);
            incomingCallDock.setVisibility(isRinging ? View.VISIBLE : View.GONE);
            activeCallDock.setAlpha(1f);
            activeCallDock.setTranslationY(0f);
            activeCallDock.setVisibility(isRinging ? View.GONE : View.VISIBLE);
            return;
        }
        if (lastBoundDockRinging == isRinging) return;
        lastBoundDockRinging = isRinging;

        float slidePx = 22f * getResources().getDisplayMetrics().density;
        View outgoing = isRinging ? activeCallDock : incomingCallDock;
        View incoming = isRinging ? incomingCallDock : activeCallDock;

        outgoing.animate().cancel();
        incoming.animate().cancel();

        outgoing.animate()
                .alpha(0f)
                .translationY(slidePx * 0.6f)
                .setDuration(150L)
                .withLayer()
                .withEndAction(() -> {
                    outgoing.setVisibility(View.GONE);
                    outgoing.setAlpha(1f);
                    outgoing.setTranslationY(0f);
                })
                .start();

        incoming.setVisibility(View.VISIBLE);
        incoming.setAlpha(0f);
        incoming.setTranslationY(slidePx);
        incoming.animate()
                .alpha(1f)
                .setDuration(240L)
                .withLayer()
                .start();
        SpringAnimHelper.springTranslationY(incoming, 0f, 440f, 0.84f);
    }

    private void setKeypadVisible(boolean show) {
        keypadOpen = show;
        updateControlVisual(ctrlKeypad, show, false);
        float shift = 16f * getResources().getDisplayMetrics().density;
        inCallDtmfContainer.animate().cancel();
        if (show) {
            inCallDtmfContainer.setVisibility(View.VISIBLE);
            inCallDtmfContainer.setAlpha(0f);
            inCallDtmfContainer.setTranslationY(shift);
            inCallDtmfContainer.animate().alpha(1f).setDuration(160L).withLayer().start();
            SpringAnimHelper.springTranslationY(inCallDtmfContainer, 0f, 500f, 0.86f);
        } else if (inCallDtmfContainer.getVisibility() == View.VISIBLE) {
            inCallDtmfContainer.animate()
                    .alpha(0f)
                    .translationY(shift * 0.6f)
                    .setDuration(130L)
                    .withLayer()
                    .withEndAction(() -> {
                        inCallDtmfContainer.setVisibility(View.GONE);
                        inCallDtmfContainer.setAlpha(1f);
                        inCallDtmfContainer.setTranslationY(0f);
                    })
                    .start();
        }
    }

    private void handleSmartProximityAutoSpeaker(boolean isNear) {
        if (!DialerSettings.isAutoSpeakerEarAwayEnabled(this)) return;
        CallManager.CallUiSnapshot snap = latestSnapshot;
        if (snap == null || snap.primary == null || snap.primary.phase != CallManager.PHASE_ACTIVE) return;

        if (snap.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH
                || snap.activeAudioRoute == AudioRouteOption.ROUTE_WIRED_HEADSET) {
            return;
        }
        boolean wantSpeaker = !isNear;
        boolean currentlySpeaker = (snap.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER);
        if (wantSpeaker == currentlySpeaker) {
            cancelPendingAutoSpeaker();
            return;
        }
        cancelPendingAutoSpeaker();
        pendingAutoSpeakerTask = () -> {
            if (isFinishing() || isDestroyed()) return;
            CallManager.CallUiSnapshot cur = latestSnapshot;
            if (cur == null || cur.primary == null || cur.primary.phase != CallManager.PHASE_ACTIVE) return;
            if (cur.activeAudioRoute == AudioRouteOption.ROUTE_BLUETOOTH
                    || cur.activeAudioRoute == AudioRouteOption.ROUTE_WIRED_HEADSET) return;
            boolean isSpk = (cur.activeAudioRoute == AudioRouteOption.ROUTE_SPEAKER);
            if (wantSpeaker != isSpk) {
                CallManager.getInstance().toggleSpeakerQuick();
            }
        };
        AppExecutors.mainDelayed(pendingAutoSpeakerTask, 450L);
    }

    private void cancelPendingAutoSpeaker() {
        if (pendingAutoSpeakerTask != null) {
            AppExecutors.removeMainCallbacks(pendingAutoSpeakerTask);
            pendingAutoSpeakerTask = null;
        }
    }
}
