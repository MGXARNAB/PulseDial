package com.mgxarnab.pulsedial.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.AppExecutors;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

import java.io.InputStream;

public final class AboutSheetHelper {

    private static final String URL_INSTAGRAM = "https://instagram.com/aosp_arnab";
    private static final String URL_GITHUB = "https://github.com/MGXARNAB";
    private static final String URL_SECURE_DIALER = "https://github.com/Secure-Phone-apps/Secure-Dialer";
    private static final String URL_FOSSIFY_PHONE = "https://github.com/FossifyOrg/Phone";

    private static Bitmap cachedAssetAvatar = null;
    private static boolean assetChecked = false;

    private AboutSheetHelper() {}

    public static void show(Context context) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_PulseDial_BottomSheet);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_about, null);
        dialog.setContentView(view);

        ImageView ivAvatar = view.findViewById(R.id.ivDeveloperAvatar);
        TextView tvFallback = view.findViewById(R.id.tvAvatarFallback);
        View cardInsta = view.findViewById(R.id.cardAboutInstagram);
        View cardGithub = view.findViewById(R.id.cardAboutGithub);
        MaterialCardView cardSecureDialer = view.findViewById(R.id.cardCreditSecureDialer);
        MaterialCardView cardFossifyPhone = view.findViewById(R.id.cardCreditFossifyPhone);

        ExpressiveShapeHelper.applyGroupedCorners(cardSecureDialer, 0, 2);
        ExpressiveShapeHelper.applyGroupedCorners(cardFossifyPhone, 1, 2);

        SpringAnimHelper.attachExpressivePress(cardInsta, 20f, 13f);
        SpringAnimHelper.attachExpressivePress(cardGithub, 20f, 13f);

        cardInsta.setOnClickListener(v -> {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            openUrl(context, URL_INSTAGRAM);
        });
        cardGithub.setOnClickListener(v -> {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            openUrl(context, URL_GITHUB);
        });
        cardSecureDialer.setOnClickListener(v -> {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            openUrl(context, URL_SECURE_DIALER);
        });
        cardFossifyPhone.setOnClickListener(v -> {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            SpringAnimHelper.bounce(v);
            openUrl(context, URL_FOSSIFY_PHONE);
        });

        if (assetChecked) {
            applyAvatar(ivAvatar, tvFallback, cachedAssetAvatar);
        } else {
            AppExecutors.io(() -> {
                Bitmap loaded = loadBundledAvatar(context.getApplicationContext());
                cachedAssetAvatar = loaded;
                assetChecked = true;
                AppExecutors.main(() -> {
                    if (dialog.isShowing()) {
                        applyAvatar(ivAvatar, tvFallback, loaded);
                    }
                });
            });
        }

        View content = view.findViewById(R.id.aboutSheetContent);
        if (content instanceof ViewGroup) {
            SpringAnimHelper.staggerChildren((ViewGroup) content);
        }
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.show();
    }

    private static void applyAvatar(ImageView ivAvatar, TextView tvFallback, Bitmap bm) {
        if (bm != null && !bm.isRecycled()) {
            ivAvatar.setImageBitmap(bm);
            ivAvatar.setVisibility(View.VISIBLE);
            tvFallback.setVisibility(View.GONE);
        } else {
            ivAvatar.setVisibility(View.GONE);
            tvFallback.setVisibility(View.VISIBLE);
        }
    }

    private static Bitmap loadBundledAvatar(Context context) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = context.getAssets().open("avatar.png")) {
                BitmapFactory.decodeStream(is, null, bounds);
            }
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 256) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            try (InputStream is = context.getAssets().open("avatar.png")) {
                return BitmapFactory.decodeStream(is, null, opts);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void openUrl(Context context, String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }
}
