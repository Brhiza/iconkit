package com.alice.toast;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import iconkit.PackMapping;
import iconkit.ThemeArchive;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.ZipFile;

/** One export snapshot. Resolve the same catalog and choices as the APK writer. */
final class ThemeExport implements ThemeArchive.Renderer {
    static final class DynamicSupport {
        static final DynamicSupport NONE = new DynamicSupport(false, false, false);
        final boolean hasCalendar;
        final boolean hasClock;
        final boolean hasWeather;

        DynamicSupport(boolean hasCalendar, boolean hasClock, boolean hasWeather) {
            this.hasCalendar = hasCalendar;
            this.hasClock = hasClock;
            this.hasWeather = hasWeather;
        }

        boolean hasAny() {
            return hasCalendar || hasClock || hasWeather;
        }

        String summary() {
            if (!hasAny()) return "当前包暂未内置动态素材，开启后待素材上线自动生效";
            List<String> items = new ArrayList<>(3);
            if (hasCalendar) items.add("动态日历");
            if (hasClock) items.add("动态时钟");
            if (hasWeather) items.add("动态天气");
            String suffix = items.size() < 3 ? "（其余素材补齐后自动生效）" : "";
            return "当前包已就绪：" + String.join(" / ", items) + suffix;
        }
    }

    static final class FullThemeSupport {
        static final FullThemeSupport NONE = new FullThemeSupport(false, "");
        final boolean available;
        final String displayName;

        FullThemeSupport(boolean available, String displayName) {
            this.available = available;
            this.displayName = displayName;
        }
    }

    static FullThemeSupport detectFullThemeSupport(Context app) {
        try (ZipFile z = new ZipFile(app.getApplicationInfo().sourceDir)) {
            java.util.zip.ZipEntry entry = z.getEntry("assets/theme/theme.json");
            if (entry == null) return FullThemeSupport.NONE;
            try (InputStream in = z.getInputStream(entry)) {
                ByteArrayOutputStream raw = new ByteArrayOutputStream(2048);
                byte[] buf = new byte[1024];
                int n;
                while ((n = in.read(buf)) != -1) raw.write(buf, 0, n);
                ThemeArchive.FullThemeMeta meta = ThemeArchive.FullThemeMeta.parse(raw.toByteArray());
                return new FullThemeSupport(true, meta.displayName);
            }
        } catch (IOException ignored) {
            return FullThemeSupport.NONE;
        }
    }

    private ThemeArchive.FullThemeMeta fullThemeMeta;

    private static boolean hasApkDrawable(ZipFile z, String id) {
        return z.getEntry("res/drawable-nodpi-v4/" + id + ".webp") != null
                || z.getEntry("res/drawable-nodpi-v4/" + id + ".png") != null;
    }

    static DynamicSupport detectDynamicSupport(Context app) {
        try (ZipFile z = new ZipFile(app.getApplicationInfo().sourceDir)) {
            boolean allSprites = true;
            for (int day = 1; day <= 31; day++) {
                if (!hasApkDrawable(z, "calendar_d" + day)) {
                    allSprites = false;
                    break;
                }
            }
            boolean hasCalendar = allSprites || z.getEntry("assets/dynamic/calendar_bg.png") != null;
            boolean hasClock = z.getEntry("assets/dynamic/clock_dial.png") != null
                    && z.getEntry("assets/dynamic/clock_hour.png") != null
                    && z.getEntry("assets/dynamic/clock_minute.png") != null;
            boolean hasWeather = z.getEntry("assets/dynamic/weather_bg.png") != null
                    || z.getEntry("assets/dynamic/weather_sunny.png") != null;
            return new DynamicSupport(hasCalendar, hasClock, hasWeather);
        } catch (IOException ignored) {
            return DynamicSupport.NONE;
        }
    }

    private static final int PNG_CACHE_LIMIT=16*1024*1024;
    private final PackWriter catalog;
    private final Map<String,File> local=new HashMap<>();
    private final ZipFile source;
    private final IconTone.Profile tone;
    private final Consumer<String> progress;
    private final AtomicBoolean cancelled;
    private final List<String> sample=new ArrayList<>();
    private final Set<String> sharedKeys=new HashSet<>();
    private final Map<String,byte[]> encodedCache=new HashMap<>();
    private final Map<String,byte[]> batchCache=new HashMap<>();
    private final Map<String,Bitmap> previewBitmaps=new HashMap<>();
    private final int size,inset;
    private final Bitmap reusable;
    private final Canvas reusableCanvas;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Rect iconArea;
    private final File tmpDir;
    private File dynamicFontFile;
    private Typeface dynamicTypeface;
    private boolean dynamicTypefaceLoaded;
    private ThemeArchive.DynamicMeta dynamicMeta;
    private final ExecutorService renderPool;
    private final ThreadLocal<WorkerScratch> workerScratch;
    private final List<Bitmap> workerBitmaps=Collections.synchronizedList(new ArrayList<>());
    private int cachedBytes,count,total;

    private static final class WorkerScratch {
        final Bitmap bitmap;
        final Canvas canvas;
        final Paint paint;
        WorkerScratch(int size) {
            this.bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
            this.canvas=new Canvas(this.bitmap);
            this.paint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        }
    }

    private ThemeExport(PackMapping.Labels labels,ZipFile source,IconTone.Profile tone,
                        Consumer<String> progress,ThemeArchive.Format format,AtomicBoolean cancelled,File tmpDir) {
        catalog=new PackWriter(labels);
        this.source=source;
        this.tone=tone;
        this.progress=progress;
        this.cancelled=cancelled;
        this.tmpDir=tmpDir;
        size=format.canvas();
        inset=format.inset();
        reusable=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        reusableCanvas=new Canvas(reusable);
        iconArea=new Rect(inset,inset,size-inset,size-inset);
        int workers=Math.min(4,Math.max(2,Runtime.getRuntime().availableProcessors()/2));
        renderPool=Executors.newFixedThreadPool(workers,r->{
            Thread t=new Thread(r,"toast-theme-worker");
            t.setDaemon(true);
            return t;
        });
        workerScratch=ThreadLocal.withInitial(()->{
            WorkerScratch ws=new WorkerScratch(size);
            workerBitmaps.add(ws.bitmap);
            return ws;
        });
    }

    private void clearPreviewCache() {
        for(Bitmap bmp:previewBitmaps.values()) {
            if(bmp!=null && !bmp.isRecycled()) bmp.recycle();
        }
        previewBitmaps.clear();
    }

    private void close() {
        renderPool.shutdownNow();
        clearPreviewCache();
        synchronized(workerBitmaps) {
            for(Bitmap bmp:workerBitmaps) {
                if(bmp!=null && !bmp.isRecycled()) bmp.recycle();
            }
            workerBitmaps.clear();
        }
        reusable.recycle();
        if(dynamicFontFile!=null) {
            dynamicFontFile.delete();
            dynamicFontFile=null;
        }
        dynamicTypeface=null;
        encodedCache.clear();
        batchCache.clear();
    }

    private static void checkCancel(AtomicBoolean cancelled) throws InterruptedIOException {
        if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
    }

