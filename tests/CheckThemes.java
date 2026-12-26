import iconkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** JVM regression tests, no Android SDK or artwork required. */
class CheckThemes {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private static int u16(byte[] b, int off) {
        return (b[off] & 255) | ((b[off + 1] & 255) << 8);
    }

    private static long u32(byte[] b, int off) {
        return ((long) u16(b, off)) | (((long) u16(b, off + 2)) << 16);
    }

    private static void checkZipBinary(byte[] data, String label) throws IOException {
        int eocd = -1;
        for (int i = data.length - 22; i >= Math.max(0, data.length - 65558); i--) {
            if (u32(data, i) == 0x06054b50L) {
                int comment = u16(data, i + 20);
                if (i + 22 + comment == data.length) {
                    eocd = i;
                    break;
                }
            }
        }
        check(eocd >= 0, label + " 缺少有效 EOCD");
        int count = u16(data, eocd + 10);
        int cdOffset = (int) u32(data, eocd + 16);
        int p = cdOffset;
        Set<String> names = new HashSet<>();
        Set<String> lower = new HashSet<>();
        List<String> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            check(u32(data, p) == 0x02014b50L, label + " CD 签名异常");
            int madeBy = u16(data, p + 4);
            check((madeBy >> 8) == 0, label + " 非 DOS/FAT 来源");
            int cdFlags = u16(data, p + 8);
            check((cdFlags & 0x08) == 0, label + " CD 含 Data Descriptor 标志");
            int method = u16(data, p + 10);
            long cdCrc = u32(data, p + 16);
            long cdCsize = u32(data, p + 20);
            long cdUsize = u32(data, p + 24);
            int nameLen = u16(data, p + 28);
            int extraLen = u16(data, p + 30);
            int commentLen = u16(data, p + 32);
            long extAttr = u32(data, p + 38);
            int localOff = (int) u32(data, p + 42);
            String name = new String(data, p + 46, nameLen, StandardCharsets.UTF_8);
            boolean isDir = name.endsWith("/");
            check(extAttr == (isDir ? 0x10L : 0x20L), label + " DOS 属性异常: " + name + " -> " + extAttr);
            check(lower.add(name.toLowerCase(Locale.ROOT)), label + " 存在大小写重名: " + name);
            names.add(name);
            all.add(name);

            // Verify corresponding Local File Header has real CRC & sizes and NO data descriptor.
            check(u32(data, localOff) == 0x04034b50L, label + " LFH 签名异常: " + name);
            int lFlags = u16(data, localOff + 6);
            check((lFlags & 0x08) == 0, label + " LFH 含 Data Descriptor 标志: " + name);
            check(u16(data, localOff + 8) == method, label + " LFH 压缩方法不一致: " + name);
            check(u32(data, localOff + 14) == cdCrc, label + " LFH CRC 不一致: " + name);
            check(u32(data, localOff + 18) == cdCsize, label + " LFH csize 不一致: " + name);
            check(u32(data, localOff + 22) == cdUsize, label + " LFH usize 不一致: " + name);
            if (isDir) {
                check(method == 0 && cdCsize == 0 && cdUsize == 0, label + " 目录条目非 STORED 空目录: " + name);
            } else if (cdUsize > 0) {
                check(cdCrc != 0 && cdCsize > 0, label + " 非空文件头校验或大小为空: " + name);
            }
            p += 46 + nameLen + extraLen + commentLen;
        }
        check(p == eocd, label + " CD 结束偏移不一致");
        // Verify every nested file has explicit parent directory entries.
        for (String name : all) {
            String trimmed = name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
            int slash = trimmed.indexOf('/');
            while (slash > 0) {
                String parent = trimmed.substring(0, slash + 1);
                check(names.contains(parent), label + " 缺少显式父目录: " + parent + " for " + name);
                slash = trimmed.indexOf('/', slash + 1);
            }
        }
    }

    static Map<String, byte[]> entries(byte[] data, String label) throws Exception {
        checkZipBinary(data, label);
        Map<String, byte[]> result = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry file;
            while ((file = zip.getNextEntry()) != null) {
                byte[] bytes = zip.readAllBytes();
                check(result.put(file.getName(), bytes) == null, "重复条目 " + file.getName());
                if (file.getName().endsWith(".xml")) {
                    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
                }
            }
        }
        return result;
    }

    private static Document parseXml(byte[] bytes) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
    }

    private static String tagText(Element root, String tag) {
        NodeList nodes = root.getElementsByTagName(tag);
        return nodes.getLength() > 0 ? nodes.item(0).getTextContent() : "";
    }

    public static void main(String[] args) throws Exception {
        String xml = "<resources><package name='a.b' drawable='first'/>"
                + "<item component='ComponentInfo{c.d/c.d.One}' drawable='one'/>"
                + "<item component='ComponentInfo{c.d/c.d.Two}' drawable='two'/>"
                + "<item component='ComponentInfo{e.f/e.f.DialerActivity}' drawable='dial'/>"
                + "<item component='ComponentInfo{e.f/e.f.ContactsActivity}' drawable='contacts'/></resources>";
        byte[] filter = xml.getBytes(StandardCharsets.UTF_8);
        Set<String> conflicts = new TreeSet<>();
        PackMapping rules = new PackMapping(new ByteArrayInputStream(filter), Map.of("first", "official"),
                Map.of("m.n/.New", "local"), Set.of());
        check(rules.themeIcons(null, conflicts).equals(Map.of("a.b", "official", "m.n", "local")), "themeIcons 行为异常");
        check(conflicts.equals(Set.of("c.d", "e.f")), "themeIcons 冲突集合异常");
        check(rules.themeIcons(Set.of("m.n/.New"), new HashSet<>()).equals(Map.of("m.n", "local")), "themeIcons visible 异常");

        // Verify activity-level rescue on multi-icon packages.
        Set<String> rescueConflicts = new TreeSet<>();
        Map<String, String> rescued = rules.themeEntries(null, true, rescueConflicts);
        check(rescueConflicts.isEmpty(), "支持 Activity 名时不应跳过有精确入口的包: " + rescueConflicts);
        check("one".equals(rescued.get("c.d.One")) && "two".equals(rescued.get("c.d.Two")), "多图包应产出完整 Activity 名");
        check("contacts".equals(rescued.get("e.f")), "多图包单槽兜底应避开拨号入口");
        check("dial".equals(rescued.get("e.f.DialerActivity")), "拨号入口应保留独立 Activity 映射");

        Set<String> noRescueConflicts = new TreeSet<>();
        Map<String, String> pkgOnly = rules.themeEntries(null, false, noRescueConflicts);
        check(noRescueConflicts.equals(Set.of("c.d", "e.f")) && !pkgOnly.containsKey("c.d.One"), "不支持 Activity 名时应保持包级跳过");

        // Verify cross-package shared Activity rescue & dialer-package fallback preference.
        String sharedXml = "<resources>"
                + "<item component='ComponentInfo{com.android.contacts/com.android.contacts.activities.DialtactsActivity}' drawable='dial'/>"
                + "<item component='ComponentInfo{com.android.contacts/com.android.contacts.activities.PeopleActivity}' drawable='contacts'/>"
                + "<item component='ComponentInfo{com.huawei.contacts/com.android.contacts.activities.DialtactsActivity}' drawable='dial'/>"
                + "<item component='ComponentInfo{com.huawei.contacts/com.android.contacts.activities.PeopleActivity}' drawable='contacts'/>"
                + "<item component='ComponentInfo{com.hihonor.contacts/com.android.contacts.activities.DialtactsActivity}' drawable='dial'/>"
                + "<item component='ComponentInfo{com.hihonor.contacts/com.android.contacts.activities.PeopleActivity}' drawable='contacts'/>"
                + "<item component='ComponentInfo{com.android.dialer/com.android.dialer.DialtactsActivity}' drawable='dial'/>"
                + "<item component='ComponentInfo{com.android.dialer/com.android.contacts.activities.PeopleActivity}' drawable='contacts'/>"
                + "</resources>";
        PackMapping sharedRules = new PackMapping(
                new ByteArrayInputStream(sharedXml.getBytes(StandardCharsets.UTF_8)),
                Map.of(), Map.of(), Set.of());
        Set<String> sharedConflicts = new TreeSet<>();
        Map<String, String> sharedRescued = sharedRules.themeEntries(null, true, sharedConflicts);
        check(sharedConflicts.isEmpty(), "跨包共享 Activity 不应丢包: " + sharedConflicts);
        check("contacts".equals(sharedRescued.get("com.huawei.contacts")), "com.huawei.contacts 应保留联系人兜底");
        check("contacts".equals(sharedRescued.get("com.hihonor.contacts")), "com.hihonor.contacts 应保留联系人兜底");
        check("dial".equals(sharedRescued.get("com.android.dialer")), "拨号包兜底应优先电话图标");

        // Manual override compatibility.
        PackMapping manual = new PackMapping(new ByteArrayInputStream(filter), Map.of("first", "official"),
                Map.of("a.b/.A", "override", "c.d/.One", "x", "c.d/.Two", "y"), Set.of());
        check(manual.themeIcons(null, new HashSet<>()).equals(Map.of("a.b", "override")), "manual themeIcons 异常");

        ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException {
                out.write(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
            }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{9, 10, 11, 12});
            }
            public void wallpaper(int w, int h, boolean lock, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{13, 14, 15, 16});
            }
        };
        check(ThemeArchive.Format.ITZ.canvas() == 320 && ThemeArchive.Format.ITZ.inset() == 34, "ITZ 画布异常");
        check(ThemeArchive.Format.ITZ_COMPAT.canvas() == 192 && ThemeArchive.Format.ITZ_COMPAT.inset() == 0, "ITZ_COMPAT 画布异常");
        check(ThemeArchive.Format.MTZ.canvas() == 256 && ThemeArchive.Format.MTZ.supportsActivityNames(), "MTZ 参数异常");
        check(ThemeArchive.Format.MAGISK.canvas() == 256 && ThemeArchive.Format.MAGISK.inset() == 0
                && ThemeArchive.Format.MAGISK.magisk() && ThemeArchive.Format.MAGISK.supportsActivityNames(), "MAGISK 参数异常");
        check(ThemeArchive.Format.MAGISK_VIVO.canvas() == 320 && ThemeArchive.Format.MAGISK_VIVO.inset() == 34
                && ThemeArchive.Format.MAGISK_VIVO.magisk() && ThemeArchive.Format.MAGISK_VIVO.supportsActivityNames(), "MAGISK_VIVO 参数异常");
        check(!ThemeArchive.Format.COLOR.supportsActivityNames() && !ThemeArchive.Format.ZIP.supportsActivityNames(),
                "COLOR/ZIP 不应启用 Activity 名导出");
        check(ThemeArchive.Format.HNT.maxBytes() == 96L * 1024 * 1024, "HNT 体积上限异常");
        check(ThemeArchive.Format.HWT.maxBytes() == 192L * 1024 * 1024, "HWT 体积上限异常");
        check(ThemeArchive.Format.ITZ.maxIcons() == 2000, "ITZ 数量上限异常");

        // Verify Huawei/Honor ASCII filenames (no hyphens or non-ASCII characters).
        check(ThemeArchive.suggestedFileName("toast-light", ThemeArchive.Format.HWT).matches("^[A-Za-z0-9_]+\\.hwt$"),
                "HWT 文件名须为纯 ASCII 下划线");
        check(ThemeArchive.suggestedFileName("吐司-玻璃", ThemeArchive.Format.HNT).matches("^[A-Za-z0-9_]+\\.hnt$"),
                "HNT 文件名须为纯 ASCII 下划线");
        check("toast-320.itz".equals(ThemeArchive.suggestedFileName("toast", ThemeArchive.Format.ITZ)), "ITZ 文件名异常");
        check("toast-192.itz".equals(ThemeArchive.suggestedFileName("toast", ThemeArchive.Format.ITZ_COMPAT)), "ITZ_COMPAT 文件名异常");
        check("toast-magisk.zip".equals(ThemeArchive.suggestedFileName("toast", ThemeArchive.Format.MAGISK)), "MAGISK 文件名异常");

        // Verify vendor alias expansion rules (HyperOS 18, Huawei/Honor, vivo, ColorOS).
        Map<String, String> hyperSrc = new LinkedHashMap<>();
        hyperSrc.put("com.android.contacts.activities.TwelveKeyDialer", "dial");
        hyperSrc.put("com.android.contacts", "contacts");
        hyperSrc.put("com.miui.weather2", "weather");
        hyperSrc.put("com.miui.gallery", "gallery");
        hyperSrc.put("com.android.gallery3d", "gallery3d");
        hyperSrc.put("com.xiaomi.market", "market");
        hyperSrc.put("com.wali.miui.networkassistant", "net");
        hyperSrc.put("com.xiaomi.scanner", "scan");
        hyperSrc.put("com.miui.calculator", "calc");
        hyperSrc.put("com.xiaomi.misettings", "settings");
        hyperSrc.put("com.miui.themestore", "theme");
        hyperSrc.put("com.miui.securitymanager", "sec");
        hyperSrc.put("com.android.browser", "browser");
        hyperSrc.put("com.android.providers.downloads.ui", "dl");
        hyperSrc.put("com.android.calendar", "cal");
        hyperSrc.put("com.miui.supermarket", "explicit_market");
        LinkedHashMap<String, String> mtzExpanded = ThemeArchive.expandAliases(ThemeArchive.Format.MTZ, hyperSrc);
        check(mtzExpanded.size() == 35, "HyperOS 应补齐 19 个缺失别名（含 com.xiaomi.calendar）并保留显式映射，实际 " + mtzExpanded.size());
        check("explicit_market".equals(mtzExpanded.get("com.miui.supermarket")), "已有显式别名不应被覆盖");
        check("weather".equals(mtzExpanded.get("com.miui.weather"))
                && "sec".equals(mtzExpanded.get("com.miui.securitycenter"))
                && "sec".equals(mtzExpanded.get("com.miui.securitycenter.Main"))
                && "dial".equals(mtzExpanded.get("com.android.phone"))
                && "dial".equals(mtzExpanded.get("com.android.providers.contacts.CallLogProvider"))
                && "contacts".equals(mtzExpanded.get("com.android.providers.contacts"))
                && "browser".equals(mtzExpanded.get("com.mi.globalbrowser"))
                && "browser".equals(mtzExpanded.get("com.miui.browser"))
                && "dl".equals(mtzExpanded.get("com.android.providers.downloads"))
                && "cal".equals(mtzExpanded.get("com.android.providers.calendar"))
                && "cal".equals(mtzExpanded.get("com.xiaomi.calendar")),
                "HyperOS 别名映射错误");
        LinkedHashMap<String, String> themeRev = ThemeArchive.expandAliases(
                ThemeArchive.Format.MTZ, Map.of("com.android.thememanager", "theme_fb"));
        check("theme_fb".equals(themeRev.get("com.miui.themestore")), "com.android.thememanager 应反向补齐 com.miui.themestore");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MTZ, mtzExpanded).equals(mtzExpanded), "HyperOS 别名扩展须幂等");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MAGISK, hyperSrc).size() == 35, "MAGISK 应扩展 HyperOS 别名");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MAGISK_VIVO, hyperSrc).size() == hyperSrc.size(),
                "MAGISK_VIVO 不应扩展 HyperOS 别名");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.ZIP, hyperSrc).size() == hyperSrc.size(),
                "ZIP 不应扩展任何厂商别名");

        // Split Huawei (HWT) vs Honor (HNT) chained aliases
        LinkedHashMap<String, String> hwExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.HWT,
                Map.of("com.android.contacts", "c", "com.huawei.himovie", "v", "com.huawei.gamebox", "g"));
        check("c".equals(hwExpanded.get("com.huawei.contacts"))
                && "v".equals(hwExpanded.get("com.huawei.himovie.overseas"))
                && "g".equals(hwExpanded.get("com.huawei.gamecenter"))
                && "g".equals(hwExpanded.get("com.huawei.gamebox.global"))
                && !hwExpanded.containsKey("com.hihonor.contacts"),
                "HWT 华为别名扩展异常: " + hwExpanded);
        LinkedHashMap<String, String> hnExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.HNT,
                Map.ofEntries(
                        Map.entry("com.android.contacts", "c"),
                        Map.entry("com.huawei.browser", "b"),
                        Map.entry("com.huawei.himovie", "v"),
                        Map.entry("com.huawei.hicloud", "hc"),
                        Map.entry("com.huawei.camera", "cam"),
                        Map.entry("com.android.calendar", "cal"),
                        Map.entry("com.android.mms", "mms"),
                        Map.entry("com.android.deskclock", "clk"),
                        Map.entry("com.huawei.music", "mus"),
                        Map.entry("com.huawei.calculator", "calc"),
                        Map.entry("com.huawei.photos", "pho")));
        check("c".equals(hnExpanded.get("com.hihonor.contacts"))
                && "b".equals(hnExpanded.get("com.honor.browser"))
                && "b".equals(hnExpanded.get("com.hihonor.android.browser"))
                && "b".equals(hnExpanded.get("com.hihonor.baidu.browser"))
                && "v".equals(hnExpanded.get("com.hihonor.video"))
                && "v".equals(hnExpanded.get("com.hihonor.hnvideoplayer"))
                && "mus".equals(hnExpanded.get("com.hihonor.hnmusicplayer"))
                && "mms".equals(hnExpanded.get("com.hihonor.mms"))
                && "cam".equals(hnExpanded.get("com.hihonor.camera"))
                && "cam".equals(hnExpanded.get("com.honor.camera"))
                && "cal".equals(hnExpanded.get("com.hihonor.calendar"))
                && "clk".equals(hnExpanded.get("com.hihonor.deskclock"))
                && "calc".equals(hnExpanded.get("com.hihonor.calculator"))
                && "pho".equals(hnExpanded.get("com.hihonor.photos"))
                && "hc".equals(hnExpanded.get("com.hihonor.hncloud")),
                "HNT 荣耀别名扩展异常: " + hnExpanded);
        check(ThemeArchive.expandAliases(ThemeArchive.Format.HNT, hnExpanded).equals(hnExpanded), "HNT 别名扩展须幂等");

        // vivo aliases
        LinkedHashMap<String, String> vivoExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.ITZ,
                Map.of("com.android.bbkcalculator", "calc", "com.android.notes", "notes", "com.android.dialer", "dial", "com.vivo.weather", "weather"));
        check("calc".equals(vivoExpanded.get("com.bbk.calculator"))
                && "notes".equals(vivoExpanded.get("com.vivo.notes"))
                && "dial".equals(vivoExpanded.get("com.android.dialer.BBKTwelveKeyDialer"))
                && "weather".equals(vivoExpanded.get("com.vivo.weather.WeatherMain")),
                "ITZ vivo 别名扩展异常: " + vivoExpanded);
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MAGISK_VIVO, vivoExpanded).equals(vivoExpanded), "MAGISK_VIVO 别名扩展须幂等");

        // ColorOS aliases
        LinkedHashMap<String, String> colorExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.COLOR, Map.of("com.heytap.themestore", "t", "com.oplus.games", "g"));
        check("t".equals(colorExpanded.get("com.nearme.themespace"))
                && "g".equals(colorExpanded.get("com.coloros.gamespace"))
                && "g".equals(colorExpanded.get("com.oplus.gamespace"))
                && "g".equals(colorExpanded.get("com.oneplus.gamespace")),
                "COLOR 别名扩展异常: " + colorExpanded);

        // Verify supplementSystemSlots in full & deviceOnly modes without overriding dedicated icons.
        LinkedHashMap<String, String> fullMtz = ThemeArchive.supplementSystemSlots(
                ThemeArchive.Format.MTZ,
                Map.of("com.miui.calculator", "dedicated_calc"),
                id -> "resolved_" + id,
                null);
        check("dedicated_calc".equals(fullMtz.get("com.miui.calculator")), "兜底绝不能覆盖已有专属图");
        check("resolved_icon8ac90cfc".equals(fullMtz.get("status_bar_toggle_lock"))
                && "resolved_icon8ac90cfc".equals(fullMtz.get("status_bar_toggle_lock_on"))
                && "resolved_icon9f79cdd9".equals(fullMtz.get("com.android.thememanager")),
                "MTZ 完整模式应补齐一键锁屏与主题商店兜底: " + fullMtz);

        LinkedHashMap<String, String> deviceMtz = ThemeArchive.supplementSystemSlots(
                ThemeArchive.Format.MTZ,
                Map.of(),
                id -> "resolved_" + id,
                Set.of("com.android.thememanager"));
        check("resolved_icon8ac90cfc".equals(deviceMtz.get("status_bar_toggle_lock"))
                && "resolved_icon8ac90cfc".equals(deviceMtz.get("status_bar_toggle_lock_on"))
                && "resolved_icon9f79cdd9".equals(deviceMtz.get("com.android.thememanager"))
                && !deviceMtz.containsKey("com.miui.calculator"),
                "MTZ 仅本机模式应必补一键锁屏并只补已装包: " + deviceMtz);

        LinkedHashMap<String, String> fullColor = ThemeArchive.supplementSystemSlots(
                ThemeArchive.Format.COLOR,
                Map.of(),
                id -> "resolved_" + id,
                null);
        check("resolved_icon051c2cc1".equals(fullColor.get("com.android.contacts"))
                && "resolved_iconf77dd4e4".equals(fullColor.get("com.coloros.soundrecorder"))
                && "resolved_iconfe909574".equals(fullColor.get("com.coloros.gamespaceui"))
                && "resolved_iconb9f239d6".equals(fullColor.get("com.coloros.findmyphone"))
                && "resolved_toast_app_market".equals(fullColor.get("com.oneplus.market")),
                "COLOR 应救回系统多图包与新兜底: " + fullColor);

        // Verify newly added HyperOS / Huawei-Honor / ColorOS aliases & cascaded fallbacks.
        LinkedHashMap<String, String> hyperNew = ThemeArchive.expandAliases(
                ThemeArchive.Format.MTZ,
                ThemeArchive.supplementSystemSlots(
                        ThemeArchive.Format.MTZ,
                        Map.of("com.miui.fm", "fm", "com.miui.findmy", "find", "com.miui.password", "pwd"),
                        id -> "resolved_" + id,
                        null));
        check("fm".equals(hyperNew.get("com.miui.fmradio"))
                && "find".equals(hyperNew.get("com.xiaomi.finddevice"))
                && "find".equals(hyperNew.get("com.xiaomi.xmsf.FindDevice"))
                && "pwd".equals(hyperNew.get("com.miui.passwords"))
                && "resolved_icon891a20f7".equals(hyperNew.get("com.miui.cloudservice"))
                && "resolved_icon891a20f7".equals(hyperNew.get("com.miui.micloudsync"))
                && "resolved_icon891a20f7".equals(hyperNew.get("com.xiaomi.xmsf.account.ui.MiCloudSettingsActivity"))
                && "resolved_iconfe909574".equals(hyperNew.get("com.xiaomi.gamecenter"))
                && "resolved_toast_mail_2b18067efe".equals(hyperNew.get("com.android.updater"))
                && "resolved_icon8a44bb5f".equals(hyperNew.get("com.mi.misupport"))
                && "resolved_icon5fe0b167".equals(hyperNew.get("com.miui.mishare.connectivity"))
                && "resolved_toast_moto_connect".equals(hyperNew.get("com.xiaomi.mirror")),
                "HyperOS 新增别名与级联兜底异常: " + hyperNew);

        LinkedHashMap<String, String> hwNew = ThemeArchive.expandAliases(
                ThemeArchive.Format.HWT,
                ThemeArchive.supplementSystemSlots(
                        ThemeArchive.Format.HWT,
                        Map.of(),
                        id -> "resolved_" + id,
                        null));
        check("resolved_icon9c1e1240".equals(hwNew.get("com.huawei.ar.measure"))
                && "resolved_iconfe909574".equals(hwNew.get("com.huawei.gamebox"))
                && "resolved_iconfe909574".equals(hwNew.get("com.huawei.gamecenter"))
                && "resolved_iconfe909574".equals(hwNew.get("com.huawei.gamebox.global"))
                && "resolved_icon891a20f7".equals(hwNew.get("com.huawei.hicloud"))
                && "resolved_app_databackup_foss".equals(hwNew.get("com.huawei.KoBackup"))
                && !hwNew.containsKey("com.hihonor.hncloud"),
                "HWT 新增别名与兜底异常: " + hwNew);
        LinkedHashMap<String, String> hnNew = ThemeArchive.expandAliases(
                ThemeArchive.Format.HNT,
                ThemeArchive.supplementSystemSlots(
                        ThemeArchive.Format.HNT,
                        Map.of("com.huawei.fans", "fans"),
                        id -> "resolved_" + id,
                        null));
        check("fans".equals(hnNew.get("com.honor.club"))
                && "resolved_icon9c1e1240".equals(hnNew.get("com.hihonor.ar.measure"))
                && "resolved_iconfe909574".equals(hnNew.get("com.hihonor.gamecenter"))
                && "resolved_icon891a20f7".equals(hnNew.get("com.hihonor.hncloud"))
                && "resolved_app_databackup_foss".equals(hnNew.get("com.hihonor.KoBackup")),
                "HNT 新增别名与兜底异常: " + hnNew);

        LinkedHashMap<String, String> colorNew = ThemeArchive.expandAliases(
                ThemeArchive.Format.COLOR,
                Map.of("com.oplus.games", "g", "com.android.dialer", "d", "com.android.contacts", "c",
                        "com.coloros.calendar", "cal", "com.coloros.weather2", "w", "com.coloros.alarmclock", "a"));
        check("g".equals(colorNew.get("com.coloros.gamespaceui"))
                && "d".equals(colorNew.get("com.android.phone"))
                && "c".equals(colorNew.get("com.android.providers.contacts"))
                && "cal".equals(colorNew.get("com.android.providers.calendar"))
                && "cal".equals(colorNew.get("com.oplus.calendar"))
                && "cal".equals(colorNew.get("com.oneplus.calendar"))
                && "w".equals(colorNew.get("net.oneplus.weather"))
                && "a".equals(colorNew.get("com.oneplus.deskclock")),
                "COLOR 新增别名异常: " + colorNew);

        // Verify vendor system package priority classification.
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.ITZ, "com.vivo.globalsearch")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.ITZ, "com.bbk.calculator")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.ITZ_COMPAT, "com.android.dialer")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MAGISK_VIVO, "com.iqoo.secure")
                && !ThemeArchive.isVendorSystemKey(ThemeArchive.Format.ITZ, "com.tencent.mm"),
                "ITZ 厂商系统包优先级判定异常");
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MTZ, "status_bar_toggle_lock")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MTZ, "com.miui.calculator")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MAGISK, "com.xiaomi.market")
                && !ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MTZ, "com.vivo.globalsearch"),
                "MTZ/MAGISK 厂商系统包优先级判定异常");
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.HNT, "com.hihonor.contacts")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.HWT, "com.huawei.browser")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.HWT, "com.example.android.notepad")
                && !ThemeArchive.isVendorSystemKey(ThemeArchive.Format.HNT, "com.miui.calculator"),
                "HWT/HNT 厂商系统包优先级判定异常");
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.COLOR, "com.coloros.soundrecorder")
                && ThemeArchive.isVendorSystemKey(ThemeArchive.Format.COLOR, "com.heytap.themestore")
                && !ThemeArchive.isVendorSystemKey(ThemeArchive.Format.ZIP, "com.android.contacts"),
                "COLOR/ZIP 厂商系统包优先级判定异常");

        // Test every format including case-insensitive deduplication.
        Map<String, String> sampleIcons = new LinkedHashMap<>();
        sampleIcons.put("com.synology.DSfile", "ds_upper");
        sampleIcons.put("com.synology.dsfile", "ds_lower");
        sampleIcons.put("a.b", "first");
        for (ThemeArchive.Format f : ThemeArchive.Format.values()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ThemeArchive.Result res = ThemeArchive.write(bytes, f, "吐司 & 测试", "Toast Test 1.0", "Brhiza", "1.9.8", sampleIcons, renderer, null);
            check(res.written == 2 && res.caseSkipped == 1 && res.limitSkipped == 0, f + " 去重结果异常: " + res.written + "/" + res.caseSkipped);
            Map<String, byte[]> outer = entries(bytes.toByteArray(), f.name());
            Map<String, byte[]> images = outer.containsKey("icons") ? entries(outer.get("icons"), f.name() + ":icons") : outer;
            if (f == ThemeArchive.Format.HWT) {
                Element root = parseXml(outer.get("description.xml")).getDocumentElement();
                check("HwTheme".equals(root.getTagName()), "HWT 根节点异常");
                check("HWTheme".equals(parseXml(outer.get("unlock/theme.xml")).getDocumentElement().getTagName()),
                        "HWT unlock/theme.xml 根节点异常");
                check("12.0.0".equals(tagText(root, "version")), "HWT 引擎版本异常");
                check("Toast Test 1.0".equals(tagText(root, "title")), "HWT 英文标题不应写死");
                check(outer.containsKey("wallpaper/home_wallpaper_0.jpg") && outer.containsKey("wallpaper/unlock_wallpaper_0.jpg"), "HWT 缺少壁纸");
                check(outer.containsKey("unlock/theme.xml") && outer.containsKey("preview/cover.jpg")
                        && outer.containsKey("preview/preview_widget_1.jpg")
                        && outer.containsKey("preview/preview_land_icons_0.jpg")
                        && outer.containsKey("preview/preview_land_unlock_0.jpg")
                        && outer.containsKey("preview/preview_land_widget_0.jpg"), "HWT 缺少锁屏或横竖屏预览");
            }
            if (f == ThemeArchive.Format.HNT) {
                Element root = parseXml(outer.get("description.xml")).getDocumentElement();
                check("HnTheme".equals(root.getTagName()), "HNT 根节点异常");
                check("HnTheme".equals(parseXml(outer.get("unlock/theme.xml")).getDocumentElement().getTagName()),
                        "HNT unlock/theme.xml 根节点异常");
                check("12.0.0".equals(tagText(root, "version")), "HNT 引擎版本异常");
                check(root.getElementsByTagName("screen").getLength() == 0, "HNT 不应包含 <screen> 标签");
                String extra = tagText(root, "extra");
                check(extra.contains("\"extraContentFlag\":\"0\"") && extra.contains("\"zh\"") && extra.contains("\"en\""), "HNT extra JSON 异常: " + extra);
                // Verify strict HnTheme child element order without <screen>.
                List<String> order = new ArrayList<>();
                NodeList kids = root.getChildNodes();
                for (int i = 0; i < kids.getLength(); i++) {
                    if (kids.item(i) instanceof Element) order.add(((Element) kids.item(i)).getTagName());
                }
                check(order.equals(List.of("title", "designer", "version", "briefInfo", "extra")), "HNT 标签顺序异常: " + order);
                check(outer.containsKey("wallpaper/home_wallpaper_0.jpg") && outer.containsKey("unlock/theme.xml")
                        && outer.containsKey("preview/cover.jpg")
                        && outer.containsKey("preview/preview_widget_1.jpg")
                        && outer.containsKey("preview/preview_land_unlock_0.jpg")
                        && outer.containsKey("preview/preview_land_widget_0.jpg"), "HNT 缺少完整主题壳文件");
            }
            if (f == ThemeArchive.Format.COLOR) {
                Element root = parseXml(outer.get("themeInfo.xml")).getDocumentElement();
                check("OplusSmartPhoneThemeInfo".equals(root.getTagName()), "COLOR 根节点异常");
                check("16000".equals(tagText(root, "EditorVersion")), "COLOR 默认 EditorVersion 异常: " + tagText(root, "EditorVersion"));
                check(root.getElementsByTagName("packageInfo").getLength() == 1, "COLOR 缺少 packageInfo");
                NodeList pkgNodes = ((Element) root.getElementsByTagName("packageInfo").item(0)).getElementsByTagName("package");
                Set<String> declared = new HashSet<>();
                for (int i = 0; i < pkgNodes.getLength(); i++) {
                    declared.add(((Element) pkgNodes.item(i)).getAttribute("name"));
                }
                check(declared.equals(Set.of("icons", "wallpaper")), "COLOR packageInfo 不应声明 picture 等幽灵模块: " + declared);
                check(root.getElementsByTagName("PackageName").getLength() == 1, "COLOR 缺少 PackageName");
                check(tagText(root, "LastModifyTime").matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"), "COLOR 时间格式异常");
                Map<String, byte[]> wall = entries(outer.get("wallpaper"), "COLOR:wallpaper");
                check(wall.containsKey("res/drawable-xxhdpi/oppo_default_wallpaper.jpg")
                        && wall.containsKey("res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg"),
                        "COLOR wallpaper 缺少 oppo_default 文件");
                check(outer.containsKey("picture/res/drawable-xxhdpi/preview_menu.png"), "COLOR 缺少预览图");
                String idx = new String(images.get("allApps.xml"), StandardCharsets.UTF_8);
                check(idx.contains("package=\"a.b\"") && idx.contains("package=\"com.synology.DSfile\"") && !idx.contains("dsfile"), "COLOR allApps.xml 异常");
            }
            if (f == ThemeArchive.Format.MTZ) {
                Element root = parseXml(outer.get("description.xml")).getDocumentElement();
                check("theme".equals(root.getTagName()), "MTZ 根节点应为 theme");
                check("15".equals(tagText(root, "uiVersion")) && !tagText(root, "miuiAdapterVersion").isEmpty(), "MTZ 版本标记异常");
                check(outer.containsKey("wallpaper/default_wallpaper.jpg")
                        && outer.containsKey("preview/preview_launcher_0.jpg")
                        && outer.containsKey("preview/en_US_icons_0.jpg")
                        && outer.containsKey("preview/en_US_launcher_0.jpg")
                        && outer.containsKey("preview/preview_lockscreen_0.jpg")
                        && outer.containsKey("com.miui.home"), "MTZ 缺少壁纸、预览或 com.miui.home");
                byte[] homeZip = outer.get("com.miui.home");
                check(homeZip.length == 22 && homeZip[0] == 'P' && homeZip[1] == 'K' && homeZip[2] == 5 && homeZip[3] == 6,
                        "MTZ com.miui.home 须为 22 字节最小合法空 ZIP");
                check(images.containsKey("transform_config.xml"), "MTZ icons 缺少 transform_config.xml");
                String mtzTc = new String(images.get("transform_config.xml"), StandardCharsets.UTF_8);
                check("IconTransform".equals(parseXml(images.get("transform_config.xml")).getDocumentElement().getTagName())
                        && mtzTc.contains("<PointsMapping>")
                        && mtzTc.contains("OverridedIrregularContentWidth value=\"54dp\""),
                        "MTZ transform_config.xml 缺少异形缩放配置");
            }
            if (f.vivo()) {
                String desc = new String(outer.get("description.xml"), StandardCharsets.UTF_8);
                Element root = parseXml(outer.get("description.xml")).getDocumentElement();
                check(!desc.contains("sysromver"), "ITZ 默认应省略 sysromver");
                String id = tagText(root, "id");
                check(id.matches("[1-9][0-9]{8}") && id.equals(tagText(root, "id3")) && id.equals(tagText(root, "uid")), "ITZ id/id3/uid 异常: " + id);
                check(outer.containsKey("wallpaper/default_wallpaper.jpg") && outer.containsKey("launcher/iconsize.xml")
                        && outer.containsKey("launcher/xxxhdpi/iconsize.xml")
                        && new String(outer.get("launcher/iconsize.xml"), StandardCharsets.UTF_8).contains("<originostheme>1</originostheme>")
                        && outer.containsKey("preview/preview_launcher_0.jpg") && outer.containsKey("preview/preview_lockscreen_0.jpg")
                        && outer.containsKey("preview/preview_launcher_1.png") && outer.containsKey("thumb/thumb_0.png")
                        && outer.containsKey("thumbnail.png"), "ITZ 缺少完整主题壳文件");
            }
            if (f.magisk()) {
                for (String req : new String[]{
                        "META-INF/com/google/android/updater-script",
                        "META-INF/com/google/android/update-binary",
                        "module.prop", "customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh", "icons"}) {
                    check(outer.containsKey(req), f + " 缺少 " + req);
                }
                String prop = new String(outer.get("module.prop"), StandardCharsets.UTF_8);
                check(prop.contains("id=toast_test_icons\n"), f + " module.prop id 异常: " + prop);
                check(prop.contains("versionCode=10908\n"), f + " module.prop versionCode 异常: " + prop);
                for (String script : new String[]{"META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh"}) {
                    byte[] raw = outer.get(script);
                    check(!(raw.length >= 3 && (raw[0] & 255) == 0xEF && (raw[1] & 255) == 0xBB && (raw[2] & 255) == 0xBF),
                            f + " 脚本含 BOM: " + script);
                    String text = new String(raw, StandardCharsets.UTF_8);
                    check(!text.contains("\r"), f + " 脚本含 CRLF: " + script);
                    check(!text.contains("chattr"), f + " 脚本不应包含 chattr: " + script);
                }
                check(new String(outer.get("service.sh"), StandardCharsets.UTF_8).contains("com.xiaomi.market"),
                        f + " service.sh 缺少应用商店图标缓存清理");
                check(!new String(outer.get("post-fs-data.sh"), StandardCharsets.UTF_8).contains("/data/user/0"),
                        f + " post-fs-data.sh 不应访问 /data/user/0");
                if (f == ThemeArchive.Format.MAGISK_VIVO) {
                    check(!images.containsKey("transform_config.xml"), "MAGISK_VIVO 不应包含 transform_config.xml");
                } else {
                    check(images.containsKey("transform_config.xml"), f + " 内嵌 icons 缺少 transform_config.xml");
                    String magiskTc = new String(images.get("transform_config.xml"), StandardCharsets.UTF_8);
                    check("IconTransform".equals(parseXml(images.get("transform_config.xml")).getDocumentElement().getTagName())
                            && magiskTc.contains("<PointsMapping>")
                            && magiskTc.contains("OverridedIrregularContentWidth value=\"54dp\""),
                            f + " transform_config.xml 缺少异形缩放配置");
                }
                check(images.containsKey("res/drawable-xxhdpi/a.b.png")
                        && images.containsKey("res/drawable-xxhdpi/com.synology.DSfile.png")
                        && !images.containsKey("res/drawable-xxhdpi/com.synology.dsfile.png"),
                        f + " 内嵌 icons 异常");
                // Syntax-check extracted POSIX shell scripts when /bin/sh is available.
                for (String script : new String[]{"META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh"}) {
                    File tmp = File.createTempFile("toast-sh-", ".sh");
                    try {
                        try (FileOutputStream fos = new FileOutputStream(tmp)) { fos.write(outer.get(script)); }
                        Process proc = new ProcessBuilder("sh", "-n", tmp.getAbsolutePath()).start();
                        check(proc.waitFor() == 0, f + " 脚本语法错误: " + script);
                    } finally {
                        tmp.delete();
                    }
                }
            }
            try {
                ThemeArchive.write(bytes, f, "Test", "Test", "1", Map.of("../bad", "first"), renderer);
                throw new AssertionError("Invalid package accepted");
            } catch (IOException expected) {
                check(expected.getMessage().contains("包名"), "非法包名提示异常");
            }
        }

        // Verify ColorOS shared-PNG deduplication.
        Map<String, String> sharedColorIcons = new LinkedHashMap<>();
        sharedColorIcons.put("a.one", "shared");
        sharedColorIcons.put("a.two", "shared");
        ByteArrayOutputStream colorDedupBytes = new ByteArrayOutputStream();
        ThemeArchive.Result colorDedupRes = ThemeArchive.write(
                colorDedupBytes, ThemeArchive.Format.COLOR, "Dedup", "Dedup", "Brhiza", "1.0",
                "16000", sharedColorIcons, renderer, null);
        check(colorDedupRes.written == 2, "COLOR 共享 PNG 去重 written 应为 2: " + colorDedupRes.written);
        Map<String, byte[]> colorDedupOuter = entries(colorDedupBytes.toByteArray(), "COLOR-DEDUP");
        Map<String, byte[]> colorDedupInner = entries(colorDedupOuter.get("icons"), "COLOR-DEDUP:icons");
        long dedupPngCount = colorDedupInner.keySet().stream()
                .filter(k -> k.startsWith("res/drawable-xxhdpi/") && k.endsWith(".png")).count();
        check(dedupPngCount == 1 && colorDedupInner.containsKey("res/drawable-xxhdpi/icon_1.png"),
                "COLOR 同 key 仅应写入 1 份 PNG，实际: " + dedupPngCount);
        NodeList dedupNodes = parseXml(colorDedupInner.get("allApps.xml")).getDocumentElement().getElementsByTagName("icon");
        check(dedupNodes.getLength() == 2
                && "icon_1.png".equals(((Element) dedupNodes.item(0)).getAttribute("name"))
                && "icon_1.png".equals(((Element) dedupNodes.item(1)).getAttribute("name")),
                "COLOR allApps.xml 应让两项共享 icon_1.png");

        // Verify ColorOS EditorVersion override and invalid-value fallback.
        ByteArrayOutputStream c15Bytes = new ByteArrayOutputStream();
        ThemeArchive.write(c15Bytes, ThemeArchive.Format.COLOR, "C15", "C15", "Brhiza", "1.0", "15000", sampleIcons, renderer, null);
        Element c15Root = parseXml(entries(c15Bytes.toByteArray(), "COLOR-15000").get("themeInfo.xml")).getDocumentElement();
        check("15000".equals(tagText(c15Root, "EditorVersion")), "COLOR 自定义 EditorVersion 异常");
        ByteArrayOutputStream badEdBytes = new ByteArrayOutputStream();
        ThemeArchive.write(badEdBytes, ThemeArchive.Format.COLOR, "BadEd", "BadEd", "Brhiza", "1.0", "bad", sampleIcons, renderer, null);
        Element badEdRoot = parseXml(entries(badEdBytes.toByteArray(), "COLOR-BAD").get("themeInfo.xml")).getDocumentElement();
        check("16000".equals(tagText(badEdRoot, "EditorVersion")), "COLOR 非法 EditorVersion 应回退 16000");

        // Verify ITZ 2000-icon hard cap protection.
        Map<String, String> many = new LinkedHashMap<>();
        for (int i = 0; i < 2050; i++) many.put("com.demo.app" + i, "k");
        ByteArrayOutputStream itzBytes = new ByteArrayOutputStream();
        ThemeArchive.Result capRes = ThemeArchive.write(itzBytes, ThemeArchive.Format.ITZ, "Cap", "Cap", "Brhiza", "1.0", many, renderer, null);
        check(capRes.written == 2000 && capRes.limitSkipped == 50, "ITZ 数量上限截断异常: " + capRes.written + "/" + capRes.limitSkipped);

        // Verify HNT 96 MiB byte limit protection using large incompressible payloads.
        byte[] blob = new byte[1024 * 1024];
        new Random(42).nextBytes(blob);
        ThemeArchive.Renderer bigRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(blob); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{1, 2}); }
            public void wallpaper(int w, int h, boolean lock, boolean png, OutputStream out) throws IOException { out.write(new byte[]{3, 4}); }
        };
        Map<String, String> bigMap = new LinkedHashMap<>();
        for (int i = 0; i < 105; i++) bigMap.put("com.big.app" + i, "b");
        ByteArrayOutputStream hntBytes = new ByteArrayOutputStream();
        ThemeArchive.Result byteRes = ThemeArchive.write(hntBytes, ThemeArchive.Format.HNT, "Big", "Big", "Brhiza", "1.0", bigMap, bigRenderer, null);
        check(byteRes.written > 90 && byteRes.written < 100 && byteRes.limitSkipped > 0
                && hntBytes.size() <= ThemeArchive.Format.HNT.maxBytes(),
                "HNT 容量上限截断异常: written=" + byteRes.written + " skipped=" + byteRes.limitSkipped + " bytes=" + hntBytes.size());

        // Verify dynamic icons: disabled emits nothing; enabled without assets safely skips.
        for (ThemeArchive.Format f : new ThemeArchive.Format[]{
                ThemeArchive.Format.MTZ, ThemeArchive.Format.HWT, ThemeArchive.Format.HNT,
                ThemeArchive.Format.ITZ, ThemeArchive.Format.COLOR, ThemeArchive.Format.MAGISK}) {
            ByteArrayOutputStream offOut = new ByteArrayOutputStream();
            ThemeArchive.Result offRes = ThemeArchive.write(offOut, f, "DynOff", "DynOff", "Brhiza", "1.0",
                    "16000", sampleIcons, renderer, null, null, false);
            check(offRes.dynamicWritten == 0, f + " 禁用动态时不应写入动态组");
            ByteArrayOutputStream emptyOut = new ByteArrayOutputStream();
            ThemeArchive.Result emptyRes = ThemeArchive.write(emptyOut, f, "DynEmpty", "DynEmpty", "Brhiza", "1.0",
                    "16000", sampleIcons, renderer, null, null, true);
            check(emptyRes.dynamicWritten == 0, f + " 无动态素材时不应写入空动态组");
            Map<String, byte[]> emptyOuter = entries(emptyOut.toByteArray(), f.name() + ":dyn-empty");
            Map<String, byte[]> emptyInner = emptyOuter.containsKey("icons")
                    ? entries(emptyOuter.get("icons"), f.name() + ":dyn-empty-icons") : emptyOuter;
            check(emptyInner.keySet().stream().noneMatch(k -> k.startsWith("fancy_icons/")
                    || k.startsWith("dynamic_icons/") || k.startsWith("icons/dynamic_icon/")),
                    f + " 无动态素材时不应写入空动态目录");
            if (f == ThemeArchive.Format.MTZ || f == ThemeArchive.Format.MAGISK) {
                check(new String(emptyInner.get("transform_config.xml"), StandardCharsets.UTF_8)
                        .contains("UseDynamicIcon\" value=\"false\""), f + " 无动态素材时 UseDynamicIcon 须为 false");
            }
        }

        // Verify 31-day calendar sprite mode (already available in toast/sugar/voxel).
        ThemeArchive.Renderer spriteRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) { return relPath.matches("calendar_d([1-9]|[12][0-9]|3[01])"); }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException { out.write(new byte[]{7, 8, (byte) size}); }
        };
        ByteArrayOutputStream mtzSpriteOut = new ByteArrayOutputStream();
        ThemeArchive.Result mtzSpriteRes = ThemeArchive.write(mtzSpriteOut, ThemeArchive.Format.MTZ, "Sprite", "Sprite",
                "Brhiza", "1.0", "16000", sampleIcons, spriteRenderer, null, null, true);
        check(mtzSpriteRes.dynamicWritten == 1, "MTZ 31 天日历应写入 1 组动态图标");
        Map<String, byte[]> mtzSpriteInner = entries(entries(mtzSpriteOut.toByteArray(), "MTZ-SPR").get("icons"), "MTZ-SPR:icons");
        check(mtzSpriteInner.containsKey("fancy_icons/com.android.calendar/calendar_d_1.png")
                && mtzSpriteInner.containsKey("fancy_icons/com.android.calendar/calendar_d_31.png")
                && mtzSpriteInner.containsKey("fancy_icons/com.android.calendar/manifest.xml")
                && mtzSpriteInner.containsKey("fancy_icons/com.xiaomi.calendar/calendar_d_1.png")
                && mtzSpriteInner.containsKey("fancy_icons/com.xiaomi.calendar/manifest.xml")
                && new String(mtzSpriteInner.get("transform_config.xml"), StandardCharsets.UTF_8)
                        .contains("UseDynamicIcon\" value=\"true\""),
                "MTZ 31 天日历动态文件或 UseDynamicIcon 异常");

        ByteArrayOutputStream hntSpriteOut = new ByteArrayOutputStream();
        ThemeArchive.Result hntSpriteRes = ThemeArchive.write(hntSpriteOut, ThemeArchive.Format.HNT, "Sprite", "Sprite",
                "Brhiza", "1.0", "16000", sampleIcons, spriteRenderer, null, null, true);
        check(hntSpriteRes.dynamicWritten == 1, "HNT 31 天日历应写入 1 组动态图标");
        Map<String, byte[]> hntSpriteOuter = entries(hntSpriteOut.toByteArray(), "HNT-SPR");
        check(!hntSpriteOuter.containsKey("com.hihonor.android.launcher"), "HNT 31 天日历不应写入 launcher theme.xml");
        Map<String, byte[]> hntSpriteInner = entries(hntSpriteOuter.get("icons"), "HNT-SPR:icons");
        check(hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/calendar1.png")
                && hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/calendar31.png")
                && hntSpriteInner.containsKey("dynamic_icons/com.hihonor.calendar/calendar1.png")
                && hntSpriteInner.containsKey("dynamic_icons/com.hihonor.calendar/calendar31.png")
                && !hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/ic_calendar_background.png")
                && !hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/calendar_background.png"),
                "HNT 31 天日历须双包名且互斥 omit 背景底图");

        ByteArrayOutputStream itzSpriteOut = new ByteArrayOutputStream();
        ThemeArchive.Result itzSpriteRes = ThemeArchive.write(itzSpriteOut, ThemeArchive.Format.ITZ, "Sprite", "Sprite",
                "Brhiza", "1.0", "16000", sampleIcons, spriteRenderer, null, null, true);
        check(itzSpriteRes.dynamicWritten == 1, "ITZ 31 天日历应写入 1 组动态图标");
        Map<String, byte[]> itzSpriteOuter = entries(itzSpriteOut.toByteArray(), "ITZ-SPR");
        check(itzSpriteOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/1.png")
                && itzSpriteOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/31.png")
                && new String(itzSpriteOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<dateimage>true</dateimage>")
                && new String(itzSpriteOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<calendartweek>false</calendartweek>")
                && new String(itzSpriteOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<weektextsize>0</weektextsize>")
                && new String(itzSpriteOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<weektopoffset>-300</weektopoffset>"),
                "ITZ 31 天日历动态文件或 manifest 异常");

        // Verify full dynamic assets (calendar_bg + digits + clock + weather + meta.json).
        Set<String> fullDynSet = new HashSet<>(Arrays.asList(
                "dynamic/calendar_bg.png", "dynamic/calendar_bg_dark.png",
                "dynamic/clock_bg.png", "dynamic/clock_dial.png", "dynamic/clock_hour.png",
                "dynamic/clock_minute.png", "dynamic/clock_second.png",
                "dynamic/weather_bg.png", "dynamic/weather_sunny.png", "dynamic/weather_cloudy.png",
                "dynamic/weather_overcast.png", "dynamic/weather_fog.png", "dynamic/weather_rain.png",
                "dynamic/weather_thunder.png", "dynamic/weather_snow.png", "dynamic/weather_night_clear.png"
        ));
        for (int d = 0; d <= 9; d++) fullDynSet.add("dynamic/calendar_digit_" + d + ".png");
        byte[] metaJson = "{\"calendarDateColor\":\"#112233\",\"calendarWeekdayColor\":\"#AA445566\",\"weatherTextColor\":\"#F0F0F0\"}"
                .getBytes(StandardCharsets.UTF_8);
        ThemeArchive.Renderer fullDynRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) { return fullDynSet.contains(relPath); }
            public byte[] readDynamicMeta() { return metaJson; }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException { out.write(new byte[]{7, 8, (byte) size, (byte) inset}); }
        };

        ByteArrayOutputStream mtzFullOut = new ByteArrayOutputStream();
        ThemeArchive.Result mtzFullRes = ThemeArchive.write(mtzFullOut, ThemeArchive.Format.MTZ, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        check(mtzFullRes.dynamicWritten == 3, "MTZ 全套动态应写入 3 组，实际 " + mtzFullRes.dynamicWritten);
        Map<String, byte[]> mtzFullInner = entries(entries(mtzFullOut.toByteArray(), "MTZ-FULL").get("icons"), "MTZ-FULL:icons");
        check(mtzFullInner.containsKey("fancy_icons/com.android.calendar/date_0.png")
                && mtzFullInner.containsKey("fancy_icons/com.android.deskclock/clock_second.png")
                && mtzFullInner.containsKey("fancy_icons/com.miui.weather2/weather_9.png")
                && new String(mtzFullInner.get("fancy_icons/com.miui.weather2/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("#FFF0F0F0"),
                "MTZ 全套动态条目或 meta 颜色异常");

        ByteArrayOutputStream hwtFullOut = new ByteArrayOutputStream();
        ThemeArchive.Result hwtFullRes = ThemeArchive.write(hwtFullOut, ThemeArchive.Format.HWT, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        check(hwtFullRes.dynamicWritten == 3, "HWT 全套动态应写入 3 组");
        Map<String, byte[]> hwtFullOuter = entries(hwtFullOut.toByteArray(), "HWT-FULL");
        Map<String, byte[]> hwtLauncher = entries(hwtFullOuter.get("com.huawei.android.launcher"), "HWT-LAUNCHER");
        String hwtThemeXml = new String(hwtLauncher.get("theme.xml"), StandardCharsets.UTF_8);
        check(hwtThemeXml.contains("<resources>") && hwtThemeXml.contains("#FF112233") && hwtThemeXml.contains("#AA445566"),
                "HWT launcher theme.xml 内容异常: " + hwtThemeXml);
        Map<String, byte[]> hwtFullInner = entries(hwtFullOuter.get("icons"), "HWT-FULL:icons");
        check(hwtFullInner.containsKey("dynamic_icons/com.huawei.deskclock/ic_deskclock_dial.png")
                && hwtFullInner.containsKey("dynamic_icons/com.android.deskclock/deskclock_bg.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.calendar/ic_calendar_background.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/ic_weather_background.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/sunny.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/rain.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/mostlycloudy.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/showers.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/thundershowers.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/unknown.png"),
                "HWT 全套动态文件缺失");

        ByteArrayOutputStream hntFullOut = new ByteArrayOutputStream();
        ThemeArchive.write(hntFullOut, ThemeArchive.Format.HNT, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        Map<String, byte[]> hntFullOuter = entries(hntFullOut.toByteArray(), "HNT-FULL");
        Map<String, byte[]> hntLauncher = entries(hntFullOuter.get("com.hihonor.android.launcher"), "HNT-LAUNCHER");
        check(new String(hntLauncher.get("theme.xml"), StandardCharsets.UTF_8).contains("<resources>")
                && hntLauncher.containsKey("night/theme.xml"), "HNT launcher 须含 <resources> 与 night/theme.xml");
        Map<String, byte[]> hntFullInner = entries(hntFullOuter.get("icons"), "HNT-FULL:icons");
        check(hntFullInner.containsKey("dynamic_icons/com.hihonor.calendar/ic_calendar_background.png")
                && Arrays.equals(hntFullInner.get("dynamic_icons/com.hihonor.calendar/ic_calendar_background.png"),
                        new byte[]{7, 8, (byte) 192, (byte) 10}),
                "HNT 动态图标须使用 inset=10");

        ByteArrayOutputStream itzFullOut = new ByteArrayOutputStream();
        Map<String, Integer> rotatedAngles = new HashMap<>();
        ThemeArchive.Renderer itzAngleRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) { return fullDynSet.contains(relPath); }
            public byte[] readDynamicMeta() { return metaJson; }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException { out.write(new byte[]{7, 8, (byte) size, (byte) inset}); }
            public void dynamicAsset(String relPath, int size, int inset, int rotateDegrees, OutputStream out) throws IOException {
                rotatedAngles.put(relPath, rotateDegrees);
                out.write(new byte[]{7, 8, (byte) size, (byte) inset, (byte) (rotateDegrees & 0xFF)});
            }
        };
        ThemeArchive.Result itzFullRes = ThemeArchive.write(itzFullOut, ThemeArchive.Format.ITZ, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, itzAngleRenderer, null, null, true);
        check(itzFullRes.dynamicWritten == 3, "ITZ 全套动态应写入 3 组，实际 " + itzFullRes.dynamicWritten);
        check(Integer.valueOf(0).equals(rotatedAngles.get("dynamic/clock_dial.png"))
                && Integer.valueOf(180).equals(rotatedAngles.get("dynamic/clock_hour.png"))
                && Integer.valueOf(180).equals(rotatedAngles.get("dynamic/clock_minute.png"))
                && Integer.valueOf(180).equals(rotatedAngles.get("dynamic/clock_second.png")),
                "ITZ 时钟指针须旋转 180° 且表盘保持 0°: " + rotatedAngles);
        Map<String, byte[]> itzFullOuter = entries(itzFullOut.toByteArray(), "ITZ-FULL");
        String itzCalManifest = new String(itzFullOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8);
        String itzClkManifest = new String(itzFullOuter.get("icons/dynamic_icon/com.android.BBKClock/manifest.xml"), StandardCharsets.UTF_8);
        String itzWeatherManifest = new String(itzFullOuter.get("icons/dynamic_icon/com.vivo.weather/manifest.xml"), StandardCharsets.UTF_8);
        check(itzFullOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/calendar_bg.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/calendar_bg_1x1_0.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/calendar_bg_1x1_1.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/dark/calendar_bg_1x1_0.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/dark/calendar_bg_1x1_1.png")
                && itzCalManifest.contains("<weektextcolor>" + 0x445566 + "</weektextcolor>")
                && itzCalManifest.contains("<datetextcolor>" + 0x112233 + "</datetextcolor>"),
                "ITZ 动态日历路径或十进制 RGB 色值异常: " + itzCalManifest);
        check(itzFullOuter.containsKey("icons/dynamic_icon/com.android.BBKClock/clock_dial.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.android.BBKClock/clock_hour.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.android.BBKClock/clock_minute.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.android.BBKClock/clock_dial_center.png")
                && itzClkManifest.contains("<enableClock>false</enableClock>")
                && itzClkManifest.contains("<enableSecond>true</enableSecond>")
                && itzClkManifest.contains("<hourleftoffset>-120</hourleftoffset>")
                && itzClkManifest.contains("<minleftoffset>-120</minleftoffset>")
                && itzClkManifest.contains("<centerleftoffset>-120</centerleftoffset>"),
                "ITZ 动态时钟文件或 manifest 异常");
        for (String wFile : new String[]{
                "dynamic_weather_sun.png", "dynamic_weather_cloudy.png", "dynamic_weather_overcast.png",
                "dynamic_weather_fog.png", "dynamic_weather_haze.png", "dynamic_weather_rain.png",
                "dynamic_weather_thunder.png", "dynamic_weather_snow.png",
                "dynamic_weather_bg.png", "dynamic_weather_degree.png", "dynamic_weather_minus.png"
        }) {
            check(itzFullOuter.containsKey("icons/dynamic_icon/com.vivo.weather/" + wFile),
                    "ITZ 动态天气文件缺失: " + wFile);
        }
        check(itzWeatherManifest.contains("<weatherEnabled>true</weatherEnabled>")
                && itzWeatherManifest.contains("<version>3</version>")
                && !itzWeatherManifest.contains("<enableWeather>")
                && itzWeatherManifest.contains("<degreetextcolor>16777215</degreetextcolor>")
                && itzWeatherManifest.contains("<degreetextcolorcloudy>16777215</degreetextcolorcloudy>")
                && itzWeatherManifest.contains("<temperaturetopoffset>0</temperaturetopoffset>")
                && itzWeatherManifest.contains("<temperaturetopoffset_46>0</temperaturetopoffset_46>")
                && itzWeatherManifest.contains("<tempnumtextsize>48</tempnumtextsize>")
                && itzWeatherManifest.contains("<tempoctextsize>44</tempoctextsize>")
                && itzWeatherManifest.contains("<tempnumtextsize_46>48</tempnumtextsize_46>")
                && itzWeatherManifest.contains("<tempoctextsize_46>44</tempoctextsize_46>")
                && itzWeatherManifest.contains("<background>dynamic_weather_bg.png</background>"),
                "ITZ 动态天气 v3 manifest 异常: " + itzWeatherManifest);
        // Verify renderVivoWeatherSprite hook is called for the 8 state sprites and NOT for dynamic_weather_bg.png.
        List<String> capsuleCalls = new ArrayList<>();
        ThemeArchive.Renderer capsuleRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) { return fullDynSet.contains(relPath); }
            public byte[] readDynamicMeta() { return "{\"weatherTextColor\":\"#FF2C2623\",\"weatherPillFill\":\"#F7FDF8EE\"}".getBytes(StandardCharsets.UTF_8); }
            public boolean renderVivoWeatherSprite(String relPath, int targetSize, int targetInset, OutputStream out) throws IOException {
                capsuleCalls.add(relPath);
                out.write(new byte[]{9, 8, 7, (byte) targetSize});
                return true;
            }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException { out.write(new byte[]{7, 8, (byte) size}); }
        };
        ByteArrayOutputStream capWeatherOut = new ByteArrayOutputStream();
        ThemeArchive.write(capWeatherOut, ThemeArchive.Format.ITZ, "CapW", "CapW",
                "Brhiza", "1.0", "16000", sampleIcons, capsuleRenderer, null, null, true);
        Map<String, byte[]> capWeatherMap = entries(capWeatherOut.toByteArray(), "ITZ-CAPW");
        check(capsuleCalls.size() == 8, "renderVivoWeatherSprite 应调用 8 次（态图），实际 " + capsuleCalls.size());
        check(Arrays.equals(capWeatherMap.get("icons/dynamic_icon/com.vivo.weather/dynamic_weather_sun.png"), new byte[]{9, 8, 7, (byte) 320}),
                "动态天气态图须写入 renderVivoWeatherSprite 结果");
        check(Arrays.equals(capWeatherMap.get("icons/dynamic_icon/com.vivo.weather/dynamic_weather_bg.png"), new byte[]{7, 8, (byte) 320}),
                "dynamic_weather_bg.png 不得调用胶囊叠加");

        ByteArrayOutputStream colorFullOut = new ByteArrayOutputStream();
        ThemeArchive.Result colorFullRes = ThemeArchive.write(colorFullOut, ThemeArchive.Format.COLOR, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        check(colorFullRes.dynamicWritten == 2, "COLOR 动态日历与时钟应写入 2 组");
        Map<String, byte[]> colorFullInner = entries(entries(colorFullOut.toByteArray(), "COLOR-FULL").get("icons"), "COLOR-FULL:icons");
        check(colorFullInner.containsKey("fancy_icons/ic_launcher_calender/manifest.xml")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_calendar/manifest.xml")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_clock/manifest.xml")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_clock/clock_day_bg.png")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_clock/clock_day_hour.png")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_clock/clock_day_minute.png"),
                "COLOR fancy_icons 缺失");

        // Verify styled digits.ttf font + calendarUseBg override + weather pill XML.
        byte[] fakeFont = new byte[]{0, 1, 0, 0, 9, 9, 9, 9};
        byte[] styledMeta = ("{\"calendarUseBg\":true,\"calendarDateColor\":\"#262320\","
                + "\"weatherTextColor\":\"#262320\",\"weatherPillFill\":\"#F0FBF8F2\","
                + "\"weatherPillBorder\":\"#C8BEB0\",\"weatherPillBorderWidth\":1.5,\"weatherPillRadius\":16}")
                .getBytes(StandardCharsets.UTF_8);
        Set<String> styledSet = new HashSet<>(fullDynSet);
        styledSet.add("dynamic/digits.ttf");
        List<Integer> styledDays = new ArrayList<>();
        ThemeArchive.Renderer styledRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) {
                return styledSet.contains(relPath) || relPath.matches("calendar_d([1-9]|[12][0-9]|3[01])");
            }
            public byte[] readDynamicMeta() { return styledMeta; }
            public byte[] readDynamicFont() { return fakeFont; }
            public boolean renderStyledCalendarDay(int day, int size, int inset, OutputStream out) throws IOException {
                styledDays.add(day);
                out.write(new byte[]{9, (byte) day, (byte) size});
                return true;
            }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException { out.write(new byte[]{7, 8, (byte) size}); }
        };

        ByteArrayOutputStream mtzStyledOut = new ByteArrayOutputStream();
        ThemeArchive.Result mtzStyledRes = ThemeArchive.write(mtzStyledOut, ThemeArchive.Format.MTZ, "Styled", "Styled",
                "Brhiza", "1.0", "16000", sampleIcons, styledRenderer, null, null, true);
        check(mtzStyledRes.dynamicWritten == 3 && styledDays.size() == 31, "MTZ 定制字体日历应实时合成 31 张");
        Map<String, byte[]> mtzStyledInner = entries(entries(mtzStyledOut.toByteArray(), "MTZ-STYLED").get("icons"), "MTZ-STYLED:icons");
        String weatherXml = new String(mtzStyledInner.get("fancy_icons/com.miui.weather2/manifest.xml"), StandardCharsets.UTF_8);
        check(mtzStyledInner.containsKey("fancy_icons/com.miui.weather2/digits.ttf")
                && Arrays.equals(mtzStyledInner.get("fancy_icons/com.miui.weather2/digits.ttf"), fakeFont)
                && weatherXml.contains("fontPath=\"digits.ttf\"")
                && weatherXml.contains("<Rectangle ")
                && weatherXml.contains("fillColor=\"#F0FBF8F2\"")
                && weatherXml.contains("cornerRadius=\"16,16\""),
                "MTZ 天气定制字体或胶囊 XML 异常: " + weatherXml);
        check(Arrays.equals(mtzStyledInner.get("fancy_icons/com.android.calendar/calendar_d_25.png"), new byte[]{9, 25, (byte) 182}),
                "calendarUseBg=true 应覆盖旧版 calendar_d25");

        styledDays.clear();
        ByteArrayOutputStream hwtStyledOut = new ByteArrayOutputStream();
        ThemeArchive.write(hwtStyledOut, ThemeArchive.Format.HWT, "Styled", "Styled",
                "Brhiza", "1.0", "16000", sampleIcons, styledRenderer, null, null, true);
        Map<String, byte[]> hwtStyledOuter = entries(hwtStyledOut.toByteArray(), "HWT-STYLED");
        check(!hwtStyledOuter.containsKey("com.huawei.android.launcher") && styledDays.size() == 31,
                "HWT 定制字体日历应免除 launcher 模块并合成 31 张");

        styledDays.clear();
        ByteArrayOutputStream itzStyledOut = new ByteArrayOutputStream();
        ThemeArchive.write(itzStyledOut, ThemeArchive.Format.ITZ, "Styled", "Styled",
                "Brhiza", "1.0", "16000", sampleIcons, styledRenderer, null, null, true);
        Map<String, byte[]> itzStyledOuter = entries(itzStyledOut.toByteArray(), "ITZ-STYLED");
        check(styledDays.size() == 31
                && itzStyledOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/25.png")
                && new String(itzStyledOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<dateimage>true</dateimage>")
                && new String(itzStyledOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<weektextsize>0</weektextsize>")
                && new String(itzStyledOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<weektopoffset>-300</weektopoffset>"),
                "ITZ 定制字体日历应输出 31 张并置 dateimage=true");

        // Verify full-theme mode fallback when assets/theme/theme.json is absent.
        ByteArrayOutputStream noFullOut = new ByteArrayOutputStream();
        ThemeArchive.Result noFullRes = ThemeArchive.write(noFullOut, ThemeArchive.Format.MTZ, "NoFull", "NoFull",
                "Brhiza", "1.0", "16000", sampleIcons, renderer, null, null, false, true);
        check(noFullRes.fullThemeModules == 0, "无 theme.json 时 fullThemeModules 应为 0");

        // Verify full-theme mode across all 5 vendor formats (+ HNT 96 MiB & ITZ 2000-icon caps).
        byte[] fullThemeMeta = ("{\"schemaVersion\":1,\"style\":\"toast\",\"displayName\":\"吐司拟物主题\","
                + "\"palette\":{\"accent\":\"#C86432\",\"qsActiveBg\":\"#C86432\",\"folderBgLight\":\"#CCFAF3E8\"},"
                + "\"lockscreen\":{\"clockColor\":\"#FFF8EE\",\"dateColor\":\"#E8D9C5\",\"unlockHint\":\"上滑解锁\",\"styleVariant\":\"skeuo\"},"
                + "\"launcher\":{\"folderCornerRadius\":22,\"indicatorActive\":\"#C86432\"}}")
                .getBytes(StandardCharsets.UTF_8);
        Set<String> fullThemeFiles = new HashSet<>(Arrays.asList(
                "theme/theme.json",
                "theme/wallpaper_home_light.webp", "theme/wallpaper_home_dark.webp",
                "theme/wallpaper_lock.webp", "theme/wallpaper_land.webp",
                "theme/folder_bg.png", "theme/folder_bg_dark.png",
                "theme/indicator_active.png", "theme/indicator_inactive.png",
                "theme/qs_tile_on.png", "theme/qs_tile_off.png", "theme/qs_tile_off_dark.png",
                "theme/status_battery_frame.png", "theme/lock_clock_frame.png", "theme/lock_badge.png",
                "theme/dial_btn.png", "theme/dial_btn_dark.png", "theme/dial_call.png",
                "theme/mms_bubble_out.png", "theme/mms_bubble_in.png",
                "theme/settings/wifi.png", "theme/settings/bt.png", "theme/settings/display.png",
                "theme/settings/sound.png", "theme/settings/battery.png", "theme/settings/storage.png",
                "theme/settings/security.png", "theme/settings/about.png"
        ));
        for (int i = 0; i <= 4; i++) {
            fullThemeFiles.add("theme/status_wifi_" + i + ".png");
            fullThemeFiles.add("theme/status_signal_" + i + ".png");
        }
        ThemeArchive.Renderer fullThemeRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasDynamicAsset(String relPath) { return fullDynSet.contains(relPath); }
            public byte[] readDynamicMeta() { return styledMeta; }
            public boolean hasFullThemeAsset(String relPath) { return fullThemeFiles.contains(relPath); }
            public byte[] readFullThemeMeta() { return fullThemeMeta; }
            public void themeImage(String relPath, int w, int h, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{11, 22, 33, 44});
            }
            public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{55, 66, 77, 88});
            }
            public void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException {
                out.write(new byte[]{7, 8, (byte) size});
            }
        };

        for (ThemeArchive.Format fmt : new ThemeArchive.Format[]{
                ThemeArchive.Format.ITZ, ThemeArchive.Format.HWT, ThemeArchive.Format.HNT,
                ThemeArchive.Format.MTZ, ThemeArchive.Format.COLOR}) {
            ByteArrayOutputStream fOut = new ByteArrayOutputStream();
            ThemeArchive.Result fRes = ThemeArchive.write(fOut, fmt, "完整主题测试", "Toast Full",
                    "Brhiza", "1.0", "16000", sampleIcons, fullThemeRenderer, null, null, true, true);
            int minMods = fmt == ThemeArchive.Format.HWT ? 6 : 9;
            check(fRes.fullThemeModules >= minMods, fmt + " fullThemeModules 过少: " + fRes.fullThemeModules);
            Map<String, byte[]> outerMap = entries(fOut.toByteArray(), fmt.name() + ":full");
            if (fmt == ThemeArchive.Format.HWT) {
                check(outerMap.containsKey("framework-res-hwext") && outerMap.containsKey("com.huawei.android.launcher")
                        && outerMap.containsKey("com.android.systemui") && outerMap.containsKey("com.android.contacts")
                        && outerMap.containsKey("com.android.mms") && outerMap.containsKey("com.android.incallui")
                        && !outerMap.containsKey("com.huawei.contacts") && !outerMap.containsKey("com.android.settings")
                        && !outerMap.containsKey("com.android.phone"),
                        "HWT 完整模块异常");
                check("HWTheme".equals(parseXml(outerMap.get("unlock/theme.xml")).getDocumentElement().getTagName())
                        && !outerMap.containsKey("unlock/lock_clock_frame.png"),
                        "HWT unlock 异常");
                Map<String, byte[]> hwFw = entries(outerMap.get("framework-res-hwext"), "HWT:fw");
                check("resources".equals(parseXml(hwFw.get("theme.xml")).getDocumentElement().getTagName())
                        && hwFw.keySet().stream().noneMatch(k -> k.startsWith("night/")),
                        "HWT framework-res-hwext 须为 <resources> 且无 night/");
            } else if (fmt == ThemeArchive.Format.HNT) {
                check(outerMap.containsKey("framework-res-hnext") && outerMap.containsKey("com.hihonor.android.launcher")
                        && outerMap.containsKey("com.android.systemui") && outerMap.containsKey("com.hihonor.contacts")
                        && outerMap.containsKey("com.hihonor.mms") && outerMap.containsKey("com.android.incallui")
                        && outerMap.containsKey("com.hihonor.filemanager") && outerMap.containsKey("com.hihonor.deskclock")
                        && outerMap.containsKey("com.hihonor.calendar") && !outerMap.containsKey("com.android.settings")
                        && !outerMap.containsKey("com.android.phone"),
                        "HNT 完整模块异常");
                check("HnTheme".equals(parseXml(outerMap.get("unlock/theme.xml")).getDocumentElement().getTagName())
                        && !outerMap.containsKey("unlock/lock_clock_frame.png"),
                        "HNT unlock 异常");
                check(!new String(outerMap.get("description.xml"), StandardCharsets.UTF_8).contains("<screen>"),
                        "HNT 完整主题不应含 <screen>");
                Map<String, byte[]> launcherMap = entries(outerMap.get("com.hihonor.android.launcher"), "HNT:launcher");
                check(new String(launcherMap.get("theme.xml"), StandardCharsets.UTF_8).contains("calendar_dynamic_date"),
                        "HNT 完整主题合并动态日历时应保留 calendar_dynamic_date");
            } else if (fmt == ThemeArchive.Format.MTZ) {
                check(outerMap.containsKey("lockscreen") && outerMap.containsKey("clock_2x4")
                        && outerMap.containsKey("miui.systemui.plugin") && outerMap.containsKey("com.android.systemui")
                        && outerMap.containsKey("com.android.settings") && outerMap.containsKey("com.android.contacts")
                        && outerMap.containsKey("com.android.mms") && outerMap.containsKey("com.miui.securitycenter")
                        && outerMap.containsKey("framework-res") && outerMap.containsKey("framework-miui-res")
                        && outerMap.get("com.miui.home").length > 22, "MTZ 完整官方 11 模块缺失");
                String mtzDesc = new String(outerMap.get("description.xml"), StandardCharsets.UTF_8);
                check(mtzDesc.contains("<miuiAdapterVersion>3.0</miuiAdapterVersion>"), "MTZ miuiAdapterVersion 须为 3.0");
                Map<String, byte[]> plugMap = entries(outerMap.get("miui.systemui.plugin"), "MTZ:plugin");
                String plugXml = new String(plugMap.get("theme_values.xml"), StandardCharsets.UTF_8);
                check(plugXml.contains("template=\"LightTemplate\"") && plugXml.contains("qs_card_enabled_color"),
                        "MTZ miui.systemui.plugin 模板或键值异常");
            } else if (fmt == ThemeArchive.Format.ITZ) {
                check(outerMap.containsKey("lockscreen") && outerMap.containsKey("com.android.systemui")
                        && outerMap.containsKey("com.vivo.systemuiplugin") && outerMap.containsKey("com.vivo.widget.gallery")
                        && outerMap.containsKey("vivo") && outerMap.containsKey("com.bbk.launcher2")
                        && outerMap.containsKey("com.android.dialer") && outerMap.containsKey("com.android.contacts")
                        && outerMap.containsKey("com.android.incallui") && outerMap.containsKey("com.android.mms")
                        && outerMap.containsKey("com.android.filemanager") && outerMap.containsKey("com.android.BBKClock")
                        && outerMap.containsKey("com.android.bbkcalculator") && outerMap.containsKey("com.android.packageinstaller")
                        && outerMap.containsKey("com.vivo.wallet") && outerMap.containsKey("com.vivo.weather")
                        && outerMap.containsKey("com.vivo.originui.aar") && outerMap.containsKey("com.vivo.originui")
                        && outerMap.containsKey("originui") && outerMap.containsKey("launcher/app_group_info.xml")
                        && outerMap.containsKey("com.vivo.puresearch") && outerMap.containsKey("framework-res"),
                        "ITZ 完整模块缺失");
                Map<String, byte[]> lsMap = entries(outerMap.get("lockscreen"), "ITZ:lockscreen");
                check(lsMap.size() == 1 && lsMap.containsKey("lockscreen.itz"),
                        "ITZ lockscreen 外层须仅含 lockscreen.itz，实际：" + lsMap.keySet());
                Map<String, byte[]> lsItz = entries(lsMap.get("lockscreen.itz"), "ITZ:lockscreen.itz");
                check(lsItz.containsKey("preview/preview_lockscreen_0.jpg")
                        && lsItz.containsKey("preview/preview_lockscreen_1.jpg"),
                        "ITZ lockscreen.itz 缺少双预览图");
                String lsDesc = new String(lsItz.get("description.xml"), StandardCharsets.UTF_8);
                check(lsDesc.contains("<![CDATA[-12]]>") && lsDesc.contains("<![CDATA[1720772889149]]>"),
                        "ITZ lockscreen.itz description.xml 缺少 -12 引擎标识");
                Map<String, byte[]> lsInner = entries(lsItz.get("lockscreen/1720772889149.zip"), "ITZ:lockscreen-inner");
                String vLsXml = new String(lsInner.get("manifest.xml"), StandardCharsets.UTF_8);
                check(vLsXml.contains("clock_mode") && vLsXml.contains("#battery_level")
                        && vLsXml.contains("max(#screen_height,2400)")
                        && vLsXml.contains("cornerRadius=\"3,3\"")
                        && vLsXml.contains("正在充电") && vLsXml.contains("min(max(#battery_level,0),100)*4.8")
                        && !vLsXml.contains("#FFD4A259") && !vLsXml.contains("#FFE8C280"),
                        "ITZ v11 锁屏或实时充电胶囊校验失败");
                Map<String, byte[]> vivoMap = entries(outerMap.get("vivo"), "ITZ:vivo");
                check(vivoMap.containsKey("vigour_bool_btn_handleft_normal_light.png")
                        && vivoMap.containsKey("vigour_preference_unround_bg_light.9.png")
                        && vivoMap.containsKey("vigour_list_search_bg_normal_light.9.png")
                        && vivoMap.containsKey("vigour_list_search_bar_bg_light.9.png"),
                        "ITZ vivo 缺少深层控件资源");
                check(!vivoMap.containsKey("res/drawable-sw360dp-xxhdpi/vigour_preference_round_bg_light.9.png"),
                        "ITZ 默认 OS6/7 模式不应写入 res/drawable-sw360dp-xxhdpi 点九图");
                byte[] rootPref = vivoMap.get("vigour_preference_round_bg_light.9.png");
                check(rootPref != null && !new String(rootPref, StandardCharsets.ISO_8859_1).contains("npTc"),
                        "ITZ 根目录卡片不应含 npTc 块");
                byte[] dlgBotL = vivoMap.get("vigour_dialog_bottom_light.9.png");
                byte[] dlgBotD = vivoMap.get("vigour_dialog_bottom_dark.9.png");
                check(dlgBotL != null && !new String(dlgBotL, StandardCharsets.ISO_8859_1).contains("npTc")
                        && dlgBotD != null && !new String(dlgBotD, StandardCharsets.ISO_8859_1).contains("npTc"),
                        "ITZ vivo 缺少 0-npTc vigour_dialog_bottom_{light,dark}.9.png");
                check(vivoMap.containsKey("vigour_dialog_full_light_os2.9.png"), "ITZ vivo 缺少 os2 弹窗背景");
                Map<String, byte[]> plugMap = entries(outerMap.get("com.vivo.systemuiplugin"), "ITZ:plugin");
                String plugXml = new String(plugMap.get("theme_values.xml"), StandardCharsets.UTF_8);
                check(plugXml.contains("<bool name=\"new_style\">true</bool>")
                        && plugXml.contains("vigour_color_track_gradient_startcolor"),
                        "ITZ plugin 缺少 new_style 或音量轨道渐变配色");
                Map<String, byte[]> sysMap = entries(outerMap.get("com.android.systemui"), "ITZ:sysui");
                String sysXml = new String(sysMap.get("theme_values.xml"), StandardCharsets.UTF_8);
                for (String sKey : new String[]{
                        "btn_statusbar_clean_normal_text_color", "btn_statusbar_clean_press_text_color",
                        "btn_statusbar_shield_normal_text_color", "btn_statusbar_shield_press_text_color",
                        "vivo_upslide_divider_background"
                }) {
                    check(sysXml.contains("name=\"" + sKey + "\""), "ITZ sysui 缺少配色键: " + sKey);
                }
                check(sysMap.containsKey("vivo_battery_engine_charge_20_19_color.png"),
                        "ITZ systemui 缺少快充电量帧");
                check(outerMap.keySet().stream().noneMatch(k -> k.startsWith("fonts/")), "ITZ 完整主题禁止包含 fonts/");
            } else if (fmt == ThemeArchive.Format.COLOR) {
                Element root = parseXml(outerMap.get("themeInfo.xml")).getDocumentElement();
                check("1".equals(tagText(root, "IsGlobalTheme")), "COLOR 完整主题 IsGlobalTheme 应为 1");
                check(outerMap.containsKey("assets") && outerMap.containsKey("lockscreen")
                        && outerMap.containsKey("com.android.launcher") && !outerMap.containsKey("com.oppo.launcher")
                        && outerMap.containsKey("com.android.systemui") && outerMap.containsKey("com.android.incallui")
                        && outerMap.containsKey("com.coloros.alarmclock") && !outerMap.containsKey("framework-res"),
                        "COLOR 完整官方 11 模块异常");
                Map<String, byte[]> cLs = entries(outerMap.get("lockscreen"), "COLOR:lockscreen");
                for (String rm : new String[]{"advance/manifest.xml", "advance/19x9/manifest.xml", "advance/20x9/manifest.xml", "advance/11x5/manifest.xml"}) {
                    byte[] rawM = cLs.get(rm);
                    check(rawM != null, "COLOR 锁屏缺少比例清单: " + rm);
                    String txtM = new String(rawM, StandardCharsets.UTF_8);
                    check(txtM.contains("clock_mode") && txtM.contains("#battery_level"),
                            "COLOR 锁屏清单缺少 clock_mode 或 #battery_level: " + rm);
                }
            } else if (fmt == ThemeArchive.Format.MTZ) {
                Map<String, byte[]> mLs = entries(outerMap.get("lockscreen"), "MTZ:lockscreen");
                String mLsXml = new String(mLs.get("advance/manifest.xml"), StandardCharsets.UTF_8);
                check(mLsXml.contains("clock_mode") && mLsXml.contains("#battery_level"),
                        "MTZ v11 锁屏缺少 clock_mode 或 #battery_level");
                Map<String, byte[]> mClk = entries(outerMap.get("clock_2x4"), "MTZ:clock_2x4");
                String mClkXml = new String(mClk.get("advance/manifest.xml"), StandardCharsets.UTF_8);
                check(mClkXml.contains("widget_mode"), "MTZ v11 clock_2x4 缺少 widget_mode");
            } else if (fmt == ThemeArchive.Format.HWT || fmt == ThemeArchive.Format.HNT) {
                String uXml = new String(outerMap.get("unlock/theme.xml"), StandardCharsets.UTF_8);
                check(uXml.contains("dynamicPath=\"lockscreen\""), fmt + " v11 unlock/theme.xml 缺少 dynamicPath");
                byte[] dLs = outerMap.get("unlock/lockscreen/manifest.xml");
                check(dLs != null, fmt + " v11 缺少 unlock/lockscreen/manifest.xml");
                String dLsXml = new String(dLs, StandardCharsets.UTF_8);
                check(dLsXml.contains("clock_mode") && dLsXml.contains("#battery_level"),
                        fmt + " v11 动态锁屏缺少 clock_mode 或 #battery_level");
                if (fmt == ThemeArchive.Format.HNT) {
                    check(outerMap.containsKey("com.hihonor.notepad")
                            && outerMap.containsKey("com.android.systemui.notification"),
                            "HNT v11 缺少 notepad 或 notification 模块");
                    Map<String, byte[]> np = entries(outerMap.get("com.hihonor.notepad"), "HNT:notepad");
                    check(parseXml(np.get("theme.xml")).getElementsByTagName("color").getLength() == 15,
                            "HNT notepad 配色键应为 15");
                    Map<String, byte[]> nf = entries(outerMap.get("com.android.systemui.notification"), "HNT:notification");
                    String nfXml = new String(nf.get("theme.xml"), StandardCharsets.UTF_8);
                    check(nfXml.contains("hnnotification_center_theme_color"),
                            "HNT notification 缺少 hnnotification_center_theme_color");
                }
            }
        }

        // Verify HNT 96 MiB cap & ITZ 2000-icon cap still hold in full-theme mode.
        ByteArrayOutputStream fullItzCap = new ByteArrayOutputStream();
        ThemeArchive.Result fullItzRes = ThemeArchive.write(fullItzCap, ThemeArchive.Format.ITZ, "CapFull", "CapFull",
                "Brhiza", "1.0", "16000", many, fullThemeRenderer, null, null, false, true);
        check(fullItzRes.written == 2000 && fullItzRes.limitSkipped == 50,
                "ITZ 完整主题数量上限截断异常: " + fullItzRes.written + "/" + fullItzRes.limitSkipped);

        ThemeArchive.Renderer fullBigRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(blob); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{1, 2}); }
            public boolean hasFullThemeAsset(String relPath) { return fullThemeFiles.contains(relPath); }
            public byte[] readFullThemeMeta() { return fullThemeMeta; }
            public void themeImage(String relPath, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{1, 2}); }
            public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{3, 4}); }
        };
        ByteArrayOutputStream fullHntCap = new ByteArrayOutputStream();
        ThemeArchive.Result fullHntRes = ThemeArchive.write(fullHntCap, ThemeArchive.Format.HNT, "BigFull", "BigFull",
                "Brhiza", "1.0", "16000", bigMap, fullBigRenderer, null, null, false, true);
        check(fullHntRes.written > 85 && fullHntRes.limitSkipped > 0 && fullHntCap.size() <= ThemeArchive.Format.HNT.maxBytes(),
                "HNT 完整主题 96 MiB 上限截断异常: written=" + fullHntRes.written + " bytes=" + fullHntCap.size());

        // Verify v9.0 clean Control Center: NO QS/CC/focus switch overrides, 20 battery keys + harmonious derived palette, kept music/footer/vol/power/lockscreen assets.
        byte[] fakeWebpOn = new byte[]{'R', 'I', 'F', 'F', 10, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', 'X'};
        byte[] fakePngOff = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};
        byte[] fakeVolLight = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4};
        byte[] fakeMusicBg = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 6, 6, 6, 6};
        byte[] fakeFooterVol = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 7, 7, 7, 7};
        byte[] fakePower = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 8, 8, 8, 8};
        Map<String, byte[]> v9Assets = new HashMap<>();
        // Deliberately include legacy qs/cc/focus assets to prove engine strips/ignores them in v9.0.
        v9Assets.put("theme/qs/qs_wifi_on.webp", fakeWebpOn);
        v9Assets.put("theme/qs/qs_wifi_off.png", fakePngOff);
        v9Assets.put("theme/qs/qs_monster_off.png", fakePngOff);
        v9Assets.put("theme/focus/sleep_on.webp", fakeWebpOn);
        v9Assets.put("theme/focus/sleep_off.png", fakePngOff);
        v9Assets.put("theme/cc/cc_setting.png", fakePngOff);
        v9Assets.put("theme/cc/cc_music_play.png", fakePngOff);
        v9Assets.put("theme/cc/cc_volume_speaker.png", fakePngOff);
        v9Assets.put("theme/cc/cc_focus_guide.png", fakePngOff);
        // Kept v9.0 assets
        v9Assets.put("theme/qs_music_tile_bg.png", fakeMusicBg);
        v9Assets.put("theme/footer_volume_bg.png", fakeFooterVol);
        v9Assets.put("theme/vol/vol_media_light.png", fakeVolLight);
        v9Assets.put("theme/vol/vol_media_mute_light.png", fakeVolLight);
        for (String pk : new String[]{"reboot", "shutdown", "sos", "update"}) {
            v9Assets.put("theme/power/" + pk + ".png", fakePower);
        }
        ThemeArchive.Renderer v9Renderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasFullThemeAsset(String relPath) {
                return fullThemeFiles.contains(relPath) || v9Assets.containsKey(relPath);
            }
            public byte[] readFullThemeMeta() { return fullThemeMeta; }
            public byte[] readFullThemeAssetBytes(String relPath) { return v9Assets.get(relPath); }
            public void themeImage(String relPath, int w, int h, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{11, 22, 33, 44});
            }
            public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream out) throws IOException {
                out.write(new byte[]{55, 66, 77, 88});
            }
        };
        ByteArrayOutputStream v9Out = new ByteArrayOutputStream();
        ThemeArchive.write(v9Out, ThemeArchive.Format.ITZ, "V90", "Toast V90",
                "Brhiza", "1.0", "16000", sampleIcons, v9Renderer, null, null, false, true);
        Map<String, byte[]> v9Outer = entries(v9Out.toByteArray(), "ITZ-V90");
        Map<String, byte[]> v9Plug = entries(v9Outer.get("com.vivo.systemuiplugin"), "ITZ-V90:plugin");
        Map<String, byte[]> v9Sys = entries(v9Outer.get("com.android.systemui"), "ITZ-V90:sysui");
        String v9PlugXml = new String(v9Plug.get("theme_values.xml"), StandardCharsets.UTF_8);
        for (String bKey : new String[]{
                "vivo_qs_battery_default_color", "vivo_qs_battery_click_color",
                "vivo_qs_battery_default_theme_bg_color", "vivo_qs_battery_default_theme_fill_color",
                "vivo_qs_battery_default_theme_bg_active_color", "vivo_qs_battery_default_theme_fill_active_color",
                "vivo_qs_battery_black_theme_bg_color", "vivo_qs_battery_black_thme_fill_color",
                "vivo_qs_battery_black_theme_bg_active_color", "vivo_qs_battery_black_thme_fill_active_color",
                "vivo_qs_battery_spring_theme_bg_color", "vivo_qs_battery_spring_thme_fill_color",
                "vivo_qs_battery_spring_theme_bg_active_color", "vivo_qs_battery_spring_thme_fill_active_color",
                "vivo_qs_battery_merge_normal_bg_color", "vivo_qs_battery_merge_normal_fill_color",
                "vivo_qs_battery_merge_dark_bg_color", "vivo_qs_battery_merge_dark_fill_color",
                "vivo_qs_battery_merge_bg_active_color", "vivo_qs_battery_merge_fill_active_color"
        }) {
            check(v9PlugXml.contains("name=\"" + bKey + "\""), "v9.0 plugin 缺少电池配色键: " + bKey);
        }
        check(v9PlugXml.contains("name=\"vivo_qs_battery_default_color\">#FF8C4E2B</color>")
                && v9PlugXml.contains("name=\"vivo_qs_battery_click_color\">#FFFFFDF9</color>")
                && v9PlugXml.contains("name=\"vivo_qs_battery_default_theme_bg_color\">#38C85A2B</color>")
                && v9PlugXml.contains("name=\"vivo_qs_battery_default_theme_fill_color\">#FF8C4E2B</color>")
                && v9PlugXml.contains("name=\"vivo_qs_battery_default_theme_fill_active_color\">#FFC85A2B</color>"),
                "toast v9.0 电池鲜明配色异常");
        for (String fn : v9Plug.keySet()) {
            check(!fn.startsWith("vivo_super_qs_")
                    && !fn.startsWith("vivo_quick_settings_")
                    && !fn.startsWith("vivo_qs_focus_mode_")
                    && !fn.startsWith("qs_control_center_music_icon_"),
                    "v9.0 plugin 不应包含开关/按钮覆盖图: " + fn);
        }
        for (String fn : v9Sys.keySet()) {
            check(!fn.startsWith("vivo_qs_focus_mode_"),
                    "v9.0 sysui 不应包含专注模式图标覆盖: " + fn);
        }
        check(Arrays.equals(v9Plug.get("control_center_music_qs_tile_bg.png"), fakeMusicBg), "v9.0 plugin 缺少音乐卡底图");
        check(Arrays.equals(v9Plug.get("vivo_footer_volume_bg.png"), fakeFooterVol), "v9.0 plugin 缺少底部音量背景");
        check(Arrays.equals(v9Plug.get("vivo_volume_ic_audio_vol.png"), fakeVolLight), "v9.0 plugin 音量图标应保留 vol/*");
        check(Arrays.equals(v9Sys.get("vivo_volume_ic_audio_vol.png"), fakeVolLight), "v9.0 sysui 音量图标应保留 vol/*");
        for (String pwFn : new String[]{"vivo_reboot_image.png", "vivo_shutdown_image.png", "vivo_shutdown_sos_button.png", "vivo_shutdown_dialog_update.png"}) {
            check(Arrays.equals(v9Plug.get(pwFn), fakePower) && Arrays.equals(v9Sys.get(pwFn), fakePower),
                    "v9.0 电源菜单图标缺失: " + pwFn);
        }

        // Verify derived 20-key battery palette for non-toast/sugar/voxel styles (e.g. light/liuli/dotmatrix).
        byte[] lightMeta = ("{\"schemaVersion\":1,\"style\":\"liuli\",\"displayName\":\"吐司琉璃主题\","
                + "\"palette\":{\"accent\":\"#2E86AB\",\"accentSecondary\":\"#1B5E7A\","
                + "\"surfaceLight\":\"#F0F7FA\",\"surfaceCardLight\":\"#FFFFFF\",\"textPrimaryDark\":\"#EAF6FA\"}}")
                .getBytes(StandardCharsets.UTF_8);
        ThemeArchive.Renderer liuliRenderer = new ThemeArchive.Renderer() {
            public void icon(String key, OutputStream out) throws IOException { out.write(new byte[]{1, 2, 3, 4}); }
            public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{5, 6}); }
            public boolean hasFullThemeAsset(String relPath) { return fullThemeFiles.contains(relPath); }
            public byte[] readFullThemeMeta() { return lightMeta; }
            public void themeImage(String relPath, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{11, 22, 33, 44}); }
            public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream out) throws IOException { out.write(new byte[]{55, 66, 77, 88}); }
        };
        ByteArrayOutputStream liuliOut = new ByteArrayOutputStream();
        ThemeArchive.write(liuliOut, ThemeArchive.Format.ITZ, "Liuli90", "Liuli V90",
                "Brhiza", "1.0", "16000", sampleIcons, liuliRenderer, null, null, false, true);
        Map<String, byte[]> liuliPlug = entries(entries(liuliOut.toByteArray(), "ITZ-LIULI").get("com.vivo.systemuiplugin"), "ITZ-LIULI:plugin");
        String liuliXml = new String(liuliPlug.get("theme_values.xml"), StandardCharsets.UTF_8);
        check(liuliXml.contains("name=\"vivo_qs_battery_default_color\">#FF1B5E7A</color>")
                && liuliXml.contains("name=\"vivo_qs_battery_default_theme_bg_color\">#382E86AB</color>")
                && liuliXml.contains("name=\"vivo_qs_battery_default_theme_fill_active_color\">#FF2E86AB</color>")
                && liuliXml.contains("name=\"vivo_qs_battery_black_thme_fill_color\">#FFA8CFDE</color>")
                && liuliXml.contains("name=\"vivo_qs_battery_merge_dark_fill_color\">#FFB5D7E4</color>"),
                "v9.0 派生电池配色异常: " + liuliXml);

        System.out.println("主题映射、合规 ZIP 头、完整主题壳、完整全局主题、Activity 救回、大小写去重、动态图标、纯配色控制中心与上限校验通过");
    }
}
