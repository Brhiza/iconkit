package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** Immutable adjustable icon backdrop shared across Compose previews, picker, APK, and theme exports. */
final class IconBackdrop {
    static final int STYLE_NONE = 0;
    static final int STYLE_WHITE = 1;
    static final int STYLE_SOFT = 2;
    static final int STYLE_DARK = 3;
    static final int STYLE_TINT = 4;

    static final int MIN_CORNER = 0, MAX_CORNER = 50, DEFAULT_CORNER = 26;
    static final int MIN_ICON_SCALE = 52, MAX_ICON_SCALE = 86, DEFAULT_ICON_SCALE = 68;
    static final int MIN_INSET = 0, MAX_INSET = 14, DEFAULT_INSET = 6;

    static final IconBackdrop NONE = new IconBackdrop(STYLE_NONE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop WHITE_CARD = new IconBackdrop(STYLE_WHITE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop SOFT_CARD = new IconBackdrop(STYLE_SOFT, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop DARK_CARD = new IconBackdrop(STYLE_DARK, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop TINT_CARD = new IconBackdrop(STYLE_TINT, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);

    private static final int FALLBACK_TINT = 0xFF8EA4C2;

    final int style, corner, iconScale, outerInset;
    final boolean official, local;

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local) {
        this.style = limit(style, STYLE_NONE, STYLE_TINT);
        this.corner = limit(corner, MIN_CORNER, MAX_CORNER);
        this.iconScale = limit(iconScale, MIN_ICON_SCALE, MAX_ICON_SCALE);
        this.outerInset = limit(outerInset, MIN_INSET, MAX_INSET);
        this.official = official;
        this.local = local;
    }

    private static int limit(int n, int lo, int hi) { return Math.max(lo, Math.min(hi, n)); }

    boolean isEnabled() { return style != STYLE_NONE; }

    float iconScaleFactor() { return iconScale / 100f; }

    boolean applies(String key) {
        return isEnabled() && key != null && (key.startsWith("t/") || key.startsWith("r/")
                || (official && key.startsWith("s/"))
                || (local && key.startsWith("u/")));
    }

    String styleName() {
        switch (style) {
            case STYLE_WHITE: return "纯白";
            case STYLE_SOFT: return "柔灰";
            case STYLE_DARK: return "暗黑";
            case STYLE_TINT: return "柔彩";
            case STYLE_NONE:
            default: return "无底板";
        }
    }

    String shortTag() {
        return isEnabled() ? styleName() + "底板" : "无底板";
    }

    String cornerLabel() {
        if (corner >= 48) return "正圆";
        if (corner == 0) return "直角";
        return "圆角 " + corner + "%";
    }

    String summary() {
        if (!isEnabled()) return "关闭";
        return styleName() + "底板 · " + cornerLabel() + " · 图标 " + iconScale + "%";
    }

    static IconBackdrop load(SharedPreferences p) {
        return new IconBackdrop(
            p.getInt("backdrop_style", STYLE_NONE),
            p.getInt("backdrop_corner", DEFAULT_CORNER),
            p.getInt("backdrop_icon_scale", DEFAULT_ICON_SCALE),
            p.getInt("backdrop_inset", DEFAULT_INSET),
            p.getBoolean("backdrop_official", false),
            p.getBoolean("backdrop_local", false)
        );
    }

    void save(SharedPreferences p) {
        p.edit()
            .putInt("backdrop_style", style)
            .putInt("backdrop_corner", corner)
            .putInt("backdrop_icon_scale", iconScale)
            .putInt("backdrop_inset", outerInset)
            .putBoolean("backdrop_official", official)
            .putBoolean("backdrop_local", local)
            .apply();
    }

    static int extractTintColor(Bitmap source) {
        if (source == null || source.isRecycled()) return FALLBACK_TINT;
        int w = source.getWidth(), h = source.getHeight();
        if (w <= 0 || h <= 0) return FALLBACK_TINT;
        long sumR = 0, sumG = 0, sumB = 0, totalWeight = 0;
        for (int row = 0; row < 10; row++) {
            int y = Math.min(h - 1, (int) ((row + 0.5f) * h / 10f));
            for (int col = 0; col < 10; col++) {
                int x = Math.min(w - 1, (int) ((col + 0.5f) * w / 10f));
                int pixel = source.getPixel(x, y);
                if (Color.alpha(pixel) < 96) continue;
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                int weight = (max - min) + 16;
                sumR += (long) r * weight;
                sumG += (long) g * weight;
                sumB += (long) b * weight;
                totalWeight += weight;
            }
        }
        if (totalWeight == 0) return FALLBACK_TINT;
        int avgR = (int) (sumR / totalWeight);
        int avgG = (int) (sumG / totalWeight);
        int avgB = (int) (sumB / totalWeight);
        int max = Math.max(avgR, Math.max(avgG, avgB));
        int min = Math.min(avgR, Math.min(avgG, avgB));
        if (max - min < 18) return FALLBACK_TINT;
        return Color.rgb(avgR, avgG, avgB);
    }

    private static int mixRgb(int baseColor, int tintColor, float ratio, int alpha) {
        int r = Math.round(Color.red(baseColor) * (1f - ratio) + Color.red(tintColor) * ratio);
        int g = Math.round(Color.green(baseColor) * (1f - ratio) + Color.green(tintColor) * ratio);
        int b = Math.round(Color.blue(baseColor) * (1f - ratio) + Color.blue(tintColor) * ratio);
        return Color.argb(alpha, r, g, b);
    }

    /** Returns {topColor, bottomColor, strokeColor}. */
    static int[] paletteColors(int style, int tintRgb) {
        switch (style) {
            case STYLE_WHITE:
                return new int[]{0xFFFFFFFF, 0xFFF8F9FC, 0x1A182233};
            case STYLE_SOFT:
                return new int[]{0xFFF5F7FB, 0xFFE6ECF5, 0x1E182233};
            case STYLE_DARK:
                return new int[]{0xFF262D3B, 0xFF171C26, 0x28FFFFFF};
            case STYLE_TINT:
                return new int[]{
                    mixRgb(0xFFFFFFFF, tintRgb, 0.11f, 0xFF),
                    mixRgb(0xFFFFFFFF, tintRgb, 0.22f, 0xFF),
                    mixRgb(0xFF000000, tintRgb, 0.72f, 0x24)
                };
            case STYLE_NONE:
            default:
                return new int[]{0, 0, 0};
        }
    }

    static RectF cardRect(RectF bounds, IconBackdrop b) {
        float side = Math.min(bounds.width(), bounds.height());
        float inset = side * (b.outerInset / 100f);
        float cardSide = Math.max(1f, side - inset * 2f);
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        return new RectF(cx - cardSide / 2f, cy - cardSide / 2f, cx + cardSide / 2f, cy + cardSide / 2f);
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint) {
        RectF card = cardRect(bounds, b);
        float radius = card.width() * (b.corner / 100f);
        int tint = b.style == STYLE_TINT ? extractTintColor(source) : FALLBACK_TINT;
        int[] pal = paletteColors(b.style, tint);

        Path clipPath = new Path();
        clipPath.addRoundRect(card, radius, radius, Path.Direction.CW);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(
            card.left, card.top, card.left, card.bottom,
            pal[0], pal[1], Shader.TileMode.CLAMP
        ));
        canvas.drawPath(clipPath, bgPaint);

        ColorFilter prevFilter = fgPaint.getColorFilter();
        fgPaint.setColorFilter(tone == null ? null : tone.filter);
        canvas.save();
        canvas.clipPath(clipPath);
        float fit = Math.min(card.width() / source.getWidth(), card.height() / source.getHeight());
        float scale = fit * b.iconScaleFactor() * (tone == null ? 1f : tone.scaleFactor());
        float hw = source.getWidth() * scale / 2f;
        float hh = source.getHeight() * scale / 2f;
        canvas.drawBitmap(source, null,
            new RectF(card.centerX() - hw, card.centerY() - hh, card.centerX() + hw, card.centerY() + hh),
            fgPaint);
        canvas.restore();
        fgPaint.setColorFilter(prevFilter);

        float strokeW = Math.max(1f, card.width() / 160f);
        RectF strokeRect = new RectF(card);
        strokeRect.inset(strokeW / 2f, strokeW / 2f);
        float strokeRadius = Math.max(0f, radius - strokeW / 2f);
        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(strokeW);
        strokePaint.setColor(pal[2]);
        canvas.drawRoundRect(strokeRect, strokeRadius, strokeRadius, strokePaint);
    }
}
