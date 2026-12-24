package com.alice.toast;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** Shared thumbnail/full icon decoder with cached R.drawable IDs and backdrop preview cache. */
final class IconLoader {
    private static final Pattern STRICT_KEY = Pattern.compile("[tsr]/[a-zA-Z0-9_]+");
    private final Context app;
    private final LruCache<String, Bitmap> cache;
    private final LruCache<String, Bitmap> packCache;
    private final LruCache<String, Bitmap> backdropCache;
    private final ConcurrentHashMap<String, Integer> resIds = new ConcurrentHashMap<>();
    private final ExecutorService executor;
    private volatile boolean preloaded;

    IconLoader(Context context) {
        app = context.getApplicationContext();
        int maxMem = (int) Math.min(48L * 1024 * 1024, Math.max(20L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8));
        cache = new LruCache<String, Bitmap>(maxMem) {
            @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
        };
        packCache = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
            @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
        };
        backdropCache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
            @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
        };
        int threads = Math.min(4, Math.max(2, Runtime.getRuntime().availableProcessors() / 2));
        executor = Executors.newFixedThreadPool(threads);
    }

    static boolean isValidKey(String key) {
        return key != null && STRICT_KEY.matcher(key).matches();
    }

    void preloadResIds() {
        if (preloaded || executor.isShutdown()) return;
        preloaded = true;
        executor.execute(() -> {
            try {
                for (Field field : R.drawable.class.getFields()) {
                    if (field.getType() == int.class) {
                        resIds.putIfAbsent(field.getName(), field.getInt(null));
                    }
                }
            } catch (Throwable ignored) {
                // Fall back to cached getIdentifier lookups.
            }
        });
    }

    InputStream openIcon(String key) throws IOException {
        return openIconStatic(app, key, resIds);
    }

    static InputStream openIconStatic(Context context, String key) throws IOException {
        return openIconStatic(context, key, null);
    }

    private static InputStream openIconStatic(Context context, String key, ConcurrentHashMap<String, Integer> resCache)
            throws IOException {
        if (key != null && key.startsWith("u/")) return new FileInputStream(LocalIcons.file(context, key));
        if (!isValidKey(key)) throw new FileNotFoundException();
        String id = key.substring(2);
        if (key.startsWith("s/")) {
            if (!Product.SMARTISAN) throw new FileNotFoundException();
            return context.getAssets().open("smartisan/" + id + ".png");
        }
        if (key.startsWith("r/")) {
            try { return context.getAssets().open("series/" + id + ".webp"); }
            catch (IOException ignored) { return context.getAssets().open("series/" + id + ".png"); }
        }
        Integer cached = resCache == null ? null : resCache.get(id);
        int res;
        if (cached != null) {
            res = cached;
        } else {
            res = context.getResources().getIdentifier(id, "drawable", context.getPackageName());
            if (resCache != null) resCache.put(id, res);
        }
        if (res == 0) throw new FileNotFoundException();
        return context.getResources().openRawResource(res);
    }

    boolean hasOriginalAsset(String id) {
        if (!Product.SMARTISAN || id == null || !id.matches("[a-zA-Z0-9_]+")) return false;
        try (InputStream ignored = app.getAssets().open("smartisan/" + id + ".png")) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    Bitmap getCachedThumbnail(String key, int targetPx) {
        return key == null ? null : cache.get("t:" + targetPx + ":" + key);
    }

    Bitmap getCachedFull(String key) {
        return key == null ? null : cache.get("f:" + key);
    }

    Bitmap loadThumbnailSync(String key, int targetPx) {
        if (key == null) return null;
        String cacheKey = "t:" + targetPx + ":" + key;
        Bitmap cached = cache.get(cacheKey);
        if (cached != null) return cached;
        Bitmap loaded = decodeSampled(key, targetPx);
        if (loaded != null) cache.put(cacheKey, loaded);
        return loaded;
    }

    Bitmap loadFullSync(String key) {
        if (key == null) return null;
        Bitmap cached = getCachedFull(key);
        if (cached != null) return cached;
        Bitmap loaded = decodeSampled(key, 0);
        if (loaded != null) cache.put("f:" + key, loaded);
        return loaded;
    }

    Bitmap loadPackPreviewSync(IconSources.PackIcons pack, String name, int targetPx) {
        String cacheKey = pack.pkg + ":" + name + ":" + targetPx;
        Bitmap cached = packCache.get(cacheKey);
        if (cached != null) return cached;
        try {
            Bitmap loaded = pack.bitmap(name, targetPx);
            if (loaded != null) packCache.put(cacheKey, loaded);
            return loaded;
        } catch (RuntimeException e) {
            return null;
        }
    }

    Bitmap getCachedLauncherIcon(String component, int targetPx) {
        return component == null ? null : packCache.get("app:" + targetPx + ":" + component);
    }

    Bitmap loadLauncherIconSync(String component, int targetPx) {
        if (component == null) return null;
        String cacheKey = "app:" + targetPx + ":" + component;
        Bitmap cached = packCache.get(cacheKey);
        if (cached != null) return cached;
        android.graphics.drawable.Drawable drawable = RedrawStore.loadLauncherDrawable(app, component);
        if (drawable == null) return null;
        try {
            Bitmap loaded = LocalIcons.render(drawable, targetPx);
            if (loaded != null) packCache.put(cacheKey, loaded);
            return loaded;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    Bitmap getBackdropPreview(String cacheKey) {
        Bitmap bmp = backdropCache.get(cacheKey);
        return (bmp != null && !bmp.isRecycled()) ? bmp : null;
    }

    void putBackdropPreview(String cacheKey, Bitmap bmp) {
        if (bmp != null && !bmp.isRecycled()) backdropCache.put(cacheKey, bmp);
    }

    void trimMemory(boolean aggressive) {
        backdropCache.evictAll();
        if (aggressive) {
            cache.evictAll();
            packCache.evictAll();
        } else {
            cache.trimToSize(cache.maxSize() / 2);
            packCache.trimToSize(packCache.maxSize() / 2);
        }
    }

    void execute(Runnable task) {
        if (!executor.isShutdown()) executor.execute(task);
    }

    private Bitmap decodeSampled(String key, int maxEdge) {
        try {
            RegionSeries.Spec regionSpec = (key != null && key.startsWith("r/"))
                    ? RegionSeries.parseSynthetic(key.substring(2)) : null;
            String baseKey = key;
            if (regionSpec != null) {
                baseKey = (regionSpec.baseDrawableId.startsWith("series_") ? "r/" : "t/")
                        + regionSpec.baseDrawableId;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            if (maxEdge > 0 && regionSpec == null) {
                opts.inJustDecodeBounds = true;
                try (InputStream bounds = openIcon(baseKey)) {
                    BitmapFactory.decodeStream(bounds, null, opts);
                }
                int longest = Math.max(opts.outWidth, opts.outHeight);
                if (longest <= 0) return null;
                int sample = 1;
                while (longest / (sample * 2) >= maxEdge) sample *= 2;
                opts.inJustDecodeBounds = false;
                opts.inSampleSize = sample;
            }
            opts.inScaled = false;
            Bitmap bitmap;
            try (InputStream in = openIcon(baseKey)) {
                bitmap = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bitmap == null) return null;
            if (regionSpec != null) {
                Bitmap badged = RegionBadge.apply(bitmap, regionSpec.badge);
                if (badged != bitmap) {
                    bitmap.recycle();
                    bitmap = badged;
                }
            }
            if (maxEdge > 0) {
                int w = bitmap.getWidth(), h = bitmap.getHeight();
                int longest = Math.max(w, h);
                if (longest > maxEdge) {
                    float scale = (float) maxEdge / longest;
                    Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                            Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), true);
                    if (scaled != bitmap) {
                        bitmap.recycle();
                        bitmap = scaled;
                    }
                }
            }
            bitmap.setHasMipMap(true);
            return bitmap;
        } catch (IOException | android.content.res.Resources.NotFoundException | OutOfMemoryError ex) {
            return null;
        }
    }

    void shutdown() {
        executor.shutdownNow();
        backdropCache.evictAll();
    }
}
