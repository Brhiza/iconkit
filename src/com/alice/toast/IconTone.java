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
import java.util.Set;

/** Immutable tone parameters plus a per-icon override Profile shared across preview and export. */
final class IconTone implements PackWriter.Transform {
    static final int MIN_SCALE = 70, MAX_SCALE = 150, DEFAULT_SCALE = 100;
    static final IconTone DEFAULT = new IconTone(0, 0, 100, 0);
    final int brightness, warmth, saturation, contrast, scale;
    final ColorMatrixColorFilter filter;
    final boolean official, local;

    IconTone(int brightness, int warmth, int saturation, int contrast) {
        this(brightness, warmth, saturation, contrast, DEFAULT_SCALE, false, false);
    }

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local) {
        this.official = official;
        this.local = local;
        this.brightness = limit(brightness, -30, 30);
        this.warmth = limit(warmth, -40, 40);
        this.saturation = limit(saturation, 0, 160);
        this.contrast = limit(contrast, -30, 30);
        this.scale = limit(scale, MIN_SCALE, MAX_SCALE);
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
        filter = isColorDefault() ? null : new ColorMatrixColorFilter(matrix);
    }

    private static int limit(int n, int lo, int hi) { return Math.max(lo, Math.min(hi, n)); }
    boolean isColorDefault() { return brightness == 0 && warmth == 0 && saturation == 100 && contrast == 0; }
    boolean isDefault() { return isColorDefault() && scale == DEFAULT_SCALE; }
    float scaleFactor() { return scale / 100f; }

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

    String summary() {
        StringBuilder sb = new StringBuilder();
        if (scale != DEFAULT_SCALE) sb.append("大小 ").append(scale).append("%");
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
        return new IconTone(
            p.getInt("tone_light", 0),
            p.getInt("tone_temp", 0),
            p.getInt("tone_sat", 100),
            p.getInt("tone_contrast", 0),
            p.getInt("tone_scale", DEFAULT_SCALE),
            p.getBoolean("tone_official", false),
            p.getBoolean("tone_local", false));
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
            .apply();
    }

    @Override public boolean applies(String key) {
        return !isDefault() && key != null && (key.startsWith("t/") || key.startsWith("r/")
                || (Product.SMARTISAN && official && key.startsWith("s/"))
                || (local && key.startsWith("u/")));
    }

    private static final ThreadLocal<Paint> THREAD_PAINT = ThreadLocal.withInitial(Paint::new);

    static Bitmap applyBitmap(Bitmap source, IconTone t) {
        return applyBitmap(source, t, null);
    }

    static Bitmap applyBitmap(Bitmap source, IconTone t, IconBackdrop b) {
        int w = source.getWidth(), h = source.getHeight();
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setDensity(source.getDensity());
        Paint paint = THREAD_PAINT.get();
        paint.reset();
        paint.setFilterBitmap(true);
        paint.setAntiAlias(true);
        Canvas canvas = new Canvas(result);
        if (b != null && b.isEnabled()) {
            IconBackdrop.drawForegroundOnBackdrop(canvas, new RectF(0, 0, w, h), source, t, b, paint);
            return result;
        }
        paint.setColorFilter(t == null ? null : t.filter);
        if (t == null || t.scale == DEFAULT_SCALE) {
            canvas.drawBitmap(source, 0, 0, paint);
        } else {
            float f = t.scaleFactor(), hw = w * f / 2f, hh = h * f / 2f;
            canvas.drawBitmap(source, null, new RectF(w / 2f - hw, h / 2f - hh, w / 2f + hw, h / 2f + hh), paint);
        }
        return result;
    }

    private static void encodeStream(InputStream in, OutputStream out, IconTone active, IconBackdrop backdrop, boolean webpLossless)
            throws IOException {
        Bitmap source = BitmapFactory.decodeStream(in);
        if (source == null) throw new IOException("读取图标失败，请重新安装完整图标包");
        Bitmap result = null;
        try {
            Bitmap target = source;
            if ((active != null && !active.isDefault()) || (backdrop != null && backdrop.isEnabled())) {
                result = applyBitmap(source, active, backdrop);
                target = result;
            }
            Bitmap.CompressFormat format = (webpLossless && Build.VERSION.SDK_INT >= 30)
                    ? Bitmap.CompressFormat.WEBP_LOSSLESS
                    : Bitmap.CompressFormat.PNG;
            if (!target.compress(format, 100, out)) {
                throw new IOException("微调图标保存失败，请检查剩余空间");
            }
        } finally {
            if (result != null) result.recycle();
            source.recycle();
        }
    }

    @Override public void write(InputStream in, OutputStream out) throws IOException {
        encodeStream(in, out, this, null, false);
    }

    /** Combined global tone, adjustable backdrop, and per-icon overrides. Single-icon overrides take precedence over global. */
    static final class Profile implements PackWriter.Transform {
        static final String OVERRIDE_PREFIX = "tone_item:";
        final IconTone global;
        final IconBackdrop backdrop;
        final Map<String, IconTone> overrides;

        Profile(IconTone global, Map<String, IconTone> overrides) {
            this(global, IconBackdrop.NONE, overrides);
        }

        Profile(IconTone global, IconBackdrop backdrop, Map<String, IconTone> overrides) {
            this.global = global == null ? DEFAULT : global;
            this.backdrop = backdrop == null ? IconBackdrop.NONE : backdrop;
            Map<String, IconTone> copy = new LinkedHashMap<>();
            if (overrides != null) {
                for (Map.Entry<String, IconTone> e : overrides.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null && !e.getValue().isDefault()) {
                        copy.put(e.getKey(), e.getValue());
                    }
                }
            }
            this.overrides = Collections.unmodifiableMap(copy);
        }

        static Profile load(Context ctx) {
            return load(ctx.getSharedPreferences("personal_pack", Context.MODE_PRIVATE));
        }

        static Profile load(SharedPreferences p) {
            IconTone g = IconTone.load(p);
            IconBackdrop b = IconBackdrop.load(p);
            Map<String, IconTone> map = new LinkedHashMap<>();
            for (Map.Entry<String, ?> entry : p.getAll().entrySet()) {
                String k = entry.getKey();
                if (k.startsWith(OVERRIDE_PREFIX) && entry.getValue() instanceof String) {
                    String targetKey = k.substring(OVERRIDE_PREFIX.length());
                    if (!Product.SMARTISAN && targetKey.startsWith("s/")) continue;
                    IconTone t = decode((String) entry.getValue());
                    if (t != null) map.put(targetKey, t);
                }
            }
            return new Profile(g, b, map);
        }

        static void saveOverride(SharedPreferences p, String key, IconTone t) {
            if (key == null || key.isEmpty()) return;
            SharedPreferences.Editor ed = p.edit();
            if (t == null || t.isDefault()) ed.remove(OVERRIDE_PREFIX + key);
            else ed.putString(OVERRIDE_PREFIX + key, t.encode());
            ed.apply();
        }

        static void clearAllOverrides(SharedPreferences p) {
            SharedPreferences.Editor ed = p.edit();
            for (String k : p.getAll().keySet()) {
                if (k.startsWith(OVERRIDE_PREFIX)) ed.remove(k);
            }
            ed.apply();
        }

        IconTone resolve(String key) {
            if (key == null) return null;
            IconTone single = overrides.get(key);
            if (single != null) return single;
            return global.applies(key) ? global : null;
        }

        IconBackdrop resolveBackdrop(String key) {
            return backdrop.applies(key) ? backdrop : null;
        }

        boolean hasOverride(String key) {
            return key != null && overrides.containsKey(key);
        }

        int overrideCount() { return overrides.size(); }
        Set<String> overrideKeys() { return overrides.keySet(); }
        boolean hasAny() { return !global.isDefault() || backdrop.isEnabled() || !overrides.isEmpty(); }

        @Override public boolean applies(String key) {
            return resolve(key) != null || resolveBackdrop(key) != null;
        }

        @Override public boolean supportsWebpLossless() {
            return Build.VERSION.SDK_INT >= 30;
        }

        @Override public void write(InputStream in, OutputStream out) throws IOException {
            global.write(in, out);
        }

        @Override public void write(String key, InputStream in, OutputStream out) throws IOException {
            encodeStream(in, out, resolve(key), resolveBackdrop(key), false);
        }

        @Override public void writeWebp(String key, InputStream in, OutputStream out) throws IOException {
            encodeStream(in, out, resolve(key), resolveBackdrop(key), true);
        }
    }
}
