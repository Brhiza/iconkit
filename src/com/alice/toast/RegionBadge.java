package com.alice.toast;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Composites a restrained, brand-harmonized region badge (e.g. 京 / 沪 / 粤 / 桂)
 * onto the lower-right safe area of a base icon Bitmap without mutating the source.
 */
final class RegionBadge {
    private static final Typeface BADGE_TYPEFACE = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private RegionBadge() {}

    static Bitmap apply(Bitmap source, String badge) {
        if (source == null || source.isRecycled() || badge == null || badge.trim().isEmpty()) return source;
        String text = badge.trim();
        int w = Math.max(1, source.getWidth());
        int h = Math.max(1, source.getHeight());
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setDensity(source.getDensity());
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(source, 0f, 0f, null);

        int base = Math.min(w, h);
        boolean singleChar = text.codePointCount(0, text.length()) <= 1;
        float badgeH = base * 0.34f;
        float badgeW = singleChar ? badgeH : base * 0.48f;
        float margin = base * 0.048f;
        float right = w - margin;
        float bottom = h - margin;
        RectF rect = new RectF(right - badgeW, bottom - badgeH, right, bottom);
        float radius = badgeH * 0.34f;

        int[] palette = samplePalette(source);
        int fill = palette[0];
        int stroke = palette[1];
        int textColor = palette[2];

        // Subtle ambient contact shadow so the pill floats gently across light & dark wallpapers.
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(0x42000000);
        RectF shadowRect = new RectF(rect.left, rect.top + base * 0.012f, rect.right, rect.bottom + base * 0.016f);
        canvas.drawRoundRect(shadowRect, radius, radius, shadow);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(fill);
        bg.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(rect, radius, radius, bg);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(stroke);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1.2f, base * 0.017f));
        canvas.drawRoundRect(rect, radius, radius, border);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        tp.setColor(textColor);
        tp.setTypeface(BADGE_TYPEFACE);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(badgeH * (singleChar ? 0.66f : 0.51f));
        Paint.FontMetrics fm = tp.getFontMetrics();
        float baseline = rect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(text, rect.centerX(), baseline, tp);
        return out;
    }

    /** Returns {fillColor, strokeColor, textColor} harmonized with the icon's dominant brand hue. */
    private static int[] samplePalette(Bitmap source) {
        int w = source.getWidth();
        int h = source.getHeight();
        int step = Math.max(1, Math.min(w, h) / 24);
        double sumSin = 0.0, sumCos = 0.0, sumSat = 0.0, sumVal = 0.0;
        int chromatic = 0;
        int opaque = 0;
        float[] hsv = new float[3];
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int c = source.getPixel(x, y);
                if (Color.alpha(c) < 180) continue;
                opaque++;
                Color.colorToHSV(c, hsv);
                sumVal += hsv[2];
                if (hsv[1] >= 0.22f && hsv[2] >= 0.18f && hsv[2] <= 0.96f) {
                    double rad = Math.toRadians(hsv[0]);
                    sumSin += Math.sin(rad) * hsv[1];
                    sumCos += Math.cos(rad) * hsv[1];
                    sumSat += hsv[1];
                    chromatic++;
                }
            }
        }
        float avgVal = opaque > 0 ? (float) (sumVal / opaque) : 0.5f;
        if (chromatic >= 6 && (sumSin * sumSin + sumCos * sumCos) > 0.01) {
            double angle = Math.toDegrees(Math.atan2(sumSin, sumCos));
            if (angle < 0) angle += 360.0;
            float avgSat = (float) (sumSat / chromatic);
            float[] fillHsv = new float[]{(float) angle, clamp(avgSat * 0.85f, 0.36f, 0.72f), 0.30f};
            int fill = Color.HSVToColor(0xF5, fillHsv);
            float[] strokeHsv = new float[]{(float) angle, fillHsv[1] * 0.45f, 0.88f};
            int stroke = Color.HSVToColor(0x82, strokeHsv);
            return new int[]{fill, stroke, 0xFFFAFAFA};
        }
        // Dark/achromatic icon: use soft frosted light pill with deep slate text for calm legibility.
        if (avgVal < 0.42f) {
            return new int[]{0xF2EEF2F7, 0x80334155, 0xFF1E293B};
        }
        return new int[]{0xF21E293B, 0x82FFFFFF, 0xFFFAFAFA};
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
