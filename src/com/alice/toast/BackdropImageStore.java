package com.alice.toast;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads, caches, analyzes, and manages built-in WebP material plates (assets/backdrops/)
 * and user-uploaded custom backdrop images (filesDir/custom-backdrops/).
 */
final class BackdropImageStore {
    static final int BUILTIN_COUNT = 44;
    static final int MAX_CUSTOM_PLATES = 8;
    static final int PLATE_SIZE = 288;
    static final String CUSTOM_KEY_PREFIX = "custom:";
    private static final String ASSETS_DIR = "backdrops";
    private static final String OVERLAYS_DIR = "overlays";
    private static final String CUSTOM_DIR = "custom-backdrops";
    private static final String PREF_NAME = "toast_custom_backdrops";
    private static final String PREF_INDEX = "items";
    private static final int MAX_DECODE_DIM = 1024;
    private static final int NATIVE_ALPHA_CONTENT_SIZE = 252; // ~6% margin matching built-in plates

    private static final String[] OVERLAY_ASSETS = {
        null,           // 0 = OVERLAY_NONE
        "raindrops",    // 1 = OVERLAY_RAINDROPS
        "gold_flakes",  // 2 = OVERLAY_GOLD_FLAKES
        "frost_rim",    // 3 = OVERLAY_FROST_RIM
        "vintage_film", // 4 = OVERLAY_VINTAGE_FILM
    };

    static final BuiltinSpec[] BUILTINS = {
        new BuiltinSpec(0, "wool_felt", "羊毛毡", false),
        new BuiltinSpec(1, "jade_white", "冰种白玉", false),
        new BuiltinSpec(2, "resin_flower", "干花滴胶", false),
        new BuiltinSpec(3, "stoneware", "手作软陶", false),
        new BuiltinSpec(4, "leather_stitch", "缝线真皮", true),
        new BuiltinSpec(5, "forged_carbon", "锻造碳纤", true),
        new BuiltinSpec(6, "vinyl_record", "复古黑胶", true),
        new BuiltinSpec(7, "walnut_wood", "黑胡桃木", true),
        new BuiltinSpec(8, "cinnabar_lacquer", "朱漆鎏金", true),
        new BuiltinSpec(9, "crimson_brocade", "红锦刺绣", true),
        new BuiltinSpec(10, "red_agate", "红玛瑙玉", true),
        new BuiltinSpec(11, "festive_xuan", "洒金红宣", true),
        new BuiltinSpec(12, "mother_of_pearl", "螺钿黑漆", true),
        new BuiltinSpec(13, "blue_porcelain", "青花瓷釉", false),
        new BuiltinSpec(14, "emerald_jade", "帝王翡翠", true),
        new BuiltinSpec(15, "lapis_lazuli", "金星青金", true),
        new BuiltinSpec(16, "denim_stitch", "丹宁牛仔", true),
        new BuiltinSpec(17, "frosted_ice", "冰晶霜砖", false),
        new BuiltinSpec(18, "hammered_copper", "锤纹古铜", true),
        new BuiltinSpec(19, "rose_quartz", "粉晶玉石", false),
        new BuiltinSpec(20, "wax_seal", "火漆蜡封", true),
        new BuiltinSpec(21, "octagon_jade", "八角玉牌", false),
        new BuiltinSpec(22, "cloud_silicone", "云朵软胶", false),
        new BuiltinSpec(23, "vintage_ticket", "复古票根", false),
        new BuiltinSpec(24, "transparent_pcb", "透明拆机", true),
        new BuiltinSpec(25, "camera_lens", "光学镜头", true),
        new BuiltinSpec(26, "anodized_alu", "阳极铝牌", false),
        new BuiltinSpec(27, "brick_studs", "积木方砖", false),
        new BuiltinSpec(28, "butter_biscuit", "黄油曲奇", false),
        new BuiltinSpec(29, "terrazzo_stone", "意式水磨", false),
        new BuiltinSpec(30, "bamboo_weave", "和风竹编", false),
        new BuiltinSpec(31, "cat_ear_jelly", "猫耳果冻", false),
        new BuiltinSpec(32, "blueprint_grid", "工程蓝图", true),
        new BuiltinSpec(33, "neon_brick", "霓虹暗砖", true),
        new BuiltinSpec(34, "chalk_slate", "复古黑板", true),
        new BuiltinSpec(35, "oscilloscope_crt", "示波器屏", true),
        new BuiltinSpec(36, "grid_notebook", "手账方格", false),
        new BuiltinSpec(37, "cork_board", "软木公告", false),
        new BuiltinSpec(38, "kraft_journal", "牛皮手账", false),
        new BuiltinSpec(39, "suitcase_ribbed", "铝箱凹凸", false),
        new BuiltinSpec(40, "floppy_disk", "3.5寸软盘", false),
        new BuiltinSpec(41, "mac_bezel", "1984机壳", false),
        new BuiltinSpec(42, "tractor_paper", "打孔连纸", false),
        new BuiltinSpec(43, "classic_window", "经典窗口", false),
    };

