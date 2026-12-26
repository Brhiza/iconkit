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
 * Pure-Java parser and lookup table for assets/brand-colors.tsv.
 * Supplies curated dominant brand colors for monochromatic icon packs such as `line`.
 */
final class BrandColorTable {
    static final String ASSET_NAME = "brand-colors.tsv";
    static final BrandColorTable EMPTY = new BrandColorTable(Collections.emptyMap());

    private final Map<String, Integer> byIconId;

    BrandColorTable(Map<String, Integer> byIconId) {
        this.byIconId = Collections.unmodifiableMap(new LinkedHashMap<>(byIconId));
    }

    boolean isEmpty() {
        return byIconId.isEmpty();
    }

    int size() {
        return byIconId.size();
    }

    static BrandColorTable parse(InputStream in) throws IOException {
        if (in == null) return EMPTY;
        Map<String, Integer> map = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String iconId = line.substring(0, tab).trim();
                String rawHex = line.substring(tab + 1).trim();
                if (iconId.isEmpty()) continue;
                int tab2 = rawHex.indexOf('\t');
                if (tab2 >= 0) rawHex = rawHex.substring(0, tab2).trim();
                int color = parseHexColor(rawHex);
                if (color != 0) map.putIfAbsent(iconId, color);
            }
        }
        return map.isEmpty() ? EMPTY : new BrandColorTable(map);
    }

    int colorForKey(String key) {
        if (key == null || key.isEmpty() || byIconId.isEmpty()) return 0;
        String iconId;
        if (key.startsWith("t/")) {
            iconId = key.substring(2);
        } else if (key.startsWith("r/series_")) {
            iconId = key.substring("r/series_".length());
        } else if (key.startsWith("r/")) {
            String rest = key.substring(2);
            int sep = rest.indexOf("__");
            iconId = sep > 0 ? rest.substring(0, sep) : rest;
        } else if (key.indexOf('/') < 0) {
            iconId = key;
        } else {
            return 0;
        }
        Integer color = byIconId.get(iconId);
        return color == null ? 0 : color;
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
}
