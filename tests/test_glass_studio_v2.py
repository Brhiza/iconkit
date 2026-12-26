import subprocess
import tempfile
import unittest
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
from common import sdk_tools

_, _, ANDROID_JAR = sdk_tools()

JAVA_HARNESS = r"""
package com.alice.toast;

import java.util.Base64;
import java.util.Objects;

public class CheckGlassStudioV2 {
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    static void eq(Object a, Object b, String msg) {
        if (!Objects.equals(a, b)) {
            throw new AssertionError(msg + ": got=" + a + " expected=" + b);
        }
    }

    public static void main(String[] args) {
        int[] styles = {
            IconBackdrop.STYLE_KEYCAP,
            IconBackdrop.STYLE_BEZEL,
            IconBackdrop.STYLE_POP,
            IconBackdrop.STYLE_FRAME,
            IconBackdrop.STYLE_ACRYLIC,
            IconBackdrop.STYLE_CARTRIDGE,
            IconBackdrop.STYLE_SCULPT,
            IconBackdrop.STYLE_COIN,
            IconBackdrop.STYLE_CRT,
            IconBackdrop.STYLE_STAMP,
            IconBackdrop.STYLE_PRISM,
        };
        for (int s : styles) {
            IconBackdrop def = IconBackdrop.defaultPresetFor(s);
            eq(def.style, s, "defaultPresetFor style " + s);
            check(def.isStylized(), "must report isStylized() for " + s);
            check(def.hasPlate(), "must report hasPlate() for " + s);
            check(!def.styleName().isEmpty(), "styleName must not be empty for " + s);
        }

        // Verify all 9 textures & all 15 fgStyle values clamp and name cleanly.
        for (int tex = IconBackdrop.TEXTURE_NONE; tex <= IconBackdrop.TEXTURE_SUNBURST; tex++) {
            IconBackdrop b = new IconBackdrop(
                IconBackdrop.STYLE_KEYCAP, 24, 70, 6, false, false,
                88, true, 0, 0, 0, 0, 0xFF3B6DF6,
                24, 52, 22, 60, 315, 100, 40, 0, 0,
                tex, 50, 0xFF8B5CF6, false, 0, 0, 55
            );
            eq(b.plateTexture, tex, "texture clamp " + tex);
        }
        IconBackdrop texOverflow = new IconBackdrop(
            IconBackdrop.STYLE_KEYCAP, 24, 70, 6, false, false,
            88, true, 0, 0, 0, 0, 0xFF3B6DF6,
            24, 52, 22, 60, 315, 100, 40, 0, 0,
            99, 50, 0xFF8B5CF6, false, 0, 99, 150
        );
        eq(texOverflow.plateTexture, IconBackdrop.TEXTURE_SUNBURST, "texture max clamp");
        eq(texOverflow.plateVariant, IconBackdrop.MAX_PLATE_VARIANT, "variant max clamp");
        eq(texOverflow.plateDepth, 100, "depth max clamp");

        for (int fg = IconTone.FG_AUTO; fg <= IconTone.MAX_FG_STYLE; fg++) {
            IconTone t = new IconTone(0, 0, 100, 0, 100, false, false,
                fg, 0xFFF4D88C, 100, 56, 0, 0, 40, 315, 0xFF8C6122, 0, 0);
            eq(t.fgStyle, fg, "fgStyle clamp " + fg);
            check(!t.fgStyleName().isEmpty(), "fgStyleName must not be empty for " + fg);
        }
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_PHOSPHOR, 0xFF3B6DF6, 100, 50, 0, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "FG_PHOSPHOR needs dark preview without plate");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_LINE_NEON, 0xFF3B6DF6, 100, 50, 55, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "FG_LINE_NEON needs dark preview without plate");
        check(!new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_DUOTONE_REMAP, 0xFF1A1A1A, 100, 0, 28, 0, 0, 315, 0xFFF4EFE6, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_DUOTONE_REMAP light paper secondary does not need dark preview");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_DUOTONE_REMAP, 0xFFE8EEF5, 100, 0, 38, 0, 0, 315, 0xFF141820, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_DUOTONE_REMAP dark card secondary needs dark preview");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_METAL_REMAP, 0xFFD8E2EE, 100, 56, 0, 0, 0, 315, 0xFF11151C, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_METAL_REMAP dark base needs dark preview");
        check(!new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_METAL_REMAP, 0xFFC68674, 100, 56, 0, 0, 0, 315, 0xFFF3EFE8, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_METAL_REMAP light ceramic base does not need dark preview");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_ACCENT_REMAP, 0xFFF97316, 100, 68, 0, 0, 0, 315, 0xFF1E2229, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_ACCENT_REMAP dark shell needs dark preview");
        check(!new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_ACCENT_REMAP, 0xFFE85B20, 100, 62, 0, 0, 0, 315, 0xFFEAE7E0, 0, 0).needsDarkPreviewWithoutPlate(),
            "FG_ACCENT_REMAP light shell does not need dark preview");

        // BrandColorTable parsing, prefix resolution, and transient brandHint isolation
        try {
            String sampleTsv = "# comment\niconbe3df197\t#39CB71\nicon9b94ba82\t0B84FB\ninvalid\t#ZZZ\n";
            BrandColorTable bct = BrandColorTable.parse(
                new java.io.ByteArrayInputStream(sampleTsv.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            eq(bct.size(), 2, "BrandColorTable size");
            eq(bct.colorForKey("t/iconbe3df197"), 0xFF39CB71, "t/ lookup");
            eq(bct.colorForKey("r/series_iconbe3df197"), 0xFF39CB71, "r/series_ lookup");
            eq(bct.colorForKey("r/iconbe3df197__zj"), 0xFF39CB71, "region series lookup");
            eq(bct.colorForKey("icon9b94ba82"), 0xFF0B84FB, "bare id lookup");
            eq(bct.colorForKey("s/abc"), 0, "smartisan key returns 0");
            eq(bct.colorForKey("t/missing"), 0, "missing id returns 0");
        } catch (java.io.IOException e) {
            throw new AssertionError("BrandColorTable parse failed", e);
        }
        IconTone neonNoHint = new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_LINE_NEON, 0xFF3B6DF6, 100, 52, 55, 68, 0, 315);
        IconTone neonWithHint = neonNoHint.withBrandHint(0xFF39CB71);
        check(!neonNoHint.cacheKey().equals(neonWithHint.cacheKey()), "brandHint must alter cacheKey");
        check(neonNoHint.matchesPreset(neonWithHint), "brandHint must not affect matchesPreset");
        eq(neonWithHint.brandHint, 0xFF39CB71, "brandHint preserved");

        // All 4 new styles round-trip via AppearanceRecipe V3 without a codec version bump
        int[] specializedStyles = {
            IconTone.FG_LINE_NEON,
            IconTone.FG_DUOTONE_REMAP,
            IconTone.FG_METAL_REMAP,
            IconTone.FG_ACCENT_REMAP,
        };
        for (int fg : specializedStyles) {
            IconTone t = new IconTone(0, 0, 100, 0, 100, false, false,
                fg, 0xFF1A2B3C, 100, 54, fg == IconTone.FG_LINE_NEON ? 55 : 0, 42, 0, 315,
                0xFFEEDDCC, 0, 0, 0xFF39CB71);
            String code = AppearanceRecipe.encode(IconBackdrop.NONE, t);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "specialized fgStyle encodes as V3: " + fg);
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "V3 decode failed for fgStyle " + fg);
            eq(dec.tone.fgStyle, fg, "V3 fgStyle mismatch");
            eq(dec.tone.fgCustomColor, 0xFF1A2B3C, "V3 fgCustomColor mismatch");
            eq(dec.tone.fgSecondaryColor, 0xFFEEDDCC, "V3 fgSecondaryColor mismatch");
            eq(dec.tone.fgTint, 54, "V3 fgTint mismatch");
            eq(dec.tone.brandHint, 0, "brandHint must not serialize into recipes");
        }

        // Verify FG_LINE_NEON + HARMONY_WALLPAPER and FG_METAL_REMAP + fgEmboss round-trip via V3
        IconTone neonWall = new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_LINE_NEON, 0xFF22D3EE, 100, 52, 56, 68, 0, 315,
            IconTone.DEFAULT_FG_SECONDARY_COLOR, IconTone.HARMONY_WALLPAPER, 100, 0xFF39CB71);
        String nwCode = AppearanceRecipe.encode(IconBackdrop.NONE, neonWall);
        AppearanceRecipe.Entry nwDec = AppearanceRecipe.decode(nwCode, false, false, false, false);
        check(nwDec != null, "V3 decode failed for FG_LINE_NEON + HARMONY_WALLPAPER");
        eq(nwDec.tone.fgStyle, IconTone.FG_LINE_NEON, "neon wallpaper fgStyle");
        eq(nwDec.tone.colorHarmony, IconTone.HARMONY_WALLPAPER, "neon wallpaper harmony");
        eq(nwDec.tone.colorHarmonyStrength, 100, "neon wallpaper harmonyStrength");
        eq(nwDec.tone.fgCustomColor, 0xFF22D3EE, "neon wallpaper custom color");
        eq(nwDec.tone.fgEmboss, 56, "neon wallpaper white-hot core");
        eq(nwDec.tone.brandHint, 0, "neon wallpaper brandHint stays transient");

        // Verify FG_LINE_NEON dual-color gradient, FG_STICKER_BORDER, and FG_DOT_MATRIX V3 round-trip
        int[] extraStyles = {
            IconTone.FG_STICKER_BORDER,
            IconTone.FG_DOT_MATRIX,
        };
        for (int fg : extraStyles) {
            IconTone t = new IconTone(0, 0, 100, 0, 100, false, false,
                fg, 0xFF7DD3FC, 100, 72, 54, 38, 0, 315,
                0xFF0D1016, fg == IconTone.FG_STICKER_BORDER ? IconTone.HARMONY_CYBER_COOL : IconTone.HARMONY_WALLPAPER, 100);
            String code = AppearanceRecipe.encode(IconBackdrop.NONE, t);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "extra fgStyle encodes as V3: " + fg);
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "V3 decode failed for fgStyle " + fg);
            eq(dec.tone.fgStyle, fg, "extra fgStyle mismatch");
            eq(dec.tone.fgCustomColor, 0xFF7DD3FC, "extra fgCustomColor mismatch");
            eq(dec.tone.fgSecondaryColor, 0xFF0D1016, "extra fgSecondaryColor mismatch");
        }
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_STICKER_BORDER, 0xFF141820, 100, 100, 24, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "dark sticker border needs dark preview");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_STICKER_BORDER, 0xFFFFFFFF, 100, 0, 18, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "stripped sticker border (fgTint=0) triggers dark preview safely");
        check(!new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_STICKER_BORDER, 0xFFFAF3E3, 100, 100, 14, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "cream sticker border uses light preview");
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_DOT_MATRIX, 0xFFF8FAFC, 100, 72, 58, 0, 0, 315, 0xFF0D1016, IconTone.HARMONY_WALLPAPER, 100).needsDarkPreviewWithoutPlate(),
            "dark dot-matrix panel needs dark preview");
        check(!new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_DOT_MATRIX, 0xFF1E3A2F, 100, 58, 56, 0, 0, 315, 0xFFD6DDD2, IconTone.HARMONY_WALLPAPER, 100).needsDarkPreviewWithoutPlate(),
            "light gameboy dot-matrix panel uses light preview");

        IconTone dualNeon = new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_LINE_NEON, 0xFF22D3EE, 100, 56, 60, 74, 0, 315,
            0xFFF472B6, IconTone.HARMONY_WALLPAPER, 100);
        AppearanceRecipe.Entry dnDec = AppearanceRecipe.decode(AppearanceRecipe.encode(IconBackdrop.NONE, dualNeon), false, false, false, false);
        check(dnDec != null, "dual neon decode failed");
        eq(dnDec.tone.fgCustomColor, 0xFF22D3EE, "dual neon start color");
        eq(dnDec.tone.fgSecondaryColor, 0xFFF472B6, "dual neon end color");

        IconTone metalRelief = new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_METAL_REMAP, 0xFFD8E2EE, 100, 56, 36, 0, 0, 315,
            0xFF11151C, 0, 0);
        String mrCode = AppearanceRecipe.encode(IconBackdrop.NONE, metalRelief);
        AppearanceRecipe.Entry mrDec = AppearanceRecipe.decode(mrCode, false, false, false, false);
        check(mrDec != null, "V3 decode failed for FG_METAL_REMAP + fgEmboss");
        eq(mrDec.tone.fgStyle, IconTone.FG_METAL_REMAP, "metal relief fgStyle");
        eq(mrDec.tone.fgEmboss, 36, "metal relief fgEmboss");
        eq(mrDec.tone.fgSecondaryColor, 0xFF11151C, "metal relief base color");

        // Distinct cache keys across variants and depths
        check(!IconBackdrop.KEYCAP_DARK.cacheKey().equals(IconBackdrop.KEYCAP_CREAM.cacheKey()),
            "keycap dark vs cream cacheKey must differ");
        check(!IconBackdrop.BEZEL_GOLD.cacheKey().equals(IconBackdrop.BEZEL_TITANIUM.cacheKey()),
            "bezel gold vs titanium cacheKey must differ");
        IconBackdrop shallower = new IconBackdrop(
            IconBackdrop.STYLE_PRISM, 24, 71, 6, false, false,
            94, true, IconBackdrop.GLASS_TINT_ICE, 56, 66, 0, 0xFF3B6DF6,
            30, 62, 46, 50, 315, 100, 48, 68, 56,
            0, 0, 0xFF8B5CF6, false, 0, 0, 30
        );
        check(!IconBackdrop.ICE_PRISM.cacheKey().equals(shallower.cacheKey()),
            "prism depth difference must change cacheKey");

        if (!Product.BACKDROP) {
            eq(AppearanceRecipe.MAX_SAVED, 12, "MAX_SAVED must be 12");
            IconTone inkFilm = new IconTone(
                0, 0, 100, 0, IconTone.DEFAULT_SCALE, false, false,
                IconTone.FG_INK_OUTLINE, 0xFF3B6DF6, 100, 52, 0, 0, 0, IconTone.DEFAULT_FG_LIGHT_ANGLE,
                IconTone.DEFAULT_FG_SECONDARY_COLOR, IconTone.HARMONY_FILM, 72
            );
            String inkFilmCode = AppearanceRecipe.encode(IconBackdrop.OBSIDIAN_ROUND, inkFilm);
            AppearanceRecipe.Entry inkFilmDec = AppearanceRecipe.decode(inkFilmCode, false, false, false, false);
            check(inkFilmDec != null, "universal ink+film recipe decode failed");
            check(!inkFilmDec.backdrop.hasPlate(), "universal pack must strip backdrop on decode");
            eq(inkFilmDec.tone.fgStyle, IconTone.FG_INK_OUTLINE, "universal ink+film fgStyle mismatch");
            eq(inkFilmDec.tone.colorHarmony, IconTone.HARMONY_FILM, "universal ink+film harmony mismatch");
            eq(inkFilmDec.tone.colorHarmonyStrength, 72, "universal ink+film harmony strength mismatch");
            AppearanceRecipe.SavedPreset sp = new AppearanceRecipe.SavedPreset("id1", "漫画胶片", inkFilmCode, inkFilmDec.backdrop, inkFilmDec.tone);
            IconTone.Profile pf = new IconTone.Profile(
                IconTone.DEFAULT, IconBackdrop.NONE, java.util.Collections.emptyMap(),
                java.util.Collections.singletonMap("t/test", inkFilmDec), GlassIconTuning.EMPTY
            );
            check(!sp.summary().contains("无底板"), "universal pack saved summary drops 无底板 prefix: " + sp.summary());
            check(!pf.overrideSummary("t/test").contains("无底板"), "universal pack override summary drops 无底板 prefix: " + pf.overrideSummary("t/test"));
            System.out.println("GlassStudioV2 behavioral tests OK");
            return;
        }

        // AppearanceRecipe V1 round-trip remains untouched
        String v1Code = AppearanceRecipe.encode(IconBackdrop.OBSIDIAN_ROUND, IconTone.DEFAULT);
        byte[] v1Buf = Base64.getUrlDecoder().decode(v1Code.substring(AppearanceRecipe.PREFIX.length()));
        eq((int) v1Buf[0], 1, "obsidian round encodes as V1");
        AppearanceRecipe.Entry v1Dec = AppearanceRecipe.decode(v1Code, false, false, false, false);
        check(v1Dec != null, "V1 decode must succeed");
        check(v1Dec.backdrop.matchesPreset(IconBackdrop.OBSIDIAN_ROUND), "V1 backdrop mismatch");
        eq(v1Dec.backdrop.plateVariant, IconBackdrop.DEFAULT_PLATE_VARIANT, "V1 default variant");
        eq(v1Dec.backdrop.plateDepth, IconBackdrop.DEFAULT_PLATE_DEPTH, "V1 default depth");

        // AppearanceRecipe V2 round-trip remains untouched
        String v2Code = AppearanceRecipe.encode(IconBackdrop.BRUSHED_TITANIUM, IconTone.DEFAULT);
        byte[] v2Buf = Base64.getUrlDecoder().decode(v2Code.substring(AppearanceRecipe.PREFIX.length()));
        eq((int) v2Buf[0], 2, "brushed titanium encodes as V2");
        AppearanceRecipe.Entry v2Dec = AppearanceRecipe.decode(v2Code, false, false, false, false);
        check(v2Dec != null, "V2 decode must succeed");
        check(v2Dec.backdrop.matchesPreset(IconBackdrop.BRUSHED_TITANIUM), "V2 backdrop mismatch");

        // AppearanceRecipe V3 round-trip across stylized presets + new foreground crafts
        IconBackdrop[] v3Plates = {
            IconBackdrop.KEYCAP_DARK,
            IconBackdrop.KEYCAP_CREAM,
            IconBackdrop.BEZEL_GOLD,
            IconBackdrop.POP_COMIC,
            IconBackdrop.COIN_MEDALLION,
            IconBackdrop.ICE_PRISM,
            IconBackdrop.CRT_DISPLAY,
            IconBackdrop.POSTAGE_STAMP,
        };
        int[] v3Fgs = {
            IconTone.FG_ORIGINAL,
            IconTone.FG_DEBOSSED,
            IconTone.FG_METAL_RELIEF,
            IconTone.FG_INK_OUTLINE,
            IconTone.FG_METAL_RELIEF,
            IconTone.FG_ORIGINAL,
            IconTone.FG_PHOSPHOR,
            IconTone.FG_DEBOSSED,
        };
        for (int i = 0; i < v3Plates.length; i++) {
            IconBackdrop plate = v3Plates[i];
            IconTone tone = new IconTone(0, 0, 100, 0, 100, false, false,
                v3Fgs[i], 0xFFF4D88C, 100, 56, 0, 0, 40, 315, 0xFF8C6122, 0, 0);
            String code = AppearanceRecipe.encode(plate, tone);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "stylized preset encodes as V3: " + plate.styleName());
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode("share " + code + "!", false, false, false, false);
            check(dec != null, "V3 decode failed for " + plate.styleName());
            check(dec.backdrop.matchesPreset(plate), "V3 backdrop mismatch for " + plate.styleName());
            eq(dec.backdrop.plateVariant, plate.plateVariant, "V3 variant mismatch for " + plate.styleName());
            eq(dec.backdrop.plateDepth, plate.plateDepth, "V3 depth mismatch for " + plate.styleName());
            eq(dec.tone.fgStyle, v3Fgs[i], "V3 fgStyle mismatch for " + plate.styleName());
        }

        // Corrupted V3 CRC-8 must be rejected
        String bad = AppearanceRecipe.encode(IconBackdrop.KEYCAP_DARK, IconTone.DEFAULT);
        char last = bad.charAt(bad.length() - 1);
        char flipped = last == 'A' ? 'B' : 'A';
        String corrupted = bad.substring(0, bad.length() - 1) + flipped;
        check(AppearanceRecipe.decode(corrupted, false, false, false, false) == null,
            "corrupted CRC-8 must be rejected");

        // Contrast helper / dark preview checks
        check(IconBackdrop.needsDarkPreview(IconBackdrop.KEYCAP_DARK, IconTone.DEFAULT), "KEYCAP_DARK dark preview");
        check(!IconBackdrop.needsDarkPreview(IconBackdrop.KEYCAP_CREAM, IconTone.DEFAULT), "KEYCAP_CREAM light preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.BEZEL_GOLD, IconTone.DEFAULT), "BEZEL_GOLD dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.ICE_PRISM, IconTone.DEFAULT), "ICE_PRISM dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.ACRYLIC_NEON, IconTone.DEFAULT), "ACRYLIC_NEON dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.CRT_DISPLAY, IconTone.DEFAULT), "CRT_DISPLAY dark preview");

        // Stage 2: STYLE_IMAGE_PLATE & 12 specially-tuned AI material presets
        eq(IconBackdrop.defaultPresetFor(IconBackdrop.STYLE_IMAGE_PLATE).style, IconBackdrop.STYLE_IMAGE_PLATE,
            "defaultPresetFor STYLE_IMAGE_PLATE");
        IconBackdrop[] imagePlates = {
            IconBackdrop.PLATE_WOOL_FELT,
            IconBackdrop.PLATE_WOOL_TINTED,
            IconBackdrop.PLATE_JADE_WHITE,
            IconBackdrop.PLATE_JADE_GOLD,
            IconBackdrop.PLATE_RESIN_FLOWER,
            IconBackdrop.PLATE_STONEWARE,
            IconBackdrop.PLATE_LEATHER_GOLD,
            IconBackdrop.PLATE_LEATHER_EMBOSS,
            IconBackdrop.PLATE_CARBON_TITANIUM,
            IconBackdrop.PLATE_CARBON_NEON,
            IconBackdrop.PLATE_VINYL_RECORD,
            IconBackdrop.PLATE_WALNUT_BRASS,
            IconBackdrop.PLATE_CINNABAR_GOLD,
            IconBackdrop.PLATE_CINNABAR_IVORY,
            IconBackdrop.PLATE_BROCADE_GOLD,
            IconBackdrop.PLATE_AGATE_GOLD,
            IconBackdrop.PLATE_XUAN_GOLD,
            IconBackdrop.PLATE_XUAN_PAPERCUT,
            IconBackdrop.PLATE_MOTHER_OF_PEARL_SILVER,
            IconBackdrop.PLATE_MOTHER_OF_PEARL_NEON,
            IconBackdrop.PLATE_PORCELAIN_BLUE,
            IconBackdrop.PLATE_PORCELAIN_COLOR,
            IconBackdrop.PLATE_EMERALD_GOLD,
            IconBackdrop.PLATE_LAPIS_GOLD,
            IconBackdrop.PLATE_DENIM_WHITE,
            IconBackdrop.PLATE_DENIM_COLOR,
            IconBackdrop.PLATE_FROSTED_ICE,
            IconBackdrop.PLATE_HAMMERED_COPPER,
            IconBackdrop.PLATE_ROSE_QUARTZ_GOLD,
            IconBackdrop.PLATE_ROSE_QUARTZ_COLOR,
        };
        boolean[] expectedDark = {
            false, false, false, false, false, false,
            true, true, true, true, true, true,
            true, true, true, true, true, true,
            true, true, false, false, true, true,
            true, true, false, true, false, false
        };
        for (int i = 0; i < imagePlates.length; i++) {
            IconBackdrop p = imagePlates[i];
            check(p.isImagePlate(), "must report isImagePlate() for index " + i);
            check(p.hasPlate(), "must report hasPlate() for index " + i);
            check(!p.styleName().isEmpty(), "styleName must not be empty for image plate " + i);
            eq(p.isDarkImagePlate(), expectedDark[i], "dark fallback mismatch for image plate " + i);
            eq(p.isLightImagePlate(), !expectedDark[i], "light fallback mismatch for image plate " + i);
            eq(IconBackdrop.needsDarkPreview(p, IconTone.DEFAULT), expectedDark[i], "needsDarkPreview for image plate " + i);

            String code = AppearanceRecipe.encode(p, IconTone.DEFAULT);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "image plate encodes as V3");
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "V3 decode failed for image plate " + i);
            check(dec.backdrop.matchesPreset(p), "V3 backdrop mismatch for image plate " + i);
            eq(dec.backdrop.plateVariant, p.plateVariant, "V3 variant mismatch for image plate " + i);
            eq(dec.backdrop.iconScale, p.iconScale, "V3 iconScale mismatch for image plate " + i);
            eq(dec.backdrop.specularSweep, p.specularSweep, "V3 specularSweep mismatch for image plate " + i);
        }

        // Custom plateImageKey differentiates cacheKey, equals, and matchesPreset
        IconBackdrop customA = IconBackdrop.PLATE_WOOL_FELT.withPlateImageKey("custom:p1");
        IconBackdrop customB = IconBackdrop.PLATE_WOOL_FELT.withPlateImageKey("custom:p2");
        check(!customA.cacheKey().equals(IconBackdrop.PLATE_WOOL_FELT.cacheKey()), "custom key must change cacheKey");
        check(!customA.matchesPreset(IconBackdrop.PLATE_WOOL_FELT), "custom key must not match built-in preset");
        check(!customA.equals(customB), "different custom keys must not be equal");
        eq(customA.styleName(), "自定义材质", "custom fallback label");

        // Three-layer sandwich engine: shaped plates (20..23), overlays (0..8), and V4 recipe codec
        IconBackdrop[] shapedAndSandwich = {
            IconBackdrop.PLATE_WAX_SEAL_GOLD,
            IconBackdrop.PLATE_WAX_SEAL_IVORY,
            IconBackdrop.PLATE_OCTAGON_JADE,
            IconBackdrop.PLATE_CLOUD_SILICONE,
            IconBackdrop.PLATE_CLOUD_TINTED,
            IconBackdrop.PLATE_VINTAGE_TICKET,
            IconBackdrop.PLATE_CARBON_RAINDROPS,
            IconBackdrop.PLATE_MOP_GOLD_FLAKES,
            IconBackdrop.PLATE_LAPIS_FROST,
            IconBackdrop.PLATE_CARBON_HOLO,
        };
        boolean[] ssDark = {true, true, false, false, false, false, true, true, true, true};
        for (int i = 0; i < shapedAndSandwich.length; i++) {
            IconBackdrop p = shapedAndSandwich[i];
            check(p.isImagePlate(), "shaped/sandwich must be image plate " + i);
            eq(p.isDarkImagePlate(), ssDark[i], "shaped/sandwich dark fallback mismatch " + i);
            String code = AppearanceRecipe.encode(p, IconTone.DEFAULT);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            int expectedVer = p.plateOverlay != IconBackdrop.OVERLAY_NONE ? 4 : 3;
            eq((int) raw[0], expectedVer, "expected recipe version for " + i);
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "decode failed for shaped/sandwich " + i);
            check(dec.backdrop.matchesPreset(p), "backdrop mismatch for shaped/sandwich " + i);
            eq(dec.backdrop.plateOverlay, p.plateOverlay, "overlay mismatch " + i);
            eq(dec.backdrop.plateOverlayStrength, p.plateOverlayStrength, "overlayStrength mismatch " + i);
        }

        // Verify overlay clamping & cache key separation
        IconBackdrop ovMax = new IconBackdrop(
            IconBackdrop.STYLE_DARK, 24, 68, 6, false, false,
            88, true, 0, 0, 0, 0, 0xFF3B6DF6,
            18, 28, 0, 24, 315, 100, 0, 0, 0,
            0, 0, 0xFF8B5CF6, false, 0, 0, 50, "", 99, 150
        );
        eq(ovMax.plateOverlay, IconBackdrop.MAX_PLATE_OVERLAY, "overlay max clamp");
        eq(ovMax.plateOverlayStrength, 100, "overlay strength max clamp");
        check(!ovMax.cacheKey().equals(IconBackdrop.OBSIDIAN_SQUIRCLE.cacheKey()), "overlay must alter cacheKey");

        // Wave 3 & 4: geek hardware / cozy / shaped (24..31) + themed pack plates (32..43)
        check(IconBackdrop.MAX_PLATE_VARIANT >= 43, "MAX_PLATE_VARIANT must cover Wave 4");
        eq(BackdropImageStore.BUILTIN_COUNT, 44, "BUILTIN_COUNT must equal 44");
        eq(BackdropImageStore.BUILTINS.length, 44, "BUILTINS length must equal 44");
        IconBackdrop[] wave3 = {
            IconBackdrop.PLATE_PCB_CYBER,
            IconBackdrop.PLATE_PCB_TITANIUM,
            IconBackdrop.PLATE_CAMERA_LENS,
            IconBackdrop.PLATE_CAMERA_SILVER,
            IconBackdrop.PLATE_ANODIZED_ALU,
            IconBackdrop.PLATE_BRICK_TINTED,
            IconBackdrop.PLATE_BISCUIT_COCOA,
            IconBackdrop.PLATE_BISCUIT_ICING,
            IconBackdrop.PLATE_TERRAZZO,
            IconBackdrop.PLATE_BAMBOO_WEAVE,
            IconBackdrop.PLATE_CAT_EAR_PINK,
            IconBackdrop.PLATE_CAT_EAR_TINTED,
        };
        boolean[] w3Dark = {true, true, true, true, false, false, false, false, false, false, false, false};
        for (int i = 0; i < wave3.length; i++) {
            IconBackdrop p = wave3[i];
            check(p.isImagePlate(), "Wave 3 must be image plate " + i);
            eq(p.isDarkImagePlate(), w3Dark[i], "Wave 3 dark fallback mismatch " + i);
            eq(BackdropImageStore.builtinSpec(p.plateVariant).index, p.plateVariant, "Wave 3 builtinSpec index " + i);
            check(!p.styleName().isEmpty(), "Wave 3 styleName non-empty " + i);
            String code = AppearanceRecipe.encode(p, IconTone.DEFAULT);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "Wave 3 encodes as V3 " + i);
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "Wave 3 decode failed " + i);
            check(dec.backdrop.matchesPreset(p), "Wave 3 backdrop mismatch " + i);
            eq(dec.backdrop.plateVariant, p.plateVariant, "Wave 3 variant mismatch " + i);
            eq(dec.backdrop.iconScale, p.iconScale, "Wave 3 iconScale mismatch " + i);
            eq(dec.backdrop.plateLightness, p.plateLightness, "Wave 3 plateLightness mismatch " + i);
        }
        check(!IconBackdrop.PLATE_BISCUIT_COCOA.equals(IconBackdrop.PLATE_BISCUIT_ICING),
            "cocoa vs icing biscuit must differ");
        check(IconBackdrop.PLATE_BISCUIT_ICING.plateLightness < 80,
            "icing biscuit must trigger toasted caramel darkening");

        // Wave 4: 12 themed backplates for line (32..35), sticker (36..39), mac84 (40..43)
        IconBackdrop[] wave4 = {
            IconBackdrop.PLATE_BLUEPRINT_GRID,
            IconBackdrop.PLATE_NEON_BRICK,
            IconBackdrop.PLATE_CHALK_SLATE,
            IconBackdrop.PLATE_OSCILLOSCOPE_CRT,
            IconBackdrop.PLATE_GRID_NOTEBOOK,
            IconBackdrop.PLATE_CORK_BOARD,
            IconBackdrop.PLATE_KRAFT_JOURNAL,
            IconBackdrop.PLATE_SUITCASE_RIBBED,
            IconBackdrop.PLATE_FLOPPY_DISK,
            IconBackdrop.PLATE_MAC_BEZEL,
            IconBackdrop.PLATE_TRACTOR_PAPER,
            IconBackdrop.PLATE_CLASSIC_WINDOW,
        };
        boolean[] w4Dark = {true, true, true, true, false, false, false, false, false, false, false, false};
        for (int i = 0; i < wave4.length; i++) {
            IconBackdrop p = wave4[i];
            check(p.isImagePlate(), "Wave 4 must be image plate " + i);
            eq(p.isDarkImagePlate(), w4Dark[i], "Wave 4 dark fallback mismatch " + i);
            eq(BackdropImageStore.builtinSpec(p.plateVariant).index, p.plateVariant, "Wave 4 builtinSpec index " + i);
            check(!p.styleName().isEmpty(), "Wave 4 styleName non-empty " + i);
            String code = AppearanceRecipe.encode(p, IconTone.DEFAULT);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "Wave 4 encodes as V3 " + i);
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode(code, false, false, false, false);
            check(dec != null, "Wave 4 decode failed " + i);
            check(dec.backdrop.matchesPreset(p), "Wave 4 backdrop mismatch " + i);
            eq(dec.backdrop.plateVariant, p.plateVariant, "Wave 4 variant mismatch " + i);
            eq(dec.backdrop.iconScale, p.iconScale, "Wave 4 iconScale mismatch " + i);
        }

        // Holistic studio overhaul assertions
        eq(AppearanceRecipe.MAX_SAVED, 12, "MAX_SAVED must be 12");
        IconTone inkFilm = new IconTone(
            0, 0, 100, 0, IconTone.DEFAULT_SCALE, false, false,
            IconTone.FG_INK_OUTLINE, 0xFF3B6DF6, 100, 52, 0, 0, 0, IconTone.DEFAULT_FG_LIGHT_ANGLE,
            IconTone.DEFAULT_FG_SECONDARY_COLOR, IconTone.HARMONY_FILM, 72
        );
        String inkFilmCode = AppearanceRecipe.encode(IconBackdrop.NONE, inkFilm);
        AppearanceRecipe.Entry inkFilmDec = AppearanceRecipe.decode(inkFilmCode, false, false, false, false);
        check(inkFilmDec != null, "ink+film recipe decode failed");
        eq(inkFilmDec.tone.fgStyle, IconTone.FG_INK_OUTLINE, "ink+film fgStyle mismatch");
        eq(inkFilmDec.tone.colorHarmony, IconTone.HARMONY_FILM, "ink+film harmony mismatch");
        eq(inkFilmDec.tone.colorHarmonyStrength, 72, "ink+film harmony strength mismatch");
        AppearanceRecipe.SavedPreset sp = new AppearanceRecipe.SavedPreset("id1", "漫画胶片", inkFilmCode, inkFilmDec.backdrop, inkFilmDec.tone);
        IconTone.Profile pf = new IconTone.Profile(
            IconTone.DEFAULT, IconBackdrop.NONE, java.util.Collections.emptyMap(),
            java.util.Collections.singletonMap("t/test", inkFilmDec), GlassIconTuning.EMPTY
        );
        if (Product.BACKDROP) {
            check(sp.summary().startsWith("无底板 · "), "backdrop pack saved summary keeps 无底板 prefix: " + sp.summary());
            check(pf.overrideSummary("t/test").startsWith("无底板 · "), "backdrop pack override summary keeps 无底板 prefix: " + pf.overrideSummary("t/test"));
        } else {
            check(!sp.summary().contains("无底板"), "universal pack saved summary drops 无底板 prefix: " + sp.summary());
            check(!pf.overrideSummary("t/test").contains("无底板"), "universal pack override summary drops 无底板 prefix: " + pf.overrideSummary("t/test"));
        }

        System.out.println("GlassStudioV2 behavioral tests OK");
    }
}
"""