    private static String asciiProduct(String prefix) {
        String[] parts=prefix.split("[-_]+");
        StringBuilder out=new StringBuilder();
        for(String part:parts) {
            if(part.isEmpty()) continue;
            if(out.length()>0) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0)));
            if(part.length()>1) out.append(part.substring(1));
        }
        return out.length()==0?"Toast":out.toString();
    }

    private static String unwrap(String flat) {
        return (flat.startsWith("ComponentInfo{") && flat.endsWith("}"))
                ? flat.substring(14,flat.length()-1) : flat;
    }

    private static String entryPackage(String flat) {
        flat=unwrap(flat);
        int slash=flat.indexOf('/');
        return slash>0?flat.substring(0,slash):flat;
    }

    private static String entryClass(String flat) {
        flat=unwrap(flat);
        int slash=flat.indexOf('/');
        if(slash<=0 || slash==flat.length()-1) return "";
        String pkg=flat.substring(0,slash), cls=flat.substring(slash+1);
        return cls.startsWith(".")?pkg+cls:cls;
    }

    private static LinkedHashMap<String,String> prioritize(Map<String,String> icons,
                                                          Map<String,String> choices,
                                                          Set<String> visible,
                                                          ThemeArchive.Format format) {
        LinkedHashMap<String,String> ordered=new LinkedHashMap<>();
        Set<String> chosenKeys=new HashSet<>();
        for(String flat:choices.keySet()) {
            chosenKeys.add(entryPackage(flat));
            String cls=entryClass(flat);
            if(!cls.isEmpty()) chosenKeys.add(cls);
        }
        Set<String> visibleKeys=new HashSet<>();
        for(String flat:visible) {
            visibleKeys.add(entryPackage(flat));
            String cls=entryClass(flat);
            if(!cls.isEmpty()) visibleKeys.add(cls);
        }
        for(Map.Entry<String,String> e:icons.entrySet()) {
            if(chosenKeys.contains(e.getKey())) ordered.put(e.getKey(),e.getValue());
        }
        for(Map.Entry<String,String> e:icons.entrySet()) {
            if(!ordered.containsKey(e.getKey()) && visibleKeys.contains(e.getKey()))
                ordered.put(e.getKey(),e.getValue());
        }
        for(Map.Entry<String,String> e:icons.entrySet()) {
            if(!ordered.containsKey(e.getKey()) && ThemeArchive.isVendorSystemKey(format,e.getKey()))
                ordered.put(e.getKey(),e.getValue());
        }
        for(Map.Entry<String,String> e:icons.entrySet()) {
            ordered.putIfAbsent(e.getKey(),e.getValue());
        }
        return ordered;
    }

    private static final String THIRD_PARTY_THEME_NOTICE =
            "\n提示：第三方主题包可能触发厂商系统校验、试用限制或无法直接导入，这属于系统限制而非图标包本身问题，请自行搜索对应机型的第三方主题导入教程解决。";

    private static String importGuide(ThemeArchive.Format format) {
        return importGuide(format, false);
    }

    private static String importGuide(ThemeArchive.Format format, boolean fullTheme) {
        switch(format) {
            case HWT:
                return (fullTheme
                        ? "已打包为完整全局主题。将文件放入内部存储 Huawei/Themes/，打开「主题 → 我的」直接整包应用（或在混搭中按需勾选）。若未刷新请重启手机。"
                        : "将文件放入内部存储 Huawei/Themes/，打开「主题 → 我的」应用，或在混搭中只选「图标」。若未刷新请重启手机。")
                        + THIRD_PARTY_THEME_NOTICE;
            case HNT:
                return (fullTheme
                        ? "已打包为完整全局主题。将文件放入内部存储 Honor/Themes/（新版 MagicOS 可放入 Android/data/com.hihonor.android.thememanager/files/Download/Honor/Themes/），打开「主题 → 我的」整包应用（或按需混搭）。"
                        : "将文件放入内部存储 Honor/Themes/（新版 MagicOS 若未识别可放入 Android/data/com.hihonor.android.thememanager/files/Download/Honor/Themes/），打开「主题 → 我的」应用，或在混搭中只选「图标」。若未刷新请重启手机。")
                        + THIRD_PARTY_THEME_NOTICE;
            case COLOR:
                return (fullTheme
                        ? "已打包为完整全局主题（含壁纸/锁屏/桌面/系统界面配色）。ColorOS 12+ 桌面仍建议优先安装吐司 APK（无试用限制）。"
                        : "ColorOS 12+ 桌面建议直接安装吐司 APK（无试用限制）。使用 .theme 文件时，请用兼容的本地主题工具导入并仅选「图标」。")
                        + THIRD_PARTY_THEME_NOTICE;
            case MTZ:
                return (fullTheme
                        ? "已打包为完整全局主题（含 MAML 锁屏/桌面时钟/系统与控制中心配色）。大陆稳定版需通过设计师账号或第三方工具导入后整包或混搭应用。"
                        : "已打包为完整主题壳。MIUI / HyperOS 大陆稳定版需通过设计师账号或第三方工具导入，导入后在「混搭 → 图标」中应用。")
                        + THIRD_PARTY_THEME_NOTICE;
            case ITZ:
            case ITZ_COMPAT:
                return (fullTheme
                        ? "已打包为完整全局主题。推荐直接用「吐司主题助手」按模块一键热替换应用（支持勾选图标/壁纸/锁屏/桌面/系统与界面）。"
                        : "已打包为完整主题壳（兼容 VFont / zTheme）。新版 i主题不支持直接导入本地 ITZ，请使用 VFont（配合 Shizuku）或兼容工具应用。")
                        + THIRD_PARTY_THEME_NOTICE;
            case MAGISK:
            case MAGISK_VIVO:
                return "在 Magisk / KernelSU / APatch 中刷入后重启。";
            case ZIP:
            default:
                return "解压即可获取透明 PNG。";
        }
    }

    private static String readColorOsEditorVersion() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Object val = sp.getMethod("get", String.class, String.class)
                    .invoke(null, "ro.oplus.theme.version", "");
            if (val instanceof String) {
                String digits = ((String) val).trim();
                if (digits.matches("\\d{4,6}")) return digits;
            }
        } catch (Throwable ignored) {
            // Fall back to default ColorOS EditorVersion on non-Oplus / restricted builds.
        }
        return ThemeArchive.DEFAULT_COLOR_EDITOR_VERSION;
    }

    private static boolean isVivoDevice() {
        String brand=(android.os.Build.BRAND==null?"":android.os.Build.BRAND).toLowerCase(Locale.ROOT);
        String maker=(android.os.Build.MANUFACTURER==null?"":android.os.Build.MANUFACTURER).toLowerCase(Locale.ROOT);
        return brand.contains("vivo") || brand.contains("iqoo") || maker.contains("vivo") || maker.contains("iqoo");
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> choices,IconTone.Profile tone,
                       Consumer<String> progress,AtomicBoolean cancelled) throws Exception {
        return save(app,uri,format,deviceOnly,originals,Collections.emptyMap(),choices,tone,progress,cancelled);
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> seriesOverrides,Map<String,String> choices,
                       IconTone.Profile tone,Consumer<String> progress,AtomicBoolean cancelled) throws Exception {
        return save(app,uri,format,deviceOnly,originals,seriesOverrides,choices,tone,false,progress,cancelled);
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> seriesOverrides,Map<String,String> choices,
                       IconTone.Profile tone,boolean includeDynamicIcons,
                       Consumer<String> progress,AtomicBoolean cancelled) throws Exception {
        return save(app,uri,format,deviceOnly,originals,seriesOverrides,choices,tone,includeDynamicIcons,false,progress,cancelled);
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> seriesOverrides,Map<String,String> choices,
                       IconTone.Profile tone,boolean includeDynamicIcons,boolean fullTheme,
                       Consumer<String> progress,AtomicBoolean cancelled) throws Exception {
        if(format==ThemeArchive.Format.MAGISK && isVivoDevice()) format=ThemeArchive.Format.MAGISK_VIVO;
        boolean useOriginals=Product.SMARTISAN && originals;
        Map<String,String> safeChoices=new LinkedHashMap<>();
        if(choices!=null) {
            for(Map.Entry<String,String> e:choices.entrySet()) {
                if(e.getValue()!=null && (Product.SMARTISAN || !e.getValue().startsWith("s/")))
                    safeChoices.put(e.getKey(),e.getValue());
            }
        }
        choices=safeChoices;
        PackMapping.Labels labels=CustomUiApps.launchers(app,true);
        CustomUiApps.supplementChoices(app,labels,choices.keySet());
        Set<String> visible=labels.entries.keySet();
        if(deviceOnly) choices.keySet().retainAll(visible);
        Set<String> conflicts=new TreeSet<>();
        CustomPack.cleanupTempFiles(app.getCacheDir());
        File tmpDir=CustomPack.tempDir(app.getCacheDir());
        boolean saved=false;
        ThemeExport export=null;
        try(ZipFile source=new ZipFile(app.getApplicationInfo().sourceDir)) {
            export=new ThemeExport(labels,source,tone,progress,format,cancelled,tmpDir);
            PackMapping rules=export.catalog.prepare(source,useOriginals,seriesOverrides,choices,visible,LocalIcons.directory(app),export.local);
            Map<String,String> resolved=rules.themeEntries(deviceOnly?visible:null,format.supportsActivityNames(),conflicts);
            Set<String> installedPackages=null;
            if(deviceOnly) {
                installedPackages=new HashSet<>();
                for(String flat:visible) installedPackages.add(entryPackage(flat));
                try {
                    for(android.content.pm.PackageInfo pi:app.getPackageManager().getInstalledPackages(0)) {
                        if(pi.packageName!=null && !pi.packageName.isEmpty()) installedPackages.add(pi.packageName);
                    }
                } catch(Throwable ignored) {
                    // Keep visible launcher packages if querying all installed packages is restricted.
                }
                Set<String> expanded=new HashSet<>(installedPackages);
                for(String pkg:installedPackages) {
                    String low=pkg.toLowerCase(Locale.ROOT);
                    switch(low) {
                        // AOSP / vivo
                        case "com.android.contacts":
                            expanded.add("com.android.dialer");
                            expanded.add("com.huawei.contacts");
                            expanded.add("com.hihonor.contacts");
                            break;
                        case "com.android.dialer": expanded.add("com.android.contacts"); break;
                        case "com.android.phone": expanded.add("com.android.dialer"); break;
                        case "com.vivo.browser": expanded.add("com.android.browser"); break;
                        case "com.android.browser": expanded.add("com.vivo.browser"); break;
                        case "com.vivo.gallery": expanded.add("com.android.gallery3d"); break;
                        case "com.android.gallery3d": expanded.add("com.vivo.gallery"); break;
                        case "com.android.bbkclock": expanded.add("com.android.deskclock"); break;
                        case "com.android.deskclock":
                            expanded.add("com.android.bbkclock");
                            expanded.add("com.huawei.deskclock");
                            expanded.add("com.hihonor.deskclock");
                            break;
                        case "com.bbk.calendar": expanded.add("com.android.calendar"); break;
                        case "com.android.calendar":
                            expanded.add("com.bbk.calendar");
                            expanded.add("com.xiaomi.calendar");
                            expanded.add("com.huawei.calendar");
                            expanded.add("com.hihonor.calendar");
                            break;
                        case "com.android.bbkcalculator": expanded.add("com.bbk.calculator"); expanded.add("com.vivo.calculator"); break;
                        case "com.bbk.calculator": expanded.add("com.android.bbkcalculator"); expanded.add("com.vivo.calculator"); break;
                        case "com.vivo.calculator": expanded.add("com.bbk.calculator"); expanded.add("com.android.bbkcalculator"); break;
                        case "com.android.notes": expanded.add("com.vivo.notes"); break;
                        case "com.vivo.notes": expanded.add("com.android.notes"); break;
                        case "com.android.videoplayer": expanded.add("com.vivo.video"); break;
                        case "com.vivo.video": expanded.add("com.android.videoplayer"); break;
                        case "com.bbk.cloud": expanded.add("com.vivo.cloud"); break;
                        case "com.vivo.cloud": expanded.add("com.bbk.cloud"); break;
                        case "com.vivo.space": expanded.add("com.vivo.tips"); break;
                        case "com.vivo.tips": expanded.add("com.vivo.space"); break;
                        // Xiaomi / HyperOS
                        case "com.xiaomi.calendar": expanded.add("com.android.calendar"); break;
                        case "com.miui.weather2": expanded.add("com.miui.weather"); break;
                        case "com.miui.weather": expanded.add("com.miui.weather2"); break;
                        case "com.xiaomi.market": expanded.add("com.miui.supermarket"); break;
                        case "com.miui.supermarket": expanded.add("com.xiaomi.market"); break;
                        case "com.miui.securitymanager": expanded.add("com.miui.securitycenter"); break;
                        case "com.miui.securitycenter": expanded.add("com.miui.securitymanager"); break;
                        case "com.miui.fm": expanded.add("com.miui.fmradio"); break;
                        case "com.miui.fmradio": expanded.add("com.miui.fm"); break;
                        case "com.miui.findmy": expanded.add("com.xiaomi.finddevice"); break;
                        case "com.xiaomi.finddevice": expanded.add("com.miui.findmy"); break;
                        case "com.miui.password": expanded.add("com.miui.passwords"); break;
                        case "com.miui.passwords": expanded.add("com.miui.password"); break;
                        case "com.miui.themestore": expanded.add("com.android.thememanager"); break;
                        case "com.android.thememanager": expanded.add("com.miui.themestore"); break;
                        case "com.miui.miservice": expanded.add("com.mi.misupport"); break;
                        case "com.mi.misupport": expanded.add("com.miui.miservice"); break;
                        // Huawei / Honor
                        case "com.huawei.contacts":
                            expanded.add("com.android.contacts");
                            expanded.add("com.hihonor.contacts");
                            break;
                        case "com.hihonor.contacts":
                            expanded.add("com.android.contacts");
                            expanded.add("com.huawei.contacts");
                            break;
                        case "com.huawei.himovie":
                            expanded.add("com.huawei.himovie.overseas");
                            expanded.add("com.hihonor.hnvideoplayer");
                            expanded.add("com.hihonor.video");
                            break;
                        case "com.huawei.himovie.overseas": expanded.add("com.huawei.himovie"); break;
                        case "com.hihonor.hnvideoplayer":
                            expanded.add("com.huawei.himovie");
                            expanded.add("com.hihonor.video");
                            break;
                        case "com.hihonor.video":
                            expanded.add("com.huawei.himovie");
                            expanded.add("com.hihonor.hnvideoplayer");
                            break;
                        case "com.huawei.gamebox":
                            expanded.add("com.huawei.gamecenter");
                            expanded.add("com.huawei.gamebox.global");
                            break;
                        case "com.huawei.gamecenter":
                            expanded.add("com.huawei.gamebox");
                            expanded.add("com.huawei.gamebox.global");
                            break;
                        case "com.huawei.gamebox.global":
                            expanded.add("com.huawei.gamebox");
                            expanded.add("com.huawei.gamecenter");
                            break;
                        case "com.huawei.hwireader": expanded.add("com.huawei.hwread.dz"); break;
                        case "com.huawei.hwread.dz": expanded.add("com.huawei.hwireader"); break;
                        case "com.huawei.hwsearch": expanded.add("com.huawei.search"); break;
                        case "com.huawei.search": expanded.add("com.huawei.hwsearch"); break;
                        case "com.huawei.mirror": expanded.add("com.android.hwmirror"); break;
                        case "com.android.hwmirror": expanded.add("com.huawei.mirror"); break;
                        case "com.huawei.browser":
                            expanded.add("com.honor.browser");
                            expanded.add("com.hihonor.android.browser");
                            break;
                        case "com.honor.browser":
                            expanded.add("com.huawei.browser");
                            expanded.add("com.hihonor.android.browser");
                            break;
                        case "com.hihonor.android.browser":
                            expanded.add("com.huawei.browser");
                            expanded.add("com.honor.browser");
                            break;
                        case "com.huawei.music":
                            expanded.add("com.hihonor.hnmusicplayer");
                            expanded.add("com.hihonor.music");
                            break;
                        case "com.hihonor.hnmusicplayer":
                            expanded.add("com.huawei.music");
                            expanded.add("com.hihonor.music");
                            break;
                        case "com.hihonor.music":
                            expanded.add("com.huawei.music");
                            expanded.add("com.hihonor.hnmusicplayer");
                            break;
                        case "com.android.mms": expanded.add("com.hihonor.mms"); break;
                        case "com.hihonor.mms": expanded.add("com.android.mms"); break;
                        case "com.huawei.camera":
                            expanded.add("com.hihonor.camera");
                            expanded.add("com.honor.camera");
                            break;
                        case "com.hihonor.camera":
                            expanded.add("com.huawei.camera");
                            expanded.add("com.honor.camera");
                            break;
                        case "com.honor.camera":
                            expanded.add("com.huawei.camera");
                            expanded.add("com.hihonor.camera");
                            break;
                        case "com.huawei.calendar":
                            expanded.add("com.android.calendar");
                            expanded.add("com.hihonor.calendar");
                            break;
                        case "com.hihonor.calendar":
                            expanded.add("com.android.calendar");
                            expanded.add("com.huawei.calendar");
                            break;
                        case "com.huawei.deskclock":
                            expanded.add("com.android.deskclock");
                            expanded.add("com.hihonor.deskclock");
                            break;
                        case "com.hihonor.deskclock":
                            expanded.add("com.android.deskclock");
                            expanded.add("com.huawei.deskclock");
                            break;
                        case "com.huawei.calculator": expanded.add("com.hihonor.calculator"); break;
                        case "com.hihonor.calculator": expanded.add("com.huawei.calculator"); break;
                        case "com.huawei.photos": expanded.add("com.hihonor.photos"); break;
                        case "com.hihonor.photos": expanded.add("com.huawei.photos"); break;
                        case "com.huawei.hicloud": expanded.add("com.hihonor.hncloud"); break;
                        case "com.hihonor.hncloud": expanded.add("com.huawei.hicloud"); break;
                        case "com.huawei.kobackup": expanded.add("com.hihonor.KoBackup"); break;
                        case "com.hihonor.kobackup": expanded.add("com.huawei.KoBackup"); break;
                        case "com.huawei.tips": expanded.add("com.hihonor.tips"); break;
                        case "com.hihonor.tips": expanded.add("com.huawei.tips"); break;
                        // ColorOS / OnePlus
                        case "com.heytap.themestore": expanded.add("com.nearme.themespace"); break;
                        case "com.nearme.themespace": expanded.add("com.heytap.themestore"); break;
                        case "com.heytap.market": expanded.add("com.oppo.market"); break;
                        case "com.oppo.market": expanded.add("com.heytap.market"); break;
                        case "com.coloros.weather2":
                            expanded.add("com.coloros.weather");
                            expanded.add("com.oneplus.weather");
                            expanded.add("net.oneplus.weather");
                            break;
                        case "com.coloros.weather":
                            expanded.add("com.coloros.weather2");
                            expanded.add("com.oneplus.weather");
                            expanded.add("net.oneplus.weather");
                            break;
                        case "com.oneplus.weather":
                            expanded.add("com.coloros.weather2");
                            expanded.add("com.coloros.weather");
                            expanded.add("net.oneplus.weather");
                            break;
                        case "net.oneplus.weather":
                            expanded.add("com.coloros.weather2");
                            expanded.add("com.coloros.weather");
                            expanded.add("com.oneplus.weather");
                            break;
                        case "com.heytap.yoli": expanded.add("com.coloros.video"); break;
                        case "com.coloros.video": expanded.add("com.heytap.yoli"); break;
                        case "com.coloros.soundrecorder": expanded.add("com.oneplus.soundrecorder"); break;
                        case "com.oneplus.soundrecorder": expanded.add("com.coloros.soundrecorder"); break;
                        case "com.oplus.games":
                            expanded.add("com.coloros.gamespace");
                            expanded.add("com.oplus.gamespace");
                            expanded.add("com.oneplus.gamespace");
                            expanded.add("com.coloros.gamespaceui");
                            break;
                        case "com.coloros.gamespace":
                            expanded.add("com.oplus.games");
                            expanded.add("com.oplus.gamespace");
                            expanded.add("com.oneplus.gamespace");
                            expanded.add("com.coloros.gamespaceui");
                            break;
                        case "com.oplus.gamespace":
                            expanded.add("com.oplus.games");
                            expanded.add("com.coloros.gamespace");
                            expanded.add("com.oneplus.gamespace");
                            expanded.add("com.coloros.gamespaceui");
                            break;
                        case "com.oneplus.gamespace":
                            expanded.add("com.oplus.games");
                            expanded.add("com.coloros.gamespace");
                            expanded.add("com.oplus.gamespace");
                            expanded.add("com.coloros.gamespaceui");
                            break;
                        case "com.coloros.gamespaceui":
                            expanded.add("com.oplus.games");
                            expanded.add("com.coloros.gamespace");
                            expanded.add("com.oplus.gamespace");
                            expanded.add("com.oneplus.gamespace");
                            break;
                        case "com.coloros.calendar":
                            expanded.add("com.oplus.calendar");
                            expanded.add("com.oneplus.calendar");
                            break;
                        case "com.oplus.calendar":
                            expanded.add("com.coloros.calendar");
                            expanded.add("com.oneplus.calendar");
                            break;
                        case "com.oneplus.calendar":
                            expanded.add("com.coloros.calendar");
                            expanded.add("com.oplus.calendar");
                            break;
                        case "com.coloros.alarmclock": expanded.add("com.oneplus.deskclock"); break;
                        case "com.oneplus.deskclock": expanded.add("com.coloros.alarmclock"); break;
                        default: break;
                    }
                }
                installedPackages=expanded;
            }
            LinkedHashMap<String,String> supplemented=ThemeArchive.supplementSystemSlots(
                    format,resolved,export.catalog::availableDrawable,installedPackages);
            LinkedHashMap<String,String> expanded=ThemeArchive.expandAliases(format,supplemented);
            LinkedHashMap<String,String> icons=prioritize(expanded,choices,visible,format);
            conflicts.removeIf(icons::containsKey);
            if(icons.isEmpty()) throw new IOException("没有可导出的图标，请手选图标或切换到完整图库");
            export.total=Math.min(icons.size(),format.maxIcons());
            Map<String,Integer> freq=new HashMap<>();
            for(String key:icons.values()) freq.merge(key,1,Integer::sum);
            for(Map.Entry<String,Integer> e:freq.entrySet()) if(e.getValue()>1) export.sharedKeys.add(e.getKey());
            LinkedHashSet<String> sampleSet=new LinkedHashSet<>();
            for(String entry:choices.keySet()) {
                String cls=entryClass(entry);
                String key=!cls.isEmpty()?icons.get(cls):null;
                if(key==null) key=icons.get(entryPackage(entry));
                if(key!=null) sampleSet.add(key);
                if(sampleSet.size()==64) break;
            }
            for(String key:icons.values()) {
                if(sampleSet.size()==64) break;
                sampleSet.add(key);
            }
            export.sample.addAll(sampleSet);
            String version=app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;
            boolean customized=!choices.isEmpty() || (tone!=null && tone.hasAny());
            String title=customized?(Product.CUSTOM+" "+version):(Product.NAME+" "+version);
            String asciiTitle=asciiProduct(Product.PREFIX)+" "+version+(customized?" Custom":"");
            ThemeArchive.Result stats;
            String editorVersion = format == ThemeArchive.Format.COLOR
                    ? readColorOsEditorVersion()
                    : ThemeArchive.DEFAULT_COLOR_EDITOR_VERSION;
            progress.accept("正在生成 "+format.suffix.toUpperCase(Locale.ROOT));
            try(OutputStream rawOut=app.getContentResolver().openOutputStream(uri,"wt")) {
                if(rawOut==null) throw new IOException("无法写入，请重新选择保存位置");
                try(OutputStream buffered=new BufferedOutputStream(rawOut,131072)) {
                    stats=ThemeArchive.write(buffered,format,title,asciiTitle,"Brhiza",version,
                            editorVersion,icons,export,tmpDir,
                            ()->cancelled!=null && cancelled.get(),includeDynamicIcons,fullTheme);
                }
            }
            checkCancel(cancelled);
            saved=true;
            String sizeText=String.format(Locale.ROOT,"%.1f MiB",stats.bytes/(1024.0*1024.0));
            StringBuilder result=new StringBuilder("已写入 "+stats.written+" 个图标（"+sizeText+"）· ."+format.suffix);
            if(stats.fullThemeModules>0) {
                result.append("（含 ").append(stats.fullThemeModules).append(" 组完整主题模块）");
            }
            if(stats.dynamicWritten>0) {
                result.append("（含 ").append(stats.dynamicWritten).append(" 组动态图标）");
            }
            if(stats.limitSkipped>0) {
                result.append("\n已按厂商单包上限优先打包本机应用，省略了 ").append(stats.limitSkipped).append(" 枚未安装图标。");
            }
            if(stats.caseSkipped>0) {
                result.append("\n跳过 ").append(stats.caseSkipped).append(" 个大小写重名项以防导入器拒收。");
            }
            if(!conflicts.isEmpty()) {
                result.append("\n跳过 ").append(conflicts.size()).append(" 个多图包名。可为同包入口统一选图后重试。\n");
                int i=0;
                for(String pkg:conflicts) {
                    if(i++==4) { result.append("…"); break; }
                    result.append(pkg).append('\n');
                }
            }
            return result.append('\n').append(importGuide(format,stats.fullThemeModules>0)).toString();
        } finally {
            if(export!=null) export.close();
            if(!saved) CustomPack.deleteQuietly(app,uri);
        }
    }

    private byte[] readRawIconBytes(String openKey,File file) throws IOException {
        if(file!=null) {
            return java.nio.file.Files.readAllBytes(file.toPath());
        }
        synchronized(source) {
            try(InputStream in=catalog.image(source,openKey)) {
                ByteArrayOutputStream raw=new ByteArrayOutputStream(16384);
                byte[] buf=new byte[16384];
                int n;
                while((n=in.read(buf))!=-1) raw.write(buf,0,n);
                return raw.toByteArray();
            }
        }
    }

    private void draw(Canvas canvas,String key,Rect area,Paint localPaint) throws IOException {
        File file=local.get(key);
        RegionSeries.Spec regionSpec=file==null?RegionSeries.parseSynthetic(key):null;
        String openKey=regionSpec!=null?regionSpec.baseDrawableId:key;
        byte[] rawBytes=readRawIconBytes(openKey,file);
        Bitmap raw=BitmapFactory.decodeByteArray(rawBytes,0,rawBytes.length);
        if(raw==null) throw new IOException("图标文件损坏，请重新选图");
        Bitmap composed=null;
        Bitmap badged=null;
        try {
            String selKey=catalog.selectionKey(key);
            IconTone active=tone==null?null:tone.resolve(selKey);
            IconBackdrop bg=tone==null?null:tone.resolveBackdrop(selKey);
            if(regionSpec!=null) {
                // Composite backdrop/tone on the clean base icon first, then overlay the region badge last.
                composed=IconTone.applyBitmap(raw,active,bg,Math.max(area.width(),area.height()));
                badged=RegionBadge.apply(composed,regionSpec.badge);
                localPaint.setColorFilter(null);
                canvas.save();
                canvas.clipRect(area);
                canvas.drawBitmap(badged,null,new RectF(area),localPaint);
                canvas.restore();
            } else if(bg!=null || (active!=null && active.hasPixelEffect())) {
                IconBackdrop.drawForegroundOnBackdrop(canvas,new RectF(area),raw,active,bg,localPaint);
            } else {
                localPaint.setColorFilter(active==null?null:active.filter);
                float scale=Math.min((float)area.width()/raw.getWidth(),(float)area.height()/raw.getHeight());
                if(active!=null) scale*=active.scaleFactor();
                float x=raw.getWidth()*scale/2, y=raw.getHeight()*scale/2;
                canvas.save();
                canvas.clipRect(area);
                canvas.drawBitmap(raw,null,new RectF(area.centerX()-x,area.centerY()-y,
                        area.centerX()+x,area.centerY()+y),localPaint);
                canvas.restore();
            }
        } finally {
            if(badged!=null && badged!=composed) badged.recycle();
            if(composed!=null && composed!=raw) composed.recycle();
            raw.recycle();
        }
    }

    private Bitmap renderPreviewBitmap(String key) throws IOException {
        Bitmap cached=previewBitmaps.get(key);
        if(cached!=null && !cached.isRecycled()) return cached;
        final int previewEdge=288;
        Bitmap bmp=Bitmap.createBitmap(previewEdge,previewEdge,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bmp);
        Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        try {
            draw(c,key,new Rect(0,0,previewEdge,previewEdge),p);
        } catch(IOException | RuntimeException e) {
            bmp.recycle();
            throw e;
        }
        previewBitmaps.put(key,bmp);
        return bmp;
    }

    @Override public void prepareBatch(List<String> keys) throws IOException {
        checkCancel(cancelled);
        clearPreviewCache();
        batchCache.clear();
        if(keys==null || keys.isEmpty()) return;
        LinkedHashSet<String> unique=new LinkedHashSet<>();
        for(String key:keys) {
            if(!encodedCache.containsKey(key)) unique.add(key);
        }
        if(unique.size()<=1) return;
        Map<String,Future<byte[]>> futures=new LinkedHashMap<>(unique.size());
        for(String key:unique) {
            futures.put(key,renderPool.submit(()->{
                checkCancel(cancelled);
                WorkerScratch ws=workerScratch.get();
                ws.bitmap.eraseColor(Color.TRANSPARENT);
                draw(ws.canvas,key,iconArea,ws.paint);
                ByteArrayOutputStream buf=new ByteArrayOutputStream(32768);
                if(!ws.bitmap.compress(Bitmap.CompressFormat.PNG,100,buf))
                    throw new IOException("图标写入失败，请检查存储空间");
                return buf.toByteArray();
            }));
        }
        try {
            for(Map.Entry<String,Future<byte[]>> e:futures.entrySet()) {
                checkCancel(cancelled);
                batchCache.put(e.getKey(),e.getValue().get());
            }
        } catch(java.util.concurrent.ExecutionException e) {
            for(Future<byte[]> f:futures.values()) f.cancel(true);
            Throwable cause=e.getCause();
            if(cause instanceof IOException) throw (IOException)cause;
            throw new IOException(cause!=null && cause.getMessage()!=null?cause.getMessage():"图标渲染失败",cause);
        } catch(InterruptedException e) {
            for(Future<byte[]> f:futures.values()) f.cancel(true);
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("已取消导出");
        }
    }

    @Override public void icon(String key,OutputStream out) throws IOException {
        checkCancel(cancelled);
        if(count%40==0) progress.accept("打包 "+count+" / "+total);
        byte[] cached=encodedCache.get(key);
        if(cached!=null) {
            out.write(cached);
            count++;
            return;
        }
        byte[] prepared=batchCache.remove(key);
        if(prepared!=null) {
            if(sharedKeys.contains(key) && cachedBytes+prepared.length<=PNG_CACHE_LIMIT) {
                encodedCache.put(key,prepared);
                cachedBytes+=prepared.length;
            }
            out.write(prepared);
            count++;
            return;
        }
        reusable.eraseColor(Color.TRANSPARENT);
        draw(reusableCanvas,key,iconArea,paint);
        if(sharedKeys.contains(key) && cachedBytes<PNG_CACHE_LIMIT) {
            ByteArrayOutputStream buf=new ByteArrayOutputStream(32768);
            if(!reusable.compress(Bitmap.CompressFormat.PNG,100,buf)) throw new IOException("图标写入失败，请检查存储空间");
            byte[] png=buf.toByteArray();
            if(cachedBytes+png.length<=PNG_CACHE_LIMIT) {
                encodedCache.put(key,png);
                cachedBytes+=png.length;
            }
            out.write(png);
        } else {
            if(!reusable.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException("图标写入失败，请检查存储空间");
        }
        count++;
    }

    @Override public void preview(int offset,int cols,int rows,int w,int h,boolean png,OutputStream out) throws IOException {
        checkCancel(cancelled);
        Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas=new Canvas(page);
            boolean darkHero = tone != null && IconBackdrop.needsDarkPreview(tone.backdrop, tone.global);
            if (offset == 0 && darkHero) {
                Paint heroPaint = new Paint(Paint.DITHER_FLAG);
                heroPaint.setShader(new LinearGradient(0, 0, w, h,
                        new int[]{0xff0e2356, 0xff144c72, 0xff156e7f, 0xff0e224f},
                        null, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, heroPaint);
            } else {
                canvas.drawColor(offset == 0 ? 0xfffaf5ee : 0xff2c3039);
            }
            int cell=Math.min(w/cols,h/rows), half=cell*36/100, clipHalf=cell/2;
            Paint drawPaint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            for(int i=0;i<cols*rows;i++) {
                int x=(2*(i%cols)+1)*w/(2*cols), y=(2*(i/cols)+1)*h/(2*rows);
                canvas.save();
                canvas.clipRect(x-clipHalf,y-clipHalf,x+clipHalf,y+clipHalf);
                Bitmap bmp=renderPreviewBitmap(sample.get((offset+i)%sample.size()));
                canvas.drawBitmap(bmp,null,new Rect(x-half,y-half,x+half,y+half),drawPaint);
                canvas.restore();
            }
            if(!page.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,png?100:90,out))
                throw new IOException("预览图写入失败");
        } finally { page.recycle(); }
    }

    @Override public boolean hasDynamicAsset(String relPath) {
        if(relPath==null || relPath.isEmpty()) return false;
        synchronized(source) {
            if(relPath.startsWith("dynamic/")) {
                return source.getEntry("assets/"+relPath)!=null;
            }
            return hasApkDrawable(source,relPath);
        }
    }

    @Override public byte[] readDynamicMeta() throws IOException {
        synchronized(source) {
            java.util.zip.ZipEntry entry=source.getEntry("assets/dynamic/meta.json");
            if(entry==null) return null;
            try(InputStream in=source.getInputStream(entry)) {
                ByteArrayOutputStream raw=new ByteArrayOutputStream(1024);
                byte[] buf=new byte[1024];
                int n;
                while((n=in.read(buf))!=-1) raw.write(buf,0,n);
                return raw.toByteArray();
            }
        }
    }

    @Override public byte[] readDynamicFont() throws IOException {
        synchronized(source) {
            java.util.zip.ZipEntry entry=source.getEntry("assets/dynamic/digits.ttf");
            if(entry==null) return null;
            try(InputStream in=source.getInputStream(entry)) {
                ByteArrayOutputStream raw=new ByteArrayOutputStream(8192);
                byte[] buf=new byte[4096];
                int n;
                while((n=in.read(buf))!=-1) raw.write(buf,0,n);
                return raw.toByteArray();
            }
        }
    }

    private static int parseColorInt(String argbHex, int fallback) {
        if(argbHex==null || argbHex.isEmpty()) return fallback;
        try { return Color.parseColor(argbHex); } catch(IllegalArgumentException ignored) { return fallback; }
    }

    private Typeface loadDynamicTypeface() throws IOException {
        if(dynamicTypefaceLoaded) return dynamicTypeface;
        dynamicTypefaceLoaded=true;
        byte[] fontBytes=readDynamicFont();
        if(fontBytes==null || fontBytes.length==0) return null;
        dynamicFontFile=tmpDir==null
                ? File.createTempFile("toast-digits-",".ttf")
                : File.createTempFile("toast-digits-",".ttf",tmpDir);
        try(FileOutputStream fos=new FileOutputStream(dynamicFontFile)) {
            fos.write(fontBytes);
        }
        dynamicTypeface=Typeface.createFromFile(dynamicFontFile);
        return dynamicTypeface;
    }

    @Override public boolean renderStyledCalendarDay(int day,int targetSize,int targetInset,OutputStream out) throws IOException {
        checkCancel(cancelled);
        Typeface tf=loadDynamicTypeface();
        if(tf==null) return false;
        if(dynamicMeta==null) dynamicMeta=ThemeArchive.DynamicMeta.parse(readDynamicMeta());
        ThemeArchive.DynamicMeta m=dynamicMeta;
        byte[] bgBytes;
        synchronized(source) {
            java.util.zip.ZipEntry entry=source.getEntry("assets/dynamic/calendar_bg.png");
            if(entry==null) return false;
            try(InputStream in=source.getInputStream(entry)) {
                ByteArrayOutputStream bufOut=new ByteArrayOutputStream(16384);
                byte[] buf=new byte[16384];
                int n;
                while((n=in.read(buf))!=-1) bufOut.write(buf,0,n);
                bgBytes=bufOut.toByteArray();
            }
        }
        Bitmap bg=BitmapFactory.decodeByteArray(bgBytes,0,bgBytes.length);
        if(bg==null) return false;
        Bitmap canvasBmp=Bitmap.createBitmap(targetSize,targetSize,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(canvasBmp);
            int flags=m.calendarAntiAlias?(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG):0;
            Paint imgPaint=new Paint(flags);
            Rect dst=new Rect(targetInset,targetInset,targetSize-targetInset,targetSize-targetInset);
            c.drawBitmap(bg,null,new RectF(dst),imgPaint);

            String text=Integer.toString(day);
            float side=dst.width();
            float cx=dst.left+side*m.calendarDateX;
            float cy=dst.top+side*m.calendarDateY;
            float textPx=Math.max(8f,side*m.calendarDateSize);

            Paint tp=new Paint(m.calendarAntiAlias?(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG):0);
            tp.setTypeface(tf);
            tp.setTextSize(textPx);
            tp.setTextAlign(Paint.Align.LEFT);
            Rect bounds=new Rect();
            tp.getTextBounds(text,0,text.length(),bounds);
            float tx=cx-bounds.exactCenterX();
            float ty=cy-bounds.exactCenterY();

            c.save();
            if(Math.abs(m.calendarDateRotate)>0.05f) {
                c.rotate(-m.calendarDateRotate,cx,cy);
            }
            int shadowCol=parseColorInt(m.calendarDateShadowColor,0);
            if(Color.alpha(shadowCol)>0 && Math.abs(m.calendarDateShadowDy)>0.001f) {
                tp.setStyle(Paint.Style.FILL);
                tp.setColor(shadowCol);
                c.drawText(text,tx,ty+side*m.calendarDateShadowDy,tp);
            }
            int strokeCol=parseColorInt(m.calendarDateStrokeColor,0);
            float strokeW=side*m.calendarDateStrokeWidth;
            if(Color.alpha(strokeCol)>0 && strokeW>0.2f) {
                tp.setStyle(Paint.Style.STROKE);
                tp.setStrokeWidth(strokeW*2f);
                tp.setStrokeJoin(Paint.Join.ROUND);
                tp.setColor(strokeCol);
                c.drawText(text,tx,ty,tp);
            }
            tp.setStyle(Paint.Style.FILL);
            tp.setColor(parseColorInt(m.calendarDateColor,0xff222222));
            c.drawText(text,tx,ty,tp);
            c.restore();

            return canvasBmp.compress(Bitmap.CompressFormat.PNG,100,out);
        } finally {
            bg.recycle();
            canvasBmp.recycle();
        }
    }

    @Override public boolean renderVivoWeatherSprite(String relPath,int targetSize,int targetInset,OutputStream out) throws IOException {
        checkCancel(cancelled);
        byte[] rawBytes=readAssetBytes("assets/"+relPath);
        if(rawBytes==null) return false;
        Bitmap raw=BitmapFactory.decodeByteArray(rawBytes,0,rawBytes.length);
        if(raw==null) return false;
        if(dynamicMeta==null) dynamicMeta=ThemeArchive.DynamicMeta.parse(readDynamicMeta());
        ThemeArchive.DynamicMeta m=dynamicMeta;
        Bitmap canvasBmp=Bitmap.createBitmap(targetSize,targetSize,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(canvasBmp);
            Paint imgPaint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            Rect dst=new Rect(targetInset,targetInset,targetSize-targetInset,targetSize-targetInset);
            c.drawBitmap(raw,null,new RectF(dst),imgPaint);

            float side=dst.width();
            float cx=dst.left+side*0.50f;
            float cy=dst.top+side*0.475f;
            float pillW=side*0.56f;
            float pillH=side*0.23f;
            float x0=cx-pillW/2f, y0=cy-pillH/2f, x1=cx+pillW/2f, y1=cy+pillH/2f;
            float radius=Math.min(pillH/2f,Math.max(0f,m.weatherPillRadius*(side/182f)));

            int fillRaw=parseColorInt(m.weatherPillFill,0xDC1E293B);
            double lum=0.2126*Color.red(fillRaw)+0.7152*Color.green(fillRaw)+0.0722*Color.blue(fillRaw);
            int pillFill, pillBorder;
            if(lum>115.0) {
                int txtCol=parseColorInt(m.weatherTextColor,0xFF2C2623);
                pillFill=Color.argb(232,Color.red(txtCol),Color.green(txtCol),Color.blue(txtCol));
                pillBorder=Color.argb(204,Color.red(fillRaw),Color.green(fillRaw),Color.blue(fillRaw));
            } else {
                pillFill=Color.argb(Math.max(220,Color.alpha(fillRaw)),Color.red(fillRaw),Color.green(fillRaw),Color.blue(fillRaw));
                pillBorder=parseColorInt(m.weatherPillBorder,0);
            }

            float dy=Math.max(2f,Math.round(side*0.01f));
            Paint pp=new Paint(Paint.ANTI_ALIAS_FLAG);
            pp.setStyle(Paint.Style.FILL);
            pp.setColor(Color.argb(72,0,0,0));
            c.drawRoundRect(new RectF(x0,y0+dy,x1,y1+dy),radius,radius,pp);

            pp.setColor(pillFill);
            c.drawRoundRect(new RectF(x0,y0,x1,y1),radius,radius,pp);

            if(Color.alpha(pillBorder)>0) {
                float strokeW=Math.max(1.5f,m.weatherPillBorderWidth*(side/182f));
                float halfStroke=strokeW/2f;
                float strokeRad=Math.max(0f,radius-halfStroke);
                pp.setStyle(Paint.Style.STROKE);
                pp.setStrokeWidth(strokeW);
                pp.setColor(pillBorder);
                c.drawRoundRect(new RectF(x0+halfStroke,y0+halfStroke,x1-halfStroke,y1-halfStroke),strokeRad,strokeRad,pp);
            }
            return canvasBmp.compress(Bitmap.CompressFormat.PNG,100,out);
        } finally {
            raw.recycle();
            canvasBmp.recycle();
        }
    }

    @Override public void dynamicAsset(String relPath,int targetSize,int targetInset,OutputStream out) throws IOException {
        dynamicAsset(relPath,targetSize,targetInset,0,out);
    }

    @Override public void dynamicAsset(String relPath,int targetSize,int targetInset,int rotateDegrees,OutputStream out) throws IOException {
        checkCancel(cancelled);
        Bitmap canvasBmp=Bitmap.createBitmap(targetSize,targetSize,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(canvasBmp);
            if(rotateDegrees!=0) {
                c.rotate(rotateDegrees,targetSize/2f,targetSize/2f);
            }
            Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            Rect dst=new Rect(targetInset,targetInset,targetSize-targetInset,targetSize-targetInset);
            if(relPath.startsWith("dynamic/")) {
                byte[] rawBytes;
                synchronized(source) {
                    java.util.zip.ZipEntry entry=source.getEntry("assets/"+relPath);
                    if(entry==null) throw new IOException("缺少动态图标素材："+relPath);
                    try(InputStream in=source.getInputStream(entry)) {
                        ByteArrayOutputStream bufOut=new ByteArrayOutputStream(16384);
                        byte[] buf=new byte[16384];
                        int n;
                        while((n=in.read(buf))!=-1) bufOut.write(buf,0,n);
                        rawBytes=bufOut.toByteArray();
                    }
                }
                Bitmap raw=BitmapFactory.decodeByteArray(rawBytes,0,rawBytes.length);
                if(raw==null) throw new IOException("动态图标素材损坏："+relPath);
                try {
                    // Keep dynamic PNG layers (especially rotating clock hands and digit sprites) on a clean transparent canvas.
                    c.drawBitmap(raw,null,new RectF(dst),p);
                } finally {
                    raw.recycle();
                }
            } else {
                byte[] rawBytes;
                synchronized(source) {
                    String webp="res/drawable-nodpi-v4/"+relPath+".webp";
                    String png="res/drawable-nodpi-v4/"+relPath+".png";
                    java.util.zip.ZipEntry entry=source.getEntry(webp);
                    if(entry==null) entry=source.getEntry(png);
                    if(entry==null) throw new IOException("缺少动态日历图标："+relPath);
                    try(InputStream in=source.getInputStream(entry)) {
                        ByteArrayOutputStream bufOut=new ByteArrayOutputStream(16384);
                        byte[] buf=new byte[16384];
                        int n;
                        while((n=in.read(buf))!=-1) bufOut.write(buf,0,n);
                        rawBytes=bufOut.toByteArray();
                    }
                }
                Bitmap raw=BitmapFactory.decodeByteArray(rawBytes,0,rawBytes.length);
                if(raw==null) throw new IOException("动态日历图标损坏："+relPath);
                try {
                    IconTone active=tone==null?null:tone.resolve("t/"+relPath);
                    IconBackdrop bg=tone==null?null:tone.resolveBackdrop("t/"+relPath);
                    if(bg!=null || (active!=null && active.hasPixelEffect())) {
                        IconBackdrop.drawForegroundOnBackdrop(c,new RectF(dst),raw,active,bg,p);
                    } else {
                        p.setColorFilter(active==null?null:active.filter);
                        float scale=Math.min((float)dst.width()/raw.getWidth(),(float)dst.height()/raw.getHeight());
                        if(active!=null) scale*=active.scaleFactor();
                        float hw=raw.getWidth()*scale/2f, hh=raw.getHeight()*scale/2f;
                        c.save();
                        c.clipRect(dst);
                        c.drawBitmap(raw,null,new RectF(dst.centerX()-hw,dst.centerY()-hh,
                                dst.centerX()+hw,dst.centerY()+hh),p);
                        c.restore();
                    }
                } finally {
                    raw.recycle();
                }
            }
            if(!canvasBmp.compress(Bitmap.CompressFormat.PNG,100,out)) {
                throw new IOException("动态图标写入失败");
            }
        } finally {
            canvasBmp.recycle();
        }
    }

    @Override public void wallpaper(int w,int h,boolean lock,boolean png,OutputStream out) throws IOException {
        checkCancel(cancelled);
        Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas=new Canvas(page);
            int top=lock?0xff222731:0xfffcf8f2;
            int mid=lock?0xff2d3442:0xfff4ece0;
            int bottom=lock?0xff1d212a:0xffebe0d0;
            Paint wallPaint=new Paint(Paint.DITHER_FLAG);
            wallPaint.setShader(new LinearGradient(0,0,w,h,new int[]{top,mid,bottom},
                    new float[]{0f,0.52f,1f},Shader.TileMode.CLAMP));
            canvas.drawRect(0,0,w,h,wallPaint);
            if(!page.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,png?100:86,out))
                throw new IOException("壁纸写入失败");
        } finally { page.recycle(); }
    }

    private byte[] readAssetBytes(String fullAssetPath) throws IOException {
        synchronized(source) {
            java.util.zip.ZipEntry entry=source.getEntry(fullAssetPath);
            if(entry==null) return null;
            try(InputStream in=source.getInputStream(entry)) {
                ByteArrayOutputStream raw=new ByteArrayOutputStream(8192);
                byte[] buf=new byte[8192];
                int n;
                while((n=in.read(buf))!=-1) raw.write(buf,0,n);
                return raw.toByteArray();
            }
        }
    }

    @Override public boolean hasFullThemeAsset(String relPath) {
        if(relPath==null || relPath.isEmpty()) return false;
        synchronized(source) {
            return source.getEntry("assets/"+relPath)!=null;
        }
    }

    @Override public byte[] readFullThemeMeta() throws IOException {
        return readAssetBytes("assets/theme/theme.json");
    }

    @Override public byte[] readFullThemeAssetBytes(String relPath) throws IOException {
        if(relPath==null || relPath.isEmpty()) return null;
        return readAssetBytes("assets/"+relPath);
    }

    private Bitmap decodeAssetBitmap(String relPath) throws IOException {
        byte[] raw=readAssetBytes("assets/"+relPath);
        if(raw==null) return null;
        return BitmapFactory.decodeByteArray(raw,0,raw.length);
    }

    private static Rect centerCropRect(int sw,int sh,int tw,int th) {
        float sr=(float)sw/Math.max(1,sh);
        float tr=(float)tw/Math.max(1,th);
        if(sr>tr) {
            int nw=Math.max(1,Math.round(sh*tr));
            int left=(sw-nw)/2;
            return new Rect(left,0,left+nw,sh);
        }
        int nh=Math.max(1,Math.round(sw/tr));
        int top=(sh-nh)/2;
        return new Rect(0,top,sw,top+nh);
    }

    @Override public void themeImage(String relPath,int targetW,int targetH,boolean png,OutputStream out) throws IOException {
        checkCancel(cancelled);
        Bitmap src=decodeAssetBitmap(relPath);
        if(src==null) throw new IOException("缺少完整主题素材："+relPath);
        Bitmap dst=Bitmap.createBitmap(targetW,targetH,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(dst);
            Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            if(png) {
                c.drawBitmap(src,null,new Rect(0,0,targetW,targetH),p);
            } else {
                Rect crop=centerCropRect(src.getWidth(),src.getHeight(),targetW,targetH);
                c.drawBitmap(src,crop,new Rect(0,0,targetW,targetH),p);
            }
            if(!dst.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,png?100:86,out)) {
                throw new IOException("主题图片写入失败："+relPath);
            }
        } finally {
            src.recycle();
            dst.recycle();
        }
    }

    @Override public byte[] themeImageNinePatch(String relPath,int targetW,int targetH) throws IOException {
        checkCancel(cancelled);
        Bitmap src=decodeAssetBitmap(relPath);
        if(src==null) return null;
        int nw=targetW+2, nh=targetH+2;
        Bitmap dst=Bitmap.createBitmap(nw,nh,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(dst);
            Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            Rect crop=centerCropRect(src.getWidth(),src.getHeight(),targetW,targetH);
            c.drawBitmap(src,crop,new Rect(1,1,targetW+1,targetH+1),p);
            for(int x=1;x<=targetW;x++) {
                dst.setPixel(x,0,0xFF000000);
                dst.setPixel(x,nh-1,0xFF000000);
            }
            for(int y=1;y<=targetH;y++) {
                dst.setPixel(0,y,0xFF000000);
                dst.setPixel(nw-1,y,0xFF000000);
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream(131072);
            if(!dst.compress(Bitmap.CompressFormat.PNG,100,out)) {
                throw new IOException("九宫格主题图片写入失败："+relPath);
            }
            return out.toByteArray();
        } finally {
            src.recycle();
            dst.recycle();
        }
    }

    @Override public byte[] themeImageCompiledNinePatch(String relPath,int targetW,int targetH) throws IOException {
        checkCancel(cancelled);
        Bitmap src=decodeAssetBitmap(relPath);
        if(src==null) return null;
        Bitmap dst=Bitmap.createBitmap(targetW,targetH,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(dst);
            Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            Rect crop=centerCropRect(src.getWidth(),src.getHeight(),targetW,targetH);
            c.drawBitmap(src,crop,new Rect(0,0,targetW,targetH),p);
            ByteArrayOutputStream out=new ByteArrayOutputStream(131072);
            if(!dst.compress(Bitmap.CompressFormat.PNG,100,out)) {
                throw new IOException("编译态九宫格图片写入失败："+relPath);
            }
            return iconkit.ThemeArchive.injectFullStretchNpTc(out.toByteArray(),targetW,targetH);
        } finally {
            src.recycle();
            dst.recycle();
        }
    }

    @Override public void renderFullPreview(String kind,int w,int h,boolean png,OutputStream out) throws IOException {
        checkCancel(cancelled);
        if(fullThemeMeta==null) fullThemeMeta=ThemeArchive.FullThemeMeta.parse(readFullThemeMeta());
        ThemeArchive.FullThemeMeta m=fullThemeMeta;
        String wallKey="land".equals(kind)?"theme/wallpaper_land.webp"
                :("lock".equals(kind)?"theme/wallpaper_lock.webp":"theme/wallpaper_home_light.webp");
        Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(page);
            Paint p=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            Bitmap wall=decodeAssetBitmap(wallKey);
            if(wall!=null) {
                try {
                    c.drawBitmap(wall,centerCropRect(wall.getWidth(),wall.getHeight(),w,h),new Rect(0,0,w,h),p);
                } finally {
                    wall.recycle();
                }
            } else {
                c.drawColor(parseColorInt(m.surfaceLight,0xfffaf5ee));
            }
            if("lock".equals(kind)) {
                float scale=w/1080f;
                int clockY=Math.round(h*m.clockYRatio);
                Bitmap frame=decodeAssetBitmap("theme/lock_clock_frame.png");
                if(frame!=null) {
                    try {
                        int fw=Math.max(1,Math.round(640*scale)), fh=Math.max(1,Math.round(260*scale));
                        c.drawBitmap(frame,null,new Rect(w/2-fw/2,clockY-fh/2,w/2+fw/2,clockY+fh/2),p);
                    } finally { frame.recycle(); }
                }
                Bitmap badge=decodeAssetBitmap("theme/lock_badge.png");
                if(badge!=null) {
                    try {
                        int bs=Math.max(1,Math.round(92*scale));
                        int by=clockY-Math.round(178*scale);
                        c.drawBitmap(badge,null,new Rect(w/2-bs/2,by-bs/2,w/2+bs/2,by+bs/2),p);
                    } finally { badge.recycle(); }
                }
                Paint tp=new Paint(m.antiAlias?(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG):0);
                Typeface tf=loadDynamicTypeface();
                if(tf!=null) tp.setTypeface(tf);
                float cSize=Math.max(18f,m.clockSize*scale*0.85f);
                tp.setTextSize(cSize);
                int clockColor=parseColorInt(m.clockColor,0xffffffff);
                tp.setColor(clockColor);
                float cx=w/2f;
                float midY=clockY-Math.round(22*scale);
                float dotR=Math.max(4f,cSize*0.08f);
                float dotGap=Math.max(10f,cSize*0.22f);
                float numGap=Math.max(14f,cSize*0.24f);
                Paint.FontMetrics fm=tp.getFontMetrics();
                float baselineY=midY-(fm.ascent+fm.descent)/2f;
                tp.setTextAlign(Paint.Align.RIGHT);
                c.drawText("08",cx-numGap,baselineY,tp);
                tp.setTextAlign(Paint.Align.LEFT);
                c.drawText("08",cx+numGap,baselineY,tp);
                Paint dotPaint=new Paint(m.antiAlias?Paint.ANTI_ALIAS_FLAG:0);
                dotPaint.setColor(clockColor);
                if("voxel".equals(m.styleVariant)) {
                    c.drawRect(cx-dotR,midY-dotGap-dotR,cx+dotR,midY-dotGap+dotR,dotPaint);
                    c.drawRect(cx-dotR,midY+dotGap-dotR,cx+dotR,midY+dotGap+dotR,dotPaint);
                } else {
                    c.drawCircle(cx,midY-dotGap,dotR,dotPaint);
                    c.drawCircle(cx,midY+dotGap,dotR,dotPaint);
                }
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTypeface(Typeface.DEFAULT);
                tp.setTextSize(Math.max(18f,m.dateSize*scale*1.15f));
                tp.setColor(parseColorInt(m.dateColor,0xffe8d9c5));
                c.drawText("12月26日 星期六",cx,clockY+Math.round(78*scale),tp);
                tp.setTextSize(Math.max(16f,32f*scale));
                tp.setColor(parseColorInt(m.hintColor,0xccf5ede2));
                c.drawText(m.unlockHint,cx,h*0.90f,tp);
            } else {
                int offset="icons2".equals(kind)?32:0;
                int cols="land".equals(kind)?6:(h<420?3:((w==h && w<=700)?2:4));
                int rows="land".equals(kind)?4:(h<420?2:((w==h && w<=700)?2:6));
                int topPad=Math.round(h*("home".equals(kind)?0.14f:0.08f));
                int botPad=Math.round(h*("home".equals(kind)?0.16f:0.08f));
                int usableH=Math.max(1,h-topPad-botPad);
                int cell=Math.min(w/cols,usableH/rows);
                int side=Math.max(1,cell*72/100);
                Bitmap folderBg=("home".equals(kind) && rows>=4)?decodeAssetBitmap("theme/folder_bg.png"):null;
                try {
                    for(int i=0;i<cols*rows;i++) {
                        int cx=(2*(i%cols)+1)*w/(2*cols);
                        int cy=topPad+(2*(i/cols)+1)*usableH/(2*rows);
                        if(i==0 && folderBg!=null) {
                            c.drawBitmap(folderBg,null,new Rect(cx-side/2,cy-side/2,cx+side/2,cy+side/2),p);
                            int mini=Math.max(1,side/3);
                            for(int j=0;j<4;j++) {
                                Bitmap mb=renderPreviewBitmap(sample.get(j%sample.size()));
                                int mx=cx+(j%2==0?-1:1)*(mini/2+2);
                                int my=cy+(j<2?-1:1)*(mini/2+2);
                                c.drawBitmap(mb,null,new Rect(mx-mini/2,my-mini/2,mx+mini/2,my+mini/2),p);
                            }
                        } else {
                            Bitmap bmp=renderPreviewBitmap(sample.get((offset+i)%sample.size()));
                            c.drawBitmap(bmp,null,new Rect(cx-side/2,cy-side/2,cx+side/2,cy+side/2),p);
                        }
                    }
                } finally {
                    if(folderBg!=null) folderBg.recycle();
                }
                if("home".equals(kind) && h>=900) {
                    int dockW=Math.round(w*0.88f);
                    int dockH=Math.round(side*1.38f);
                    int dockX=(w-dockW)/2;
                    int dockY=h-botPad+Math.round(botPad*0.14f);
                    float rad=Math.max(12f,m.folderCornerRadius*(w/1080f)*1.8f);
                    Paint dp=new Paint(Paint.ANTI_ALIAS_FLAG);
                    dp.setColor(parseColorInt(m.folderBgLight,0xccfaf3e8));
                    c.drawRoundRect(new RectF(dockX,dockY,dockX+dockW,Math.min(h-10,dockY+dockH)),rad,rad,dp);
                    for(int k=0;k<4;k++) {
                        int dcx=dockX+(2*k+1)*dockW/8;
                        int dcy=dockY+dockH/2;
                        Bitmap bmp=renderPreviewBitmap(sample.get((16+k)%sample.size()));
                        c.drawBitmap(bmp,null,new Rect(dcx-side/2,dcy-side/2,dcx+side/2,dcy+side/2),p);
                    }
                }
            }
            if(!page.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,png?100:88,out)) {
                throw new IOException("完整主题预览图写入失败");
            }
        } finally {
            page.recycle();
        }
    }
}
