package com.alice.toast;

import android.content.Context;
import iconkit.PackMapping;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Process-wide singleton repository caching parsed asset tables (catalog, aliases,
 * launcher-labels, search-aliases, no-launcher, series, region-series, official tables).
 * Avoids repeated cold-start asset I/O and duplicate parsing across UI and app matching.
 */
final class PackAssetsRepository {
    static final class Snapshot {
        final List<String> catalogLines;
        final List<String> officialVariantLines;
        final Map<String, String> aliasToBase;
        final Map<String, String> searchAliases;
        final Map<String, String> noLauncherNotes;
        final Map<String, String> originalRefs;
        final List<String[]> catalogRows;
        final List<String[]> aliasRows;
        final List<String[]> officialPreferredRows;
        final List<String[]> launcherLabelRows;
        final SeriesIcons seriesIcons;
        final RegionSeries regionSeries;
        final PackMapping.RawAppFilter rawAppFilter;

        Snapshot(List<String> catalogLines, List<String> officialVariantLines,
                 Map<String, String> aliasToBase, Map<String, String> searchAliases,
                 Map<String, String> noLauncherNotes, Map<String, String> originalRefs,
                 List<String[]> catalogRows, List<String[]> aliasRows,
                 List<String[]> officialPreferredRows, List<String[]> launcherLabelRows,
                 SeriesIcons seriesIcons, RegionSeries regionSeries, PackMapping.RawAppFilter rawAppFilter) {
            this.catalogLines = Collections.unmodifiableList(catalogLines);
            this.officialVariantLines = Collections.unmodifiableList(officialVariantLines);
            this.aliasToBase = Collections.unmodifiableMap(aliasToBase);
            this.searchAliases = Collections.unmodifiableMap(searchAliases);
            this.noLauncherNotes = Collections.unmodifiableMap(noLauncherNotes);
            this.originalRefs = Collections.unmodifiableMap(originalRefs);
            this.catalogRows = Collections.unmodifiableList(catalogRows);
            this.aliasRows = Collections.unmodifiableList(aliasRows);
            this.officialPreferredRows = Collections.unmodifiableList(officialPreferredRows);
            this.launcherLabelRows = Collections.unmodifiableList(launcherLabelRows);
            this.seriesIcons = seriesIcons;
            this.regionSeries = regionSeries;
            this.rawAppFilter = rawAppFilter;
        }

        void populateLabels(PackMapping.Labels labels) {
            for (String[] row : catalogRows) labels.readRow(row);
            for (String[] row : aliasRows) labels.readRow(row);
            if (Product.SMARTISAN) {
                for (String[] row : officialPreferredRows) labels.readRow(row);
            }
        }
    }

    private static volatile Snapshot sSnapshot;

    private PackAssetsRepository() {}

    static Snapshot load(Context context) throws IOException {
        Snapshot cached = sSnapshot;
        if (cached != null) return cached;
        synchronized (PackAssetsRepository.class) {
            if (sSnapshot != null) return sSnapshot;
            Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            sSnapshot = readFromAssets(app);
            return sSnapshot;
        }
    }

    private static Snapshot readFromAssets(Context ctx) throws IOException {
        List<String> catalogLines = new ArrayList<>(4096);
        List<String[]> catalogRows = new ArrayList<>(4096);
        Map<String, String> originalRefs = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("catalog.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                catalogLines.add(line);
                String[] row = line.split("\t", -1);
                catalogRows.add(row);
                if (Product.SMARTISAN && row.length >= 5 && !row[4].isEmpty()) {
                    originalRefs.put(row[0], row[4]);
                }
            }
        }

        List<String[]> aliasRows = new ArrayList<>();
        Map<String, String> aliasToBase = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("aliases.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] row = line.split("\t", -1);
                aliasRows.add(row);
                if (row.length >= 2 && !row[0].isEmpty() && !row[1].isEmpty()) {
                    aliasToBase.put(row[0], row[1]);
                }
                if (Product.SMARTISAN && row.length >= 3 && !row[2].isEmpty()) {
                    originalRefs.put(row[0], row[2]);
                }
            }
        } catch (IOException ignored) {}

        List<String> officialVariantLines = new ArrayList<>();
        List<String[]> officialPreferredRows = new ArrayList<>();
        if (Product.SMARTISAN) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    ctx.getAssets().open("official-variants.tsv"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (!line.isEmpty()) officialVariantLines.add(line);
                }
            } catch (IOException ignored) {}
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    ctx.getAssets().open("official-preferred.tsv"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    String[] row = line.split("\t", -1);
                    officialPreferredRows.add(row);
                    if (row.length >= 2 && !row[1].isEmpty()) {
                        originalRefs.put(row[0], row[1]);
                    }
                }
            } catch (IOException ignored) {}
        }

        Map<String, String> searchAliases = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("search-aliases.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] row = line.split("\t", 2);
                if (row.length == 2) searchAliases.put(row[0], row[1]);
            }
        } catch (IOException ignored) {}

        Map<String, String> noLauncherNotes = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("no-launcher.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] row = line.split("\t");
                if (row.length >= 4) {
                    noLauncherNotes.put(row[0], row[1] + " " + row[2] + " · " + row[3]);
                }
            }
        } catch (IOException ignored) {}

        List<String[]> launcherLabelRows = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("launcher-labels.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isEmpty()) launcherLabelRows.add(line.split("\t", -1));
            }
        } catch (IOException ignored) {}

        SeriesIcons seriesIcons = SeriesIcons.EMPTY;
        try (InputStream in = ctx.getAssets().open(SeriesIcons.ASSET_NAME)) {
            seriesIcons = SeriesIcons.parse(in);
        } catch (IOException ignored) {}

        RegionSeries regionSeries = RegionSeries.EMPTY;
        try (InputStream in = ctx.getAssets().open(RegionSeries.ASSET_NAME)) {
            regionSeries = RegionSeries.parse(in);
        } catch (IOException ignored) {}

        PackMapping.RawAppFilter rawAppFilter;
        try (InputStream in = ctx.getAssets().open("appfilter.xml")) {
            rawAppFilter = PackMapping.parse(in);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("图标包映射表解析失败，请重新安装完整图标包", e);
        }

        return new Snapshot(catalogLines, officialVariantLines, aliasToBase, searchAliases,
                noLauncherNotes, originalRefs, catalogRows, aliasRows, officialPreferredRows,
                launcherLabelRows, seriesIcons, regionSeries, rawAppFilter);
    }
}
