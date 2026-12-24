package com.alice.toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses assets/region-series.tsv (4-column TSV, no header:
 * package \t base_icon_id \t badge_text \t label).
 * Pure Java with zero Android dependencies so JVM tests and PackWriter reuse it cleanly.
 */
public final class RegionSeries {
    public static final String ASSET_NAME = "region-series.tsv";
    public static final String SERIES_ID = "region";
    public static final String SERIES_NAME = "地区系列";
    public static final String SYNTH_PREFIX = "region_";
    public static final String SYNTH_DELIM = "__u";

    public static final RegionSeries EMPTY = new RegionSeries(Collections.emptyList());

    public static final class Entry {
        public final String packageName;
        public final String iconId;
        public final String badge;
        public final String label;

        public Entry(String packageName, String iconId, String badge, String label) {
            this.packageName = packageName;
            this.iconId = iconId;
            this.badge = badge;
            this.label = label;
        }
    }

    public static final class Spec {
        public final String baseDrawableId;
        public final String badge;

        public Spec(String baseDrawableId, String badge) {
            this.baseDrawableId = baseDrawableId;
            this.badge = badge;
        }
    }

    private final List<Entry> entries;
    private final Map<String, Entry> byPackage;

    public RegionSeries(List<Entry> entries) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        Map<String, Entry> map = new LinkedHashMap<>();
        for (Entry e : entries) {
            if (e == null || e.packageName.isEmpty() || e.iconId.isEmpty() || e.badge.isEmpty()) continue;
            map.putIfAbsent(e.packageName, e);
        }
        this.byPackage = Collections.unmodifiableMap(map);
    }

    public static RegionSeries parse(InputStream input) throws IOException {
        if (input == null) return EMPTY;
        List<Entry> list = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                if (f.length != 4) continue;
                String pkg = f[0].trim();
                String iconId = f[1].trim();
                String badge = f[2].trim();
                String label = f[3].trim();
                if (!pkg.isEmpty() && !iconId.isEmpty() && !badge.isEmpty()) {
                    list.add(new Entry(pkg, iconId, badge, label));
                }
            }
        }
        return list.isEmpty() ? EMPTY : new RegionSeries(list);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public List<Entry> entries() {
        return entries;
    }

    public Entry entryForPackage(String packageName) {
        return packageName == null ? null : byPackage.get(packageName);
    }

    public Entry entryForComponent(String componentFlat) {
        if (componentFlat == null) return null;
        int slash = componentFlat.indexOf('/');
        String pkg = slash > 0 ? componentFlat.substring(0, slash) : componentFlat;
        return byPackage.get(pkg);
    }

    public static String syntheticId(String baseDrawableId, String badge) {
        if (baseDrawableId == null || baseDrawableId.isEmpty() || badge == null || badge.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(
                SYNTH_PREFIX.length() + baseDrawableId.length() + SYNTH_DELIM.length() + badge.length() * 5);
        sb.append(SYNTH_PREFIX).append(baseDrawableId).append(SYNTH_DELIM);
        boolean first = true;
        for (int i = 0; i < badge.length(); ) {
            int cp = badge.codePointAt(i);
            if (!first) sb.append('_');
            sb.append(Integer.toHexString(cp));
            first = false;
            i += Character.charCount(cp);
        }
        return sb.toString();
    }

    public static Spec parseSynthetic(String id) {
        if (id == null || !id.startsWith(SYNTH_PREFIX)) return null;
        String body = id.substring(SYNTH_PREFIX.length());
        // Unambiguous delimiter format: region_<baseDrawableId>__u<hex1>_<hex2>...
        int delimIdx = body.lastIndexOf(SYNTH_DELIM);
        if (delimIdx > 0) {
            String baseId = body.substring(0, delimIdx);
            String hexPart = body.substring(delimIdx + SYNTH_DELIM.length());
            if (baseId.isEmpty() || hexPart.isEmpty()) return null;
            String[] segs = hexPart.split("_", -1);
            if (segs.length == 0 || segs.length > 4) return null;
            StringBuilder badge = new StringBuilder(segs.length);
            for (String seg : segs) {
                if (seg.isEmpty() || seg.length() > 6 || !isLowerHex(seg)) return null;
                int cp = Integer.parseInt(seg, 16);
                if (!Character.isValidCodePoint(cp)) return null;
                badge.appendCodePoint(cp);
            }
            return new Spec(baseId, badge.toString());
        }
        // Legacy fallback for previously saved region_<baseDrawableId>_<hex> keys.
        List<Integer> cps = new ArrayList<>();
        int end = body.length();
        while (end > 0) {
            int idx = body.lastIndexOf('_', end - 1);
            if (idx <= 0) break;
            String seg = body.substring(idx + 1, end);
            if (seg.length() < 2 || seg.length() > 6 || !isLowerHex(seg)) break;
            int cp = Integer.parseInt(seg, 16);
            if (!Character.isValidCodePoint(cp)) break;
            cps.add(cp);
            end = idx;
            if (cps.size() >= 4) break;
        }
        if (cps.isEmpty() || end <= 0) return null;
        String baseId = body.substring(0, end);
        if (baseId.isEmpty()) return null;
        Collections.reverse(cps);
        StringBuilder badge = new StringBuilder();
        for (int cp : cps) badge.appendCodePoint(cp);
        return new Spec(baseId, badge.toString());
    }

    private static boolean isLowerHex(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    /**
     * Build per-package overrides (pkg/baseIconId -> region_base_hex) stacked cleanly
     * on top of any already-enabled series overrides (e.g. bank + region).
     */
    public Map<String, String> overridesFor(Map<String, String> existingSeriesOverrides) {
        if (entries.isEmpty()) return Collections.emptyMap();
        Map<String, String> out = new LinkedHashMap<>();
        for (Entry e : entries) {
            String baseTarget = existingSeriesOverrides != null
                    ? existingSeriesOverrides.getOrDefault(e.iconId, e.iconId)
                    : e.iconId;
            String synth = syntheticId(baseTarget, e.badge);
            if (synth != null) {
                out.put(e.packageName + "/" + e.iconId, synth);
            }
        }
        return out;
    }

    /** Select up to limit distinct-badge preview entries for UI sheets. */
    public List<Entry> previewEntries(int limit) {
        if (limit <= 0 || entries.isEmpty()) return Collections.emptyList();
        List<Entry> out = new ArrayList<>();
        // Pick a balanced sample across different canonical icons first.
        Map<String, List<Entry>> byIcon = new LinkedHashMap<>();
        for (Entry e : entries) {
            byIcon.computeIfAbsent(e.iconId, k -> new ArrayList<>()).add(e);
        }
        int round = 0;
        while (out.size() < limit) {
            boolean added = false;
            for (List<Entry> list : byIcon.values()) {
                if (round < list.size()) {
                    out.add(list.get(round));
                    added = true;
                    if (out.size() >= limit) break;
                }
            }
            if (!added) break;
            round++;
        }
        return out;
    }
}
