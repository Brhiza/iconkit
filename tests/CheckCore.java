package com.alice.toast;

import iconkit.PackMapping;
import iconkit.ThemeArchive;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Pure-JVM core regression suite invoked by ./tusi check (no Android SDK required). */
public class CheckCore {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void testRegionSeries() {
        String id1 = RegionSeries.syntheticId("app_bank_a1_b2", "京");
        check(id1.contains("__u"), "RegionSeries should emit __u delimiter: " + id1);
        RegionSeries.Spec s1 = RegionSeries.parseSynthetic(id1);
        check(s1 != null && "app_bank_a1_b2".equals(s1.baseDrawableId) && "京".equals(s1.badge),
                "RegionSeries round-trip failed for base with underscore/hex: " + id1);

        String id2 = RegionSeries.syntheticId("toast_self", "沪A");
        RegionSeries.Spec s2 = RegionSeries.parseSynthetic(id2);
        check(s2 != null && "toast_self".equals(s2.baseDrawableId) && "沪A".equals(s2.badge),
                "RegionSeries multi-char badge round-trip failed: " + id2);

        String legacyHex = String.format("%x", (int) '粤');
        RegionSeries.Spec legacy = RegionSeries.parseSynthetic("region_toast_self_" + legacyHex);
        check(legacy != null && "toast_self".equals(legacy.baseDrawableId) && "粤".equals(legacy.badge),
                "RegionSeries legacy single-underscore fallback failed");
    }

    private static void testPackMapping() throws Exception {
        String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?><resources>"
                + "<item component=\"ComponentInfo{com.demo.multi/com.demo.multi.A}\" drawable=\"icon_a\"/>"
                + "<item component=\"ComponentInfo{com.demo.multi/com.demo.multi.B}\" drawable=\"icon_b\"/>"
                + "</resources>";
        Map<String, String> choices = new LinkedHashMap<>();
        choices.put("com.demo.multi/com.demo.multi.A", "icon_custom");
        Set<String> installed = new LinkedHashSet<>();
        installed.add("com.demo.multi/com.demo.multi.A");
        installed.add("com.demo.multi/com.demo.multi.B");
        PackMapping mapping = new PackMapping(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Collections.emptyMap(),
                choices,
                installed);
        Set<String> conflicts = new LinkedHashSet<>();
        Map<String, String> entries = mapping.themeEntries(installed, true, conflicts);
        check("icon_custom".equals(entries.get("com.demo.multi.A")), "Manual override A missing");
        check("icon_b".equals(entries.get("com.demo.multi.B")), "Sibling activity rescue B lost after manual override A");
        // Verify malformed OEM string does not crash PackMapping construction.
        Set<String> badInstalled = new LinkedHashSet<>();
        badInstalled.add("bad-entry-without-slash");
        badInstalled.add("/");
        badInstalled.add("ComponentInfo{broken");
        badInstalled.add("com.demo.multi/.B");
        PackMapping badMapping = new PackMapping(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Collections.emptyMap(),
                Collections.emptyMap(),
                badInstalled);
        check("icon_b".equals(badMapping.drawableFor("com.demo.multi/com.demo.multi.B")),
                "Short class / malformed installed entries broke lookup");

        // Verify single-parse RawAppFilter produces identical results to dual-stream parsing.
        String prefXml = "<?xml version=\"1.0\" encoding=\"utf-8\"?><resources>"
                + "<scale factor=\"1.0\"/>"
                + "<item component=\"ComponentInfo{com.demo.one/com.demo.one.Main}\" drawable=\"icon_one\"/>"
                + "<package name=\"com.demo.pkg\" drawable=\"icon_pkg\"/>"
                + "<calendar component=\"ComponentInfo{com.demo.cal/com.demo.cal.Main}\" prefix=\"calendar_d\"/>"
                + "</resources>";
        Map<String, String> preferred = Collections.singletonMap("com.demo.one/icon_one", "s_demo_one");
        Set<String> sampleInstalled = new LinkedHashSet<>();
        sampleInstalled.add("com.demo.one/com.demo.one.Main");
        sampleInstalled.add("com.demo.pkg/com.demo.pkg.Launch");
        sampleInstalled.add("com.demo.cal/com.demo.cal.Main");
        PackMapping.RawAppFilter raw = PackMapping.parse(
                new ByteArrayInputStream(prefXml.getBytes(StandardCharsets.UTF_8)));
        PackMapping cachedBase = new PackMapping(raw, Collections.emptyMap(), Collections.emptyMap(),
                sampleInstalled, new PackMapping.Labels());
        PackMapping cachedPref = new PackMapping(raw, preferred, Collections.emptyMap(),
                sampleInstalled, new PackMapping.Labels());
        PackMapping streamBase = new PackMapping(
                new ByteArrayInputStream(prefXml.getBytes(StandardCharsets.UTF_8)),
                Collections.emptyMap(), Collections.emptyMap(), sampleInstalled);
        PackMapping streamPref = new PackMapping(
                new ByteArrayInputStream(prefXml.getBytes(StandardCharsets.UTF_8)),
                preferred, Collections.emptyMap(), sampleInstalled);
        check(cachedBase.drawableFor("com.demo.one/com.demo.one.Main")
                .equals(streamBase.drawableFor("com.demo.one/com.demo.one.Main")),
                "RawAppFilter base item mismatch");
        check("s_demo_one".equals(cachedPref.drawableFor("com.demo.one/com.demo.one.Main"))
                && cachedPref.drawableFor("com.demo.one/com.demo.one.Main")
                .equals(streamPref.drawableFor("com.demo.one/com.demo.one.Main")),
                "RawAppFilter preferred item mismatch");
        check(cachedBase.autoMatched().equals(streamBase.autoMatched())
                && cachedBase.usedDrawables().equals(streamBase.usedDrawables())
                && cachedPref.usedDrawables().equals(streamPref.usedDrawables()),
                "RawAppFilter autoMatched/usedDrawables mismatch");

        // Verify Labels.addAlternateRow matches readAlternates and rejects invalid rows.
        PackMapping.Labels rowLabels = new PackMapping.Labels();
        rowLabels.readRow(new String[]{"icon_one", "应用甲", "类别", "com.demo.one", ""});
        rowLabels.addAlternateRow(new String[]{"icon_one", "甲别名|AppOne"});
        rowLabels.apps.put("com.demo.one", "甲别名");
        rowLabels.entries.put("com.demo.one/com.demo.one.Alias", "甲别名");
        PackMapping.Labels streamLabels = new PackMapping.Labels();
        streamLabels.readRow(new String[]{"icon_one", "应用甲", "类别", "com.demo.one", ""});
        streamLabels.readAlternates(new ByteArrayInputStream("icon_one\t甲别名|AppOne\n".getBytes(StandardCharsets.UTF_8)));
        streamLabels.apps.put("com.demo.one", "甲别名");
        streamLabels.entries.put("com.demo.one/com.demo.one.Alias", "甲别名");
        Set<String> altInstalled = Collections.singleton("com.demo.one/com.demo.one.Alias");
        PackMapping altFromRow = new PackMapping(raw, Collections.emptyMap(), Collections.emptyMap(), altInstalled, rowLabels);
        PackMapping altFromStream = new PackMapping(raw, Collections.emptyMap(), Collections.emptyMap(), altInstalled, streamLabels);
        check("icon_one".equals(altFromRow.drawableFor("com.demo.one/com.demo.one.Alias"))
                && altFromRow.autoMatched().equals(altFromStream.autoMatched()),
                "Labels.addAlternateRow behavior mismatch");
        boolean rejectedInvalid = false;
        try {
            rowLabels.addAlternateRow(new String[]{"missing_id", "别名"});
        } catch (IOException expected) {
            rejectedInvalid = true;
        }
        check(rejectedInvalid, "Labels.addAlternateRow should reject unknown catalog id");
    }

