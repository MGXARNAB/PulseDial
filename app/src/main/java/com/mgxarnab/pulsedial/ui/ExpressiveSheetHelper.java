package com.mgxarnab.pulsedial.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

public final class ExpressiveSheetHelper {

    public interface ToggleListener {
        void onChanged(boolean isChecked);
    }

    public interface IndexListener {
        void onSelected(int index);
    }

    public static class SheetFrame {
        public final BottomSheetDialog dialog;
        public final LinearLayout body;
        public final TextView subtitleView;

        SheetFrame(BottomSheetDialog dialog, LinearLayout body, TextView subtitleView) {
            this.dialog = dialog;
            this.body = body;
            this.subtitleView = subtitleView;
        }

        public void show() {
            try {
                Context ctx = dialog.getContext();
                if (ctx instanceof Activity) {
                    Activity a = (Activity) ctx;
                    if (a.isFinishing() || a.isDestroyed()) return;
                }
                dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
                dialog.getBehavior().setSkipCollapsed(true);
                SpringAnimHelper.staggerChildren(body);
                dialog.show();
            } catch (Exception ignored) {
            }
        }
    }

    private ExpressiveSheetHelper() {}

    public static SheetFrame create(Context context, int iconRes, String title, String subtitle) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_PulseDial_BottomSheet);
        View root = LayoutInflater.from(context).inflate(R.layout.sheet_expressive_base, null);
        dialog.setContentView(root);

        ImageView ivIcon = root.findViewById(R.id.ivSheetHeaderIcon);
        TextView tvTitle = root.findViewById(R.id.tvSheetTitle);
        TextView tvSub = root.findViewById(R.id.tvSheetSubtitle);
        LinearLayout body = root.findViewById(R.id.sheetBodyContainer);

        ivIcon.setImageResource(iconRes);
        tvTitle.setText(title);
        if (subtitle != null && !subtitle.trim().isEmpty()) {
            tvSub.setText(subtitle);
            tvSub.setVisibility(View.VISIBLE);
        }
        return new SheetFrame(dialog, body, tvSub);
    }

    public static int dp(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public static TextView addSectionLabel(LinearLayout parent, String text, int topMarginDp) {
        Context c = parent.getContext();
        TextView tv = new TextView(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topMarginDp);
        lp.bottomMargin = dp(c, 8);
        lp.leftMargin = dp(c, 4);
        tv.setLayoutParams(lp);
        tv.setText(text);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextColor(MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, Color.WHITE));
        parent.addView(tv);
        return tv;
    }

    public static MaterialCardView addToggleCard(
            LinearLayout parent,
            String title,
            String subtitle,
            boolean initialChecked,
            int pos,
            int total,
            ToggleListener listener
    ) {
        Context c = parent.getContext();
        MaterialCardView card = buildGroupedCard(c, pos, total, false);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 16), dp(c, 12), dp(c, 14), dp(c, 12));

        LinearLayout textCol = new LinearLayout(c);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(c, 12);
        textCol.setLayoutParams(colLp);

        TextView tvTitle = new TextView(c);
        tvTitle.setText(title);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(c);
            tvSub.setText(subtitle);
            tvSub.setTextSize(12f);
            tvSub.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            textCol.addView(tvSub);
        }

        MaterialSwitch sw = new MaterialSwitch(c);
        sw.setChecked(initialChecked);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            RichHapticEngine.perform(c, RichHapticEngine.STYLE_CLICK);
            if (listener != null) listener.onChanged(checked);
        });

        row.addView(textCol);
        row.addView(sw);
        card.addView(row);

        card.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        parent.addView(card);
        return card;
    }

    public static MaterialCardView addChoiceCard(
            LinearLayout parent,
            String title,
            String subtitle,
            boolean selected,
            int swatchColorOrZero,
            int iconResOrZero,
            int pos,
            int total,
            Runnable onClick
    ) {
        Context c = parent.getContext();
        MaterialCardView card = buildGroupedCard(c, pos, total, selected);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 16), dp(c, 13), dp(c, 14), dp(c, 13));

        if (swatchColorOrZero != 0) {
            View swatch = new View(c);
            int sz = dp(c, 26);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(sz, sz);
            slp.rightMargin = dp(c, 14);
            swatch.setLayoutParams(slp);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(swatchColorOrZero);
            gd.setStroke(dp(c, 1.5f), Color.parseColor("#44FFFFFF"));
            swatch.setBackground(gd);
            row.addView(swatch);
        } else if (iconResOrZero != 0) {
            ImageView iv = new ImageView(c);
            int sz = dp(c, 22);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
            ilp.rightMargin = dp(c, 14);
            iv.setLayoutParams(ilp);
            iv.setImageResource(iconResOrZero);
            int tint = selected
                    ? MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE)
                    : MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, Color.WHITE);
            iv.setImageTintList(ColorStateList.valueOf(tint));
            row.addView(iv);
        }

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(c);
        tvTitle.setText(title);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(selected
                ? MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE)
                : MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
        col.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(c);
            tvSub.setText(subtitle);
            tvSub.setTextSize(12f);
            tvSub.setAlpha(0.82f);
            tvSub.setTextColor(selected
                    ? MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE)
                    : MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            col.addView(tvSub);
        }
        row.addView(col);

        if (selected) {
            ImageView check = new ImageView(c);
            int cz = dp(c, 20);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cz, cz);
            clp.leftMargin = dp(c, 8);
            check.setLayoutParams(clp);
            check.setImageResource(R.drawable.ic_check);
            check.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE)));
            row.addView(check);
        }

        card.addView(row);
        card.setOnClickListener(v -> {
            RichHapticEngine.perform(c, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            if (onClick != null) onClick.run();
        });
        parent.addView(card);
        return card;
    }

    public static MaterialCardView addActionCard(
            LinearLayout parent,
            int iconRes,
            String title,
            String subtitle,
            int pos,
            int total,
            Runnable onClick
    ) {
        Context c = parent.getContext();
        MaterialCardView card = buildGroupedCard(c, pos, total, false);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 16), dp(c, 13), dp(c, 14), dp(c, 13));

        if (iconRes != 0) {
            ImageView iv = new ImageView(c);
            int sz = dp(c, 22);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
            ilp.rightMargin = dp(c, 14);
            iv.setLayoutParams(ilp);
            iv.setImageResource(iconRes);
            iv.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, Color.WHITE)));
            row.addView(iv);
        }

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(c);
        tvTitle.setText(title);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
        col.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(c);
            tvSub.setText(subtitle);
            tvSub.setTextSize(12f);
            tvSub.setMaxLines(2);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            tvSub.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            col.addView(tvSub);
        }
        row.addView(col);

        ImageView chev = new ImageView(c);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 18), dp(c, 18)));
        chev.setImageResource(R.drawable.ic_chevron_right);
        chev.setImageTintList(ColorStateList.valueOf(
                MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)));
        row.addView(chev);

        card.addView(row);
        card.setOnClickListener(v -> {
            RichHapticEngine.perform(c, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            if (onClick != null) onClick.run();
        });
        parent.addView(card);
        return card;
    }

    public static EditText addPillInput(
            LinearLayout parent,
            String hint,
            String initialValue,
            int inputType,
            int bottomMarginDp
    ) {
        Context c = parent.getContext();
        MaterialCardView wrap = new MaterialCardView(c);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.bottomMargin = dp(c, bottomMarginDp);
        wrap.setLayoutParams(wlp);
        wrap.setRadius(dp(c, 22));
        wrap.setCardElevation(0f);
        wrap.setCardBackgroundColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.DKGRAY));
        wrap.setStrokeWidth(dp(c, 1));
        wrap.setStrokeColor(ColorUtils.setAlphaComponent(
                MaterialColors.getColor(c, com.google.android.material.R.attr.colorOutlineVariant, Color.GRAY), 120));

        EditText et = new EditText(c);
        et.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        et.setBackground(null);
        et.setHint(hint);
        et.setText(initialValue == null ? "" : initialValue);
        et.setInputType(inputType);
        et.setTextSize(14.5f);
        et.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
        et.setHintTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
        et.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        wrap.addView(et);
        parent.addView(wrap);
        return et;
    }

    public static ChipGroup addChoiceChips(
            LinearLayout parent,
            String[] labels,
            int selectedIndex,
            IndexListener onSelected
    ) {
        Context c = parent.getContext();
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = dp(c, 10);
        scroll.setLayoutParams(slp);

        ChipGroup group = new ChipGroup(c);
        group.setSingleLine(true);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        group.setChipSpacingHorizontal(dp(c, 8));

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Chip chip = new Chip(c);
            chip.setId(View.generateViewId());
            chip.setText(labels[i]);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(false);
            chip.setChecked(i == selectedIndex);
            chip.setChipCornerRadius(dp(c, 18));
            chip.setOnClickListener(v -> {
                RichHapticEngine.perform(c, RichHapticEngine.STYLE_KEY_TICK);
                if (onSelected != null) onSelected.onSelected(idx);
            });
            group.addView(chip);
        }
        scroll.addView(group);
        parent.addView(scroll);
        return group;
    }

    public static MaterialButton addPillButton(
            LinearLayout parent,
            String label,
            int iconRes,
            boolean primary,
            int topMarginDp,
            Runnable onClick
    ) {
        Context c = parent.getContext();
        int styleAttr = primary
                ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonTonalStyle;
        MaterialButton btn = new MaterialButton(c, null, styleAttr);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 48));
        lp.topMargin = dp(c, topMarginDp);
        btn.setLayoutParams(lp);
        btn.setText(label);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setCornerRadius(dp(c, 24));
        if (iconRes != 0) btn.setIconResource(iconRes);
        btn.setOnClickListener(v -> {
            RichHapticEngine.perform(c, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            if (onClick != null) onClick.run();
        });
        parent.addView(btn);
        return btn;
    }

    public static MaterialCardView buildGroupedCard(Context c, int pos, int total, boolean highlighted) {
        MaterialCardView card = new MaterialCardView(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 2.5f);
        card.setLayoutParams(lp);
        card.setCardElevation(0f);
        card.setClickable(true);
        card.setFocusable(true);

        int bg = highlighted
                ? MaterialColors.getColor(c, com.google.android.material.R.attr.colorPrimaryContainer, Color.DKGRAY)
                : MaterialColors.getColor(c, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.DKGRAY);
        card.setCardBackgroundColor(bg);
        card.setStrokeWidth(0);
        ExpressiveShapeHelper.applyGroupedCorners(card, pos, total);
        return card;
    }

    public static void showSimpleChoiceSheet(
            Context context,
            int iconRes,
            String title,
            String subtitle,
            String[] labels,
            String[] subtitlesOrNull,
            int[] swatchesOrNull,
            int selectedIndex,
            IndexListener onSelected
    ) {
        SheetFrame frame = create(context, iconRes, title, subtitle);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            String sub = (subtitlesOrNull != null && i < subtitlesOrNull.length) ? subtitlesOrNull[i] : null;
            int swatch = (swatchesOrNull != null && i < swatchesOrNull.length) ? swatchesOrNull[i] : 0;
            addChoiceCard(frame.body, labels[i], sub, i == selectedIndex, swatch, 0, i, labels.length, () -> {
                frame.dialog.dismiss();
                if (onSelected != null) onSelected.onSelected(idx);
            });
        }
        frame.show();
    }

    public static void showTextInputSheet(
            Context context,
            int iconRes,
            String title,
            String subtitle,
            String hint,
            String initialValue,
            int inputType,
            String confirmLabel,
            java.util.function.Consumer<String> onConfirm
    ) {
        SheetFrame frame = create(context, iconRes, title, subtitle);
        EditText et = addPillInput(frame.body, hint, initialValue, inputType, 8);
        addPillButton(frame.body, confirmLabel, R.drawable.ic_check, true, 6, () -> {
            frame.dialog.dismiss();
            if (onConfirm != null) onConfirm.accept(et.getText().toString());
        });
        frame.show();
    }

    public interface SliderListener {
        void onValueChanged(float value);
    }

    public static Slider addSliderCard(
            LinearLayout parent,
            String titlePrefix,
            float valueFrom,
            float valueTo,
            float initialValue,
            String unitSuffix,
            int pos,
            int total,
            SliderListener listener
    ) {
        Context c = parent.getContext();
        MaterialCardView card = buildGroupedCard(c, pos, total, false);
        card.setClickable(false);
        card.setFocusable(false);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 8));

        float clamped = Math.max(valueFrom, Math.min(valueTo, initialValue));
        TextView tvTitle = new TextView(c);
        tvTitle.setText(String.format(java.util.Locale.US, "%s: %.2f%s", titlePrefix, clamped, unitSuffix));
        tvTitle.setTextSize(14f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.WHITE));
        col.addView(tvTitle);

        Slider slider = new Slider(c);
        slider.setValueFrom(valueFrom);
        slider.setValueTo(valueTo);
        slider.setValue(clamped);
        slider.addOnChangeListener((s, val, fromUser) -> {
            tvTitle.setText(String.format(java.util.Locale.US, "%s: %.2f%s", titlePrefix, val, unitSuffix));
            if (listener != null) listener.onValueChanged(val);
        });
        col.addView(slider);

        card.addView(col);
        parent.addView(card);
        return slider;
    }
}
