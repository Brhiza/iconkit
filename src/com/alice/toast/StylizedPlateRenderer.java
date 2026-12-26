package com.alice.toast;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Renders the 11 Glass Studio 2.0 stylized procedural plate architectures
 * using fast Android Canvas primitives and cached normalized geometry.
 */
final class StylizedPlateRenderer {
    private static final int[] POP_SWATCHES = {
        0xFFD9FA48, // acid lime
        0xFFFFE047, // comic yellow
        0xFF76E8FF, // electric cyan
        0xFFFFB2D6, // bubble pink
        0xFF947AFF, // pop violet
        0xFFFF926C, // coral orange
        0xFF78F4B8, // mint punch
    };

    private static volatile Path sUnitStampPath;

    private StylizedPlateRenderer() {}

    static RectF foregroundRect(RectF card, IconBackdrop b) {
        float w = card.width(), h = card.height();
        float d = (b.plateDepth - 50) / 50f; // -1..+1
        switch (b.style) {
            case IconBackdrop.STYLE_KEYCAP: {
                float sx = 0.115f + 0.018f * d;
                float top = 0.078f + 0.012f * d;
                float bot = 0.158f + 0.024f * d;
                return new RectF(card.left + w * sx, card.top + h * top, card.right - w * sx, card.bottom - h * bot);
            }
            case IconBackdrop.STYLE_BEZEL: {
                float inset = 0.082f + 0.026f * d;
                return new RectF(card.left + w * inset, card.top + h * inset, card.right - w * inset, card.bottom - h * inset);
            }
            case IconBackdrop.STYLE_POP: {
                RectF pop = popCardRect(card, b);
                float border = pop.width() * (0.044f + 0.016f * d);
                return new RectF(pop.left + border, pop.top + border, pop.right - border, pop.bottom - border);
            }
            case IconBackdrop.STYLE_FRAME: {
                float pad = (b.plateVariant == 1 ? 0.125f : 0.090f) + 0.022f * d;
                float bot = (b.plateVariant == 1 ? 0.215f : 0.172f) + 0.022f * d;
                return new RectF(card.left + w * pad, card.top + h * pad, card.right - w * pad, card.bottom - h * bot);
            }
            case IconBackdrop.STYLE_ACRYLIC: {
                float rim = 0.060f + 0.022f * d;
                float botLift = b.plateVariant == 0 ? 0.02f : 0f;
                return new RectF(card.left + w * rim, card.top + h * rim,
                        card.right - w * rim, card.bottom - h * (rim + botLift));
            }
            case IconBackdrop.STYLE_CARTRIDGE: {
                float sx = 0.108f + 0.015f * d;
                return new RectF(card.left + w * sx, card.top + h * 0.285f,
                        card.right - w * sx, card.bottom - h * 0.130f);
            }
            case IconBackdrop.STYLE_SCULPT: {
                float inset = 0.132f + 0.024f * d;
                return new RectF(card.left + w * inset, card.top + h * inset,
                        card.right - w * inset, card.bottom - h * inset);
            }
            case IconBackdrop.STYLE_COIN: {
                float inset = 0.185f + 0.024f * d;
                return new RectF(card.left + w * inset, card.top + h * inset,
                        card.right - w * inset, card.bottom - h * inset);
            }
            case IconBackdrop.STYLE_CRT: {
                float sx = 0.114f + 0.018f * d;
                float top = 0.105f + 0.012f * d;
                float bot = 0.150f + 0.018f * d;
                return new RectF(card.left + w * sx, card.top + h * top, card.right - w * sx, card.bottom - h * bot);
            }
            case IconBackdrop.STYLE_STAMP: {
                float inset = 0.146f + 0.022f * d;
                return new RectF(card.left + w * inset, card.top + h * inset,
                        card.right - w * inset, card.bottom - h * inset);
            }
            case IconBackdrop.STYLE_PRISM: {
                float inset = 0.122f + 0.026f * d;
                return new RectF(card.left + w * inset, card.top + h * inset,
                        card.right - w * inset, card.bottom - h * inset);
            }
            default:
                return card;
        }
    }

    static Path foregroundClipPath(RectF card, IconBackdrop b) {
        RectF inner = foregroundRect(card, b);
        switch (b.style) {
            case IconBackdrop.STYLE_COIN: {
                Path p = new Path();
                float cx = card.centerX(), cy = card.centerY();
                float r = Math.min(card.width(), card.height()) * (0.406f - 0.02f * ((b.plateDepth - 50) / 50f));
                p.addCircle(cx, cy, r, Path.Direction.CW);
                return p;
            }
            case IconBackdrop.STYLE_KEYCAP:
            case IconBackdrop.STYLE_BEZEL:
            case IconBackdrop.STYLE_ACRYLIC:
            case IconBackdrop.STYLE_PRISM:
                return BackdropRenderer.buildPlatePath(inner, 22, true);
            case IconBackdrop.STYLE_POP:
                return BackdropRenderer.buildPlatePath(inner, 20, true);
            case IconBackdrop.STYLE_FRAME:
            case IconBackdrop.STYLE_STAMP:
                return BackdropRenderer.buildPlatePath(inner, 8, false);
            case IconBackdrop.STYLE_CARTRIDGE: {
                float w = card.width(), h = card.height();
                float d = (b.plateDepth - 50) / 50f;
                float sx = 0.108f + 0.015f * d;
                RectF win = new RectF(card.left + w * sx, card.top + h * 0.220f,
                        card.right - w * sx, card.bottom - h * 0.130f);
                return BackdropRenderer.buildPlatePath(win, 10, false);
            }
            case IconBackdrop.STYLE_CRT:
                return BackdropRenderer.buildPlatePath(inner, 26, true);
            case IconBackdrop.STYLE_SCULPT:
                return BackdropRenderer.buildPlatePath(inner, 30, true);
            default:
                return BackdropRenderer.buildPlatePath(card, b.corner, b.squircle);
        }
    }

