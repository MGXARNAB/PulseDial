package com.mgxarnab.pulsedial.ui;

import android.view.MotionEvent;
import android.view.View;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.google.android.material.card.MaterialCardView;
import com.mgxarnab.pulsedial.R;

public final class SpringAnimHelper {

    private SpringAnimHelper() {}

    public static void attachExpressivePress(final View view, final float restCornerDp, final float pressedCornerDp) {
        final float density = view.getResources().getDisplayMetrics().density;
        final float restPx = restCornerDp * density;
        final float pressedPx = pressedCornerDp * density;

        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                animateScale(v, 0.94f, 820f, SpringForce.DAMPING_RATIO_NO_BOUNCY);
                morphCardCornerSpring(v, pressedPx, 720f, SpringForce.DAMPING_RATIO_NO_BOUNCY);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                animateScale(v, 1.0f, 540f, 0.66f);
                morphCardCornerSpring(v, restPx, 500f, 0.72f);
            }
            return false;
        });
    }

    public static void bounce(View view) {
        view.setScaleX(0.92f);
        view.setScaleY(0.92f);
        animateScale(view, 1.0f, 580f, 0.62f);
    }

    public static void animateScale(View view, float target, float stiffness, float damping) {
        retargetSpring(view, R.id.tag_scale_x_spring, DynamicAnimation.SCALE_X, target, stiffness, damping);
        retargetSpring(view, R.id.tag_scale_y_spring, DynamicAnimation.SCALE_Y, target, stiffness, damping);
    }

    public static void morphCardCornerSpring(final View view, float targetPx, float stiffness, float damping) {
        if (!(view instanceof MaterialCardView)) return;
        final MaterialCardView card = (MaterialCardView) view;
        Object oldAnim = card.getTag(R.id.tag_corner_spring);
        if (oldAnim instanceof SpringAnimation) {
            ((SpringAnimation) oldAnim).cancel();
        }
        float start = card.getRadius();
        if (Math.abs(start - targetPx) < 0.5f) {
            card.setRadius(targetPx);
            return;
        }
        SpringAnimation anim = new SpringAnimation(new FloatValueHolder(start));
        anim.setSpring(new SpringForce(targetPx).setStiffness(stiffness).setDampingRatio(damping));
        anim.addUpdateListener((a, value, velocity) -> card.setRadius(Math.max(0f, value)));
        card.setTag(R.id.tag_corner_spring, anim);
        anim.start();
    }

    public static void revealTab(View view) {
        float offset = 10f * view.getResources().getDisplayMetrics().density;
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(offset);
        view.animate().alpha(1f).setDuration(140L).start();
        retargetSpring(view, R.id.tag_trans_y_spring, DynamicAnimation.TRANSLATION_Y, 0f, 480f, 0.88f);
    }

    public static void springTranslationX(View view, float targetX) {
        retargetSpring(view, R.id.tag_trans_x_spring, DynamicAnimation.TRANSLATION_X, targetX, 500f, 0.78f);
    }

    public static void springTranslationY(View view, float targetY, float stiffness, float damping) {
        retargetSpring(view, R.id.tag_trans_y_spring, DynamicAnimation.TRANSLATION_Y, targetY, stiffness, damping);
    }

    public static void springShowHidePop(View view, boolean show) {
        view.animate().cancel();
        if (show) {
            if (view.getVisibility() != View.VISIBLE || view.getAlpha() < 0.99f) {
                view.setVisibility(View.VISIBLE);
                view.setScaleX(0.80f);
                view.setScaleY(0.80f);
                view.setAlpha(0f);
                view.animate().alpha(1f).setDuration(110L).start();
                animateScale(view, 1f, 560f, 0.72f);
            }
        } else {
            if (view.getVisibility() == View.VISIBLE) {
                view.animate().alpha(0f).scaleX(0.80f).scaleY(0.80f).setDuration(85L)
                        .withEndAction(() -> view.setVisibility(View.INVISIBLE))
                        .start();
            }
        }
    }

    public static void staggerChildren(android.view.ViewGroup container) {
        if (container == null) return;
        float offset = 8f * container.getResources().getDisplayMetrics().density;
        int visibleIdx = 0;
        for (int i = 0; i < container.getChildCount(); i++) {
            final View child = container.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(offset);
            long delay = Math.min(90L, visibleIdx * 16L);
            visibleIdx++;
            child.postDelayed(() -> {
                child.animate().alpha(1f).setDuration(125L).start();
                retargetSpring(child, R.id.tag_trans_y_spring, DynamicAnimation.TRANSLATION_Y, 0f, 520f, 0.86f);
            }, delay);
        }
    }

    private static void retargetSpring(
            View view,
            int tagId,
            DynamicAnimation.ViewProperty property,
            float target,
            float stiffness,
            float damping
    ) {
        Object existing = view.getTag(tagId);
        SpringAnimation anim;
        if (existing instanceof SpringAnimation) {
            anim = (SpringAnimation) existing;
            SpringForce force = anim.getSpring();
            if (force == null) {
                force = new SpringForce(target);
                anim.setSpring(force);
            }
            force.setStiffness(stiffness).setDampingRatio(damping);
            anim.animateToFinalPosition(target);
        } else {
            anim = new SpringAnimation(view, property, target);
            anim.getSpring().setStiffness(stiffness).setDampingRatio(damping);
            view.setTag(tagId, anim);
            anim.start();
        }
    }
}