    static final class BuiltinSpec {
        final int index;
        final String id;
        final String label;
        final boolean defaultDark;

        BuiltinSpec(int index, String id, String label, boolean defaultDark) {
            this.index = index;
            this.id = id;
            this.label = label;
            this.defaultDark = defaultDark;
        }
    }

    static final class CustomPlateInfo {
        final String id;
        final String label;
        final String key;
        final boolean hasNativeAlpha;
        final boolean isDark;

        CustomPlateInfo(String id, String label, boolean hasNativeAlpha, boolean isDark) {
            this.id = id;
            this.label = label;
            this.key = CUSTOM_KEY_PREFIX + id;
            this.hasNativeAlpha = hasNativeAlpha;
            this.isDark = isDark;
        }
    }

    static final class PlateEntry {
        final Bitmap bitmap;
        final float centerLuminance;
        final boolean hasNativeAlpha;
        final boolean isDark;

        PlateEntry(Bitmap bitmap, float centerLuminance, boolean hasNativeAlpha) {
            this.bitmap = bitmap;
            this.centerLuminance = centerLuminance;
            this.hasNativeAlpha = hasNativeAlpha;
            this.isDark = centerLuminance < 128f;
        }
    }

    private static volatile Context sAppContext;
    private static final ConcurrentHashMap<String, PlateEntry> CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Bitmap> OVERLAY_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String> CUSTOM_LABELS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Boolean> CUSTOM_DARK = new ConcurrentHashMap<>();

