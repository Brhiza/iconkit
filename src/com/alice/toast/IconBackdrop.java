package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Immutable adjustable icon backdrop shared across Compose previews, picker, APK, and theme exports. */
final class IconBackdrop {
    static final int STYLE_NONE = 0;
    static final int STYLE_WHITE = 1;
    static final int STYLE_SOFT = 2;
    static final int STYLE_DARK = 3;
    static final int STYLE_TINT = 4;
    static final int STYLE_BRAND = 5;
    static final int STYLE_LIQUID_GLASS = 6;
    static final int STYLE_CLEAR_GLASS = 7;

    static final int FG_AUTO = 0;
    static final int FG_ORIGINAL = 1;
    static final int FG_FROSTED_WHITE = 2;
    static final int FG_TINTED_GLASS = 3;
    static final int FG_MONO_WHITE = 4;

    static final int MIN_CORNER = 0, MAX_CORNER = 50, DEFAULT_CORNER = 26;
    static final int MIN_ICON_SCALE = 52, MAX_ICON_SCALE = 86, DEFAULT_ICON_SCALE = 68;
    static final int MIN_INSET = 0, MAX_INSET = 14, DEFAULT_INSET = 6;

    static final IconBackdrop NONE = new IconBackdrop(STYLE_NONE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop WHITE_CARD = new IconBackdrop(STYLE_WHITE, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop SOFT_CARD = new IconBackdrop(STYLE_SOFT, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop DARK_CARD = new IconBackdrop(STYLE_DARK, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);
    static final IconBackdrop TINT_CARD = new IconBackdrop(STYLE_TINT, DEFAULT_CORNER, DEFAULT_ICON_SCALE, DEFAULT_INSET, false, false);

    static final IconBackdrop OBSIDIAN_ROUND = new IconBackdrop(STYLE_DARK, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_ORIGINAL, defaultRim(STYLE_DARK), false);
    static final IconBackdrop LIGHT_ADAPTIVE = new IconBackdrop(STYLE_BRAND, 50, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_AUTO, defaultRim(STYLE_BRAND), false);
    static final IconBackdrop HYPER_GLASS = new IconBackdrop(STYLE_LIQUID_GLASS, 25, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_FROSTED_WHITE, 92, true);
    static final IconBackdrop CLEAR_GLASS = new IconBackdrop(STYLE_CLEAR_GLASS, 27, DEFAULT_ICON_SCALE, DEFAULT_INSET,
            false, false, FG_ORIGINAL, defaultRim(STYLE_CLEAR_GLASS), true);

    private static final int CERAMIC_BOTTOM = 0xFFEFF3F8;
    private static final int FALLBACK_TINT = 0xFF8EA4C2;

    final int style, corner, iconScale, outerInset, fgStyle, rim;
    final boolean official, local, squircle;

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local) {
        this(style, corner, iconScale, outerInset, official, local,
                defaultForeground(style), defaultRim(style), isGlass(style));
    }

    IconBackdrop(int style, int corner, int iconScale, int outerInset, boolean official, boolean local,
                 int fgStyle, int rim, boolean squircle) {
        this.style = limit(style, STYLE_NONE, STYLE_CLEAR_GLASS);
        this.corner = limit(corner, MIN_CORNER, MAX_CORNER);
        this.iconScale = limit(iconScale, MIN_ICON_SCALE, MAX_ICON_SCALE);
        this.outerInset = limit(outerInset, MIN_INSET, MAX_INSET);
        this.official = official;
        this.local = local;
        this.fgStyle = limit(fgStyle, FG_AUTO, FG_MONO_WHITE);
        this.rim = limit(rim, 0, 100);
        this.squircle = squircle;
    }

    private static boolean isGlass(int style) {
        return style == STYLE_LIQUID_GLASS || style == STYLE_CLEAR_GLASS;
    }

    private static int defaultForeground(int style) {
        return style == STYLE_BRAND || style == STYLE_LIQUID_GLASS ? FG_AUTO : FG_ORIGINAL;
    }

    static int defaultRim(int style) {
        switch (style) {
            case STYLE_LIQUID_GLASS: return 88;
            case STYLE_CLEAR_GLASS: return 78;
            case STYLE_WHITE:
            case STYLE_BRAND: return 24;
            default: return 30;
        }
    }

    String cacheKey() {
        return style + ":" + corner + ":" + iconScale + ":" + outerInset
                + ":" + fgStyle + ":" + rim + ":" + squircle;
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
            case STYLE_BRAND: return "浅混搭";
            case STYLE_LIQUID_GLASS: return "澎湃玻璃";
            case STYLE_CLEAR_GLASS: return "清透原彩";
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
        if (!p.contains("backdrop_style") && "glass".equals(Product.STYLE)) return HYPER_GLASS;
        int style = limit(p.getInt("backdrop_style", STYLE_NONE), STYLE_NONE, STYLE_CLEAR_GLASS);
        return new IconBackdrop(
            style,
            p.getInt("backdrop_corner", DEFAULT_CORNER),
            p.getInt("backdrop_icon_scale", DEFAULT_ICON_SCALE),
            p.getInt("backdrop_inset", DEFAULT_INSET),
            p.getBoolean("backdrop_official", false),
            p.getBoolean("backdrop_local", false),
            p.getInt("backdrop_fg_style", defaultForeground(style)),
            p.getInt("backdrop_rim", defaultRim(style)),
            p.getBoolean("backdrop_squircle", isGlass(style))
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
            .putInt("backdrop_fg_style", fgStyle)
            .putInt("backdrop_rim", rim)
            .putBoolean("backdrop_squircle", squircle)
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
                return new int[]{0xFF282D37, 0xFF11151D, 0x28FFFFFF};
            case STYLE_BRAND:
                return new int[]{Color.WHITE, CERAMIC_BOTTOM, 0x1A182233};
            case STYLE_LIQUID_GLASS:
                return new int[]{0x52E6F6FF, 0x42BCE6FF, 0xDFFFFFFF};
            case STYLE_CLEAR_GLASS:
                return new int[]{0x36F0FAFF, 0x24C6ECFF, 0xC7FFFFFF};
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
        int visible = 0, saturated = 0;
        double hueX = 0, hueY = 0;
        float saturation = 0, value = 0;
        float[] hsv = new float[3];
        for (int row = 0; row < 12; row++) {
            int y = sampleCoordinate(row, source.getHeight(), 12);
            for (int col = 0; col < 12; col++) {
                int pixel = source.getPixel(sampleCoordinate(col, source.getWidth(), 12), y);
                if (Color.alpha(pixel) < 96) continue;
                visible++;
                Color.colorToHSV(pixel, hsv);
                if (hsv[1] < .48f || hsv[2] < .38f) continue;
                saturated++;
                double angle = Math.toRadians(hsv[0]);
                hueX += Math.cos(angle);
                hueY += Math.sin(angle);
                saturation += hsv[1];
                value += hsv[2];
            }
        }
        if (saturated < 8 || saturated < visible * .46f || Math.hypot(hueX, hueY) < saturated * .88f) {
            return ceramic;
        }
        hsv[0] = (float) ((Math.toDegrees(Math.atan2(hueY, hueX)) + 360) % 360);
        hsv[1] = Math.min(1f, saturation / saturated * 1.12f);
        hsv[2] = Math.min(.91f, Math.max(.62f, value / saturated));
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
        if (effFgStyle <= FG_ORIGINAL || source == null || source.isRecycled()) return source;
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);

        // A bounded sample distinguishes large dark shapes and rare white marks before the pixel pass.
        int visible = 0, dark = 0, vivid = 0, white = 0;
        int grid = 24;
        for (int row = 0; row < grid; row++) {
            int offset = sampleCoordinate(row, height, grid) * width;
            for (int col = 0; col < grid; col++) {
                int pixel = pixels[offset + sampleCoordinate(col, width, grid)];
                if (Color.alpha(pixel) < 96) continue;
                visible++;
                float luminance = luminance(pixel);
                int chroma = chroma(pixel);
                if (luminance < 52) dark++;
                if (chroma > 108) vivid++;
                if (luminance > 225 && chroma < 28) white++;
            }
        }
        float darkFloor = .16f + .55f * smoothStep(.06f, .30f, dark / (float) Math.max(1, visible));
        boolean recessWhite = white > 0 && white <= visible * .22f && vivid >= visible * .62f;
        for (int y = 0, index = 0; y < height; y++) {
            float sheen = y / (float) Math.max(1, height - 1);
            int tintPearl = Color.rgb(242 - Math.round(sheen * 15), 249 - Math.round(sheen * 10), 255);
            for (int x = 0; x < width; x++, index++) {
                int pixel = pixels[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                if (effFgStyle == FG_TINTED_GLASS) {
                    pixels[index] = mixRgb(tintPearl, pixel, .48f, Math.round(alpha * .86f));
                    continue;
                }

                float lightness = luminance(pixel);
                int chroma = chroma(pixel);
                float detail = smoothStep(14, 86, lightness + .25f * chroma);
                float opacity = darkFloor + (1f - darkFloor) * detail;
                if (recessWhite) {
                    float whiteMark = smoothStep(201, 240, lightness) * (1f - smoothStep(16, 64, chroma));
                    opacity *= 1f - .82f * whiteMark;
                }
                if (effFgStyle == FG_MONO_WHITE) {
                    pixels[index] = withAlpha(Color.WHITE, Math.round(alpha * opacity));
                } else {
                    int pearl = Math.round(229 + 24 * smoothStep(35, 230, lightness) - 11 * sheen);
                    pixels[index] = Color.argb(Math.round(alpha * opacity * .98f), pearl,
                            Math.min(255, pearl + 4), Math.min(255, pearl + 9));
                }
            }
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint) {
        if (source == null || source.isRecycled() || bounds.isEmpty()) return;
        RectF card = cardRect(bounds, b);
        Path plate = buildPlatePath(card, b.corner, b.squircle);
        boolean glass = isGlass(b.style);
        int[] brand = b.style == STYLE_BRAND ? analyzeBrandPlate(source) : null;
        boolean brandColor = brand != null && brand[0] != 0;
        int tint = b.style == STYLE_TINT ? extractTintColor(source) : FALLBACK_TINT;
        int[] palette = paletteColors(b.style, tint);
        int fgStyle = b.fgStyle;
        if (fgStyle == FG_AUTO) {
            fgStyle = b.style == STYLE_LIQUID_GLASS ? FG_FROSTED_WHITE : brandColor ? FG_MONO_WHITE : FG_ORIGINAL;
        }

        Paint platePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (b.isEnabled()) drawPlateShadow(canvas, bounds, card, plate, platePaint);
        drawPlateInterior(canvas, card, plate, platePaint, b.style, palette, brand);
        Bitmap foreground = transformForeground(source, fgStyle);
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            float fit = Math.min(card.width() / source.getWidth(), card.height() / source.getHeight());
            float scale = fit * b.iconScaleFactor() * (tone == null ? 1f : tone.scaleFactor());
            float hw = source.getWidth() * scale / 2f, hh = source.getHeight() * scale / 2f;
            RectF dest = new RectF(card.centerX() - hw, card.centerY() - hh, card.centerX() + hw, card.centerY() + hh);
            Paint paint = new Paint(fgPaint);
            paint.setColorFilter(tone == null ? null : tone.filter);
            if (glass || brandColor || b.style == STYLE_TINT) {
                paint.setShadowLayer(card.width() * .018f, 0, card.width() * .012f,
                        glass ? 0x38000C2A : 0x260B1727);
            }
            canvas.drawBitmap(foreground, null, dest, paint);
        } finally {
            canvas.restoreToCount(checkpoint);
            if (foreground != source) foreground.recycle();
        }
        drawPlateRim(canvas, card, platePaint, b, brandColor, palette[2]);
    }

    private static void drawPlateShadow(Canvas canvas, RectF bounds, RectF card, Path plate, Paint paint) {
        float pad = Math.min(card.left - bounds.left, card.top - bounds.top);
        if (pad <= 0f) return;
        float blur = Math.min(card.width() * .042f, pad * .54f);
        float offset = Math.min(card.width() * .018f, pad * .22f);
        int checkpoint = canvas.save();
        canvas.clipRect(bounds);
        canvas.clipOutPath(plate);
        paint.setColor(Color.BLACK);
        paint.setShadowLayer(blur, 0, offset, 0x40040A1A);
        canvas.drawPath(plate, paint);
        paint.clearShadowLayer();
        canvas.restoreToCount(checkpoint);
    }

    private static void drawPlateInterior(Canvas canvas, RectF card, Path plate, Paint paint,
                                          int style, int[] palette, int[] brand) {
        boolean glass = isGlass(style);
        int top = brand == null ? palette[0] : brand[1];
        int bottom = brand == null ? palette[1] : brand[2];
        paint.setColor(Color.WHITE);
        if (glass) {
            int center = style == STYLE_LIQUID_GLASS ? 0x2682CCFF : 0x10FFFFFF;
            paint.setShader(diagonal(card, new int[]{top, center, bottom}, new float[]{0, .54f, 1}));
        } else {
            paint.setShader(new LinearGradient(card.left, card.top, card.left, card.bottom,
                    top, bottom, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(plate, paint);

        if (glass) {
            boolean ice = style == STYLE_LIQUID_GLASS;
            drawGlow(canvas, card, plate, paint, .13f, .10f, .68f, ice ? 0x42F6FCFF : 0x20FFFFFF);
            drawGlow(canvas, card, plate, paint, .88f, .92f, .58f, ice ? 0x347BDFFF : 0x14B4EAFF);
            int checkpoint = canvas.save();
            canvas.clipPath(plate);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(card.width() * .055f);
            paint.setShader(diagonal(card, new int[]{ice ? 0x42FFFFFF : 0x26FFFFFF, 0x00FFFFFF,
                    0x00BCECFF, ice ? 0x32BCECFF : 0x1ABCECFF}, new float[]{0, .28f, .72f, 1}));
            canvas.drawPath(plate, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restoreToCount(checkpoint);
        } else if (style == STYLE_DARK) {
            drawGlow(canvas, card, plate, paint, .38f, -.05f, .85f, 0x2ABED3F3);
        } else if (brand != null && brand[0] != 0) {
            drawGlow(canvas, card, plate, paint, .18f, .08f, .68f, 0x26FFFFFF);
        }
        paint.setShader(null);
    }

    private static LinearGradient diagonal(RectF card, int[] colors, float[] stops) {
        return new LinearGradient(card.left, card.top, card.right, card.bottom, colors, stops, Shader.TileMode.CLAMP);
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

    private static int rimColor(int rgb, int peakAlpha, float strength) {
        return withAlpha(rgb, Math.round(peakAlpha * strength));
    }

    private static void drawPlateRim(Canvas canvas, RectF card, Paint paint, IconBackdrop b,
                                     boolean brandColor, int strokeColor) {
        if (!b.isEnabled() || b.rim == 0) return;
        boolean glass = isGlass(b.style);
        float strength = b.rim / 100f;
        float width = Math.min(card.width() / 4, Math.max(.85f, card.width() * (glass ? .017f : .009f)));
        RectF edge = new RectF(card);
        edge.inset(width / 2f, width / 2f);
        Path rim = buildPlatePath(edge, b.corner, b.squircle);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        if (!glass) {
            int top = rimColor(b.style == STYLE_DARK ? 0xD7E8FF : Color.WHITE, 172, strength);
            int bottom = rimColor(b.style == STYLE_DARK ? 0x08101B : strokeColor,
                    brandColor ? 106 : 85, strength);
            paint.setShader(new LinearGradient(card.left, card.top, card.left, card.bottom,
                    new int[]{top, withAlpha(top, 0), bottom}, new float[]{0, .54f, 1}, Shader.TileMode.CLAMP));
            canvas.drawPath(rim, paint);
            return;
        }

        if (b.style == STYLE_LIQUID_GLASS) {
            float fineWidth = Math.min(1f, width * .65f);
            RectF dispersion = new RectF(card);
            dispersion.inset(fineWidth / 2f, fineWidth / 2f);
            paint.setStrokeWidth(fineWidth);
            paint.setShader(diagonal(card, new int[]{rimColor(0x91F2FF, 126, strength), 0x0091F2FF,
                    0x00FFC2EF, rimColor(0xFFC2EF, 113, strength)}, new float[]{0, .39f, .61f, 1}));
            canvas.drawPath(buildPlatePath(dispersion, b.corner, b.squircle), paint);
        }
        paint.setStrokeWidth(width);
        paint.setShader(diagonal(card, new int[]{rimColor(0xFFFFFF, 250, strength), rimColor(0xE8F8FF, 105, strength),
                rimColor(0xD7F0FF, 19, strength), rimColor(0xD2F2FF, 84, strength), rimColor(0xF8FDFF, 217, strength)},
                new float[]{0, .24f, .5f, .76f, 1}));
        canvas.drawPath(rim, paint);
        paint.setStrokeWidth(width * .62f);
        paint.setShader(new LinearGradient(card.right, card.top, card.left, card.bottom,
                new int[]{rimColor(0xE1F6FF, 91, strength), 0x00E1F6FF, rimColor(0xE1F6FF, 80, strength)},
                new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        canvas.drawPath(rim, paint);
    }
}
