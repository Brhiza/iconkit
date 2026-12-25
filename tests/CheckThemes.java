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
        check(mtzExpanded.size() == 34, "HyperOS 应补齐 18 个缺失别名并保留显式映射，实际 " + mtzExpanded.size());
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
                && "cal".equals(mtzExpanded.get("com.android.providers.calendar")),
                "HyperOS 别名映射错误");
        LinkedHashMap<String, String> themeRev = ThemeArchive.expandAliases(
                ThemeArchive.Format.MTZ, Map.of("com.android.thememanager", "theme_fb"));
        check("theme_fb".equals(themeRev.get("com.miui.themestore")), "com.android.thememanager 应反向补齐 com.miui.themestore");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MTZ, mtzExpanded).equals(mtzExpanded), "HyperOS 别名扩展须幂等");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MAGISK, hyperSrc).size() == 34, "MAGISK 应扩展 HyperOS 别名");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.MAGISK_VIVO, hyperSrc).size() == hyperSrc.size(),
                "MAGISK_VIVO 不应扩展 HyperOS 别名");
        check(ThemeArchive.expandAliases(ThemeArchive.Format.ZIP, hyperSrc).size() == hyperSrc.size(),
                "ZIP 不应扩展任何厂商别名");

        // Huawei / Honor chained aliases
        LinkedHashMap<String, String> hwExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.HWT,
                Map.of("com.android.contacts", "c", "com.huawei.browser", "b", "com.huawei.himovie", "v", "com.huawei.hicloud", "hc"));
        check("c".equals(hwExpanded.get("com.huawei.contacts"))
                && "c".equals(hwExpanded.get("com.hihonor.contacts"))
                && "b".equals(hwExpanded.get("com.honor.browser"))
                && "b".equals(hwExpanded.get("com.hihonor.android.browser"))
                && "b".equals(hwExpanded.get("com.hihonor.baidu.browser"))
                && "v".equals(hwExpanded.get("com.hihonor.video"))
                && "hc".equals(hwExpanded.get("com.hihonor.hncloud")),
                "HWT 华为/荣耀别名扩展异常: " + hwExpanded);
        check(ThemeArchive.expandAliases(ThemeArchive.Format.HNT, hwExpanded).equals(hwExpanded), "HNT 别名扩展须幂等");

        // vivo aliases
        LinkedHashMap<String, String> vivoExpanded = ThemeArchive.expandAliases(
                ThemeArchive.Format.ITZ,
                Map.of("com.android.bbkcalculator", "calc", "com.android.notes", "notes", "com.android.dialer", "dial"));
        check("calc".equals(vivoExpanded.get("com.bbk.calculator"))
                && "notes".equals(vivoExpanded.get("com.vivo.notes"))
                && "dial".equals(vivoExpanded.get("com.android.dialer.BBKTwelveKeyDialer")),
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
                        Map.of("com.huawei.fans", "fans"),
                        id -> "resolved_" + id,
                        null));
        check("fans".equals(hwNew.get("com.honor.club"))
                && "resolved_icon9c1e1240".equals(hwNew.get("com.huawei.ar.measure"))
                && "resolved_icon9c1e1240".equals(hwNew.get("com.hihonor.ar.measure"))
                && "resolved_iconfe909574".equals(hwNew.get("com.huawei.gamebox"))
                && "resolved_iconfe909574".equals(hwNew.get("com.hihonor.gamecenter"))
                && "resolved_iconfe909574".equals(hwNew.get("com.huawei.gamebox.global"))
                && "resolved_icon891a20f7".equals(hwNew.get("com.hihonor.hncloud"))
                && "resolved_icon891a20f7".equals(hwNew.get("com.huawei.hicloud"))
                && "resolved_app_databackup_foss".equals(hwNew.get("com.huawei.KoBackup"))
                && "resolved_app_databackup_foss".equals(hwNew.get("com.hihonor.KoBackup")),
                "HWT 新增别名与兜底异常: " + hwNew);

        LinkedHashMap<String, String> colorNew = ThemeArchive.expandAliases(
                ThemeArchive.Format.COLOR,
                Map.of("com.oplus.games", "g", "com.android.dialer", "d", "com.android.contacts", "c", "com.coloros.calendar", "cal"));
        check("g".equals(colorNew.get("com.coloros.gamespaceui"))
                && "d".equals(colorNew.get("com.android.phone"))
                && "c".equals(colorNew.get("com.android.providers.contacts"))
                && "cal".equals(colorNew.get("com.android.providers.calendar")),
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
                        "module.prop", "customize.sh", "post-fs-data.sh", "uninstall.sh", "icons"}) {
                    check(outer.containsKey(req), f + " 缺少 " + req);
                }
                String prop = new String(outer.get("module.prop"), StandardCharsets.UTF_8);
                check(prop.contains("id=toast_test_icons\n"), f + " module.prop id 异常: " + prop);
                check(prop.contains("versionCode=10908\n"), f + " module.prop versionCode 异常: " + prop);
                for (String script : new String[]{"META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "uninstall.sh"}) {
                    byte[] raw = outer.get(script);
                    check(!(raw.length >= 3 && (raw[0] & 255) == 0xEF && (raw[1] & 255) == 0xBB && (raw[2] & 255) == 0xBF),
                            f + " 脚本含 BOM: " + script);
                    String text = new String(raw, StandardCharsets.UTF_8);
                    check(!text.contains("\r"), f + " 脚本含 CRLF: " + script);
                    check(!text.contains("chattr"), f + " 脚本不应包含 chattr: " + script);
                }
                check(new String(outer.get("post-fs-data.sh"), StandardCharsets.UTF_8).contains("com.xiaomi.market"),
                        f + " post-fs-data.sh 缺少应用商店图标缓存清理");
                check(images.containsKey("transform_config.xml"), f + " 内嵌 icons 缺少 transform_config.xml");
                String magiskTc = new String(images.get("transform_config.xml"), StandardCharsets.UTF_8);
                check("IconTransform".equals(parseXml(images.get("transform_config.xml")).getDocumentElement().getTagName())
                        && magiskTc.contains("<PointsMapping>")
                        && magiskTc.contains("OverridedIrregularContentWidth value=\"54dp\""),
                        f + " transform_config.xml 缺少异形缩放配置");
                check(images.containsKey("res/drawable-xxhdpi/a.b.png")
                        && images.containsKey("res/drawable-xxhdpi/com.synology.DSfile.png")
                        && !images.containsKey("res/drawable-xxhdpi/com.synology.dsfile.png"),
                        f + " 内嵌 icons 异常");
                // Syntax-check extracted POSIX shell scripts when /bin/sh is available.
                for (String script : new String[]{"META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "uninstall.sh"}) {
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
                && !hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/ic_calendar_background.png")
                && !hntSpriteInner.containsKey("dynamic_icons/com.android.calendar/calendar_background.png"),
                "HNT 31 天日历须互斥 omit 背景底图");

        ByteArrayOutputStream itzSpriteOut = new ByteArrayOutputStream();
        ThemeArchive.Result itzSpriteRes = ThemeArchive.write(itzSpriteOut, ThemeArchive.Format.ITZ, "Sprite", "Sprite",
                "Brhiza", "1.0", "16000", sampleIcons, spriteRenderer, null, null, true);
        check(itzSpriteRes.dynamicWritten == 1, "ITZ 31 天日历应写入 1 组动态图标");
        Map<String, byte[]> itzSpriteOuter = entries(itzSpriteOut.toByteArray(), "ITZ-SPR");
        check(itzSpriteOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/1.png")
                && itzSpriteOuter.containsKey("icons/dynamic_icon/com.bbk.calendar/31.png")
                && new String(itzSpriteOuter.get("icons/dynamic_icon/com.bbk.calendar/manifest.xml"), StandardCharsets.UTF_8)
                        .contains("<dateimage>true</dateimage>"),
                "ITZ 31 天日历动态文件或 manifest 异常");

        // Verify full dynamic assets (calendar_bg + digits + clock + weather + meta.json).
        Set<String> fullDynSet = new HashSet<>(Arrays.asList(
                "dynamic/calendar_bg.png", "dynamic/calendar_bg_dark.png",
                "dynamic/clock_bg.png", "dynamic/clock_dial.png", "dynamic/clock_hour.png",
                "dynamic/clock_minute.png", "dynamic/clock_second.png",
                "dynamic/weather_bg.png", "dynamic/weather_sunny.png", "dynamic/weather_rain.png",
                "dynamic/weather_night_clear.png"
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
        check(hwtThemeXml.contains("<hwthemes>") && hwtThemeXml.contains("#FF112233") && hwtThemeXml.contains("#AA445566"),
                "HWT launcher theme.xml 内容异常: " + hwtThemeXml);
        Map<String, byte[]> hwtFullInner = entries(hwtFullOuter.get("icons"), "HWT-FULL:icons");
        check(hwtFullInner.containsKey("dynamic_icons/com.huawei.deskclock/ic_deskclock_dial.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/sunny.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/rain.png")
                && hwtFullInner.containsKey("dynamic_icons/com.huawei.android.totemweather/clear-night.png"),
                "HWT 全套动态文件缺失");

        ByteArrayOutputStream hntFullOut = new ByteArrayOutputStream();
        ThemeArchive.write(hntFullOut, ThemeArchive.Format.HNT, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        Map<String, byte[]> hntLauncher = entries(entries(hntFullOut.toByteArray(), "HNT-FULL").get("com.hihonor.android.launcher"), "HNT-LAUNCHER");
        check(new String(hntLauncher.get("theme.xml"), StandardCharsets.UTF_8).contains("<resources>")
                && hntLauncher.containsKey("night/theme.xml"), "HNT launcher 须含 <resources> 与 night/theme.xml");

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
                && itzClkManifest.contains("<enableClock>true</enableClock>")
                && itzClkManifest.contains("<enableSecond>true</enableSecond>"),
                "ITZ 动态时钟文件或 manifest 异常");
        check(itzFullOuter.containsKey("icons/dynamic_icon/com.vivo.weather/dynamic_weather_sun.png")
                && itzFullOuter.containsKey("icons/dynamic_icon/com.vivo.weather/dynamic_weather_rain.png")
                && itzWeatherManifest.contains("<enableWeather>true</enableWeather>"),
                "ITZ 动态天气文件或 manifest 异常");

        ByteArrayOutputStream colorFullOut = new ByteArrayOutputStream();
        ThemeArchive.Result colorFullRes = ThemeArchive.write(colorFullOut, ThemeArchive.Format.COLOR, "Full", "Full",
                "Brhiza", "1.0", "16000", sampleIcons, fullDynRenderer, null, null, true);
        check(colorFullRes.dynamicWritten == 2, "COLOR 动态日历与时钟应写入 2 组");
        Map<String, byte[]> colorFullInner = entries(entries(colorFullOut.toByteArray(), "COLOR-FULL").get("icons"), "COLOR-FULL:icons");
        check(colorFullInner.containsKey("fancy_icons/ic_launcher_calendar/manifest.xml")
                && colorFullInner.containsKey("fancy_icons/ic_launcher_clock/manifest.xml"),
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
                        .contains("<dateimage>true</dateimage>"),
                "ITZ 定制字体日历应输出 31 张并置 dateimage=true");

        System.out.println("主题映射、合规 ZIP 头、完整主题壳、Activity 救回、大小写去重、动态图标与上限校验通过");
    }
}
