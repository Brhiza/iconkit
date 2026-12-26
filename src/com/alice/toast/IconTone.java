package com.alice.toast;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable global tone + foreground material/effect parameters and per-icon override Profile. */
final class IconTone implements PackWriter.Transform {
    static final String APPEARANCE_PREFS = "toast_appearance";
    private static final String LEGACY_PREFS = "personal_pack";
    private static final String PREF_APPEARANCE_MIGRATED = "appearance_prefs_migrated_v1";
    private static volatile boolean sAppearanceMigrated;

    static SharedPreferences appearancePrefs(Context ctx) {
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        BackdropImageStore.init(app);
        migrateAppearancePrefsIfNeeded(app);
        return app.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE);
    }

    private static boolean isAppearanceKey(String k) {
        if (k == null) return false;
        return k.startsWith("tone_") || k.startsWith("backdrop_")
                || k.startsWith(Profile.OVERRIDE_PREFIX)
                || k.startsWith(Profile.STYLE_OVERRIDE_PREFIX)
                || AppearanceRecipe.PREF_SAVED_KEY.equals(k);
    }

    static void migrateAppearancePrefsIfNeeded(Context ctx) {
        if (sAppearanceMigrated || ctx == null) return;
        synchronized (IconTone.class) {
            if (sAppearanceMigrated) return;
            SharedPreferences target = ctx.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE);
            if (!target.getBoolean(PREF_APPEARANCE_MIGRATED, false)) {
                SharedPreferences legacy = ctx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE);
                Map<String, ?> all = legacy.getAll();
                SharedPreferences.Editor dst = target.edit();
                SharedPreferences.Editor src = legacy.edit();
                boolean changedLegacy = false;
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    String k = e.getKey();
                    if (!isAppearanceKey(k)) continue;
                    Object v = e.getValue();
                    if (!target.contains(k)) {
                        if (v instanceof Boolean) dst.putBoolean(k, (Boolean) v);
                        else if (v instanceof Integer) dst.putInt(k, (Integer) v);
                        else if (v instanceof Long) dst.putLong(k, (Long) v);
                        else if (v instanceof Float) dst.putFloat(k, (Float) v);
                        else if (v instanceof String) dst.putString(k, (String) v);
                        else if (v instanceof java.util.Set<?>) {
                            java.util.Set<String> copy = new java.util.HashSet<>();
                            for (Object item : (java.util.Set<?>) v) {
                                if (item instanceof String) copy.add((String) item);
                            }
                            dst.putStringSet(k, copy);
                        }
                    }
                    src.remove(k);
                    changedLegacy = true;
                }
                dst.putBoolean(PREF_APPEARANCE_MIGRATED, true).commit();
                if (changedLegacy) src.apply();
            }
            sAppearanceMigrated = true;
        }
    }

    static final int MIN_SCALE = 70, MAX_SCALE = 120, DEFAULT_SCALE = 100;
    static final int CUSTOM_PACK_SIZE = 192;
    static final int CUSTOM_WEBP_QUALITY = 90;

    static final int FG_AUTO = 0;
    static final int FG_ORIGINAL = 1;
    static final int FG_FROSTED_WHITE = 2;
    static final int FG_TINTED_GLASS = 3;
    static final int FG_MONO_WHITE = 4;
    static final int FG_MONO_CHARCOAL = 5;
    static final int FG_MONO_CUSTOM = 6;
    static final int FG_OUTLINE_BRAND = 7;
    static final int FG_OUTLINE_WHITE = 8;
    static final int FG_OUTLINE_CUSTOM = 9;
    static final int FG_DUOTONE = 10;
    static final int FG_INK_OUTLINE = 11;
    static final int FG_METAL_RELIEF = 12;
    static final int FG_DEBOSSED = 13;
    static final int FG_PHOSPHOR = 14;
    static final int FG_LINE_NEON = 15;
    static final int FG_DUOTONE_REMAP = 16;
    static final int FG_METAL_REMAP = 17;
    static final int FG_ACCENT_REMAP = 18;
    static final int FG_STICKER_BORDER = 19;
    static final int FG_DOT_MATRIX = 20;
    static final int MAX_FG_STYLE = FG_DOT_MATRIX;

    static final int HARMONY_NONE = 0;
    static final int HARMONY_FILM = 1;
    static final int HARMONY_MORANDI = 2;
    static final int HARMONY_WARM_AUTUMN = 3;
    static final int HARMONY_CYBER_COOL = 4;
    static final int HARMONY_WALLPAPER = 5;

    static final int MIN_FG_OPACITY = 25, MAX_FG_OPACITY = 100, DEFAULT_FG_OPACITY = 100;
    static final int DEFAULT_FG_TINT = 50;
    static final int FG_SHADOW_AUTO = -1;
    static final int DEFAULT_FG_LIGHT_ANGLE = 315;
    static final int DEFAULT_FG_CUSTOM_COLOR = 0xFF3B6DF6;
    static final int DEFAULT_FG_SECONDARY_COLOR = 0xFF8B5CF6;

    static final IconTone DEFAULT = new IconTone(0, 0, 100, 0);

    final int brightness, warmth, saturation, contrast, scale;
    final int fgStyle, fgCustomColor, fgSecondaryColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow, fgLightAngle;
    final int colorHarmony, colorHarmonyStrength;
    final int brandHint; // Transient per-icon brand tint (not persisted in recipes/prefs).
    final ColorMatrix colorMatrix;
    final ColorMatrixColorFilter filter;
    final boolean official, local;

    IconTone(int brightness, int warmth, int saturation, int contrast) {
        this(brightness, warmth, saturation, contrast, DEFAULT_SCALE, false, false);
    }

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local) {
        this(brightness, warmth, saturation, contrast, scale, official, local,
                FG_AUTO, DEFAULT_FG_CUSTOM_COLOR, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT,
                0, 0, FG_SHADOW_AUTO, DEFAULT_FG_LIGHT_ANGLE);
    }

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local,
             int fgStyle, int fgCustomColor, int fgOpacity, int fgTint,
             int fgEmboss, int fgGlow, int fgShadow, int fgLightAngle) {
        this(brightness, warmth, saturation, contrast, scale, official, local,
                fgStyle, fgCustomColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow, fgLightAngle,
                DEFAULT_FG_SECONDARY_COLOR, HARMONY_NONE, 0);
    }

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local,
             int fgStyle, int fgCustomColor, int fgOpacity, int fgTint,
             int fgEmboss, int fgGlow, int fgShadow, int fgLightAngle,
             int fgSecondaryColor, int colorHarmony, int colorHarmonyStrength) {
        this(brightness, warmth, saturation, contrast, scale, official, local,
                fgStyle, fgCustomColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow, fgLightAngle,
                fgSecondaryColor, colorHarmony, colorHarmonyStrength, 0);
    }

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local,
             int fgStyle, int fgCustomColor, int fgOpacity, int fgTint,
             int fgEmboss, int fgGlow, int fgShadow, int fgLightAngle,
             int fgSecondaryColor, int colorHarmony, int colorHarmonyStrength, int brandHint) {
        this.official = official;
        this.local = local;
        this.brightness = limit(brightness, -30, 30);
        this.warmth = limit(warmth, -40, 40);
        this.saturation = limit(saturation, 0, 160);
        this.contrast = limit(contrast, -30, 30);
        this.scale = limit(scale, MIN_SCALE, MAX_SCALE);
        this.fgStyle = limit(fgStyle, FG_AUTO, MAX_FG_STYLE);
        this.fgCustomColor = (fgCustomColor & 0x00FFFFFF) | 0xFF000000;
        this.fgSecondaryColor = (fgSecondaryColor & 0x00FFFFFF) | 0xFF000000;
        this.fgOpacity = limit(fgOpacity, MIN_FG_OPACITY, MAX_FG_OPACITY);
        this.fgTint = limit(fgTint, 0, 100);
        this.fgEmboss = limit(fgEmboss, 0, 100);
        this.fgGlow = limit(fgGlow, 0, 100);
        this.fgShadow = fgShadow < 0 ? FG_SHADOW_AUTO : limit(fgShadow, 0, 100);
        this.fgLightAngle = ((fgLightAngle % 360) + 360) % 360;
        this.colorHarmony = limit(colorHarmony, HARMONY_NONE, HARMONY_WALLPAPER);
        this.colorHarmonyStrength = limit(colorHarmonyStrength, 0, 100);
        this.brandHint = brandHint == 0 ? 0 : ((brandHint & 0x00FFFFFF) | 0xFF000000);
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(this.saturation / 100f);
        float gain = 1 + this.contrast / 100f;
        float offset = this.brightness * 1.5f + 128 * (1 - gain);
        float temp = this.warmth * .8f;
        matrix.postConcat(new ColorMatrix(new float[]{
            gain, 0, 0, 0, offset + temp,
            0, gain, 0, 0, offset,
            0, 0, gain, 0, offset - temp,
            0, 0, 0, 1, 0
        }));
        colorMatrix = matrix;
        filter = isColorDefault() ? null : new ColorMatrixColorFilter(matrix);
    }

    float[] matrixArray() {
        return colorMatrix.getArray();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IconTone)) return false;
        IconTone that = (IconTone) o;
        return brightness == that.brightness && warmth == that.warmth
                && saturation == that.saturation && contrast == that.contrast
                && scale == that.scale && fgStyle == that.fgStyle
                && fgCustomColor == that.fgCustomColor && fgSecondaryColor == that.fgSecondaryColor
                && fgOpacity == that.fgOpacity && fgTint == that.fgTint
                && fgEmboss == that.fgEmboss && fgGlow == that.fgGlow
                && fgShadow == that.fgShadow && fgLightAngle == that.fgLightAngle
                && colorHarmony == that.colorHarmony && colorHarmonyStrength == that.colorHarmonyStrength
                && brandHint == that.brandHint
                && official == that.official && local == that.local;
    }

    @Override
    public int hashCode() {
        return Objects.hash(brightness, warmth, saturation, contrast, scale,
                fgStyle, fgCustomColor, fgSecondaryColor, fgOpacity, fgTint,
                fgEmboss, fgGlow, fgShadow, fgLightAngle,
                colorHarmony, colorHarmonyStrength, brandHint, official, local);
    }

    private static int limit(int n, int lo, int hi) { return Math.max(lo, Math.min(hi, n)); }
    boolean isColorDefault() { return brightness == 0 && warmth == 0 && saturation == 100 && contrast == 0; }

    boolean hasPixelEffect() {
        return fgStyle > FG_ORIGINAL || fgOpacity < MAX_FG_OPACITY
                || fgEmboss > 0 || fgGlow > 0 || fgShadow > 0
                || (colorHarmony > HARMONY_NONE && colorHarmonyStrength > 0);
    }

    boolean isOutlineStyle() {
        return fgStyle == FG_OUTLINE_BRAND || fgStyle == FG_OUTLINE_WHITE || fgStyle == FG_OUTLINE_CUSTOM;
    }

    boolean hasColorOrFx() { return !isColorDefault() || hasPixelEffect(); }
    boolean isDefault() { return !hasColorOrFx() && scale == DEFAULT_SCALE; }
    float scaleFactor() { return scale / 100f; }

    boolean needsDarkPreviewWithoutPlate() {
        if (fgGlow > 0) return true;
        if (fgStyle == FG_FROSTED_WHITE || fgStyle == FG_TINTED_GLASS || fgStyle == FG_MONO_WHITE
                || fgStyle == FG_OUTLINE_WHITE || fgStyle == FG_OUTLINE_BRAND || fgStyle == FG_PHOSPHOR
                || fgStyle == FG_LINE_NEON) {
            return true;
        }
        if (fgStyle == FG_DUOTONE_REMAP) {
            return IconBackdrop.relativeLuminance(fgSecondaryColor) < 0.30;
        }
        if (fgStyle == FG_METAL_REMAP || fgStyle == FG_ACCENT_REMAP || fgStyle == FG_DOT_MATRIX) {
            return IconBackdrop.relativeLuminance(fgSecondaryColor) < 0.35;
        }
        if (fgStyle == FG_STICKER_BORDER) {
            return IconBackdrop.relativeLuminance(fgCustomColor) < 0.25 || fgTint < 35;
        }
        if (fgStyle == FG_METAL_RELIEF) {
            return 0.5 * (IconBackdrop.relativeLuminance(fgCustomColor)
                    + IconBackdrop.relativeLuminance(fgSecondaryColor)) >= 0.35;
        }
        if (fgStyle == FG_OUTLINE_CUSTOM) {
            return IconBackdrop.relativeLuminance(fgCustomColor) >= 0.35;
        }
        if (fgStyle == FG_DUOTONE) {
            return 0.5 * (IconBackdrop.relativeLuminance(fgCustomColor)
                    + IconBackdrop.relativeLuminance(fgSecondaryColor)) >= 0.42;
        }
        return fgStyle == FG_MONO_CUSTOM && IconBackdrop.relativeLuminance(fgCustomColor) >= 0.42;
    }

    int resolvedFgShadow(IconBackdrop b) {
        if (fgShadow >= 0) return fgShadow;
        return (b != null && b.hasPlate()) ? IconBackdrop.defaultFgShadow(b.style) : 0;
    }

    int resolvedFgStyle(IconBackdrop b) {
        if ((b == null || !b.hasPlate()) && fgStyle == FG_AUTO) return FG_ORIGINAL;
        return fgStyle;
    }

    IconTone withBrandHint(int hint) {
        int normalized = hint == 0 ? 0 : ((hint & 0x00FFFFFF) | 0xFF000000);
        if (normalized == this.brandHint) return this;
        return new IconTone(
            brightness, warmth, saturation, contrast, scale, official, local,
            fgStyle, fgCustomColor, fgOpacity, fgTint,
            fgEmboss, fgGlow, fgShadow, fgLightAngle,
            fgSecondaryColor, colorHarmony, colorHarmonyStrength, normalized
        );
    }

    IconTone withForegroundFrom(IconTone source) {
        if (source == null) return this;
        return new IconTone(
            brightness, warmth, saturation, contrast, scale, official, local,
            source.fgStyle, source.fgCustomColor, source.fgOpacity, source.fgTint,
            source.fgEmboss, source.fgGlow, source.fgShadow, source.fgLightAngle,
            source.fgSecondaryColor, source.colorHarmony, source.colorHarmonyStrength, brandHint
        );
    }

    boolean matchesPreset(IconTone other) {
        if (other == null) return false;
        return brightness == other.brightness && warmth == other.warmth
                && saturation == other.saturation && contrast == other.contrast
                && scale == other.scale && fgStyle == other.fgStyle
                && fgCustomColor == other.fgCustomColor
                && fgSecondaryColor == other.fgSecondaryColor
                && fgOpacity == other.fgOpacity
                && fgTint == other.fgTint && fgEmboss == other.fgEmboss
                && fgGlow == other.fgGlow && fgShadow == other.fgShadow
                && fgLightAngle == other.fgLightAngle
                && colorHarmony == other.colorHarmony
                && colorHarmonyStrength == other.colorHarmonyStrength;
    }

    String cacheKey() {
        return brightness + "," + warmth + "," + saturation + "," + contrast + "," + scale
                + ":" + official + ":" + local + ":" + fgStyle + ":" + fgCustomColor
                + ":" + fgSecondaryColor + ":" + fgOpacity + ":" + fgTint + ":" + fgEmboss
                + ":" + fgGlow + ":" + fgShadow + ":" + fgLightAngle
                + ":" + colorHarmony + ":" + colorHarmonyStrength
                + (brandHint != 0 ? ":bh" + brandHint : "");
    }

    /** Compact 5-field format used exclusively for per-icon tone overrides. */
    String encode() {
        return brightness + "," + warmth + "," + saturation + "," + contrast + "," + scale;
    }

    static IconTone decode(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String[] p = raw.split(",");
        if (p.length != 5) return null;
        try {
            IconTone t = new IconTone(
                Integer.parseInt(p[0].trim()),
                Integer.parseInt(p[1].trim()),
                Integer.parseInt(p[2].trim()),
                Integer.parseInt(p[3].trim()),
                Integer.parseInt(p[4].trim()),
                false, false);
            return t.isDefault() ? null : t;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    String fgStyleName() {
        switch (fgStyle) {
            case FG_FROSTED_WHITE: return "霜白";
            case FG_TINTED_GLASS: return "淡彩";
            case FG_MONO_WHITE: return "纯白";
            case FG_MONO_CHARCOAL: return "深炭";
            case FG_MONO_CUSTOM: return "纯色";
            case FG_OUTLINE_BRAND: return "原彩线框";
            case FG_OUTLINE_WHITE: return "纯白线框";
            case FG_OUTLINE_CUSTOM: return "自选线框";
            case FG_DUOTONE: return "双色渐变";
            case FG_INK_OUTLINE: return "漫画描边";
            case FG_METAL_RELIEF: return "金属浮雕";
            case FG_DEBOSSED: return "热升华凹印";
            case FG_PHOSPHOR: return "荧光扫描";
            case FG_LINE_NEON: return "霓虹彩线";
            case FG_DUOTONE_REMAP: return "双色重映";
            case FG_METAL_REMAP: return "金属换色";
            case FG_ACCENT_REMAP: return "点睛换色";
            case FG_STICKER_BORDER: return "贴纸边框";
            case FG_DOT_MATRIX: return "点阵灯珠";
            case FG_ORIGINAL: return "原彩";
            case FG_AUTO:
            default: return "自动";
        }
    }

    String harmonyShortName() {
        switch (colorHarmony) {
            case HARMONY_FILM: return "胶片";
            case HARMONY_MORANDI: return "莫兰迪";
            case HARMONY_WARM_AUTUMN: return "焦糖";
            case HARMONY_CYBER_COOL: return "冷青";
            case HARMONY_WALLPAPER: return "氛围";
            default: return "";
        }
    }

    String foregroundTag() {
        if (fgStyle > FG_ORIGINAL) return fgStyleName();
        if (colorHarmony > HARMONY_NONE && colorHarmonyStrength > 0) return harmonyShortName();
        if (fgGlow > 0) return "辉光";
        if (fgEmboss > 0) return "浮雕";
        if (fgOpacity < MAX_FG_OPACITY) return "透明 " + fgOpacity + "%";
        if (fgShadow > 0) return "前景投影";
        return "";
    }

    String summary() {
        StringBuilder sb = new StringBuilder();
        String fgTag = foregroundTag();
        if (!fgTag.isEmpty()) sb.append(fgTag);
        if (scale != DEFAULT_SCALE) appendPart(sb, "大小 " + scale + "%");
        if (brightness != 0) appendPart(sb, "亮度 " + (brightness > 0 ? "+" : "") + brightness);
        if (warmth != 0) appendPart(sb, (warmth < 0 ? "偏冷 " : "偏暖 ") + Math.abs(warmth));
        if (saturation != 100) appendPart(sb, "饱和 " + saturation + "%");
        if (contrast != 0) appendPart(sb, "对比 " + (contrast > 0 ? "+" : "") + contrast);
        return sb.length() == 0 ? "默认" : sb.toString();
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (sb.length() > 0) sb.append(" · ");
        sb.append(part);
    }

    static IconTone load(SharedPreferences p) {
        int brightness = p.getInt("tone_light", 0);
        int warmth = p.getInt("tone_temp", 0);
        int saturation = p.getInt("tone_sat", 100);
        int contrast = p.getInt("tone_contrast", 0);
        int scale = p.getInt("tone_scale", DEFAULT_SCALE);
        boolean official = p.getBoolean("tone_official", false);
        boolean local = p.getBoolean("tone_local", false);
        if (p.contains("tone_fg_style")) {
            return new IconTone(
                brightness, warmth, saturation, contrast, scale, official, local,
                p.getInt("tone_fg_style", FG_AUTO),
                p.getInt("tone_fg_custom_color", DEFAULT_FG_CUSTOM_COLOR),
                p.getInt("tone_fg_opacity", DEFAULT_FG_OPACITY),
                p.getInt("tone_fg_tint", DEFAULT_FG_TINT),
                p.getInt("tone_fg_emboss", 0),
                p.getInt("tone_fg_glow", 0),
                p.getInt("tone_fg_shadow", FG_SHADOW_AUTO),
                p.getInt("tone_fg_light_angle", DEFAULT_FG_LIGHT_ANGLE),
                p.getInt("tone_fg_secondary_color", DEFAULT_FG_SECONDARY_COLOR),
                p.getInt("tone_color_harmony", HARMONY_NONE),
                p.getInt("tone_color_harmony_strength", 0));
        }
        // One-time silent read migration from legacy backdrop_fg_* keys.
        if (Product.BACKDROP && p.contains("backdrop_fg_style")) {
            return new IconTone(
                brightness, warmth, saturation, contrast, scale, official, local,
                p.getInt("backdrop_fg_style", FG_AUTO),
                p.getInt("backdrop_fg_custom_color", DEFAULT_FG_CUSTOM_COLOR),
                p.getInt("backdrop_fg_opacity", DEFAULT_FG_OPACITY),
                p.getInt("backdrop_fg_tint", DEFAULT_FG_TINT),
                p.getInt("backdrop_fg_emboss", 0),
                p.getInt("backdrop_fg_glow", 0),
                p.getInt("backdrop_fg_shadow", FG_SHADOW_AUTO),
                p.getInt("backdrop_light_angle", DEFAULT_FG_LIGHT_ANGLE));
        }
        return new IconTone(brightness, warmth, saturation, contrast, scale, official, local);
    }

    void save(SharedPreferences p) {
        p.edit()
            .putInt("tone_light", brightness)
            .putInt("tone_temp", warmth)
            .putInt("tone_sat", saturation)
            .putInt("tone_contrast", contrast)
            .putInt("tone_scale", scale)
            .putBoolean("tone_official", official)
            .putBoolean("tone_local", local)
            .putInt("tone_fg_style", fgStyle)
            .putInt("tone_fg_custom_color", fgCustomColor)
            .putInt("tone_fg_opacity", fgOpacity)
            .putInt("tone_fg_tint", fgTint)
            .putInt("tone_fg_emboss", fgEmboss)
            .putInt("tone_fg_glow", fgGlow)
            .putInt("tone_fg_shadow", fgShadow)
            .putInt("tone_fg_light_angle", fgLightAngle)
            .putInt("tone_fg_secondary_color", fgSecondaryColor)
            .putInt("tone_color_harmony", colorHarmony)
            .putInt("tone_color_harmony_strength", colorHarmonyStrength)
            .apply();
    }

    boolean appliesColor(String key) {
        return key != null && (key.startsWith("t/") || key.startsWith("r/")
                || (Product.SMARTISAN && official && key.startsWith("s/"))
                || (local && key.startsWith("u/")));
    }

    IconTone scaleOnly() {
        return scale == DEFAULT_SCALE ? null : new IconTone(0, 0, 100, 0, scale, false, false);
    }

    IconTone resolveFor(String key) {
        if (key == null) return null;
        if (appliesColor(key)) return isDefault() ? null : this;
        if (Product.SMARTISAN && key.startsWith("s/") && scale != DEFAULT_SCALE) return scaleOnly();
        return null;
    }

    @Override public boolean applies(String key) {
        return resolveFor(key) != null;
    }

    private static final ThreadLocal<Paint> THREAD_PAINT = ThreadLocal.withInitial(Paint::new);

    static Bitmap applyBitmap(Bitmap source, IconTone t, IconBackdrop b) {
        return applyBitmap(source, t, b, 0);
    }

    static Bitmap applyBitmap(Bitmap source, IconTone t, IconBackdrop b, int maxSide) {
        int sw = source.getWidth(), sh = source.getHeight();
        int w = sw, h = sh;
        if (maxSide > 0 && Math.max(sw, sh) > maxSide) {
            float ratio = (float) maxSide / Math.max(sw, sh);
            w = Math.max(1, Math.round(sw * ratio));
            h = Math.max(1, Math.round(sh * ratio));
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setDensity(source.getDensity());
        Paint paint = THREAD_PAINT.get();
        paint.reset();
        paint.setFilterBitmap(true);
        paint.setAntiAlias(true);
        Canvas canvas = new Canvas(result);
        if ((b != null && b.isEnabled()) || (t != null && t.hasPixelEffect())) {
            IconBackdrop.drawForegroundOnBackdrop(canvas, new RectF(0, 0, w, h), source, t, b, paint);
            return result;
        }
        paint.setColorFilter(t == null ? null : t.filter);
        if (t == null || t.scale == DEFAULT_SCALE) {
            if (w == sw && h == sh) canvas.drawBitmap(source, 0, 0, paint);
            else canvas.drawBitmap(source, null, new RectF(0, 0, w, h), paint);
        } else {
            float f = t.scaleFactor(), hw = w * f / 2f, hh = h * f / 2f;
            canvas.drawBitmap(source, null, new RectF(w / 2f - hw, h / 2f - hh, w / 2f + hw, h / 2f + hh), paint);
        }
        return result;
    }

    @SuppressWarnings("deprecation")
    private static boolean compressWebpLossy(Bitmap bitmap, int quality, OutputStream out) {
        Bitmap.CompressFormat format = Build.VERSION.SDK_INT >= 30
                ? Bitmap.CompressFormat.WEBP_LOSSY
                : Bitmap.CompressFormat.WEBP;
        return bitmap.compress(format, quality, out);
    }

    private static void encodeStream(InputStream in, OutputStream out, IconTone active, IconBackdrop backdrop,
                                     boolean webpLossy, int maxSide) throws IOException {
        boolean hasEffect = (active != null && !active.isDefault()) || (backdrop != null && backdrop.isEnabled());
        if (!hasEffect && !webpLossy && maxSide > 0 && in instanceof java.io.ByteArrayInputStream) {
            in.mark(0);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            in.reset();
            if (bounds.outWidth > 0 && bounds.outHeight > 0 && Math.max(bounds.outWidth, bounds.outHeight) <= maxSide) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                return;
            }
        }
        Bitmap source = BitmapFactory.decodeStream(in);
        if (source == null) throw new IOException("读取图标失败，请重新安装完整图标包");
        Bitmap result = null;
        try {
            boolean needsResize = maxSide > 0 && Math.max(source.getWidth(), source.getHeight()) > maxSide;
            Bitmap target = source;
            if (hasEffect || needsResize) {
                result = applyBitmap(source, active, backdrop, maxSide);
                target = result;
            }
            boolean ok = webpLossy
                    ? compressWebpLossy(target, CUSTOM_WEBP_QUALITY, out)
                    : target.compress(Bitmap.CompressFormat.PNG, 100, out);
            if (!ok) {
                throw new IOException("图标压缩保存失败，请检查剩余空间");
            }
        } finally {
            if (result != null) result.recycle();
            source.recycle();
        }
    }

    @Override public void write(InputStream in, OutputStream out) throws IOException {
        encodeStream(in, out, this, null, false, CUSTOM_PACK_SIZE);
    }

    /** Combined global tone, adjustable backdrop, and per-icon overrides. Single-icon overrides keep global foreground fx. */
    static final class Profile implements PackWriter.Transform {
        static final String OVERRIDE_PREFIX = "tone_item:";
        static final String STYLE_OVERRIDE_PREFIX = "style_item:";
        static final Profile EXPORT_DEFAULT = new Profile(DEFAULT, IconBackdrop.NONE, Collections.emptyMap());
        private static volatile GlassIconTuning sGlassTuningCache;
        private static volatile BrandColorTable sBrandColorsCache;

        final IconTone global;
        final IconBackdrop backdrop;
        final Map<String, IconTone> overrides;
        final Map<String, AppearanceRecipe.Entry> styleOverrides;
        final GlassIconTuning tuning;
        final BrandColorTable brandColors;

        Profile(IconTone global, IconBackdrop backdrop, Map<String, IconTone> overrides) {
            this(global, backdrop, overrides, Collections.emptyMap(), GlassIconTuning.EMPTY, BrandColorTable.EMPTY);
        }

        Profile(IconTone global, IconBackdrop backdrop, Map<String, IconTone> overrides,
                Map<String, AppearanceRecipe.Entry> styleOverrides, GlassIconTuning tuning) {
            this(global, backdrop, overrides, styleOverrides, tuning, BrandColorTable.EMPTY);
        }

        Profile(IconTone global, IconBackdrop backdrop, Map<String, IconTone> overrides,
                Map<String, AppearanceRecipe.Entry> styleOverrides, GlassIconTuning tuning,
                BrandColorTable brandColors) {
            this.global = global == null ? DEFAULT : global;
            this.backdrop = backdrop == null ? IconBackdrop.NONE : backdrop;
            this.tuning = tuning == null ? GlassIconTuning.EMPTY : tuning;
            this.brandColors = brandColors == null ? BrandColorTable.EMPTY : brandColors;
            Map<String, AppearanceRecipe.Entry> styleCopy = new LinkedHashMap<>();
            if (styleOverrides != null) {
                for (Map.Entry<String, AppearanceRecipe.Entry> e : styleOverrides.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null) {
                        styleCopy.put(e.getKey(), e.getValue());
                    }
                }
            }
            this.styleOverrides = Collections.unmodifiableMap(styleCopy);
            Map<String, IconTone> copy = new LinkedHashMap<>();
            if (overrides != null) {
                for (Map.Entry<String, IconTone> e : overrides.entrySet()) {
                    if (e.getKey() != null && !styleCopy.containsKey(e.getKey())
                            && e.getValue() != null && !e.getValue().isDefault()) {
                        copy.put(e.getKey(), e.getValue());
                    }
                }
            }
            this.overrides = Collections.unmodifiableMap(copy);
        }

        static GlassIconTuning loadGlassTuning(Context ctx) {
            if (!"glass".equals(Product.STYLE) || ctx == null) return GlassIconTuning.EMPTY;
            GlassIconTuning cached = sGlassTuningCache;
            if (cached != null) return cached;
            synchronized (Profile.class) {
                if (sGlassTuningCache == null) {
                    try (InputStream in = ctx.getAssets().open(GlassIconTuning.ASSET_NAME)) {
                        sGlassTuningCache = GlassIconTuning.parse(in);
                    } catch (IOException e) {
                        sGlassTuningCache = GlassIconTuning.EMPTY;
                    }
                }
                return sGlassTuningCache;
            }
        }

        static BrandColorTable loadBrandColors(Context ctx) {
            if (!"line".equals(Product.STYLE) || ctx == null) return BrandColorTable.EMPTY;
            BrandColorTable cached = sBrandColorsCache;
            if (cached != null) return cached;
            synchronized (Profile.class) {
                if (sBrandColorsCache == null) {
                    try (InputStream in = ctx.getAssets().open(BrandColorTable.ASSET_NAME)) {
                        sBrandColorsCache = BrandColorTable.parse(in);
                    } catch (IOException e) {
                        sBrandColorsCache = BrandColorTable.EMPTY;
                    }
                }
                return sBrandColorsCache;
            }
        }

        static Profile load(Context ctx) {
            BackdropImageStore.init(ctx);
            return load(appearancePrefs(ctx), loadGlassTuning(ctx), loadBrandColors(ctx));
        }

        static Profile load(SharedPreferences p) {
            return load(p, GlassIconTuning.EMPTY, BrandColorTable.EMPTY);
        }

        static Profile load(SharedPreferences p, GlassIconTuning tuning) {
            return load(p, tuning, BrandColorTable.EMPTY);
        }

        static Profile load(SharedPreferences p, GlassIconTuning tuning, BrandColorTable brandColors) {
            IconTone g = IconTone.load(p);
            IconBackdrop b = IconBackdrop.load(p);
            Map<String, AppearanceRecipe.Entry> styleMap = new LinkedHashMap<>();
            Map<String, IconTone> map = new LinkedHashMap<>();
            Map<String, ?> all = p.getAll();
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String k = entry.getKey();
                if (k.startsWith(STYLE_OVERRIDE_PREFIX) && entry.getValue() instanceof String) {
                    String targetKey = k.substring(STYLE_OVERRIDE_PREFIX.length());
                    if (!Product.SMARTISAN && targetKey.startsWith("s/")) continue;
                    AppearanceRecipe.Entry decoded = AppearanceRecipe.decode((String) entry.getValue(), false, false, false, false);
                    if (decoded != null) styleMap.put(targetKey, decoded);
                }
            }
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String k = entry.getKey();
                if (k.startsWith(OVERRIDE_PREFIX) && entry.getValue() instanceof String) {
                    String targetKey = k.substring(OVERRIDE_PREFIX.length());
                    if (!Product.SMARTISAN && targetKey.startsWith("s/")) continue;
                    if (styleMap.containsKey(targetKey)) continue;
                    IconTone t = decode((String) entry.getValue());
                    if (t != null) map.put(targetKey, t);
                }
            }
            return new Profile(g, b, map, styleMap, tuning, brandColors);
        }

        static void saveOverride(SharedPreferences p, String key, IconTone t) {
            if (key == null || key.isEmpty()) return;
            SharedPreferences.Editor ed = p.edit();
            ed.remove(STYLE_OVERRIDE_PREFIX + key);
            if (t == null || t.isDefault()) ed.remove(OVERRIDE_PREFIX + key);
            else ed.putString(OVERRIDE_PREFIX + key, t.encode());
            ed.apply();
        }

        static void saveStyleOverride(SharedPreferences p, String key, IconBackdrop b, IconTone t) {
            if (key == null || key.isEmpty()) return;
            SharedPreferences.Editor ed = p.edit();
            ed.remove(OVERRIDE_PREFIX + key);
            ed.putString(STYLE_OVERRIDE_PREFIX + key, AppearanceRecipe.encode(b, t));
            ed.apply();
        }

        static void clearOverride(SharedPreferences p, String key) {
            if (key == null || key.isEmpty()) return;
            p.edit()
                .remove(OVERRIDE_PREFIX + key)
                .remove(STYLE_OVERRIDE_PREFIX + key)
                .apply();
        }

        static void clearAllOverrides(SharedPreferences p) {
            SharedPreferences.Editor ed = p.edit();
            for (String k : p.getAll().keySet()) {
                if (k.startsWith(OVERRIDE_PREFIX) || k.startsWith(STYLE_OVERRIDE_PREFIX)) ed.remove(k);
            }
            ed.apply();
        }

        private boolean tuningActive() {
            return !tuning.isEmpty() && ((Product.BACKDROP && backdrop.isEnabled()) || !global.isDefault());
        }

        IconTone resolve(String key) {
            if (key == null) return null;
            IconTone resolved;
            if (Product.SMARTISAN || !key.startsWith("s/")) {
                AppearanceRecipe.Entry full = styleOverrides.get(key);
                if (full != null) {
                    resolved = full.tone.isDefault() ? null : full.tone;
                    return attachBrandHint(key, resolved);
                }
                IconTone single = overrides.get(key);
                if (single != null) {
                    resolved = (global.appliesColor(key) && global.hasPixelEffect())
                            ? single.withForegroundFrom(global)
                            : single;
                    return attachBrandHint(key, resolved);
                }
            }
            IconTone base = global.resolveFor(key);
            if (tuningActive()) {
                IconBackdrop resolvedBd = resolveBackdrop(key);
                resolved = tuning.applyTone(key, base, resolvedBd);
            } else {
                resolved = base;
            }
            return attachBrandHint(key, resolved);
        }

        private IconTone attachBrandHint(String key, IconTone tone) {
            if (tone == null || tone.brandHint != 0 || brandColors.isEmpty()) return tone;
            int bc = brandColors.colorForKey(key);
            return bc != 0 ? tone.withBrandHint(bc) : tone;
        }

        IconBackdrop resolveBackdrop(String key) {
            if (key == null) return null;
            IconBackdrop resolved = null;
            if (Product.SMARTISAN || !key.startsWith("s/")) {
                AppearanceRecipe.Entry full = styleOverrides.get(key);
                if (full != null) {
                    if (!Product.BACKDROP || !full.backdrop.isEnabled()) return null;
                    resolved = tuning.isEmpty() ? full.backdrop : tuning.applyBackdrop(key, full.backdrop);
                }
            }
            if (resolved == null) {
                if (!backdrop.applies(key)) return null;
                resolved = tuningActive() ? tuning.applyBackdrop(key, backdrop) : backdrop;
            }
            if (resolved != null && resolved.tintOverride == 0 && !brandColors.isEmpty()) {
                int bc = brandColors.colorForKey(key);
                if (bc != 0) resolved = resolved.withTintOverride(bc);
            }
            return resolved;
        }

        boolean hasOverride(String key) {
            return key != null && (styleOverrides.containsKey(key) || overrides.containsKey(key));
        }

        boolean hasFullStyleOverride(String key) {
            return key != null && styleOverrides.containsKey(key);
        }

        java.util.List<String> allOverrideKeys() {
            java.util.List<String> keys = new java.util.ArrayList<>(styleOverrides.size() + overrides.size());
            keys.addAll(styleOverrides.keySet());
            for (String k : overrides.keySet()) {
                if (!styleOverrides.containsKey(k)) keys.add(k);
            }
            return keys;
        }

        String overrideSummary(String key) {
            AppearanceRecipe.Entry full = styleOverrides.get(key);
            if (full != null) {
                String tn = full.tone.summary();
                if (!Product.BACKDROP) return tn;
                boolean hasBd = full.backdrop.isEnabled();
                String bd = hasBd ? full.backdrop.styleName() + "底板" : "无底板";
                if (!hasBd) return "无底板 · " + tn;
                return "默认".equals(tn) ? bd : bd + " · " + tn;
            }
            IconTone t = overrides.get(key);
            return t == null ? "默认" : t.summary();
        }

        int overrideCount() { return styleOverrides.size() + overrides.size(); }
        boolean hasAny() {
            return !global.isDefault() || (Product.BACKDROP && backdrop.isEnabled())
                    || !overrides.isEmpty() || !styleOverrides.isEmpty();
        }

        @Override public boolean applies(String key) {
            return resolve(key) != null || resolveBackdrop(key) != null;
        }

        static Profile forCustomExport(Profile tone) {
            return tone != null ? tone : EXPORT_DEFAULT;
        }

        @Override public boolean supportsWebp() {
            return true;
        }

        @Override public boolean alwaysCompress() {
            return true;
        }

        @Override public String progressLabel() {
            return hasAny() ? "正在微调并打包" : "正在压缩并打包";
        }

        @Override public void write(InputStream in, OutputStream out) throws IOException {
            global.write(in, out);
        }

        @Override public void write(String key, InputStream in, OutputStream out) throws IOException {
            encodeStream(in, out, resolve(key), resolveBackdrop(key), false, CUSTOM_PACK_SIZE);
        }

        @Override public void writeWebp(String key, InputStream in, OutputStream out) throws IOException {
            encodeStream(in, out, resolve(key), resolveBackdrop(key), true, CUSTOM_PACK_SIZE);
        }
    }
}
