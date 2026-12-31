package com.mgxarnab.pulsedial.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;

import java.io.File;

public final class CardPaletteExtractor {

    public static class CardPalette {
        public final int accentColor;
        public final int onAccentColor;
        public final int atmosphereColor;

        public CardPalette(int accentColor, int onAccentColor, int atmosphereColor) {
            this.accentColor = accentColor;
            this.onAccentColor = onAccentColor;
            this.atmosphereColor = atmosphereColor;
        }
    }

    private static final int DEFAULT_ACCENT = Color.parseColor("#6CE5C2");
    private static final int DEFAULT_ON_ACCENT = Color.parseColor("#032E22");
    private static final int DEFAULT_ATMO = Color.parseColor("#1A102B");

    private CardPaletteExtractor() {}

    public static CardPalette defaultPalette() {
        return new CardPalette(DEFAULT_ACCENT, DEFAULT_ON_ACCENT, DEFAULT_ATMO);
    }

    public static CardPalette extractFromPath(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return defaultPalette();
        File f = new File(imagePath);
        if (!f.exists()) return defaultPalette();

        Bitmap thumb = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(imagePath, bounds);
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 96) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap small = BitmapFactory.decodeFile(imagePath, opts);
            if (small == null) return defaultPalette();

            thumb = Bitmap.createScaledBitmap(small, 28, 28, true);
            if (thumb != small) small.recycle();
            return extractFromBitmap(thumb);
        } catch (Exception ignored) {
            return defaultPalette();
        } finally {
            if (thumb != null && !thumb.isRecycled()) {
                thumb.recycle();
            }
        }
    }

    public static CardPalette extractFromBitmap(Bitmap bm) {
        if (bm == null || bm.isRecycled()) return defaultPalette();

        int w = bm.getWidth();
        int h = bm.getHeight();
        int[] pixels = new int[w * h];
        bm.getPixels(pixels, 0, w, 0, 0, w, h);

        float[] bucketWeight = new float[18];
        float[] bucketR = new float[18];
        float[] bucketG = new float[18];
        float[] bucketB = new float[18];
        float[] hsv = new float[3];

        long sumR = 0, sumG = 0, sumB = 0;
        int count = 0;

        for (int p : pixels) {
            int r = Color.red(p);
            int g = Color.green(p);
            int b = Color.blue(p);
            sumR += r;
            sumG += g;
            sumB += b;
            count++;

            Color.RGBToHSV(r, g, b, hsv);
            float sat = hsv[1];
            float val = hsv[2];
            if (sat < 0.18f || val < 0.18f) continue;

            int idx = Math.min(17, Math.max(0, (int) (hsv[0] / 20f)));
            float weight = sat * sat * (0.4f + 0.6f * val);
            bucketWeight[idx] += weight;
            bucketR[idx] += r * weight;
            bucketG[idx] += g * weight;
            bucketB[idx] += b * weight;
        }

        int bestIdx = -1;
        float bestW = 0f;
        for (int i = 0; i < 18; i++) {
            if (bucketWeight[i] > bestW) {
                bestW = bucketWeight[i];
                bestIdx = i;
            }
        }

        int accent;
        if (bestIdx >= 0 && bestW > 0.5f) {
            int r = Math.min(255, Math.round(bucketR[bestIdx] / bestW));
            int g = Math.min(255, Math.round(bucketG[bestIdx] / bestW));
            int b = Math.min(255, Math.round(bucketB[bestIdx] / bestW));
            Color.RGBToHSV(r, g, b, hsv);

            hsv[1] = Math.max(0.42f, Math.min(0.85f, hsv[1]));
            hsv[2] = Math.max(0.78f, Math.min(0.96f, hsv[2]));
            accent = Color.HSVToColor(hsv);
        } else {

            accent = Color.parseColor("#E2E8F0");
        }

        double lum = (0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent)) / 255.0;
        int onAccent = lum > 0.55 ? Color.parseColor("#0B0B12") : Color.WHITE;

        int avgR = count > 0 ? (int) (sumR / count) : 20;
        int avgG = count > 0 ? (int) (sumG / count) : 16;
        int avgB = count > 0 ? (int) (sumB / count) : 34;
        int atmo = Color.rgb(
                Math.round(avgR * 0.24f),
                Math.round(avgG * 0.24f),
                Math.round(avgB * 0.24f)
        );

        return new CardPalette(accent, onAccent, atmo);
    }
}
