package com.mgxarnab.pulsedial.ui;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.ShapeAppearanceModel;

public final class ExpressiveShapeHelper {

    private static float cachedDensity = -1f;
    private static ShapeAppearanceModel singleShape;
    private static ShapeAppearanceModel topShape;
    private static ShapeAppearanceModel middleShape;
    private static ShapeAppearanceModel bottomShape;

    private ExpressiveShapeHelper() {}

    public static void applyGroupedCorners(MaterialCardView card, int position, int total) {
        float d = card.getResources().getDisplayMetrics().density;
        ensureCache(d);

        ShapeAppearanceModel model;
        if (total <= 1) {
            model = singleShape;
        } else if (position == 0) {
            model = topShape;
        } else if (position == total - 1) {
            model = bottomShape;
        } else {
            model = middleShape;
        }
        if (card.getShapeAppearanceModel() != model) {
            card.setShapeAppearanceModel(model);
        }
    }

    private static void ensureCache(float d) {
        if (cachedDensity == d && singleShape != null) return;
        cachedDensity = d;
        float outer = 22f * d;
        float inner = 6f * d;
        singleShape = build(outer, outer, outer, outer);
        topShape = build(outer, outer, inner, inner);
        middleShape = build(inner, inner, inner, inner);
        bottomShape = build(inner, inner, outer, outer);
    }

    private static ShapeAppearanceModel build(float tl, float tr, float bl, float br) {
        return ShapeAppearanceModel.builder()
                .setTopLeftCorner(CornerFamily.ROUNDED, tl)
                .setTopRightCorner(CornerFamily.ROUNDED, tr)
                .setBottomLeftCorner(CornerFamily.ROUNDED, bl)
                .setBottomRightCorner(CornerFamily.ROUNDED, br)
                .build();
    }
}
