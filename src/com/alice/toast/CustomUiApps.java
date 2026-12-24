package com.alice.toast;
import iconkit.PackMapping;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Process;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.*;

/** Each launcher entry is independent, including aliases such as Contacts and Dialer. */
final class CustomUiApps {
    static final class Entry {
        final String label, id, keywords, toast, original;
        final String seriesId, seriesName, seriesTarget;
        final String regionBadge;
        final boolean auto, originalAuto;
        Entry(String label,String id,String toast,String original,boolean auto,boolean originalAuto) {
            this(label,id,toast,original,auto,originalAuto,null,null,null,null);
        }
        Entry(String label,String id,String toast,String original,boolean auto,boolean originalAuto,
              String seriesId,String seriesName,String seriesTarget) {
            this(label,id,toast,original,auto,originalAuto,seriesId,seriesName,seriesTarget,null);
        }
        Entry(String label,String id,String toast,String original,boolean auto,boolean originalAuto,
              String seriesId,String seriesName,String seriesTarget,String regionBadge) {
            this.label=label;
            this.id=id;
            this.toast=toast;
            this.original=original;
            this.auto=auto;
            this.originalAuto=originalAuto;
            this.seriesId=seriesId;
            this.seriesName=seriesName;
            this.seriesTarget=seriesTarget;
            this.regionBadge=regionBadge;
            keywords=(label+" "+id).toLowerCase(Locale.ROOT);
        }
        boolean byPackage(boolean prefer) {
            return prefer && original!=null ? originalAuto : auto;
        }
        boolean needsAdaptation(boolean saved, boolean prefer) {
            return !saved && toast==null && !(prefer && original!=null);
        }
        boolean isSeriesHit(Set<String> enabledSeries) {
            return seriesId!=null && seriesTarget!=null && enabledSeries!=null && enabledSeries.contains(seriesId);
        }
        boolean isRegionHit(Set<String> enabledSeries) {
            return regionBadge!=null && toast!=null && enabledSeries!=null && enabledSeries.contains(RegionSeries.SERIES_ID);
        }
        boolean isSeriesReplaced(Set<String> enabledSeries) {
            return isSeriesHit(enabledSeries) || isRegionHit(enabledSeries);
        }
        String effectiveSeriesLabel(Set<String> enabledSeries) {
            boolean sHit = isSeriesHit(enabledSeries);
            boolean rHit = isRegionHit(enabledSeries);
            if (sHit && rHit) return seriesName + " · 地区";
            if (rHit) return RegionSeries.SERIES_NAME;
            return seriesName != null ? seriesName : "";
        }
        String key(boolean prefer) {
            return prefer && original!=null ? "s/"+original : toast==null ? null : "t/"+toast;
        }
        String key(boolean prefer,Set<String> enabledSeries) {
            boolean sHit = isSeriesHit(enabledSeries);
            boolean rHit = isRegionHit(enabledSeries);
            if (rHit) {
                String baseTarget = sHit ? seriesTarget : toast;
                String synth = RegionSeries.syntheticId(baseTarget, regionBadge);
                if (synth != null) return "r/" + synth;
            }
            if (sHit) return "r/" + seriesTarget;
            return key(prefer);
        }
    }

    final List<Entry> entries;
    final Set<String> stale;

    private CustomUiApps(List<Entry> entries, Set<String> stale) {
        this.entries=entries;
        this.stale=stale;
    }

    CustomUiApps withoutStale(String id) {
        if(!stale.contains(id)) return this;
        List<Entry> nextEntries=new ArrayList<>(entries.size());
        for(Entry e:entries) if(!id.equals(e.id)) nextEntries.add(e);
        Set<String> nextStale=new HashSet<>(stale);
        nextStale.remove(id);
        return new CustomUiApps(nextEntries,nextStale);
    }

