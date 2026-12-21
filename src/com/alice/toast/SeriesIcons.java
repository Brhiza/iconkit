package com.alice.toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Parses assets/series-icons.tsv (4-column TSV, no header:
 * icon_id \t series_id \t series_name \t target_generic_id).
 * Pure Java with zero Android dependencies so unit tests and PackWriter reuse it cleanly.
 */
public final class SeriesIcons {
    public static final String ASSET_NAME = "series-icons.tsv";

    private static final List<String> ORDERED_SERIES = Arrays.asList(
            "bank", "drive", "video", "music",
            "ai", "browser", "proxy", "mail",
            "reader", "shop", "note", "camera",
            "store"
    );

    public static final SeriesIcons EMPTY = new SeriesIcons(Collections.emptyList());

    public static final class Entry {
        public final String iconId;
        public final String seriesId;
        public final String seriesName;
        public final String targetId;

        public Entry(String iconId, String seriesId, String seriesName, String targetId) {
            this.iconId = iconId;
            this.seriesId = seriesId;
            this.seriesName = seriesName;
            this.targetId = targetId;
        }
    }

    public static final class Group {
        public final String id;
        public final String name;
        public final int count;
        public final List<String> previewTargets;

        public Group(String id, String name, int count, List<String> previewTargets) {
            this.id = id;
            this.name = name;
            this.count = count;
            this.previewTargets = Collections.unmodifiableList(previewTargets);
        }
    }

    private final List<Entry> entries;
    private final Map<String, Entry> byIconId;
    private final List<Group> groups;

    public SeriesIcons(List<Entry> entries) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        Map<String, Entry> map = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Set<String>> previews = new LinkedHashMap<>();
        for (Entry e : entries) {
            if (e == null || e.iconId.isEmpty() || e.seriesId.isEmpty() || e.targetId.isEmpty()) continue;
            map.putIfAbsent(e.iconId, e);
            names.putIfAbsent(e.seriesId, e.seriesName.isEmpty() ? e.seriesId : e.seriesName);
            counts.merge(e.seriesId, 1, Integer::sum);
            previews.computeIfAbsent(e.seriesId, k -> new LinkedHashSet<>()).add(e.targetId);
        }
        this.byIconId = Collections.unmodifiableMap(map);
        List<Group> built = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String sid : ORDERED_SERIES) {
            if (counts.containsKey(sid)) {
                seen.add(sid);
                built.add(new Group(sid, names.get(sid), counts.get(sid), new ArrayList<>(previews.get(sid))));
            }
        }
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            String sid = e.getKey();
            if (!seen.contains(sid)) {
                built.add(new Group(sid, names.get(sid), e.getValue(), new ArrayList<>(previews.get(sid))));
            }
        }
        this.groups = Collections.unmodifiableList(built);
    }

    public static SeriesIcons parse(InputStream input) throws IOException {
        if (input == null) return EMPTY;
        List<Entry> list = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                if (f.length != 4) continue;
                String iconId = f[0].trim();
                String seriesId = f[1].trim();
                String seriesName = f[2].trim();
                String targetId = f[3].trim();
                if (!iconId.isEmpty() && !seriesId.isEmpty() && !targetId.isEmpty()) {
                    list.add(new Entry(iconId, seriesId, seriesName, targetId));
                }
            }
        }
        return list.isEmpty() ? EMPTY : new SeriesIcons(list);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public List<Entry> entries() {
        return entries;
    }

    public List<Group> groups() {
        return groups;
    }

    public Entry entryFor(String iconId) {
        return iconId == null ? null : byIconId.get(iconId);
    }

    public Map<String, String> overridesFor(Set<String> enabledSeries) {
        if (enabledSeries == null || enabledSeries.isEmpty() || entries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (Entry e : entries) {
            if (enabledSeries.contains(e.seriesId)) {
                out.put(e.iconId, e.targetId);
            }
        }
        return out;
    }

    public List<Entry> entriesFor(Set<String> enabledSeries) {
        if (enabledSeries == null || enabledSeries.isEmpty() || entries.isEmpty()) {
            return Collections.emptyList();
        }
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) {
            if (enabledSeries.contains(e.seriesId)) out.add(e);
        }
        return out;
    }
}
