package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Immutable adjustable icon backdrop configuration, presets, persistence, and facade.
 * Pixel processing lives in IconForegroundPipeline and geometry/optics in BackdropRenderer.
 */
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
    static final int STYLE_KEYCAP = 9;
    static final int STYLE_BEZEL = 10;
    static final int STYLE_POP = 11;
    static final int STYLE_FRAME = 12;
    static final int STYLE_ACRYLIC = 13;
    static final int STYLE_CARTRIDGE = 14;
    static final int STYLE_SCULPT = 15;
    static final int STYLE_COIN = 16;
    static final int STYLE_CRT = 17;
    static final int STYLE_STAMP = 18;
    static final int STYLE_PRISM = 19;
    static final int STYLE_IMAGE_PLATE = 20;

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
    static final int TEXTURE_PBT_GRAIN = 4;
    static final int TEXTURE_PAPER_FIBER = 5;
    static final int TEXTURE_HALFTONE = 6;
    static final int TEXTURE_SCANLINES = 7;
    static final int TEXTURE_SUNBURST = 8;

    static final int MAX_PLATE_VARIANT = 63, DEFAULT_PLATE_VARIANT = 0;
    static final int DEFAULT_PLATE_DEPTH = 50;

    static final int OVERLAY_NONE = 0;
    static final int OVERLAY_RAINDROPS = 1;
    static final int OVERLAY_GOLD_FLAKES = 2;
    static final int OVERLAY_FROST_RIM = 3;
    static final int OVERLAY_VINTAGE_FILM = 4;
    static final int OVERLAY_RESIN_DOME = 5;
    static final int OVERLAY_GOLD_FRAME = 6;
    static final int OVERLAY_POSTMARK = 7;
    static final int OVERLAY_HOLO_FOIL = 8;
    static final int MAX_PLATE_OVERLAY = OVERLAY_HOLO_FOIL;
    static final int DEFAULT_OVERLAY_STRENGTH = 72;

    static final int MIN_CORNER = 0, MAX_CORNER = 50, DEFAULT_CORNER = 26;
    static final int MIN_ICON_SCALE = 42, MAX_ICON_SCALE = 86, DEFAULT_ICON_SCALE = 68;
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

    // Glass Studio 2.0: 12 stylized procedural architectures + key parametric variants
    static final IconBackdrop KEYCAP_DARK = new IconBackdrop(STYLE_KEYCAP, 24, 70, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            24, 52, 22, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 46, 0, 0,
            TEXTURE_PBT_GRAIN, 48, DEFAULT_SECONDARY_COLOR, false, 0, 0, 55);
    static final IconBackdrop KEYCAP_CREAM = new IconBackdrop(STYLE_KEYCAP, 24, 70, DEFAULT_INSET,
            false, false, 86, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 42, 18, 36, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_PBT_GRAIN, 34, DEFAULT_SECONDARY_COLOR, false, 0, 1, 55);
    static final IconBackdrop KEYCAP_ICE = new IconBackdrop(STYLE_KEYCAP, 24, 70, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_ICE, 42, 34, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            72, 54, 48, 42, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 18, 42, 36,
            TEXTURE_FROST_GRAIN, 36, DEFAULT_SECONDARY_COLOR, false, 0, 2, 55);
    static final IconBackdrop KEYCAP_TWOTONE = new IconBackdrop(STYLE_KEYCAP, 24, 70, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_BRAND, 65, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            28, 52, 20, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 20, 0, 0,
            TEXTURE_PBT_GRAIN, 44, DEFAULT_SECONDARY_COLOR, false, 0, 3, 55);
    static final IconBackdrop BEZEL_GOLD = new IconBackdrop(STYLE_BEZEL, 25, 71, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, 0xFFD4A853,
            18, 58, 28, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 18, 0, 24,
            TEXTURE_SUNBURST, 34, 0xFF6D4D1C, false, 0, 0, 52);
    static final IconBackdrop BEZEL_TITANIUM = new IconBackdrop(STYLE_BEZEL, 25, 71, DEFAULT_INSET,
            false, false, 90, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, 0xFF9AA6B8,
            22, 54, 24, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 10, 0, 24,
            TEXTURE_BRUSHED_METAL, 48, 0xFF5A6373, false, 0, 1, 52);
    static final IconBackdrop BEZEL_ROSE_GOLD = new IconBackdrop(STYLE_BEZEL, 25, 71, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, 0xFFDF9F8E,
            18, 56, 26, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 14, 0, 24,
            TEXTURE_SUNBURST, 30, 0xFF8E5246, false, 0, 2, 52);
    static final IconBackdrop BEZEL_STEEL = new IconBackdrop(STYLE_BEZEL, 25, 71, DEFAULT_INSET,
            false, false, 90, true, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, 0xFFBAC4D2,
            18, 54, 24, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 8, 0, 28,
            TEXTURE_SUNBURST, 26, 0xFF6E7786, false, 0, 3, 52);
    static final IconBackdrop POP_COMIC = new IconBackdrop(STYLE_POP, 24, 71, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_BRAND, 80, 0, BRAND_MODE_MIX, 0xFFFFE047,
            78, 44, 0, 62, DEFAULT_LIGHT_ANGLE, 118, 0, 0, 48,
            TEXTURE_HALFTONE, 62, DEFAULT_SECONDARY_COLOR, false, 0, 0, 54);
    static final IconBackdrop POP_NEWSPAPER = new IconBackdrop(STYLE_POP, 24, 71, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_CLEAR, 80, 0, BRAND_MODE_MIX, 0xFFF2E9D6,
            84, 38, 0, 58, DEFAULT_LIGHT_ANGLE, 118, 0, 0, 20,
            TEXTURE_HALFTONE, 56, DEFAULT_SECONDARY_COLOR, false, 0, 1, 52);
    static final IconBackdrop POLAROID_FRAME = new IconBackdrop(STYLE_FRAME, 20, 71, DEFAULT_INSET,
            false, false, 78, true, GLASS_TINT_BRAND, 28, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 34, 14, 32, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_PAPER_FIBER, 42, DEFAULT_SECONDARY_COLOR, false, 0, 0, 50);
    static final IconBackdrop ACRYLIC_NEON = new IconBackdrop(STYLE_ACRYLIC, 24, 69, DEFAULT_INSET,
            false, false, 92, true, GLASS_TINT_BRAND, 55, 42, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 56, 36, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 74, 52, 52,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 0, 56);
    static final IconBackdrop ACRYLIC_FULL_RIM = new IconBackdrop(STYLE_ACRYLIC, 24, 69, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_BRAND, 62, 48, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 58, 42, 54, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 86, 60, 40,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 1, 56);
    static final IconBackdrop RETRO_CARTRIDGE = new IconBackdrop(STYLE_CARTRIDGE, 20, 72, DEFAULT_INSET,
            false, false, 84, true, GLASS_TINT_BRAND, 24, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 42, 18, 40, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 20, 0, 0,
            TEXTURE_PBT_GRAIN, 36, DEFAULT_SECONDARY_COLOR, false, 0, 0, 52);
    static final IconBackdrop SOFT_SCULPT = new IconBackdrop(STYLE_SCULPT, 26, 73, DEFAULT_INSET,
            false, false, 72, true, GLASS_TINT_BRAND, 18, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            90, 48, 22, 34, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_FROST_GRAIN, 28, DEFAULT_SECONDARY_COLOR, false, 0, 0, 55);
    static final IconBackdrop COIN_MEDALLION = new IconBackdrop(STYLE_COIN, 50, 72, DEFAULT_INSET,
            false, false, 92, false, GLASS_TINT_BRAND, 72, 0, BRAND_MODE_MIX, 0xFFD5DCE6,
            34, 58, 28, 52, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 10, 0, 32,
            TEXTURE_SUNBURST, 38, 0xFF6B778C, false, 0, 0, 54);
    static final IconBackdrop CRT_DISPLAY = new IconBackdrop(STYLE_CRT, 24, 71, DEFAULT_INSET,
            false, false, 88, true, GLASS_TINT_BRAND, 34, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            24, 52, 26, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 68, 0, 44,
            TEXTURE_SCANLINES, 64, DEFAULT_SECONDARY_COLOR, false, 0, 0, 54);
    static final IconBackdrop POSTAGE_STAMP = new IconBackdrop(STYLE_STAMP, 8, 72, DEFAULT_INSET,
            false, false, 80, false, GLASS_TINT_BRAND, 36, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            94, 32, 12, 36, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_PAPER_FIBER, 48, DEFAULT_SECONDARY_COLOR, false, 0, 0, 52);
    static final IconBackdrop ICE_PRISM = new IconBackdrop(STYLE_PRISM, 24, 71, DEFAULT_INSET,
            false, false, 94, true, GLASS_TINT_ICE, 56, 66, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            30, 62, 46, 50, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 48, 68, 56,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 0, 58);

    // 12 specially-tuned AI material plate presets (STYLE_IMAGE_PLATE = 20)
    static final IconBackdrop PLATE_WOOL_FELT = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 0, 50, "");
    static final IconBackdrop PLATE_WOOL_TINTED = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_BRAND, 82, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 0, 50, "");
    static final IconBackdrop PLATE_JADE_WHITE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 40, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 52,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 1, 50, "");
    static final IconBackdrop PLATE_JADE_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 24,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 1, 50, "");
    static final IconBackdrop PLATE_RESIN_FLOWER = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            94, 0, 0, 38, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 76,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 2, 50, "");
    static final IconBackdrop PLATE_STONEWARE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 22,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 3, 50, "");
    static final IconBackdrop PLATE_LEATHER_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 60, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 16,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 4, 50, "");
    static final IconBackdrop PLATE_LEATHER_EMBOSS = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 60, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 10,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 4, 50, "");
    static final IconBackdrop PLATE_CARBON_TITANIUM = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 24, 0, 26,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 5, 50, "");
    static final IconBackdrop PLATE_CARBON_NEON = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 66, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 68, 0, 18,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 5, 50, "");
    static final IconBackdrop PLATE_VINYL_RECORD = new IconBackdrop(STYLE_IMAGE_PLATE, 50, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 30, 0, 32,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 6, 58, "");
    static final IconBackdrop PLATE_WALNUT_BRASS = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            24, 0, 0, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 18,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 7, 50, "");

    // 6 festive red material presets (STYLE_IMAGE_PLATE = 20, variants 8..11)
    static final IconBackdrop PLATE_CINNABAR_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            14, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 32,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 8, 50, "");
    static final IconBackdrop PLATE_CINNABAR_IVORY = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            14, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 28,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 8, 50, "");
    static final IconBackdrop PLATE_BROCADE_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 12,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 9, 50, "");
    static final IconBackdrop PLATE_AGATE_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            24, 0, 0, 56, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 42,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 10, 50, "");
    static final IconBackdrop PLATE_XUAN_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            22, 0, 0, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 8,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 11, 50, "");
    static final IconBackdrop PLATE_XUAN_PAPERCUT = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            22, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 11, 50, "");

    // 12 jewel, porcelain & tactile expansion presets (STYLE_IMAGE_PLATE = 20, variants 12..19)
    static final IconBackdrop PLATE_MOTHER_OF_PEARL_SILVER = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            8, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 30,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 12, 50, "");
    static final IconBackdrop PLATE_MOTHER_OF_PEARL_NEON = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            8, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 72, 0, 26,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 12, 50, "");
    static final IconBackdrop PLATE_PORCELAIN_BLUE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 34,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 13, 50, "");
    static final IconBackdrop PLATE_PORCELAIN_COLOR = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 28,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 13, 50, "");
    static final IconBackdrop PLATE_EMERALD_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            26, 0, 0, 56, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 44,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 14, 50, "");
    static final IconBackdrop PLATE_LAPIS_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 22,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 15, 50, "");
    static final IconBackdrop PLATE_DENIM_WHITE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            20, 0, 0, 54, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 16, 50, "");
    static final IconBackdrop PLATE_DENIM_COLOR = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            20, 0, 0, 52, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 16, 50, "");
    static final IconBackdrop PLATE_FROSTED_ICE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 0, 0, 50, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 42,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 17, 50, "");
    static final IconBackdrop PLATE_HAMMERED_COPPER = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            28, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 24,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 18, 50, "");
    static final IconBackdrop PLATE_ROSE_QUARTZ_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 60, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            74, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 16,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 19, 50, "");
    static final IconBackdrop PLATE_ROSE_QUARTZ_COLOR = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            74, 0, 0, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 14,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 19, 50, "");

    // 6 shaped plate presets (variants 20..23) + 4 three-layer sandwich showcase presets
    static final IconBackdrop PLATE_WAX_SEAL_GOLD = new IconBackdrop(STYLE_IMAGE_PLATE, 50, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 18,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 20, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_WAX_SEAL_IVORY = new IconBackdrop(STYLE_IMAGE_PLATE, 50, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 12,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 20, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_OCTAGON_JADE = new IconBackdrop(STYLE_IMAGE_PLATE, 18, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            84, 0, 0, 52, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 22,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 21, 50, "", OVERLAY_RESIN_DOME, 38);
    static final IconBackdrop PLATE_CLOUD_SILICONE = new IconBackdrop(STYLE_IMAGE_PLATE, 32, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 22, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CLOUD_TINTED = new IconBackdrop(STYLE_IMAGE_PLATE, 32, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_BRAND, 82, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            80, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 22, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_VINTAGE_TICKET = new IconBackdrop(STYLE_IMAGE_PLATE, 14, 45, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 23, 50, "", OVERLAY_POSTMARK, 78);
    static final IconBackdrop PLATE_CARBON_RAINDROPS = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 48, 0, 12,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 5, 50, "", OVERLAY_RAINDROPS, 92);
    static final IconBackdrop PLATE_MOP_GOLD_FLAKES = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            8, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 20,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 12, 50, "", OVERLAY_GOLD_FLAKES, 92);
    static final IconBackdrop PLATE_LAPIS_FROST = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 60, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 14,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 15, 50, "", OVERLAY_FROST_RIM, 92);
    static final IconBackdrop PLATE_CARBON_HOLO = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            18, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 16, 0, 18,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 5, 50, "", OVERLAY_HOLO_FOIL, 48);

    // Wave 3: 12 geek hardware & cozy/shaped presets (variants 24..31)
    static final IconBackdrop PLATE_PCB_CYBER = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 58, 0, 22,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 24, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_PCB_TITANIUM = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 64, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 18, 0, 26,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 24, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CAMERA_LENS = new IconBackdrop(STYLE_IMAGE_PLATE, 50, 50, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            10, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 28, 0, 52,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 25, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CAMERA_SILVER = new IconBackdrop(STYLE_IMAGE_PLATE, 50, 50, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            10, 0, 0, 62, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 50,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 25, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_ANODIZED_ALU = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            86, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 20,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 26, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_BRICK_TINTED = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 46, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_BRAND, 86, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 16,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 27, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_BISCUIT_COCOA = new IconBackdrop(STYLE_IMAGE_PLATE, 22, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 28, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_BISCUIT_ICING = new IconBackdrop(STYLE_IMAGE_PLATE, 22, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            72, 0, 0, 68, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 28, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_TERRAZZO = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 42, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 29, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_BAMBOO_WEAVE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            90, 0, 0, 36, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 30, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CAT_EAR_PINK = new IconBackdrop(STYLE_IMAGE_PLATE, 28, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 28,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 31, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CAT_EAR_TINTED = new IconBackdrop(STYLE_IMAGE_PLATE, 28, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_BRAND, 86, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 0, 0, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 28,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 31, 50, "", OVERLAY_NONE, 0);

    // Wave 4: 12 pack-themed backplates (variants 32..43: line / sticker / mac84)
    static final IconBackdrop PLATE_BLUEPRINT_GRID = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            16, 0, 0, 54, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 28, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 32, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_NEON_BRICK = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            14, 0, 0, 60, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 56, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 33, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CHALK_SLATE = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 56, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            20, 0, 0, 50, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 14, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 34, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_OSCILLOSCOPE_CRT = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            10, 0, 0, 58, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 48, 0, 28,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 35, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_GRID_NOTEBOOK = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 64, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 38, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 36, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CORK_BOARD = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            76, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 37, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_KRAFT_JOURNAL = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            78, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 38, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_SUITCASE_RIBBED = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 62, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            82, 0, 0, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 18,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 39, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_FLOPPY_DISK = new IconBackdrop(STYLE_IMAGE_PLATE, 10, 46, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            86, 0, 0, 48, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 40, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_MAC_BEZEL = new IconBackdrop(STYLE_IMAGE_PLATE, 24, 54, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            88, 0, 0, 46, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 14,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 41, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_TRACTOR_PAPER = new IconBackdrop(STYLE_IMAGE_PLATE, 12, 58, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 38, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 42, 50, "", OVERLAY_NONE, 0);
    static final IconBackdrop PLATE_CLASSIC_WINDOW = new IconBackdrop(STYLE_IMAGE_PLATE, 8, 52, DEFAULT_INSET,
            false, false, 0, false, GLASS_TINT_CLEAR, 0, 0, BRAND_MODE_MIX, DEFAULT_CUSTOM_COLOR,
            92, 0, 0, 44, DEFAULT_LIGHT_ANGLE, DEFAULT_RIM_WIDTH, 0, 0, 0,
            TEXTURE_NONE, 0, DEFAULT_SECONDARY_COLOR, false, 0, 43, 50, "", OVERLAY_NONE, 0);

    final int style, corner, iconScale, outerInset, rim;
    final int glassTint, fillOpacity, chromatic, brandMode, customColor;
    final int plateLightness, plateGradient, innerGlow, shadow;
    final int lightAngle, rimWidth, ambientGlow, caustics, specularSweep;
    final int plateTexture, plateTextureStrength, secondaryColor, tintOverride;
    final int plateVariant, plateDepth, plateOverlay, plateOverlayStrength;
    final boolean official, local, squircle, dualColorPlate;
    final String plateImageKey;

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
        this(style, corner, iconScale, outerInset, official, local, rim, squircle, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
                lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, tintOverride,
                DEFAULT_PLATE_VARIANT, DEFAULT_PLATE_DEPTH);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep,
                 int plateTexture, int plateTextureStrength, int secondaryColor, boolean dualColorPlate,
                 int tintOverride, int plateVariant, int plateDepth) {
        this(style, corner, iconScale, outerInset, official, local, rim, squircle, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
                lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, tintOverride,
                plateVariant, plateDepth, "");
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep,
                 int plateTexture, int plateTextureStrength, int secondaryColor, boolean dualColorPlate,
                 int tintOverride, int plateVariant, int plateDepth, String plateImageKey) {
        this(style, corner, iconScale, outerInset, official, local, rim, squircle, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
                lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, tintOverride,
                plateVariant, plateDepth, plateImageKey, OVERLAY_NONE, 0);
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int rim, boolean squircle, int glassTint, int fillOpacity, int chromatic,
                 int brandMode, int customColor, int plateLightness, int plateGradient, int innerGlow, int shadow,
                 int lightAngle, int rimWidth, int ambientGlow, int caustics, int specularSweep,
                 int plateTexture, int plateTextureStrength, int secondaryColor, boolean dualColorPlate,
                 int tintOverride, int plateVariant, int plateDepth, String plateImageKey,
                 int plateOverlay, int plateOverlayStrength) {
        this.style = normalizeStyle(style);
        this.corner = IconForegroundPipeline.limit(corner, MIN_CORNER, MAX_CORNER);
        this.iconScale = IconForegroundPipeline.limit(iconScale, MIN_ICON_SCALE, MAX_ICON_SCALE);
        this.outerInset = IconForegroundPipeline.limit(outerInset, MIN_INSET, MAX_INSET);
        this.official = official;
        this.local = local;
        this.rim = IconForegroundPipeline.limit(rim, 0, 100);
        this.squircle = squircle;
        this.glassTint = IconForegroundPipeline.limit(glassTint, GLASS_TINT_CLEAR, GLASS_TINT_ROSE_GOLD);
        this.fillOpacity = IconForegroundPipeline.limit(fillOpacity, MIN_FILL, MAX_FILL);
        this.chromatic = IconForegroundPipeline.limit(chromatic, 0, 100);
        this.brandMode = IconForegroundPipeline.limit(brandMode, BRAND_MODE_MIX, BRAND_MODE_TINT);
        this.customColor = IconForegroundPipeline.withAlpha(customColor, 255);
        this.plateLightness = IconForegroundPipeline.limit(plateLightness, 0, 100);
        this.plateGradient = IconForegroundPipeline.limit(plateGradient, 0, 100);
        this.innerGlow = IconForegroundPipeline.limit(innerGlow, 0, 100);
        this.shadow = IconForegroundPipeline.limit(shadow, 0, 100);
        this.lightAngle = ((lightAngle % 360) + 360) % 360;
        this.rimWidth = IconForegroundPipeline.limit(rimWidth, MIN_RIM_WIDTH, MAX_RIM_WIDTH);
        this.ambientGlow = IconForegroundPipeline.limit(ambientGlow, 0, 100);
        this.caustics = IconForegroundPipeline.limit(caustics, 0, 100);
        this.specularSweep = IconForegroundPipeline.limit(specularSweep, 0, 100);
        this.plateTexture = IconForegroundPipeline.limit(plateTexture, TEXTURE_NONE, TEXTURE_SUNBURST);
        this.plateTextureStrength = IconForegroundPipeline.limit(plateTextureStrength, 0, 100);
        this.secondaryColor = IconForegroundPipeline.withAlpha(secondaryColor, 255);
        this.dualColorPlate = dualColorPlate;
        this.tintOverride = tintOverride == 0 ? 0 : IconForegroundPipeline.withAlpha(tintOverride, 255);
        this.plateVariant = IconForegroundPipeline.limit(plateVariant, 0, MAX_PLATE_VARIANT);
        this.plateDepth = IconForegroundPipeline.limit(plateDepth, 0, 100);
        this.plateImageKey = plateImageKey == null ? "" : plateImageKey;
        this.plateOverlay = IconForegroundPipeline.limit(plateOverlay, OVERLAY_NONE, MAX_PLATE_OVERLAY);
        this.plateOverlayStrength = this.plateOverlay == OVERLAY_NONE
                ? 0 : IconForegroundPipeline.limit(plateOverlayStrength, 0, 100);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IconBackdrop)) return false;
        IconBackdrop that = (IconBackdrop) o;
        return style == that.style && corner == that.corner && iconScale == that.iconScale
                && outerInset == that.outerInset && rim == that.rim
                && glassTint == that.glassTint && fillOpacity == that.fillOpacity
                && chromatic == that.chromatic && brandMode == that.brandMode
                && customColor == that.customColor && plateLightness == that.plateLightness
                && plateGradient == that.plateGradient && innerGlow == that.innerGlow
                && shadow == that.shadow && lightAngle == that.lightAngle
                && rimWidth == that.rimWidth && ambientGlow == that.ambientGlow
                && caustics == that.caustics && specularSweep == that.specularSweep
                && plateTexture == that.plateTexture && plateTextureStrength == that.plateTextureStrength
                && secondaryColor == that.secondaryColor && tintOverride == that.tintOverride
                && plateVariant == that.plateVariant && plateDepth == that.plateDepth
                && plateOverlay == that.plateOverlay && plateOverlayStrength == that.plateOverlayStrength
                && official == that.official && local == that.local
                && squircle == that.squircle && dualColorPlate == that.dualColorPlate
                && plateImageKey.equals(that.plateImageKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(style, corner, iconScale, outerInset, rim, glassTint, fillOpacity,
                chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow,
                shadow, lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
                plateTexture, plateTextureStrength, secondaryColor, tintOverride,
                plateVariant, plateDepth, plateOverlay, plateOverlayStrength,
                official, local, squircle, dualColorPlate, plateImageKey);
    }

    IconBackdrop withTintOverride(int color) {
        int norm = color == 0 ? 0 : IconForegroundPipeline.withAlpha(color, 255);
        if (this.tintOverride == norm) return this;
        return new IconBackdrop(style, corner, iconScale, outerInset, official, local,
                rim, squircle, glassTint, fillOpacity, chromatic, brandMode, customColor,
                plateLightness, plateGradient, innerGlow, shadow, lightAngle, rimWidth,
                ambientGlow, caustics, specularSweep, plateTexture, plateTextureStrength,
                secondaryColor, dualColorPlate, norm, plateVariant, plateDepth, plateImageKey,
                plateOverlay, plateOverlayStrength);
    }

    IconBackdrop withPlateImageKey(String key) {
        String norm = key == null ? "" : key;
        if (this.plateImageKey.equals(norm)) return this;
        return new IconBackdrop(style, corner, iconScale, outerInset, official, local,
                rim, squircle, glassTint, fillOpacity, chromatic, brandMode, customColor,
                plateLightness, plateGradient, innerGlow, shadow, lightAngle, rimWidth,
                ambientGlow, caustics, specularSweep, plateTexture, plateTextureStrength,
                secondaryColor, dualColorPlate, tintOverride, plateVariant, plateDepth, norm,
                plateOverlay, plateOverlayStrength);
    }

    private static int normalizeStyle(int rawStyle) {
        switch (rawStyle) {
            case STYLE_DARK:
            case STYLE_BRAND:
            case STYLE_LIQUID_GLASS:
            case STYLE_OUTLINE:
            case STYLE_KEYCAP:
            case STYLE_BEZEL:
            case STYLE_POP:
            case STYLE_FRAME:
            case STYLE_ACRYLIC:
            case STYLE_CARTRIDGE:
            case STYLE_SCULPT:
            case STYLE_COIN:
            case STYLE_CRT:
            case STYLE_STAMP:
            case STYLE_PRISM:
            case STYLE_IMAGE_PLATE:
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
    boolean isStylized() { return style >= STYLE_KEYCAP && style <= STYLE_PRISM; }
    boolean isImagePlate() { return style == STYLE_IMAGE_PLATE; }
    boolean isDarkImagePlate() { return isImagePlate() && BackdropImageStore.isDark(this); }
    boolean isLightImagePlate() { return isImagePlate() && !BackdropImageStore.isDark(this); }

    boolean isDarkStylizedPlate() {
        switch (style) {
            case STYLE_KEYCAP: return plateVariant == 0 || plateVariant == 3;
            case STYLE_BEZEL:
            case STYLE_ACRYLIC:
            case STYLE_CARTRIDGE:
            case STYLE_CRT:
            case STYLE_PRISM:
                return true;
            case STYLE_SCULPT: return plateVariant == 1;
            case STYLE_FRAME:
            case STYLE_STAMP:
                return plateVariant == 2;
            default: return false;
        }
    }

    boolean isLightStylizedPlate() {
        switch (style) {
            case STYLE_KEYCAP: return plateVariant == 1;
            case STYLE_FRAME:
            case STYLE_STAMP:
                return plateVariant != 2;
            case STYLE_SCULPT:
                return plateVariant != 1;
            default: return false;
        }
    }

    static int defaultRim(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS:
            case STYLE_OUTLINE:
            case STYLE_KEYCAP:
            case STYLE_BEZEL:
            case STYLE_POP:
            case STYLE_ACRYLIC:
            case STYLE_COIN:
            case STYLE_CRT:
            case STYLE_PRISM:
                return 88;
            case STYLE_BRAND: return 24;
            case STYLE_FRAME:
            case STYLE_STAMP:
            case STYLE_SCULPT:
                return 76;
            case STYLE_CARTRIDGE:
                return 84;
            case STYLE_IMAGE_PLATE:
                return 0;
            default: return 30;
        }
    }

    private static int defaultLightness(int style) {
        switch (style) {
            case STYLE_DARK: return 14;
            case STYLE_BRAND: return 96;
            case STYLE_KEYCAP:
            case STYLE_CRT:
                return 24;
            case STYLE_BEZEL:
            case STYLE_ACRYLIC:
                return 18;
            case STYLE_PRISM:
                return 30;
            case STYLE_COIN:
                return 34;
            case STYLE_FRAME:
            case STYLE_STAMP:
            case STYLE_SCULPT:
            case STYLE_IMAGE_PLATE:
                return 92;
            case STYLE_CARTRIDGE:
                return 82;
            default: return 50;
        }
    }

    private static int defaultGradient(int style) {
        switch (style) {
            case STYLE_DARK:
            case STYLE_BEZEL:
            case STYLE_COIN:
            case STYLE_PRISM:
                return 58;
            case STYLE_BRAND: return 42;
            default: return 50;
        }
    }

    private static int defaultInnerGlow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 62;
            case STYLE_PRISM: return 46;
            case STYLE_ACRYLIC: return 36;
            case STYLE_DARK: return 20;
            case STYLE_BRAND: return 16;
            default: return 18;
        }
    }

    private static int defaultShadow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 48;
            case STYLE_DARK:
            case STYLE_KEYCAP:
            case STYLE_BEZEL:
            case STYLE_POP:
            case STYLE_ACRYLIC:
            case STYLE_CRT:
                return 60;
            case STYLE_COIN:
            case STYLE_PRISM:
                return 52;
            case STYLE_IMAGE_PLATE:
                return 54;
            case STYLE_BRAND: return 42;
            case STYLE_FRAME:
            case STYLE_STAMP:
            case STYLE_SCULPT:
                return 34;
            case STYLE_CARTRIDGE:
                return 40;
            case STYLE_NONE: return 0;
            default: return 40;
        }
    }

    static int defaultLightAngle(int style) {
        return style == STYLE_LIQUID_GLASS || style == STYLE_OUTLINE || (style >= STYLE_KEYCAP && style <= STYLE_IMAGE_PLATE)
                ? DEFAULT_LIGHT_ANGLE : 0;
    }

    static int defaultFgShadow(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 65;
            case STYLE_OUTLINE: return 36;
            case STYLE_BRAND: return 35;
            case STYLE_BEZEL:
            case STYLE_COIN:
                return 68;
            case STYLE_KEYCAP:
            case STYLE_ACRYLIC:
            case STYLE_CARTRIDGE:
            case STYLE_PRISM:
                return 52;
            case STYLE_IMAGE_PLATE:
                return 42;
            case STYLE_FRAME:
            case STYLE_STAMP:
            case STYLE_SCULPT:
                return 28;
            default: return 0;
        }
    }

    static IconBackdrop defaultPresetFor(int style) {
        switch (normalizeStyle(style)) {
            case STYLE_DARK: return OBSIDIAN_ROUND;
            case STYLE_BRAND: return LIGHT_ADAPTIVE;
            case STYLE_LIQUID_GLASS: return HYPER_GLASS;
            case STYLE_OUTLINE: return MINIMAL_FRAME;
            case STYLE_KEYCAP: return KEYCAP_DARK;
            case STYLE_BEZEL: return BEZEL_GOLD;
            case STYLE_POP: return POP_COMIC;
            case STYLE_FRAME: return POLAROID_FRAME;
            case STYLE_ACRYLIC: return ACRYLIC_NEON;
            case STYLE_CARTRIDGE: return RETRO_CARTRIDGE;
            case STYLE_SCULPT: return SOFT_SCULPT;
            case STYLE_COIN: return COIN_MEDALLION;
            case STYLE_CRT: return CRT_DISPLAY;
            case STYLE_STAMP: return POSTAGE_STAMP;
            case STYLE_PRISM: return ICE_PRISM;
            case STYLE_IMAGE_PLATE: return PLATE_WOOL_FELT;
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
                + ":" + plateVariant + ":" + plateDepth
                + (plateImageKey.isEmpty() ? "" : ":" + plateImageKey)
                + (plateOverlay == OVERLAY_NONE ? "" : ":o" + plateOverlay + ":" + plateOverlayStrength)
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
                && plateVariant == other.plateVariant
                && plateDepth == other.plateDepth
                && plateOverlay == other.plateOverlay
                && (plateOverlay == OVERLAY_NONE || plateOverlayStrength == other.plateOverlayStrength)
                && dualColorPlate == other.dualColorPlate
                && plateImageKey.equals(other.plateImageKey)
                && (!dualColorPlate || secondaryColor == other.secondaryColor);
    }

    boolean hasPlate() { return style != STYLE_NONE; }
    boolean isEnabled() { return hasPlate(); }

    static boolean needsDarkPreview(IconBackdrop b, IconTone t) {
        if (b != null && (b.isGlass() || b.isOutline()
                || b.style == STYLE_ACRYLIC || b.style == STYLE_PRISM
                || b.style == STYLE_CRT || b.style == STYLE_BEZEL
                || b.style == STYLE_COIN || b.isDarkStylizedPlate()
                || b.isDarkImagePlate())) {
            return true;
        }
        if ("line".equals(Product.STYLE) && (b == null || !b.hasPlate())
                && (t == null || t.fgStyle == IconTone.FG_AUTO || t.fgStyle == IconTone.FG_ORIGINAL)) {
            return true;
        }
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
            case STYLE_KEYCAP:
                switch (plateVariant) {
                    case 1: return "奶键";
                    case 2: return "透键";
                    case 3: return "撞色键";
                    default: return "黑键";
                }
            case STYLE_BEZEL:
                switch (plateVariant) {
                    case 1: return "冷钛表圈";
                    case 2: return "玫瑰金圈";
                    case 3: return "精钢表圈";
                    default: return "黑金表圈";
                }
            case STYLE_POP:
                return plateVariant == 1 ? "复古报刊" : plateVariant == 2 ? "自选波普" : "波普漫卡";
            case STYLE_FRAME:
                return plateVariant == 1 ? "宽边画框" : plateVariant == 2 ? "暗夜画框" : "胶片画框";
            case STYLE_ACRYLIC:
                return plateVariant == 1 ? "霓虹灯框" : plateVariant == 2 ? "自选灯牌" : "导光灯牌";
            case STYLE_CARTRIDGE:
                return plateVariant == 1 ? "暗炭卡带" : plateVariant == 2 ? "彩壳卡带" : "复古卡带";
            case STYLE_SCULPT:
                return plateVariant == 1 ? "暗曜软雕" : plateVariant == 2 ? "彩瓷软雕" : "陶瓷软雕";
            case STYLE_COIN:
                return plateVariant == 1 ? "鎏金银徽" : plateVariant == 2 ? "暗黑徽章" : "滚边银徽";
            case STYLE_CRT:
                return plateVariant == 1 ? "绿磷荧屏" : plateVariant == 2 ? "琥珀荧屏" : "荧光机匣";
            case STYLE_STAMP:
                return plateVariant == 1 ? "素白邮票" : plateVariant == 2 ? "暗夜邮票" : "齿孔邮票";
            case STYLE_PRISM:
                return plateVariant == 1 ? "玫瑰冰砖" : plateVariant == 2 ? "翡翠冰砖" : "棱镜冰砖";
            case STYLE_IMAGE_PLATE:
                return !plateImageKey.isEmpty()
                        ? BackdropImageStore.customLabel(plateImageKey)
                        : BackdropImageStore.builtinLabel(plateVariant);
            case STYLE_NONE:
            default: return "无底板";
        }
    }

    String shortTag() { return hasPlate() ? styleName() + "底板" : "无底板"; }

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
        if (!p.contains("backdrop_style")) {
            if ("glass".equals(Product.STYLE)) return HYPER_GLASS;
            if ("line".equals(Product.STYLE)) return OBSIDIAN_SQUIRCLE;
            return NONE;
        }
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
            p.getBoolean("backdrop_dual_color", defaults.dualColorPlate),
            0,
            p.getInt("backdrop_plate_variant", defaults.plateVariant),
            p.getInt("backdrop_plate_depth", defaults.plateDepth),
            style == STYLE_IMAGE_PLATE ? p.getString("backdrop_plate_image_key", "") : "",
            p.getInt("backdrop_plate_overlay", defaults.plateOverlay),
            p.getInt("backdrop_plate_overlay_strength", defaults.plateOverlayStrength)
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
            .putInt("backdrop_plate_variant", plateVariant)
            .putInt("backdrop_plate_depth", plateDepth)
            .putString("backdrop_plate_image_key", style == STYLE_IMAGE_PLATE ? plateImageKey : "")
            .putInt("backdrop_plate_overlay", plateOverlay)
            .putInt("backdrop_plate_overlay_strength", plateOverlayStrength)
            .apply();
    }

    // Facade delegates preserving existing package-level signatures.
    static int extractTintColor(Bitmap source) {
        return IconForegroundPipeline.extractTintColor(source);
    }

    static RectF cardRect(RectF bounds, IconBackdrop b) {
        return BackdropRenderer.cardRect(bounds, b);
    }

    static Path buildPlatePath(RectF rect, int cornerPct, boolean squircle) {
        return BackdropRenderer.buildPlatePath(rect, cornerPct, squircle);
    }

    static int[] analyzeBrandPlate(Bitmap source) {
        return IconForegroundPipeline.analyzeBrandPlate(source);
    }

    static double relativeLuminance(int color) {
        return BackdropRenderer.relativeLuminance(color);
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint, int fgCustomColor,
                                      int fgSecondaryColor, int lightAngle) {
        return IconForegroundPipeline.transformForeground(source, effFgStyle, fgTint, fgCustomColor, fgSecondaryColor, lightAngle);
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint) {
        BackdropRenderer.drawForegroundOnBackdrop(canvas, bounds, source, tone, b, fgPaint, null);
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint, BooleanSupplier cancelled) {
        BackdropRenderer.drawForegroundOnBackdrop(canvas, bounds, source, tone, b, fgPaint, cancelled);
    }
}
