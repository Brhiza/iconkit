package com.alice.toast;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.util.Xml;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.xmlpull.v1.XmlPullParser;

/** Pure data loaders for installed third-party icon packs and app launcher icons. */
final class IconSources {
    private IconSources() {}

    static Map<String, String> installedPacks(Context context) {
        PackageManager pm = context.getPackageManager();
        Map<String, String> packs = new LinkedHashMap<>();
        String self = context.getPackageName();
        for (String action : new String[]{
            "org.adw.ActivityStarter.THEMES", "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME", "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme"
        }) {
            for (ResolveInfo info : pm.queryIntentActivities(new Intent(action), 0)) {
                String pkg = info.activityInfo.packageName;
                if (!pkg.equals(self) && !pkg.equals(self + ".custom")) {
                    packs.put(pkg, info.activityInfo.applicationInfo.loadLabel(pm).toString());
                }
            }
        }
        return packs;
    }

    static Bitmap readAppIcon(Context context, String target) throws PackageManager.NameNotFoundException {
        ComponentName cn = ComponentName.unflattenFromString(target);
        if (cn == null) return null;
        return LocalIcons.render(context.getPackageManager().getActivityIcon(cn), 384);
    }

    static final class PackIcons {
        private static final Pattern NAME_PATTERN = Pattern.compile("[a-zA-Z0-9_]+");
        final Resources resources;
        final String pkg;
        final Set<String> names = new LinkedHashSet<>();
        private final Map<String, Integer> resolvedIds = new LinkedHashMap<>();

        PackIcons(Context context, String pkg, String target) throws Exception {
            this.pkg = pkg;
            resources = context.getPackageManager().getResourcesForApplication(pkg);
            Set<String> collected = new LinkedHashSet<>();
            for (String index : new String[]{"appfilter", "drawable"}) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException("已取消读取图标包");
                int id = resources.getIdentifier(index, "xml", pkg);
                if (id != 0) {
                    try (XmlResourceParser parser = resources.getXml(id)) {
                        read(parser, target, collected);
                    } catch (Exception ignored) {}
                }
                ContextAssets.read(resources, index, parser -> read(parser, target, collected));
            }
            int icons = resources.getIdentifier("icon_pack", "array", pkg);
            if (icons != 0) {
                try {
                    for (String name : resources.getStringArray(icons)) add(collected, name);
                } catch (Resources.NotFoundException ignored) {}
            }
            names.addAll(collected);
            for (java.util.Iterator<String> it = names.iterator(); it.hasNext(); ) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException("已取消读取图标包");
                String name = it.next();
                int resId = lookupResource(name);
                if (resId == 0) it.remove();
                else resolvedIds.put(name, resId);
            }
        }

        private void read(XmlPullParser parser, String target, Set<String> collected) throws Exception {
            int entries = 0;
            while (parser.next() != XmlPullParser.END_DOCUMENT && entries++ < 150000) {
                if ((entries & 1023) == 0 && Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("已取消读取图标包");
                }
                if (parser.getEventType() != XmlPullParser.START_TAG || !"item".equals(parser.getName())) continue;
                String name = parser.getAttributeValue(null, "drawable");
                String component = parser.getAttributeValue(null, "component");
                if (target != null && component != null && component.startsWith("ComponentInfo{") && component.endsWith("}")) {
                    ComponentName c = ComponentName.unflattenFromString(component.substring(14, component.length() - 1));
                    if (c != null && c.flattenToString().equals(target)) add(names, name);
                }
                add(collected, name);
            }
        }

        private void add(Set<String> dest, String name) {
            if (name != null && NAME_PATTERN.matcher(name).matches()) dest.add(name);
        }

        private int lookupResource(String name) {
            int id = resources.getIdentifier(name, "drawable", pkg);
            return id != 0 ? id : resources.getIdentifier(name, "mipmap", pkg);
        }

        private int resource(String name) {
            Integer cached = resolvedIds.get(name);
            if (cached != null) return cached;
            int id = lookupResource(name);
            if (id != 0) resolvedIds.put(name, id);
            return id;
        }

        Bitmap bitmap(String name, int size) {
            int resId = resource(name);
            if (resId == 0) return null;
            Drawable icon = resources.getDrawable(resId, null);
            return LocalIcons.render(icon, size);
        }
    }

    private static final class ContextAssets {
        interface Reader { void read(XmlPullParser parser) throws Exception; }
        static void read(Resources resources, String index, Reader reader) {
            try (InputStream in = resources.getAssets().open(index + ".xml")) {
                XmlPullParser parser = Xml.newPullParser();
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
                parser.setInput(in, null);
                reader.read(parser);
            } catch (Exception ignored) {}
        }
    }
}
