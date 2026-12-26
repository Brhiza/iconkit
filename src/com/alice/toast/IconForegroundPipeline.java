package com.alice.toast;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * Single-pass source icon analysis and cancellable foreground pixel pipeline.
 * Separates pixel/color processing from backdrop geometry to break the IconTone <-> IconBackdrop cycle.
 */
final class IconForegroundPipeline {
    static final int FALLBACK_TINT = 0xFF8EA4C2;
    static final int CERAMIC_BOTTOM = 0xFFEFF3F8;
    static final int CHARCOAL = 0xFF171A20;

    static final int DARK_FG_NONE = 0;
    static final int DARK_FG_UNIFORM = 1;
    static final int DARK_FG_MIXED_ACCENT = 2;
    static final int DARK_FG_MIXED_MASCOT = 3;

    private static final int[] CARDINAL_DIR_X = {1, -1, 0, 0};
    private static final int[] CARDINAL_DIR_Y = {0, 0, 1, -1};
    private static final int[] OCT_DIR_X = {1, -1, 0, 0, 1, -1, 1, -1};
    private static final int[] OCT_DIR_Y = {0, 0, 1, -1, 1, 1, -1, -1};

    private static final ThreadLocal<BufferPool> BUFFERS = ThreadLocal.withInitial(BufferPool::new);
    private static final int MAX_ANALYSIS_CACHE_ENTRIES = 512;
    private static final Map<Bitmap, SourceAnalysis> ANALYSIS_CACHE = new WeakHashMap<>();

    private IconForegroundPipeline() {}

    static void clearCaches() {
        synchronized (ANALYSIS_CACHE) {
            ANALYSIS_CACHE.clear();
        }
    }

    private static final class BufferPool {
        int[] src;
        int[] dst;
        float[] lumScratch;
        int[] bfsQueue;
        int[] bfsDist;
        float[] lums = new float[24 * 24];
        float[] sats = new float[24 * 24];
        float[] hsv = new float[3];
        float[] anchorHsv = new float[3];
        long[] binWeight = new long[12];
        long[] binR = new long[12];
        long[] binG = new long[12];
        long[] binB = new long[12];

        int[] ensureSrc(int len) {
            if (src == null || src.length < len) src = new int[len];
            return src;
        }

        int[] ensureDst(int len) {
            if (dst == null || dst.length < len) dst = new int[len];
            return dst;
        }

        float[] ensureLum(int len) {
            if (lumScratch == null || lumScratch.length < len) lumScratch = new float[len];
            return lumScratch;
        }

        void ensureBfs(int len) {
            if (bfsQueue == null || bfsQueue.length < len) bfsQueue = new int[len];
            if (bfsDist == null || bfsDist.length < len) bfsDist = new int[len];
        }

        void resetBins() {
            Arrays.fill(binWeight, 0L);
            Arrays.fill(binR, 0L);
            Arrays.fill(binG, 0L);
            Arrays.fill(binB, 0L);
        }
    }

    /** Cached per-render icon statistics sampled once from the untransformed source Bitmap. */
    static final class SourceAnalysis {
        final int width, height;
        final int tintColor;
        final int[] brandPlate; // {isBrandColorPlate (0/1), topColor, bottomColor}
        final int darkClass;
        final boolean lightTone;
        final boolean lightShadow;
        final float p10, p50, p90;
        final boolean smallWhiteCutout;
        final boolean largeWhiteGraphic;
        final boolean recessDark;
        final boolean hasTonalLayers;
        final float minX, maxX, minY, maxY, optX, optY;
        final boolean hasOpticalBounds;

        SourceAnalysis(int width, int height, int tintColor, int[] brandPlate, int darkClass,
                       boolean lightTone, boolean lightShadow, float p10, float p50, float p90,
                       boolean smallWhiteCutout, boolean largeWhiteGraphic, boolean recessDark,
                       boolean hasTonalLayers, float minX, float maxX, float minY, float maxY,
                       float optX, float optY, boolean hasOpticalBounds) {
            this.width = width;
            this.height = height;
            this.tintColor = tintColor;
            this.brandPlate = brandPlate;
            this.darkClass = darkClass;
            this.lightTone = lightTone;
            this.lightShadow = lightShadow;
            this.p10 = p10;
            this.p50 = p50;
            this.p90 = p90;
            this.smallWhiteCutout = smallWhiteCutout;
            this.largeWhiteGraphic = largeWhiteGraphic;
            this.recessDark = recessDark;
            this.hasTonalLayers = hasTonalLayers;
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.optX = optX;
            this.optY = optY;
            this.hasOpticalBounds = hasOpticalBounds;
        }

        float[] opticalOffset(RectF card, float fgWidth, float fgHeight) {
            if (!hasOpticalBounds || width < 2 || height < 2 || fgWidth <= 0f || fgHeight <= 0f) {
                return new float[]{0f, 0f};
            }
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
    }

    static SourceAnalysis analyze(Bitmap source) {
        return analyzeForPipeline(source, null);
    }

    static SourceAnalysis analyzeForPipeline(Bitmap source, boolean[] srcPixelsReadyOut) {
        if (srcPixelsReadyOut != null && srcPixelsReadyOut.length > 0) srcPixelsReadyOut[0] = false;
        int[] ceramic = {0, Color.WHITE, CERAMIC_BOTTOM};
        if (source == null || source.isRecycled()) {
            return new SourceAnalysis(0, 0, FALLBACK_TINT, ceramic, DARK_FG_NONE,
                    false, false, 0f, 128f, 255f, false, false, false, false,
                    0f, 0f, 0f, 0f, 0.5f, 0.5f, false);
        }
        int width = source.getWidth(), height = source.getHeight();
        if (width <= 0 || height <= 0) {
            return new SourceAnalysis(width, height, FALLBACK_TINT, ceramic, DARK_FG_NONE,
                    false, false, 0f, 128f, 255f, false, false, false, false,
                    0f, 0f, 0f, 0f, 0.5f, 0.5f, false);
        }
        synchronized (ANALYSIS_CACHE) {
            SourceAnalysis cached = ANALYSIS_CACHE.get(source);
            if (cached != null && cached.width == width && cached.height == height) {
                return cached;
            }
        }
        BufferPool pool = BUFFERS.get();
        int len = width * height;
        int[] pixels = pool.ensureSrc(len);
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        SourceAnalysis result = analyzePixels(pixels, width, height, pool);
        synchronized (ANALYSIS_CACHE) {
            if (ANALYSIS_CACHE.size() >= MAX_ANALYSIS_CACHE_ENTRIES) {
                ANALYSIS_CACHE.clear();
            }
            ANALYSIS_CACHE.put(source, result);
        }
        if (srcPixelsReadyOut != null && srcPixelsReadyOut.length > 0) srcPixelsReadyOut[0] = true;
        return result;
    }

