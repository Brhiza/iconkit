package com.alice.toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java parser and lookup table for assets/glass-icon-tuning.tsv.
 * Provides internal curated per-icon visual tuning (brand tint, scale, material tint,
 * emboss, and wireframe glow deltas) so tricky icons look crisp on every preset out of the box.
 */
final class GlassIconTuning {
    static final String ASSET_NAME = "glass-icon-tuning.tsv";
    static final GlassIconTuning EMPTY = new GlassIconTuning(Collections.emptyMap());

    static final class Entry {
        final String iconId;
        final int brandTint;     // 0 when unset, else 0xFFRRGGBB
        final int scaleDelta;    // -20..20
        final int fgTintDelta;   // -40..40
        final int embossDelta;   // -40..40
        final int wireGlowDelta; // -40..50
        final String note;

        Entry(String iconId, int brandTint, int scaleDelta, int fgTintDelta,
              int embossDelta, int wireGlowDelta, String note) {
            this.iconId = iconId;
            this.brandTint = brandTint;
            this.scaleDelta = clamp(scaleDelta, -20, 20);
            this.fgTintDelta = clamp(fgTintDelta, -40, 40);
            this.embossDelta = clamp(embossDelta, -40, 40);
            this.wireGlowDelta = clamp(wireGlowDelta, -40, 50);
            this.note = note == null ? "" : note;
        }
    }

    private final Map<String, Entry> byIconId;

    GlassIconTuning(Map<String, Entry> byIconId) {
        this.byIconId = Collections.unmodifiableMap(new LinkedHashMap<>(byIconId));
    }

    boolean isEmpty() {
        return byIconId.isEmpty();
    }

    int size() {
        return byIconId.size();
    }

    static GlassIconTuning parse(InputStream in) throws IOException {
        if (in == null) return EMPTY;
        Map<String, Entry> map = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                String[] cols = line.split("\t", 7);
                if (cols.length < 6) continue;
                String iconId = cols[0].trim();
                if (iconId.isEmpty()) continue;
                int tint = parseHexColor(cols[1].trim());
                int scaleDelta = parseIntSafe(cols[2].trim(), 0);
                int fgTintDelta = parseIntSafe(cols[3].trim(), 0);
                int embossDelta = parseIntSafe(cols[4].trim(), 0);
                int wireGlowDelta = parseIntSafe(cols[5].trim(), 0);
                String note = cols.length >= 7 ? cols[6].trim() : "";
                map.putIfAbsent(iconId, new Entry(iconId, tint, scaleDelta, fgTintDelta, embossDelta, wireGlowDelta, note));
            }
        }
        return map.isEmpty() ? EMPTY : new GlassIconTuning(map);
    }

    Entry entryForKey(String key) {
        if (key == null || key.isEmpty() || byIconId.isEmpty()) return null;
        if (key.startsWith("t/")) {
            return byIconId.get(key.substring(2));
        }
        if (key.startsWith("r/series_")) {
            return byIconId.get(key.substring("r/series_".length()));
        }
        if (key.indexOf('/') < 0) {
            return byIconId.get(key);
        }
        return null;
    }

    IconBackdrop applyBackdrop(String key, IconBackdrop base) {
        if (base == null || !base.hasPlate()) return base;
        Entry entry = entryForKey(key);
        if (entry == null || entry.brandTint == 0) return base;
        return base.withTintOverride(entry.brandTint);
    }

    IconTone applyTone(String key, IconTone base, IconBackdrop resolvedBackdrop) {
        Entry entry = entryForKey(key);
        if (entry == null) return base;
        boolean hasPlate = resolvedBackdrop != null && resolvedBackdrop.hasPlate();
        if (base == null && !hasPlate) return null;
        if (base == null && hasPlate && entry.scaleDelta == 0
                && entry.fgTintDelta == 0 && entry.embossDelta == 0 && entry.wireGlowDelta == 0) {
            return null;
        }
        IconTone src = base == null ? IconTone.DEFAULT : base;
        int nextScale = clamp(src.scale + entry.scaleDelta, IconTone.MIN_SCALE, IconTone.MAX_SCALE);
        int effFg = src.resolvedFgStyle(resolvedBackdrop);
        if (effFg == IconTone.FG_AUTO && resolvedBackdrop != null && resolvedBackdrop.isGlass()) {
            effFg = IconTone.FG_FROSTED_WHITE;
        }
        int nextFgTint = src.fgTint;
        if (entry.fgTintDelta != 0 && effFg >= IconTone.FG_FROSTED_WHITE) {
            nextFgTint = clamp(src.fgTint + entry.fgTintDelta, 0, 100);
        }
        int nextEmboss = src.fgEmboss;
        if (entry.embossDelta != 0 && (src.fgEmboss > 0
                || effFg == IconTone.FG_FROSTED_WHITE
                || effFg == IconTone.FG_DUOTONE
                || effFg == IconTone.FG_MONO_CUSTOM
                || effFg == IconTone.FG_METAL_RELIEF)) {
            nextEmboss = clamp(src.fgEmboss + entry.embossDelta, 0, 100);
        }
        int nextGlow = src.fgGlow;
        if (entry.wireGlowDelta != 0 && (src.isOutlineStyle()
                || (resolvedBackdrop != null && resolvedBackdrop.isOutline()))) {
            nextGlow = clamp(src.fgGlow + entry.wireGlowDelta, 0, 100);
        }
        if (nextScale == src.scale && nextFgTint == src.fgTint
                && nextEmboss == src.fgEmboss && nextGlow == src.fgGlow) {
            return base;
        }
        return new IconTone(
                src.brightness, src.warmth, src.saturation, src.contrast, nextScale,
                src.official, src.local,
                src.fgStyle, src.fgCustomColor, src.fgOpacity, nextFgTint,
                nextEmboss, nextGlow, src.fgShadow, src.fgLightAngle,
                src.fgSecondaryColor, src.colorHarmony, src.colorHarmonyStrength);
    }

    private static int parseHexColor(String raw) {
        if (raw == null || raw.isEmpty() || "-".equals(raw)) return 0;
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        if (hex.length() != 6) return 0;
        try {
            return 0xFF000000 | Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parseIntSafe(String raw, int fallback) {
        if (raw == null || raw.isEmpty()) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int clamp(int n, int lo, int hi) {
        return Math.max(lo, Math.min(hi, n));
    }
}