STUB_COLOR = r"""
package android.graphics;
public class Color {
    public static int alpha(int c) { return (c >>> 24) & 0xFF; }
    public static int red(int c) { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c) { return c & 0xFF; }
    public static int argb(int a, int r, int g, int b) { return (a << 24) | (r << 16) | (g << 8) | b; }
    public static int rgb(int r, int g, int b) { return 0xFF000000 | (r << 16) | (g << 8) | b; }
}
"""

STUB_COLOR_MATRIX = r"""
package android.graphics;
public class ColorMatrix {
    private final float[] m = new float[20];
    public ColorMatrix() { reset(); }
    public ColorMatrix(float[] src) { System.arraycopy(src, 0, m, 0, 20); }
    public void reset() { m[0]=m[6]=m[12]=m[18]=1f; }
    public float[] getArray() { return m; }
    public void setSaturation(float sat) {}
    public void postConcat(ColorMatrix post) {}
}
"""

STUB_COLOR_MATRIX_FILTER = r"""
package android.graphics;
public class ColorMatrixColorFilter extends ColorFilter {
    public ColorMatrixColorFilter(ColorMatrix m) {}
}
"""

class GlassStudioV2Tests(unittest.TestCase):
    def _run_harness(self, style: str, smartisan: bool, backdrop: bool):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            prod = td / 'Product.java'
            prod.write_text(
                'package com.alice.toast;\n'
                f'final class Product {{ static final String STYLE="{style}"; '
                f'static final boolean SMARTISAN={"true" if smartisan else "false"}; '
                f'static final boolean BACKDROP={"true" if backdrop else "false"}; }}\n',
                encoding='utf-8',
            )
            harness = td / 'CheckGlassStudioV2.java'
            harness.write_text(JAVA_HARNESS, encoding='utf-8')
            stubs_dir = td / 'stubs/android/graphics'
            stubs_dir.mkdir(parents=True)
            (stubs_dir / 'Color.java').write_text(STUB_COLOR, encoding='utf-8')
            (stubs_dir / 'ColorMatrix.java').write_text(STUB_COLOR_MATRIX, encoding='utf-8')
            (stubs_dir / 'ColorMatrixColorFilter.java').write_text(STUB_COLOR_MATRIX_FILTER, encoding='utf-8')
            rt_dir = td / 'rt'
            rt_dir.mkdir()
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8',
                '-cp', str(ANDROID_JAR), '-d', str(rt_dir),
                str(stubs_dir / 'Color.java'),
                str(stubs_dir / 'ColorMatrix.java'),
                str(stubs_dir / 'ColorMatrixColorFilter.java'),
            ], check=True)
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8',
                '-cp', str(ANDROID_JAR), '-d', str(td),
                str(prod),
                str(ROOT / 'src/com/alice/toast/PackWriter.java'),
                str(ROOT / 'src/com/alice/toast/SeriesIcons.java'),
                str(ROOT / 'src/com/alice/toast/RegionSeries.java'),
                str(ROOT / 'src/com/alice/toast/RegionBadge.java'),
                str(ROOT / 'src/com/alice/toast/GlassIconTuning.java'),
                str(ROOT / 'src/com/alice/toast/BrandColorTable.java'),
                str(ROOT / 'src/com/alice/toast/IconForegroundPipeline.java'),
                str(ROOT / 'src/com/alice/toast/BackdropImageStore.java'),
                str(ROOT / 'src/com/alice/toast/BackdropRenderer.java'),
                str(ROOT / 'src/com/alice/toast/StylizedPlateRenderer.java'),
                str(ROOT / 'src/com/alice/toast/IconBackdrop.java'),
                str(ROOT / 'src/com/alice/toast/IconTone.java'),
                str(ROOT / 'src/com/alice/toast/AppearanceRecipe.java'),
                *map(str, (ROOT / 'framework/src/iconkit').glob('*.java')),
                str(harness),
            ], check=True)
            res = subprocess.run(
                ['java', '-cp', f'{rt_dir}:{td}:{ANDROID_JAR}', 'com.alice.toast.CheckGlassStudioV2'],
                capture_output=True, text=True,
            )
            self.assertEqual(res.returncode, 0, f'stdout={res.stdout}\nstderr={res.stderr}')
            self.assertIn('GlassStudioV2 behavioral tests OK', res.stdout)

    @unittest.skipUnless(ANDROID_JAR.is_file(), 'Android SDK 36 jar missing')
    def test_models_and_recipe_v3_roundtrip_backdrop_pack(self):
        self._run_harness('glass', False, True)

    @unittest.skipUnless(ANDROID_JAR.is_file(), 'Android SDK 36 jar missing')
    def test_models_and_recipe_v3_roundtrip_universal_pack(self):
        self._run_harness('toast', True, False)


if __name__ == '__main__':
    unittest.main()