    static Bitmap loadOverlay(int overlayId) {
        if (overlayId <= 0 || overlayId >= OVERLAY_ASSETS.length) return null;
        Context ctx = sAppContext;
        if (ctx == null) return null;
        Bitmap hit = OVERLAY_CACHE.get(overlayId);
        if (hit != null && !hit.isRecycled()) return hit;
        synchronized (OVERLAY_CACHE) {
            hit = OVERLAY_CACHE.get(overlayId);
            if (hit != null && !hit.isRecycled()) return hit;
            String name = OVERLAY_ASSETS[overlayId];
            if (name == null) return null;
            try (InputStream in = ctx.getAssets().open(OVERLAYS_DIR + "/" + name + ".webp")) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
                if (bmp != null) OVERLAY_CACHE.put(overlayId, bmp);
                return bmp;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private BackdropImageStore() {}

    static void init(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        sAppContext = app != null ? app : ctx;
    }

    static BuiltinSpec builtinSpec(int variant) {
        if (variant < 0 || variant >= BUILTINS.length) return BUILTINS[0];
        return BUILTINS[variant];
    }

    static String builtinLabel(int variant) {
        return builtinSpec(variant).label;
    }

    static String customLabel(String plateImageKey) {
        if (plateImageKey == null || !plateImageKey.startsWith(CUSTOM_KEY_PREFIX)) return "自定义材质";
        String id = plateImageKey.substring(CUSTOM_KEY_PREFIX.length());
        String cached = CUSTOM_LABELS.get(id);
        if (cached != null && !cached.isEmpty()) return cached;
        Context ctx = sAppContext;
        if (ctx != null) {
            for (CustomPlateInfo info : listCustomPlates(ctx)) {
                if (info.id.equals(id)) return info.label;
            }
        }
        return "自定义材质";
    }

    static boolean isDark(IconBackdrop b) {
        if (b == null || !b.isImagePlate()) return false;
        PlateEntry entry = resolve(b);
        if (entry != null) return entry.isDark;
        if (b.plateImageKey != null && b.plateImageKey.startsWith(CUSTOM_KEY_PREFIX)) {
            String id = b.plateImageKey.substring(CUSTOM_KEY_PREFIX.length());
            Boolean cachedDark = CUSTOM_DARK.get(id);
            if (cachedDark != null) return cachedDark;
            return false;
        }
        return builtinSpec(b.plateVariant).defaultDark;
    }

    static boolean hasNativeAlpha(IconBackdrop b) {
        if (b == null || !b.isImagePlate()) return false;
        PlateEntry entry = resolve(b);
        if (entry != null) return entry.hasNativeAlpha;
        return b.plateImageKey == null || b.plateImageKey.isEmpty();
    }

    static PlateEntry resolve(IconBackdrop b) {
        if (b == null || !b.isImagePlate()) return null;
        Context ctx = sAppContext;
        if (ctx == null) return null;
        String imageKey = b.plateImageKey == null ? "" : b.plateImageKey;
        if (imageKey.startsWith(CUSTOM_KEY_PREFIX)) {
            String id = imageKey.substring(CUSTOM_KEY_PREFIX.length());
            if (!isSafeId(id)) return null;
            return loadCustom(ctx, id);
        }
        BuiltinSpec spec = builtinSpec(b.plateVariant);
        return loadBuiltin(ctx, spec);
    }

    private static PlateEntry loadBuiltin(Context ctx, BuiltinSpec spec) {
        String cacheKey = "builtin:" + spec.index;
        PlateEntry hit = CACHE.get(cacheKey);
        if (hit != null && hit.bitmap != null && !hit.bitmap.isRecycled()) return hit;
        synchronized (CACHE) {
            hit = CACHE.get(cacheKey);
            if (hit != null && hit.bitmap != null && !hit.bitmap.isRecycled()) return hit;
            String path = ASSETS_DIR + "/" + spec.id + ".webp";
            try (InputStream in = ctx.getAssets().open(path)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
                if (bmp == null) return null;
                float lum = measureCenterLuminance(bmp);
                boolean alpha = detectNativeAlpha(bmp);
                PlateEntry entry = new PlateEntry(bmp, lum, alpha);
                CACHE.put(cacheKey, entry);
                return entry;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static PlateEntry loadCustom(Context ctx, String id) {
        String cacheKey = CUSTOM_KEY_PREFIX + id;
        PlateEntry hit = CACHE.get(cacheKey);
        if (hit != null && hit.bitmap != null && !hit.bitmap.isRecycled()) return hit;
        synchronized (CACHE) {
            hit = CACHE.get(cacheKey);
            if (hit != null && hit.bitmap != null && !hit.bitmap.isRecycled()) return hit;
            File file = customFile(ctx, id);
            if (!file.isFile()) return null;
            try (InputStream in = new FileInputStream(file)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
                if (bmp == null) return null;
                float lum = measureCenterLuminance(bmp);
                boolean alpha = detectNativeAlpha(bmp);
                CUSTOM_DARK.put(id, lum < 128f);
                PlateEntry entry = new PlateEntry(bmp, lum, alpha);
                CACHE.put(cacheKey, entry);
                return entry;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    static CustomPlateInfo importCustomPlate(Context ctx, Uri uri) {
        if (ctx == null || uri == null) return null;
        init(ctx);
        Bitmap decoded = decodeScaledFromUri(ctx, uri);
        if (decoded == null) return null;
        try {
            boolean hasAlpha = detectNativeAlpha(decoded);
            Bitmap normalized = normalizePlateBitmap(decoded, hasAlpha);
            if (normalized == null) return null;
            try {
                float lum = measureCenterLuminance(normalized);
                boolean isDark = lum < 128f;
                String id = String.format(Locale.US, "p%d_%x", System.currentTimeMillis(), Math.abs(uri.toString().hashCode()) & 0xFFF);
                String label = sanitizeLabel(queryDisplayName(ctx, uri));
                File dir = customDir(ctx);
                if (!dir.isDirectory() && !dir.mkdirs()) return null;
                File outFile = new File(dir, id + ".png");
                try (FileOutputStream out = new FileOutputStream(outFile)) {
                    if (!normalized.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        outFile.delete();
                        return null;
                    }
                } catch (IOException e) {
                    outFile.delete();
                    return null;
                }
                List<CustomPlateInfo> existing = new ArrayList<>(listCustomPlates(ctx));
                CustomPlateInfo created = new CustomPlateInfo(id, label, hasAlpha, isDark);
                existing.add(0, created);
                while (existing.size() > MAX_CUSTOM_PLATES) {
                    CustomPlateInfo removed = existing.remove(existing.size() - 1);
                    customFile(ctx, removed.id).delete();
                    CACHE.remove(removed.key);
                    CUSTOM_LABELS.remove(removed.id);
                    CUSTOM_DARK.remove(removed.id);
                }
                saveIndex(ctx, existing);
                CUSTOM_LABELS.put(id, label);
                CUSTOM_DARK.put(id, isDark);
                CACHE.remove(created.key);
                return created;
            } finally {
                if (normalized != decoded) normalized.recycle();
            }
        } finally {
            decoded.recycle();
        }
    }

    static List<CustomPlateInfo> listCustomPlates(Context ctx) {
        if (ctx == null) return Collections.emptyList();
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String raw = prefs.getString(PREF_INDEX, "");
        if (raw == null || raw.isEmpty()) return Collections.emptyList();
        List<CustomPlateInfo> out = new ArrayList<>();
        boolean dirty = false;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            String[] parts = line.split("\t", 4);
            if (parts.length < 4) {
                dirty = true;
                continue;
            }
            String id = parts[0];
            if (!isSafeId(id) || !customFile(ctx, id).isFile()) {
                dirty = true;
                continue;
            }
            String label = sanitizeLabel(parts[1]);
            boolean hasAlpha = "1".equals(parts[2]);
            boolean isDark = "1".equals(parts[3]);
            CUSTOM_LABELS.put(id, label);
            CUSTOM_DARK.put(id, isDark);
            out.add(new CustomPlateInfo(id, label, hasAlpha, isDark));
            if (out.size() >= MAX_CUSTOM_PLATES) break;
        }
        if (dirty) saveIndex(ctx, out);
        return out;
    }

    static boolean deleteCustomPlate(Context ctx, String id) {
        if (ctx == null || !isSafeId(id)) return false;
        File file = customFile(ctx, id);
        file.delete();
        CACHE.remove(CUSTOM_KEY_PREFIX + id);
        CUSTOM_LABELS.remove(id);
        CUSTOM_DARK.remove(id);
        List<CustomPlateInfo> current = listCustomPlates(ctx);
        List<CustomPlateInfo> next = new ArrayList<>(current.size());
        boolean removed = false;
        for (CustomPlateInfo info : current) {
            if (info.id.equals(id)) removed = true;
            else next.add(info);
        }
        if (removed) saveIndex(ctx, next);
        return removed || !file.exists();
    }

    private static void saveIndex(Context ctx, List<CustomPlateInfo> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size() && i < MAX_CUSTOM_PLATES; i++) {
            CustomPlateInfo info = items.get(i);
            if (sb.length() > 0) sb.append('\n');
            sb.append(info.id).append('\t')
                    .append(sanitizeLabel(info.label)).append('\t')
                    .append(info.hasNativeAlpha ? '1' : '0').append('\t')
                    .append(info.isDark ? '1' : '0');
        }
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putString(PREF_INDEX, sb.toString()).apply();
    }

    private static File customDir(Context ctx) {
        return new File(ctx.getFilesDir(), CUSTOM_DIR);
    }

    private static File customFile(Context ctx, String id) {
        return new File(customDir(ctx), id + ".png");
    }

    private static boolean isSafeId(String id) {
        if (id == null || id.isEmpty() || id.length() > 48) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private static String queryDisplayName(Context ctx, Uri uri) {
        try (Cursor cursor = ctx.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.isEmpty()) return name;
            }
        } catch (Throwable ignored) {
            // Fall back to default label.
        }
        return "自选底板";
    }

    private static String sanitizeLabel(String raw) {
        if (raw == null) return "自选底板";
        String cleaned = raw.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        int dot = cleaned.lastIndexOf('.');
        if (dot > 0 && cleaned.length() - dot <= 5) {
            cleaned = cleaned.substring(0, dot).trim();
        }
        if (cleaned.isEmpty()) return "自选底板";
        if (cleaned.length() > 8) cleaned = cleaned.substring(0, 8);
        return cleaned;
    }

    private static Bitmap decodeScaledFromUri(Context ctx, Uri uri) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
        } catch (Throwable ignored) {
            return null;
        }
        int w = bounds.outWidth;
        int h = bounds.outHeight;
        if (w <= 0 || h <= 0) return null;
        int sample = 1;
        while (Math.max(w / sample, h / sample) > MAX_DECODE_DIM) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            return BitmapFactory.decodeStream(in, null, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap normalizePlateBitmap(Bitmap src, boolean hasAlpha) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= 0 || h <= 0) return null;
        Bitmap out = Bitmap.createBitmap(PLATE_SIZE, PLATE_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (hasAlpha) {
            // Preserve aspect & native transparency silhouette with ~6% outer margin.
            float scale = Math.min((float) NATIVE_ALPHA_CONTENT_SIZE / w, (float) NATIVE_ALPHA_CONTENT_SIZE / h);
            float dw = w * scale;
            float dh = h * scale;
            float left = (PLATE_SIZE - dw) * 0.5f;
            float top = (PLATE_SIZE - dh) * 0.5f;
            canvas.drawBitmap(src, null, new RectF(left, top, left + dw, top + dh), paint);
        } else {
            // Center-crop opaque photo into a crisp square plate tile.
            int sq = Math.min(w, h);
            int sx = (w - sq) / 2;
            int sy = (h - sq) / 2;
            canvas.drawBitmap(src, new Rect(sx, sy, sx + sq, sy + sq), new RectF(0, 0, PLATE_SIZE, PLATE_SIZE), paint);
        }
        return out;
    }

    static float measureCenterLuminance(Bitmap bmp) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return 128f;
        int x0 = Math.max(0, w / 4);
        int x1 = Math.min(w, (w * 3) / 4);
        int y0 = Math.max(0, h / 4);
        int y1 = Math.min(h, (h * 3) / 4);
        int rw = x1 - x0;
        int rh = y1 - y0;
        if (rw <= 0 || rh <= 0) return 128f;
        int[] px = new int[rw * rh];
        bmp.getPixels(px, 0, rw, x0, y0, rw, rh);
        double sum = 0.0;
        int count = 0;
        int step = Math.max(1, (rw * rh) / 2000);
        for (int i = 0; i < px.length; i += step) {
            int c = px[i];
            int a = (c >>> 24) & 0xFF;
            if (a <= 80) continue;
            int r = (c >>> 16) & 0xFF;
            int g = (c >>> 8) & 0xFF;
            int b = c & 0xFF;
            sum += 0.2126 * r + 0.7152 * g + 0.0722 * b;
            count++;
        }
        return count > 0 ? (float) (sum / count) : 128f;
    }

    static boolean detectNativeAlpha(Bitmap bmp) {
        if (!bmp.hasAlpha()) return false;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return false;
        int edgeSamples = 0;
        int transparentCount = 0;
        int stepX = Math.max(1, w / 24);
        int stepY = Math.max(1, h / 24);
        for (int x = 0; x < w; x += stepX) {
            edgeSamples += 2;
            if (((bmp.getPixel(x, 0) >>> 24) & 0xFF) < 220) transparentCount++;
            if (((bmp.getPixel(x, h - 1) >>> 24) & 0xFF) < 220) transparentCount++;
        }
        for (int y = 0; y < h; y += stepY) {
            edgeSamples += 2;
            if (((bmp.getPixel(0, y) >>> 24) & 0xFF) < 220) transparentCount++;
            if (((bmp.getPixel(w - 1, y) >>> 24) & 0xFF) < 220) transparentCount++;
        }
        return edgeSamples > 0 && (transparentCount * 100 >= edgeSamples * 2);
    }
}
