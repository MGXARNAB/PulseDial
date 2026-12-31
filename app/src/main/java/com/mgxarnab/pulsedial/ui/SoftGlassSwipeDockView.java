package com.mgxarnab.pulsedial.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.google.android.material.color.MaterialColors;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

public class SoftGlassSwipeDockView extends View {

    public interface OnDecisionListener {
        void onAnswer();
        void onDecline();
    }

    private static final int COLOR_ACCEPT = Color.parseColor("#34D399");
    private static final int COLOR_ACCEPT_ICON = Color.parseColor("#042D20");
    private static final int COLOR_DECLINE = Color.parseColor("#FF4F6B");

    private static final int VERTEX_COUNT = 96;
    private static final int SHAPE_COUNT = 4;

    private static final float[] UNIT_COS = new float[VERTEX_COUNT];
    private static final float[] UNIT_SIN = new float[VERTEX_COUNT];
    private static final float[][] SHAPE_RADII = new float[SHAPE_COUNT][VERTEX_COUNT];

    static {

        for (int i = 0; i < VERTEX_COUNT; i++) {
            double t = (2.0 * Math.PI * i) / VERTEX_COUNT;
            UNIT_COS[i] = (float) Math.cos(t);
            UNIT_SIN[i] = (float) Math.sin(t);
            SHAPE_RADII[0][i] = 0.92f + 0.08f * (float) Math.cos(9.0 * t);
            SHAPE_RADII[1][i] = 0.90f + 0.10f * (float) Math.cos(4.0 * t);
            SHAPE_RADII[2][i] = 0.93f + 0.07f * (float) Math.cos(12.0 * t);
            SHAPE_RADII[3][i] = 0.91f + 0.09f * (float) Math.cos(6.0 * t);
        }
    }

    private final Paint restGlassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint engagedGlassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassSheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint restBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rightGreenFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint leftRedFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rightGreenRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint leftRedRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final Path morphPath = new Path();

    private Drawable callIcon;
    private Drawable endIcon;

    private int accentColor;
    private int onAccentColor;
    private int glassBaseColor;
    private int cachedGlowColor = 0;
    private float cachedGlowRadius = 0f;

    private float pillCorner = 1f;
    private float handleRadius = 1f;
    private float dragOffsetX = 0f;
    private float maxDrag = 1f;
    private float downX = 0f;
    private float touchStartOffsetX = 0f;
    private boolean dragging = false;
    private boolean movedSignificantly = false;
    private boolean committed = false;
    private int lastHapticStage = 0;
    private VelocityTracker velocityTracker;

    private float engageFactor = 0f;
    private float cyclePhase = 0f;
    private ValueAnimator morphAnimator;
    private ValueAnimator engageAnimator;
    private ValueAnimator commitSnapAnimator;
    private SpringAnimation returnSpring;
    private OnDecisionListener listener;

    public SoftGlassSwipeDockView(Context context) {
        super(context);
        init(context);
    }

