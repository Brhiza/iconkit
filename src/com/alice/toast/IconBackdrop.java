package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Arrays;

/** Immutable adjustable icon backdrop shared across Compose previews, picker, APK, and theme exports. */
final class IconBackdrop {
    static final int STYLE_NONE = 0;
    private static final int LEGACY_STYLE_WHITE = 1;
    private static final int LEGACY_STYLE_SOFT = 2;
    static final int STYLE_DARK = 3;
    private static final int LEGACY_STYLE_TINT = 4;
    static final int STYLE_BRAND = 5;
    static final int STYLE_LIQUID_GLASS = 6;
    private static final int LEGACY_STYLE_CLEAR_GLASS = 7;

    static final int FG_AUTO = 0;
    static final int FG_ORIGINAL = 1;
    static final int FG_FROSTED_WHITE = 2;
    static final int FG_TINTED_GLASS = 3;
    static final int FG_MONO_WHITE = 4;
    static final int FG_MONO_CHARCOAL = 5;

    static final int GLASS_TINT_CLEAR = 0;
    static final int GLASS_TINT_ICE = 1;
    static final int GLASS_TINT_SMOKE = 2;
    static final int GLASS_TINT_BRAND = 3;
    static final int GLASS_TINT_CUSTOM = 4;
    static final int MIN_FILL = 0, MAX_FILL = 100;

    static final int DEFAULT_LIGHT_ANGLE = 315;
    static final int MIN_RIM_WIDTH = 20, MAX_RIM_WIDTH = 200, DEFAULT_RIM_WIDTH = 100;
    static final int MIN_FG_OPACITY = 25, MAX_FG_OPACITY = 100, DEFAULT_FG_OPACITY = 100;
    static final int DEFAULT_FG_TINT = 50;

    static final int BRAND_MODE_MIX = 0;
    static final int BRAND_MODE_ALL = 1;
    static final int BRAND_MODE_CUSTOM = 2;
    static final int BRAND_MODE_WHITE = 3;
    static final int BRAND_MODE_TINT = 4;
    static final int DEFAULT_CUSTOM_COLOR = 0xFF3B6DF6;

    static final int MIN_CORNER = 0, MAX_CORNER = 50, DEFAULT_CORNER = 26;
    static final int MIN_ICON_SCALE = 52, MAX_ICON_SCALE = 86, DEFAULT_ICON_SCALE = 68;
    static final int MIN_INSET = 0, MAX_INSET = 14, DEFAULT_INSET = 6;

