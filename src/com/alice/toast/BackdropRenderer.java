package com.alice.toast;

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

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * Renders icon plates (geometry, glass fills, caustics, textures, rims, ambient shadows)
 * with cached normalized squircle vertices and recycled-safe texture tiles.
 */
final class BackdropRenderer {
    private static final int SQUIRCLE_STEPS = 72;
    private static final ConcurrentHashMap<Integer, float[]> UNIT_SQUIRCLE_CACHE = new ConcurrentHashMap<>();

    private static volatile Bitmap sFrostGrainTile;
    private static volatile BitmapShader sFrostGrainShader;
    private static volatile Bitmap sBrushedMetalTile;
    private static volatile Bitmap sMicroGridTile;
    private static volatile BitmapShader sMicroGridShader;
    private static volatile Bitmap sPbtGrainTile;
    private static volatile BitmapShader sPbtGrainShader;
    private static volatile Bitmap sPaperFiberTile;
    private static volatile BitmapShader sPaperFiberShader;
    private static volatile Bitmap sHalftoneTile;
    private static volatile BitmapShader sHalftoneShader;
    private static volatile Bitmap sScanlinesTile;
    private static volatile BitmapShader sScanlinesShader;
    private static volatile Bitmap sSunburstTile;

    private BackdropRenderer() {}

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
            float[] unit = UNIT_SQUIRCLE_CACHE.computeIfAbsent(cornerPct, BackdropRenderer::computeSquircleUnitVertices);
            float cx = rect.centerX(), cy = rect.centerY();
            float hw = rect.width() / 2f, hh = rect.height() / 2f;
            for (int i = 0; i < SQUIRCLE_STEPS; i++) {
                float px = cx + unit[i * 2] * hw;
                float py = cy + unit[i * 2 + 1] * hh;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            path.close();
        }
        return path;
    }

    private static float[] computeSquircleUnitVertices(int cornerPct) {
        // Match the web preview's exponent and its sharper blend below 20%.
        double t = Math.max(0, (cornerPct - 18) / 32.0);
        double exponent = 2 / (2.95 - t * .92);
        double sharpExponent = 2 / (2.95 + (20 - cornerPct) * .35);
        double blend = Math.min(1, cornerPct / 50.0 * 1.18) * .5;
        float[] unit = new float[SQUIRCLE_STEPS * 2];
        for (int i = 0; i < SQUIRCLE_STEPS; i++) {
            double angle = 2 * Math.PI * i / SQUIRCLE_STEPS;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            double x = Math.pow(Math.abs(cos), exponent);
            double y = Math.pow(Math.abs(sin), exponent);
            if (cornerPct < 20) {
                x = x * blend + Math.pow(Math.abs(cos), sharpExponent) * (1 - blend);
                y = y * blend + Math.pow(Math.abs(sin), sharpExponent) * (1 - blend);
            }
            unit[i * 2] = (float) Math.copySign(x, cos);
            unit[i * 2 + 1] = (float) Math.copySign(y, sin);
        }
        return unit;
    }

    static int resolveTintColor(IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        return resolveTintColor(b, null, analysis);
    }

    static int resolveTintColor(IconBackdrop b, IconTone t, IconForegroundPipeline.SourceAnalysis analysis) {
        if (b != null && b.tintOverride != 0) return b.tintOverride;
        if (t != null && t.brandHint != 0) return t.brandHint;
        return analysis.tintColor;
    }

    static double relativeLuminance(int color) {
        return .2126 * linearChannel(Color.red(color)) + .7152 * linearChannel(Color.green(color))
                + .0722 * linearChannel(Color.blue(color));
    }

    private static double linearChannel(int channel) {
        double s = channel / 255.0;
        return s <= .04045 ? s / 12.92 : Math.pow((s + .055) / 1.055, 2.4);
    }

    static int rgb(int r, int g, int b) {
        return Color.rgb(IconForegroundPipeline.limit(r, 0, 255),
                IconForegroundPipeline.limit(g, 0, 255),
                IconForegroundPipeline.limit(b, 0, 255));
    }

    private static int shiftRgb(int color, int delta) {
        return rgb(Color.red(color) + delta, Color.green(color) + delta, Color.blue(color) + delta);
    }

    static int scaledAlpha(int rgb, int peakAlpha, float strength) {
        return IconForegroundPipeline.withAlpha(rgb, IconForegroundPipeline.limit(Math.round(peakAlpha * strength), 0, 255));
    }

    private static int contrastingForeground(int top, int bottom) {
        int center = IconForegroundPipeline.mixRgb(top, bottom, .5f, 255);
        double background = relativeLuminance(center) + .05;
        double charcoal = relativeLuminance(IconForegroundPipeline.CHARCOAL) + .05;
        return 1.05 / background >= background / charcoal ? IconTone.FG_MONO_WHITE : IconTone.FG_MONO_CHARCOAL;
    }

    static void drawForegroundOnBackdrop(Canvas canvas, RectF bounds, Bitmap source, IconTone tone,
                                         IconBackdrop b, Paint fgPaint, BooleanSupplier cancelled) {
        if (source == null || source.isRecycled() || bounds.isEmpty()) return;
        if (cancelled != null && cancelled.getAsBoolean()) return;
        IconBackdrop plateCfg = b == null ? IconBackdrop.NONE : b;
        IconTone toneCfg = tone == null ? IconTone.DEFAULT : tone;
        boolean hasPlate = plateCfg.hasPlate();
        RectF card = hasPlate ? cardRect(bounds, plateCfg) : bounds;
        Path plate = hasPlate ? buildPlatePath(card, plateCfg.corner, plateCfg.squircle) : null;
        boolean glass = plateCfg.isGlass();
        boolean outline = plateCfg.isOutline();
        boolean stylized = plateCfg.isStylized();
        boolean imagePlate = plateCfg.isImagePlate();
        boolean imageClipToShape = imagePlate && StylizedPlateRenderer.shouldClipImagePlate(plateCfg);
        boolean brandColor = false;
        int fgStyle = toneCfg.resolvedFgStyle(plateCfg);
        int lightAngle = hasPlate ? plateCfg.lightAngle : toneCfg.fgLightAngle;

        // Single-pass source analysis shared across glass tint, brand plate, guards, and optical centering.
        boolean[] srcPixelsReady = new boolean[1];
        IconForegroundPipeline.SourceAnalysis analysis = IconForegroundPipeline.analyzeForPipeline(source, srcPixelsReady);
        if (cancelled != null && cancelled.getAsBoolean()) return;

        RectF fgRect = stylized ? StylizedPlateRenderer.foregroundRect(card, plateCfg)
                : imagePlate ? StylizedPlateRenderer.imagePlateForegroundRect(card, plateCfg) : card;
        Path fgClip = stylized ? StylizedPlateRenderer.foregroundClipPath(card, plateCfg) : plate;

        Paint platePaint = hasPlate ? new Paint(Paint.ANTI_ALIAS_FLAG) : null;
        if (imagePlate) {
            StylizedPlateRenderer.drawImagePlateBackground(canvas, bounds, card, plate, platePaint, plateCfg, analysis);
        } else if (stylized) {
            StylizedPlateRenderer.drawPlateBackground(canvas, bounds, card, plate, platePaint, plateCfg, toneCfg, analysis);
            if (plateCfg.plateTexture != IconBackdrop.TEXTURE_NONE && plateCfg.plateTextureStrength > 0) {
                Path texClip = plateCfg.style == IconBackdrop.STYLE_POP ? fgClip : plate;
                RectF texRect = plateCfg.style == IconBackdrop.STYLE_POP ? fgRect : card;
                drawPlateTexture(canvas, texRect, texClip, platePaint, plateCfg);
            }
        } else if (hasPlate && !outline) {
            drawPlateShadow(canvas, bounds, card, plate, platePaint, plateCfg.shadow / 100f);
            if (glass) {
                drawGlassFill(canvas, card, plate, platePaint, plateCfg, analysis);
                drawGlassCaustics(canvas, card, plate, platePaint, plateCfg, toneCfg, analysis);
                if (fgStyle == IconTone.FG_AUTO) fgStyle = IconTone.FG_FROSTED_WHITE;
            } else {
                int[] palette = solidColors(plateCfg, analysis);
                brandColor = palette[2] != 0;
                drawSolidFill(canvas, card, plate, platePaint, plateCfg, palette[0], palette[1]);
                if (fgStyle == IconTone.FG_AUTO && brandColor) {
                    fgStyle = plateCfg.brandMode == IconBackdrop.BRAND_MODE_MIX ? IconTone.FG_MONO_WHITE
                            : contrastingForeground(palette[0], palette[1]);
                }
            }
            drawInnerGlow(canvas, card, plate, platePaint, plateCfg, brandColor);
            if (plateCfg.plateTexture != IconBackdrop.TEXTURE_NONE && plateCfg.plateTextureStrength > 0) {
                drawPlateTexture(canvas, card, plate, platePaint, plateCfg);
            }
            if (glass && plateCfg.specularSweep > 0) {
                drawGlassSpecularSweep(canvas, card, plate, platePaint, plateCfg);
            }
        } else if (hasPlate && outline && plateCfg.fillOpacity > 0) {
            int backingAlpha = IconForegroundPipeline.limit(Math.round(190 * (plateCfg.fillOpacity / 100f)), 0, 255);
            int backingColor;
            if (plateCfg.glassTint == IconBackdrop.GLASS_TINT_BRAND) {
                backingColor = IconForegroundPipeline.mixRgb(resolveTintColor(plateCfg, toneCfg, analysis), 0xFF0A101D, 0.72f, backingAlpha);
            } else if (plateCfg.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
                backingColor = IconForegroundPipeline.mixRgb(plateCfg.customColor, 0xFF0A101D, 0.72f, backingAlpha);
            } else {
                backingColor = IconForegroundPipeline.withAlpha(0x0B1220, backingAlpha);
            }
            platePaint.setStyle(Paint.Style.FILL);
            platePaint.setShader(null);
            platePaint.setColor(backingColor);
            canvas.drawPath(plate, platePaint);
        }

        boolean lightTone = false, lightShadow = false;
        boolean frostLightPlate = plateCfg.isGlass() && plateCfg.glassTint == IconBackdrop.GLASS_TINT_FROST && plateCfg.fillOpacity >= 45;
        boolean customBrightPlate = plateCfg.style == IconBackdrop.STYLE_BRAND
                && plateCfg.brandMode == IconBackdrop.BRAND_MODE_CUSTOM
                && (plateCfg.dualColorPlate
                    ? 0.5 * (relativeLuminance(plateCfg.customColor) + relativeLuminance(plateCfg.secondaryColor))
                    : relativeLuminance(plateCfg.customColor)) > 0.56;
        boolean isLightPlate = (plateCfg.style == IconBackdrop.STYLE_BRAND && !brandColor)
                || customBrightPlate
                || frostLightPlate
                || plateCfg.isLightStylizedPlate()
                || (plateCfg.isLightImagePlate() && plateCfg.glassTint != IconBackdrop.GLASS_TINT_BRAND);
        if (((plateCfg.style == IconBackdrop.STYLE_BRAND && !brandColor) || frostLightPlate
                || plateCfg.isLightStylizedPlate() || plateCfg.isLightImagePlate())
                && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO)) {
            lightTone = analysis.lightTone;
            lightShadow = analysis.lightShadow;
        }
        boolean isDarkPlate = plateCfg.style == IconBackdrop.STYLE_DARK
                || plateCfg.isDarkStylizedPlate()
                || plateCfg.isDarkImagePlate();
        int darkClass = (isDarkPlate && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO))
                ? analysis.darkClass : IconForegroundPipeline.DARK_FG_NONE;

        int resolvedBrandTint = resolveTintColor(plateCfg, toneCfg, analysis);
        Bitmap foreground = IconForegroundPipeline.processForeground(
                source, analysis, fgStyle, isDarkPlate, lightTone, toneCfg, lightAngle,
                resolvedBrandTint, isLightPlate, cancelled, srcPixelsReady[0]);
        if (foreground == null) return;

        Bitmap drawn = foreground;
        int checkpoint = canvas.save();
        try {
            if (hasPlate && (!imagePlate || imageClipToShape)) canvas.clipPath(fgClip);
            else canvas.clipRect(bounds);
            float fit = Math.min(fgRect.width() / source.getWidth(), fgRect.height() / source.getHeight());
            float scale = fit * (hasPlate ? plateCfg.iconScaleFactor() : 1f) * toneCfg.scaleFactor();
            float hw = source.getWidth() * scale / 2f, hh = source.getHeight() * scale / 2f;
            float[] offset = hasPlate ? analysis.opticalOffset(fgRect, hw * 2f, hh * 2f) : new float[]{0f, 0f};
            RectF dest = new RectF(
                    fgRect.centerX() - hw + offset[0],
                    fgRect.centerY() - hh + offset[1],
                    fgRect.centerX() + hw + offset[0],
                    fgRect.centerY() + hh + offset[1]);
            if (dest.width() >= 16f && foreground.getWidth() > dest.width() * 2.1f && foreground.getHeight() > dest.height() * 2.1f) {
                drawn = Bitmap.createScaledBitmap(foreground, Math.max(1, foreground.getWidth() / 2),
                        Math.max(1, foreground.getHeight() / 2), true);
            }
            if (fgStyle == IconTone.FG_INK_OUTLINE && (plateCfg.style == IconBackdrop.STYLE_POP || toneCfg.resolvedFgShadow(plateCfg) > 0)
                    && dest.width() >= 16f) {
                float offX = fgRect.width() * 0.022f;
                float offY = fgRect.height() * 0.025f;
                Paint hardShPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                hardShPaint.setColorFilter(new android.graphics.PorterDuffColorFilter(0xFF111318, android.graphics.PorterDuff.Mode.SRC_IN));
                RectF shDest = new RectF(dest);
                shDest.offset(offX, offY);
                canvas.drawBitmap(drawn, null, shDest, hardShPaint);
            }
            boolean stylizedGlow = stylized && plateCfg.ambientGlow > 0
                    && ((plateCfg.style == IconBackdrop.STYLE_KEYCAP && (plateCfg.plateVariant == 0 || plateCfg.plateVariant == 3))
                    || plateCfg.style == IconBackdrop.STYLE_ACRYLIC
                    || plateCfg.style == IconBackdrop.STYLE_CRT
                    || plateCfg.style == IconBackdrop.STYLE_PRISM);
            if (toneCfg.fgGlow > 0 && dest.width() >= 16f) {
                float glowStrength = toneCfg.fgGlow / 100f;
                int glowColor;
                if (fgStyle == IconTone.FG_MONO_CUSTOM || fgStyle == IconTone.FG_OUTLINE_CUSTOM
                        || fgStyle == IconTone.FG_DUOTONE_REMAP || fgStyle == IconTone.FG_METAL_REMAP
                        || fgStyle == IconTone.FG_ACCENT_REMAP) {
                    glowColor = IconForegroundPipeline.boostGlowColor(toneCfg.fgCustomColor);
                } else if (fgStyle == IconTone.FG_LINE_NEON) {
                    if (toneCfg.colorHarmony == IconTone.HARMONY_WALLPAPER) {
                        int rawGlow = toneCfg.fgSecondaryColor != toneCfg.fgCustomColor
                                ? IconForegroundPipeline.mixArgb(toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, 0.5f)
                                : toneCfg.fgCustomColor;
                        glowColor = IconForegroundPipeline.boostGlowColor(rawGlow);
                    } else {
                        int hint = toneCfg.brandHint != 0 ? toneCfg.brandHint : resolvedBrandTint;
                        glowColor = IconForegroundPipeline.boostGlowColor(
                                IconForegroundPipeline.resolveLineNeonBaseColor(hint, toneCfg, false));
                    }
                } else if (fgStyle == IconTone.FG_STICKER_BORDER) {
                    glowColor = toneCfg.colorHarmony == IconTone.HARMONY_CYBER_COOL
                            ? 0xFF7DD3FC
                            : IconForegroundPipeline.boostGlowColor(toneCfg.fgCustomColor);
                } else if (fgStyle == IconTone.FG_DOT_MATRIX) {
                    glowColor = IconForegroundPipeline.boostGlowColor(
                            toneCfg.colorHarmony == IconTone.HARMONY_WALLPAPER
                                    ? toneCfg.fgCustomColor
                                    : resolvedBrandTint);
                } else if (fgStyle == IconTone.FG_DUOTONE || fgStyle == IconTone.FG_METAL_RELIEF) {
                    glowColor = IconForegroundPipeline.boostGlowColor(
                            IconForegroundPipeline.mixArgb(toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, 0.5f));
                } else if (fgStyle == IconTone.FG_MONO_WHITE || fgStyle == IconTone.FG_FROSTED_WHITE
                        || fgStyle == IconTone.FG_OUTLINE_WHITE) {
                    glowColor = 0xFFDCEBFF;
                } else if (fgStyle == IconTone.FG_MONO_CHARCOAL) {
                    glowColor = 0xFF64748B;
                } else {
                    glowColor = IconForegroundPipeline.boostGlowColor(resolvedBrandTint);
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
            } else if ((plateCfg.style == IconBackdrop.STYLE_DARK || stylizedGlow || (imagePlate && plateCfg.ambientGlow > 0))
                    && plateCfg.ambientGlow > 0 && dest.width() >= 16f) {
                float glowStrength = plateCfg.ambientGlow / 100f;
                int glowColor = IconForegroundPipeline.boostGlowColor(resolvedBrandTint);
                float ratio = 64f / Math.max(1, Math.max(drawn.getWidth(), drawn.getHeight()));
                int sw = Math.max(1, Math.round(drawn.getWidth() * ratio));
                int sh = Math.max(1, Math.round(drawn.getHeight() * ratio));
                Bitmap small = Bitmap.createScaledBitmap(drawn, sw, sh, true);
                try {
                    drawAmbientGlowLayer(canvas, small, dest, 9.5f, glowColor, Math.round(115 * glowStrength));
                    drawAmbientGlowLayer(canvas, small, dest, 4.5f, glowColor, Math.round(58 * glowStrength));
                    drawAmbientGlowLayer(canvas, small, dest, Math.max(1.0f, sw * 0.018f),
                            0x0E1118, Math.round(130 * glowStrength));
                } finally {
                    if (small != drawn) small.recycle();
                }
            }
            if (darkClass == IconForegroundPipeline.DARK_FG_MIXED_MASCOT && dest.width() >= 16f) {
                float ratio = 64f / Math.max(1, Math.max(drawn.getWidth(), drawn.getHeight()));
                int sw = Math.max(1, Math.round(drawn.getWidth() * ratio));
                int sh = Math.max(1, Math.round(drawn.getHeight() * ratio));
                Bitmap small = Bitmap.createScaledBitmap(drawn, sw, sh, true);
                try {
                    drawAmbientGlowLayer(canvas, small, dest, Math.max(1.5f, sw * 0.042f), 0xDCE8FF, 0x66);
                } finally {
                    if (small != drawn) small.recycle();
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
                float[] lv = IconForegroundPipeline.lightVector(lightAngle);
                float refSide = Math.min(card.width(), card.height());
                float dist = refSide * (.006f + .020f * sh);
                boolean crispWhite = fgStyle == IconTone.FG_FROSTED_WHITE || fgStyle == IconTone.FG_MONO_WHITE;
                float blurRadius = refSide * (crispWhite ? (.008f + .020f * sh) : (.010f + .030f * sh));
                paint.setShadowLayer(blurRadius, -lv[0] * dist, -lv[1] * dist,
                        IconForegroundPipeline.withAlpha(glass ? 0x04122B : 0x0B1727,
                                IconForegroundPipeline.limit(Math.round((glass ? 168 : 110) * sh), 0, 255)));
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
            if (imagePlate) {
                StylizedPlateRenderer.drawImagePlateForegroundOverlay(canvas, bounds, card, plate, platePaint, plateCfg);
            } else if (stylized) {
                StylizedPlateRenderer.drawPlateForegroundOverlay(canvas, card, platePaint, plateCfg, analysis);
            } else {
                drawPlateRim(canvas, card, platePaint, plateCfg, brandColor, analysis);
                if (glass && plateCfg.chromatic > 0) drawDispersion(canvas, card, platePaint, plateCfg);
            }
            if (plateCfg.plateOverlay != IconBackdrop.OVERLAY_NONE && plateCfg.plateOverlayStrength > 0) {
                StylizedPlateRenderer.drawTopOverlayEffect(canvas, bounds, card, plate, platePaint, plateCfg);
            }
        }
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
            glowPaint.setColor(IconForegroundPipeline.withAlpha(color, IconForegroundPipeline.limit(peakAlpha, 0, 255)));
            canvas.drawBitmap(alphaMask, null, glowDest, glowPaint);
        } finally {
            alphaMask.recycle();
        }
    }

    static void drawPlateShadow(Canvas canvas, RectF bounds, RectF card, Path plate, Paint paint,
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
                                      IconForegroundPipeline.SourceAnalysis analysis) {
        if (b.fillOpacity == 0) return;
        float strength = b.fillOpacity / 100f;
        int top, center, bottom;
        int[] auroraColors = null;
        boolean warmBrandGlass = false;
        switch (b.glassTint) {
            case IconBackdrop.GLASS_TINT_ICE:
                top = scaledAlpha(0xC4EAFF, 215, strength);
                center = scaledAlpha(0x4E98DE, 168, strength);
                bottom = scaledAlpha(0x7EC5FA, 205, strength);
                break;
            case IconBackdrop.GLASS_TINT_SMOKE:
                top = scaledAlpha(0x273044, 198, strength);
                center = scaledAlpha(0x131B2C, 230, strength);
                bottom = scaledAlpha(0x0A101C, 255, strength);
                break;
            case IconBackdrop.GLASS_TINT_BRAND: {
                int tint = resolveTintColor(b, analysis);
                float[] hsv = new float[3];
                Color.colorToHSV(tint, hsv);
                if (hsv[0] >= 8f && hsv[0] <= 76f && hsv[1] >= 0.30f) {
                    warmBrandGlass = true;
                    float warmStrength = Math.min(1f, strength * 1.48f);
                    hsv[1] = Math.min(1f, Math.max(0.80f, hsv[1] * 1.10f));
                    hsv[2] = Math.max(0.98f, hsv[2]);
                    int lifted = Color.HSVToColor(hsv);
                    float[] botHsv = new float[]{Math.max(16f, hsv[0] - 8f), Math.min(1f, hsv[1] * 1.04f), Math.max(0.90f, hsv[2] * 0.94f)};
                    int warmBot = Color.HSVToColor(botHsv);
                    top = IconForegroundPipeline.mixRgb(lifted, 0xFFFFF8E0, .34f, IconForegroundPipeline.limit(Math.round(252 * warmStrength), 0, 255));
                    center = scaledAlpha(lifted, 232, warmStrength);
                    bottom = IconForegroundPipeline.mixRgb(warmBot, 0xFFFFC233, .22f, IconForegroundPipeline.limit(Math.round(240 * warmStrength), 0, 255));
                } else {
                    top = IconForegroundPipeline.mixRgb(tint, Color.WHITE, .24f, IconForegroundPipeline.limit(Math.round(244 * strength), 0, 255));
                    center = scaledAlpha(tint, 188, strength);
                    bottom = IconForegroundPipeline.mixRgb(tint, Color.BLACK, .08f, IconForegroundPipeline.limit(Math.round(202 * strength), 0, 255));
                }
                break;
            }
            case IconBackdrop.GLASS_TINT_CUSTOM: {
                int custom = b.customColor;
                if (b.dualColorPlate) {
                    int sec = b.secondaryColor;
                    top = IconForegroundPipeline.withAlpha(custom, IconForegroundPipeline.limit(Math.round(224 * strength), 0, 255));
                    center = IconForegroundPipeline.mixRgb(custom, sec, 0.5f, IconForegroundPipeline.limit(Math.round(188 * strength), 0, 255));
                    bottom = IconForegroundPipeline.withAlpha(sec, IconForegroundPipeline.limit(Math.round(218 * strength), 0, 255));
                } else {
                    top = IconForegroundPipeline.mixRgb(custom, Color.WHITE, .26f, IconForegroundPipeline.limit(Math.round(238 * strength), 0, 255));
                    center = scaledAlpha(custom, 188, strength);
                    bottom = IconForegroundPipeline.mixRgb(custom, Color.BLACK, .18f, IconForegroundPipeline.limit(Math.round(212 * strength), 0, 255));
                }
                break;
            }
            case IconBackdrop.GLASS_TINT_AURORA:
                auroraColors = new int[]{
                        scaledAlpha(0x9EEBFF, 224, strength),
                        scaledAlpha(0xB79CFF, 186, strength),
                        scaledAlpha(0xF4A8E8, 176, strength),
                        scaledAlpha(0x7DD8FF, 214, strength),
                };
                top = auroraColors[0]; center = auroraColors[1]; bottom = auroraColors[3];
                break;
            case IconBackdrop.GLASS_TINT_ROSE_GOLD:
                auroraColors = new int[]{
                        scaledAlpha(0xFFF1D6, 224, strength),
                        scaledAlpha(0xF6C89F, 192, strength),
                        scaledAlpha(0xE8A87C, 182, strength),
                        scaledAlpha(0xFCE6C2, 214, strength),
                };
                top = auroraColors[0]; center = auroraColors[1]; bottom = auroraColors[3];
                break;
            case IconBackdrop.GLASS_TINT_FROST:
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
                    auroraColors[i] = IconForegroundPipeline.mixArgb(auroraColors[i], center, flat * .75f);
                }
            } else if (gradDiff > 0f) {
                auroraColors[0] = IconForegroundPipeline.mixArgb(auroraColors[0], IconForegroundPipeline.withAlpha(Color.WHITE, Color.alpha(auroraColors[0])), gradDiff * .24f);
                auroraColors[3] = IconForegroundPipeline.mixArgb(auroraColors[3], IconForegroundPipeline.withAlpha(0x0B1530, Color.alpha(auroraColors[3])), gradDiff * .22f);
            }
        } else if (gradDiff < 0f) {
            float flat = -gradDiff;
            top = IconForegroundPipeline.mixArgb(top, center, flat);
            bottom = IconForegroundPipeline.mixArgb(bottom, center, flat);
        } else if (gradDiff > 0f) {
            top = IconForegroundPipeline.mixArgb(top, IconForegroundPipeline.withAlpha(Color.WHITE, Color.alpha(top)), gradDiff * .24f);
            int shadowMix = warmBrandGlass ? 0xFF8A4B00 : 0x081527;
            bottom = IconForegroundPipeline.mixArgb(bottom, IconForegroundPipeline.withAlpha(shadowMix, Color.alpha(bottom)), gradDiff * (warmBrandGlass ? .18f : .28f));
        }
        if (b.glassTint == IconBackdrop.GLASS_TINT_ICE) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1F42, 68, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == IconBackdrop.GLASS_TINT_AURORA) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x0B1530, 44, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == IconBackdrop.GLASS_TINT_ROSE_GOLD) {
            paint.setShader(null);
            paint.setColor(scaledAlpha(0x1C1108, 36, strength));
            canvas.drawPath(plate, paint);
        } else if (b.glassTint == IconBackdrop.GLASS_TINT_CUSTOM && relativeLuminance(b.customColor) < 0.25) {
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

    private static int[] solidColors(IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        float gradient = b.plateGradient / 100f;
        if (b.style == IconBackdrop.STYLE_DARK) {
            int base = Math.round(8 + b.plateLightness * .65f);
            int delta = Math.round(6 + gradient * 28);
            int top = base + delta;
            int bottom = Math.round(base - delta * .45f);
            return new int[]{rgb(top, top + 2, top + 6), rgb(bottom, bottom, bottom + 3), 0};
        }
        if (b.brandMode == IconBackdrop.BRAND_MODE_WHITE) {
            int base = Math.round(202 + b.plateLightness * .53f);
            int top = base + 4;
            int bottom = base - Math.round(4 + gradient * 24);
            return new int[]{rgb(top, top, top + 3), rgb(bottom, bottom + 2, bottom + 6), 0};
        }
        if (b.brandMode == IconBackdrop.BRAND_MODE_TINT) {
            int tint = resolveTintColor(b, analysis);
            return new int[]{IconForegroundPipeline.mixRgb(Color.WHITE, tint, .17f - .12f * gradient, 255),
                    IconForegroundPipeline.mixRgb(Color.WHITE, tint, .17f + .14f * gradient, 255), 0};
        }
        if (b.brandMode == IconBackdrop.BRAND_MODE_CUSTOM) {
            if (b.dualColorPlate) {
                return new int[]{IconForegroundPipeline.withAlpha(b.customColor, 255),
                        IconForegroundPipeline.withAlpha(b.secondaryColor, 255), 1};
            }
            int lift = Math.round(12 + gradient * 36);
            return new int[]{shiftRgb(b.customColor, lift), shiftRgb(b.customColor, -Math.round(.85f * lift)), 1};
        }
        if (b.brandMode == IconBackdrop.BRAND_MODE_ALL) {
            float[] hsv = new float[3];
            Color.colorToHSV(resolveTintColor(b, analysis), hsv);
            hsv[1] = Math.max(.51f, Math.min(1f, hsv[1] * 1.12f));
            hsv[2] = Math.max(.62f, Math.min(.88f, hsv[2]));
            int base = Color.HSVToColor(hsv);
            return new int[]{IconForegroundPipeline.mixRgb(base, Color.WHITE, .16f * gradient, 255),
                    IconForegroundPipeline.mixRgb(base, 0xFF081527, .46f * gradient, 255), 1};
        }
        int[] brand = analysis.brandPlate;
        int mid = IconForegroundPipeline.mixRgb(brand[1], brand[2], .5f, 255);
        return new int[]{IconForegroundPipeline.mixRgb(mid, brand[1], gradient, 255),
                IconForegroundPipeline.mixRgb(mid, brand[2], gradient, 255), brand[0]};
    }

    private static void drawSolidFill(Canvas canvas, RectF card, Path plate, Paint paint,
                                      IconBackdrop b, int top, int bottom) {
        paint.setColor(Color.WHITE);
        paint.setShader(directional(card, b.lightAngle, new int[]{top, bottom}, new float[]{0, 1}));
        canvas.drawPath(plate, paint);
        float gradient = b.plateGradient / 100f;
        float[] lv = IconForegroundPipeline.lightVector(b.lightAngle);
        if (b.style == IconBackdrop.STYLE_DARK) {
            drawGlow(canvas, card, plate, paint, .5f + lv[0] * .36f, .5f + lv[1] * .36f, .72f,
                    IconForegroundPipeline.withAlpha(Color.WHITE, 10 + Math.round(23 * gradient)));
        } else if (b.style == IconBackdrop.STYLE_BRAND) {
            drawGlow(canvas, card, plate, paint, .5f + lv[0] * .36f, .5f + lv[1] * .36f, .78f,
                    IconForegroundPipeline.withAlpha(Color.WHITE, 26 + Math.round(46 * gradient)));
        }
        paint.setShader(null);
    }

    private static void drawInnerGlow(Canvas canvas, RectF card, Path plate, Paint paint,
                                      IconBackdrop b, boolean brandColor) {
        if (b.innerGlow == 0) return;
        float strength = b.innerGlow / 100f;
        boolean light = !b.isGlass() && b.style != IconBackdrop.STYLE_DARK && !brandColor;
        int bottom = light ? 0x121C30 : 0xBCECFF;
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(card.width() * .055f);
        paint.setShader(directional(card, b.lightAngle, new int[]{scaledAlpha(Color.WHITE, 117, strength), 0x00FFFFFF,
                IconForegroundPipeline.withAlpha(bottom, 0), scaledAlpha(bottom, light ? 31 : 87, strength)},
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
        boolean aurora = b.glassTint == IconBackdrop.GLASS_TINT_AURORA;
        float boost = aurora ? 1.2f : 1f;
        float rimScale = .6f + .4f * (b.rimWidth / 100f);
        float offset = Math.min(1.6f * boost, card.width() / 6f) * rimScale;
        float[] lv = IconForegroundPipeline.lightVector(b.lightAngle);
        float ox = lv[0] * offset * 1.414f;
        float oy = lv[1] * offset * 1.414f;
        RectF edge = new RectF(card);
        edge.inset(1.5f * offset, 1.5f * offset);
        Path fringe = buildPlatePath(edge, b.corner, b.squircle);
        paint.setStyle(Paint.Style.STROKE);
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

    static LinearGradient directional(RectF card, int angleDeg, int[] colors, float[] stops) {
        float[] lv = IconForegroundPipeline.lightVector(angleDeg);
        float scale = 1f / Math.max(.001f, Math.max(Math.abs(lv[0]), Math.abs(lv[1])));
        float hx = lv[0] * scale * card.width() / 2f;
        float hy = lv[1] * scale * card.height() / 2f;
        return new LinearGradient(card.centerX() + hx, card.centerY() + hy,
                card.centerX() - hx, card.centerY() - hy, colors, stops, Shader.TileMode.CLAMP);
    }

    static void drawGlow(Canvas canvas, RectF card, Path plate, Paint paint,
                         float x, float y, float radius, int color) {
        paint.setShader(new RadialGradient(card.left + card.width() * x, card.top + card.height() * y,
                card.width() * radius, color, IconForegroundPipeline.withAlpha(color, 0), Shader.TileMode.CLAMP));
        canvas.drawPath(plate, paint);
    }

    private static void drawGlassCaustics(Canvas canvas, RectF card, Path plate, Paint paint,
                                          IconBackdrop b, IconTone t, IconForegroundPipeline.SourceAnalysis analysis) {
        if (!b.isGlass() || b.caustics <= 0) return;
        float strength = b.caustics / 100f;
        int rawTint = t.fgStyle == IconTone.FG_MONO_CUSTOM ? t.fgCustomColor : resolveTintColor(b, analysis);
        int causticColor = IconForegroundPipeline.boostGlowColor(rawTint);
        float[] lv = IconForegroundPipeline.lightVector(b.lightAngle);
        float cx = card.centerX() - lv[0] * card.width() * 0.24f;
        float cy = card.centerY() - lv[1] * card.height() * 0.28f;
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new RadialGradient(cx, cy, card.width() * 0.62f,
                    scaledAlpha(causticColor, 128, strength), IconForegroundPipeline.withAlpha(causticColor, 0),
                    Shader.TileMode.CLAMP));
            canvas.drawPath(plate, paint);
            float coreX = card.centerX() - lv[0] * card.width() * 0.32f;
            float coreY = card.centerY() - lv[1] * card.height() * 0.35f;
            int brightCore = IconForegroundPipeline.mixRgb(causticColor, Color.WHITE, 0.38f,
                    IconForegroundPipeline.limit(Math.round(98 * strength), 0, 255));
            paint.setShader(new RadialGradient(coreX, coreY, card.width() * 0.32f,
                    brightCore, IconForegroundPipeline.withAlpha(brightCore, 0), Shader.TileMode.CLAMP));
            canvas.drawPath(plate, paint);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(checkpoint);
        }
    }

    private static void drawGlassSpecularSweep(Canvas canvas, RectF card, Path plate, Paint paint, IconBackdrop b) {
        if (!b.isGlass() || b.specularSweep <= 0) return;
        float strength = b.specularSweep / 100f;
        int checkpoint = canvas.save();
        try {
            canvas.clipPath(plate);
            canvas.rotate(b.lightAngle, card.centerX(), card.centerY());
            float w = card.width(), h = card.height();
            RectF oval = new RectF(card.centerX() - w * 0.78f, card.top - h * 0.42f,
                    card.centerX() + w * 0.78f, card.top + h * 0.46f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(
                    card.centerX(), card.top, card.centerX(), card.top + h * 0.44f,
                    new int[]{scaledAlpha(Color.WHITE, 126, strength), scaledAlpha(0xE8F7FF, 44, strength), 0x00FFFFFF},
                    new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawOval(oval, paint);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(checkpoint);
        }
    }

    private static void drawPlateRim(Canvas canvas, RectF card, Paint paint, IconBackdrop b,
                                     boolean brandColor, IconForegroundPipeline.SourceAnalysis analysis) {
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
            boolean dualOutline = b.glassTint == IconBackdrop.GLASS_TINT_CUSTOM && b.dualColorPlate;
            int baseColor;
            if (b.glassTint == IconBackdrop.GLASS_TINT_BRAND) {
                baseColor = IconForegroundPipeline.boostGlowColor(resolveTintColor(b, analysis));
            } else if (b.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
                baseColor = b.customColor;
            } else {
                baseColor = 0xE8F4FF;
            }
            int secColor = dualOutline ? b.secondaryColor : baseColor;
            if (b.ambientGlow > 0) {
                float glowRadius = Math.max(2f, card.width() * 0.036f);
                int gAlpha = IconForegroundPipeline.limit(Math.round(165 * (b.ambientGlow / 100f) * strength), 0, 255);
                paint.setMaskFilter(new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL));
                if (dualOutline) {
                    paint.setShader(directional(card, b.lightAngle,
                            new int[]{IconForegroundPipeline.withAlpha(baseColor, gAlpha),
                                    IconForegroundPipeline.withAlpha(secColor, gAlpha)},
                            new float[]{0f, 1f}));
                } else {
                    paint.setShader(null);
                    paint.setColor(IconForegroundPipeline.withAlpha(baseColor, gAlpha));
                }
                canvas.drawPath(rim, paint);
                paint.setMaskFilter(null);
            }
            if (dualOutline) {
                int lit = IconForegroundPipeline.mixRgb(baseColor, Color.WHITE, 0.36f, IconForegroundPipeline.limit(Math.round(244 * strength), 0, 255));
                int mid = IconForegroundPipeline.mixRgb(baseColor, secColor, 0.5f, IconForegroundPipeline.limit(Math.round(170 * strength), 0, 255));
                int tail = IconForegroundPipeline.mixRgb(secColor, Color.WHITE, 0.28f, IconForegroundPipeline.limit(Math.round(230 * strength), 0, 255));
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{lit, mid, tail}, new float[]{0f, 0.5f, 1f}));
            } else {
                int lit = IconForegroundPipeline.mixRgb(baseColor, Color.WHITE, 0.42f, IconForegroundPipeline.limit(Math.round(244 * strength), 0, 255));
                int mid = IconForegroundPipeline.withAlpha(baseColor, IconForegroundPipeline.limit(Math.round(138 * strength), 0, 255));
                int tail = IconForegroundPipeline.mixRgb(baseColor, Color.WHITE, 0.22f, IconForegroundPipeline.limit(Math.round(204 * strength), 0, 255));
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{lit, mid, scaledAlpha(baseColor, 76, strength), mid, tail},
                        new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}));
            }
            canvas.drawPath(rim, paint);
            paint.setShader(null);
            return;
        }
        if (!glass) {
            if (b.style == IconBackdrop.STYLE_DARK && b.ambientGlow > 0) {
                paint.setShader(directional(card, b.lightAngle,
                        new int[]{scaledAlpha(0xEEF5FF, 228, strength),
                                scaledAlpha(0xA8B8D2, 92, strength),
                                scaledAlpha(0xBECFE8, 52, strength)},
                        new float[]{0, .45f, 1}));
                canvas.drawPath(rim, paint);
                return;
            }
            int top = scaledAlpha(b.style == IconBackdrop.STYLE_DARK ? 0xD7E8FF : Color.WHITE, 172, strength);
            int bottom = scaledAlpha(b.style == IconBackdrop.STYLE_DARK ? 0x08101B : 0x182233,
                    brandColor ? 106 : 85, strength);
            paint.setShader(directional(card, b.lightAngle,
                    new int[]{top, IconForegroundPipeline.withAlpha(top, 0), bottom}, new float[]{0, .54f, 1}));
            canvas.drawPath(rim, paint);
            return;
        }
        paint.setStrokeWidth(width);
        paint.setShader(directional(card, b.lightAngle,
                new int[]{scaledAlpha(0xFFFFFF, 250, strength), scaledAlpha(0xE8F8FF, 105, strength),
                        scaledAlpha(0xD7F0FF, 19, strength), scaledAlpha(0xD2F2FF, 84, strength), scaledAlpha(0xF8FDFF, 217, strength)},
                new float[]{0, .24f, .5f, .76f, 1}));
        canvas.drawPath(rim, paint);
        paint.setStrokeWidth(width * .62f);
        paint.setShader(directional(card, (b.lightAngle + 90) % 360,
                new int[]{scaledAlpha(0xE1F6FF, 91, strength), 0x00E1F6FF, scaledAlpha(0xE1F6FF, 80, strength)},
                new float[]{0, .5f, 1}));
        canvas.drawPath(rim, paint);
    }

    static void drawPlateTexture(Canvas canvas, RectF card, Path plate, Paint paint, IconBackdrop b) {
        Bitmap tile = getTextureTile(b.plateTexture);
        if (tile == null || tile.isRecycled()) return;
        float strength = b.plateTextureStrength / 100f;
        if (strength <= 0f) return;
        int peak = b.plateTexture == IconBackdrop.TEXTURE_BRUSHED_METAL ? 76
                : b.plateTexture == IconBackdrop.TEXTURE_MICRO_GRID ? 66
                : b.plateTexture == IconBackdrop.TEXTURE_HALFTONE ? 68
                : b.plateTexture == IconBackdrop.TEXTURE_SCANLINES ? 58
                : b.plateTexture == IconBackdrop.TEXTURE_PBT_GRAIN ? 48
                : b.plateTexture == IconBackdrop.TEXTURE_PAPER_FIBER ? 52
                : b.plateTexture == IconBackdrop.TEXTURE_SUNBURST ? 64 : 54;
        int alpha = IconForegroundPipeline.limit(Math.round(peak * strength), 0, 140);
        BitmapShader shader;
        if (b.plateTexture == IconBackdrop.TEXTURE_BRUSHED_METAL) {
            shader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            Matrix m = new Matrix();
            m.setRotate((b.lightAngle + 90) % 360, card.centerX(), card.centerY());
            shader.setLocalMatrix(m);
        } else if (b.plateTexture == IconBackdrop.TEXTURE_SUNBURST) {
            shader = new BitmapShader(tile, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float sx = card.width() / Math.max(1f, tile.getWidth());
            float sy = card.height() / Math.max(1f, tile.getHeight());
            m.setScale(sx, sy);
            m.postTranslate(card.left, card.top);
            shader.setLocalMatrix(m);
        } else {
            shader = getStaticTextureShader(b.plateTexture, tile);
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

    private static BitmapShader getStaticTextureShader(int texture, Bitmap tile) {
        if (texture == IconBackdrop.TEXTURE_FROST_GRAIN) {
            BitmapShader cached = sFrostGrainShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sFrostGrainShader == null) {
                    sFrostGrainShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sFrostGrainShader;
            }
        }
        if (texture == IconBackdrop.TEXTURE_MICRO_GRID) {
            BitmapShader cached = sMicroGridShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sMicroGridShader == null) {
                    sMicroGridShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sMicroGridShader;
            }
        }
        if (texture == IconBackdrop.TEXTURE_PBT_GRAIN) {
            BitmapShader cached = sPbtGrainShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sPbtGrainShader == null) {
                    sPbtGrainShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sPbtGrainShader;
            }
        }
        if (texture == IconBackdrop.TEXTURE_PAPER_FIBER) {
            BitmapShader cached = sPaperFiberShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sPaperFiberShader == null) {
                    sPaperFiberShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sPaperFiberShader;
            }
        }
        if (texture == IconBackdrop.TEXTURE_HALFTONE) {
            BitmapShader cached = sHalftoneShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sHalftoneShader == null) {
                    sHalftoneShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sHalftoneShader;
            }
        }
        if (texture == IconBackdrop.TEXTURE_SCANLINES) {
            BitmapShader cached = sScanlinesShader;
            if (cached != null) return cached;
            synchronized (BackdropRenderer.class) {
                if (sScanlinesShader == null) {
                    sScanlinesShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sScanlinesShader;
            }
        }
        return new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    private static Bitmap getTextureTile(int texture) {
        if (texture == IconBackdrop.TEXTURE_FROST_GRAIN) {
            Bitmap b = sFrostGrainTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sFrostGrainTile == null || sFrostGrainTile.isRecycled()) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(20261225L);
                    for (int i = 0; i < px.length; i++) {
                        int v = rnd.nextBoolean() ? 255 : 0;
                        int a = 40 + rnd.nextInt(110);
                        px[i] = Color.argb(a, v, v, v);
                    }
                    sFrostGrainTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sFrostGrainShader = new BitmapShader(sFrostGrainTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sFrostGrainTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_BRUSHED_METAL) {
            Bitmap b = sBrushedMetalTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sBrushedMetalTile == null || sBrushedMetalTile.isRecycled()) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(20260401L);
                    for (int y = 0; y < sz; y++) {
                        int rowBright = rnd.nextBoolean() ? 245 : 18;
                        int rowAlpha = 26 + rnd.nextInt(96);
                        for (int x = 0; x < sz; x++) {
                            int jitter = rnd.nextInt(32) - 16;
                            int a = IconForegroundPipeline.limit(rowAlpha + jitter, 0, 145);
                            px[y * sz + x] = Color.argb(a, rowBright, rowBright, rowBright);
                        }
                    }
                    sBrushedMetalTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                }
                return sBrushedMetalTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_MICRO_GRID) {
            Bitmap b = sMicroGridTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sMicroGridTile == null || sMicroGridTile.isRecycled()) {
                    int sz = 32;
                    int[] px = new int[sz * sz];
                    for (int y = 0; y < sz; y++) {
                        for (int x = 0; x < sz; x++) {
                            int cell = ((x / 4) + (y / 4)) & 1;
                            int u = x & 3, v = y & 3;
                            if (cell == 0) {
                                px[y * sz + x] = (v == 0) ? 0x60FFFFFF : (v == 3 ? 0x58000000 : 0x18FFFFFF);
                            } else {
                                px[y * sz + x] = (u == 0) ? 0x60FFFFFF : (u == 3 ? 0x58000000 : 0x18FFFFFF);
                            }
                        }
                    }
                    sMicroGridTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sMicroGridShader = new BitmapShader(sMicroGridTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sMicroGridTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_PBT_GRAIN) {
            Bitmap b = sPbtGrainTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sPbtGrainTile == null || sPbtGrainTile.isRecycled()) {
                    int sz = 64;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(20261226L);
                    for (int i = 0; i < px.length; i++) {
                        int v = rnd.nextBoolean() ? 245 : 22;
                        int a = 18 + rnd.nextInt(54);
                        px[i] = Color.argb(a, v, v, v);
                    }
                    sPbtGrainTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sPbtGrainShader = new BitmapShader(sPbtGrainTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sPbtGrainTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_PAPER_FIBER) {
            Bitmap b = sPaperFiberTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sPaperFiberTile == null || sPaperFiberTile.isRecycled()) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    Random rnd = new Random(19880512L);
                    for (int i = 0; i < px.length; i++) {
                        int v = rnd.nextBoolean() ? 255 : 158;
                        int a = 12 + rnd.nextInt(32);
                        px[i] = Color.argb(a, v, v - 2, v - 6);
                    }
                    for (int f = 0; f < 90; f++) {
                        int x0 = rnd.nextInt(sz), y0 = rnd.nextInt(sz);
                        int len = 4 + rnd.nextInt(8);
                        boolean horiz = rnd.nextBoolean();
                        int col = rnd.nextBoolean() ? 0x26FFFFFF : 0x228A7E6B;
                        for (int k = 0; k < len; k++) {
                            int x = (x0 + (horiz ? k : 0)) & (sz - 1);
                            int y = (y0 + (horiz ? 0 : k)) & (sz - 1);
                            px[y * sz + x] = col;
                        }
                    }
                    sPaperFiberTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sPaperFiberShader = new BitmapShader(sPaperFiberTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sPaperFiberTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_HALFTONE) {
            Bitmap b = sHalftoneTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sHalftoneTile == null || sHalftoneTile.isRecycled()) {
                    int sz = 32;
                    int[] px = new int[sz * sz];
                    // Staggered 45° Ben-Day dot pattern
                    float rDot = 2.6f;
                    for (int y = 0; y < sz; y++) {
                        for (int x = 0; x < sz; x++) {
                            float dx0 = ((x % 16) - 8f);
                            float dy0 = ((y % 16) - 8f);
                            float dx1 = (((x + 8) % 16) - 8f);
                            float dy1 = (((y + 8) % 16) - 8f);
                            float d = Math.min((float) Math.sqrt(dx0 * dx0 + dy0 * dy0),
                                    (float) Math.sqrt(dx1 * dx1 + dy1 * dy1));
                            float cov = Math.max(0f, Math.min(1f, 1f - (d - rDot) / 1.1f));
                            px[y * sz + x] = Color.argb(Math.round(cov * 66f), 17, 19, 24);
                        }
                    }
                    sHalftoneTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sHalftoneShader = new BitmapShader(sHalftoneTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sHalftoneTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_SCANLINES) {
            Bitmap b = sScanlinesTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sScanlinesTile == null || sScanlinesTile.isRecycled()) {
                    int sz = 16;
                    int[] px = new int[sz * sz];
                    for (int y = 0; y < sz; y++) {
                        int a = (y % 4 == 0) ? 72 : (y % 4 == 1 ? 34 : 0);
                        int col = Color.argb(a, 0, 0, 0);
                        for (int x = 0; x < sz; x++) {
                            px[y * sz + x] = col;
                        }
                    }
                    sScanlinesTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                    sScanlinesShader = new BitmapShader(sScanlinesTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                }
                return sScanlinesTile;
            }
        }
        if (texture == IconBackdrop.TEXTURE_SUNBURST) {
            Bitmap b = sSunburstTile;
            if (b != null && !b.isRecycled()) return b;
            synchronized (BackdropRenderer.class) {
                if (sSunburstTile == null || sSunburstTile.isRecycled()) {
                    int sz = 128;
                    int[] px = new int[sz * sz];
                    float c = sz * 0.5f;
                    for (int y = 0; y < sz; y++) {
                        for (int x = 0; x < sz; x++) {
                            float dx = (x + 0.5f - c) / c;
                            float dy = (y + 0.5f - c) / c;
                            float dist = (float) Math.sqrt(dx * dx + dy * dy);
                            float fade = Math.max(0f, 1f - dist);
                            float ring = (float) Math.sin(dist * 72f);
                            int v = ring >= 0f ? 255 : 0;
                            int a = Math.round(Math.abs(ring) * fade * 34f);
                            px[y * sz + x] = Color.argb(a, v, v, v);
                        }
                    }
                    sSunburstTile = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888);
                }
                return sSunburstTile;
            }
        }
        return null;
    }
}