    public SoftGlassSwipeDockView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SoftGlassSwipeDockView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        accentColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#D0BCFF"));
        onAccentColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnPrimary, Color.parseColor("#24005A"));
        glassBaseColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.parseColor("#181822"));

        restGlassPaint.setStyle(Paint.Style.FILL);
        engagedGlassPaint.setStyle(Paint.Style.FILL);
        glassSheenPaint.setStyle(Paint.Style.FILL);

        restBorderPaint.setStyle(Paint.Style.STROKE);
        restBorderPaint.setStrokeWidth(dp(1.2f));

        rightGreenFillPaint.setStyle(Paint.Style.FILL);
        leftRedFillPaint.setStyle(Paint.Style.FILL);

        rightGreenRimPaint.setStyle(Paint.Style.STROKE);
        rightGreenRimPaint.setStrokeWidth(dp(1.6f));
        leftRedRimPaint.setStyle(Paint.Style.STROKE);
        leftRedRimPaint.setStrokeWidth(dp(1.6f));

        handlePaint.setStyle(Paint.Style.FILL);

        textPaint.setTextSize(sp(14f));
        textPaint.setFakeBoldText(true);

        callIcon = ContextCompat.getDrawable(context, R.drawable.ic_call);
        endIcon = ContextCompat.getDrawable(context, R.drawable.ic_call_end);
        if (callIcon != null) callIcon = DrawableCompat.wrap(callIcon.mutate());
        if (endIcon != null) endIcon = DrawableCompat.wrap(endIcon.mutate());
    }

    public void setAccentPalette(int accent, int onAccent, int glassBase) {
        this.accentColor = accent;
        this.onAccentColor = onAccent;
        if (glassBase != 0) {
            this.glassBaseColor = glassBase;
            rebuildTrackShaders(getWidth(), getHeight());
        }
        this.cachedGlowColor = 0;
        invalidate();
    }

    public void setOnDecisionListener(OnDecisionListener listener) {
        this.listener = listener;
    }

    public void reset() {
        if (commitSnapAnimator != null) { commitSnapAnimator.cancel(); commitSnapAnimator = null; }
        if (returnSpring != null) { returnSpring.cancel(); }
        if (engageAnimator != null) { engageAnimator.cancel(); }
        committed = false;
        dragging = false;
        dragOffsetX = 0f;
        engageFactor = 0f;
        lastHapticStage = 0;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        float desiredH = Math.min(h - dp(10f), dp(68f));
        float padV = (h - desiredH) * 0.5f;
        float padH = dp(4f);
        trackRect.set(padH, padV, w - padH, h - padV);

        pillCorner = trackRect.height() * 0.5f;

        handleRadius = Math.max(dp(18f), pillCorner - dp(5f));
        maxDrag = Math.max(1f, (trackRect.width() * 0.5f) - pillCorner);

        rebuildTrackShaders(w, h);
    }

    private void rebuildTrackShaders(int w, int h) {
        if (w <= 0 || h <= 0 || trackRect.width() <= 0f) return;

        restGlassPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        ColorUtils.setAlphaComponent(glassBaseColor, 26),
                        ColorUtils.setAlphaComponent(glassBaseColor, 118),
                        ColorUtils.setAlphaComponent(glassBaseColor, 162),
                        ColorUtils.setAlphaComponent(glassBaseColor, 118),
                        ColorUtils.setAlphaComponent(glassBaseColor, 26)
                },
                new float[]{0f, 0.22f, 0.5f, 0.78f, 1f},
                Shader.TileMode.CLAMP
        ));

        restBorderPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        Color.parseColor("#0AFFFFFF"),
                        Color.parseColor("#32FFFFFF"),
                        Color.parseColor("#4DFFFFFF"),
                        Color.parseColor("#32FFFFFF"),
                        Color.parseColor("#0AFFFFFF")
                },
                new float[]{0f, 0.24f, 0.5f, 0.76f, 1f},
                Shader.TileMode.CLAMP
        ));

        engagedGlassPaint.setColor(ColorUtils.setAlphaComponent(glassBaseColor, 152));

        glassSheenPaint.setShader(new LinearGradient(
                0f, trackRect.top, 0f, trackRect.bottom,
                new int[]{Color.parseColor("#2AFFFFFF"), Color.parseColor("#08FFFFFF"), Color.TRANSPARENT},
                new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP
        ));

        rightGreenFillPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        ColorUtils.setAlphaComponent(COLOR_ACCEPT, 52),
                        ColorUtils.setAlphaComponent(COLOR_ACCEPT, 148),
                        ColorUtils.setAlphaComponent(COLOR_ACCEPT, 210)
                },
                new float[]{0f, 0.36f, 0.58f, 0.82f, 1f},
                Shader.TileMode.CLAMP
        ));

        rightGreenRimPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        ColorUtils.setAlphaComponent(COLOR_ACCEPT, 120),
                        ColorUtils.setAlphaComponent(COLOR_ACCEPT, 245)
                },
                new float[]{0f, 0.38f, 0.68f, 1f},
                Shader.TileMode.CLAMP
        ));

        leftRedFillPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        ColorUtils.setAlphaComponent(COLOR_DECLINE, 210),
                        ColorUtils.setAlphaComponent(COLOR_DECLINE, 148),
                        ColorUtils.setAlphaComponent(COLOR_DECLINE, 52),
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.18f, 0.42f, 0.64f, 1f},
                Shader.TileMode.CLAMP
        ));

        leftRedRimPaint.setShader(new LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f,
                new int[]{
                        ColorUtils.setAlphaComponent(COLOR_DECLINE, 245),
                        ColorUtils.setAlphaComponent(COLOR_DECLINE, 120),
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.32f, 0.62f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float progress = clamp(dragOffsetX / maxDrag, -1f, 1f);
        float absProgress = Math.abs(progress);
        float reveal = Math.max(engageFactor, absProgress);

        float restAlphaFactor = clamp(1f - absProgress * 0.55f, 0.25f, 1f);
        restGlassPaint.setAlpha(Math.round(restAlphaFactor * 255f));
        canvas.drawRoundRect(trackRect, pillCorner, pillCorner, restGlassPaint);

        float neutralEngage = engageFactor * clamp(1f - absProgress * 2.2f, 0f, 1f);
        if (neutralEngage > 0.01f) {
            engagedGlassPaint.setAlpha(Math.round(neutralEngage * 135f));
            canvas.drawRoundRect(trackRect, pillCorner, pillCorner, engagedGlassPaint);
        }

        if (progress > 0.02f) {
            float strength = smoothstep(0.02f, 0.85f, progress);
            rightGreenFillPaint.setAlpha(Math.round(strength * 255f));
            canvas.drawRoundRect(trackRect, pillCorner, pillCorner, rightGreenFillPaint);
        } else if (progress < -0.02f) {
            float strength = smoothstep(0.02f, 0.85f, -progress);
            leftRedFillPaint.setAlpha(Math.round(strength * 255f));
            canvas.drawRoundRect(trackRect, pillCorner, pillCorner, leftRedFillPaint);
        }

        glassSheenPaint.setAlpha(Math.round((0.55f + 0.35f * reveal) * 255f));
        canvas.drawRoundRect(trackRect, pillCorner, pillCorner, glassSheenPaint);

        restBorderPaint.setAlpha(Math.round(clamp(1f - absProgress * 0.7f, 0.25f, 1f) * 255f));
        canvas.drawRoundRect(trackRect, pillCorner, pillCorner, restBorderPaint);

        if (progress > 0.02f) {
            float rimStrength = smoothstep(0.02f, 0.75f, progress);
            rightGreenRimPaint.setAlpha(Math.round(rimStrength * 255f));
            canvas.drawRoundRect(trackRect, pillCorner, pillCorner, rightGreenRimPaint);
        } else if (progress < -0.02f) {
            float rimStrength = smoothstep(0.02f, 0.75f, -progress);
            leftRedRimPaint.setAlpha(Math.round(rimStrength * 255f));
            canvas.drawRoundRect(trackRect, pillCorner, pillCorner, leftRedRimPaint);
        }

        float cy = trackRect.centerY();
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textBaseline = cy - (fm.ascent + fm.descent) * 0.5f;

        float leftAlpha;
        float rightAlpha;
        if (progress < -0.03f) {
            float p = -progress;

            float underHandleFade = clamp(1f - Math.max(0f, p - 0.68f) * 3.0f, 0f, 1f);
            leftAlpha = clamp(0.26f + engageFactor * 0.54f + p * 0.45f, 0f, 1f) * underHandleFade;
            rightAlpha = clamp((0.26f + engageFactor * 0.40f) * (1f - p * 2.2f), 0f, 1f);
        } else if (progress > 0.03f) {
            float p = progress;
            float underHandleFade = clamp(1f - Math.max(0f, p - 0.68f) * 3.0f, 0f, 1f);
            rightAlpha = clamp(0.26f + engageFactor * 0.54f + p * 0.45f, 0f, 1f) * underHandleFade;
            leftAlpha = clamp((0.26f + engageFactor * 0.40f) * (1f - p * 2.2f), 0f, 1f);
        } else {
            float base = 0.26f + engageFactor * 0.54f;
            leftAlpha = base;
            rightAlpha = base;
        }

        float tuckPx = (1f - reveal) * dp(9f);

        if (leftAlpha > 0.02f) {
            int col = progress < -0.15f ? ColorUtils.blendARGB(Color.WHITE, COLOR_DECLINE, clamp((-progress) * 1.4f, 0f, 0.7f)) : Color.WHITE;
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(ColorUtils.setAlphaComponent(col, Math.round(leftAlpha * 255f)));
            canvas.drawText("Decline", trackRect.left + dp(24f) + tuckPx, textBaseline, textPaint);
        }

        if (rightAlpha > 0.02f) {
            int col = progress > 0.15f ? ColorUtils.blendARGB(Color.WHITE, COLOR_ACCEPT, clamp(progress * 1.4f, 0f, 0.7f)) : Color.WHITE;
            textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setColor(ColorUtils.setAlphaComponent(col, Math.round(rightAlpha * 255f)));
            canvas.drawText("Answer", trackRect.right - dp(24f) - tuckPx, textBaseline, textPaint);
        }

        float handleCx = trackRect.centerX() + dragOffsetX;
        int activeColor;
        int iconTint;
        if (progress > 0.05f) {
            float blend = smoothstep(0.05f, 0.55f, progress);
            activeColor = ColorUtils.blendARGB(accentColor, COLOR_ACCEPT, blend);
            iconTint = blend > 0.45f ? COLOR_ACCEPT_ICON : onAccentColor;
        } else if (progress < -0.05f) {
            float blend = smoothstep(0.05f, 0.55f, -progress);
            activeColor = ColorUtils.blendARGB(accentColor, COLOR_DECLINE, blend);
            iconTint = blend > 0.45f ? Color.WHITE : onAccentColor;
        } else {
            activeColor = accentColor;
            iconTint = onAccentColor;
        }

        float baseGlowR = Math.max(1f, handleRadius * 1.38f);
        if (cachedGlowColor != activeColor || cachedGlowRadius != baseGlowR) {
            cachedGlowColor = activeColor;
            cachedGlowRadius = baseGlowR;
            glowPaint.setShader(new RadialGradient(
                    0f, 0f, baseGlowR,
                    new int[]{ColorUtils.setAlphaComponent(activeColor, 130), Color.TRANSPARENT},
                    new float[]{0.25f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }
        canvas.save();
        canvas.translate(handleCx, cy);
        canvas.drawCircle(0f, 0f, baseGlowR, glowPaint);
        canvas.restore();

        buildMorphedExpressivePath(morphPath, handleRadius, cyclePhase, absProgress);
        float continuousRot = (cyclePhase * 360f) % 360f;

        canvas.save();
        canvas.translate(handleCx, cy);
        canvas.rotate(continuousRot);
        handlePaint.setColor(activeColor);
        canvas.drawPath(morphPath, handlePaint);
        canvas.restore();

        Drawable icon = (progress < -0.22f) ? endIcon : callIcon;
        if (icon != null) {
            int half = Math.round(dp(13.5f));
            canvas.save();
            canvas.translate(handleCx, cy);
            if (dragging) canvas.rotate(progress * 12f);
            DrawableCompat.setTint(icon, iconTint);
            icon.setBounds(-half, -half, half, half);
            icon.draw(canvas);
            canvas.restore();
        }
    }

    private static void buildMorphedExpressivePath(Path out, float radius, float phase01, float dragProgress) {
        float scaled = phase01 * SHAPE_COUNT;
        int idxA = ((int) Math.floor(scaled)) % SHAPE_COUNT;
        int idxB = (idxA + 1) % SHAPE_COUNT;
        float localT = scaled - (float) Math.floor(scaled);

        float blend;
        if (localT < 0.44f) {
            blend = 0f;
        } else {
            float u = (localT - 0.44f) / 0.56f;
            blend = u * u * (3f - 2f * u);
        }

        float[] radA = SHAPE_RADII[idxA];
        float[] radB = SHAPE_RADII[idxB];

        float shapeWeight = 1f - smoothstep(0.05f, 0.55f, dragProgress);

        out.reset();
        for (int i = 0; i < VERTEX_COUNT; i++) {
            float morphR = radA[i] + (radB[i] - radA[i]) * blend;
            float finalR = radius * (1.0f + (morphR - 1.0f) * shapeWeight);
            float x = finalR * UNIT_COS[i];
            float y = finalR * UNIT_SIN[i];
            if (i == 0) out.moveTo(x, y);
            else out.lineTo(x, y);
        }
        out.close();
    }

    private void animateEngage(float target) {
        if (engageAnimator != null) engageAnimator.cancel();
        engageAnimator = ValueAnimator.ofFloat(engageFactor, target);
        engageAnimator.setDuration(target > engageFactor ? 160L : 240L);
        engageAnimator.setInterpolator(new DecelerateInterpolator(1.6f));
        engageAnimator.addUpdateListener(a -> {
            engageFactor = (Float) a.getAnimatedValue();
            invalidate();
        });
        engageAnimator.start();
    }

    private void snapAndCommit(final boolean accept) {
        if (committed) return;
        committed = true;
        dragging = false;
        if (returnSpring != null) returnSpring.cancel();
        if (commitSnapAnimator != null) commitSnapAnimator.cancel();

        RichHapticEngine.perform(getContext(), accept ? RichHapticEngine.STYLE_SUCCESS : RichHapticEngine.STYLE_WARNING);
        float targetX = accept ? maxDrag : -maxDrag;
        float remaining = Math.abs(targetX - dragOffsetX);
        if (remaining < dp(4f)) {
            dragOffsetX = targetX;
            invalidate();
            dispatchDecision(accept);
            return;
        }
        commitSnapAnimator = ValueAnimator.ofFloat(dragOffsetX, targetX);
        commitSnapAnimator.setDuration(135L);
        commitSnapAnimator.setInterpolator(new DecelerateInterpolator(1.8f));
        commitSnapAnimator.addUpdateListener(a -> {
            dragOffsetX = (Float) a.getAnimatedValue();
            invalidate();
        });
        commitSnapAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                dispatchDecision(accept);
            }
        });
        commitSnapAnimator.start();
    }

    private void dispatchDecision(boolean accept) {
        if (listener == null) return;
        if (accept) listener.onAnswer();
        else listener.onDecline();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (committed) return true;
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (returnSpring != null) returnSpring.cancel();
                if (commitSnapAnimator != null) commitSnapAnimator.cancel();
                if (velocityTracker != null) velocityTracker.recycle();
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(event);

                downX = event.getX();
                touchStartOffsetX = downX - dragOffsetX;
                dragging = true;
                movedSignificantly = false;
                lastHapticStage = 0;
                animateEngage(1f);
                RichHapticEngine.perform(getContext(), RichHapticEngine.STYLE_KEY_TICK);
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                if (velocityTracker != null) velocityTracker.addMovement(event);
                if (Math.abs(event.getX() - downX) > dp(8f)) movedSignificantly = true;

                dragOffsetX = clamp(event.getX() - touchStartOffsetX, -maxDrag, maxDrag);
                float ratio = Math.abs(dragOffsetX / maxDrag);
                int stage = ratio >= 0.62f ? 2 : (ratio >= 0.34f ? 1 : 0);
                if (stage > lastHapticStage) {
                    RichHapticEngine.perform(getContext(), stage == 2 ? RichHapticEngine.STYLE_CLICK : RichHapticEngine.STYLE_DETENT);
                }
                lastHapticStage = stage;
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);

                float vx = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(event);
                    velocityTracker.computeCurrentVelocity(1000);
                    vx = velocityTracker.getXVelocity();
                    velocityTracker.recycle();
                    velocityTracker = null;
                }

                if (!movedSignificantly && action == MotionEvent.ACTION_UP) {
                    int w = getWidth();
                    if (downX < w * 0.28f) {
                        snapAndCommit(false);
                        return true;
                    } else if (downX > w * 0.72f) {
                        snapAndCommit(true);
                        return true;
                    }
                }

                float p = dragOffsetX / maxDrag;
                float flingThreshold = dp(620f);
                if (p >= 0.60f || (p > 0.25f && vx > flingThreshold)) {
                    snapAndCommit(true);
                } else if (p <= -0.60f || (p < -0.25f && vx < -flingThreshold)) {
                    snapAndCommit(false);
                } else {
                    animateEngage(0f);
                    springBack(vx);
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void springBack(float initialVelocity) {
        if (returnSpring != null) returnSpring.cancel();
        FloatValueHolder holder = new FloatValueHolder(dragOffsetX);
        returnSpring = new SpringAnimation(holder);
        returnSpring.setStartVelocity(clamp(initialVelocity * 0.35f, -dp(1200f), dp(1200f)));
        returnSpring.setSpring(new SpringForce(0f).setStiffness(460f).setDampingRatio(0.68f));
        returnSpring.addUpdateListener((anim, value, velocity) -> {
            dragOffsetX = value;
            invalidate();
        });
        returnSpring.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startMorphAnimation();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) startMorphAnimation();
        else stopMorphAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopMorphAnimation();
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) startMorphAnimation();
        else stopMorphAnimation();
    }

    private void startMorphAnimation() {
        if (getVisibility() != VISIBLE) return;
        if (morphAnimator != null && morphAnimator.isRunning()) return;
        morphAnimator = ValueAnimator.ofFloat(0f, 1f);
        morphAnimator.setDuration(9000L);
        morphAnimator.setRepeatCount(ValueAnimator.INFINITE);
        morphAnimator.setInterpolator(new LinearInterpolator());
        morphAnimator.addUpdateListener(a -> {
            cyclePhase = (Float) a.getAnimatedValue();
            invalidate();
        });
        morphAnimator.start();
    }

    private void stopMorphAnimation() {
        if (morphAnimator != null) { morphAnimator.cancel(); morphAnimator = null; }
        if (engageAnimator != null) { engageAnimator.cancel(); engageAnimator = null; }
        if (commitSnapAnimator != null) { commitSnapAnimator.cancel(); commitSnapAnimator = null; }
        if (returnSpring != null) { returnSpring.cancel(); returnSpring = null; }
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    private float sp(float v) { return v * getResources().getDisplayMetrics().scaledDensity; }
    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
}