    static void drawPlateBackground(Canvas canvas, RectF bounds, RectF card, Path outerPlate, Paint paint,
                                    IconBackdrop b, IconTone t, IconForegroundPipeline.SourceAnalysis analysis) {
        switch (b.style) {
            case IconBackdrop.STYLE_KEYCAP:
                drawKeycap(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_BEZEL:
                drawBezel(canvas, bounds, card, outerPlate, paint, b);
                break;
            case IconBackdrop.STYLE_POP:
                drawPopComic(canvas, card, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_FRAME:
                drawPolaroidFrame(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_ACRYLIC:
                drawAcrylicNeon(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_CARTRIDGE:
                drawCartridge(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_SCULPT:
                drawSoftSculpt(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_COIN:
                drawCoinMedallion(canvas, bounds, card, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_CRT:
                drawCrtDisplay(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_STAMP:
                drawPostageStamp(canvas, bounds, card, paint, b, analysis);
                break;
            case IconBackdrop.STYLE_PRISM:
                drawIcePrism(canvas, bounds, card, outerPlate, paint, b, analysis);
                break;
            default:
                break;
        }
    }

    static void drawPlateForegroundOverlay(Canvas canvas, RectF card, Paint paint,
                                           IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        if (b.style != IconBackdrop.STYLE_ACRYLIC && b.style != IconBackdrop.STYLE_CRT
                && b.style != IconBackdrop.STYLE_PRISM && b.style != IconBackdrop.STYLE_BEZEL
                && b.style != IconBackdrop.STYLE_COIN) {
            return;
        }
        float sweep = b.style == IconBackdrop.STYLE_BEZEL || b.style == IconBackdrop.STYLE_COIN
                ? 0.24f : (b.specularSweep / 100f);
        if (sweep <= 0.02f) return;
        Path clip = foregroundClipPath(card, b);
        RectF inner = foregroundRect(card, b);
        int cp = canvas.save();
        try {
            canvas.clipPath(clip);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(
                    inner.left, inner.top, inner.centerX() + inner.width() * 0.2f, inner.centerY() + inner.height() * 0.1f,
                    new int[]{BackdropRenderer.scaledAlpha(0xF0F8FF, 68, sweep), 0x00FFFFFF},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(inner, paint);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(cp);
        }
    }

    // -----------------------------------------------------------------------
    // 01/02 Keycap (dark PBT / cream ceramic / ice translucent / twotone)
    // -----------------------------------------------------------------------
    private static void drawKeycap(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                   IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        int variant = b.plateVariant;
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        RectF dish = foregroundRect(card, b);
        Path dishPath = BackdropRenderer.buildPlatePath(dish, 22, true);

        int topWallA, topWallB, leftWall, rightWall, botWallA, botWallB, dishTop, dishBot, rimColor;
        if (variant == 1) { // cream ceramic
            topWallA = 0xFFFFFFFF; topWallB = 0xFFEAE4D8;
            leftWall = 0xFFDDD7CB; rightWall = 0xFFCBC4B7;
            botWallA = 0xFFC8C0B2; botWallB = 0xFF9C9485;
            dishTop = 0xFFFDFCF9; dishBot = 0xFFE8E2D6;
            rimColor = 0xFFFFFFFF;
        } else if (variant == 2) { // ice translucent acrylic
            topWallA = 0xFFE8F7FF; topWallB = 0xFF6FB6E8;
            leftWall = 0xFF83C0EE; rightWall = 0xFF4982BF;
            botWallA = 0xFF5D9BD2; botWallB = IconForegroundPipeline.mixRgb(0xFF2E5C94, brand, 0.25f, 255);
            dishTop = 0xFFCBEBFF; dishBot = IconForegroundPipeline.mixRgb(0xFF6EA8DB, brand, 0.16f, 255);
            rimColor = 0xFFFFFFFF;
        } else if (variant == 3) { // twotone dark skirt + brand dish
            int enamel = tuneEnamelColor(brand);
            topWallA = 0xFF4B5260; topWallB = 0xFF262B34;
            leftWall = 0xFF2E343F; rightWall = 0xFF1F242E;
            botWallA = 0xFF1E222B; botWallB = 0xFF0A0C12;
            dishTop = IconForegroundPipeline.mixRgb(enamel, Color.WHITE, 0.16f, 255);
            dishBot = IconForegroundPipeline.mixRgb(enamel, Color.BLACK, 0.26f, 255);
            rimColor = 0xFF8D96A8;
        } else { // dark matte PBT
            topWallA = 0xFF4E5564; topWallB = 0xFF262B34;
            leftWall = 0xFF2C323D; rightWall = 0xFF1E222B;
            botWallA = 0xFF1E222C; botWallB = 0xFF090B10;
            dishTop = 0xFF313743; dishBot = 0xFF1D212A;
            rimColor = 0xFF7B879E;
        }

        drawMiteredFourWalls(canvas, card, dish, outer, paint, topWallA, topWallB, leftWall, rightWall, botWallA, botWallB);

        // Concave top dish fill + radial finger scoop
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(dish.centerX(), dish.top, dish.centerX(), dish.bottom,
                dishTop, dishBot, Shader.TileMode.CLAMP));
        canvas.drawPath(dishPath, paint);
        paint.setShader(new RadialGradient(dish.centerX(), dish.centerY() - dish.height() * 0.08f,
                dish.width() * 0.62f, variant == 1 ? 0x208C8272 : 0x2605080F, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawPath(dishPath, paint);

        // Crisp chamfer rim around top dish
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, card.width() * 0.011f));
        paint.setShader(BackdropRenderer.directional(dish, b.lightAngle,
                new int[]{BackdropRenderer.scaledAlpha(rimColor, variant == 1 ? 235 : 185, b.rim / 100f),
                        0x00FFFFFF,
                        BackdropRenderer.scaledAlpha(0x0B0E14, variant == 1 ? 65 : 120, b.rim / 100f)},
                new float[]{0f, 0.45f, 1f}));
        canvas.drawPath(dishPath, paint);

        // Outer base lip anchor (keeps cream keycap sharp on white wallpaper)
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.010f));
        paint.setShader(null);
        paint.setColor(variant == 1 ? 0x8F7C7465 : (variant == 2 ? 0x6E356191 : 0x6606080C));
        canvas.drawPath(outer, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        if (variant == 0 && b.ambientGlow > 0) {
            paint.setShader(new RadialGradient(dish.centerX(), dish.bottom - dish.height() * 0.1f,
                    dish.width() * 0.6f, BackdropRenderer.scaledAlpha(brand, 26, b.ambientGlow / 100f),
                    0x00000000, Shader.TileMode.CLAMP));
            canvas.drawPath(dishPath, paint);
            paint.setShader(null);
        }
    }

    // -----------------------------------------------------------------------
    // 03 Bezel (champagne gold / cool titanium / rose gold / brushed steel)
    // -----------------------------------------------------------------------
    private static void drawBezel(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint, IconBackdrop b) {
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        RectF dial = foregroundRect(card, b);
        Path dialPath = BackdropRenderer.buildPlatePath(dial, 22, true);

        int[] bezelColors;
        int dialTop, dialBot;
        if (b.plateVariant == 1) { // cool titanium
            bezelColors = new int[]{0xFFF4F8FC, 0xFF9AA6B8, 0xFFDCE4EE, 0xFF647084, 0xFFE8EFF6};
            dialTop = 0xFF1F2633; dialBot = 0xFF0B0E15;
        } else if (b.plateVariant == 2) { // rose gold
            bezelColors = new int[]{0xFFFFEBE4, 0xFFDF9F8E, 0xFF9E5E52, 0xFFEBC0B4, 0xFFFFF0EA};
            dialTop = 0xFF1E1A22; dialBot = 0xFF08070B;
        } else if (b.plateVariant == 3) { // brushed steel
            bezelColors = new int[]{0xFFFFFFFF, 0xFFBAC4D2, 0xFF6E7786, 0xFFE3E9F2, 0xFFF8FAFD};
            dialTop = 0xFF1D222D; dialBot = 0xFF07090D;
        } else { // champagne gold
            bezelColors = new int[]{0xFFFFF4CE, 0xFFDFB968, 0xFF8B6428, 0xFFEED082, 0xFF6D4D1C, 0xFFFFF1C2};
            dialTop = 0xFF1E222E; dialBot = 0xFF07090E;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(BackdropRenderer.directional(card, b.lightAngle, bezelColors, null));
        canvas.drawPath(outer, paint);

        // Dark outer lip for separation on white wallpaper
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.008f));
        paint.setShader(null);
        paint.setColor(0x6B0E0A04);
        canvas.drawPath(outer, paint);

        // Obsidian lacquer recessed dial
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(dial.centerX(), dial.top, dial.centerX(), dial.bottom,
                dialTop, dialBot, Shader.TileMode.CLAMP));
        canvas.drawPath(dialPath, paint);

        // Subtle warm center radial glow inside lacquer dial
        paint.setShader(new RadialGradient(dial.centerX(), dial.centerY() - dial.height() * 0.14f,
                dial.width() * 0.62f, b.plateVariant == 0 ? 0x24D4A853 : 0x1AFFFFFF, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawPath(dialPath, paint);

        // Stepped inner dark bevel groove + inner metal reflection hairline
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.6f, card.width() * 0.020f));
        paint.setShader(null);
        paint.setColor(0xCC120D06);
        canvas.drawPath(dialPath, paint);

        paint.setStrokeWidth(Math.max(0.8f, card.width() * 0.006f));
        paint.setColor(BackdropRenderer.scaledAlpha(bezelColors[0], 115, b.rim / 100f));
        canvas.drawPath(dialPath, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
    }

    // -----------------------------------------------------------------------
    // 04 Pop Comic (Neo-Brutalist offset shadow, Ben-Day halftone, thick ink)
    // -----------------------------------------------------------------------
    private static RectF popCardRect(RectF card, IconBackdrop b) {
        float off = card.width() * (0.044f + 0.016f * ((b.plateDepth - 50) / 50f));
        return new RectF(card.left, card.top, card.right - off, card.bottom - off);
    }

    private static void drawPopComic(Canvas canvas, RectF card, Paint paint,
                                     IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        float off = card.width() * (0.044f + 0.016f * ((b.plateDepth - 50) / 50f));
        RectF pop = popCardRect(card, b);
        RectF shRect = new RectF(pop);
        shRect.offset(off, off);
        Path shPath = BackdropRenderer.buildPlatePath(shRect, 22, true);
        Path popPath = BackdropRenderer.buildPlatePath(pop, 22, true);

        // Zero-blur solid hard black offset shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(0xFF111318);
        canvas.drawPath(shPath, paint);

        int bg;
        if (b.plateVariant == 1) { // vintage cream newspaper
            bg = 0xFFF2E9D6;
        } else if (b.plateVariant == 2) { // custom user color
            bg = b.customColor;
        } else {
            int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
            bg = pickPopSwatch(brand, analysis.p50);
        }
        int hi = IconForegroundPipeline.mixRgb(bg, Color.WHITE, 0.22f, 255);
        int lo = IconForegroundPipeline.mixRgb(bg, Color.BLACK, 0.14f, 255);
        paint.setShader(BackdropRenderer.directional(pop, b.lightAngle, new int[]{hi, lo}, new float[]{0f, 1f}));
        canvas.drawPath(popPath, paint);
        paint.setShader(null);

        // Crisp white comic specular arc in top-left corner
        if (b.specularSweep > 0) {
            float border = pop.width() * (0.044f + 0.016f * ((b.plateDepth - 50) / 50f));
            RectF specRect = new RectF(pop);
            specRect.inset(border * 1.9f, border * 1.9f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.8f, pop.width() * 0.022f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(BackdropRenderer.scaledAlpha(Color.WHITE, 210, b.specularSweep / 100f));
            canvas.drawArc(specRect, 192f, 52f, false, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }

        // Thick pure black ink border
        float border = pop.width() * (0.044f + 0.016f * ((b.plateDepth - 50) / 50f));
        RectF rimRect = new RectF(pop);
        rimRect.inset(border * 0.5f, border * 0.5f);
        Path rimPath = BackdropRenderer.buildPlatePath(rimRect, 22, true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(border);
        paint.setColor(0xFF111318);
        canvas.drawPath(rimPath, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    // -----------------------------------------------------------------------
    // 05 Polaroid Frame (matte art-paper, recessed window, bottom color pill)
    // -----------------------------------------------------------------------
    private static void drawPolaroidFrame(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                          IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        boolean darkMat = b.plateVariant == 2;
        int topPaper = darkMat ? 0xFF2B2F38 : 0xFFFCF9F2;
        int botPaper = darkMat ? 0xFF1C1F26 : 0xFFECE5D9;

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(card.centerX(), card.top, card.centerX(), card.bottom,
                topPaper, botPaper, Shader.TileMode.CLAMP));
        canvas.drawPath(outer, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.008f));
        paint.setColor(darkMat ? 0x66FFFFFF : 0x8FCEC5B6);
        canvas.drawPath(outer, paint);

        RectF win = foregroundRect(card, b);
        Path winPath = BackdropRenderer.buildPlatePath(win, 8, false);
        int desat = IconForegroundPipeline.mixRgb(brand, 0xFF8C8C8C, 0.28f, 255);
        int winBase = darkMat ? IconForegroundPipeline.mixRgb(0xFF151921, desat, 0.20f, 255)
                : IconForegroundPipeline.mixRgb(0xFFE1DBD0, desat, 0.28f, 255);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(win.centerX(), win.centerY(), win.width() * 0.78f,
                IconForegroundPipeline.mixRgb(winBase, Color.WHITE, darkMat ? 0.06f : 0.14f, 255),
                IconForegroundPipeline.mixRgb(winBase, Color.BLACK, 0.10f, 255), Shader.TileMode.CLAMP));
        canvas.drawPath(winPath, paint);
        paint.setShader(null);

        // Recessed cutout border shadow
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, card.width() * 0.011f));
        paint.setShader(BackdropRenderer.directional(win, b.lightAngle,
                new int[]{darkMat ? 0x99000000 : 0x48524A3E, 0x00000000, darkMat ? 0x26FFFFFF : 0x55FFFFFF},
                new float[]{0f, 0.5f, 1f}));
        canvas.drawPath(winPath, paint);
        paint.setShader(null);

        // Minimalist brand-color pill indicator centered on bottom chin (zero text)
        float pillW = card.width() * 0.22f;
        float pillH = Math.max(2.2f, card.height() * 0.026f);
        float pillCy = (win.bottom + card.bottom) * 0.5f;
        RectF pill = new RectF(card.centerX() - pillW * 0.5f, pillCy - pillH * 0.5f,
                card.centerX() + pillW * 0.5f, pillCy + pillH * 0.5f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(IconForegroundPipeline.mixRgb(brand, 0xFF736C62, 0.18f, 232));
        canvas.drawRoundRect(pill, pillH * 0.5f, pillH * 0.5f, paint);
    }

    // -----------------------------------------------------------------------
    // 06 Acrylic Neon (thick smoked acrylic + bottom LED or 360° neon rim)
    // -----------------------------------------------------------------------
    private static void drawAcrylicNeon(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                        IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        int rawBrand = b.plateVariant == 2 ? b.customColor : BackdropRenderer.resolveTintColor(b, analysis);
        int brand = boostBrand(rawBrand);
        int brightBrand = IconForegroundPipeline.mixRgb(brand, Color.WHITE, 0.45f, 255);
        boolean fullRim = b.plateVariant == 1;

        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        if (b.ambientGlow > 0) {
            float glow = b.ambientGlow / 100f;
            float pad = Math.min(card.left - bounds.left, card.top - bounds.top);
            if (pad > 1f) {
                int cp = canvas.save();
                canvas.clipRect(bounds);
                canvas.clipOutPath(outer);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.BLACK);
                paint.setShadowLayer(Math.min(card.width() * 0.09f, pad * 0.55f), 0f,
                        fullRim ? card.height() * 0.015f : card.height() * 0.032f,
                        BackdropRenderer.scaledAlpha(brand, fullRim ? 110 : 78, glow));
                canvas.drawPath(outer, paint);
                paint.clearShadowLayer();
                canvas.restoreToCount(cp);
            }
        }

        // Smoked outer acrylic wall
        float rimW = Math.max(2f, card.width() * (0.056f + 0.022f * ((b.plateDepth - 50) / 50f)));
        RectF inner = new RectF(card);
        inner.inset(rimW, rimW);
        Path cavPath = BackdropRenderer.buildPlatePath(inner, 22, true);

        paint.setStyle(Paint.Style.FILL);
        if (fullRim) {
            paint.setShader(new LinearGradient(card.left, card.top, card.right, card.bottom,
                    brightBrand, brand, Shader.TileMode.CLAMP));
        } else {
            paint.setShader(new LinearGradient(card.centerX(), card.top, card.centerX(), card.bottom,
                    new int[]{0xFF202A3F, IconForegroundPipeline.mixRgb(0xFF1A2233, brand, 0.35f, 255),
                            IconForegroundPipeline.mixRgb(brand, Color.WHITE, 0.32f, 255)},
                    new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(outer, paint);

        // Smoked dark interior cavity
        paint.setShader(new LinearGradient(inner.centerX(), inner.top, inner.centerX(), inner.bottom,
                0xFF1C2333, 0xFF0A0E17, Shader.TileMode.CLAMP));
        canvas.drawPath(cavPath, paint);

        // Internal bottom LED bar wash (or full 360° neon glow wash)
        if (b.caustics > 0 || b.ambientGlow > 0) {
            float strength = Math.max(b.caustics, b.ambientGlow) / 100f;
            if (fullRim) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, card.width() * 0.045f));
                paint.setShader(null);
                paint.setColor(BackdropRenderer.scaledAlpha(brand, 96, strength));
                int cp = canvas.save();
                canvas.clipPath(cavPath);
                canvas.drawPath(cavPath, paint);
                canvas.restoreToCount(cp);
                paint.setStyle(Paint.Style.FILL);
            } else {
                paint.setShader(new RadialGradient(inner.centerX(), inner.bottom + inner.height() * 0.04f,
                        inner.width() * 0.68f, BackdropRenderer.scaledAlpha(brand, 138, strength),
                        0x00000000, Shader.TileMode.CLAMP));
                canvas.drawPath(cavPath, paint);
                paint.setShader(null);
            }
        }

        // Crisp cool-white top-left bevel catchlight on thick acrylic edge
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, card.width() * 0.014f));
        paint.setShader(BackdropRenderer.directional(card, b.lightAngle,
                new int[]{0xDCFFFFFF, 0x00FFFFFF, BackdropRenderer.scaledAlpha(brightBrand, 195, b.rim / 100f)},
                new float[]{0f, 0.48f, 1f}));
        canvas.drawPath(outer, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
    }

    // -----------------------------------------------------------------------
    // 07 Retro Cartridge (3 grip grooves, dark matte sticker + brand stripe)
    // -----------------------------------------------------------------------
    private static void drawCartridge(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                      IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        int shellTop, shellBot;
        if (b.plateVariant == 1) { // dark charcoal cartridge
            shellTop = 0xFF3E434E; shellBot = 0xFF232730;
        } else if (b.plateVariant == 2) { // muted brand cartridge
            int muted = IconForegroundPipeline.mixRgb(brand, 0xFF8E8A82, 0.42f, 255);
            shellTop = IconForegroundPipeline.mixRgb(muted, Color.WHITE, 0.18f, 255);
            shellBot = IconForegroundPipeline.mixRgb(muted, Color.BLACK, 0.16f, 255);
        } else { // classic DMG gray
            shellTop = 0xFFE3DFD6; shellBot = 0xFFC0BAB0;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(card.centerX(), card.top, card.centerX(), card.bottom,
                shellTop, shellBot, Shader.TileMode.CLAMP));
        canvas.drawPath(outer, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.009f));
        paint.setColor(b.plateVariant == 1 ? 0x66080A0E : 0x997C766A);
        canvas.drawPath(outer, paint);

        // 3 crisp parallel molded grip grooves near top edge
        float gw = card.width() * 0.66f;
        float gh = Math.max(1.8f, card.height() * 0.028f);
        float[] gRatios = {0.068f, 0.114f, 0.160f};
        paint.setStyle(Paint.Style.FILL);
        for (float ry : gRatios) {
            float gy = card.top + card.height() * ry;
            RectF groove = new RectF(card.centerX() - gw * 0.5f, gy - gh * 0.5f,
                    card.centerX() + gw * 0.5f, gy + gh * 0.5f);
            paint.setShader(new LinearGradient(groove.centerX(), groove.top, groove.centerX(), groove.bottom,
                    b.plateVariant == 1 ? 0xFF15181F : 0xFF827C71,
                    b.plateVariant == 1 ? 0xFF4C5361 : 0xFFF0EDE6, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(groove, gh * 0.5f, gh * 0.5f, paint);
        }
        paint.setShader(null);

        // Recessed dark matte sticker window with vivid brand top accent bar
        Path winPath = foregroundClipPath(card, b);
        float d = (b.plateDepth - 50) / 50f;
        float sx = 0.108f + 0.015f * d;
        RectF win = new RectF(card.left + card.width() * sx, card.top + card.height() * 0.220f,
                card.right - card.width() * sx, card.bottom - card.height() * 0.130f);

        paint.setShader(new LinearGradient(win.centerX(), win.top, win.centerX(), win.bottom,
                IconForegroundPipeline.mixRgb(0xFF282D38, brand, 0.06f, 255),
                IconForegroundPipeline.mixRgb(0xFF161921, brand, 0.04f, 255), Shader.TileMode.CLAMP));
        canvas.drawPath(winPath, paint);
        paint.setShader(null);

        int cp = canvas.save();
        canvas.clipPath(winPath);
        float stripeH = win.height() * 0.095f;
        paint.setColor(brand);
        canvas.drawRect(win.left, win.top, win.right, win.top + stripeH, paint);
        paint.setColor(0x6B000000);
        canvas.drawRect(win.left, win.top + stripeH, win.right, win.top + stripeH + Math.max(1f, win.height() * 0.012f), paint);
        canvas.restoreToCount(cp);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, card.width() * 0.010f));
        paint.setColor(0x700A0C12);
        canvas.drawPath(winPath, paint);

        // Tiny classic downward insertion triangle notch in bottom chin
        float triCy = (win.bottom + card.bottom) * 0.5f + 0.5f;
        float triHw = card.width() * 0.035f;
        float triH = card.height() * 0.030f;
        Path tri = new Path();
        tri.moveTo(card.centerX() - triHw, triCy - triH * 0.45f);
        tri.lineTo(card.centerX() + triHw, triCy - triH * 0.45f);
        tri.lineTo(card.centerX(), triCy + triH * 0.55f);
        tri.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(b.plateVariant == 1 ? 0xFF4F5664 : 0xFF948E82);
        canvas.drawPath(tri, paint);
    }

    // -----------------------------------------------------------------------
    // 08 Soft Sculpt (seamless ceramic pillow + smooth concave bowl)
    // -----------------------------------------------------------------------
    private static void drawSoftSculpt(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                       IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        boolean dark = b.plateVariant == 1;
        int baseTop, baseBot, bowlTint;
        if (dark) {
            baseTop = 0xFF2B303A; baseBot = 0xFF1A1D24;
            bowlTint = IconForegroundPipeline.mixRgb(0xFF151820, brand, 0.14f, 255);
        } else if (b.plateVariant == 2) {
            baseTop = IconForegroundPipeline.mixRgb(b.customColor, Color.WHITE, 0.62f, 255);
            baseBot = IconForegroundPipeline.mixRgb(b.customColor, 0xFF4C4844, 0.18f, 255);
            bowlTint = IconForegroundPipeline.mixRgb(b.customColor, Color.WHITE, 0.46f, 255);
        } else {
            baseTop = 0xFFF7F5F0; baseBot = 0xFFDDD7CB;
            bowlTint = IconForegroundPipeline.mixRgb(0xFFE8E4DC, brand, 0.14f, 255);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(BackdropRenderer.directional(card, b.lightAngle, new int[]{baseTop, baseBot}, new float[]{0f, 1f}));
        canvas.drawPath(outer, paint);

        // Smooth recessed inner bowl via wide soft bevel ring + inverted inner gradient
        RectF bowl = foregroundRect(card, b);
        Path bowlPath = BackdropRenderer.buildPlatePath(bowl, 30, true);
        paint.setShader(BackdropRenderer.directional(bowl, b.lightAngle,
                new int[]{IconForegroundPipeline.mixRgb(bowlTint, Color.BLACK, dark ? 0.34f : 0.10f, 255),
                        IconForegroundPipeline.mixRgb(bowlTint, Color.WHITE, dark ? 0.08f : 0.24f, 255)},
                new float[]{0f, 1f}));
        canvas.drawPath(bowlPath, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2.5f, card.width() * 0.048f));
        paint.setShader(BackdropRenderer.directional(bowl, b.lightAngle,
                new int[]{dark ? 0x6606080C : 0x56A89E8E, 0x00FFFFFF, dark ? 0x26FFFFFF : 0x99FFFFFF},
                new float[]{0f, 0.48f, 1f}));
        canvas.drawPath(bowlPath, paint);

        // Crisp subtle outer anchor edge so light ceramic never washes out on white wallpaper
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.009f));
        paint.setShader(null);
        paint.setColor(dark ? 0x48FFFFFF : 0x8F9E9686);
        canvas.drawPath(outer, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    // -----------------------------------------------------------------------
    // 09 Coin Medallion (circular 72-tooth knurled rim + cloisonné enamel)
    // -----------------------------------------------------------------------
    private static void drawCoinMedallion(Canvas canvas, RectF bounds, RectF card, Paint paint,
                                          IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        float cx = card.centerX(), cy = card.centerY();
        float rOuter = Math.min(card.width(), card.height()) * 0.50f;
        Path coinOuter = new Path();
        coinOuter.addCircle(cx, cy, rOuter, Path.Direction.CW);
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, coinOuter, paint, b.shadow / 100f);

        int[] rimColors;
        if (b.plateVariant == 1) { // gold coin
            rimColors = new int[]{0xFFFFF4CE, 0xFFDFB968, 0xFF8B6428, 0xFFEED082, 0xFF6D4D1C, 0xFFFFF1C2};
        } else if (b.plateVariant == 2) { // gunmetal coin
            rimColors = new int[]{0xFF9AA5B8, 0xFF566072, 0xFF2E3542, 0xFF7B8699, 0xFF222732};
        } else { // sterling silver
            rimColors = new int[]{0xFFFFFFFF, 0xFFD5DCE6, 0xFF828DA0, 0xFFEFF4FA, 0xFF707B8E, 0xFFF7FAFD};
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(BackdropRenderer.directional(card, b.lightAngle, rimColors, null));
        canvas.drawCircle(cx, cy, rOuter, paint);
        paint.setShader(null);

        // 72 crisp radial knurled coin teeth around outer edge
        float toothIn = rOuter * 0.905f;
        float toothOut = rOuter * 0.992f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(0.8f, rOuter * 0.022f));
        for (int i = 0; i < 72; i++) {
            double ang = i * (Math.PI * 2.0 / 72.0);
            float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
            paint.setColor((i & 1) == 0 ? 0x52FFFFFF : 0x52000000);
            canvas.drawLine(cx + cos * toothIn, cy + sin * toothIn,
                    cx + cos * toothOut, cy + sin * toothOut, paint);
        }

        // Knurl separation groove + outer anchor rim
        paint.setColor(0x8A1A202C);
        paint.setStrokeWidth(Math.max(1.0f, rOuter * 0.016f));
        canvas.drawCircle(cx, cy, rOuter * 0.905f, paint);
        paint.setColor(0x6E1A202C);
        paint.setStrokeWidth(Math.max(0.9f, rOuter * 0.012f));
        canvas.drawCircle(cx, cy, rOuter, paint);

        // Recessed cloisonné brand enamel center disc
        float enamelR = rOuter * (0.812f - 0.04f * ((b.plateDepth - 50) / 50f));
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        int enamel = b.plateVariant == 2 ? IconForegroundPipeline.mixRgb(0xFF141820, brand, 0.24f, 255) : tuneEnamelColor(brand);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(cx, cy - enamelR, cx, cy + enamelR,
                IconForegroundPipeline.mixRgb(enamel, Color.WHITE, 0.16f, 255),
                IconForegroundPipeline.mixRgb(enamel, Color.BLACK, 0.42f, 255), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, enamelR, paint);

        // Glossy dome center highlight
        paint.setShader(new RadialGradient(cx - enamelR * 0.22f, cy - enamelR * 0.25f, enamelR * 0.85f,
                0x2AFFFFFF, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, enamelR, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.4f, rOuter * 0.022f));
        paint.setColor(0xAA0A0E16);
        canvas.drawCircle(cx, cy, enamelR, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    // -----------------------------------------------------------------------
    // 10 CRT Display (gunmetal bezel, curved phosphor tube, glowing power LED)
    // -----------------------------------------------------------------------
    private static void drawCrtDisplay(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                       IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        int ledColor = b.plateVariant == 1 ? 0xFF52FF9A : (b.plateVariant == 2 ? 0xFFFFB74D : IconForegroundPipeline.mixRgb(brand, 0xFF6EFFAF, 0.55f, 255));
        int crtTint = b.plateVariant == 1 ? 0xFF1A4226 : (b.plateVariant == 2 ? 0xFF42280E : IconForegroundPipeline.mixRgb(0xFF0E1718, brand, 0.22f, 255));

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(card.centerX(), card.top, card.centerX(), card.bottom,
                0xFF3E4450, 0xFF1A1E25, Shader.TileMode.CLAMP));
        canvas.drawPath(outer, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.0f, card.width() * 0.009f));
        paint.setColor(0x558EA0BA);
        canvas.drawPath(outer, paint);

        RectF scr = foregroundRect(card, b);
        Path scrPath = BackdropRenderer.buildPlatePath(scr, 26, true);
        // Sloped dark inner monitor bezel ring
        paint.setStrokeWidth(Math.max(2.0f, card.width() * 0.030f));
        paint.setColor(0xFF13171E);
        canvas.drawPath(scrPath, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(scr.centerX(), scr.centerY(), scr.width() * 0.72f,
                crtTint, 0xFF05080A, Shader.TileMode.CLAMP));
        canvas.drawPath(scrPath, paint);
        paint.setShader(null);

        // Glowing tiny power LED dot in bottom-right bezel chin
        float ledX = scr.right - card.width() * 0.025f;
        float ledY = (scr.bottom + card.bottom) * 0.5f;
        float ledR = Math.max(1.4f, card.width() * 0.011f);
        paint.setShader(new RadialGradient(ledX, ledY, ledR * 2.8f,
                IconForegroundPipeline.withAlpha(ledColor, 155), 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawCircle(ledX, ledY, ledR * 2.8f, paint);
        paint.setShader(null);
        paint.setColor(IconForegroundPipeline.mixRgb(ledColor, Color.WHITE, 0.55f, 255));
        canvas.drawCircle(ledX, ledY, ledR, paint);
    }

    // -----------------------------------------------------------------------
    // 11 Postage Stamp (cached 7-per-side perforated cotton paper + frame)
    // -----------------------------------------------------------------------
    private static void drawPostageStamp(Canvas canvas, RectF bounds, RectF card, Paint paint,
                                         IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        Path stamp = buildStampPath(card);
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, stamp, paint, b.shadow / 100f);
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        int topPaper, botPaper, edgeColor;
        boolean dark = b.plateVariant == 2;
        if (b.plateVariant == 1) { // crisp white stamp
            topPaper = 0xFFFFFFFF; botPaper = 0xFFF2F4F8; edgeColor = 0x8FABB2C0;
        } else if (dark) {
            topPaper = 0xFF2E323B; botPaper = 0xFF1F2229; edgeColor = 0x66FFFFFF;
        } else { // warm cotton paper
            topPaper = 0xFFFBF7EE; botPaper = 0xFFEAE1D0; edgeColor = 0x99B3A892;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(card.centerX(), card.top, card.centerX(), card.bottom,
                topPaper, botPaper, Shader.TileMode.CLAMP));
        canvas.drawPath(stamp, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(0.9f, card.width() * 0.008f));
        paint.setColor(edgeColor);
        canvas.drawPath(stamp, paint);

        RectF frame = foregroundRect(card, b);
        Path framePath = BackdropRenderer.buildPlatePath(frame, 8, false);
        int desat = IconForegroundPipeline.mixRgb(brand, 0xFF8C8C8C, 0.28f, 255);
        int printCol = dark ? IconForegroundPipeline.mixRgb(0xFF161A22, desat, 0.26f, 255)
                : IconForegroundPipeline.mixRgb(0xFFE5DFD2, desat, 0.36f, 255);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(printCol);
        canvas.drawPath(framePath, paint);

        RectF hairline = new RectF(frame);
        float hlInset = Math.max(1.8f, frame.width() * 0.032f);
        hairline.inset(hlInset, hlInset);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(0.8f, card.width() * 0.006f));
        paint.setColor(dark ? 0x55FFFFFF : 0x99FAF6EC);
        canvas.drawRoundRect(hairline, 4f, 4f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    // -----------------------------------------------------------------------
    // 12 Ice Prism (4 mitered optical bevel facets + chromatic dispersion)
    // -----------------------------------------------------------------------
    private static void drawIcePrism(Canvas canvas, RectF bounds, RectF card, Path outer, Paint paint,
                                     IconBackdrop b, IconForegroundPipeline.SourceAnalysis analysis) {
        int brand = boostBrand(BackdropRenderer.resolveTintColor(b, analysis));
        BackdropRenderer.drawPlateShadow(canvas, bounds, card, outer, paint, b.shadow / 100f);
        RectF table = foregroundRect(card, b);
        Path tablePath = BackdropRenderer.buildPlatePath(table, 22, true);

        int topA, topB, leftCol, rightCol, botA, botB, tblTop, tblBot, dispCyan, dispPink;
        if (b.plateVariant == 1) { // rose quartz prism
            topA = 0xFFFFF0F7; topB = 0xFFF5A9CE; leftCol = 0xFFD987C4; rightCol = 0xFF7D3B78;
            botA = 0xFF5D2A62; botB = IconForegroundPipeline.mixRgb(0xFF471E4B, brand, 0.42f, 255);
            tblTop = 0xFF441F48; tblBot = 0xFF200F26;
            dispCyan = 0xFFFFD6EC; dispPink = 0xFF8EF0FF;
        } else if (b.plateVariant == 2) { // emerald prism
            topA = 0xFFEAFFF6; topB = 0xFF7EE5B8; leftCol = 0xFF42B892; rightCol = 0xFF1D6E5E;
            botA = 0xFF144E44; botB = IconForegroundPipeline.mixRgb(0xFF0E3832, brand, 0.40f, 255);
            tblTop = 0xFF113F39; tblBot = 0xFF082220;
            dispCyan = 0xFF9EFFF0; dispPink = 0xFFFCE28A;
        } else { // ice blue crystal
            topA = 0xFFEAF8FF; topB = 0xFF6EC4FA; leftCol = 0xFF5A99EA; rightCol = 0xFF26529A;
            botA = 0xFF1B3A6E; botB = IconForegroundPipeline.mixRgb(0xFF142C52, brand, 0.46f, 255);
            tblTop = 0xFF1E4270; tblBot = 0xFF0D1E38;
            dispCyan = 0xFF74F5FF; dispPink = 0xFFF7A0F0;
        }

        drawMiteredFourWalls(canvas, card, table, outer, paint, topA, topB, leftCol, rightCol, botA, botB);

        // Optical crystal inner chamber + off-center brand caustic focus
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(BackdropRenderer.directional(table, b.lightAngle, new int[]{tblTop, tblBot}, new float[]{0f, 1f}));
        canvas.drawPath(tablePath, paint);
        if (b.caustics > 0) {
            paint.setShader(new RadialGradient(table.centerX() + table.width() * 0.16f,
                    table.centerY() + table.height() * 0.24f, table.width() * 0.65f,
                    BackdropRenderer.scaledAlpha(brand, 140, b.caustics / 100f), 0x00000000, Shader.TileMode.CLAMP));
            canvas.drawPath(tablePath, paint);
        }

        // Chromatic prism dispersion rim (cyan top-left -> magenta bottom-right)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.4f, card.width() * 0.018f));
        paint.setShader(BackdropRenderer.directional(card, b.lightAngle,
                new int[]{BackdropRenderer.scaledAlpha(dispCyan, 200, b.chromatic / 100f),
                        0x00FFFFFF,
                        BackdropRenderer.scaledAlpha(dispPink, 210, b.chromatic / 100f)},
                new float[]{0f, 0.5f, 1f}));
        canvas.drawPath(outer, paint);

        // Crisp white-ice inner table rim
        paint.setStrokeWidth(Math.max(1.1f, card.width() * 0.011f));
        paint.setShader(BackdropRenderer.directional(table, b.lightAngle,
                new int[]{0xE8FFFFFF, 0x22FFFFFF, BackdropRenderer.scaledAlpha(dispCyan, 128, b.rim / 100f)},
                new float[]{0f, 0.55f, 1f}));
        canvas.drawPath(tablePath, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
    }

    // -----------------------------------------------------------------------
    // Geometry & Color Helpers
    // -----------------------------------------------------------------------
    private static void drawMiteredFourWalls(Canvas canvas, RectF outer, RectF inner, Path outerClip, Paint paint,
                                             int topA, int topB, int leftCol, int rightCol, int botA, int botB) {
        int cp = canvas.save();
        try {
            canvas.clipPath(outerClip);
            Path p = new Path();
            paint.setStyle(Paint.Style.FILL);

            // Top facet
            p.moveTo(outer.left, outer.top);
            p.lineTo(outer.right, outer.top);
            p.lineTo(inner.right, inner.top);
            p.lineTo(inner.left, inner.top);
            p.close();
            paint.setShader(new LinearGradient(outer.centerX(), outer.top, outer.centerX(), inner.top,
                    topA, topB, Shader.TileMode.CLAMP));
            canvas.drawPath(p, paint);

            // Bottom facet
            p.reset();
            p.moveTo(inner.left, inner.bottom);
            p.lineTo(inner.right, inner.bottom);
            p.lineTo(outer.right, outer.bottom);
            p.lineTo(outer.left, outer.bottom);
            p.close();
            paint.setShader(new LinearGradient(outer.centerX(), inner.bottom, outer.centerX(), outer.bottom,
                    botA, botB, Shader.TileMode.CLAMP));
            canvas.drawPath(p, paint);

            // Left facet
            p.reset();
            p.moveTo(outer.left, outer.top);
            p.lineTo(inner.left, inner.top);
            p.lineTo(inner.left, inner.bottom);
            p.lineTo(outer.left, outer.bottom);
            p.close();
            paint.setShader(new LinearGradient(outer.left, outer.centerY(), inner.left, outer.centerY(),
                    IconForegroundPipeline.mixRgb(leftCol, Color.BLACK, 0.22f, 255), leftCol, Shader.TileMode.CLAMP));
            canvas.drawPath(p, paint);

            // Right facet
            p.reset();
            p.moveTo(inner.right, inner.top);
            p.lineTo(outer.right, outer.top);
            p.lineTo(outer.right, outer.bottom);
            p.lineTo(inner.right, inner.bottom);
            p.close();
            paint.setShader(new LinearGradient(inner.right, outer.centerY(), outer.right, outer.centerY(),
                    rightCol, IconForegroundPipeline.mixRgb(rightCol, Color.BLACK, 0.26f, 255), Shader.TileMode.CLAMP));
            canvas.drawPath(p, paint);

            // Crisp subtle diagonal corner miter crease highlights
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(0.9f, outer.width() * 0.008f));
            paint.setColor(0x45FFFFFF);
            canvas.drawLine(outer.left, outer.top, inner.left, inner.top, paint);
            canvas.drawLine(outer.right, outer.top, inner.right, inner.top, paint);
            paint.setColor(0x28FFFFFF);
            canvas.drawLine(outer.left, outer.bottom, inner.left, inner.bottom, paint);
            canvas.drawLine(outer.right, outer.bottom, inner.right, inner.bottom, paint);
            paint.setStyle(Paint.Style.FILL);
        } finally {
            paint.setShader(null);
            canvas.restoreToCount(cp);
        }
    }

    private static Path buildStampPath(RectF card) {
        Path unit = sUnitStampPath;
        if (unit == null) {
            synchronized (StylizedPlateRenderer.class) {
                if (sUnitStampPath == null) {
                    sUnitStampPath = createUnitStampPath();
                }
                unit = sUnitStampPath;
            }
        }
        Path out = new Path();
        Matrix m = new Matrix();
        m.setScale(card.width() * 0.5f, card.height() * 0.5f);
        m.postTranslate(card.centerX(), card.centerY());
        unit.transform(m, out);
        return out;
    }

    private static Path createUnitStampPath() {
        Path p = new Path();
        int n = 7;
        float notchR = 0.072f;
        float span = 1.60f;
        p.moveTo(-1f, -1f);
        // Top edge (left -> right), sweeping inward (+y)
        for (int i = 0; i < n; i++) {
            float cx = -span * 0.5f + span * i / (n - 1);
            p.lineTo(cx - notchR, -1f);
            p.arcTo(new RectF(cx - notchR, -1f - notchR, cx + notchR, -1f + notchR), 180f, -180f, false);
        }
        p.lineTo(1f, -1f);
        // Right edge (top -> bottom), sweeping inward (-x)
        for (int i = 0; i < n; i++) {
            float cy = -span * 0.5f + span * i / (n - 1);
            p.lineTo(1f, cy - notchR);
            p.arcTo(new RectF(1f - notchR, cy - notchR, 1f + notchR, cy + notchR), 270f, -180f, false);
        }
        p.lineTo(1f, 1f);
        // Bottom edge (right -> left), sweeping inward (-y)
        for (int i = n - 1; i >= 0; i--) {
            float cx = -span * 0.5f + span * i / (n - 1);
            p.lineTo(cx + notchR, 1f);
            p.arcTo(new RectF(cx - notchR, 1f - notchR, cx + notchR, 1f + notchR), 0f, -180f, false);
        }
        p.lineTo(-1f, 1f);
        // Left edge (bottom -> top), sweeping inward (+x)
        for (int i = n - 1; i >= 0; i--) {
            float cy = -span * 0.5f + span * i / (n - 1);
            p.lineTo(-1f, cy + notchR);
            p.arcTo(new RectF(-1f - notchR, cy - notchR, -1f + notchR, cy + notchR), 90f, -180f, false);
        }
        p.close();
        return p;
    }

    private static int boostBrand(int raw) {
        float[] hsv = new float[3];
        Color.colorToHSV(raw | 0xFF000000, hsv);
        hsv[1] = Math.min(1f, Math.max(0.62f, hsv[1] * 1.15f));
        hsv[2] = Math.min(1f, Math.max(0.86f, hsv[2] * 1.12f));
        return Color.HSVToColor(hsv);
    }

    private static int tuneEnamelColor(int brand) {
        float[] hsv = new float[3];
        Color.colorToHSV(brand | 0xFF000000, hsv);
        float deg = hsv[0];
        if (deg >= 38f && deg <= 68f) {
            hsv[0] = deg - 8f;
            hsv[1] = Math.min(0.92f, Math.max(0.76f, hsv[1]));
            hsv[2] = 0.64f;
        } else if (deg >= 110f && deg <= 170f) {
            hsv[1] = Math.min(0.86f, Math.max(0.68f, hsv[1]));
            hsv[2] = 0.56f;
        } else {
            hsv[1] = Math.min(0.88f, Math.max(0.64f, hsv[1]));
            hsv[2] = Math.min(0.62f, Math.max(0.46f, hsv[2] * 0.72f));
        }
        return Color.HSVToColor(hsv);
    }

    private static int pickPopSwatch(int brand, float p50Lum) {
        float[] hsv = new float[3];
        Color.colorToHSV(brand | 0xFF000000, hsv);
        float deg = hsv[0], sat = hsv[1];
        if (sat < 0.22f) return POP_SWATCHES[5];
        if (deg < 22f || deg >= 340f) return p50Lum < 82f ? POP_SWATCHES[6] : POP_SWATCHES[2];
        if (deg < 65f) return POP_SWATCHES[4];
        if (deg < 165f) return p50Lum > 150f ? POP_SWATCHES[0] : POP_SWATCHES[3];
        if (deg < 208f) return POP_SWATCHES[5];
        if (deg < 252f) return p50Lum < 148f ? POP_SWATCHES[1] : POP_SWATCHES[5];
        if (deg < 305f) return POP_SWATCHES[1];
        return POP_SWATCHES[2];
    }
}