    private static SourceAnalysis analyzePixels(int[] pixels, int width, int height, BufferPool pool) {
        int[] ceramic = {0, Color.WHITE, CERAMIC_BOTTOM};
        pool.resetBins();
        float[] hsv = pool.hsv;
        float[] lums = pool.lums;
        float[] sats = pool.sats;

        // 24x24 pass computes tint histogram, brand-plate uniformity, tonal spread, dark & light guards.
        int grid = 24;
        int visible = 0, saturated = 0, lumCount = 0;
        int dark68 = 0, dark60 = 0, vivid = 0, white = 0, brightWhite = 0;
        double hueX = 0, hueY = 0;
        float satSum = 0, valSum = 0;

        for (int row = 0; row < grid; row++) {
            int y = Math.min(height - 1, sampleCoordinate(row, height, grid));
            int rowOff = y * width;
            for (int col = 0; col < grid; col++) {
                int x = Math.min(width - 1, sampleCoordinate(col, width, grid));
                int pixel = pixels[rowOff + x];
                if (Color.alpha(pixel) < 96) continue;
                visible++;
                float lum = luminance(pixel);
                int ch = chroma(pixel);
                Color.colorToHSV(pixel, hsv);

                lums[lumCount] = lum;
                sats[lumCount] = hsv[1];
                lumCount++;

                if (lum < 68f) dark68++;
                if (lum < 60f) dark60++;
                if (ch > 80) vivid++;
                if (lum > 200f && ch < 55) white++;
                if (lum > 205f && ch < 50) brightWhite++;

                if (hsv[1] >= .42f && hsv[2] >= .35f) {
                    saturated++;
                    double angle = Math.toRadians(hsv[0]);
                    hueX += Math.cos(angle);
                    hueY += Math.sin(angle);
                    satSum += hsv[1];
                    valSum += hsv[2];
                }

                // Tint bin accumulation (12x12 equivalent weight across odd/even cells stays balanced).
                if ((row & 1) == 0 && (col & 1) == 0) {
                    if (!((lum > 220f && ch < 45) || (lum < 32f && ch < 30)) && ch >= 28) {
                        int bin = ((int) (hsv[0] / 30f)) % 12;
                        if (bin < 0) bin = 0;
                        long w = ((long) ch * ch) / 64L + ch;
                        pool.binWeight[bin] += w;
                        pool.binR[bin] += (long) Color.red(pixel) * w;
                        pool.binG[bin] += (long) Color.green(pixel) * w;
                        pool.binB[bin] += (long) Color.blue(pixel) * w;
                    }
                }
            }
        }

        // Dominant tint from 12-bin histogram
        int best = -1;
        long peakWeight = 0;
        for (int i = 0; i < 12; i++) {
            if (pool.binWeight[i] > peakWeight) {
                peakWeight = pool.binWeight[i];
                best = i;
            }
        }
        int tintColor = FALLBACK_TINT;
        if (best >= 0 && peakWeight > 0) {
            long sumR = pool.binR[best], sumG = pool.binG[best], sumB = pool.binB[best], totalW = peakWeight;
            int prev = (best + 11) % 12;
            int next = (best + 1) % 12;
            double neighborFloor = peakWeight * 0.35;
            if (pool.binWeight[prev] >= neighborFloor) {
                sumR += pool.binR[prev]; sumG += pool.binG[prev]; sumB += pool.binB[prev]; totalW += pool.binWeight[prev];
            }
            if (pool.binWeight[next] >= neighborFloor) {
                sumR += pool.binR[next]; sumG += pool.binG[next]; sumB += pool.binB[next]; totalW += pool.binWeight[next];
            }
            int avgR = (int) (sumR / totalW), avgG = (int) (sumG / totalW), avgB = (int) (sumB / totalW);
            int max = Math.max(avgR, Math.max(avgG, avgB));
            int min = Math.min(avgR, Math.min(avgG, avgB));
            if (max - min >= 18) tintColor = Color.rgb(avgR, avgG, avgB);
        }

        // Brand plate classification
        int[] brandPlate = ceramic;
        double concentration = saturated > 0 ? Math.hypot(hueX, hueY) / saturated : 0;
        boolean singleHue = saturated >= visible * .48f && concentration >= .88;
        boolean tightGradient = saturated >= visible * .82f && concentration >= .82;
        if (visible >= 20 && saturated >= 20 && (singleHue || tightGradient)) {
            float hue = (float) ((Math.toDegrees(Math.atan2(hueY, hueX)) + 360) % 360);
            boolean yellow = hue >= 38f && hue <= 68f;
            hsv[0] = hue;
            hsv[1] = Math.min(1f, satSum / saturated * 1.10f);
            hsv[2] = Math.min(yellow ? .88f : .85f, Math.max(.60f, valSum / saturated));
            int base = Color.HSVToColor(hsv);
            brandPlate = new int[]{1, mixRgb(base, Color.WHITE, .10f, 255), mixRgb(base, 0xFF081527, .24f, 255)};
        }

        // Tonal percentiles + dark/light guards
        float p10 = 0f, p25 = 0f, p50 = 128f, p75 = 255f, p85 = 255f, p90 = 255f, sat50 = 0f;
        int darkClass = DARK_FG_NONE;
        boolean lightTone = false, lightShadow = false;
        if (lumCount > 0) {
            Arrays.sort(lums, 0, lumCount);
            Arrays.sort(sats, 0, lumCount);
            p10 = lums[(int) (lumCount * .10f)];
            p25 = lums[(int) (lumCount * .25f)];
            p50 = lums[lumCount / 2];
            p75 = lums[(int) (lumCount * .75f)];
            p85 = lums[(int) (lumCount * .85f)];
            p90 = lums[(int) (lumCount * .90f)];
            sat50 = sats[lumCount / 2];

            float darkFrac = dark60 / (float) lumCount;
            float whiteFrac = brightWhite / (float) lumCount;
            if (p50 < 116f && p85 < 142f && whiteFrac < .10f) darkClass = DARK_FG_UNIFORM;
            else if (p50 < 88f && darkFrac >= .40f) {
                darkClass = whiteFrac >= .08f ? DARK_FG_MIXED_MASCOT : DARK_FG_MIXED_ACCENT;
            }
            lightTone = p50 >= 200f && p25 >= 170f && sat50 < .24f;
            lightShadow = lightTone || p50 >= 190f || (p75 >= 225f && sat50 < .30f);
        }

        boolean smallWhiteCutout = white > 0 && white <= visible * .16f && vivid >= visible * .32f;
        boolean largeWhiteGraphic = !smallWhiteCutout && white > visible * .16f && white <= visible * .42f && vivid >= visible * .35f;
        boolean recessDark = !smallWhiteCutout && dark68 > 0 && dark68 <= visible * .28f && p50 >= 96f;
        boolean hasTonalLayers = (p90 - p10) >= 42f;

        // 32x32 alpha center-of-mass pass for optical centering (zero JNI getPixel calls)
        int og = 32;
        float minX = 1f, maxX = 0f, minY = 1f, maxY = 0f;
        double sumAlpha = 0d, sumX = 0d, sumY = 0d;
        for (int row = 0; row < og; row++) {
            int y = Math.min(height - 1, sampleCoordinate(row, height, og));
            int rowOff = y * width;
            float ny = (y + 0.5f) / height;
            for (int col = 0; col < og; col++) {
                int x = Math.min(width - 1, sampleCoordinate(col, width, og));
                int alpha = Color.alpha(pixels[rowOff + x]);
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
        boolean hasOpt = sumAlpha > 0d && minX <= maxX && minY <= maxY;
        float optX = hasOpt ? (0.5f * (minX + maxX) + 0.72f * ((float) (sumX / sumAlpha) - 0.5f * (minX + maxX))) : 0.5f;
        float optY = hasOpt ? (0.5f * (minY + maxY) + 0.55f * ((float) (sumY / sumAlpha) - 0.5f * (minY + maxY))) : 0.5f;

        return new SourceAnalysis(width, height, tintColor, brandPlate, darkClass,
                lightTone, lightShadow, p10, p50, p90,
                smallWhiteCutout, largeWhiteGraphic, recessDark, hasTonalLayers,
                minX, maxX, minY, maxY, optX, optY, hasOpt);
    }

    static int extractTintColor(Bitmap source) {
        return analyze(source).tintColor;
    }

    static int[] analyzeBrandPlate(Bitmap source) {
        return analyze(source).brandPlate;
    }

    static int sampleCoordinate(int index, int length, int grid) {
        return (int) ((index + .5f) * length / grid);
    }

    static float luminance(int pixel) {
        return .2126f * Color.red(pixel) + .7152f * Color.green(pixel) + .0722f * Color.blue(pixel);
    }

    static int chroma(int pixel) {
        int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    static float smoothStep(float low, float high, float value) {
        float t = Math.max(0f, Math.min(1f, (value - low) / (high - low)));
        return t * t * (3f - 2f * t);
    }

    static int limit(int n, int lo, int hi) {
        return Math.max(lo, Math.min(hi, n));
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    static int mixRgb(int baseColor, int tintColor, float ratio, int alpha) {
        int r = Math.round(Color.red(baseColor) * (1f - ratio) + Color.red(tintColor) * ratio);
        int g = Math.round(Color.green(baseColor) * (1f - ratio) + Color.green(tintColor) * ratio);
        int b = Math.round(Color.blue(baseColor) * (1f - ratio) + Color.blue(tintColor) * ratio);
        return Color.argb(alpha, r, g, b);
    }

    static int mixArgb(int c1, int c2, float ratio) {
        int a = Math.round(Color.alpha(c1) * (1f - ratio) + Color.alpha(c2) * ratio);
        int r = Math.round(Color.red(c1) * (1f - ratio) + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * (1f - ratio) + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * (1f - ratio) + Color.blue(c2) * ratio);
        return Color.argb(limit(a, 0, 255), limit(r, 0, 255), limit(g, 0, 255), limit(b, 0, 255));
    }

    static float[] lightVector(int angleDeg) {
        double rad = Math.toRadians(angleDeg);
        return new float[]{(float) Math.sin(rad), (float) -Math.cos(rad)};
    }

    static int boostGlowColor(int rawTint) {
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

    private static boolean isCancelled(BooleanSupplier cancelled, int row) {
        return cancelled != null && (row & 15) == 0 && cancelled.getAsBoolean();
    }

    static Bitmap processForeground(Bitmap source, SourceAnalysis analysis, int fgStyle,
                                    boolean isDarkPlate, boolean lightTone, IconTone toneCfg,
                                    int lightAngle, BooleanSupplier cancelled) {
        return processForeground(source, analysis, fgStyle, isDarkPlate, lightTone, toneCfg,
                lightAngle, cancelled, false);
    }

    static Bitmap processForeground(Bitmap source, SourceAnalysis analysis, int fgStyle,
                                    boolean isDarkPlate, boolean lightTone, IconTone toneCfg,
                                    int lightAngle, BooleanSupplier cancelled, boolean srcPixelsReady) {
        return processForeground(source, analysis, fgStyle, isDarkPlate, lightTone, toneCfg,
                lightAngle, analysis != null ? analysis.tintColor : FALLBACK_TINT, cancelled, srcPixelsReady);
    }

    static Bitmap processForeground(Bitmap source, SourceAnalysis analysis, int fgStyle,
                                    boolean isDarkPlate, boolean lightTone, IconTone toneCfg,
                                    int lightAngle, int resolvedBrandTint,
                                    BooleanSupplier cancelled, boolean srcPixelsReady) {
        return processForeground(source, analysis, fgStyle, isDarkPlate, lightTone, toneCfg,
                lightAngle, resolvedBrandTint, false, cancelled, srcPixelsReady);
    }

    static Bitmap processForeground(Bitmap source, SourceAnalysis analysis, int fgStyle,
                                    boolean isDarkPlate, boolean lightTone, IconTone toneCfg,
                                    int lightAngle, int resolvedBrandTint, boolean isLightPlate,
                                    BooleanSupplier cancelled, boolean srcPixelsReady) {
        if (source == null || source.isRecycled()) return source;
        if (cancelled != null && cancelled.getAsBoolean()) return null;

        int width = source.getWidth(), height = source.getHeight();
        boolean darkBranch = isDarkPlate && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO);
        boolean doDarkLift = darkBranch && analysis.darkClass != DARK_FG_NONE;
        boolean doLightTone = !darkBranch && lightTone;
        boolean isOutlineStyle = fgStyle == IconTone.FG_OUTLINE_BRAND
                || fgStyle == IconTone.FG_OUTLINE_WHITE
                || fgStyle == IconTone.FG_OUTLINE_CUSTOM;
        boolean isCraftStyle = fgStyle >= IconTone.FG_INK_OUTLINE && fgStyle <= IconTone.MAX_FG_STYLE;
        boolean doFgStyle = !darkBranch && !lightTone && fgStyle > IconTone.FG_ORIGINAL
                && (!isOutlineStyle || (width >= 4 && height >= 4))
                && (!isCraftStyle || (width >= 3 && height >= 3));
        boolean doHarmony = toneCfg.colorHarmony > IconTone.HARMONY_NONE && toneCfg.colorHarmonyStrength > 0
                && (fgStyle == IconTone.FG_ORIGINAL || fgStyle == IconTone.FG_AUTO
                || fgStyle == IconTone.FG_TINTED_GLASS || fgStyle == IconTone.FG_DEBOSSED
                || fgStyle == IconTone.FG_INK_OUTLINE);
        boolean doEmboss = toneCfg.fgEmboss > 0 && fgStyle < IconTone.FG_LINE_NEON && width >= 3 && height >= 3;
        if (!doDarkLift && !doLightTone && !doFgStyle && !doHarmony && !doEmboss) {
            return source;
        }

        int len = width * height;
        BufferPool pool = BUFFERS.get();
        int[] srcPixels;
        if (srcPixelsReady && pool.src != null && pool.src.length >= len) {
            srcPixels = pool.src;
        } else {
            srcPixels = pool.ensureSrc(len);
            source.getPixels(srcPixels, 0, width, 0, 0, width, height);
        }
        int[] cur = srcPixels;
        int[] alt = pool.ensureDst(len);
        boolean modified = false;

        if (doDarkLift) {
            if (!liftDarkPixels(cur, alt, len, analysis, cancelled)) return null;
            int[] swap = cur; cur = alt; alt = swap;
            modified = true;
        } else if (doLightTone) {
            if (!toneLightPixels(cur, alt, len, pool.hsv, cancelled)) return null;
            int[] swap = cur; cur = alt; alt = swap;
            modified = true;
        } else if (doFgStyle) {
            if (isOutlineStyle) {
                if (!extractWireframePixels(cur, alt, width, height, fgStyle,
                        toneCfg.fgTint, toneCfg.fgCustomColor, pool.hsv, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_INK_OUTLINE) {
                if (!applyInkOutlinePixels(cur, alt, width, height, toneCfg.fgTint, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_METAL_RELIEF) {
                if (!applyMetalReliefPixels(cur, alt, width, height, toneCfg.fgCustomColor,
                        toneCfg.fgSecondaryColor, lightAngle, toneCfg.fgTint, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_DEBOSSED) {
                if (!applyDebossedPixels(cur, alt, width, height, lightAngle, toneCfg.fgTint, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_PHOSPHOR) {
                if (!applyPhosphorPixels(cur, alt, width, height, analysis, toneCfg.fgTint, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_LINE_NEON) {
                int neonHint = toneCfg.brandHint != 0 ? toneCfg.brandHint : resolvedBrandTint;
                if (!applyLineNeonPixels(cur, alt, width, height, neonHint, toneCfg, isLightPlate, lightAngle, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_DUOTONE_REMAP) {
                if (!applyDuotoneRemapPixels(cur, alt, width, height,
                        toneCfg.fgSecondaryColor, toneCfg.fgCustomColor, toneCfg.fgTint, toneCfg.fgEmboss, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_METAL_REMAP) {
                if (!applyMetalRemapPixels(cur, alt, width, height,
                        toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, toneCfg.fgTint, toneCfg.fgEmboss, lightAngle, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_ACCENT_REMAP) {
                if (!applyAccentRemapPixels(cur, alt, width, height,
                        toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, toneCfg.fgTint, toneCfg.fgEmboss, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_STICKER_BORDER) {
                if (!applyStickerBorderPixels(cur, alt, width, height, toneCfg, lightAngle, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else if (fgStyle == IconTone.FG_DOT_MATRIX) {
                if (!applyDotMatrixPixels(cur, alt, width, height, toneCfg, pool, cancelled)) return null;
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            } else {
                if (!transformPixels(cur, alt, width, height, analysis, fgStyle,
                        toneCfg.fgTint, toneCfg.fgCustomColor, toneCfg.fgSecondaryColor, lightAngle, cancelled)) {
                    return null;
                }
                int[] swap = cur; cur = alt; alt = swap;
                modified = true;
            }
        }

        if (doHarmony) {
            if (!applyColorHarmonyPixels(cur, alt, len, toneCfg.colorHarmony,
                    toneCfg.colorHarmonyStrength, toneCfg.fgCustomColor, pool, cancelled)) return null;
            int[] swap = cur; cur = alt; alt = swap;
            modified = true;
        }

        if (doEmboss) {
            if (!applyEmbossPixels(cur, alt, width, height, toneCfg.fgEmboss, lightAngle, cancelled)) return null;
            int[] swap = cur; cur = alt; alt = swap;
            modified = true;
        }

        if (!modified) return source;
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(cur, 0, width, 0, 0, width, height);
        return result;
    }

    static Bitmap transformForeground(Bitmap source, int effFgStyle, int fgTint, int fgCustomColor,
                                      int fgSecondaryColor, int lightAngle) {
        if (effFgStyle <= IconTone.FG_ORIGINAL || source == null || source.isRecycled()) return source;
        SourceAnalysis analysis = analyze(source);
        IconTone cfg = new IconTone(0, 0, 100, 0, IconTone.DEFAULT_SCALE, false, false,
                effFgStyle, fgCustomColor, IconTone.DEFAULT_FG_OPACITY, fgTint,
                0, 0, IconTone.FG_SHADOW_AUTO, lightAngle,
                fgSecondaryColor, IconTone.HARMONY_NONE, 0);
        Bitmap out = processForeground(source, analysis, effFgStyle, false, false, cfg, lightAngle, null);
        return out == null ? source : out;
    }

    private static boolean transformPixels(int[] srcPixels, int[] outPixels, int width, int height,
                                           SourceAnalysis analysis, int effFgStyle, int fgTint,
                                           int fgCustomColor, int fgSecondaryColor, int lightAngle,
                                           BooleanSupplier cancelled) {
        float tintFactor = limit(fgTint, 0, 100) / 100f;
        float[] lv = lightVector(lightAngle);
        float gradDenom = Math.max(1f, (Math.abs(lv[0]) * width + Math.abs(lv[1]) * height));
        float span = Math.max(1f, analysis.p90 - analysis.p10);
        float darkHigh = Math.min(72f, analysis.p50 - 28f);
        float darkLow = Math.max(8f, darkHigh - 44f);
        int seamStep = Math.max(1, Math.round(Math.min(width, height) * 0.008f));
        float depth = 1f - 0.55f * tintFactor;
        int baseCustom = withAlpha(fgCustomColor, 255);
        int baseSecondary = withAlpha(fgSecondaryColor, 255);

        for (int y = 0, index = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            float sheen = y / (float) Math.max(1, height - 1);
            int tintPearl = Color.rgb(242 - Math.round(sheen * 15), 249 - Math.round(sheen * 10), 255);
            for (int x = 0; x < width; x++, index++) {
                int pixel = srcPixels[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    outPixels[index] = 0;
                    continue;
                }
                if (effFgStyle == IconTone.FG_TINTED_GLASS) {
                    float mixRatio = .14f + .72f * tintFactor;
                    float alphaScale = .76f + .20f * tintFactor;
                    outPixels[index] = mixRgb(tintPearl, pixel, mixRatio, Math.round(alpha * alphaScale));
                    continue;
                }
                float lightness = luminance(pixel);
                float tone = analysis.hasTonalLayers
                        ? Math.max(0f, Math.min(1f, (lightness - analysis.p10) / span))
                        : smoothStep(35f, 230f, lightness);
                if (analysis.largeWhiteGraphic) {
                    tone = 0.18f + 0.82f * tone;
                }
                float cutout = 1f;
                if (analysis.recessDark) {
                    float darkCut = 1f - smoothStep(darkLow, Math.max(darkLow + 20f, darkHigh), lightness);
                    cutout *= 1f - .88f * darkCut;
                }
                if (analysis.smallWhiteCutout) {
                    int minChannel = Math.min(Color.red(pixel), Math.min(Color.green(pixel), Color.blue(pixel)));
                    float whiteMark = smoothStep(175f, 238f, minChannel);
                    cutout *= 1f - .82f * whiteMark;
                }
                if (alpha >= 160) {
                    float maxJump = 0f;
                    int r0 = Color.red(pixel), g0 = Color.green(pixel), b0 = Color.blue(pixel);
                    for (int sd = 0; sd < 4; sd++) {
                        int nx = x + CARDINAL_DIR_X[sd] * seamStep;
                        int ny = y + CARDINAL_DIR_Y[sd] * seamStep;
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
                        cutout *= 1f - (analysis.largeWhiteGraphic ? (0.68f * depth + 0.22f) : (0.58f * depth + 0.18f)) * seam;
                    }
                }
                cutout = Math.max(.06f, Math.min(1f, cutout));
                if (effFgStyle == IconTone.FG_DUOTONE) {
                    float gx = (x - width * 0.5f) * (-lv[0]);
                    float gy = (y - height * 0.5f) * (-lv[1]);
                    float g = Math.max(0f, Math.min(1f, 0.5f + (gx + gy) / gradDenom));
                    int baseGrad = mixArgb(baseCustom, baseSecondary, g);
                    float bodyOp = analysis.hasTonalLayers ? (0.90f + 0.10f * tone) : 1f;
                    int shaded = tone < 0.5f
                            ? mixRgb(baseGrad, 0x0A1220, (0.5f - tone) * 0.52f * depth, 255)
                            : mixRgb(baseGrad, Color.WHITE, (tone - 0.5f) * 0.60f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_CUSTOM) {
                    float bodyOp = analysis.hasTonalLayers ? (0.90f + 0.10f * tone) : 1f;
                    int shaded = tone < 0.5f
                            ? mixRgb(baseCustom, 0x0A1220, (0.5f - tone) * 0.62f * depth, 255)
                            : mixRgb(baseCustom, Color.WHITE, (tone - 0.5f) * 0.68f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_CHARCOAL) {
                    float bodyOp = analysis.hasTonalLayers ? (0.90f + 0.10f * (1f - tone)) : 1f;
                    int shaded = mixRgb(CHARCOAL, 0x6A768C, tone * 0.88f * depth, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else if (effFgStyle == IconTone.FG_MONO_WHITE) {
                    float bodyOp = analysis.hasTonalLayers ? (0.68f + 0.32f * tone) : 1f;
                    float whiteMix = Math.max(0f, Math.min(1f, 1f - (1f - tone) * 0.72f * depth));
                    int shaded = mixRgb(0xC8D6E8, Color.WHITE, whiteMix, 255);
                    outPixels[index] = withAlpha(shaded, Math.round(alpha * bodyOp * cutout));
                } else {
                    float baseOp = .76f + .20f * tintFactor;
                    float bodyOp = analysis.hasTonalLayers ? (baseOp + (1f - baseOp) * smoothStep(0f, 1f, tone)) : 1f;
                    float spread = .5f + tintFactor;
                    int pearl = limit(Math.round(255 - (44 * (1f - tone) + 8 * sheen) * spread), 184, 255);
                    outPixels[index] = Color.argb(Math.round(alpha * bodyOp * cutout), pearl,
                            Math.min(255, pearl + 3), Math.min(255, pearl + 7));
                }
            }
        }
        return true;
    }

    private static boolean liftDarkPixels(int[] src, int[] dst, int len, SourceAnalysis analysis,
                                          BooleanSupplier cancelled) {
        BufferPool pool = BUFFERS.get();
        float[] hsv = pool.hsv;
        if (analysis.darkClass == DARK_FG_MIXED_MASCOT) {
            for (int i = 0; i < len; i++) {
                if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
                int pixel = src[i];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[i] = 0;
                    continue;
                }
                float lum = luminance(pixel);
                if (lum < 44f) {
                    Color.colorToHSV(pixel, hsv);
                    if (hsv[1] < .36f) {
                        float w = 1f - smoothStep(18f, 44f, lum);
                        if (w > .01f) {
                            dst[i] = mixRgb(pixel, 0xFF28303E, .18f * w, alpha);
                            continue;
                        }
                    }
                }
                dst[i] = pixel;
            }
            return true;
        }
        boolean mixedDark = analysis.darkClass == DARK_FG_MIXED_ACCENT;
        float lift = Math.max(.26f, Math.min(.78f, (168f - analysis.p50) / Math.max(1f, 255f - analysis.p50)));
        float silverLift = Math.min(.88f, lift + .22f);
        for (int i = 0; i < len; i++) {
            if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) {
                dst[i] = 0;
                continue;
            }
            float w = mixedDark ? (1f - smoothStep(48f, 132f, luminance(pixel))) : 1f;
            if (w <= .01f) {
                dst[i] = pixel;
                continue;
            }
            Color.colorToHSV(pixel, hsv);
            float silverW = 1f - smoothStep(.22f, .50f, hsv[1]);
            int silverColor = mixRgb(pixel, 0xFFE2ECF8, silverLift * w, alpha);
            int hueColor = pixel;
            if (hsv[2] < .96f) {
                hsv[2] = Math.min(.96f, hsv[2] + (1f - hsv[2]) * lift * w);
                hsv[1] = Math.min(1f, hsv[1] * (1f - .10f * w));
                hueColor = withAlpha(Color.HSVToColor(hsv), alpha);
            }
            dst[i] = mixRgb(hueColor, silverColor, silverW, alpha);
        }
        return true;
    }

    private static boolean toneLightPixels(int[] src, int[] dst, int len, float[] hsv,
                                           BooleanSupplier cancelled) {
        for (int i = 0; i < len; i++) {
            if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) {
                dst[i] = 0;
                continue;
            }
            float lum = luminance(pixel);
            if (lum > 150f) {
                Color.colorToHSV(pixel, hsv);
                if (hsv[1] < .30f) {
                    float toneRatio = Math.max(.35f, Math.min(.72f, (lum - 140f) / 115f));
                    dst[i] = mixRgb(pixel, 0xFF3E4C63, toneRatio, alpha);
                    continue;
                }
            }
            dst[i] = pixel;
        }
        return true;
    }

    private static boolean extractWireframePixels(int[] src, int[] dst, int width, int height,
                                                  int fgStyle, int fgTint, int fgCustomColor,
                                                  float[] hsv, BooleanSupplier cancelled) {
        float tintFactor = limit(fgTint, 0, 100) / 100f;
        int radius = Math.max(1, Math.min(6, Math.round(Math.min(width, height) * (0.013f + 0.020f * tintFactor))));
        int diag = Math.max(1, Math.round(radius * 0.71f));
        for (int y = 0, index = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            for (int x = 0; x < width; x++, index++) {
                int pixel = src[index];
                int alpha = Color.alpha(pixel);
                if (alpha < 20) {
                    dst[index] = 0;
                    continue;
                }
                int maxAlphaDiff = 0;
                float maxColorDiff = 0f;
                int r0 = Color.red(pixel), g0 = Color.green(pixel), b0 = Color.blue(pixel);
                for (int d = 0; d < 8; d++) {
                    int step = d < 4 ? radius : diag;
                    int nx = x + OCT_DIR_X[d] * step;
                    int ny = y + OCT_DIR_Y[d] * step;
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
                if (edge <= 0.04f) {
                    dst[index] = 0;
                    continue;
                }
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
        return true;
    }

    private static boolean applyEmbossPixels(int[] src, int[] dst, int width, int height,
                                             int fgEmboss, int lightAngle, BooleanSupplier cancelled) {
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
            if (isCancelled(cancelled, y)) return false;
            int yPos = limit(y + dy, 0, height - 1) * width;
            int yNeg = limit(y - dy, 0, height - 1) * width;
            for (int x = 0; x < width; x++, index++) {
                int pixel = src[index];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[index] = 0;
                    continue;
                }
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
        return true;
    }

    private static boolean applyColorHarmonyPixels(int[] src, int[] dst, int len, int mode,
                                                   int strengthPct, int anchorColor, BufferPool pool,
                                                   BooleanSupplier cancelled) {
        float s = limit(strengthPct, 0, 100) / 100f;
        float[] hsv = pool.hsv;
        float[] anchorHsv = pool.anchorHsv;
        if (mode == IconTone.HARMONY_WALLPAPER) {
            Color.colorToHSV(withAlpha(anchorColor, 255), anchorHsv);
        }
        for (int i = 0; i < len; i++) {
            if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) {
                dst[i] = 0;
                continue;
            }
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
        return true;
    }

    private static boolean applyInkOutlinePixels(int[] src, int[] dst, int width, int height,
                                                 int fgTint, BooleanSupplier cancelled) {
        float t = limit(fgTint, 0, 100) / 100f;
        int radius = Math.max(1, Math.min(6, Math.round(Math.min(width, height) * (0.014f + 0.022f * t))));
        int rSq = radius * radius;
        float aaBand = Math.max(0.9f, radius * 0.30f);
        float maxDist = radius + aaBand;
        int inkRgb = 0x111318;
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            int y0 = Math.max(0, y - radius - 1);
            int y1 = Math.min(height - 1, y + radius + 1);
            for (int x = 0; x < width; x++, idx++) {
                int pixel = src[idx];
                int alpha = Color.alpha(pixel);
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                int fgOut = 0;
                if (alpha > 0) {
                    float mean = (r + g + b) / 3f;
                    float rf = mean + (r - mean) * 1.16f;
                    float gf = mean + (g - mean) * 1.16f;
                    float bf = mean + (b - mean) * 1.16f;
                    float lum = 0.2126f * rf + 0.7152f * gf + 0.0722f * bf;
                    float chr = Math.max(rf, Math.max(gf, bf)) - Math.min(rf, Math.min(gf, bf));
                    float lift = (1f - smoothStep(45f, 120f, lum)) * (1f - smoothStep(35f, 95f, chr)) * 0.32f;
                    rf = rf * (1f - lift) + 236f * lift;
                    gf = gf * (1f - lift) + 240f * lift;
                    bf = bf * (1f - lift) + 250f * lift;
                    fgOut = Color.argb(alpha, limit(Math.round(rf), 0, 255),
                            limit(Math.round(gf), 0, 255), limit(Math.round(bf), 0, 255));
                }
                if (alpha >= 245) {
                    dst[idx] = fgOut;
                    continue;
                }
                int x0 = Math.max(0, x - radius - 1);
                int x1 = Math.min(width - 1, x + radius + 1);
                int minD2 = (radius + 2) * (radius + 2);
                boolean hitInside = false;
                for (int ny = y0; ny <= y1 && !hitInside; ny++) {
                    int dy = ny - y;
                    int dy2 = dy * dy;
                    int row = ny * width;
                    for (int nx = x0; nx <= x1; nx++) {
                        int nA = Color.alpha(src[row + nx]);
                        if (nA < 48) continue;
                        int dx = nx - x;
                        int d2 = dx * dx + dy2;
                        if (d2 < minD2) {
                            minD2 = d2;
                            if (d2 <= rSq - radius) {
                                hitInside = true;
                                break;
                            }
                        }
                    }
                }
                float dist = (float) Math.sqrt(minD2);
                float outlineCoverage = dist <= radius ? 1f : (dist >= maxDist ? 0f : (1f - smoothStep(radius, maxDist, dist)));
                int outA = limit(Math.round(outlineCoverage * 255f), 0, 255);
                if (alpha == 0) {
                    dst[idx] = withAlpha(inkRgb, outA);
                } else if (outA == 0) {
                    dst[idx] = fgOut;
                } else {
                    float sa = alpha / 255f;
                    float da = outA / 255f;
                    float finalA = sa + da * (1f - sa);
                    int mr = Math.round((Color.red(fgOut) * sa + 0x11 * da * (1f - sa)) / finalA);
                    int mg = Math.round((Color.green(fgOut) * sa + 0x13 * da * (1f - sa)) / finalA);
                    int mb = Math.round((Color.blue(fgOut) * sa + 0x18 * da * (1f - sa)) / finalA);
                    dst[idx] = Color.argb(limit(Math.round(finalA * 255f), 0, 255),
                            limit(mr, 0, 255), limit(mg, 0, 255), limit(mb, 0, 255));
                }
            }
        }
        return true;
    }

    private static boolean applyMetalReliefPixels(int[] src, int[] dst, int width, int height,
                                                    int fgCustomColor, int fgSecondaryColor, int lightAngle,
                                                    int fgTint, BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        float[] lumBuf = pool.ensureLum(len);
        for (int i = 0; i < len; i++) {
            int p = src[i];
            lumBuf[i] = Color.alpha(p) == 0 ? 0f : luminance(p) / 255f;
        }
        float[] lv = lightVector(lightAngle);
        float lx = -lv[0] * 0.75f, ly = -lv[1] * 0.75f, lz = 0.66f;
        float nlenL = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= nlenL; ly /= nlenL; lz /= nlenL;
        float hx = lx, hy = ly, hz = lz + 1f;
        float hlen = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
        hx /= hlen; hy /= hlen; hz /= hlen;

        int cHi = withAlpha(fgCustomColor, 255);
        int cLo = withAlpha(fgSecondaryColor, 255);
        int stop0 = mixRgb(cLo, 0xFF140C04, 0.42f, 255);
        int stop1 = cLo;
        int stop2 = mixRgb(cLo, cHi, 0.56f, 255);
        int stop3 = cHi;
        int stop4 = mixRgb(cHi, 0xFFFFFBEA, 0.74f, 255);

        int blurStep = Math.max(2, Math.round(Math.min(width, height) * 0.022f));
        float reliefGain = 1.6f + 1.4f * (limit(fgTint, 0, 100) / 100f);

        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            int ym = Math.max(0, y - 1) * width;
            int yp = Math.min(height - 1, y + 1) * width;
            int ybM = Math.max(0, y - blurStep) * width;
            int ybP = Math.min(height - 1, y + blurStep) * width;
            float nyNorm = y / (float) Math.max(1, height - 1);
            for (int x = 0; x < width; x++, idx++) {
                int pixel = src[idx];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[idx] = 0;
                    continue;
                }
                int xm = Math.max(0, x - 1);
                int xp = Math.min(width - 1, x + 1);
                int xbM = Math.max(0, x - blurStep);
                int xbP = Math.min(width - 1, x + blurStep);

                float aX0 = Color.alpha(src[y * width + xm]) / 255f;
                float aX1 = Color.alpha(src[y * width + xp]) / 255f;
                float aY0 = Color.alpha(src[ym + x]) / 255f;
                float aY1 = Color.alpha(src[yp + x]) / 255f;

                float lum = lumBuf[idx];
                float hX0 = aX0 * 0.58f + lumBuf[y * width + xm] * aX0 * 0.42f;
                float hX1 = aX1 * 0.58f + lumBuf[y * width + xp] * aX1 * 0.42f;
                float hY0 = aY0 * 0.58f + lumBuf[ym + x] * aY0 * 0.42f;
                float hY1 = aY1 * 0.58f + lumBuf[yp + x] * aY1 * 0.42f;

                float nx = -(hX1 - hX0) * reliefGain;
                float ny = -(hY1 - hY0) * reliefGain;
                float nz = 1f;
                float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                nx /= nLen; ny /= nLen; nz /= nLen;

                float diff = Math.max(0f, Math.min(1f, nx * lx + ny * ly + nz * lz));
                float specBase = Math.max(0f, Math.min(1f, nx * hx + ny * hy + nz * hz));
                float spec = specBase * specBase;
                spec = spec * spec;
                spec = spec * spec * spec;

                float nxNorm = x / (float) Math.max(1, width - 1);
                float diag = Math.max(0f, Math.min(1f, (nxNorm * 0.62f + nyNorm * 0.38f - 0.12f) / 0.76f));
                float aniso = 0.50f + 0.34f * (float) Math.cos((diag - 0.28f) * Math.PI * 2.1);

                float localAvg = (lumBuf[ybM + x] + lumBuf[ybP + x] + lumBuf[y * width + xbM] + lumBuf[y * width + xbP]) * 0.25f;
                float chr = chroma(pixel) / 255f;
                float darkAccent = (1f - smoothStep(0.28f, 0.72f, lum)) * (0.55f + 0.45f * chr);
                float detail = Math.max(0f, Math.min(1f, lum + (lum - localAvg) * 0.92f - darkAccent * 0.30f));

                float tone = Math.max(0f, Math.min(1f, 0.12f + 0.38f * detail + 0.25f * diff + 0.24f * aniso + 0.38f * spec));
                int metal;
                if (tone < 0.22f) {
                    metal = mixRgb(stop0, stop1, tone / 0.22f, alpha);
                } else if (tone < 0.50f) {
                    metal = mixRgb(stop1, stop2, (tone - 0.22f) / 0.28f, alpha);
                } else if (tone < 0.80f) {
                    metal = mixRgb(stop2, stop3, (tone - 0.50f) / 0.30f, alpha);
                } else {
                    metal = mixRgb(stop3, stop4, (tone - 0.80f) / 0.20f, alpha);
                }
                dst[idx] = metal;
            }
        }
        return true;
    }

    private static boolean applyDebossedPixels(int[] src, int[] dst, int width, int height,
                                               int lightAngle, int fgTint, BooleanSupplier cancelled) {
        float[] lv = lightVector(lightAngle);
        int dx = Math.round(lv[0]);
        int dy = Math.round(lv[1]);
        if (dx == 0 && dy == 0) {
            dx = -1;
            dy = -1;
        }
        float strength = 0.45f + 0.55f * (limit(fgTint, 0, 100) / 100f);
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            int yUp = limit(y + dy, 0, height - 1) * width;
            int yDn = limit(y - dy, 0, height - 1) * width;
            for (int x = 0; x < width; x++, idx++) {
                int pixel = src[idx];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[idx] = 0;
                    continue;
                }
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;
                float chr = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
                float anchor = smoothStep(160f, 225f, lum) * smoothStep(55f, 130f, chr);
                float mean = (r + g + b) / 3f;
                float rf = (mean + (r - mean) * (1f + 0.14f * anchor)) * (1f - 0.10f * anchor);
                float gf = (mean + (g - mean) * (1f + 0.14f * anchor)) * (1f - 0.10f * anchor);
                float bf = (mean + (b - mean) * (1f + 0.14f * anchor)) * (1f - 0.10f * anchor);

                int xUp = limit(x + dx, 0, width - 1);
                int xDn = limit(x - dx, 0, width - 1);
                int aUp = Color.alpha(src[yUp + xUp]);
                int aDn = Color.alpha(src[yDn + xDn]);
                if (aUp < 40 && aDn >= 40) {
                    // Inner top edge shadowed slightly (debossed into porcelain/cream plate)
                    float s = 0.16f * strength;
                    rf = rf * (1f - s) + 38f * s;
                    gf = gf * (1f - s) + 34f * s;
                    bf = bf * (1f - s) + 28f * s;
                } else if (aDn < 40 && aUp >= 40) {
                    // Inner bottom edge softly lifted
                    float s = 0.12f * strength;
                    rf = rf + (255f - rf) * s;
                    gf = gf + (255f - gf) * s;
                    bf = bf + (255f - bf) * s;
                }
                dst[idx] = Color.argb(alpha, limit(Math.round(rf), 0, 255),
                        limit(Math.round(gf), 0, 255), limit(Math.round(bf), 0, 255));
            }
        }
        return true;
    }

    private static boolean applyPhosphorPixels(int[] src, int[] dst, int width, int height,
                                               SourceAnalysis analysis, int fgTint, BooleanSupplier cancelled) {
        if (analysis.darkClass != DARK_FG_NONE) {
            if (!liftDarkPixels(src, dst, width * height, analysis, cancelled)) return false;
        } else {
            System.arraycopy(src, 0, dst, 0, width * height);
        }
        int pitch = Math.max(2, Math.round(height / 36f));
        float depth = 0.06f + 0.12f * (limit(fgTint, 0, 100) / 100f);
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            float wave = 0.5f + 0.5f * (float) Math.cos((y % pitch) * (2.0 * Math.PI / pitch));
            float scanMul = (1f - depth) + depth * wave;
            for (int x = 0; x < width; x++, idx++) {
                int pixel = dst[idx];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) continue;
                int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
                float mean = (r + g + b) / 3f;
                float rf = (mean + (r - mean) * 1.16f + 10f) * scanMul;
                float gf = (mean + (g - mean) * 1.16f + 10f) * scanMul;
                float bf = (mean + (b - mean) * 1.16f + 10f) * scanMul;
                dst[idx] = Color.argb(alpha, limit(Math.round(rf), 0, 255),
                        limit(Math.round(gf), 0, 255), limit(Math.round(bf), 0, 255));
            }
        }
        return true;
    }

    static int shapeLineNeonColor(int color, boolean isLightPlate) {
        float[] hsv = BUFFERS.get().hsv;
        if (isLightPlate) {
            if (chroma(color) < 18) return 0xFF334155;
            if (luminance(color) > 155f) {
                Color.colorToHSV(color, hsv);
                float maxVal = (hsv[0] >= 32f && hsv[0] <= 88f) ? 0.72f : 0.78f;
                hsv[2] = Math.min(hsv[2], maxVal);
                hsv[1] = Math.max(0.78f, Math.min(1f, hsv[1]));
                color = Color.HSVToColor(hsv);
            }
        } else if (chroma(color) >= 18) {
            Color.colorToHSV(color, hsv);
            hsv[1] = Math.max(0.72f, Math.min(1f, hsv[1] * 1.12f));
            hsv[2] = Math.max(0.90f, hsv[2]);
            color = Color.HSVToColor(hsv);
        }
        return withAlpha(color, 255);
    }

    static int resolveLineNeonBaseColor(int resolvedTint, IconTone toneCfg, boolean isLightPlate) {
        int color;
        if (toneCfg != null && toneCfg.colorHarmony == IconTone.HARMONY_WALLPAPER) {
            color = withAlpha(toneCfg.fgCustomColor, 255);
        } else if (resolvedTint != 0 && chroma(resolvedTint) >= 18) {
            color = withAlpha(resolvedTint, 255);
        } else {
            color = isLightPlate ? 0xFF334155 : 0xFFDCEBFF;
        }
        float[] hsv = BUFFERS.get().hsv;
        if (toneCfg != null && toneCfg.colorHarmony > IconTone.HARMONY_NONE
                && toneCfg.colorHarmony != IconTone.HARMONY_WALLPAPER
                && toneCfg.colorHarmonyStrength > 0) {
            float s = limit(toneCfg.colorHarmonyStrength, 0, 100) / 100f;
            switch (toneCfg.colorHarmony) {
                case IconTone.HARMONY_FILM: {
                    float lum = luminance(color) / 255f;
                    int toned = mixRgb(color, lum < 0.45f ? 0xFF1F3B4D : 0xFFFFF0D4, 0.22f * s, 255);
                    Color.colorToHSV(toned, hsv);
                    hsv[1] *= (1f - 0.26f * s);
                    hsv[2] = Math.min(0.96f, hsv[2] + (0.04f - lum * 0.02f) * s);
                    color = Color.HSVToColor(hsv);
                    break;
                }
                case IconTone.HARMONY_MORANDI: {
                    Color.colorToHSV(color, hsv);
                    hsv[1] *= (1f - 0.48f * s);
                    hsv[2] = hsv[2] + (0.82f - hsv[2]) * 0.24f * s;
                    color = mixRgb(Color.HSVToColor(hsv), 0xFFE6DED8, 0.20f * s, 255);
                    break;
                }
                case IconTone.HARMONY_WARM_AUTUMN: {
                    Color.colorToHSV(color, hsv);
                    float diff = shortestHueDelta(hsv[0], 32f);
                    hsv[0] = (hsv[0] + diff * 0.42f * s + 360f) % 360f;
                    hsv[1] = Math.min(1f, hsv[1] * (1f - 0.14f * s));
                    color = mixRgb(Color.HSVToColor(hsv), 0xFFE6A15C, 0.16f * s, 255);
                    break;
                }
                case IconTone.HARMONY_CYBER_COOL: {
                    Color.colorToHSV(color, hsv);
                    float targetHue = (hsv[0] > 235f || hsv[0] < 35f) ? 278f : 196f;
                    float diff = shortestHueDelta(hsv[0], targetHue);
                    hsv[0] = (hsv[0] + diff * 0.46f * s + 360f) % 360f;
                    hsv[1] = Math.min(1f, hsv[1] * (1f + 0.08f * s));
                    color = mixRgb(Color.HSVToColor(hsv), 0xFF38BDF8, 0.14f * s, 255);
                    break;
                }
                default:
                    break;
            }
        }
        return shapeLineNeonColor(color, isLightPlate);
    }

    private static boolean applyLineNeonPixels(int[] src, int[] dst, int width, int height,
                                               int resolvedTint, IconTone toneCfg, boolean isLightPlate,
                                               int lightAngle, BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        float[] alphaBuf = pool.ensureLum(len);
        int weight = limit(toneCfg.fgTint, 0, 100);
        if (weight > 52) {
            float radiusF = Math.max(0.5f, Math.min(4.0f, Math.min(width, height) * 0.015f * ((weight - 52) / 48f)));
            int rad = (int) Math.ceil(radiusF);
            for (int y = 0, idx = 0; y < height; y++) {
                if (isCancelled(cancelled, y)) return false;
                int y0 = Math.max(0, y - rad);
                int y1 = Math.min(height - 1, y + rad);
                for (int x = 0; x < width; x++, idx++) {
                    float bestA = Color.alpha(src[idx]);
                    if (bestA < 254f) {
                        int x0 = Math.max(0, x - rad);
                        int x1 = Math.min(width - 1, x + rad);
                        for (int ny = y0; ny <= y1; ny++) {
                            int dy = ny - y;
                            int dy2 = dy * dy;
                            int row = ny * width;
                            for (int nx = x0; nx <= x1; nx++) {
                                float nA = Color.alpha(src[row + nx]);
                                if (nA <= bestA) continue;
                                int dx = nx - x;
                                float dist = (float) Math.sqrt(dx * dx + dy2);
                                float cov = 1f - Math.max(0f, dist - radiusF);
                                if (cov > 0f) {
                                    float cand = nA * Math.min(1f, cov);
                                    if (cand > bestA) bestA = cand;
                                }
                            }
                        }
                    }
                    alphaBuf[idx] = bestA;
                }
            }
        } else if (weight < 48) {
            float radiusF = Math.max(0.35f, Math.min(1.6f, Math.min(width, height) * 0.0055f * ((48 - weight) / 48f)));
            int rad = (int) Math.ceil(radiusF);
            for (int y = 0, idx = 0; y < height; y++) {
                if (isCancelled(cancelled, y)) return false;
                int y0 = Math.max(0, y - rad);
                int y1 = Math.min(height - 1, y + rad);
                for (int x = 0; x < width; x++, idx++) {
                    float origA = Color.alpha(src[idx]);
                    if (origA < 4f) {
                        alphaBuf[idx] = 0f;
                        continue;
                    }
                    float minA = origA;
                    int x0 = Math.max(0, x - rad);
                    int x1 = Math.min(width - 1, x + rad);
                    for (int ny = y0; ny <= y1; ny++) {
                        int dy = ny - y;
                        int dy2 = dy * dy;
                        int row = ny * width;
                        for (int nx = x0; nx <= x1; nx++) {
                            int dx = nx - x;
                            float dist = (float) Math.sqrt(dx * dx + dy2);
                            if (dist > radiusF) continue;
                            float nA = Color.alpha(src[row + nx]);
                            if (nA < minA) minA = nA;
                        }
                    }
                    alphaBuf[idx] = minA;
                }
            }
        } else {
            for (int i = 0; i < len; i++) {
                if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
                alphaBuf[i] = Color.alpha(src[i]);
            }
        }

        boolean dualNeon = toneCfg.colorHarmony == IconTone.HARMONY_WALLPAPER
                && toneCfg.fgSecondaryColor != toneCfg.fgCustomColor;
        int baseColor = resolveLineNeonBaseColor(resolvedTint, toneCfg, isLightPlate);
        int neonC1 = dualNeon ? shapeLineNeonColor(withAlpha(toneCfg.fgCustomColor, 255), isLightPlate) : baseColor;
        int neonC2 = dualNeon ? shapeLineNeonColor(withAlpha(toneCfg.fgSecondaryColor, 255), isLightPlate) : baseColor;
        float[] lv = dualNeon ? lightVector(lightAngle) : null;
        float gradDenom = dualNeon ? Math.max(1f, Math.abs(lv[0]) * width + Math.abs(lv[1]) * height) : 1f;
        float coreStrength = limit(toneCfg.fgEmboss, 0, 100) / 100f;
        if (isLightPlate) coreStrength *= 0.25f;
        int coreStep = Math.max(1, Math.round(Math.min(width, height) * 0.007f));
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            int yUp = Math.max(0, y - coreStep) * width;
            int yDn = Math.min(height - 1, y + coreStep) * width;
            for (int x = 0; x < width; x++, idx++) {
                int outA = limit(Math.round(alphaBuf[idx]), 0, 255);
                if (outA == 0) {
                    dst[idx] = 0;
                    continue;
                }
                int pxColor = baseColor;
                if (dualNeon) {
                    float gx = (x - width * 0.5f) * (-lv[0]);
                    float gy = (y - height * 0.5f) * (-lv[1]);
                    float g = Math.max(0f, Math.min(1f, 0.5f + (gx + gy) / gradDenom));
                    pxColor = mixRgb(neonC1, neonC2, g, 255);
                }
                if (coreStrength > 0.01f && outA > 180) {
                    int xL = Math.max(0, x - coreStep);
                    int xR = Math.min(width - 1, x + coreStep);
                    float minA = Math.min(
                            Math.min(alphaBuf[yUp + x], alphaBuf[yDn + x]),
                            Math.min(alphaBuf[y * width + xL], alphaBuf[y * width + xR]));
                    if (minA > 180f) {
                        float blend = coreStrength * smoothStep(180f, 250f, minA) * 0.85f;
                        dst[idx] = mixRgb(pxColor, 0xFFFFFDF8, blend, outA);
                        continue;
                    }
                }
                dst[idx] = withAlpha(pxColor, outA);
            }
        }
        return true;
    }

    private static boolean applyDuotoneRemapPixels(int[] src, int[] dst, int width, int height,
                                                   int lightColor, int darkColor, int scanlinePct,
                                                   int crispnessPct, BooleanSupplier cancelled) {
        int cDark = withAlpha(darkColor, 255);
        int cLight = withAlpha(lightColor, 255);
        int pitch = Math.max(2, Math.round(height / 40f));
        float scanDepth = 0.28f * (limit(scanlinePct, 0, 100) / 100f);
        float crisp = limit(crispnessPct, 0, 100) / 100f;
        float lo = 0.18f + 0.24f * crisp;
        float hi = 0.82f - 0.24f * crisp;
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            float scanMul = 1f;
            if (scanDepth > 0.005f) {
                float wave = 0.5f + 0.5f * (float) Math.cos((y % pitch) * (2.0 * Math.PI / pitch));
                scanMul = (1f - scanDepth) + scanDepth * wave;
            }
            for (int x = 0; x < width; x++, idx++) {
                int pixel = src[idx];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[idx] = 0;
                    continue;
                }
                float t = smoothStep(lo, hi, luminance(pixel) / 255f);
                int out = mixRgb(cDark, cLight, t, alpha);
                if (scanMul < 0.999f) {
                    out = Color.argb(alpha,
                            limit(Math.round(Color.red(out) * scanMul), 0, 255),
                            limit(Math.round(Color.green(out) * scanMul), 0, 255),
                            limit(Math.round(Color.blue(out) * scanMul), 0, 255));
                }
                dst[idx] = out;
            }
        }
        return true;
    }

    private static boolean applyMetalRemapPixels(int[] src, int[] dst, int width, int height,
                                                 int metalColor, int baseColor, int sheenPct,
                                                 int reliefPct, int lightAngle,
                                                 BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        int cMetal = withAlpha(metalColor, 255);
        int cBase = withAlpha(baseColor, 255);
        boolean lightBase = BackdropRenderer.relativeLuminance(cBase) >= 0.42;
        float sheen = limit(sheenPct, 0, 100) / 100f;
        float relief = limit(reliefPct, 0, 100) / 100f;
        float[] lumBuf = null;
        int dx = 0, dy = 0;
        if (relief > 0.005f) {
            lumBuf = pool.ensureLum(len);
            for (int i = 0; i < len; i++) {
                int p = src[i];
                lumBuf[i] = Color.alpha(p) == 0 ? 0f : luminance(p) / 255f;
            }
            float[] lv = lightVector(lightAngle);
            int step = Math.max(1, Math.round(Math.min(width, height) * 0.009f));
            dx = Math.round(lv[0] * step);
            dy = Math.round(lv[1] * step);
            if (dx == 0 && dy == 0) {
                dx = -step;
                dy = -step;
            }
        }
        int baseLow = lightBase ? mixRgb(cBase, 0xFFD6DCE5, 0.14f, 255) : mixRgb(cBase, 0xFF05070B, 0.36f, 255);
        int baseHigh = lightBase ? mixRgb(cBase, Color.WHITE, 0.12f, 255) : mixRgb(cBase, Color.WHITE, 0.14f, 255);
        int metalDark = lightBase
                ? mixRgb(cMetal, 0xFF0E131D, 0.46f, 255)
                : mixRgb(cMetal, 0xFF0E1118, 0.48f - 0.16f * sheen, 255);
        int metalMid = lightBase
                ? mixRgb(cMetal, 0xFF0E131D, Math.max(0f, 0.22f - 0.10f * sheen), 255)
                : cMetal;
        int metalHi = lightBase
                ? mixRgb(cMetal, 0xFFE2E8F0, 0.08f * sheen, 255)
                : mixRgb(cMetal, 0xFFFFFCEF, 0.38f + 0.34f * sheen, 255);
        float maxMetalTone = lightBase ? 0.84f : 1f;
        float invW = 1f / Math.max(1, width - 1);
        float invH = 1f / Math.max(1, height - 1);

        for (int y = 0, i = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            int yPos = lumBuf != null ? limit(y + dy, 0, height - 1) * width : 0;
            int yNeg = lumBuf != null ? limit(y - dy, 0, height - 1) * width : 0;
            float ny = y * invH;
            for (int x = 0; x < width; x++, i++) {
                int pixel = src[i];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[i] = 0;
                    continue;
                }
                float lumN = lumBuf != null ? lumBuf[i] : (luminance(pixel) / 255f);
                float chrN = chroma(pixel) / 255f;
                float metalW = lightBase
                        ? Math.max(smoothStep(0.20f, 0.42f, lumN), smoothStep(0.08f, 0.20f, chrN) * 0.96f)
                        : Math.max(smoothStep(0.14f, 0.34f, lumN), smoothStep(0.05f, 0.16f, chrN) * 0.92f);
                float baseTone = Math.max(0f, Math.min(1f, lumN * (lightBase ? 3.2f : 2.3f)));
                int baseOut = mixRgb(baseLow, baseHigh, baseTone, 255);
                float metalTone = lightBase
                        ? smoothStep(0.18f, 0.85f, lumN) * 0.82f
                        : smoothStep(0.10f, 0.88f, lumN);
                if (lumBuf != null) {
                    int xPos = limit(x + dx, 0, width - 1);
                    int xNeg = limit(x - dx, 0, width - 1);
                    float grad = (lumBuf[yPos + xPos] - lumBuf[yNeg + xNeg]) * 1.8f;
                    float nx = x * invW;
                    float brushed = 0.5f + 0.5f * (float) Math.cos((nx * 0.65f + ny * 0.35f - 0.3f) * Math.PI * 2.2);
                    float delta = (grad * 0.24f + (brushed - 0.5f) * 0.16f) * relief;
                    metalTone = Math.max(0f, Math.min(maxMetalTone, metalTone + delta));
                }
                int metalOut = metalTone < 0.52f
                        ? mixRgb(metalDark, metalMid, metalTone / 0.52f, 255)
                        : mixRgb(metalMid, metalHi, (metalTone - 0.52f) / 0.48f, 255);
                dst[i] = mixRgb(baseOut, metalOut, metalW, alpha);
            }
        }
        return true;
    }

    private static boolean applyAccentRemapPixels(int[] src, int[] dst, int width, int height,
                                                  int accentColor, int shellColor, int vividPct,
                                                  int contrastPct, BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        float[] hsv = pool.hsv;
        float[] accentHsv = pool.anchorHsv;
        Color.colorToHSV(withAlpha(accentColor, 255), accentHsv);
        int cShell = withAlpha(shellColor, 255);
        boolean darkShell = BackdropRenderer.relativeLuminance(cShell) < 0.38;
        float vivid = limit(vividPct, 0, 100) / 100f;
        float k = 1f + 0.65f * (limit(contrastPct, 0, 100) / 100f);
        int darkGlyph = mixRgb(0xFF1A1D22, cShell, 0.14f, 255);
        int lightGlyph = mixRgb(0xFFE8EDF2, cShell, 0.08f, 255);

        for (int i = 0; i < len; i++) {
            if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) {
                dst[i] = 0;
                continue;
            }
            float lumN = luminance(pixel) / 255f;
            float glyphW = 1f - smoothStep(0.32f, 0.62f, lumN);
            int shellOut;
            int glyphOut;
            if (darkShell) {
                float shade = Math.max(0f, Math.min(1f, (lumN - 0.50f) / 0.42f));
                shade = Math.max(0f, Math.min(1f, 0.5f + (shade - 0.5f) * k));
                shellOut = mixRgb(mixRgb(cShell, 0xFF07090E, 0.24f, 255),
                        mixRgb(cShell, Color.WHITE, 0.18f, 255), shade, 255);
                float gShade = Math.max(0f, Math.min(1f, lumN / 0.35f));
                gShade = Math.max(0f, Math.min(1f, 0.5f + (gShade - 0.5f) * k));
                glyphOut = mixRgb(lightGlyph, mixRgb(cShell, 0xFFCBD5E1, 0.55f, 255), gShade, 255);
            } else {
                float shade = Math.max(0f, Math.min(1f, (lumN - 0.52f) / 0.40f));
                shade = Math.max(0f, Math.min(1f, 0.5f + (shade - 0.5f) * k));
                shellOut = mixRgb(mixRgb(cShell, 0xFF475569, 0.18f, 255),
                        mixRgb(cShell, Color.WHITE, 0.24f, 255), shade, 255);
                float gShade = Math.max(0f, Math.min(1f, lumN / 0.40f));
                gShade = Math.max(0f, Math.min(1f, 0.5f + (gShade - 0.5f) * k));
                glyphOut = mixRgb(darkGlyph, mixRgb(0xFF475569, cShell, 0.28f, 255), gShade, 255);
            }
            int body = mixRgb(shellOut, glyphOut, glyphW, 255);

            Color.colorToHSV(pixel, hsv);
            float hueDist = Math.abs(shortestHueDelta(hsv[0], 20f));
            float accentW = (1f - smoothStep(18f, 38f, hueDist)) * smoothStep(0.22f, 0.46f, hsv[1]);
            if (accentW > 0.01f) {
                hsv[0] = accentHsv[0];
                hsv[1] = Math.max(0f, Math.min(1f, accentHsv[1] * (0.72f + 0.40f * vivid)));
                hsv[2] = Math.max(0.18f, Math.min(1f, hsv[2] * (0.78f + 0.28f * accentHsv[2])));
                int recolored = Color.HSVToColor(hsv);
                dst[i] = mixRgb(body, recolored, accentW, alpha);
            } else {
                dst[i] = withAlpha(body, alpha);
            }
        }
        return true;
    }

    private static int holoRainbow(float t) {
        int[] stops = {0xFFFF7CE5, 0xFF7DD3FC, 0xFFA7F3D0, 0xFFFDE68A, 0xFFC084FC};
        float u = Math.max(0f, Math.min(1f, t)) * (stops.length - 1);
        int idx = Math.min(stops.length - 2, (int) u);
        return mixRgb(stops[idx], stops[idx + 1], u - idx, 255);
    }

    private static boolean isStickerBorderWhite(int pixel, float lumMin, int chromaMax) {
        return Color.alpha(pixel) >= 16 && luminance(pixel) >= lumMin && chroma(pixel) <= chromaMax;
    }

    private static boolean applyStickerBorderPixels(int[] src, int[] dst, int width, int height,
                                                    IconTone toneCfg, int lightAngle,
                                                    BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        pool.ensureBfs(len);
        int[] queue = pool.bfsQueue;
        int[] dist = pool.bfsDist;
        Arrays.fill(dist, 0, len, -1);

        int maxDepth = Math.max(3, Math.round(Math.min(width, height) * 0.085f));
        int head = 0, tail = 0;
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            boolean edgeY = (y == 0 || y == height - 1);
            for (int x = 0; x < width; x++, idx++) {
                int p = src[idx];
                int a = Color.alpha(p);
                if (a < 32) {
                    dist[idx] = 0;
                    queue[tail++] = idx;
                } else if ((edgeY || x == 0 || x == width - 1) && isStickerBorderWhite(p, 195f, 46)) {
                    dist[idx] = 1;
                    queue[tail++] = idx;
                }
            }
        }

        int bfsIter = 0;
        while (head < tail) {
            if ((bfsIter++ & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int idx = queue[head++];
            int d = dist[idx];
            if (d >= maxDepth) continue;
            int y = idx / width;
            int x = idx - y * width;
            if (x > 0) {
                int n = idx - 1;
                if (dist[n] == -1 && isStickerBorderWhite(src[n], 195f, 46)) {
                    dist[n] = d + 1;
                    queue[tail++] = n;
                }
            }
            if (x + 1 < width) {
                int n = idx + 1;
                if (dist[n] == -1 && isStickerBorderWhite(src[n], 195f, 46)) {
                    dist[n] = d + 1;
                    queue[tail++] = n;
                }
            }
            if (y > 0) {
                int n = idx - width;
                if (dist[n] == -1 && isStickerBorderWhite(src[n], 195f, 46)) {
                    dist[n] = d + 1;
                    queue[tail++] = n;
                }
            }
            if (y + 1 < height) {
                int n = idx + width;
                if (dist[n] == -1 && isStickerBorderWhite(src[n], 195f, 46)) {
                    dist[n] = d + 1;
                    queue[tail++] = n;
                }
            }
        }

        float[] borderW = pool.ensureLum(len);
        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            for (int x = 0; x < width; x++, idx++) {
                if (dist[idx] >= 1) {
                    borderW[idx] = 1f;
                } else if (dist[idx] == -1 && isStickerBorderWhite(src[idx], 170f, 65)) {
                    boolean touch = (x > 0 && dist[idx - 1] >= 1)
                            || (x + 1 < width && dist[idx + 1] >= 1)
                            || (y > 0 && dist[idx - width] >= 1)
                            || (y + 1 < height && dist[idx + width] >= 1);
                    borderW[idx] = touch ? 0.5f : 0f;
                } else {
                    borderW[idx] = 0f;
                }
            }
        }

        boolean holo = toneCfg.colorHarmony == IconTone.HARMONY_CYBER_COOL;
        int cStart = withAlpha(toneCfg.fgCustomColor, 255);
        int cEnd = withAlpha(toneCfg.fgSecondaryColor, 255);
        boolean dual = !holo && cEnd != cStart;
        float[] lv = lightVector(lightAngle);
        float denom = Math.max(1f, Math.abs(lv[0]) * width + Math.abs(lv[1]) * height);
        float borderOpacity = limit(toneCfg.fgTint, 0, 100) / 100f;
        float sheen = limit(toneCfg.fgEmboss, 0, 100) / 100f;
        float invW = 1f / Math.max(1, width - 1);
        float invH = 1f / Math.max(1, height - 1);

        for (int y = 0, idx = 0; y < height; y++) {
            if (isCancelled(cancelled, y)) return false;
            float ny = y * invH;
            for (int x = 0; x < width; x++, idx++) {
                int pixel = src[idx];
                int alpha = Color.alpha(pixel);
                if (alpha == 0) {
                    dst[idx] = 0;
                    continue;
                }
                float nx = x * invW;
                float sheenWave = 0f;
                if (sheen > 0.01f) {
                    float diag = nx * 0.65f + ny * 0.35f;
                    double base = 0.5 + 0.5 * Math.cos((diag - 0.35) * Math.PI * 3.0);
                    double sq = base * base;
                    sheenWave = (float) (sq * sq) * sheen;
                }
                float bw = borderW[idx];
                if (bw <= 0f) {
                    if (sheenWave > 0.005f) {
                        dst[idx] = mixRgb(pixel, Color.WHITE, 0.12f * sheenWave, alpha);
                    } else {
                        dst[idx] = pixel;
                    }
                    continue;
                }
                int borderColor;
                if (holo || dual) {
                    float gx = (x - width * 0.5f) * (-lv[0]);
                    float gy = (y - height * 0.5f) * (-lv[1]);
                    float g = Math.max(0f, Math.min(1f, 0.5f + (gx + gy) / denom));
                    borderColor = holo ? holoRainbow(g) : mixRgb(cStart, cEnd, g, 255);
                } else {
                    borderColor = cStart;
                }
                if (sheenWave > 0.005f) {
                    borderColor = mixRgb(borderColor, Color.WHITE, 0.28f * sheenWave, 255);
                }
                if (bw >= 0.99f) {
                    int outA = limit(Math.round(alpha * borderOpacity), 0, 255);
                    dst[idx] = outA == 0 ? 0 : withAlpha(borderColor, outA);
                } else {
                    float mixAmt = 0.5f * borderOpacity;
                    dst[idx] = mixRgb(pixel, borderColor, mixAmt, alpha);
                }
            }
        }
        return true;
    }

    private static boolean applyDotMatrixPixels(int[] src, int[] dst, int width, int height,
                                                IconTone toneCfg, BufferPool pool, BooleanSupplier cancelled) {
        int len = width * height;
        float[] hsv = pool.hsv;
        int cPanel = withAlpha(toneCfg.fgSecondaryColor, 255);
        boolean lightPanel = BackdropRenderer.relativeLuminance(cPanel) >= 0.42;
        boolean monoLed = toneCfg.colorHarmony == IconTone.HARMONY_WALLPAPER;
        int ledBase = monoLed ? shapeLineNeonColor(withAlpha(toneCfg.fgCustomColor, 255), lightPanel) : 0;
        float boost = limit(toneCfg.fgTint, 0, 100) / 100f;
        float crisp = limit(toneCfg.fgEmboss, 0, 100) / 100f;
        float k = 1f + 1.2f * crisp;
        int panelLow = lightPanel ? mixRgb(cPanel, 0xFF94A3B8, 0.20f + 0.14f * crisp, 255)
                : mixRgb(cPanel, 0xFF04060A, 0.32f + 0.24f * crisp, 255);
        int panelHigh = lightPanel ? mixRgb(cPanel, Color.WHITE, 0.16f, 255)
                : mixRgb(cPanel, 0xFF334155, 0.14f, 255);

        for (int i = 0; i < len; i++) {
            if ((i & 4095) == 0 && cancelled != null && cancelled.getAsBoolean()) return false;
            int pixel = src[i];
            int alpha = Color.alpha(pixel);
            if (alpha == 0) {
                dst[i] = 0;
                continue;
            }
            float lumN = luminance(pixel) / 255f;
            float chrN = chroma(pixel) / 255f;
            float beadW = Math.max(smoothStep(0.16f, 0.34f, lumN), smoothStep(0.10f, 0.22f, chrN));
            beadW = Math.max(0f, Math.min(1f, 0.5f + (beadW - 0.5f) * k));

            float pTone = Math.max(0f, Math.min(1f, lumN * 2.8f));
            int panelOut = mixRgb(panelLow, panelHigh, pTone, 255);

            int beadOut;
            if (monoLed) {
                if (lightPanel) {
                    // Reflective LCD ramp: keep mid-tone colored bodies light sage so white glyphs invert crisply dark.
                    float lcdT = smoothStep(0.32f, 0.86f, lumN);
                    int bodySage = mixRgb(cPanel, ledBase, 0.20f + 0.14f * boost, 255);
                    beadOut = mixRgb(bodySage, ledBase, lcdT, 255);
                } else {
                    float emit = (float) Math.pow(smoothStep(0.10f, 0.82f, lumN), 0.62);
                    int dimLed = mixRgb(cPanel, ledBase, 0.25f, 255);
                    beadOut = mixRgb(dimLed, ledBase, Math.min(1f, emit * (0.85f + 0.25f * boost)), 255);
                    float hot = Math.max(0f, (emit - 0.58f) * 1.4f) * 0.55f * boost;
                    beadOut = mixRgb(beadOut, 0xFFFFFDF8, Math.min(0.68f, hot), 255);
                }
            } else {
                Color.colorToHSV(pixel, hsv);
                hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * (0.86f + 0.34f * boost)));
                if (lightPanel) {
                    if (luminance(pixel) > 175f) hsv[2] = Math.min(hsv[2], 0.78f);
                } else {
                    hsv[2] = Math.max(0f, Math.min(1f, hsv[2] * (0.82f + 0.30f * boost)));
                }
                beadOut = Color.HSVToColor(hsv);
            }
            dst[i] = mixRgb(panelOut, beadOut, beadW, alpha);
        }
        return true;
    }

    private static float shortestHueDelta(float from, float to) {
        float d = (to - from) % 360f;
        if (d > 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }
}
