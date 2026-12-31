package com.mgxarnab.pulsedial.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mgxarnab.pulsedial.data.DialerSettings;

public class AnswerEffectView extends View {

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int style = DialerSettings.ANSWER_ANIM_RIPPLE;
    private int accentColor = Color.parseColor("#34D399");
    private float progress = 0f;
    private boolean active = false;
    private ValueAnimator animator;

    public AnswerEffectView(Context context) {
        super(context);
        init();
    }

    public AnswerEffectView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AnswerEffectView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        ringPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStyle(Paint.Style.FILL);
    }

    public void play(int animStyle, int color) {
        if (animStyle == DialerSettings.ANSWER_ANIM_FADE) return;
        this.style = animStyle;
        this.accentColor = color;
        if (animator != null) animator.cancel();
        active = true;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(animStyle == DialerSettings.ANSWER_ANIM_FLASH ? 420L : 580L);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a -> {
            progress = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                active = false;
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (!active) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w * 0.5f;
        float cy = h * 0.80f;
        float maxR = (float) Math.hypot(w, h) * 0.85f;
        float inv = 1f - progress;

        if (style == DialerSettings.ANSWER_ANIM_RIPPLE) {
            ringPaint.setStrokeWidth((12f * inv + 2f) * getResources().getDisplayMetrics().density);
            ringPaint.setColor(withAlpha(accentColor, Math.round(inv * 210f)));
            canvas.drawCircle(cx, cy, maxR * progress, ringPaint);

            float p2 = Math.max(0f, progress - 0.14f) / 0.86f;
            if (p2 > 0f) {
                ringPaint.setStrokeWidth((7f * (1f - p2) + 1f) * getResources().getDisplayMetrics().density);
                ringPaint.setColor(withAlpha(Color.WHITE, Math.round((1f - p2) * 150f)));
                canvas.drawCircle(cx, cy, maxR * p2 * 0.9f, ringPaint);
            }
        } else if (style == DialerSettings.ANSWER_ANIM_FLASH) {
            int alpha = Math.round((float) Math.sin(progress * Math.PI) * 125f);
            fillPaint.setColor(withAlpha(accentColor, alpha));
            canvas.drawRect(0f, 0f, w, h, fillPaint);
        } else if (style == DialerSettings.ANSWER_ANIM_BLOOM) {
            fillPaint.setColor(withAlpha(accentColor, Math.round(inv * 140f)));
            canvas.drawCircle(cx, cy, maxR * progress * 0.72f, fillPaint);
        }
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }
}
