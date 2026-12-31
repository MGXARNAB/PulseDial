package com.mgxarnab.pulsedial.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

public class ExpressiveBackdropView extends View {

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secondaryBlobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scallopedPath = new Path();

    private int colorPrimary;
    private int colorSecondary;
    private int colorTertiary;

    private float phase = 0f;
    private ValueAnimator animator;

    public ExpressiveBackdropView(Context context) {
        super(context);
        init(context);
    }

    public ExpressiveBackdropView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ExpressiveBackdropView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        colorPrimary = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#B692FF"));
        colorSecondary = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSecondary, Color.parseColor("#FF8BB5"));
        colorTertiary = MaterialColors.getColor(context, com.google.android.material.R.attr.colorTertiary, Color.parseColor("#4EE2BA"));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        bgPaint.setShader(new LinearGradient(
                0f, 0f, w, h,
                new int[]{
                        Color.parseColor("#07060D"),
                        blendDark(colorPrimary, 0.28f),
                        blendDark(colorSecondary, 0.22f),
                        Color.parseColor("#05050A")
                },
                new float[]{0f, 0.35f, 0.72f, 1f},
                Shader.TileMode.CLAMP
        ));

        float radius = Math.min(w, h) * 0.56f;
        blobPaint.setShader(new RadialGradient(
                0f, 0f, radius,
                new int[]{
                        withAlpha(colorPrimary, 175),
                        withAlpha(colorTertiary, 95),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));

        secondaryBlobPaint.setShader(new RadialGradient(
                0f, 0f, radius * 0.85f,
                new int[]{
                        withAlpha(colorSecondary, 145),
                        withAlpha(colorPrimary, 60),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.6f, 1f},
                Shader.TileMode.CLAMP
        ));

        buildScallopedPolygon(scallopedPath, radius * 0.82f, 9, 0.14f);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0f, 0f, w, h, bgPaint);

        float cx = w * 0.5f;
        float cy = h * 0.42f;
        float pulse = 1.0f + 0.08f * (float) Math.sin(phase * Math.PI * 2.0);
        float angleDeg = phase * 360f;

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(angleDeg);
        canvas.scale(pulse, pulse);
        canvas.drawPath(scallopedPath, blobPaint);
        canvas.restore();

        float driftX = w * 0.16f * (float) Math.cos(phase * Math.PI * 2.0);
        float driftY = h * 0.08f * (float) Math.sin(phase * Math.PI * 2.0);
        canvas.save();
        canvas.translate(cx + driftX, h * 0.68f + driftY);
        canvas.rotate(-angleDeg * 0.6f);
        canvas.drawCircle(0f, 0f, Math.min(w, h) * 0.42f, secondaryBlobPaint);
        canvas.restore();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimationIfVisible();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) startAnimationIfVisible();
        else stopAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            startAnimationIfVisible();
        } else {
            stopAnimation();
        }
    }

    private void startAnimationIfVisible() {
        if (getVisibility() != VISIBLE) return;
        if (animator != null && animator.isRunning()) return;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(18000L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    private static void buildScallopedPolygon(Path out, float baseRadius, int lobes, float depth) {
        out.reset();
        int steps = 120;
        for (int i = 0; i <= steps; i++) {
            double theta = (2.0 * Math.PI * i) / steps;
            float r = baseRadius * (1.0f + depth * (float) Math.cos(lobes * theta));
            float x = r * (float) Math.cos(theta);
            float y = r * (float) Math.sin(theta);
            if (i == 0) out.moveTo(x, y);
            else out.lineTo(x, y);
        }
        out.close();
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int blendDark(int color, float ratio) {
        int r = Math.round(Color.red(color) * ratio);
        int g = Math.round(Color.green(color) * ratio);
        int b = Math.round(Color.blue(color) * ratio);
        return Color.rgb(r, g, b);
    }
}