    static final IconBackdrop NONE = new IconBackdrop(STYLE_NONE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop OBSIDIAN_ROUND = new IconBackdrop(STYLE_DARK, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_ORIGINAL, defaultRim(STYLE_DARK), false);
    static final IconBackdrop OBSIDIAN_SQUIRCLE = new IconBackdrop(STYLE_DARK, 23, 65, DEFAULT_INSET,
            false, false, FG_ORIGINAL, 92, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 28, 0, 24, 0, 125, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 58, 88);
    static final IconBackdrop OBSIDIAN_MONO = new IconBackdrop(STYLE_DARK, 23, 64, DEFAULT_INSET,
            false, false, FG_MONO_WHITE, 88, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 26, 0, 24, 0, 120, 96, DEFAULT_FG_TINT, 45, 24);
    static final IconBackdrop LIGHT_ADAPTIVE = new IconBackdrop(STYLE_BRAND, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_AUTO, defaultRim(STYLE_BRAND), false);
    static final IconBackdrop CERAMIC_SQUIRCLE = new IconBackdrop(STYLE_BRAND, 24, 66, DEFAULT_INSET,
            false, false, FG_ORIGINAL, 30, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_WHITE, DEFAULT_CUSTOM_COLOR,
            98, 32, 14, 38, 0, DEFAULT_RIM_WIDTH, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 18, 0);
    static final IconBackdrop PASTEL_SQUIRCLE = new IconBackdrop(STYLE_BRAND, 24, 66, DEFAULT_INSET,
            false, false, FG_ORIGINAL, 28, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_TINT, DEFAULT_CUSTOM_COLOR,
            94, 40, 16, 36, 0, DEFAULT_RIM_WIDTH, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 18, 0);
    static final IconBackdrop HYPER_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_FROSTED_WHITE, 92, true);
    static final IconBackdrop CLEAR_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_ORIGINAL, 84, true, GLASS_TINT_CLEAR, 8, 32, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 52, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 42, 0);
    static final IconBackdrop SMOKE_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_FROSTED_WHITE, 82, true, GLASS_TINT_SMOKE, 48, 24, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 48, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 55, 0);

    private static final int CERAMIC_BOTTOM = 0xFFEFF3F8;
    private static final int FALLBACK_TINT = 0xFF8EA4C2;
    private static final int CHARCOAL = 0xFF171A20;

    final int style, corner, iconScale, outerInset, fgStyle, rim;
    final int glassTint, fillOpacity, chromatic, brandMode, customColor;
    final int plateLightness, plateGradient, innerGlow, shadow;
    final int lightAngle, rimWidth, fgOpacity, fgTint, fgShadow, ambientGlow;
    final boolean official, local, squircle;

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local) {
        this(style, corner, iconScale, outerInset, official, local,
                defaultForeground(style), defaultRim(style), isGlass(style));
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int fgStyle, int rim, boolean squircle) {
        this(style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
                style == STYLE_LIQUID_GLASS ? GLASS_TINT_ICE : GLASS_TINT_CLEAR,
                style == STYLE_LIQUID_GLASS ? 18 : 0,
                style == STYLE_LIQUID_GLASS ? 42 : 0,
                BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR, defaultLightness(style), defaultGradient(style),
                defaultInnerGlow(style), defaultShadow(style));
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int fgStyle, int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow) {
        this(style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
                glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient,
                innerGlow, shadow, defaultLightAngle(style), DEFAULT_RIM_WIDTH, DEFAULT_FG_OPACITY,
                DEFAULT_FG_TINT, defaultFgShadow(style));
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int fgStyle, int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int fgOpacity, int fgTint, int fgShadow) {
        this(style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
                glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient,
                innerGlow, shadow, lightAngle, rimWidth, fgOpacity, fgTint, fgShadow, 0);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int fgStyle, int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int fgOpacity, int fgTint, int fgShadow, int ambientGlow) {
        this.style = normalizeStyle(style);
        this.corner = limit(corner, MIN_CORNER, MAX_CORNER);
        this.iconScale = limit(iconScale, MIN_ICON_SCALE, MAX_ICON_SCALE);
        this.outerInset = limit(outerInset, MIN_INSET, MAX_INSET);
        this.official = official;
        this.local = local;
        this.fgStyle = limit(fgStyle, FG_AUTO, FG_MONO_CHARCOAL);
        this.rim = limit(rim, 0, 100);
        this.squircle = squircle;
        this.glassTint = limit(glassTint, GLASS_TINT_CLEAR, GLASS_TINT_CUSTOM);
        this.fillOpacity = limit(fillOpacity, MIN_FILL, MAX_FILL);
        this.chromatic = limit(chromatic, 0, 100);
        this.brandMode = limit(brandMode, BRAND_MODE_MIX, BRAND_MODE_TINT);
        this.customColor = withAlpha(customColor, 255);
        this.plateLightness = limit(plateLightness, 0, 100);
        this.plateGradient = limit(plateGradient, 0, 100);
        this.innerGlow = limit(innerGlow, 0, 100);
        this.shadow = limit(shadow, 0, 100);
        this.lightAngle = ((lightAngle % 360) + 360) % 360;
        this.rimWidth = limit(rimWidth, MIN_RIM_WIDTH, MAX_RIM_WIDTH);
        this.fgOpacity = limit(fgOpacity, MIN_FG_OPACITY, MAX_FG_OPACITY);
        this.fgTint = limit(fgTint, 0, 100);
        this.fgShadow = limit(fgShadow, 0, 100);
        this.ambientGlow = limit(ambientGlow, 0, 100);
    }

    private static int normalizeStyle(int rawStyle) {
        switch (rawStyle) {
            case STYLE_DARK:
            case STYLE_BRAND:
            case STYLE_LIQUID_GLASS:
                return rawStyle;
            case LEGACY_STYLE_WHITE:
            case LEGACY_STYLE_SOFT:
            case LEGACY_STYLE_TINT:
                return STYLE_BRAND;
            case LEGACY_STYLE_CLEAR_GLASS:
                return STYLE_LIQUID_GLASS;
            default:
                return STYLE_NONE;
        }
    }

    private static boolean isGlass(int style) {
        return style == STYLE_LIQUID_GLASS;
    }

    boolean isGlass() { return isGlass(style); }

    private static int defaultForeground(int style) {
        return style == STYLE_BRAND || style == STYLE_LIQUID_GLASS ? FG_AUTO : FG_ORIGINAL;
    }

    static int defaultRim(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 88;
            case STYLE_BRAND: return 24;
            default: return 30;
        }
    }

    private static int defaultLightness(int style) {
        switch (style) {
            case STYLE_DARK: return 14;
            case STYLE_BRAND: return 96;
            default: return 50;
        }
    }

    private static int defaultGradient(int style) {
        switch (style) {
            case STYLE_DARK: return 58;
            case STYLE_BRAND: return 42;
            default: return 50;
        }
    }

    private static int defaultInnerGlow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 62;
            case STYLE_DARK: return 20;
            case STYLE_BRAND: return 16;
            default: return 0;
        }
    }

    private static int defaultShadow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 48;
            case STYLE_DARK: return 60;
            case STYLE_BRAND: return 42;
            case STYLE_NONE: return 0;
            default: return 40;
        }
    }

    static int defaultLightAngle(int style) {
        return style == STYLE_LIQUID_GLASS ? DEFAULT_LIGHT_ANGLE : 0;
    }

    static int defaultFgShadow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 65;
            case STYLE_BRAND: return 35;
            default: return 0;
        }
    }

    static IconBackdrop defaultPresetFor(int style) {
        switch (normalizeStyle(style)) {
            case STYLE_DARK: return OBSIDIAN_ROUND;
            case STYLE_BRAND: return LIGHT_ADAPTIVE;
            case STYLE_LIQUID_GLASS: return HYPER_GLASS;
            default: return NONE;
        }
    }

    String cacheKey() {
        return style + ":" + corner + ":" + iconScale + ":" + outerInset
                + ":" + official + ":" + local + ":" + fgStyle + ":" + rim + ":" + squircle
                + ":" + glassTint + ":" + fillOpacity + ":" + chromatic + ":" + brandMode + ":" + customColor
                + ":" + plateLightness + ":" + plateGradient + ":" + innerGlow + ":" + shadow
                + ":" + lightAngle + ":" + rimWidth + ":" + fgOpacity + ":" + fgTint + ":" + fgShadow
                + ":" + ambientGlow;
    }

    boolean matchesPreset(IconBackdrop other) {
        if (other == null) return false;
        return style == other.style && corner == other.corner && iconScale == other.iconScale
                && outerInset == other.outerInset && fgStyle == other.fgStyle && rim == other.rim
                && squircle == other.squircle && glassTint == other.glassTint
                && fillOpacity == other.fillOpacity && chromatic == other.chromatic
                && brandMode == other.brandMode && customColor == other.customColor
                && plateLightness == other.plateLightness && plateGradient == other.plateGradient
                && innerGlow == other.innerGlow && shadow == other.shadow
                && lightAngle == other.lightAngle && rimWidth == other.rimWidth
                && fgOpacity == other.fgOpacity && fgTint == other.fgTint
                && fgShadow == other.fgShadow && ambientGlow == other.ambientGlow;
    }

    private static int limit(int n, int lo, int hi) { return Math.max(lo, Math.min(hi, n)); }

    boolean isEnabled() { return style != STYLE_NONE; }

    boolean needsDarkPreview() {
        return isEnabled() && style == STYLE_LIQUID_GLASS;
    }

    float iconScaleFactor() { return iconScale / 100f; }

    boolean applies(String key) {
        return Product.BACKDROP && isEnabled() && key != null && (key.startsWith("t/") || key.startsWith("r/")
                || (Product.SMARTISAN && official && key.startsWith("s/"))
                || (local && key.startsWith("u/")));
    }

    String styleName() {
        switch (style) {
            case STYLE_DARK: return ambientGlow > 0 && squircle && corner < 48 ? "黑曜" : "曜石暗";
            case STYLE_BRAND:
                switch (brandMode) {
                    case BRAND_MODE_WHITE: return plateLightness <= 88 ? "柔灰" : "纯白";
                    case BRAND_MODE_TINT: return "柔彩";
                    case BRAND_MODE_ALL: return "全彩";
                    case BRAND_MODE_CUSTOM: return "自选色";
                    default: return "浅混搭";
                }
            case STYLE_LIQUID_GLASS: return "液态玻璃";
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
        return (squircle ? "超椭圆 " : "圆角 ") + corner + "%";
    }

    String summary() {
        if (!isEnabled()) return "关闭";
        return styleName() + "底板 · " + cornerLabel() + " · 图标 " + iconScale + "%";
    }

    static IconBackdrop load(SharedPreferences p) {
        if (!Product.BACKDROP) return NONE;
        if (!p.contains("backdrop_style")) return "glass".equals(Product.STYLE) ? HYPER_GLASS : NONE;
        int rawStyle = p.getInt("backdrop_style", STYLE_NONE);
        int style = normalizeStyle(rawStyle);
        IconBackdrop defaults = defaultPresetFor(style);
        int fgStyle = p.getInt("backdrop_fg_style", defaultForeground(style));
        int rim = p.getInt("backdrop_rim", defaultRim(style));
        int glassTint = p.getInt("backdrop_glass_tint", defaults.glassTint);
        int fillOpacity = p.getInt("backdrop_fill_opacity", defaults.fillOpacity);
        int chromatic = p.getInt("backdrop_chromatic", defaults.chromatic);
        int brandMode = p.getInt("backdrop_brand_mode", defaults.brandMode);
        int plateLightness = p.getInt("backdrop_plate_lightness", defaults.plateLightness);
        if (rawStyle == LEGACY_STYLE_WHITE) {
            brandMode = BRAND_MODE_WHITE;
            plateLightness = 96;
            fgStyle = FG_ORIGINAL;
        } else if (rawStyle == LEGACY_STYLE_SOFT) {
            brandMode = BRAND_MODE_WHITE;
            plateLightness = 88;
            fgStyle = FG_ORIGINAL;
        } else if (rawStyle == LEGACY_STYLE_TINT) {
            brandMode = BRAND_MODE_TINT;
            fgStyle = FG_ORIGINAL;
        } else if (rawStyle == LEGACY_STYLE_CLEAR_GLASS) {
            glassTint = GLASS_TINT_CLEAR;
            fillOpacity = 5;
            chromatic = 26;
            fgStyle = FG_ORIGINAL;
            rim = 78;
        }
        return new IconBackdrop(
            style,
            p.getInt("backdrop_corner", DEFAULT_CORNER),
            p.getInt("backdrop_icon_scale", DEFAULT_ICON_SCALE),
            p.getInt("backdrop_inset", DEFAULT_INSET),
            p.getBoolean("backdrop_official", false),
            p.getBoolean("backdrop_local", false),
            fgStyle,
            rim,
            p.getBoolean("backdrop_squircle", isGlass(style)),
            glassTint,
            fillOpacity,
            chromatic,
            brandMode,
            p.getInt("backdrop_custom_color", defaults.customColor),
            plateLightness,
            p.getInt("backdrop_plate_gradient", defaults.plateGradient),
            p.getInt("backdrop_inner_glow", defaults.innerGlow),
            p.getInt("backdrop_shadow", defaults.shadow),
            p.getInt("backdrop_light_angle", defaults.lightAngle),
            p.getInt("backdrop_rim_width", defaults.rimWidth),
            p.getInt("backdrop_fg_opacity", defaults.fgOpacity),
            p.getInt("backdrop_fg_tint", defaults.fgTint),
            p.getInt("backdrop_fg_shadow", defaults.fgShadow),
            p.getInt("backdrop_ambient_glow", defaults.ambientGlow)
        );
    }

    void save(SharedPreferences p) {
        if (!Product.BACKDROP) return;
        p.edit()
            .putInt("backdrop_style", style)
            .putInt("backdrop_corner", corner)
            .putInt("backdrop_icon_scale", iconScale)
            .putInt("backdrop_inset", outerInset)
            .putBoolean("backdrop_official", official)
            .putBoolean("backdrop_local", local)
            .putInt("backdrop_fg_style", fgStyle)
            .putInt("backdrop_rim", rim)
            .putBoolean("backdrop_squircle", squircle)
            .putInt("backdrop_glass_tint", glassTint)
            .putInt("backdrop_fill_opacity", fillOpacity)
            .putInt("backdrop_chromatic", chromatic)
            .putInt("backdrop_brand_mode", brandMode)
            .putInt("backdrop_custom_color", customColor)
            .putInt("backdrop_plate_lightness", plateLightness)
            .putInt("backdrop_plate_gradient", plateGradient)
            .putInt("backdrop_inner_glow", innerGlow)
            .putInt("backdrop_shadow", shadow)
            .putInt("backdrop_light_angle", lightAngle)
            .putInt("backdrop_rim_width", rimWidth)
            .putInt("backdrop_fg_opacity", fgOpacity)
            .putInt("backdrop_fg_tint", fgTint)
            .putInt("backdrop_fg_shadow", fgShadow)
            .putInt("backdrop_ambient_glow", ambientGlow)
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

    private static int boostGlowColor(int rawTint) {
        int r = Color.red(rawTint), g = Color.green(rawTint), b = Color.blue(rawTint);
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        if (max - min < 18) return 0xFF8CA8D2;
        float[] hsv = new float[3];
        Color.colorToHSV(rawTint, hsv);
        hsv[1] = Math.max(0.75f, Math.min(1f, hsv[1] * 1.15f));
        hsv[2] = 0.92f;
        return Color.HSVToColor(hsv);
    }

    private static void drawAmbientGlowLayer(Canvas canvas, Bitmap drawn, RectF dest, float blurRadius,
                                             int color, int peakAlpha) {
        if (peakAlpha <= 0) return;
        Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blurPaint.setMaskFilter(new BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL));
        int[] offset = new int[2];
        Bitmap alphaMask = drawn.extractAlpha(blurPaint, offset);
        if (alphaMask == null) return;
        try {
            float sx = dest.width() / Math.max(1f, drawn.getWidth());
            float sy = dest.height() / Math.max(1f, drawn.getHeight());
            RectF glowDest = new RectF(
                    dest.left + offset[0] * sx,
                    dest.top + offset[1] * sy,
                    dest.left + (offset[0] + alphaMask.getWidth()) * sx,
                    dest.top + (offset[1] + alphaMask.getHeight()) * sy);
            Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            glowPaint.setColor(withAlpha(color, limit(peakAlpha, 0, 255)));
            canvas.drawBitmap(alphaMask, null, glowDest, glowPaint);
        } finally {
            alphaMask.recycle();
        }
    }

    private static int mixRgb(int baseColor, int tintColor, float ratio, int alpha) {
        int r = Math.round(Color.red(baseColor) * (1f - ratio) + Color.red(tintColor) * ratio);
        int g = Math.round(Color.green(baseColor) * (1f - ratio) + Color.green(tintColor) * ratio);
        int b = Math.round(Color.blue(baseColor) * (1f - ratio) + Color.blue(tintColor) * ratio);
        return Color.argb(alpha, r, g, b);
    }

    static RectF cardRect(RectF bounds, IconBackdrop b) {
        float side = Math.min(bounds.width(), bounds.height());
        float inset = side * (b.outerInset / 100f);
        float cardSide = Math.max(1f, side - inset * 2f);
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        return new RectF(cx - cardSide / 2f, cy - cardSide / 2f, cx + cardSide / 2f, cy + cardSide / 2f);
    }

    static Path buildPlatePath(RectF rect, int cornerPct, boolean squircle) {
        Path path = new Path();
        if (cornerPct >= 48) {
            path.addOval(rect, Path.Direction.CW);
        } else if (cornerPct <= 0) {
            path.addRect(rect, Path.Direction.CW);
        } else if (!squircle) {
            float radius = Math.min(rect.width(), rect.height()) * cornerPct / 100f;
            path.addRoundRect(rect, radius, radius, Path.Direction.CW);
        } else {
            // Match the web preview's exponent and its sharper blend below 20%.
            double t = Math.max(0, (cornerPct - 18) / 32.0);
            double exponent = 2 / (2.95 - t * .92);
            double sharpExponent = 2 / (2.95 + (20 - cornerPct) * .35);
            double blend = Math.min(1, cornerPct / 50.0 * 1.18) * .5;
            int steps = 72;
            for (int i = 0; i < steps; i++) {
                double angle = 2 * Math.PI * i / steps;
                double cos = Math.cos(angle), sin = Math.sin(angle);
                double x = Math.pow(Math.abs(cos), exponent);
                double y = Math.pow(Math.abs(sin), exponent);
                if (cornerPct < 20) {
                    x = x * blend + Math.pow(Math.abs(cos), sharpExponent) * (1 - blend);
                    y = y * blend + Math.pow(Math.abs(sin), sharpExponent) * (1 - blend);
                }
                float px = rect.centerX() + (float) Math.copySign(x, cos) * rect.width() / 2;
                float py = rect.centerY() + (float) Math.copySign(y, sin) * rect.height() / 2;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            path.close();
        }
        return path;
    }

    private static int sampleCoordinate(int index, int length, int grid) {
        return (int) ((index + .5f) * length / grid);
    }

    /** Returns {isBrandColorPlate (0/1), topColor, bottomColor}. */
    static int[] analyzeBrandPlate(Bitmap source) {
        int[] ceramic = {0, Color.WHITE, CERAMIC_BOTTOM};
        if (source == null || source.isRecycled()) return ceramic;
        int grid = 24;
        int visible = 0, saturated = 0;
        double hueX = 0, hueY = 0;
        float saturation = 0, value = 0;
        float[] hsv = new float[3];
        for (int row = 0; row < grid; row++) {
            int y = sampleCoordinate(row, source.getHeight(), grid);
            for (int col = 0; col < grid; col++) {
                int pixel = source.getPixel(sampleCoordinate(col, source.getWidth(), grid), y);
                if (Color.alpha(pixel) < 96) continue;
                visible++;
                Color.colorToHSV(pixel, hsv);
                if (hsv[1] < .42f || hsv[2] < .35f) continue;
                saturated++;
                double angle = Math.toRadians(hsv[0]);
                hueX += Math.cos(angle);
                hueY += Math.sin(angle);
                saturation += hsv[1];
                value += hsv[2];
            }
        }
        double concentration = saturated > 0 ? Math.hypot(hueX, hueY) / saturated : 0;
        boolean singleHue = saturated >= visible * .48f && concentration >= .88;
        boolean tightGradient = saturated >= visible * .82f && concentration >= .82;
        if (visible < 20 || saturated < 20 || (!singleHue && !tightGradient)) {
            return ceramic;
        }
        float hue = (float) ((Math.toDegrees(Math.atan2(hueY, hueX)) + 360) % 360);
        boolean yellow = hue >= 38f && hue <= 68f;
        hsv[0] = hue;
        hsv[1] = Math.min(1f, saturation / saturated * 1.10f);
        hsv[2] = Math.min(yellow ? .88f : .85f, Math.max(.60f, value / saturated));
        int base = Color.HSVToColor(hsv);
        return new int[]{1, mixRgb(base, Color.WHITE, .10f, 255), mixRgb(base, 0xFF081527, .24f, 255)};
    }

    private static float luminance(int pixel) {
        return .2126f * Color.red(pixel) + .7152f * Color.green(pixel) + .0722f * Color.blue(pixel);
    }

    private static int chroma(int pixel) {
        int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    private static float smoothStep(float low, float high, float value) {
        float t = Math.max(0f, Math.min(1f, (value - low) / (high - low)));
        return t * t * (3f - 2f * t);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle) {
        return transformForeground(source, effFgStyle, DEFAULT_FG_TINT);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint) {
        if (effFgStyle <= FG_ORIGINAL || source == null || source.isRecycled()) return source;
        float tintFactor = limit(fgTint, 0, 100) / 100f;
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);

        // A bounded sample measures tonal spread, dark accents, and white cutouts before the pixel pass.
        int grid = 24;
        int visible = 0, dark = 0, vivid = 0, white = 0, lumCount = 0;
        float[] lums = new float[grid * grid];
        for (int row = 0; row < grid; row++) {
            int offset = sampleCoordinate(row, height, grid) * width;
            for (int col = 0; col < grid; col++) {
                int pixel = pixels[offset + sampleCoordinate(col, width, grid)];
                if (Color.alpha(pixel) < 96) continue;
                visible++;
                float lum = luminance(pixel);
                int ch = chroma(pixel);
                lums[lumCount++] = lum;
                if (lum < 68f) dark++;
                if (ch > 80) vivid++;
                if (lum > 200f && ch < 55) white++;
            }
        }
        float p10 = 0f, median = 128f, p90 = 255f;
        if (lumCount > 0) {
            Arrays.sort(lums, 0, lumCount);
            median = lums[lumCount / 2];
            p10 = lums[(int) (lumCount * .10f)];
            p90 = lums[(int) (lumCount * .90f)];
        }
        float span = p90 - p10;
        boolean recessWhite = white > 0 && white <= visible * .38f && vivid >= visible * .32f;
        boolean recessDark = !recessWhite && dark > 0 && dark <= visible * .28f && median >= 96f;
        boolean hasTonalLayers = !recessWhite && span >= 42f;
        float darkHigh = Math.min(92f, median - 20f);
        float darkLow = Math.max(10f, darkHigh - 56f);
        for (int y = 0, index = 0; y < height; y++) {
            float sheen = y / (float) Math.max(1, height - 1);
            int tintPearl = Color.rgb(242 - Math.round(sheen * 15), 249 - Math.round(sheen * 10), 255);
            for (int x = 0; x < width; x++, index++) {
                int pixel = pixels[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                if (effFgStyle == FG_TINTED_GLASS) {
                    float mixRatio = .14f + .72f * tintFactor;
                    float alphaScale = .76f + .20f * tintFactor;
                    pixels[index] = mixRgb(tintPearl, pixel, mixRatio, Math.round(alpha * alphaScale));
                    continue;
                }

                float lightness = luminance(pixel);
                float opacity = 1f;
                float tone = smoothStep(35f, 230f, lightness);
                if (hasTonalLayers) {
                    float rel = Math.max(0f, Math.min(1f, (lightness - p10) / span));
                    float baseOp = .46f + .44f * tintFactor;
                    opacity = baseOp + (1f - baseOp) * smoothStep(0f, 1f, rel);
                    tone = rel;
                }
                if (recessDark) {
                    float darkCut = 1f - smoothStep(darkLow, Math.max(darkLow + 24f, darkHigh), lightness);
                    opacity *= 1f - .92f * darkCut;
                }
                if (recessWhite) {
                    int minChannel = Math.min(Color.red(pixel), Math.min(Color.green(pixel), Color.blue(pixel)));
                    float whiteMark = smoothStep(72f, 228f, minChannel);
                    opacity *= 1f - .86f * whiteMark;
                }
                opacity = Math.max(.05f, Math.min(1f, opacity));
                if (effFgStyle == FG_MONO_WHITE || effFgStyle == FG_MONO_CHARCOAL) {
                    int color = effFgStyle == FG_MONO_WHITE ? Color.WHITE : CHARCOAL;
                    pixels[index] = withAlpha(color, Math.round(alpha * opacity));
                } else {
                    float spread = .5f + tintFactor;
                    int pearl = limit(Math.round(255 - (41 * (1f - tone) + 10 * sheen) * spread), 160, 255);
                    pixels[index] = Color.argb(Math.round(alpha * opacity), pearl,
                            Math.min(255, pearl + 3), Math.min(255, pearl + 7));
                }
            }
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    private static final int DARK_FG_NONE = 0;
    private static final int DARK_FG_UNIFORM = 1;
    private static final int DARK_FG_MIXED_ACCENT = 2;
    private static final int DARK_FG_MIXED_MASCOT = 3;

    /** Classifies dark marks: uniform monochrome, dark+vivid neon (e.g. Douyin), or dark+white mascot (e.g. QQ). */
    private static int classifyDarkForeground(Bitmap source) {
        if (source == null || source.isRecycled()) return DARK_FG_NONE;
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        int grid = 24;
        int lumCount = 0, darkCount = 0, brightWhiteCount = 0;
        float[] lums = new float[grid * grid];
        for (int row = 0; row < grid; row++) {
            int offset = sampleCoordinate(row, height, grid) * width;
            for (int col = 0; col < grid; col++) {
                int pixel = pixels[offset + sampleCoordinate(col, width, grid)];
                if (Color.alpha(pixel) < 96) continue;
                float lum = luminance(pixel);
                int ch = chroma(pixel);
                lums[lumCount++] = lum;
                if (lum < 60f) darkCount++;
                if (lum > 205f && ch < 50) brightWhiteCount++;
            }
        }
        if (lumCount == 0) return DARK_FG_NONE;
        Arrays.sort(lums, 0, lumCount);
        float p50 = lums[lumCount / 2];
        float p85 = lums[(int) (lumCount * .85f)];
        float darkFrac = darkCount / (float) lumCount;
        float whiteFrac = brightWhiteCount / (float) lumCount;
        if (p50 < 116f && p85 < 142f && whiteFrac < .10f) return DARK_FG_UNIFORM;
        if (p50 < 88f && darkFrac >= .40f) {
            return whiteFrac >= .08f ? DARK_FG_MIXED_MASCOT : DARK_FG_MIXED_ACCENT;
        }
        return DARK_FG_NONE;
    }

    /** Lifts dark foregrounds on obsidian plates while keeping black-and-white mascots (e.g. QQ) authentic. */
    private static Bitmap liftDarkForeground(Bitmap source, int darkClass) {
        if (source == null || source.isRecycled() || darkClass == DARK_FG_NONE) return source;
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        if (darkClass == DARK_FG_MIXED_MASCOT) {
            float[] hsv = new float[3];
            for (int i = 0; i < pixels.length; i++) {
                int pixel = pixels[i];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                float lum = luminance(pixel);
                if (lum >= 44f) continue;
                Color.colorToHSV(pixel, hsv);
                if (hsv[1] >= .36f) continue;
                float w = 1f - smoothStep(18f, 44f, lum);
                if (w > .01f) {
                    pixels[i] = mixRgb(pixel, 0xFF28303E, .18f * w, alpha);
                }
            }
            Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            result.setPixels(pixels, 0, width, 0, 0, width, height);
            return result;
        }
        int grid = 24;
        int lumCount = 0;
        float[] lums = new float[grid * grid];
        for (int row = 0; row < grid; row++) {
            int offset = sampleCoordinate(row, height, grid) * width;
            for (int col = 0; col < grid; col++) {
                int pixel = pixels[offset + sampleCoordinate(col, width, grid)];
                if (Color.alpha(pixel) < 96) continue;
                lums[lumCount++] = luminance(pixel);
            }
        }
        if (lumCount == 0) return source;
        Arrays.sort(lums, 0, lumCount);
        float p50 = lums[lumCount / 2];
        boolean mixedDark = darkClass == DARK_FG_MIXED_ACCENT;
        float lift = Math.max(.26f, Math.min(.78f, (168f - p50) / Math.max(1f, 255f - p50)));
        float silverLift = Math.min(.88f, lift + .22f);
        float[] hsv = new float[3];
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) continue;
            float w = mixedDark ? (1f - smoothStep(48f, 132f, luminance(pixel))) : 1f;
            if (w <= .01f) continue;
            Color.colorToHSV(pixel, hsv);
            float silverW = 1f - smoothStep(.22f, .50f, hsv[1]);
            int silverColor = mixRgb(pixel, 0xFFE2ECF8, silverLift * w, alpha);
            int hueColor = pixel;
            if (hsv[2] < .96f) {
                hsv[2] = Math.min(.96f, hsv[2] + (1f - hsv[2]) * lift * w);
                hsv[1] = Math.min(1f, hsv[1] * (1f - .10f * w));
                hueColor = withAlpha(Color.HSVToColor(hsv), alpha);
            }
            pixels[i] = mixRgb(hueColor, silverColor, silverW, alpha);
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    /** Returns {needsTone, needsShadow} for light ceramic/white plates to prevent pale foregrounds disappearing. */
    private static boolean[] analyzeLightPlateGuard(Bitmap source) {
        if (source == null || source.isRecycled()) return new boolean[]{false, false};
        int width = source.getWidth(), height = source.getHeight();
        int grid = 24;
        int count = 0;
        float[] lums = new float[grid * grid];
        float[] sats = new float[grid * grid];
        float[] hsv = new float[3];
        for (int row = 0; row < grid; row++) {
            int y = Math.min(height - 1, sampleCoordinate(row, height, grid));
            for (int col = 0; col < grid; col++) {
                int x = Math.min(width - 1, sampleCoordinate(col, width, grid));
                int pixel = source.getPixel(x, y);
                if (Color.alpha(pixel) < 96) continue;
                lums[count] = luminance(pixel);
                Color.colorToHSV(pixel, hsv);
                sats[count] = hsv[1];
                count++;
            }
        }
        if (count == 0) return new boolean[]{false, false};
        Arrays.sort(lums, 0, count);
        Arrays.sort(sats, 0, count);
        float p25 = lums[(int) (count * .25f)];
        float p50 = lums[count / 2];
        float p75 = lums[(int) (count * .75f)];
        float sat50 = sats[count / 2];
        boolean needsTone = p50 >= 200f && p25 >= 170f && sat50 < .24f;
        boolean needsShadow = needsTone || p50 >= 190f || (p75 >= 225f && sat50 < .30f);
        return new boolean[]{needsTone, needsShadow};
    }

    /** Smoothly tones pale low-saturation marks toward cool slate gray on light plates while preserving color accents. */
    private static Bitmap toneLightForeground(Bitmap source) {
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        float[] hsv = new float[3];
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) continue;
            float lum = luminance(pixel);
            if (lum <= 150f) continue;
            Color.colorToHSV(pixel, hsv);
            if (hsv[1] >= .30f) continue;
            float toneRatio = Math.max(.35f, Math.min(.72f, (lum - 140f) / 115f));
            pixels[i] = mixRgb(pixel, 0xFF3E4C63, toneRatio, alpha);
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    /**
     * Shifts asymmetric silhouettes toward their visual center of mass while keeping safe rim clearance.
     * Always computed on the untransformed source so icons stay aligned across foreground material modes.
     */
    private static float[] opticalOffset(Bitmap source, RectF card, float fgWidth, float fgHeight) {
        int width = source.getWidth(), height = source.getHeight();
        if (width < 2 || height < 2 || fgWidth <= 0f || fgHeight <= 0f) return new float[]{0f, 0f};
        int grid = 32;
        float minX = 1f, maxX = 0f, minY = 1f, maxY = 0f;
        double sumAlpha = 0d, sumX = 0d, sumY = 0d;
        for (int row = 0; row < grid; row++) {
            int y = Math.min(height - 1, sampleCoordinate(row, height, grid));
            float ny = (y + 0.5f) / height;
            for (int col = 0; col < grid; col++) {
                int x = Math.min(width - 1, sampleCoordinate(col, width, grid));
                int alpha = Color.alpha(source.getPixel(x, y));
                if (alpha < 24) continue;
                float nx = (x + 0.5f) / width;
                if (nx < minX) minX = nx;
                if (nx > maxX) maxX = nx;
                if (ny < minY) minY = ny;
                if (ny > maxY) maxY = ny;
                sumAlpha += alpha;
                sumX += nx * alpha;
                sumY += ny * alpha;
            }
        }
        if (sumAlpha <= 0d || minX > maxX || minY > maxY) return new float[]{0f, 0f};
        float bboxX = 0.5f * (minX + maxX);
        float bboxY = 0.5f * (minY + maxY);
        float comX = (float) (sumX / sumAlpha);
        float comY = (float) (sumY / sumAlpha);
        float optX = bboxX + 0.72f * (comX - bboxX);
        float optY = bboxY + 0.55f * (comY - bboxY);
        float dxNorm = Math.max(-0.085f, Math.min(0.085f, 0.5f - optX));
        float dyNorm = Math.max(-0.075f, Math.min(0.075f, 0.5f - optY));
        float shiftX = dxNorm * fgWidth;
        float shiftY = dyNorm * fgHeight;
        float safeMargin = Math.min(card.width(), card.height()) * 0.08f;
        float visLeft = card.centerX() + (minX - 0.5f) * fgWidth;
        float visRight = card.centerX() + (maxX - 0.5f) * fgWidth;
        float visTop = card.centerY() + (minY - 0.5f) * fgHeight;
        float visBottom = card.centerY() + (maxY - 0.5f) * fgHeight;
        if (shiftX > 0f) {
            shiftX = Math.min(shiftX, Math.max(0f, (card.right - safeMargin) - visRight));
        } else {
            shiftX = -Math.min(-shiftX, Math.max(0f, visLeft - (card.left + safeMargin)));
        }
        if (shiftY > 0f) {
            shiftY = Math.min(shiftY, Math.max(0f, (card.bottom - safeMargin) - visBottom));
        } else {
            shiftY = -Math.min(-shiftY, Math.max(0f, visTop - (card.top + safeMargin)));
        }
        return new float[]{shiftX, shiftY};
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint) {
        if (source == null || source.isRecycled() || bounds.isEmpty()) return;
        RectF card = cardRect(bounds, b);
        Path plate = buildPlatePath(card, b.corner, b.squircle);
        boolean glass = b.isGlass();
        boolean brandColor = false;
        int fgStyle = b.fgStyle;
        Paint platePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (b.isEnabled()) {
            drawPlateShadow(canvas, bounds, card, plate, platePaint, b.shadow / 100f);
            if (glass) {
                drawGlassFill(canvas, card, plate, platePaint, b, source);
                if (fgStyle == FG_AUTO) {
                    fgStyle = FG_FROSTED_WHITE;
                }
            } else {
                int[] palette = solidColors(b, source);
                brandColor = palette[2] != 0;
                drawSolidFill(canvas, card, plate, platePaint, b, palette[0], palette[1]);
                if (fgStyle == FG_AUTO && brandColor) {
                    fgStyle = b.brandMode == BRAND_MODE_MIX ? FG_MONO_WHITE
                            : contrastingForeground(palette[0], palette[1]);
                }
            }
            drawInnerGlow(canvas, card, plate, platePaint, b, brandColor);
        }
        boolean lightTone = false, lightShadow = false;
        if (b.style == STYLE_BRAND && !brandColor && (fgStyle == FG_ORIGINAL || fgStyle == FG_AUTO)) {
            boolean[] lightGuard = analyzeLightPlateGuard(source);
            lightTone = lightGuard[0];
            lightShadow = lightGuard[1];
        }
        Bitmap foreground;
        int darkClass = DARK_FG_NONE;
        if (b.style == STYLE_DARK && (fgStyle == FG_ORIGINAL || fgStyle == FG_AUTO)) {
            darkClass = classifyDarkForeground(source);
            foreground = liftDarkForeground(source, darkClass);
        } else if (lightTone) {
            foreground = toneLightForeground(source);
        } else {
            foreground = transformForeground(source, fgStyle, b.fgTint);
        }
        Bitmap drawn = foreground;
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            float fit = Math.min(card.width() / source.getWidth(), card.height() / source.getHeight());
            float scale = fit * b.iconScaleFactor() * (tone == null ? 1f : tone.scaleFactor());
            float hw = source.getWidth() * scale / 2f, hh = source.getHeight() * scale / 2f;
            float[] offset = b.isEnabled() ? opticalOffset(source, card, hw * 2f, hh * 2f) : new float[]{0f, 0f};
            RectF dest = new RectF(
                    card.centerX() - hw + offset[0],
                    card.centerY() - hh + offset[1],
                    card.centerX() + hw + offset[0],
                    card.centerY() + hh + offset[1]);
            if (dest.width() >= 16f && foreground.getWidth() > dest.width() * 2.1f && foreground.getHeight() > dest.height() * 2.1f) {
                drawn = Bitmap.createScaledBitmap(foreground, Math.max(1, foreground.getWidth() / 2),
                        Math.max(1, foreground.getHeight() / 2), true);
            }
            if (b.style == STYLE_DARK && b.ambientGlow > 0 && dest.width() >= 16f) {
                float glowStrength = b.ambientGlow / 100f;
                int rawTint = extractTintColor(fgStyle == FG_ORIGINAL || fgStyle == FG_AUTO ? foreground : source);
                int glowColor = boostGlowColor(rawTint);
                float ratio = 64f / Math.max(1, Math.max(drawn.getWidth(), drawn.getHeight()));
                int sw = Math.max(1, Math.round(drawn.getWidth() * ratio));
                int sh = Math.max(1, Math.round(drawn.getHeight() * ratio));
                Bitmap small = Bitmap.createScaledBitmap(drawn, sw, sh, true);
                try {
                    drawAmbientGlowLayer(canvas, small, dest, 9.5f, glowColor, Math.round(115 * glowStrength));
                    drawAmbientGlowLayer(canvas, small, dest, 4.5f, glowColor, Math.round(55 * glowStrength));
                } finally {
                    if (small != drawn) small.recycle();
                }
                // Dark charcoal backing preserves contrast for cut-out marks (e.g. Xiaohongshu) at 48 px.
                drawAmbientGlowLayer(canvas, drawn, dest, Math.max(1.5f, drawn.getWidth() * 0.018f),
                        0x0E1118, Math.round(140 * glowStrength));
            }
            if (darkClass == DARK_FG_MIXED_MASCOT && dest.width() >= 16f) {
                float haloRadius = Math.max(2f, drawn.getWidth() * .042f);
                Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                blurPaint.setMaskFilter(new BlurMaskFilter(haloRadius, BlurMaskFilter.Blur.NORMAL));
                int[] haloOffset = new int[2];
                Bitmap halo = drawn.extractAlpha(blurPaint, haloOffset);
                if (halo != null) {
                    try {
                        float drawScale = dest.width() / Math.max(1f, drawn.getWidth());
                        RectF haloDest = new RectF(
                                dest.left + haloOffset[0] * drawScale,
                                dest.top + haloOffset[1] * drawScale,
                                dest.left + (haloOffset[0] + halo.getWidth()) * drawScale,
                                dest.top + (haloOffset[1] + halo.getHeight()) * drawScale);
                        Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                        haloPaint.setColor(0x66DCE8FF);
                        canvas.drawBitmap(halo, null, haloDest, haloPaint);
                    } finally {
                        halo.recycle();
                    }
                }
            }
            Paint paint = new Paint(fgPaint);
            paint.setColorFilter(tone == null ? null : tone.filter);
            if (b.fgOpacity < 100) {
                paint.setAlpha(Math.round(paint.getAlpha() * (b.fgOpacity / 100f)));
            }
            if (b.isEnabled() && b.fgShadow > 0) {
                float sh = b.fgShadow / 100f;
                float[] lv = lightVector(b.lightAngle);
                float dist = card.width() * (.006f + .020f * sh);
                paint.setShadowLayer(card.width() * (.010f + .030f * sh), -lv[0] * dist, -lv[1] * dist,
                        withAlpha(glass ? 0x04122B : 0x0B1727, limit(Math.round((glass ? 168 : 110) * sh), 0, 255)));
            } else if (lightShadow) {
                paint.setShadowLayer(card.width() * .022f, 0, card.width() * .011f, 0x380B1729);
            }
            canvas.drawBitmap(drawn, null, dest, paint);
        } finally {
            canvas.restoreToCount(checkpoint);
            if (drawn != foreground && drawn != source) drawn.recycle();
            if (foreground != source) foreground.recycle();
        }
        drawPlateRim(canvas, card, platePaint, b, brandColor);
        if (glass && b.chromatic > 0) drawDispersion(canvas, card, platePaint, b);
    }

    private static void drawPlateShadow(Canvas canvas, RectF bounds, RectF card, Path plate, Paint paint,
                                        float strength) {
        float pad = Math.min(card.left - bounds.left, card.top - bounds.top);
        if (strength == 0f || pad <= 0f) return;
        float blur = Math.min(card.width() * (.04f + strength * .09f), pad * .54f);
        float offset = Math.min(card.width() * (.015f + strength * .04f), pad * .22f);
        int checkpoint = canvas.save();
        canvas.clipRect(bounds);
        canvas.clipOutPath(plate);
        paint.setColor(Color.BLACK);
        paint.setShadowLayer(blur, 0, offset, scaledAlpha(0x040A1A, 112, strength));
        canvas.drawPath(plate, paint);
        paint.clearShadowLayer();
        canvas.restoreToCount(checkpoint);
    }

    private static void drawGlassFill(Canvas canvas, RectF card, Path plate, Paint paint, IconBackdrop b,
                                      Bitmap source) {
        if (b.fillOpacity == 0) return;
        float strength = b.fillOpacity / 100f;
        int top, center, bottom;
        switch (b.glassTint) {
            case GLASS_TINT_ICE:
                top = scaledAlpha(0xC4EAFF, 215, strength);
                center = scaledAlpha(0x4E98DE, 168, strength);
                bottom = scaledAlpha(0x7EC5FA, 205, strength);
                break;
            case GLASS_TINT_SMOKE:
                top = scaledAlpha(0x273044, 198, strength);
                center = scaledAlpha(0x131B2C, 230, strength);
                bottom = scaledAlpha(0x0A101C, 255, strength);
                break;
            case GLASS_TINT_BRAND:
                int tint = extractTintColor(source);
                top = mixRgb(tint, Color.WHITE, .22f, limit(Math.round(242 * strength), 0, 255));
                center = scaledAlpha(tint, 178, strength);
                bottom = mixRgb(tint, Color.BLACK, .14f, limit(Math.round(187 * strength), 0, 255));
                break;
            case GLASS_TINT_CUSTOM:
                int custom = b.customColor;
                top = mixRgb(custom, Color.WHITE, .26f, limit(Math.round(238 * strength), 0, 255));
                center = scaledAlpha(custom, 188, strength);
                bottom = mixRgb(custom, Color.BLACK, .18f, limit(Math.round(212 * strength), 0, 255));
                break;
            default:
                top = scaledAlpha(0xF2FAFF, 224, strength);
                center = scaledAlpha(0xF7FCFF, 132, strength);
                bottom = scaledAlpha(0xE1F5FF, 198, strength);
                break;
        }
        float gradDiff = (b.plateGradient - 50) / 50f;
        if (gradDiff < 0f) {
            float flat = -gradDiff;
            top = mixArgb(top, center, flat);
            bottom = mixArgb(bottom, center, flat);
        } else if (gradDiff > 0f) {
            top = mixArgb(top, withAlpha(Color.WHITE, Color.alpha(top)), gradDiff * .24f);
            bottom = mixArgb(bottom, withAlpha(0x081527, Color.alpha(bottom)), gradDiff * .28f);
        }
        if (b.glassTint == GLASS_TINT_ICE) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1F42, 68, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == GLASS_TINT_CUSTOM && relativeLuminance(b.customColor) < 0.25) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1424, 60, strength));
            canvas.drawPath(plate, paint);
        }
        paint.setColor(Color.WHITE);
        paint.setShader(directional(card, b.lightAngle, new int[]{top, center, bottom}, new float[]{0, .55f, 1}));
        canvas.drawPath(plate, paint);
        paint.setShader(null);
    }

    /** Returns the gradient endpoints and whether the brand palette calls for a monochrome mark. */
    private static int[] solidColors(IconBackdrop b, Bitmap source) {
        float gradient = b.plateGradient / 100f;
        if (b.style == STYLE_DARK) {
            int base = Math.round(8 + b.plateLightness * .65f);
            int delta = Math.round(6 + gradient * 28);
            int top = base + delta;
            int bottom = Math.round(base - delta * .45f);
            return new int[]{rgb(top, top + 2, top + 6), rgb(bottom, bottom, bottom + 3), 0};
        }
        if (b.brandMode == BRAND_MODE_WHITE) {
            int base = Math.round(202 + b.plateLightness * .53f);
            int top = base + 4;
            int bottom = base - Math.round(4 + gradient * 24);
            return new int[]{rgb(top, top, top + 3), rgb(bottom, bottom + 2, bottom + 6), 0};
        }
        if (b.brandMode == BRAND_MODE_TINT) {
            int tint = extractTintColor(source);
            return new int[]{mixRgb(Color.WHITE, tint, .17f - .12f * gradient, 255),
                    mixRgb(Color.WHITE, tint, .17f + .14f * gradient, 255), 0};
        }
        if (b.brandMode == BRAND_MODE_CUSTOM) {
            int lift = Math.round(12 + gradient * 36);
            return new int[]{shiftRgb(b.customColor, lift), shiftRgb(b.customColor, -Math.round(.85f * lift)), 1};
        }
        if (b.brandMode == BRAND_MODE_ALL) {
            float[] hsv = new float[3];
            Color.colorToHSV(extractTintColor(source), hsv);
            hsv[1] = Math.max(.51f, Math.min(1f, hsv[1] * 1.12f));
            hsv[2] = Math.max(.62f, Math.min(.88f, hsv[2]));
            int base = Color.HSVToColor(hsv);
            return new int[]{mixRgb(base, Color.WHITE, .16f * gradient, 255),
                    mixRgb(base, 0xFF081527, .46f * gradient, 255), 1};
        }
        int[] brand = analyzeBrandPlate(source);
        int mid = mixRgb(brand[1], brand[2], .5f, 255);
        return new int[]{mixRgb(mid, brand[1], gradient, 255), mixRgb(mid, brand[2], gradient, 255), brand[0]};
    }

    private static int rgb(int r, int g, int b) {
        return Color.rgb(limit(r, 0, 255), limit(g, 0, 255), limit(b, 0, 255));
    }

    private static int shiftRgb(int color, int delta) {
        return rgb(Color.red(color) + delta, Color.green(color) + delta, Color.blue(color) + delta);
    }

    private static int contrastingForeground(int top, int bottom) {
        int center = mixRgb(top, bottom, .5f, 255);
        double background = relativeLuminance(center) + .05;
        double charcoal = relativeLuminance(CHARCOAL) + .05;
        return 1.05 / background >= background / charcoal ? FG_MONO_WHITE : FG_MONO_CHARCOAL;
    }

    private static double relativeLuminance(int color) {
        return .2126 * linearChannel(Color.red(color)) + .7152 * linearChannel(Color.green(color))
                + .0722 * linearChannel(Color.blue(color));
    }

    private static double linearChannel(int channel) {
        double s = channel / 255.0;
        return s <= .04045 ? s / 12.92 : Math.pow((s + .055) / 1.055, 2.4);
    }

    private static void drawSolidFill(Canvas canvas, RectF card, Path plate, Paint paint,
                                      IconBackdrop b, int top, int bottom) {
        paint.setColor(Color.WHITE);
        paint.setShader(directional(card, b.lightAngle, new int[]{top, bottom}, new float[]{0, 1}));
        canvas.drawPath(plate, paint);

        float gradient = b.plateGradient / 100f;
        float[] lv = lightVector(b.lightAngle);
        if (b.style == STYLE_DARK) {
            drawGlow(canvas, card, plate, paint, .5f + lv[0] * .36f, .5f + lv[1] * .36f, .72f,
                    withAlpha(Color.WHITE, 10 + Math.round(23 * gradient)));
        } else if (b.style == STYLE_BRAND) {
            drawGlow(canvas, card, plate, paint, .5f + lv[0] * .36f, .5f + lv[1] * .36f, .78f,
                    withAlpha(Color.WHITE, 26 + Math.round(46 * gradient)));
        }
        paint.setShader(null);
    }

    private static void drawInnerGlow(Canvas canvas, RectF card, Path plate, Paint paint,
                                      IconBackdrop b, boolean brandColor) {
        if (b.innerGlow == 0) return;
        float strength = b.innerGlow / 100f;
        boolean light = !b.isGlass() && b.style != STYLE_DARK && !brandColor;
        int bottom = light ? 0x121C30 : 0xBCECFF;
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(card.width() * .055f);
        paint.setShader(directional(card, b.lightAngle, new int[]{scaledAlpha(Color.WHITE, 117, strength), 0x00FFFFFF,
                withAlpha(bottom, 0), scaledAlpha(bottom, light ? 31 : 87, strength)},
                new float[]{0, .28f, .72f, 1}));
        int checkpoint = canvas.save();
        canvas.clipPath(plate);
        canvas.drawPath(plate, paint);
        canvas.restoreToCount(checkpoint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
    }

    private static void drawDispersion(Canvas canvas, RectF card, Paint paint, IconBackdrop b) {
        float strength = b.chromatic / 100f;
        float rimScale = .6f + .4f * (b.rimWidth / 100f);
        float offset = Math.min(1.6f, card.width() / 6f) * rimScale;
        float[] lv = lightVector(b.lightAngle);
        float ox = lv[0] * offset * 1.414f;
        float oy = lv[1] * offset * 1.414f;
        RectF edge = new RectF(card);
        edge.inset(1.5f * offset, 1.5f * offset);
        Path fringe = buildPlatePath(edge, b.corner, b.squircle);
        paint.setStyle(Paint.Style.STROKE);
        // A slight offset along the light axis keeps the cyan/pink fringe independent of the white rim.
        paint.setStrokeWidth(offset);
        fringe.offset(ox, oy);
        paint.setShader(directional(card, b.lightAngle, new int[]{scaledAlpha(0x91F2FF, 126, strength), 0x0091F2FF},
                new float[]{0, .68f}));
        canvas.drawPath(fringe, paint);
        fringe.offset(-2f * ox, -2f * oy);
        paint.setShader(directional(card, b.lightAngle, new int[]{0x00FFC2EF, scaledAlpha(0xFFC2EF, 113, strength)},
                new float[]{.32f, 1}));
        canvas.drawPath(fringe, paint);
    }

    private static float[] lightVector(int angleDeg) {
        double rad = Math.toRadians(angleDeg);
        return new float[]{(float) Math.sin(rad), (float) -Math.cos(rad)};
    }

    private static LinearGradient directional(RectF card, int angleDeg, int[] colors, float[] stops) {
        float[] lv = lightVector(angleDeg);
        float scale = 1f / Math.max(.001f, Math.max(Math.abs(lv[0]), Math.abs(lv[1])));
        float hx = lv[0] * scale * card.width() / 2f;
        float hy = lv[1] * scale * card.height() / 2f;
        return new LinearGradient(card.centerX() + hx, card.centerY() + hy,
                card.centerX() - hx, card.centerY() - hy, colors, stops, Shader.TileMode.CLAMP);
    }

    private static int mixArgb(int c1, int c2, float ratio) {
        int a = Math.round(Color.alpha(c1) * (1f - ratio) + Color.alpha(c2) * ratio);
        int r = Math.round(Color.red(c1) * (1f - ratio) + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * (1f - ratio) + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * (1f - ratio) + Color.blue(c2) * ratio);
        return Color.argb(limit(a, 0, 255), limit(r, 0, 255), limit(g, 0, 255), limit(b, 0, 255));
    }

    private static void drawGlow(Canvas canvas, RectF card, Path plate, Paint paint,
                                 float x, float y, float radius, int color) {
        paint.setShader(new RadialGradient(card.left + card.width() * x, card.top + card.height() * y,
                card.width() * radius, color, withAlpha(color, 0), Shader.TileMode.CLAMP));
        canvas.drawPath(plate, paint);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int scaledAlpha(int rgb, int peakAlpha, float strength) {
        return withAlpha(rgb, limit(Math.round(peakAlpha * strength), 0, 255));
    }

    private static void drawPlateRim(Canvas canvas, RectF card, Paint paint, IconBackdrop b,
                                     boolean brandColor) {
        if (!b.isEnabled() || b.rim == 0) return;
        boolean glass = b.isGlass();
        float strength = b.rim / 100f;
        float baseWidth = Math.max(.85f, card.width() * (glass ? .017f : .009f));
        float width = Math.min(card.width() / 4f, Math.max(.65f, baseWidth * (b.rimWidth / 100f)));
        RectF edge = new RectF(card);
        edge.inset(width / 2f, width / 2f);
        Path rim = buildPlatePath(edge, b.corner, b.squircle);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        if (!glass) {
            if (b.style == STYLE_DARK && b.ambientGlow > 0) {
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{scaledAlpha(0xEEF5FF, 228, strength),
                                scaledAlpha(0xA8B8D2, 92, strength),
                                scaledAlpha(0xBECFE8, 52, strength)},
                        new float[]{0, .45f, 1}));
                canvas.drawPath(rim, paint);
                return;
            }
            int top = scaledAlpha(b.style == STYLE_DARK ? 0xD7E8FF : Color.WHITE, 172, strength);
            int bottom = scaledAlpha(b.style == STYLE_DARK ? 0x08101B : 0x182233,
                    brandColor ? 106 : 85, strength);
            paint.setShader(directional(card, b.lightAngle,
                    new int[]{top, withAlpha(top, 0), bottom}, new float[]{0, .54f, 1}));
            canvas.drawPath(rim, paint);
            return;
        }

        paint.setStrokeWidth(width);
        paint.setShader(directional(card, b.lightAngle, new int[]{scaledAlpha(0xFFFFFF, 250, strength), scaledAlpha(0xE8F8FF, 105, strength),
                scaledAlpha(0xD7F0FF, 19, strength), scaledAlpha(0xD2F2FF, 84, strength), scaledAlpha(0xF8FDFF, 217, strength)},
                new float[]{0, .24f, .5f, .76f, 1}));
        canvas.drawPath(rim, paint);
        paint.setStrokeWidth(width * .62f);
        paint.setShader(directional(card, (b.lightAngle + 90) % 360,
                new int[]{scaledAlpha(0xE1F6FF, 91, strength), 0x00E1F6FF, scaledAlpha(0xE1F6FF, 80, strength)},
                new float[]{0, .5f, 1}));
        canvas.drawPath(rim, paint);
    }
}
