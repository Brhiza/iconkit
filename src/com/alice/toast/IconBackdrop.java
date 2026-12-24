package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Arrays;
import java.util.Random;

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
    static final int STYLE_OUTLINE = 8;

    static final int GLASS_TINT_CLEAR = 0;
    static final int GLASS_TINT_ICE = 1;
    static final int GLASS_TINT_SMOKE = 2;
    static final int GLASS_TINT_BRAND = 3;
    static final int GLASS_TINT_CUSTOM = 4;
    static final int GLASS_TINT_AURORA = 5;
    static final int GLASS_TINT_FROST = 6;
    static final int GLASS_TINT_ROSE_GOLD = 7;
    static final int MIN_FILL = 0, MAX_FILL = 100;

    static final int DEFAULT_LIGHT_ANGLE = 315;
    static final int MIN_RIM_WIDTH = 20, MAX_RIM_WIDTH = 200, DEFAULT_RIM_WIDTH = 100;

    static final int BRAND_MODE_MIX = 0;
    static final int BRAND_MODE_ALL = 1;
    static final int BRAND_MODE_CUSTOM = 2;
    static final int BRAND_MODE_WHITE = 3;
    static final int BRAND_MODE_TINT = 4;
    static final int DEFAULT_CUSTOM_COLOR = 0xFF3B6DF6;
    static final int DEFAULT_SECONDARY_COLOR = 0xFF8B5CF6;

    static final int TEXTURE_NONE = 0;
    static final int TEXTURE_FROST_GRAIN = 1;
    static final int TEXTURE_BRUSHED_METAL = 2;
    static final int TEXTURE_MICRO_GRID = 3;

    static final int MIN_CORNER = 0, MAX_CORNER = 50, DEFAULT_CORNER = 26;
    static final int MIN_ICON_SCALE = 52, MAX_ICON_SCALE = 86, DEFAULT_ICON_SCALE = 68;
    static final int MIN_INSET = 0, MAX_INSET = 14, DEFAULT_INSET = 6;

    static final IconBackdrop NONE = new IconBackdrop(STYLE_NONE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop OBSIDIAN_ROUND = new IconBackdrop(STYLE_DARK, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, defaultRim(STYLE_DARK), false);
    static final IconBackdrop OBSIDIAN_SQUIRCLE = new IconBackdrop(STYLE_DARK, 23, 65, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 28, 0, 24, 0, 125, 88, 0, 0);
    static final IconBackdrop OBSIDIAN_MONO = new IconBackdrop(STYLE_DARK, 23, 64, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 26, 0, 24, 0, 120, 24, 0, 0);
    static final IconBackdrop LIGHT_ADAPTIVE = new IconBackdrop(STYLE_BRAND, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, defaultRim(STYLE_BRAND), false);
    static final IconBackdrop CERAMIC_SQUIRCLE = new IconBackdrop(STYLE_BRAND, 24, 66, DEFAULT_INSET,
            false, false, 30, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_WHITE, DEFAULT_CUSTOM_COLOR,
            98, 32, 14, 38, 0, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop PASTEL_SQUIRCLE = new IconBackdrop(STYLE_BRAND, 24, 66, DEFAULT_INSET,
            false, false, 28, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_TINT, DEFAULT_CUSTOM_COLOR,
            94, 40, 16, 36, 0, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop HYPER_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 92, true);
    static final IconBackdrop CLEAR_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 84, true, GLASS_TINT_CLEAR, 8, 32, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 52, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop SMOKE_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 82, true, GLASS_TINT_SMOKE, 48, 24, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 48, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop CRYSTAL_CAUSTICS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 90, true, GLASS_TINT_ICE, 16, 46, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 54, 62, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 72, 64);
    static final IconBackdrop AURORA_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_AURORA, 38, 76, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 56, 66, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 52, 64);
    static final IconBackdrop FROST_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 82, true, GLASS_TINT_FROST, 62, 18, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 42, 48, 38, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 42);
    static final IconBackdrop TINTED_BRAND_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 90, true, GLASS_TINT_BRAND, 44, 48, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 54, 58, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 64, 58);
    static final IconBackdrop AMBER_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_ROSE_GOLD, 40, 56, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 52, 62, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 48, 62);
    static final IconBackdrop OBSIDIAN_GOLD = new IconBackdrop(STYLE_DARK, 25, 64, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            14, 32, 18, 34, 0, 118, 42, 0, 0);
    static final IconBackdrop VIVID_BRAND = new IconBackdrop(STYLE_BRAND, 25, 64, DEFAULT_INSET,
            false, false, 38, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_ALL, DEFAULT_CUSTOM_COLOR,
            54, 48, 24, 34, 0, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop SAGE_PLATE = new IconBackdrop(STYLE_BRAND, 25, 64, DEFAULT_INSET,
            false, false, 40, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_CUSTOM, 0xFF6B9080,
            56, 42, 24, 34, 0, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop MINIMAL_FRAME = new IconBackdrop(STYLE_OUTLINE, 25, 66, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 0, 0, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop NEON_FRAME = new IconBackdrop(STYLE_OUTLINE, 25, 66, DEFAULT_INSET,
            false, false, 96, true, GLASS_TINT_BRAND, 26, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 0, 0, DEFAULT_LIGHT_ANGLE, 115, 76, 0, 0);
    static final IconBackdrop MONET_PLATE = new IconBackdrop(STYLE_BRAND, 25, 64, DEFAULT_INSET,
            false, false, 42, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_CUSTOM, 0xFF5B8DEF,
            58, 44, 26, 34, 0, DEFAULT_RIM_WIDTH, 0, 0, 0);
    static final IconBackdrop AG_FROST_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_ICE, 24, 38, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 48, 60, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 32, 48,
            TEXTURE_FROST_GRAIN, 68, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop DUAL_PEACH_CYAN_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_CUSTOM, 44, 62, BRAND_MODE_MIX, 0xFF38BDF8,
            50, 56, 66, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 48, 62,
            TEXTURE_NONE, 0, 0xFFF472B6, true);
    static final IconBackdrop BRUSHED_TITANIUM = new IconBackdrop(STYLE_DARK, 25, 64, DEFAULT_INSET,
            false, false, 90, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            22, 38, 22, 36, DEFAULT_LIGHT_ANGLE, 118, 28, 0, 0,
            TEXTURE_BRUSHED_METAL, 74, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop CARBON_DARK = new IconBackdrop(STYLE_DARK, 25, 65, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 28, 12, 30, DEFAULT_LIGHT_ANGLE, 122, 82, 0, 0,
            TEXTURE_MICRO_GRID, 72, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop WIRE_CYBER_FRAME = new IconBackdrop(STYLE_OUTLINE, 25, 68, DEFAULT_INSET,
            false, false, 96, true, GLASS_TINT_BRAND, 34, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 0, 0, DEFAULT_LIGHT_ANGLE, 116, 78, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop WIRE_GLASS_SHELL = new IconBackdrop(STYLE_LIQUID_GLASS, 25, 68, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_ICE, 16, 44, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 50, 62, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 42, 54,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop MORANDI_CERAMIC = new IconBackdrop(STYLE_BRAND, 24, 66, DEFAULT_INSET,
            false, false, 30, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_WHITE, DEFAULT_CUSTOM_COLOR,
            96, 30, 14, 38, 0, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_FROST_GRAIN, 42, DEFAULT_SECONDARY_COLOR, false);
    static final IconBackdrop FILM_FROST_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, 82, true, GLASS_TINT_FROST, 58, 18, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            50, 42, 48, 38, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 40,
            TEXTURE_FROST_GRAIN, 36, DEFAULT_SECONDARY_COLOR, false);

    private static final int CERAMIC_BOTTOM = 0xFFEFF3F8;
    private static final int FALLBACK_TINT = 0xFF8EA4C2;
    private static final int CHARCOAL = 0xFF171A20;

    private static volatile Bitmap sFrostGrainTile;
    private static volatile Bitmap sBrushedMetalTile;
    private static volatile Bitmap sMicroGridTile;

    final int style, corner, iconScale, outerInset, rim;
    final int glassTint, fillOpacity, chromatic, brandMode, customColor;
    final int plateLightness, plateGradient, innerGlow, shadow;
    final int lightAngle, rimWidth, ambientGlow, caustics, specularSweep;
    final int plateTexture, plateTextureStrength, secondaryColor, tintOverride;
    final boolean official, local, squircle, dualColorPlate;

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local) {
        this(style, corner, iconScale, outerInset, official, local, defaultRim(style), isGlass(style));
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle) {
        this(style, corner, iconScale, outerInset, official, local, rim, squircle,
                style == STYLE_LIQUID_GLASS ? GLASS_TINT_ICE : GLASS_TINT_CLEAR,
                style == STYLE_LIQUID_GLASS ? 18 : 0,
                style == STYLE_LIQUID_GLASS ? 42 : 0,
                BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR, defaultLightness(style), defaultGradient(style),
                defaultInnerGlow(style), defaultShadow(style), defaultLightAngle(style), DEFAULT_RIM_WIDTH,
                0, 0, 0);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep) {
        this(style, corner, iconScale, outerInset, official, local, rim, squircle, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
                lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep,
                 int plateTexture, int plateTextureStrength, int secondaryColor, boolean dualColorPlate) {
        this(style, corner, iconScale, outerInset, official, local, rim, squircle, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
                lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, 0);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep,
                 int plateTexture, int plateTextureStrength, int secondaryColor, boolean dualColorPlate,
                 int tintOverride) {
        this.style = normalizeStyle(style);
        this.corner = limit(corner, MIN_CORNER, MAX_CORNER);
        this.iconScale = limit(iconScale, MIN_ICON_SCALE, MAX_ICON_SCALE);
        this.outerInset = limit(outerInset, MIN_INSET, MAX_INSET);
        this.official = official;
        this.local = local;
        this.rim = limit(rim, 0, 100);
        this.squircle = squircle;
        this.glassTint = limit(glassTint, GLASS_TINT_CLEAR, GLASS_TINT_ROSE_GOLD);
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
        this.ambientGlow = limit(ambientGlow, 0, 100);
        this.caustics = limit(caustics, 0, 100);
        this.specularSweep = limit(specularSweep, 0, 100);
        this.plateTexture = limit(plateTexture, TEXTURE_NONE, TEXTURE_MICRO_GRID);
        this.plateTextureStrength = limit(plateTextureStrength, 0, 100);
        this.secondaryColor = withAlpha(secondaryColor, 255);
        this.dualColorPlate = dualColorPlate;
        this.tintOverride = tintOverride == 0 ? 0 : withAlpha(tintOverride, 255);
    }

    IconBackdrop withTintOverride(int color) {
        int norm = color == 0 ? 0 : withAlpha(color, 255);
        if (this.tintOverride == norm) return this;
        return new IconBackdrop(style, corner, iconScale, outerInset, official, local,
                rim, squircle, glassTint, fillOpacity, chromatic, brandMode, customColor,
                plateLightness, plateGradient, innerGlow, shadow, lightAngle, rimWidth,
                ambientGlow, caustics, specularSweep, plateTexture, plateTextureStrength,
                secondaryColor, dualColorPlate, norm);
    }

    private static int normalizeStyle(int rawStyle) {
        switch (rawStyle) {
            case STYLE_DARK:
            case STYLE_BRAND:
            case STYLE_LIQUID_GLASS:
            case STYLE_OUTLINE:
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

    boolean isOutline() { return style == STYLE_OUTLINE; }

    static int defaultRim(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS:
            case STYLE_OUTLINE: return 88;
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
        return style == STYLE_LIQUID_GLASS || style == STYLE_OUTLINE ? DEFAULT_LIGHT_ANGLE : 0;
    }

    static int defaultFgShadow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 65;
            case STYLE_OUTLINE: return 36;
            case STYLE_BRAND: return 35;
            default: return 0;
        }
    }

    static IconBackdrop defaultPresetFor(int style) {
        switch (normalizeStyle(style)) {
            case STYLE_DARK: return OBSIDIAN_ROUND;
            case STYLE_BRAND: return LIGHT_ADAPTIVE;
            case STYLE_LIQUID_GLASS: return HYPER_GLASS;
            case STYLE_OUTLINE: return MINIMAL_FRAME;
            default: return NONE;
        }
    }

    String cacheKey() {
        return style + ":" + corner + ":" + iconScale + ":" + outerInset
                + ":" + official + ":" + local + ":" + rim + ":" + squircle
                + ":" + glassTint + ":" + fillOpacity + ":" + chromatic + ":" + brandMode + ":" + customColor
                + ":" + plateLightness + ":" + plateGradient + ":" + innerGlow + ":" + shadow
                + ":" + lightAngle + ":" + rimWidth + ":" + ambientGlow
                + ":" + caustics + ":" + specularSweep
                + ":" + plateTexture + ":" + plateTextureStrength + ":" + secondaryColor + ":" + dualColorPlate
                + (tintOverride != 0 ? ":" + tintOverride : "");
    }

    boolean matchesPreset(IconBackdrop other) {
        if (other == null) return false;
        return style == other.style && corner == other.corner && iconScale == other.iconScale
                && outerInset == other.outerInset && rim == other.rim
                && squircle == other.squircle && glassTint == other.glassTint
                && fillOpacity == other.fillOpacity && chromatic == other.chromatic
                && brandMode == other.brandMode && customColor == other.customColor
                && plateLightness == other.plateLightness && plateGradient == other.plateGradient
                && innerGlow == other.innerGlow && shadow == other.shadow
                && lightAngle == other.lightAngle && rimWidth == other.rimWidth
                && ambientGlow == other.ambientGlow && caustics == other.caustics
                && specularSweep == other.specularSweep
                && plateTexture == other.plateTexture
                && plateTextureStrength == other.plateTextureStrength
                && dualColorPlate == other.dualColorPlate
                && (!dualColorPlate || secondaryColor == other.secondaryColor);
    }

    private static int limit(int n, int lo, int hi) { return Math.max(lo, Math.min(hi, n)); }

    boolean hasPlate() { return style != STYLE_NONE; }

    boolean isEnabled() { return hasPlate(); }

    static boolean needsDarkPreview(IconBackdrop b, IconTone t) {
        if (b != null && (b.isGlass() || b.isOutline())) return true;
        return (b == null || !b.hasPlate()) && t != null && t.needsDarkPreviewWithoutPlate();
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
            case STYLE_LIQUID_GLASS:
                if (glassTint == GLASS_TINT_AURORA) return "极光玻璃";
                if (glassTint == GLASS_TINT_FROST) return "乳霜玻璃";
                if (glassTint == GLASS_TINT_ROSE_GOLD) return "暖珀玻璃";
                if (glassTint == GLASS_TINT_BRAND) return "微染玻璃";
                return "液态玻璃";
            case STYLE_OUTLINE: return ambientGlow > 0 ? "霓虹细框" : "细框";
            case STYLE_NONE:
            default: return "无底板";
        }
    }

    String shortTag() {
        return hasPlate() ? styleName() + "底板" : "无底板";
    }

    String cornerLabel() {
        if (corner >= 48) return "正圆";
        if (corner == 0) return "直角";
        return (squircle ? "超椭圆 " : "圆角 ") + corner + "%";
    }

    String summary() {
        if (!hasPlate()) return "关闭";
        return styleName() + "底板 · " + cornerLabel() + " · 图标 " + iconScale + "%";
    }

    static IconBackdrop load(SharedPreferences p) {
        if (!Product.BACKDROP) return NONE;
        if (!p.contains("backdrop_style")) return "glass".equals(Product.STYLE) ? HYPER_GLASS : NONE;
        int rawStyle = p.getInt("backdrop_style", STYLE_NONE);
        int style = normalizeStyle(rawStyle);
        IconBackdrop defaults = defaultPresetFor(style);
        int rim = p.getInt("backdrop_rim", defaultRim(style));
        int glassTint = p.getInt("backdrop_glass_tint", defaults.glassTint);
        int fillOpacity = p.getInt("backdrop_fill_opacity", defaults.fillOpacity);
        int chromatic = p.getInt("backdrop_chromatic", defaults.chromatic);
        int brandMode = p.getInt("backdrop_brand_mode", defaults.brandMode);
        int plateLightness = p.getInt("backdrop_plate_lightness", defaults.plateLightness);
        if (rawStyle == LEGACY_STYLE_WHITE) {
            brandMode = BRAND_MODE_WHITE;
            plateLightness = 96;
        } else if (rawStyle == LEGACY_STYLE_SOFT) {
            brandMode = BRAND_MODE_WHITE;
            plateLightness = 88;
        } else if (rawStyle == LEGACY_STYLE_TINT) {
            brandMode = BRAND_MODE_TINT;
        } else if (rawStyle == LEGACY_STYLE_CLEAR_GLASS) {
            glassTint = GLASS_TINT_CLEAR;
            fillOpacity = 5;
            chromatic = 26;
            rim = 78;
        }
        return new IconBackdrop(
            style,
            p.getInt("backdrop_corner", DEFAULT_CORNER),
            p.getInt("backdrop_icon_scale", DEFAULT_ICON_SCALE),
            p.getInt("backdrop_inset", DEFAULT_INSET),
            p.getBoolean("backdrop_official", false),
            p.getBoolean("backdrop_local", false),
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
            p.getInt("backdrop_ambient_glow", defaults.ambientGlow),
            p.getInt("backdrop_caustics", defaults.caustics),
            p.getInt("backdrop_specular_sweep", defaults.specularSweep),
            p.getInt("backdrop_plate_texture", defaults.plateTexture),
            p.getInt("backdrop_plate_texture_strength", defaults.plateTextureStrength),
            p.getInt("backdrop_secondary_color", defaults.secondaryColor),
            p.getBoolean("backdrop_dual_color", defaults.dualColorPlate)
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
            .putInt("backdrop_ambient_glow", ambientGlow)
            .putInt("backdrop_caustics", caustics)
            .putInt("backdrop_specular_sweep", specularSweep)
            .putInt("backdrop_plate_texture", plateTexture)
            .putInt("backdrop_plate_texture_strength", plateTextureStrength)
            .putInt("backdrop_secondary_color", secondaryColor)
            .putBoolean("backdrop_dual_color", dualColorPlate)
            .apply();
    }

    private static int resolveTintColor(IconBackdrop b, Bitmap source) {
        return (b != null && b.tintOverride != 0) ? b.tintOverride : extractTintColor(source);
    }

    static int extractTintColor(Bitmap source) {
        if (source == null || source.isRecycled()) return FALLBACK_TINT;
        int w = source.getWidth(), h = source.getHeight();
        if (w <= 0 || h <= 0) return FALLBACK_TINT;
        int bins = 12;
        long[] binWeight = new long[bins];
        long[] binR = new long[bins];
        long[] binG = new long[bins];
        long[] binB = new long[bins];
        float[] hsv = new float[3];
        for (int row = 0; row < 12; row++) {
            int y = Math.min(h - 1, (int) ((row + 0.5f) * h / 12f));
            for (int col = 0; col < 12; col++) {
                int x = Math.min(w - 1, (int) ((col + 0.5f) * w / 12f));
                int pixel = source.getPixel(x, y);
                if (Color.alpha(pixel) < 96) continue;
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                int chroma = max - min;
                float lum = luminance(pixel);
                if ((lum > 220f && chroma < 45) || (lum < 32f && chroma < 30)) continue;
                if (chroma < 28) continue;
                Color.colorToHSV(pixel, hsv);
                int bin = ((int) (hsv[0] / 30f)) % bins;
                if (bin < 0) bin = 0;
                long weight = ((long) chroma * chroma) / 64L + chroma;
                binWeight[bin] += weight;
                binR[bin] += (long) r * weight;
                binG[bin] += (long) g * weight;
                binB[bin] += (long) b * weight;
            }
        }
        int best = -1;
        long peakWeight = 0;
        for (int i = 0; i < bins; i++) {
            if (binWeight[i] > peakWeight) {
                peakWeight = binWeight[i];
                best = i;
            }
        }
        if (best < 0 || peakWeight == 0) return FALLBACK_TINT;
        long sumR = binR[best], sumG = binG[best], sumB = binB[best], totalWeight = peakWeight;
        int prev = (best + bins - 1) % bins;
        int next = (best + 1) % bins;
        double neighborFloor = peakWeight * 0.35;
        if (binWeight[prev] >= neighborFloor) {
            sumR += binR[prev];
            sumG += binG[prev];
            sumB += binB[prev];
            totalWeight += binWeight[prev];
        }
        if (binWeight[next] >= neighborFloor) {
            sumR += binR[next];
            sumG += binG[next];
            sumB += binB[next];
            totalWeight += binWeight[next];
        }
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
        return transformForeground(source, effFgStyle, IconTone.DEFAULT_FG_TINT,
                IconTone.DEFAULT_FG_CUSTOM_COLOR, IconTone.DEFAULT_FG_SECONDARY_COLOR, DEFAULT_LIGHT_ANGLE);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint) {
        return transformForeground(source, effFgStyle, fgTint,
                IconTone.DEFAULT_FG_CUSTOM_COLOR, IconTone.DEFAULT_FG_SECONDARY_COLOR, DEFAULT_LIGHT_ANGLE);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint, int fgCustomColor) {
        return transformForeground(source, effFgStyle, fgTint, fgCustomColor,
                IconTone.DEFAULT_FG_SECONDARY_COLOR, DEFAULT_LIGHT_ANGLE);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint, int fgCustomColor,
                                      int fgSecondaryColor, int lightAngle) {
        if (effFgStyle <= IconTone.FG_ORIGINAL || source == null || source.isRecycled()) return source;
        if (effFgStyle == IconTone.FG_OUTLINE_BRAND
                || effFgStyle == IconTone.FG_OUTLINE_WHITE
                || effFgStyle == IconTone.FG_OUTLINE_CUSTOM) {
            return extractWireframeForeground(source, effFgStyle, fgTint, fgCustomColor);
        }
        float tintFactor = limit(fgTint, 0, 100) / 100f;
        int width = source.getWidth(), height = source.getHeight();
        int[] srcPixels = new int[width * height];
        int[] outPixels = new int[width * height];
        source.getPixels(srcPixels, 0, width, 0, 0, width, height);
        float[] lv = lightVector(lightAngle);
        float gradDenom = Math.max(1f, (Math.abs(lv[0]) * width + Math.abs(lv[1]) * height));

        // A bounded sample measures tonal spread, dark accents, and small white cutouts before the pixel pass.
        int grid = 24;
        int visible = 0, dark = 0, vivid = 0, white = 0, lumCount = 0;
        float[] lums = new float[grid * grid];
        for (int row = 0; row < grid; row++) {
            int offset = sampleCoordinate(row, height, grid) * width;
            for (int col = 0; col < grid; col++) {
                int pixel = srcPixels[offset + sampleCoordinate(col, width, grid)];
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
        float span = Math.max(1f, p90 - p10);
        boolean smallWhiteCutout = white > 0 && white <= visible * .16f && vivid >= visible * .32f;
        boolean largeWhiteGraphic = !smallWhiteCutout && white > visible * .16f && white <= visible * .42f && vivid >= visible * .35f;
        boolean recessDark = !smallWhiteCutout && dark > 0 && dark <= visible * .28f && median >= 96f;
        boolean hasTonalLayers = (p90 - p10) >= 42f;
        float darkHigh = Math.min(72f, median - 28f);
        float darkLow = Math.max(8f, darkHigh - 44f);
        int seamStep = Math.max(1, Math.round(Math.min(width, height) * 0.008f));
        float depth = 1f - 0.55f * tintFactor;
        for (int y = 0, index = 0; y < height; y++) {
            float sheen = y / (float) Math.max(1, height - 1);
            int tintPearl = Color.rgb(242 - Math.round(sheen * 15), 249 - Math.round(sheen * 10), 255);
            for (int x = 0; x < width; x++, index++) {
                int pixel = srcPixels[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                if (effFgStyle == IconTone.FG_TINTED_GLASS) {
                    float mixRatio = .14f + .72f * tintFactor;
                    float alphaScale = .76f + .20f * tintFactor;
                    outPixels[index] = mixRgb(tintPearl, pixel, mixRatio, Math.round(alpha * alphaScale));
                    continue;
                }

                float lightness = luminance(pixel);
                float tone = hasTonalLayers
                        ? Math.max(0f, Math.min(1f, (lightness - p10) / span))
                        : smoothStep(35f, 230f, lightness);
                if (largeWhiteGraphic) {
                    tone = 0.18f + 0.82f * tone;
                }
                float cutout = 1f;
                if (recessDark) {
                    float darkCut = 1f - smoothStep(darkLow, Math.max(darkLow + 20f, darkHigh), lightness);
                    cutout *= 1f - .88f * darkCut;
                }
                if (smallWhiteCutout) {
                    int minChannel = Math.min(Color.red(pixel), Math.min(Color.green(pixel), Color.blue(pixel)));
                    float whiteMark = smoothStep(175f, 238f, minChannel);
                    cutout *= 1f - .82f * whiteMark;
                }
                if (alpha >= 160) {
                    float maxJump = 0f;
                    int r0 = Color.red(pixel), g0 = Color.green(pixel), b0 = Color.blue(pixel);
                    int[] sdx = {seamStep, -seamStep, 0, 0};
                    int[] sdy = {0, 0, seamStep, -seamStep};
                    for (int sd = 0; sd < 4; sd++) {
                        int nx = x + sdx[sd], ny = y + sdy[sd];
                        if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                        int np = srcPixels[ny * width + nx];
                        if (Color.alpha(np) >= 160) {
                            int dr = Math.abs(r0 - Color.red(np));
                            int dg = Math.abs(g0 - Color.green(np));
                            int db = Math.abs(b0 - Color.blue(np));
                            float meanDiff = (dr + dg + db) / (3f * 255f);
                            float maxChDiff = Math.max(dr, Math.max(dg, db)) / 255f;
                            float diff = Math.max(meanDiff, maxChDiff * 0.72f);
                            if (diff > maxJump) maxJump = diff;
                        }
                    }
                    if (maxJump > 0.11f) {
                        float seam = smoothStep(0.11f, 0.28f, maxJump);
                        cutout *= 1f - (largeWhiteGraphic ? (0.68f * depth + 0.22f) : (0.58f * depth + 0.18f)) * seam;
                    }
                }
                cutout = Math.max(.06f, Math.min(1f, cutout));
                if (effFgStyle == IconTone.FG_DUOTONE) {
                    float gx = (x - width * 0.5f) * (-lv[0]);
                    float gy = (y - height * 0.5f) * (-lv[1]);
                    float g = Math.max(0f, Math.min(1f, 0.5f + (gx + gy) / gradDenom));
                    int baseGrad = mixArgb(withAlpha(fgCustomColor, 255), withAlpha(fgSecondaryColor, 255), g);
                    float bodyOp = hasTonalLayers ? (0.90f + 0.10f * tone) : 1f;
                    int shaded = tone < 0.5f
                            ? mixRgb(baseGrad, 0x0A1220, (0.5f - tone) * 0.52f * depth, 255)
                            : mixRgb(baseGrad, Color.WHITE, (tone - 0.5f) * 0.60f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_CUSTOM) {
                    float bodyOp = hasTonalLayers ? (0.90f + 0.10f * tone) : 1f;
                    int baseCustom = withAlpha(fgCustomColor, 255);
                    int shaded = tone < 0.5f
                            ? mixRgb(baseCustom, 0x0A1220, (0.5f - tone) * 0.62f * depth, 255)
                            : mixRgb(baseCustom, Color.WHITE, (tone - 0.5f) * 0.68f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_CHARCOAL) {
                    float bodyOp = hasTonalLayers ? (0.90f + 0.10f * (1f - tone)) : 1f;
                    int shaded = mixRgb(CHARCOAL, 0x6A768C, tone * 0.88f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_WHITE) {
                    float bodyOp = hasTonalLayers ? (0.68f + 0.32f * tone) : 1f;
                    float whiteMix = Math.max(0f, Math.min(1f, 1f - (1f - tone) * 0.72f * depth));
                    int shaded = mixRgb(0xC8D6E8, Color.WHITE, whiteMix, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else {
                    float baseOp = .76f + .20f * tintFactor;
                    float bodyOp = hasTonalLayers ? (baseOp + (1f - baseOp) * smoothStep(0f, 1f, tone)) : 1f;
                    float spread = .5f + tintFactor;
                    int pearl = limit(Math.round(255 - (44 * (1f - tone) + 8 * sheen) * spread), 184, 255);
                    outPixels[index] = Color.argb(Math.round(alpha * bodyOp * cutout), pearl,
                            Math.min(255, pearl + 3), Math.min(255, pearl + 7));
                }
            }
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(outPixels, 0, width, 0, 0, width, height);
        return result;
    }

    /** Single-pass directional alpha-edge and micro-luminance emboss for 3D carved glass feel. */
    private static Bitmap applyForegroundEmboss(Bitmap source, int fgEmboss, int lightAngle) {
        if (fgEmboss <= 0 || source == null || source.isRecycled()) return source;
        int width = source.getWidth(), height = source.getHeight();
        if (width < 3 || height < 3) return source;
        int[] src = new int[width * height];
        int[] dst = new int[width * height];
        source.getPixels(src, 0, width, 0, 0, width, height);
        float[] lv = lightVector(lightAngle);
        int step = Math.max(1, Math.round(Math.min(width, height) * 0.011f));
        int dx = Math.round(lv[0] * step);
        int dy = Math.round(lv[1] * step);
        if (dx == 0 && dy == 0) {
            dx = lv[0] >= 0 ? step : -step;
            dy = lv[1] >= 0 ? step : -step;
        }
        float strength = limit(fgEmboss, 0, 100) / 100f;
        for (int y = 0, index = 0; y < height; y++) {
            int yPos = limit(y + dy, 0, height - 1) * width;
            int yNeg = limit(y - dy, 0, height - 1) * width;
            for (int x = 0; x < width; x++, index++) {
                int pixel = src[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                int xPos = limit(x + dx, 0, width - 1);
                int xNeg = limit(x - dx, 0, width - 1);
                int pLit = src[yPos + xPos];
                int pDark = src[yNeg + xNeg];
                float aLit = Color.alpha(pLit) / 255f;
                float aDark = Color.alpha(pDark) / 255f;
                float lLit = luminance(pLit) / 255f * aLit;
                float lDark = luminance(pDark) / 255f * aDark;
                float edgeDiff = (aDark - aLit) * 0.90f + (lDark - lLit) * 0.35f;
                if (Math.abs(edgeDiff) < 0.02f) {
                    dst[index] = pixel;
                    continue;
                }
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                int outA = alpha;
                if (edgeDiff > 0f) {
                    float amt = Math.min(0.76f, edgeDiff * strength * 0.78f);
                    r = Math.round(r + (255 - r) * amt);
                    g = Math.round(g + (255 - g) * amt);
                    b = Math.round(b + (255 - b) * amt);
                    outA = limit(Math.round(alpha + (255 - alpha) * amt * 0.55f), 0, 255);
                } else {
                    float amt = Math.min(0.62f, -edgeDiff * strength * 0.62f);
                    r = Math.round(r * (1f - amt) + 12 * amt);
                    g = Math.round(g * (1f - amt) + 22 * amt);
                    b = Math.round(b * (1f - amt) + 42 * amt);
                }
                dst[index] = Color.argb(outA, limit(r, 0, 255), limit(g, 0, 255), limit(b, 0, 255));
            }
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(dst, 0, width, 0, 0, width, height);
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
        IconBackdrop plateCfg = b == null ? NONE : b;
        IconTone toneCfg = tone == null ? IconTone.DEFAULT : tone;
        boolean hasPlate = plateCfg.hasPlate();
        RectF card = hasPlate ? cardRect(bounds, plateCfg) : bounds;
        Path plate = hasPlate ? buildPlatePath(card, plateCfg.corner, plateCfg.squircle) : null;
        boolean glass = plateCfg.isGlass();
        boolean outline = plateCfg.isOutline();
        boolean brandColor = false;
        int fgStyle = toneCfg.resolvedFgStyle(plateCfg);
        int lightAngle = hasPlate ? plateCfg.lightAngle : toneCfg.fgLightAngle;
        Paint platePaint = hasPlate ? new Paint(Paint.ANTI_ALIAS_FLAG) : null;
        if (hasPlate && !outline) {
            drawPlateShadow(canvas, bounds, card, plate, platePaint, plateCfg.shadow / 100f);
            if (glass) {
                drawGlassFill(canvas, card, plate, platePaint, plateCfg, source);
                drawGlassCaustics(canvas, card, plate, platePaint, plateCfg, toneCfg, source);
                if (fgStyle == IconTone.FG_AUTO) {
                    fgStyle = IconTone.FG_FROSTED_WHITE;
                }
            } else {
                int[] palette = solidColors(plateCfg, source);
                brandColor = palette[2] != 0;
                drawSolidFill(canvas, card, plate, platePaint, plateCfg, palette[0], palette[1]);
                if (fgStyle == IconTone.FG_AUTO && brandColor) {
                    fgStyle = plateCfg.brandMode == BRAND_MODE_MIX ? IconTone.FG_MONO_WHITE
                            : contrastingForeground(palette[0], palette[1]);
                }
            }
            drawInnerGlow(canvas, card, plate, platePaint, plateCfg, brandColor);
            if (plateCfg.plateTexture != TEXTURE_NONE && plateCfg.plateTextureStrength > 0) {
                drawPlateTexture(canvas, card, plate, platePaint, plateCfg);
            }
            if (glass && plateCfg.specularSweep > 0) {
                drawGlassSpecularSweep(canvas, card, plate, platePaint, plateCfg);
            }
        } else if (hasPlate && outline && plateCfg.fillOpacity > 0) {
            int backingAlpha = limit(Math.round(190 * (plateCfg.fillOpacity / 100f)), 0, 255);
            int backingColor;
            if (plateCfg.glassTint == GLASS_TINT_BRAND) {
                backingColor = mixRgb(resolveTintColor(plateCfg, source), 0xFF0A101D, 0.72f, backingAlpha);
            } else if (plateCfg.glassTint == GLASS_TINT_CUSTOM) {
                backingColor = mixRgb(plateCfg.customColor, 0xFF0A101D, 0.72f, backingAlpha);
            } else {
                backingColor = withAlpha(0x0B1220, backingAlpha);
            }
            platePaint.setStyle(Paint.Style.FILL);
            platePaint.setShader(null);
            platePaint.setColor(backingColor);
            canvas.drawPath(plate, platePaint);
        }
        boolean lightTone = false, lightShadow = false;
        boolean frostLightPlate = plateCfg.isGlass() && plateCfg.glassTint == GLASS_TINT_FROST && plateCfg.fillOpacity >= 45;
        if (((plateCfg.style == STYLE_BRAND && !brandColor) || frostLightPlate)
                && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO)) {
            boolean[] lightGuard = analyzeLightPlateGuard(source);
            lightTone = lightGuard[0];
            lightShadow = lightGuard[1];
        }
        Bitmap foreground;
        int darkClass = DARK_FG_NONE;
        if (plateCfg.style == STYLE_DARK && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO)) {
            darkClass = classifyDarkForeground(source);
            foreground = liftDarkForeground(source, darkClass);
        } else if (lightTone) {
            foreground = toneLightForeground(source);
        } else {
            foreground = transformForeground(source, fgStyle, toneCfg.fgTint,
                    toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, lightAngle);
        }
        if (toneCfg.colorHarmony > IconTone.HARMONY_NONE && toneCfg.colorHarmonyStrength > 0
                && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO || fgStyle == IconTone.FG_TINTED_GLASS)
                && foreground != null && !foreground.isRecycled()) {
            Bitmap harmonized = applyColorHarmony(foreground, toneCfg.colorHarmony,
                    toneCfg.colorHarmonyStrength, toneCfg.fgCustomColor);
            if (harmonized != foreground) {
                if (foreground != source) foreground.recycle();
                foreground = harmonized;
            }
        }
        if (toneCfg.fgEmboss > 0 && foreground != null && !foreground.isRecycled()) {
            Bitmap embossed = applyForegroundEmboss(foreground, toneCfg.fgEmboss, lightAngle);
            if (embossed != foreground) {
                if (foreground != source) foreground.recycle();
                foreground = embossed;
            }
        }
        Bitmap drawn = foreground;
        int checkpoint = canvas.save();
        try {
            if (hasPlate) canvas.clipPath(plate);
            else canvas.clipRect(bounds);
            float fit = Math.min(card.width() / source.getWidth(), card.height() / source.getHeight());
            float scale = fit * (hasPlate ? plateCfg.iconScaleFactor() : 1f) * toneCfg.scaleFactor();
            float hw = source.getWidth() * scale / 2f, hh = source.getHeight() * scale / 2f;
            float[] offset = hasPlate ? opticalOffset(source, card, hw * 2f, hh * 2f) : new float[]{0f, 0f};
            RectF dest = new RectF(
                    card.centerX() - hw + offset[0],
                    card.centerY() - hh + offset[1],
                    card.centerX() + hw + offset[0],
                    card.centerY() + hh + offset[1]);
            if (dest.width() >= 16f && foreground.getWidth() > dest.width() * 2.1f && foreground.getHeight() > dest.height() * 2.1f) {
                drawn = Bitmap.createScaledBitmap(foreground, Math.max(1, foreground.getWidth() / 2),
                        Math.max(1, foreground.getHeight() / 2), true);
            }
            if (toneCfg.fgGlow > 0 && dest.width() >= 16f) {
                float glowStrength = toneCfg.fgGlow / 100f;
                int glowColor;
                if (fgStyle == IconTone.FG_MONO_CUSTOM || fgStyle == IconTone.FG_OUTLINE_CUSTOM) {
                    glowColor = boostGlowColor(toneCfg.fgCustomColor);
                } else if (fgStyle == IconTone.FG_DUOTONE) {
                    glowColor = boostGlowColor(mixArgb(toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, 0.5f));
                } else if (fgStyle == IconTone.FG_MONO_WHITE || fgStyle == IconTone.FG_FROSTED_WHITE
                        || fgStyle == IconTone.FG_OUTLINE_WHITE) {
                    glowColor = 0xFFDCEBFF;
                } else if (fgStyle == IconTone.FG_MONO_CHARCOAL) {
                    glowColor = 0xFF64748B;
                } else {
                    glowColor = boostGlowColor(resolveTintColor(plateCfg, source));
                }
                float ratio = 64f / Math.max(1, Math.max(drawn.getWidth(), drawn.getHeight()));
                int sw = Math.max(1, Math.round(drawn.getWidth() * ratio));
                int sh = Math.max(1, Math.round(drawn.getHeight() * ratio));
                Bitmap small = Bitmap.createScaledBitmap(drawn, sw, sh, true);
                try {
                    drawAmbientGlowLayer(canvas, small, dest, 10.5f, glowColor, Math.round(135 * glowStrength));
                    drawAmbientGlowLayer(canvas, small, dest, 4.2f, glowColor, Math.round(92 * glowStrength));
                } finally {
                    if (small != drawn) small.recycle();
                }
            } else if (plateCfg.style == STYLE_DARK && plateCfg.ambientGlow > 0 && dest.width() >= 16f) {
                float glowStrength = plateCfg.ambientGlow / 100f;
                int rawTint = resolveTintColor(plateCfg,
                        fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO ? foreground : source);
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
            paint.setColorFilter(toneCfg.filter);
            if (toneCfg.fgOpacity < IconTone.MAX_FG_OPACITY) {
                paint.setAlpha(Math.round(paint.getAlpha() * (toneCfg.fgOpacity / 100f)));
            }
            int fgShadow = toneCfg.resolvedFgShadow(plateCfg);
            if (fgShadow > 0) {
                float sh = fgShadow / 100f;
                float[] lv = lightVector(lightAngle);
                float refSide = Math.min(card.width(), card.height());
                float dist = refSide * (.006f + .020f * sh);
                boolean crispWhite = fgStyle == IconTone.FG_FROSTED_WHITE || fgStyle == IconTone.FG_MONO_WHITE;
                float blurRadius = refSide * (crispWhite ? (.008f + .020f * sh) : (.010f + .030f * sh));
                paint.setShadowLayer(blurRadius, -lv[0] * dist, -lv[1] * dist,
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
        if (hasPlate) {
            drawPlateRim(canvas, card, platePaint, plateCfg, brandColor, source);
            if (glass && plateCfg.chromatic > 0) drawDispersion(canvas, card, platePaint, plateCfg);
        }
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
        int[] auroraColors = null;
        boolean warmBrandGlass = false;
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
            case GLASS_TINT_BRAND: {
                int tint = resolveTintColor(b, source);
                float[] hsv = new float[3];
                Color.colorToHSV(tint, hsv);
                if (hsv[0] >= 8f && hsv[0] <= 76f && hsv[1] >= 0.30f) {
                    warmBrandGlass = true;
                    // Yellow/orange composited at low alpha over dark navy collapses to olive brown;
                    // boost effective optical density so warm tinted glass reads luminous amber-gold.
                    float warmStrength = Math.min(1f, strength * 1.48f);
                    hsv[1] = Math.min(1f, Math.max(0.80f, hsv[1] * 1.10f));
                    hsv[2] = Math.max(0.98f, hsv[2]);
                    int lifted = Color.HSVToColor(hsv);
                    float[] botHsv = new float[]{Math.max(16f, hsv[0] - 8f), Math.min(1f, hsv[1] * 1.04f), Math.max(0.90f, hsv[2] * 0.94f)};
                    int warmBot = Color.HSVToColor(botHsv);
                    top = mixRgb(lifted, 0xFFFFF8E0, .34f, limit(Math.round(252 * warmStrength), 0, 255));
                    center = scaledAlpha(lifted, 232, warmStrength);
                    bottom = mixRgb(warmBot, 0xFFFFC233, .22f, limit(Math.round(240 * warmStrength), 0, 255));
                } else {
                    top = mixRgb(tint, Color.WHITE, .24f, limit(Math.round(244 * strength), 0, 255));
                    center = scaledAlpha(tint, 188, strength);
                    bottom = mixRgb(tint, Color.BLACK, .08f, limit(Math.round(202 * strength), 0, 255));
                }
                break;
            }
            case GLASS_TINT_CUSTOM:
                int custom = b.customColor;
                if (b.dualColorPlate) {
                    int sec = b.secondaryColor;
                    top = withAlpha(custom, limit(Math.round(224 * strength), 0, 255));
                    center = mixRgb(custom, sec, 0.5f, limit(Math.round(188 * strength), 0, 255));
                    bottom = withAlpha(sec, limit(Math.round(218 * strength), 0, 255));
                } else {
                    top = mixRgb(custom, Color.WHITE, .26f, limit(Math.round(238 * strength), 0, 255));
                    center = scaledAlpha(custom, 188, strength);
                    bottom = mixRgb(custom, Color.BLACK, .18f, limit(Math.round(212 * strength), 0, 255));
                }
                break;
            case GLASS_TINT_AURORA:
                auroraColors = new int[]{
                        scaledAlpha(0x9EEBFF, 224, strength),
                        scaledAlpha(0xB79CFF, 186, strength),
                        scaledAlpha(0xF4A8E8, 176, strength),
                        scaledAlpha(0x7DD8FF, 214, strength),
                };
                top = auroraColors[0];
                center = auroraColors[1];
                bottom = auroraColors[3];
                break;
            case GLASS_TINT_ROSE_GOLD:
                auroraColors = new int[]{
                        scaledAlpha(0xFFF1D6, 224, strength),
                        scaledAlpha(0xF6C89F, 192, strength),
                        scaledAlpha(0xE8A87C, 182, strength),
                        scaledAlpha(0xFCE6C2, 214, strength),
                };
                top = auroraColors[0];
                center = auroraColors[1];
                bottom = auroraColors[3];
                break;
            case GLASS_TINT_FROST:
                top = scaledAlpha(0xFFFFFF, 238, strength);
                center = scaledAlpha(0xF3F7FC, 196, strength);
                bottom = scaledAlpha(0xE4EEF9, 220, strength);
                break;
            default:
                top = scaledAlpha(0xF2FAFF, 224, strength);
                center = scaledAlpha(0xF7FCFF, 132, strength);
                bottom = scaledAlpha(0xE1F5FF, 198, strength);
                break;
        }
        float gradDiff = (b.plateGradient - 50) / 50f;
        if (auroraColors != null) {
            if (gradDiff < 0f) {
                float flat = -gradDiff;
                for (int i = 0; i < auroraColors.length; i++) {
                    auroraColors[i] = mixArgb(auroraColors[i], center, flat * .75f);
                }
            } else if (gradDiff > 0f) {
                auroraColors[0] = mixArgb(auroraColors[0], withAlpha(Color.WHITE, Color.alpha(auroraColors[0])), gradDiff * .24f);
                auroraColors[3] = mixArgb(auroraColors[3], withAlpha(0x0B1530, Color.alpha(auroraColors[3])), gradDiff * .22f);
            }
        } else if (gradDiff < 0f) {
            float flat = -gradDiff;
            top = mixArgb(top, center, flat);
            bottom = mixArgb(bottom, center, flat);
        } else if (gradDiff > 0f) {
            top = mixArgb(top, withAlpha(Color.WHITE, Color.alpha(top)), gradDiff * .24f);
            int shadowMix = warmBrandGlass ? 0xFF8A4B00 : 0x081527;
            bottom = mixArgb(bottom, withAlpha(shadowMix, Color.alpha(bottom)), gradDiff * (warmBrandGlass ? .18f : .28f));
        }
        if (b.glassTint == GLASS_TINT_ICE) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1F42, 68, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == GLASS_TINT_AURORA) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1530, 44, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == GLASS_TINT_ROSE_GOLD) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x1C1108, 36, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == GLASS_TINT_CUSTOM && relativeLuminance(b.customColor) < 0.25) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1424, 60, strength));
            canvas.drawPath(plate, paint);
        }
        paint.setColor(Color.WHITE);
        if (auroraColors != null) {
            paint.setShader(directional(card, b.lightAngle, auroraColors, new float[]{0f, 0.34f, 0.68f, 1f}));
        } else {
            paint.setShader(directional(card, b.lightAngle, new int[]{top, center, bottom}, new float[]{0, .55f, 1}));
        }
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
            int tint = resolveTintColor(b, source);
            return new int[]{mixRgb(Color.WHITE, tint, .17f - .12f * gradient, 255),
                    mixRgb(Color.WHITE, tint, .17f + .14f * gradient, 255), 0};
        }
        if (b.brandMode == BRAND_MODE_CUSTOM) {
            if (b.dualColorPlate) {
                return new int[]{withAlpha(b.customColor, 255), withAlpha(b.secondaryColor, 255), 1};
            }
            int lift = Math.round(12 + gradient * 36);
            return new int[]{shiftRgb(b.customColor, lift), shiftRgb(b.customColor, -Math.round(.85f * lift)), 1};
        }
        if (b.brandMode == BRAND_MODE_ALL) {
            float[] hsv = new float[3];
            Color.colorToHSV(resolveTintColor(b, source), hsv);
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
        return 1.05 / background >= background / charcoal ? IconTone.FG_MONO_WHITE : IconTone.FG_MONO_CHARCOAL;
    }

    static double relativeLuminance(int color) {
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
        boolean aurora = b.glassTint == GLASS_TINT_AURORA;
        float boost = aurora ? 1.2f : 1f;
        float rimScale = .6f + .4f * (b.rimWidth / 100f);
        float offset = Math.min(1.6f * boost, card.width() / 6f) * rimScale;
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
        paint.setShader(directional(card, b.lightAngle,
                new int[]{scaledAlpha(0x91F2FF, Math.round(126 * boost), strength), 0x0091F2FF},
                new float[]{0, .68f}));
        canvas.drawPath(fringe, paint);
        fringe.offset(-2f * ox, -2f * oy);
        paint.setShader(directional(card, b.lightAngle,
                new int[]{0x00FFC2EF, scaledAlpha(0xFFC2EF, Math.round(113 * boost), strength)},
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

    private static void drawGlassCaustics(Canvas canvas, RectF card, Path plate, Paint paint,
                                          IconBackdrop b, IconTone t, Bitmap source) {
        if (!b.isGlass() || b.caustics <= 0) return;
        float strength = b.caustics / 100f;
        int rawTint = t.fgStyle == IconTone.FG_MONO_CUSTOM ? t.fgCustomColor : resolveTintColor(b, source);
        int causticColor = boostGlowColor(rawTint);
        float[] lv = lightVector(b.lightAngle);
        float cx = card.centerX() - lv[0] * card.width() * 0.24f;
        float cy = card.centerY() - lv[1] * card.height() * 0.28f;
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new RadialGradient(cx, cy, card.width() * 0.62f,
                    scaledAlpha(causticColor, 128, strength), withAlpha(causticColor, 0),
                    Shader.TileMode.CLAMP));
            canvas.drawPath(plate, paint);
            float coreX = card.centerX() - lv[0] * card.width() * 0.32f;
            float coreY = card.centerY() - lv[1] * card.height() * 0.35f;
            int brightCore = mixRgb(causticColor, Color.WHITE, 0.38f, limit(Math.round(98 * strength), 0, 255));
            paint.setShader(new RadialGradient(coreX, coreY, card.width() * 0.32f,
                    brightCore, withAlpha(brightCore, 0), Shader.TileMode.CLAMP));
            canvas.drawPath(plate, paint);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(checkpoint);
        }
    }

    private static void drawGlassSpecularSweep(Canvas canvas, RectF card, Path plate, Paint paint,
                                               IconBackdrop b) {
        if (!b.isGlass() || b.specularSweep <= 0) return;
        float strength = b.specularSweep / 100f;
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            canvas.rotate(b.lightAngle, card.centerX(), card.centerY());
            float w = card.width(), h = card.height();
            RectF oval = new RectF(
                    card.centerX() - w * 0.78f,
                    card.top - h * 0.42f,
                    card.centerX() + w * 0.78f,
                    card.top + h * 0.46f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(
                    card.centerX(), card.top,
                    card.centerX(), card.top + h * 0.44f,
                    new int[]{
                        scaledAlpha(Color.WHITE, 126, strength),
                        scaledAlpha(0xE8F7FF, 44, strength),
                        0x00FFFFFF
                    },
                    new float[]{0f, 0.56f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.drawOval(oval, paint);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(checkpoint);
        }
    }

    private static void drawPlateRim(Canvas canvas, RectF card, Paint paint, IconBackdrop b,
                                     boolean brandColor, Bitmap source) {
        if (!b.hasPlate() || b.rim == 0) return;
        boolean glass = b.isGlass();
        boolean outline = b.isOutline();
        float strength = b.rim / 100f;
        float baseWidth = Math.max(.85f, card.width() * (outline ? .028f : glass ? .017f : .009f));
        float width = Math.min(card.width() / 4f, Math.max(.65f, baseWidth * (b.rimWidth / 100f)));
        RectF edge = new RectF(card);
        edge.inset(width / 2f, width / 2f);
        Path rim = buildPlatePath(edge, b.corner, b.squircle);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        if (outline) {
            boolean dualOutline = b.glassTint == GLASS_TINT_CUSTOM && b.dualColorPlate;
            int baseColor;
            if (b.glassTint == GLASS_TINT_BRAND) {
                baseColor = boostGlowColor(resolveTintColor(b, source));
            } else if (b.glassTint == GLASS_TINT_CUSTOM) {
                baseColor = b.customColor;
            } else {
                baseColor = 0xE8F4FF;
            }
            int secColor = dualOutline ? b.secondaryColor : baseColor;
            if (b.ambientGlow > 0) {
                float glowRadius = Math.max(2f, card.width() * 0.036f);
                int gAlpha = limit(Math.round(165 * (b.ambientGlow / 100f) * strength), 0, 255);
                paint.setMaskFilter(new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL));
                if (dualOutline) {
                    paint.setShader(directional(card, b.lightAngle,
                            new int[]{withAlpha(baseColor, gAlpha), withAlpha(secColor, gAlpha)},
                            new float[]{0f, 1f}));
                } else {
                    paint.setShader(null);
                    paint.setColor(withAlpha(baseColor, gAlpha));
                }
                canvas.drawPath(rim, paint);
                paint.setMaskFilter(null);
            }
            if (dualOutline) {
                int lit = mixRgb(baseColor, Color.WHITE, 0.36f, limit(Math.round(244 * strength), 0, 255));
                int mid = mixRgb(baseColor, secColor, 0.5f, limit(Math.round(170 * strength), 0, 255));
                int tail = mixRgb(secColor, Color.WHITE, 0.28f, limit(Math.round(230 * strength), 0, 255));
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{lit, mid, tail}, new float[]{0f, 0.5f, 1f}));
            } else {
                int lit = mixRgb(baseColor, Color.WHITE, 0.42f, limit(Math.round(244 * strength), 0, 255));
                int mid = withAlpha(baseColor, limit(Math.round(138 * strength), 0, 255));
                int tail = mixRgb(baseColor, Color.WHITE, 0.22f, limit(Math.round(204 * strength), 0, 255));
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{lit, mid, scaledAlpha(baseColor, 76, strength), mid, tail},
                        new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}));
            }
            canvas.drawPath(rim, paint);
            paint.setShader(null);
            return;
        }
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

    /** Extracts crisp alpha-contour and internal color-seam wireframe from a transparent mark. */
    private static Bitmap extractWireframeForeground(Bitmap source, int fgStyle, int fgTint, int fgCustomColor) {
        int width = source.getWidth(), height = source.getHeight();
        if (width < 4 || height < 4) return source;
        int[] src = new int[width * height];
        int[] dst = new int[width * height];
        source.getPixels(src, 0, width, 0, 0, width, height);
        float tintFactor = limit(fgTint, 0, 100) / 100f;
        int radius = Math.max(1, Math.min(6, Math.round(Math.min(width, height) * (0.013f + 0.020f * tintFactor))));
        int diag = Math.max(1, Math.round(radius * 0.71f));
        int[] dx = {radius, -radius, 0, 0, diag, -diag, diag, -diag};
        int[] dy = {0, 0, radius, -radius, diag, diag, -diag, -diag};
        float[] hsv = new float[3];
        for (int y = 0, index = 0; y < height; y++) {
            for (int x = 0; x < width; x++, index++) {
                int pixel = src[index];
                int alpha = Color.alpha(pixel);
                if (alpha < 20) continue;
                int maxAlphaDiff = 0;
                float maxColorDiff = 0f;
                int r0 = Color.red(pixel), g0 = Color.green(pixel), b0 = Color.blue(pixel);
                for (int d = 0; d < 8; d++) {
                    int nx = x + dx[d], ny = y + dy[d];
                    int nPixel = (nx < 0 || nx >= width || ny < 0 || ny >= height) ? 0 : src[ny * width + nx];
                    int nAlpha = Color.alpha(nPixel);
                    int aDiff = Math.abs(alpha - nAlpha);
                    if (aDiff > maxAlphaDiff) maxAlphaDiff = aDiff;
                    if (nAlpha >= 140 && alpha >= 140) {
                        int dr = Math.abs(r0 - Color.red(nPixel));
                        int dg = Math.abs(g0 - Color.green(nPixel));
                        int db = Math.abs(b0 - Color.blue(nPixel));
                        float meanDiff = (dr + dg + db) / (3f * 255f);
                        float maxChDiff = Math.max(dr, Math.max(dg, db)) / 255f;
                        float cDiff = Math.max(meanDiff, maxChDiff * 0.78f);
                        if (cDiff > maxColorDiff) maxColorDiff = cDiff;
                    }
                }
                float alphaEdge = smoothStep(48f, 180f, maxAlphaDiff);
                float colorEdge = maxColorDiff > 0.13f ? smoothStep(0.13f, 0.27f, maxColorDiff) * 0.96f : 0f;
                float edge = Math.max(alphaEdge, colorEdge);
                if (edge <= 0.04f) continue;
                int outColor;
                if (fgStyle == IconTone.FG_OUTLINE_WHITE) {
                    outColor = 0xFFF4FAFF;
                } else if (fgStyle == IconTone.FG_OUTLINE_CUSTOM) {
                    outColor = mixRgb(fgCustomColor, Color.WHITE, 0.14f, 255);
                } else {
                    Color.colorToHSV(pixel, hsv);
                    if (hsv[1] < 0.18f && hsv[2] < 0.55f) {
                        outColor = 0xFFE6EFFB;
                    } else {
                        hsv[1] = Math.min(1f, hsv[1] * 1.14f);
                        hsv[2] = Math.max(0.88f, hsv[2]);
                        outColor = Color.HSVToColor(hsv);
                        float outLum = luminance(outColor);
                        if (outLum < 178f) {
                            float lift = Math.max(0f, Math.min(0.50f, (178f - outLum) / 195f));
                            outColor = mixRgb(outColor, Color.WHITE, lift, 255);
                        }
                    }
                }
                dst[index] = withAlpha(outColor, limit(Math.round(edge * 255f), 0, 255));
            }
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(dst, 0, width, 0, 0, width, height);
        return result;
    }

    /** Softly harmonizes original colors into a unified atmospheric palette while preserving icon identity. */
    private static Bitmap applyColorHarmony(Bitmap source, int mode, int strengthPct, int anchorColor) {
        if (mode <= IconTone.HARMONY_NONE || strengthPct <= 0) return source;
        int width = source.getWidth(), height = source.getHeight();
        int[] src = new int[width * height];
        int[] dst = new int[width * height];
        source.getPixels(src, 0, width, 0, 0, width, height);
        float s = limit(strengthPct, 0, 100) / 100f;
        float[] hsv = new float[3];
        float[] anchorHsv = new float[3];
        if (mode == IconTone.HARMONY_WALLPAPER) {
            Color.colorToHSV(withAlpha(anchorColor, 255), anchorHsv);
        }
        for (int i = 0; i < src.length; i++) {
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) continue;
            int out;
            switch (mode) {
                case IconTone.HARMONY_FILM: {
                    float lum = luminance(pixel) / 255f;
                    int toned = mixRgb(pixel, lum < 0.45f ? 0xFF1F3B4D : 0xFFFFF0D4, 0.22f * s, 255);
                    Color.colorToHSV(toned, hsv);
                    hsv[1] *= (1f - 0.26f * s);
                    hsv[2] = Math.min(0.96f, hsv[2] + (0.04f - lum * 0.02f) * s);
                    out = withAlpha(Color.HSVToColor(hsv), alpha);
                    break;
                }
                case IconTone.HARMONY_MORANDI: {
                    Color.colorToHSV(pixel, hsv);
                    hsv[1] = hsv[1] * (1f - 0.48f * s);
                    hsv[2] = hsv[2] + (0.82f - hsv[2]) * 0.24f * s;
                    int base = Color.HSVToColor(hsv);
                    out = mixRgb(base, 0xFFE6DED8, 0.20f * s, alpha);
                    break;
                }
                case IconTone.HARMONY_WARM_AUTUMN: {
                    Color.colorToHSV(pixel, hsv);
                    float diff = shortestHueDelta(hsv[0], 32f);
                    hsv[0] = (hsv[0] + diff * 0.42f * s + 360f) % 360f;
                    hsv[1] = Math.min(1f, hsv[1] * (1f - 0.14f * s));
                    out = mixRgb(Color.HSVToColor(hsv), 0xFFE6A15C, 0.16f * s, alpha);
                    break;
                }
                case IconTone.HARMONY_CYBER_COOL: {
                    Color.colorToHSV(pixel, hsv);
                    float targetHue = hsv[0] > 235f || hsv[0] < 35f ? 278f : 196f;
                    float diff = shortestHueDelta(hsv[0], targetHue);
                    hsv[0] = (hsv[0] + diff * 0.46f * s + 360f) % 360f;
                    hsv[1] = Math.min(1f, hsv[1] * (1f + 0.08f * s));
                    out = mixRgb(Color.HSVToColor(hsv), 0xFF38BDF8, 0.14f * s, alpha);
                    break;
                }
                case IconTone.HARMONY_WALLPAPER: {
                    Color.colorToHSV(pixel, hsv);
                    float diff = shortestHueDelta(hsv[0], anchorHsv[0]);
                    hsv[0] = (hsv[0] + diff * 0.45f * s + 360f) % 360f;
                    hsv[1] = hsv[1] * (1f - 0.18f * s) + anchorHsv[1] * 0.18f * s;
                    out = withAlpha(Color.HSVToColor(hsv), alpha);
                    break;
                }
                default:
                    out = pixel;
                    break;
            }
            dst[i] = out;
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(dst, 0, width, 0, 0, width, height);
        return result;
    }

    private static float shortestHueDelta(float from, float to) {
        float d = (to - from) % 360f;
        if (d > 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    private static void drawPlateTexture(Canvas canvas, RectF card, Path plate, Paint paint, IconBackdrop b) {
        Bitmap tile = getTextureTile(b.plateTexture);
        if (tile == null) return;
        float strength = b.plateTextureStrength / 100f;
        if (strength <= 0f) return;
        int alpha = limit(Math.round((b.plateTexture == TEXTURE_BRUSHED_METAL ? 76
                : b.plateTexture == TEXTURE_MICRO_GRID ? 66 : 54) * strength), 0, 140);
        BitmapShader shader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        if (b.plateTexture == TEXTURE_BRUSHED_METAL) {
            Matrix m = new Matrix();
            m.setRotate((b.lightAngle + 90) % 360, card.centerX(), card.centerY());
            shader.setLocalMatrix(m);
        }
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setAlpha(alpha);
            paint.setShader(shader);
            canvas.drawPath(plate, paint);
        } finally {
            paint.setShader(null);
            paint.setAlpha(255);
            canvas.restoreToCount(checkpoint);
        }
    }

    private static Bitmap getTextureTile(int texture) {
        if (texture == TEXTURE_FROST_GRAIN) {
            Bitmap b = sFrostGrainTile;
            if (b != null) return b;
            synchronized (IconBackdrop.class) {
                if (sFrostGrainTile == null) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(20261225L);
                    for (int i = 0; i < px.length; i++) {
                        int v = rnd.nextBoolean() ? 255 : 0;
                        int a = 40 + rnd.nextInt(110);
                        px[i] = Color.argb(a, v, v, v);
                    }
                    sFrostGrainTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                }
                return sFrostGrainTile;
            }
        }
        if (texture == TEXTURE_BRUSHED_METAL) {
            Bitmap b = sBrushedMetalTile;
            if (b != null) return b;
            synchronized (IconBackdrop.class) {
                if (sBrushedMetalTile == null) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(20260401L);
                    for (int y = 0; y < sz; y++) {
                        int rowBright = rnd.nextBoolean() ? 245 : 18;
                        int rowAlpha = 26 + rnd.nextInt(96);
                        for (int x = 0; x < sz; x++) {
                            int jitter = rnd.nextInt(32) - 16;
                            int a = limit(rowAlpha + jitter, 0, 145);
                            px[y * sz + x] = Color.argb(a, rowBright, rowBright, rowBright);
                        }
                    }
                    sBrushedMetalTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                }
                return sBrushedMetalTile;
            }
        }
        if (texture == TEXTURE_MICRO_GRID) {
            Bitmap b = sMicroGridTile;
            if (b != null) return b;
            synchronized (IconBackdrop.class) {
                if (sMicroGridTile == null) {
                    int sz = 32;
                    int[] px = new int[sz * sz];
                    for (int y = 0; y < sz; y++) {
                        for (int x = 0; x < sz; x++) {
                            int cell = ((x / 4) + (y / 4)) & 1;
                            int u = x & 3, v = y & 3;
                            if (cell == 0) {
                                px[y * sz + x] = (v == 0) ? 0x60FFFFFF : (v == 3 ? 0x58000000 : 0x18FFFFFF);
                            } else {
                                px[y * sz + x] = (u == 0) ? 0x60FFFFFF : (u == 3 ? 0x58000000 : 0x18000000);
                            }
                        }
                    }
                    sMicroGridTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                }
                return sMicroGridTile;
            }
        }
        return null;
    }
}
