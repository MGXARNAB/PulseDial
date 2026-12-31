package com.mgxarnab.pulsedial;

import android.Manifest;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.PlayerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.mgxarnab.pulsedial.ui.ExpressiveSheetHelper;
import com.google.android.material.slider.RangeSlider;
import com.google.android.material.slider.Slider;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.ContactItem;
import com.mgxarnab.pulsedial.data.DevicePhoneRepository;
import com.mgxarnab.pulsedial.data.ThemeManager;
import com.mgxarnab.pulsedial.telecom.CallManager;
import com.mgxarnab.pulsedial.ui.ExpressiveBackdropView;
import com.mgxarnab.pulsedial.ui.PhotoCropView;
import com.mgxarnab.pulsedial.util.PhoneNumberInputFilter;

import java.io.File;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class CardEditorActivity extends AppCompatActivity {

    public static final String EXTRA_PHONE_KEY = "extra_phone_key";
    public static final String EXTRA_DISPLAY_LABEL = "extra_display_label";

    private CallingCardRepository cardRepo;
    private CallingCard draft;
    private boolean photoNeedsCropExport = false;

    private ExpressiveBackdropView editorBackdropView;
    private PhotoCropView photoCropView;
    private PlayerView editorPlayerView;
    private View editorFilterOverlay;
    private View editorScrimTop;
    private View editorScrimBottom;
    private TextView tvEditorTarget;
    private TextView tvEditorPreviewName;
    private TextView tvCropHint;
    private View videoTrimCard;
    private TextView tvTrimRangeLabel;
    private RangeSlider videoTrimSlider;
    private ChipGroup chipGroupLayout;
    private ChipGroup chipGroupFont;
    private ChipGroup chipGroupFilter;
    private ChipGroup chipGroupNameAnim;
    private MaterialButton btnContactThemePick;
    private MaterialButton btnContactVibPick;
    private MaterialButton btnContactRingtonePick;
    private MaterialButton btnContactAutoSpeaker;
    private TextView tvScrimLabel;
    private Slider sliderScrim;

    private ExoPlayer previewPlayer;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) loadPickedPhoto(uri);
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> pickVideoLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) importPickedVideo(uri);
            });

    private final ActivityResultLauncher<Intent> ringtoneLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Uri pickedUri;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pickedUri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.class);
                } else {
                    @SuppressWarnings("deprecation")
                    Uri legacy = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                    pickedUri = legacy;
                }
                applyPerContactRingtone(pickedUri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyActivityTheme(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_card_editor);

        cardRepo = ((PulseDialApp) getApplication()).getCallingCardRepository();
        String phoneKey = getIntent().getStringExtra(EXTRA_PHONE_KEY);
        String label = getIntent().getStringExtra(EXTRA_DISPLAY_LABEL);
        if (phoneKey == null || phoneKey.isEmpty()) phoneKey = CallingCard.DEFAULT_KEY;
        if (label == null || label.isEmpty()) label = "Default";

        draft = cardRepo.getCardByKey(phoneKey).copy();
        draft.phoneKey = phoneKey;
        draft.displayLabel = label;

        bindViews();
        applyInsets();
        initControls();
        renderDraftState();
    }

    private void bindViews() {
        editorBackdropView = findViewById(R.id.editorBackdropView);
        photoCropView = findViewById(R.id.photoCropView);
        editorPlayerView = findViewById(R.id.editorPlayerView);
        editorFilterOverlay = findViewById(R.id.editorFilterOverlay);
        editorScrimTop = findViewById(R.id.editorScrimTop);
        editorScrimBottom = findViewById(R.id.editorScrimBottom);
        tvEditorTarget = findViewById(R.id.tvEditorTarget);
        tvEditorPreviewName = findViewById(R.id.tvEditorPreviewName);
        tvCropHint = findViewById(R.id.tvCropHint);
        videoTrimCard = findViewById(R.id.videoTrimCard);
        tvTrimRangeLabel = findViewById(R.id.tvTrimRangeLabel);
        videoTrimSlider = findViewById(R.id.videoTrimSlider);
        chipGroupLayout = findViewById(R.id.chipGroupLayout);
        chipGroupFont = findViewById(R.id.chipGroupFont);
        chipGroupFilter = findViewById(R.id.chipGroupFilter);
        chipGroupNameAnim = findViewById(R.id.chipGroupNameAnim);
        btnContactThemePick = findViewById(R.id.btnContactThemePick);
        btnContactVibPick = findViewById(R.id.btnContactVibPick);
        btnContactRingtonePick = findViewById(R.id.btnContactRingtonePick);
        btnContactAutoSpeaker = findViewById(R.id.btnContactAutoSpeaker);
        tvScrimLabel = findViewById(R.id.tvScrimLabel);
        sliderScrim = findViewById(R.id.sliderScrim);
    }

    private void applyInsets() {
        View root = findViewById(R.id.editorRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            root.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
    }

    private void initControls() {
        tvEditorTarget.setText(draft.displayLabel);
        tvEditorPreviewName.setText(CallingCard.DEFAULT_KEY.equals(draft.phoneKey) ? "Arnab" : draft.displayLabel);

        findViewById(R.id.btnEditorBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEditorSave).setOnClickListener(v -> saveDraftAndFinish());
        findViewById(R.id.btnPickPhoto).setOnClickListener(v ->
                pickPhotoLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        findViewById(R.id.btnPickVideo).setOnClickListener(v ->
                pickVideoLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.VideoOnly.INSTANCE)
                        .build()));
        findViewById(R.id.btnEditorPreviewCall).setOnClickListener(v -> previewBeforeSaving());

        findViewById(R.id.btnResetCardMedia).setOnClickListener(v -> {
            releasePreviewPlayer();
            draft.mediaType = CallingCard.MEDIA_NONE;
            draft.localPath = "";
            draft.fallbackPhotoPath = "";
            draft.trimStartMs = 0L;
            draft.trimEndMs = 0L;
            photoNeedsCropExport = false;
            renderDraftState();
        });

        if (draft.layoutStyle == CallingCard.LAYOUT_CENTER) chipGroupLayout.check(R.id.chipLayoutCenter);
        else if (draft.layoutStyle == CallingCard.LAYOUT_BOTTOM) chipGroupLayout.check(R.id.chipLayoutBottom);
        else chipGroupLayout.check(R.id.chipLayoutTop);
        chipGroupLayout.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chipLayoutCenter) draft.layoutStyle = CallingCard.LAYOUT_CENTER;
            else if (id == R.id.chipLayoutBottom) draft.layoutStyle = CallingCard.LAYOUT_BOTTOM;
            else draft.layoutStyle = CallingCard.LAYOUT_TOP;
            applyPreviewStyling();
        });

        if (draft.fontStyle == CallingCard.FONT_EDITORIAL) chipGroupFont.check(R.id.chipFontEditorial);
        else if (draft.fontStyle == CallingCard.FONT_MONO) chipGroupFont.check(R.id.chipFontMono);
        else if (draft.fontStyle == CallingCard.FONT_CONDENSED) chipGroupFont.check(R.id.chipFontCondensed);
        else chipGroupFont.check(R.id.chipFontBold);
        chipGroupFont.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chipFontEditorial) draft.fontStyle = CallingCard.FONT_EDITORIAL;
            else if (id == R.id.chipFontMono) draft.fontStyle = CallingCard.FONT_MONO;
            else if (id == R.id.chipFontCondensed) draft.fontStyle = CallingCard.FONT_CONDENSED;
            else draft.fontStyle = CallingCard.FONT_POSTER_BOLD;
            applyPreviewStyling();
        });

        int[] filterIds = new int[]{
                R.id.chipFilterNatural, R.id.chipFilterNoir, R.id.chipFilterWarm,
                R.id.chipFilterCool, R.id.chipFilterVivid, R.id.chipFilterDim
        };
        int fIdx = Math.max(0, Math.min(filterIds.length - 1, draft.filterStyle));
        chipGroupFilter.check(filterIds[fIdx]);
        chipGroupFilter.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            for (int i = 0; i < filterIds.length; i++) {
                if (filterIds[i] == id) {
                    draft.filterStyle = i;
                    break;
                }
            }
            applyPreviewStyling();
        });

        int[] animIds = new int[]{R.id.chipAnimNone, R.id.chipAnimGlow, R.id.chipAnimFloat, R.id.chipAnimPulse};
        int aIdx = Math.max(0, Math.min(animIds.length - 1, draft.nameAnimStyle));
        chipGroupNameAnim.check(animIds[aIdx]);
        chipGroupNameAnim.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            for (int i = 0; i < animIds.length; i++) {
                if (animIds[i] == id) {
                    draft.nameAnimStyle = i;
                    break;
                }
            }
        });

        refreshContactButtons();
        btnContactThemePick.setOnClickListener(v -> {
            String[] names = new String[]{"Auto Chromatic", "Violet", "Cyber Mint", "Sakura", "Ocean", "Solar Gold", "Ice White"};
            int[] swatches = new int[]{
                    Color.parseColor("#6CE5C2"), Color.parseColor("#C9B2FF"), Color.parseColor("#4EE2BA"),
                    Color.parseColor("#FFB1C8"), Color.parseColor("#7DD3FC"), Color.parseColor("#FCD34D"), Color.parseColor("#E2E8F0")
            };
            ExpressiveSheetHelper.showSimpleChoiceSheet(
                    this, R.drawable.ic_palette, "Card Accent Theme", "Tints the call dock & buttons for this card",
                    names, null, swatches, draft.contactTheme,
                    which -> {
                        draft.contactTheme = which;
                        refreshContactButtons();
                    }
            );
        });

        btnContactVibPick.setOnClickListener(v -> {
            String[] names = new String[]{"Default", "Heartbeat", "Rapid", "Wave", "Silent"};
            String[] subs = new String[]{"System default pattern", "Double-beat rhythmic pulse", "Quick alert pulses", "Smooth swelling wave", "No vibration"};
            ExpressiveSheetHelper.showSimpleChoiceSheet(
                    this, R.drawable.ic_speaker, "Incoming Vibration", "Custom vibration for this contact",
                    names, subs, null, draft.vibrationPattern,
                    which -> {
                        draft.vibrationPattern = which;
                        refreshContactButtons();
                    }
            );
        });

        if (!CallingCard.DEFAULT_KEY.equals(draft.phoneKey)) {
            btnContactRingtonePick.setVisibility(View.VISIBLE);
            btnContactRingtonePick.setOnClickListener(v -> {
                Intent picker = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                picker.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE);
                picker.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                picker.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true);
                picker.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone for " + draft.displayLabel);
                ringtoneLauncher.launch(picker);
            });
        }

        btnContactAutoSpeaker.setOnClickListener(v -> {
            draft.autoSpeaker = !draft.autoSpeaker;
            refreshContactButtons();
        });

        sliderScrim.setValue(Math.max(0.2f, Math.min(0.95f, draft.scrimIntensity)));
        sliderScrim.addOnChangeListener((slider, value, fromUser) -> {
            draft.scrimIntensity = value;
            applyPreviewStyling();
        });

        videoTrimSlider.addOnSliderTouchListener(new RangeSlider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(RangeSlider slider) {}
            @Override
            public void onStopTrackingTouch(RangeSlider slider) {
                List<Float> vals = slider.getValues();
                if (vals.size() == 2) {
                    draft.trimStartMs = vals.get(0).longValue();
                    draft.trimEndMs = vals.get(1).longValue();
                    updateTrimLabel();
                    startTrimmedVideoPreview();
                }
            }
        });
        videoTrimSlider.addOnChangeListener((slider, value, fromUser) -> {
            List<Float> vals = slider.getValues();
            if (vals.size() == 2) {
                draft.trimStartMs = vals.get(0).longValue();
                draft.trimEndMs = vals.get(1).longValue();
                updateTrimLabel();
            }
        });
    }

    private void refreshContactButtons() {
        btnContactThemePick.setText("Theme: " + CallingCard.getThemeName(draft.contactTheme));
        btnContactVibPick.setText("Vibe: " + CallingCard.getVibrationName(draft.vibrationPattern));
        if (btnContactAutoSpeaker != null) {
            btnContactAutoSpeaker.setText(draft.autoSpeaker ? "Auto-Speaker on Answer: On" : "Auto-Speaker on Answer: Off");
        }
    }

    private void applyPerContactRingtone(Uri ringtoneUri) {
        if (!DevicePhoneRepository.hasPermission(this, Manifest.permission.WRITE_CONTACTS)) {
            Toast.makeText(this, "Grant Contacts permission to set per-contact ringtone", Toast.LENGTH_LONG).show();
            return;
        }
        AppExecutors.io(() -> {
            boolean ok = false;
            for (ContactItem c : DevicePhoneRepository.loadContacts(this)) {
                if (CallingCard.normalizePhoneKey(c.number).equals(draft.phoneKey)) {
                    try {
                        Uri contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, c.contactId);
                        ContentValues values = new ContentValues();
                        values.put(ContactsContract.Contacts.CUSTOM_RINGTONE, ringtoneUri != null ? ringtoneUri.toString() : null);
                        ok = getContentResolver().update(contactUri, values, null, null) > 0;
                    } catch (Exception ignored) {
                    }
                    break;
                }
            }
            boolean finalOk = ok;
            AppExecutors.main(() -> Toast.makeText(
                    this,
                    finalOk ? "Contact ringtone updated" : "Could not match contact in phonebook",
                    Toast.LENGTH_SHORT
            ).show());
        });
    }

    private void renderDraftState() {
        applyPreviewStyling();
        if (draft.mediaType == CallingCard.MEDIA_PHOTO && draft.hasValidMediaFile()) {
            releasePreviewPlayer();
            editorPlayerView.setAlpha(0f);
            videoTrimCard.setVisibility(View.GONE);
            editorBackdropView.setVisibility(View.GONE);
            photoCropView.setVisibility(View.VISIBLE);
            tvCropHint.setVisibility(View.VISIBLE);

            AppExecutors.io(() -> {
                Bitmap bm = decodeSampledFile(draft.localPath, 2048);
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (bm != null) {
                        photoCropView.setImageBitmap(bm);
                        photoNeedsCropExport = true;
                    }
                });
            });
        } else if (draft.mediaType == CallingCard.MEDIA_VIDEO && draft.hasValidMediaFile()) {
            photoCropView.setVisibility(View.GONE);
            tvCropHint.setVisibility(View.GONE);
            editorBackdropView.setVisibility(View.GONE);
            videoTrimCard.setVisibility(View.VISIBLE);
            setupTrimSliderForCurrentVideo();
        } else {
            releasePreviewPlayer();
            photoCropView.setVisibility(View.GONE);
            tvCropHint.setVisibility(View.GONE);
            editorPlayerView.setAlpha(0f);
            videoTrimCard.setVisibility(View.GONE);
            editorBackdropView.setVisibility(View.VISIBLE);
        }
    }

    private void applyPreviewStyling() {

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tvEditorPreviewName.getLayoutParams();
        float d = getResources().getDisplayMetrics().density;
        if (draft.layoutStyle == CallingCard.LAYOUT_CENTER) {
            lp.gravity = Gravity.CENTER;
            lp.topMargin = 0;
            lp.bottomMargin = 0;
        } else if (draft.layoutStyle == CallingCard.LAYOUT_BOTTOM) {
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = 0;
            lp.bottomMargin = Math.round(52 * d);
        } else {
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = Math.round(34 * d);
            lp.bottomMargin = 0;
        }
        tvEditorPreviewName.setLayoutParams(lp);

        if (draft.fontStyle == CallingCard.FONT_EDITORIAL) {
            tvEditorPreviewName.setTypeface(Typeface.SERIF, Typeface.BOLD);
        } else if (draft.fontStyle == CallingCard.FONT_MONO) {
            tvEditorPreviewName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        } else if (draft.fontStyle == CallingCard.FONT_CONDENSED) {
            tvEditorPreviewName.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        } else {
            tvEditorPreviewName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }

        int wash = Color.TRANSPARENT;
        if (draft.filterStyle == CallingCard.FILTER_NOIR) wash = Color.parseColor("#44101010");
        else if (draft.filterStyle == CallingCard.FILTER_WARM) wash = Color.parseColor("#2AFF8A3D");
        else if (draft.filterStyle == CallingCard.FILTER_COOL) wash = Color.parseColor("#2A38BDF8");
        else if (draft.filterStyle == CallingCard.FILTER_DIM) wash = Color.parseColor("#55080810");
        editorFilterOverlay.setBackgroundColor(wash);

        int pct = Math.round(draft.scrimIntensity * 100f);
        tvScrimLabel.setText("Contrast Dimming: " + pct + "%");
        editorScrimTop.setAlpha(Math.min(1f, draft.scrimIntensity + 0.1f));
        editorScrimBottom.setAlpha(Math.min(1f, draft.scrimIntensity + 0.2f));
    }

    private void loadPickedPhoto(Uri uri) {
        releasePreviewPlayer();
        AppExecutors.io(() -> {
            Bitmap bm = decodeRotatedBitmap(uri);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (bm == null) {
                    Toast.makeText(this, "Could not open selected photo.", Toast.LENGTH_SHORT).show();
                    return;
                }
                draft.mediaType = CallingCard.MEDIA_PHOTO;
                photoNeedsCropExport = true;
                editorPlayerView.setAlpha(0f);
                videoTrimCard.setVisibility(View.GONE);
                editorBackdropView.setVisibility(View.GONE);
                photoCropView.setVisibility(View.VISIBLE);
                tvCropHint.setVisibility(View.VISIBLE);
                photoCropView.setImageBitmap(bm);
            });
        });
    }

    private void importPickedVideo(Uri uri) {
        Toast.makeText(this, "Preparing video...", Toast.LENGTH_SHORT).show();
        AppExecutors.io(() -> {
            try {
                String path = cardRepo.importVideoFromUri(uri);
                long dur = cardRepo.getVideoDurationMs(path);
                String fallback = cardRepo.extractVideoFallbackFrame(path, 0L);
                AppExecutors.main(() -> {
                    draft.mediaType = CallingCard.MEDIA_VIDEO;
                    draft.localPath = path;
                    draft.fallbackPhotoPath = fallback;
                    draft.trimStartMs = 0L;
                    draft.trimEndMs = Math.min(dur, 15000L);
                    photoNeedsCropExport = false;
                    renderDraftState();
                });
            } catch (Exception e) {
                AppExecutors.main(() -> Toast.makeText(this, "Could not import video.", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void setupTrimSliderForCurrentVideo() {
        AppExecutors.io(() -> {
            long dur = Math.max(1000L, cardRepo.getVideoDurationMs(draft.localPath));
            AppExecutors.main(() -> {
                long safeDur = Math.max(1000L, dur);
                long end = (draft.trimEndMs > draft.trimStartMs && draft.trimEndMs <= safeDur)
                        ? draft.trimEndMs
                        : Math.min(safeDur, 15000L);
                end = Math.max(500L, Math.min(safeDur, end));
                long start = Math.max(0L, Math.min(draft.trimStartMs, end - 300L));
                draft.trimStartMs = start;
                draft.trimEndMs = end;

                if (isFinishing() || isDestroyed()) return;

                try {
                    // Reset slider values within current bounds before updating valueTo to prevent IllegalStateException.
                    float oldFrom = videoTrimSlider.getValueFrom();
                    videoTrimSlider.setValues(Arrays.asList(oldFrom, oldFrom));
                    videoTrimSlider.setValueFrom(0f);
                    videoTrimSlider.setValueTo((float) safeDur);
                    videoTrimSlider.setValues(Arrays.asList((float) start, (float) end));
                } catch (Exception ignored) {
                }
                updateTrimLabel();
                startTrimmedVideoPreview();
            });
        });
    }

    private void updateTrimLabel() {
        tvTrimRangeLabel.setText(String.format(
                Locale.US, "Trim: %.1fs – %.1fs (muted)",
                draft.trimStartMs / 1000f, draft.trimEndMs / 1000f
        ));
    }

    private void startTrimmedVideoPreview() {
        releasePreviewPlayer();
        if (!draft.hasValidMediaFile()) return;
        try {
            editorPlayerView.setVisibility(View.VISIBLE);
            editorPlayerView.setAlpha(0f);
            DefaultTrackSelector ts = new DefaultTrackSelector(this);
            ts.setParameters(ts.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true));
            previewPlayer = new ExoPlayer.Builder(this).setTrackSelector(ts).build();
            previewPlayer.setAudioAttributes(
                    new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                    false
            );
            MediaItem.Builder mb = new MediaItem.Builder().setUri(Uri.fromFile(new File(draft.localPath)));
            if (draft.trimEndMs > draft.trimStartMs + 300L) {
                mb.setClippingConfiguration(
                        new MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(draft.trimStartMs)
                                .setEndPositionMs(draft.trimEndMs)
                                .build()
                );
            }
            previewPlayer.setMediaItem(mb.build());
            previewPlayer.setRepeatMode(Player.REPEAT_MODE_ONE);
            previewPlayer.setVolume(0f);
            previewPlayer.addListener(new Player.Listener() {
                @Override
                public void onRenderedFirstFrame() {
                    editorPlayerView.animate().alpha(1f).setDuration(180L).start();
                }
            });
            editorPlayerView.setPlayer(previewPlayer);
            previewPlayer.prepare();
            previewPlayer.setPlayWhenReady(true);
        } catch (Exception ignored) {
        }
    }

    private void previewBeforeSaving() {
        if (draft.mediaType == CallingCard.MEDIA_PHOTO && photoNeedsCropExport && photoCropView.hasBitmap()) {
            Bitmap cropped = photoCropView.exportCroppedBitmap(1080, 1920);
            if (cropped != null) {
                AppExecutors.io(() -> {
                    try {
                        String path = cardRepo.saveCroppedBitmap(cropped);
                        cropped.recycle();
                        draft.localPath = path;
                        AppExecutors.main(this::launchInCallPreview);
                    } catch (Exception ignored) {
                    }
                });
                return;
            }
        }
        launchInCallPreview();
    }

    private void launchInCallPreview() {
        String name = CallingCard.DEFAULT_KEY.equals(draft.phoneKey) ? "Arnab" : draft.displayLabel;
        String num = CallingCard.DEFAULT_KEY.equals(draft.phoneKey) ? PhoneNumberInputFilter.DEFAULT_FAKE_NUMBER : draft.phoneKey;
        if (CallManager.getInstance().startPreviewCall(name, num, draft, false)) {
            startActivity(new Intent(this, InCallActivity.class));
        } else {
            Toast.makeText(this, "Finish the active call before previewing", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveDraftAndFinish() {
        if (draft.mediaType == CallingCard.MEDIA_PHOTO && photoNeedsCropExport && photoCropView.hasBitmap()) {
            Bitmap cropped = photoCropView.exportCroppedBitmap(1080, 1920);
            if (cropped != null) {
                AppExecutors.io(() -> {
                    try {
                        draft.localPath = cardRepo.saveCroppedBitmap(cropped);
                        cropped.recycle();
                        cardRepo.saveCard(draft);
                        AppExecutors.main(() -> {
                            Toast.makeText(this, "Calling card saved", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    } catch (Exception e) {
                        AppExecutors.main(() -> Toast.makeText(this, "Failed to save photo.", Toast.LENGTH_SHORT).show());
                    }
                });
                return;
            }
        }

        AppExecutors.io(() -> {
            if (draft.mediaType == CallingCard.MEDIA_VIDEO && draft.hasValidMediaFile()) {
                draft.localPath = cardRepo.ensureVideoHasNoAudio(draft.localPath);
                draft.fallbackPhotoPath = cardRepo.extractVideoFallbackFrame(draft.localPath, draft.trimStartMs);
            }
            cardRepo.saveCard(draft);
            AppExecutors.main(() -> {
                Toast.makeText(this, "Calling card saved", Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private Bitmap decodeRotatedBitmap(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, bounds);
            }
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 2048) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bm;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                bm = BitmapFactory.decodeStream(is, null, opts);
            }
            if (bm == null) return null;

            int rotation = 0;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    ExifInterface exif = new ExifInterface(is);
                    int orient = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (orient == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                    else if (orient == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                    else if (orient == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
                }
            } catch (Exception ignored) {
            }
            if (rotation != 0) {
                Matrix m = new Matrix();
                m.postRotate(rotation);
                Bitmap rotated = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
                bm.recycle();
                return rotated;
            }
            return bm;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void releasePreviewPlayer() {
        if (previewPlayer != null) {
            try {
                editorPlayerView.setPlayer(null);
                editorPlayerView.setAlpha(0f);
                previewPlayer.release();
            } catch (Exception ignored) {
            }
            previewPlayer = null;
        }
    }

    @Override
    protected void onStop() {
        if (previewPlayer != null) previewPlayer.setPlayWhenReady(false);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        releasePreviewPlayer();
        super.onDestroy();
    }

    private static Bitmap decodeSampledFile(String path, int maxTarget) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > maxTarget) sample *= 2;
            BitmapFactory.Options load = new BitmapFactory.Options();
            load.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, load);
        } catch (Exception ignored) {
            return null;
        }
    }
}