    static PackMapping.Labels launchers(Context app,boolean visibleOnly) {
        PackMapping.Labels labels=new PackMapping.Labels();
        if(!visibleOnly) labels.visible=new HashSet<>();
        PackageManager pm=app.getPackageManager();
        Intent[] intents=new Intent[]{
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                new Intent("vivo.intent.component.LAUNCHER")
        };
        int flags=visibleOnly?0:PackageManager.MATCH_DISABLED_COMPONENTS;
        String customPkg=app.getPackageName()+".custom";
        // Query standard launcher entries plus OEM custom-desktop system components (e.g. vivo 变形器).
        for(Intent query:intents) {
            for(ResolveInfo info:pm.queryIntentActivities(query,flags)) {
                if(info.activityInfo==null) continue;
                ApplicationInfo appInfo=info.activityInfo.applicationInfo;
                boolean isSystem=appInfo!=null && (appInfo.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
                if(!info.activityInfo.exported && !isSystem) continue;
                String pkg=info.activityInfo.packageName;
                ComponentName cn=new ComponentName(pkg,info.activityInfo.name);
                String id=cn.flattenToString();
                boolean isVisible=true;
                if(!visibleOnly) {
                    try {
                        int compState=pm.getComponentEnabledSetting(cn);
                        boolean compEnabled=compState==PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                || (compState==PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && info.activityInfo.enabled);
                        isVisible=compEnabled && appInfo!=null && appInfo.enabled && !pkg.equals(customPkg);
                    } catch(RuntimeException ignored) {
                        isVisible=info.activityInfo.enabled && !pkg.equals(customPkg);
                    }
                } else if(pkg.equals(customPkg)) {
                    continue;
                }
                if(isVisible && labels.visible!=null) labels.visible.add(id);
                if(labels.entries.containsKey(id)) continue;
                labels.entries.put(id,pkg);
                try {
                    CharSequence appLabelChar=appInfo==null?null:appInfo.loadLabel(pm);
                    String appLabelStr=appLabelChar==null?"":appLabelChar.toString().trim();
                    if(!labels.apps.containsKey(pkg)) labels.apps.put(pkg,appLabelStr);
                    CharSequence label=info.loadLabel(pm);
                    String labelStr=label==null?"":label.toString().trim();
                    if(labelStr.isEmpty() || labelStr.equals(pkg) || labelStr.equals(info.activityInfo.name)) {
                        labelStr=appLabelStr;
                    }
                    if(!labelStr.isEmpty()) labels.entries.put(id,labelStr);
                } catch(RuntimeException ignored) {
                    // Unavailable resources must not block exact component matching.
                }
            }
        }
        try {
            LauncherApps la=app.getSystemService(LauncherApps.class);
            if(la!=null) {
                for(LauncherActivityInfo lai:la.getActivityList(null,Process.myUserHandle())) {
                    ComponentName cn=lai.getComponentName();
                    String pkg=cn.getPackageName();
                    if(pkg.equals(customPkg)) continue;
                    String id=cn.flattenToString();
                    if(labels.visible!=null) labels.visible.add(id);
                    if(labels.entries.containsKey(id)) continue;
                    CharSequence lbl=lai.getLabel();
                    String resolved=lbl==null?"":lbl.toString().trim();
                    labels.entries.put(id,resolved.isEmpty()?pkg:resolved);
                    if(!labels.apps.containsKey(pkg)) {
                        CharSequence appLbl=lai.getApplicationInfo().loadLabel(pm);
                        labels.apps.put(pkg,appLbl==null?"":appLbl.toString());
                    }
                }
            }
        } catch(RuntimeException ignored) {
            // LauncherApps may be unavailable on restricted profiles or older OEM builds.
        }
        return labels;
    }

    static final class ActivityEntry {
        final String id, className, shortName, label;
        final boolean exported, enabled, inLauncher;
        ActivityEntry(String id, String className, String shortName, String label,
                      boolean exported, boolean enabled, boolean inLauncher) {
            this.id = id;
            this.className = className;
            this.shortName = shortName;
            this.label = label;
            this.exported = exported;
            this.enabled = enabled;
            this.inLauncher = inLauncher;
        }
    }

    static final class PackageEntry {
        final String packageName, label, version, keywords;
        final boolean isSystem, hasLauncherEntry;
        volatile List<ActivityEntry> activities;
        PackageEntry(String packageName, String label, String version, boolean isSystem,
                     boolean hasLauncherEntry, List<ActivityEntry> activities, String keywords) {
            this.packageName = packageName;
            this.label = label;
            this.version = version;
            this.isSystem = isSystem;
            this.hasLauncherEntry = hasLauncherEntry;
            this.activities = activities;
            this.keywords = keywords;
        }
    }

    static void supplementChoices(Context app, PackMapping.Labels labels, Set<String> selected) {
        if (selected == null || selected.isEmpty()) return;
        PackageManager pm = app.getPackageManager();
        for (String id : selected) {
            if (id == null || id.isEmpty() || labels.entries.containsKey(id)) continue;
            ComponentName cn = ComponentName.unflattenFromString(id);
            if (cn == null) continue;
            String pkg = cn.getPackageName();
            ApplicationInfo appInfo;
            try {
                appInfo = pm.getApplicationInfo(pkg, 0);
            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                continue;
            }
            String appLabelStr = pkg;
            try {
                CharSequence c = appInfo.loadLabel(pm);
                if (c != null && !c.toString().trim().isEmpty()) appLabelStr = c.toString().trim();
            } catch (RuntimeException ignored) {}
            String resolvedLabel = appLabelStr;
            try {
                ActivityInfo ai = pm.getActivityInfo(cn, PackageManager.MATCH_DISABLED_COMPONENTS);
                CharSequence lc = ai.loadLabel(pm);
                String ls = lc == null ? "" : lc.toString().trim();
                if (!ls.isEmpty() && !ls.equals(pkg) && !ls.equals(ai.name)) {
                    resolvedLabel = ls;
                }
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
            labels.entries.put(id, resolvedLabel);
            if (!labels.apps.containsKey(pkg)) labels.apps.put(pkg, appLabelStr);
            if (labels.visible != null) labels.visible.add(id);
        }
    }

    @SuppressWarnings("deprecation")
    private static String versionLabel(PackageInfo pi) {
        if (pi.versionName != null && !pi.versionName.isEmpty()) return pi.versionName;
        return String.valueOf(android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode);
    }

    static List<PackageEntry> listInstalledPackages(Context app, Set<String> launcherIds) {
        PackageManager pm = app.getPackageManager();
        String customPkg = app.getPackageName() + ".custom";
        Set<String> launcherPkgs = new HashSet<>();
        if (launcherIds != null) {
            for (String id : launcherIds) {
                int slash = id.indexOf('/');
                if (slash > 0) launcherPkgs.add(id.substring(0, slash));
            }
        }
        // Query lightweight package headers only to avoid Binder 1 MiB TransactionTooLargeException.
        List<PackageInfo> installed = pm.getInstalledPackages(0);
        List<PackageEntry> out = new ArrayList<>(installed.size());
        for (PackageInfo pi : installed) {
            String pkg = pi.packageName;
            if (pkg == null || pkg.equals(customPkg)) continue;
            ApplicationInfo appInfo = pi.applicationInfo;
            boolean isSystem = appInfo != null && (appInfo.flags
                    & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            String appLabel = pkg;
            if (appInfo != null) {
                try {
                    CharSequence c = appInfo.loadLabel(pm);
                    if (c != null && !c.toString().trim().isEmpty()) appLabel = c.toString().trim();
                } catch (RuntimeException ignored) {}
            }
            String version = versionLabel(pi);
            boolean hasLauncher = launcherPkgs.contains(pkg);
            String kw = (appLabel + " " + pkg).toLowerCase(Locale.ROOT);
            out.add(new PackageEntry(pkg, appLabel, version, isSystem, hasLauncher, null, kw));
        }
        Collator collator = Collator.getInstance(Locale.CHINA);
        out.sort((a, b) -> collator.compare(a.label, b.label));
        return out;
    }

    static List<ActivityEntry> loadPackageActivities(Context app, String pkg, String appLabel, Set<String> launcherIds) {
        if (pkg == null || pkg.isEmpty()) return Collections.emptyList();
        PackageManager pm = app.getPackageManager();
        PackageInfo pi;
        try {
            pi = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES | PackageManager.MATCH_DISABLED_COMPONENTS);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return Collections.emptyList();
        }
        if (pi.activities == null || pi.activities.length == 0) return Collections.emptyList();
        List<ActivityEntry> acts = new ArrayList<>(pi.activities.length);
        Set<String> seen = new HashSet<>();
        for (ActivityInfo ai : pi.activities) {
            if (ai == null || ai.name == null) continue;
            ComponentName cn = new ComponentName(pkg, ai.name);
            String id = cn.flattenToString();
            if (!seen.add(id)) continue;
            boolean inLauncher = launcherIds != null && launcherIds.contains(id);
            String shortName = ai.name.startsWith(pkg + ".")
                    ? ai.name.substring(pkg.length())
                    : (ai.name.contains(".") ? ai.name.substring(ai.name.lastIndexOf('.')) : ai.name);
            String actLabel = appLabel != null && !appLabel.isEmpty() ? appLabel : pkg;
            try {
                CharSequence lc = ai.loadLabel(pm);
                String ls = lc == null ? "" : lc.toString().trim();
                if (!ls.isEmpty() && !ls.equals(pkg) && !ls.equals(ai.name)) actLabel = ls;
            } catch (RuntimeException ignored) {}
            acts.add(new ActivityEntry(id, ai.name, shortName, actLabel, ai.exported, ai.enabled, inLauncher));
        }
        acts.sort((a, b) -> {
            if (a.inLauncher != b.inLauncher) return a.inLauncher ? -1 : 1;
            boolean aGood = a.exported && a.enabled;
            boolean bGood = b.exported && b.enabled;
            if (aGood != bGood) return aGood ? -1 : 1;
            if (a.enabled != b.enabled) return a.enabled ? -1 : 1;
            return a.className.compareTo(b.className);
        });
        return acts;
    }

    static Entry adHocEntry(Context app, String componentId, String fallbackLabel) {
        String label = fallbackLabel == null ? "" : fallbackLabel.trim();
        ComponentName cn = ComponentName.unflattenFromString(componentId);
        if (label.isEmpty() && cn != null) {
            PackageManager pm = app.getPackageManager();
            try {
                ActivityInfo ai = pm.getActivityInfo(cn, PackageManager.MATCH_DISABLED_COMPONENTS);
                CharSequence c = ai.loadLabel(pm);
                if (c != null && !c.toString().trim().isEmpty()) label = c.toString().trim();
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
            if (label.isEmpty()) {
                try {
                    ApplicationInfo info = pm.getApplicationInfo(cn.getPackageName(), 0);
                    CharSequence c = info.loadLabel(pm);
                    if (c != null && !c.toString().trim().isEmpty()) label = c.toString().trim();
                } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
            }
        }
        if (label.isEmpty()) label = cn != null ? cn.getPackageName() : componentId;
        return new Entry(label, componentId, null, null, false, false);
    }

    static Drawable loadPackageDrawable(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) return null;
        try {
            return context.getPackageManager().getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    CustomUiApps(Context app,Set<String> selected) throws Exception {
        this(new ArrayList<>(),new HashSet<>());
        PackMapping.Labels names=launchers(app,true);
        supplementChoices(app,names,selected);
        Map<String,String> labels=names.entries, originals=new HashMap<>(), aliasToBase=new HashMap<>();
        String[] tables=Product.SMARTISAN
                ? new String[]{"catalog.tsv","aliases.tsv","official-preferred.tsv"}
                : new String[]{"catalog.tsv","aliases.tsv"};
        for(String file:tables) {
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    app.getAssets().open(file),StandardCharsets.UTF_8))) {
                String line;
                while((line=reader.readLine())!=null) {
                    String[] row=line.split("\t",-1);
                    names.readRow(row);
                    if("aliases.tsv".equals(file) && row.length>=2 && !row[0].isEmpty() && !row[1].isEmpty()) {
                        aliasToBase.put(row[0],row[1]);
                    }
                    if(Product.SMARTISAN) {
                        String ref=row[row.length-1];
                        if(!ref.isEmpty()) originals.put(row[0],ref);
                    }
                }
            }
        }
        try(InputStream in=app.getAssets().open("launcher-labels.tsv")) {
            names.readAlternates(in);
        }
        SeriesIcons series=SeriesIcons.EMPTY;
        try(InputStream in=app.getAssets().open(SeriesIcons.ASSET_NAME)) {
            series=SeriesIcons.parse(in);
        } catch(java.io.IOException ignored) {
            // Optional table for older packs without series mappings.
        }
        RegionSeries regionSeries=RegionSeries.EMPTY;
        try(InputStream in=app.getAssets().open(RegionSeries.ASSET_NAME)) {
            regionSeries=RegionSeries.parse(in);
        } catch(java.io.IOException ignored) {
            // Optional table for older packs without regional badge mappings.
        }
        PackMapping rules=match(app,names,Collections.emptyMap());
        // Distinct base drawings (e.g. phone and dialer) can share one original.
        // Use the same resolution as the exporter for otherwise ambiguous entries.
        PackMapping preferred=Product.SMARTISAN?match(app,names,originals):null;
        for(Map.Entry<String,String> item:labels.entrySet()) {
            String id=item.getKey(), key=rules.drawableFor(id);
            String resolved=preferred==null?null:preferred.drawableFor(id);
            String original=resolved!=null && resolved.startsWith("s_") ? resolved : null;
            String baseId=key==null?null:aliasToBase.getOrDefault(key,key);
            SeriesIcons.Entry se=baseId==null?null:series.entryFor(baseId);
            RegionSeries.Entry re=regionSeries.entryForComponent(id);
            String badge=(re!=null && baseId!=null && re.iconId.equals(baseId))?re.badge:null;
            entries.add(new Entry(item.getValue(),id,key,original,rules.autoMatched().contains(id),
                    preferred!=null && preferred.autoMatched().contains(id),
                    se==null?null:se.seriesId,se==null?null:se.seriesName,se==null?null:se.targetId,badge));
        }
        // Keep stale choices removable even after the target app is uninstalled.
        for(String id:selected) if(!labels.containsKey(id)) {
            stale.add(id);
            entries.add(new Entry("未找到入口",id,null,null,false,false));
        }
        Collator collator=Collator.getInstance(Locale.CHINA);
        entries.sort((a,b)->collator.compare(a.label,b.label));
    }

    private static PackMapping match(Context app,PackMapping.Labels names,Map<String,String> preferred) throws Exception {
        try(InputStream input=app.getAssets().open("appfilter.xml")) {
            return new PackMapping(input,preferred,Collections.emptyMap(),names.entries.keySet(),names);
        }
    }
}