    private static void testThemeArchiveByteCap() throws Exception {
        Map<String, String> icons = new LinkedHashMap<>();
        icons.put("com.demo.one", "toast_self");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean threw = false;
        try {
            // HWT always writes wallpapers + previews + description.xml; force overflow via huge icon payload?
            // Use COLOR with a tiny icon whose preview fails? Better: test ITZ/MTZ capacity guard via oversized payload.
            byte[] huge = new byte[96 * 1024 * 1024 + 1024]; // 96 MiB > HNT limit
            ThemeArchive.write(out, ThemeArchive.Format.HNT, "Test", "Test", "Brhiza", "1.0.0",
                    ThemeArchive.DEFAULT_COLOR_EDITOR_VERSION, icons, new ThemeArchive.Renderer() {
                        @Override public void icon(String key, OutputStream os) throws IOException {
                            os.write(new byte[]{1});
                        }
                        @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                            os.write(huge);
                        }
                    }, null);
        } catch (IOException expected) {
            threw = true;
        }
        check(threw, "ThemeArchive should throw IOException when core entry exceeds HNT byte cap");
        check(ThemeArchive.Format.ITZ.maxIcons() == 2000, "ITZ maxIcons mismatch");
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.MTZ, "com.miui.weather2"), "HyperOS prefix mismatch");
        check(ThemeArchive.isVendorSystemKey(ThemeArchive.Format.HWT, "com.example.android.notepad"), "Huawei exact match mismatch");
    }

    private static byte[] buildTinyTemplate(byte[] arscBytes) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(raw);
        dos.writeInt(2); // Odd-length entry first forces resources.arsc onto an unaligned offset.
        byte[] oddName = "ab".getBytes(StandardCharsets.UTF_8);
        byte[] oddBody = new byte[]{7};
        dos.writeShort(oddName.length);
        dos.write(oddName);
        dos.writeInt(oddBody.length);
        dos.write(oddBody);
        byte[] name = "resources.arsc".getBytes(StandardCharsets.UTF_8);
        dos.writeShort(name.length);
        dos.write(name);
        dos.writeInt(arscBytes.length);
        dos.write(arscBytes);
        dos.writeInt(0); // 0 placeholders
        byte[] ph = new byte[]{1, 2, 3, 4};
        dos.writeInt(ph.length);
        dos.write(ph);
        dos.flush();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(new byte[]{'T', 'P', 'L', '1'});
        Deflater def = new Deflater(Deflater.BEST_SPEED, true);
        try (DeflaterOutputStream zos = new DeflaterOutputStream(out, def)) {
            zos.write(raw.toByteArray());
        } finally {
            def.end();
        }
        return out.toByteArray();
    }

    private static void testResourcesArscAlignment() throws Exception {
        File tmpDir = Files.createTempDirectory("check-core-arsc").toFile();
        try {
            File srcApk = new File(tmpDir, "src.apk");
            File outApk = new File(tmpDir, "out.unsigned");
            byte[] arsc = "ARSC-TEST-PAYLOAD".getBytes(StandardCharsets.UTF_8);
            byte[] tpl = buildTinyTemplate(arsc);
            byte[] dummyPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(srcApk))) {
                for (String[] pair : new String[][]{
                        {"assets/catalog.tsv", "toast_self\t吐司\t系统\tcom.alice.toast\t\n"},
                        {"assets/aliases.tsv", ""},
                        {"assets/launcher-labels.tsv", ""},
                        {"assets/appfilter.xml", "<resources><item component=\"ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}\" drawable=\"toast_self\"/></resources>"},
                        {"assets/drawable.xml", "<resources><item drawable=\"toast_self\"/></resources>"},
                        {"res/xml/drawable.xml", "<resources><item drawable=\"toast_self\"/></resources>"},
                        {"assets/NOTICE.txt", "test\n"},
                }) {
                    zos.putNextEntry(new ZipEntry(pair[0]));
                    zos.write(pair[1].getBytes(StandardCharsets.UTF_8));
                    zos.closeEntry();
                }
                zos.putNextEntry(new ZipEntry("assets/custom_base.dat"));
                zos.write(tpl);
                zos.closeEntry();
                zos.putNextEntry(new ZipEntry("res/drawable-nodpi-v4/toast_self.png"));
                zos.write(dummyPng);
                zos.closeEntry();
                zos.putNextEntry(new ZipEntry("res/mipmap-xxhdpi-v4/ic_launcher.png"));
                zos.write(dummyPng);
                zos.closeEntry();
            }
            new PackWriter().build(srcApk.getPath(), outApk, false, Collections.emptyMap(),
                    Collections.emptySet(), s -> {});
            // Scan raw ZIP local file headers for resources.arsc and verify 4-byte payload alignment + valid TLV extra.
            byte[] all = Files.readAllBytes(outApk.toPath());
            byte[] targetName = "resources.arsc".getBytes(StandardCharsets.UTF_8);
            boolean found = false;
            for (int off = 0; off + 30 + targetName.length <= all.length; off++) {
                if (all[off] != 0x50 || all[off + 1] != 0x4B || all[off + 2] != 0x03 || all[off + 3] != 0x04) {
                    continue;
                }
                int nameLen = (all[off + 26] & 0xFF) | ((all[off + 27] & 0xFF) << 8);
                int extraLen = (all[off + 28] & 0xFF) | ((all[off + 29] & 0xFF) << 8);
                if (nameLen != targetName.length) continue;
                boolean match = true;
                for (int i = 0; i < targetName.length; i++) {
                    if (all[off + 30 + i] != targetName[i]) { match = false; break; }
                }
                if (!match) continue;
                found = true;
                int dataStart = off + 30 + nameLen + extraLen;
                check(dataStart % 4 == 0, "resources.arsc payload is not 4-byte aligned: " + dataStart);
                int eOff = off + 30 + nameLen;
                int eEnd = eOff + extraLen;
                while (eOff < eEnd) {
                    check(eOff + 4 <= eEnd, "Truncated extra TLV header in resources.arsc");
                    int tag = (all[eOff] & 0xFF) | ((all[eOff + 1] & 0xFF) << 8);
                    int len = (all[eOff + 2] & 0xFF) | ((all[eOff + 3] & 0xFF) << 8);
                    check(tag == 0xD935, "Unexpected zipalign extra tag: 0x" + Integer.toHexString(tag));
                    check(eOff + 4 + len <= eEnd, "Invalid extra TLV length: " + len);
                    eOff += 4 + len;
                }
                break;
            }
            check(found, "resources.arsc not found in built unsigned APK");
        } finally {
            File[] files = tmpDir.listFiles();
            if (files != null) for (File f : files) f.delete();
            tmpDir.delete();
        }
    }

    public static void main(String[] args) throws Exception {
        testRegionSeries();
        testPackMapping();
        testThemeArchiveByteCap();
        testResourcesArscAlignment();
        System.out.println("CheckCore 核心回归校验通过");
    }
}
