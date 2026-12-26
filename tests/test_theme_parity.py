"""Verify single-source parity across theme-vendors.json, Java ThemeVendorRules, export_themes, and audit_themes."""
from io import BytesIO
import json
from pathlib import Path
import re
import struct
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from zipfile import ZipFile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "framework"))
sys.path.insert(0, str(ROOT / "tools"))

import audit_themes
from common import read_tsv_data
import export_themes
import theme_vendors


def _parse_java_string_array(text: str, name: str) -> list[str]:
    m = re.search(rf'static final String\[\] {name} = (?:new String\[0\]|new String\[\]\{{(.*?)\}});', text, re.S)
    assert m, f"Missing Java array {name}"
    body = m.group(1) or ""
    return re.findall(r'"([^"]*)"', body)


def _parse_java_pairs(text: str, name: str) -> list[list[str]]:
    m = re.search(rf'static final String\[\]\[\] {name} = new String\[\]\[]\{{(.*?)\}};', text, re.S)
    assert m, f"Missing Java pairs {name}"
    return [[a, b] for a, b in re.findall(r'\{"([^"]*)",\s*"([^"]*)"\}', m.group(1))]


def _parse_java_fallbacks(text: str, name: str) -> list[dict]:
    m = re.search(rf'static final SystemFallback\[\] {name} = new SystemFallback\[\]\{{(.*?)\}};', text, re.S)
    assert m, f"Missing Java fallbacks {name}"
    return [
        {"target": t, "drawable": d, "always": a == "true"}
        for t, d, a in re.findall(r'new SystemFallback\("([^"]*)",\s*"([^"]*)",\s*(true|false)\)', m.group(1))
    ]


class ThemeParityTest(unittest.TestCase):
    def test_json_java_python_rules_parity(self):
        data = json.loads((ROOT / "design/theme-vendors.json").read_text(encoding="utf-8"))
        java_text = (ROOT / "framework/src/iconkit/ThemeVendorRules.java").read_text(encoding="utf-8")

        self.assertEqual(theme_vendors.ENGINE_VERSION, data["engineVersion"])
        self.assertEqual(theme_vendors.DEFAULT_COLOR_EDITOR_VERSION, data["defaultColorEditorVersion"])
        self.assertIn(f'ENGINE_VERSION = "{data["engineVersion"]}"', java_text)
        self.assertIn(f'DEFAULT_COLOR_EDITOR_VERSION = "{data["defaultColorEditorVersion"]}"', java_text)

        for vkey, vdata in data["vendors"].items():
            const = vkey.upper()
            self.assertEqual(_parse_java_string_array(java_text, f"{const}_PREFIXES"), vdata["systemPrefixes"])
            self.assertEqual(_parse_java_string_array(java_text, f"{const}_EXACT"), vdata["systemExact"])
            self.assertEqual(_parse_java_pairs(java_text, f"{const}_ALIASES"), vdata["aliases"])
            self.assertEqual(_parse_java_fallbacks(java_text, f"{const}_FALLBACKS"), vdata["fallbacks"])

        self.assertEqual(export_themes.ENGINE_VERSION, data["engineVersion"])
        self.assertEqual(export_themes.DEFAULT_COLOR_EDITOR_VERSION, data["defaultColorEditorVersion"])
        self.assertEqual(audit_themes.HWT_HNT_REQUIRED, tuple(data["requiredFiles"]["hwt_hnt"]))
        self.assertEqual(audit_themes.MTZ_REQUIRED, tuple(data["requiredFiles"]["mtz"]))
        self.assertEqual(audit_themes.ITZ_REQUIRED, tuple(data["requiredFiles"]["itz"]))
        self.assertEqual(audit_themes.COLOR_REQUIRED, tuple(data["requiredFiles"]["color"]))
        self.assertEqual(audit_themes.MAGISK_REQUIRED, tuple(data["requiredFiles"]["magisk"]))
        self.assertEqual(audit_themes.FORMAT_MAX_BYTES, theme_vendors.format_max_bytes())

    def test_fallback_drawables_exist_in_catalog(self):
        catalog_ids = {r[0] for r in read_tsv_data(ROOT / "assets/catalog.tsv") if r}
        alias_ids = {r[0] for r in read_tsv_data(ROOT / "assets/aliases.tsv") if r}
        known = catalog_ids | alias_ids
        for vkey, vdata in theme_vendors.VENDORS.items():
            for fb in vdata["fallbacks"]:
                self.assertIn(fb["drawable"], known, f"{vkey}:{fb['target']} -> {fb['drawable']}")

    def test_python_java_export_parity_and_audit(self):
        # Build a small synthetic APK with representative vendor alias sources and fallback drawables.
        fallback_ids = sorted({
            fb["drawable"]
            for vdata in theme_vendors.VENDORS.values()
            for fb in vdata["fallbacks"]
        })
        sample_png_buf = BytesIO()
        Image.new("RGBA", (64, 64), (220, 120, 60, 255)).save(sample_png_buf, "PNG")
        sample_png = sample_png_buf.getvalue()

        appfilter_xml = (
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.miui.weather2/com.miui.weather2.ActivityWeatherMain}" drawable="icon8ac90cfc"/>\n'
            '  <item component="ComponentInfo{com.huawei.music/com.huawei.music.Main}" drawable="iconeb4af34d"/>\n'
            '  <item component="ComponentInfo{com.android.bbkcalculator/com.android.bbkcalculator.Calculator}" drawable="icon3c302a2d"/>\n'
            '  <item component="ComponentInfo{com.heytap.market/com.heytap.market.Main}" drawable="toast_app_market"/>\n'
            '  <item component="ComponentInfo{com.demo.app/com.demo.app.Main}" drawable="toast_self"/>\n'
            '</resources>\n'
        )
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            apk_path = tmp_path / "sample.apk"
            with ZipFile(apk_path, "w") as z:
                z.writestr("assets/appfilter.xml", appfilter_xml.encode("utf-8"))
                z.writestr("assets/aliases.tsv", b"")
                for key in set(fallback_ids) | {"toast_self"}:
                    z.writestr(f"res/drawable-nodpi-v4/{key}.png", sample_png)

            classes_dir = tmp_path / "classes"
            classes_dir.mkdir()
            driver = tmp_path / "JavaExportParity.java"
            driver.write_text(
                '''import iconkit.ThemeArchive;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
public class JavaExportParity {
    public static void main(String[] args) throws Exception {
        File apkFile = new File(args[0]);
        File outDir = new File(args[1]);
        String fmtName = args[2];
        ThemeArchive.Format fmt = ThemeArchive.Format.valueOf(fmtName);
        Map<String, String> base = new LinkedHashMap<>();
        base.put("com.miui.weather2", "icon8ac90cfc");
        base.put("com.huawei.music", "iconeb4af34d");
        base.put("com.android.bbkcalculator", "icon3c302a2d");
        base.put("com.heytap.market", "toast_app_market");
        base.put("com.demo.app", "toast_self");
        try (ZipFile z = new ZipFile(apkFile)) {
            Set<String> avail = new HashSet<>();
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.startsWith("res/drawable-nodpi-v4/") && n.endsWith(".png")) {
                    avail.add(n.substring("res/drawable-nodpi-v4/".length(), n.length() - 4));
                }
            }
            LinkedHashMap<String, String> supp = ThemeArchive.supplementSystemSlots(
                fmt, base, id -> avail.contains(id) ? id : null, null);
            LinkedHashMap<String, String> exp = ThemeArchive.expandAliases(fmt, supp);
            File out = new File(outDir, "java_" + fmtName.toLowerCase(Locale.ROOT) + "." + fmt.suffix);
            ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
                @Override public void icon(String key, OutputStream os) throws IOException {
                    BufferedImage src;
                    try (InputStream is = z.getInputStream(z.getEntry("res/drawable-nodpi-v4/" + key + ".png"))) { src = ImageIO.read(is); }
                    int sz = fmt.canvas();
                    int ins = fmt.inset();
                    BufferedImage dst = new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = dst.createGraphics();
                    g.drawImage(src, ins, ins, sz - 2 * ins, sz - 2 * ins, null);
                    g.dispose();
                    ImageIO.write(dst, "png", os);
                }
                @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        w, h, png ? java.awt.image.BufferedImage.TYPE_INT_ARGB : java.awt.image.BufferedImage.TYPE_INT_RGB);
                    javax.imageio.ImageIO.write(img, png ? "png" : "jpg", os);
                }
            };
            try (OutputStream os = new FileOutputStream(out)) {
                ThemeArchive.write(os, fmt, "ToastTest", "ToastTest", "Brhiza", "1.0.0", "16000", exp, renderer, outDir);
            }
        }
    }
}
''',
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "--release", "11", "-encoding", "UTF-8", "-d", classes_dir,
                 *(ROOT / "framework/src/iconkit").glob("*.java"), driver],
                check=True,
            )
            import base64
            tiny_b64 = base64.b64encode(sample_png).decode("ascii")

            cases = [
                ("itz", "ITZ", "py_test.itz"),
                ("mtz", "MTZ", "py_test.mtz"),
                ("hwt", "HWT", "py_test.hwt"),
                ("hnt", "HNT", "py_test.hnt"),
                ("theme", "COLOR", "py_test.theme"),
                ("magisk", "MAGISK", "py_test_magisk.zip"),
            ]
            for py_fmt, java_fmt, py_name in cases:
                py_out = tmp_path / py_name
                subprocess.run(
                    [sys.executable, str(ROOT / "framework/export_themes.py"),
                     str(apk_path), str(py_out),
                     "--title", "ToastTest", "--version", "1.0.0", "--author", "Brhiza"],
                    check=True,
                    capture_output=True,
                )
                subprocess.run(
                    ["java", "-ea", "-cp", str(classes_dir), "JavaExportParity",
                     str(apk_path), str(tmp_path), java_fmt, tiny_b64],
                    check=True,
                )
                java_ext = "zip" if java_fmt == "MAGISK" else py_fmt
                java_out = tmp_path / f"java_{java_fmt.lower()}.{java_ext}"

                py_report = audit_themes.audit_theme(py_out, fmt=py_fmt)
                java_report = audit_themes.audit_theme(java_out, fmt=py_fmt)
                self.assertTrue(py_report["ok"], f"Python {py_fmt} errors: {py_report['errors']}")
                self.assertEqual(py_report["warnings"], [], f"Python {py_fmt} warnings: {py_report['warnings']}")
                self.assertTrue(java_report["ok"], f"Java {java_fmt} errors: {java_report['errors']}")
                self.assertEqual(java_report["warnings"], [], f"Java {java_fmt} warnings: {java_report['warnings']}")

                # Verify raw LFH header of nested `icons` entry in Python ZIPs has no data descriptor.
                if py_fmt != "itz":
                    with ZipFile(py_out) as z:
                        info = z.getinfo("icons")
                        z.fp.seek(info.header_offset)
                        lfh = z.fp.read(30)
                        lfh_flags, = struct.unpack("<H", lfh[6:8])
                        self.assertEqual(lfh_flags & 0x08, 0, f"{py_fmt} icons LFH has bit 3 set")

                # Compare exported icon key sets between Python and Java.
                def _icon_keys(archive_path: Path, fmt: str) -> set[str]:
                    cfg = export_themes.FORMATS[fmt]
                    prefix = cfg["prefix"]
                    with ZipFile(archive_path) as outer:
                        if cfg["nested"]:
                            with ZipFile(BytesIO(outer.read("icons"))) as inner:
                                if fmt == "theme":
                                    idx = ET.fromstring(inner.read("allApps.xml"))
                                    return {el.attrib["package"] for el in idx}
                                return {n[len(prefix):-4] for n in inner.namelist() if n.startswith(prefix) and n.endswith(".png")}
                        return {n[len(prefix):-4] for n in outer.namelist() if n.startswith(prefix) and n.endswith(".png")}

                self.assertEqual(
                    _icon_keys(py_out, py_fmt),
                    _icon_keys(java_out, py_fmt),
                    f"Icon entry mismatch for {py_fmt}",
                )
                if py_fmt == "theme":
                    self.assertEqual(py_report["metrics"]["unique_pngs"], java_report["metrics"]["unique_pngs"])
                    self.assertLess(py_report["metrics"]["unique_pngs"], py_report["metrics"]["icons"])
                if py_fmt == "magisk":
                    with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                        for script in ("META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh"):
                            self.assertEqual(pz.read(script), jz.read(script), f"Magisk script mismatch: {script}")
                if py_fmt in ("hwt", "hnt"):
                    with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                        self.assertEqual(pz.read("unlock/theme.xml"), jz.read("unlock/theme.xml"), f"{py_fmt} unlock/theme.xml mismatch")

    def test_python_java_dynamic_export_parity_and_audit(self):
        sample_png_buf = BytesIO()
        Image.new("RGBA", (64, 64), (80, 160, 220, 255)).save(sample_png_buf, "PNG")
        sample_png = sample_png_buf.getvalue()
        fallback_ids = sorted({
            fb["drawable"]
            for vdata in theme_vendors.VENDORS.values()
            for fb in vdata["fallbacks"]
        })
        dyn_assets = [
            "calendar_bg.png", "calendar_bg_dark.png",
            "clock_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png", "clock_second.png",
            "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
            "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
            *(f"calendar_digit_{d}.png" for d in range(10)),
        ]
        meta_bytes = b'{"calendarDateColor":"#112233","calendarWeekdayColor":"#D93829","weatherTextColor":"#FAFAFA"}'
        appfilter_xml = (
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.miui.weather2/com.miui.weather2.ActivityWeatherMain}" drawable="icon8ac90cfc"/>\n'
            '  <item component="ComponentInfo{com.huawei.music/com.huawei.music.Main}" drawable="iconeb4af34d"/>\n'
            '  <item component="ComponentInfo{com.android.bbkcalculator/com.android.bbkcalculator.Calculator}" drawable="icon3c302a2d"/>\n'
            '  <item component="ComponentInfo{com.heytap.market/com.heytap.market.Main}" drawable="toast_app_market"/>\n'
            '  <item component="ComponentInfo{com.demo.app/com.demo.app.Main}" drawable="toast_self"/>\n'
            '</resources>\n'
        )
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            apk_path = tmp_path / "dyn_sample.apk"
            with ZipFile(apk_path, "w") as z:
                z.writestr("assets/appfilter.xml", appfilter_xml.encode("utf-8"))
                z.writestr("assets/aliases.tsv", b"")
                for key in set(fallback_ids) | {"toast_self"}:
                    z.writestr(f"res/drawable-nodpi-v4/{key}.png", sample_png)
                for name in dyn_assets:
                    z.writestr(f"assets/dynamic/{name}", sample_png)
                z.writestr("assets/dynamic/meta.json", meta_bytes)

            classes_dir = tmp_path / "classes"
            classes_dir.mkdir()
            driver = tmp_path / "JavaDynParity.java"
            driver.write_text(
                '''import iconkit.ThemeArchive;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
public class JavaDynParity {
    public static void main(String[] args) throws Exception {
        File apkFile = new File(args[0]);
        File outDir = new File(args[1]);
        ThemeArchive.Format fmt = ThemeArchive.Format.valueOf(args[2]);
        Map<String, String> base = new LinkedHashMap<>();
        base.put("com.miui.weather2", "icon8ac90cfc");
        base.put("com.huawei.music", "iconeb4af34d");
        base.put("com.android.bbkcalculator", "icon3c302a2d");
        base.put("com.heytap.market", "toast_app_market");
        base.put("com.demo.app", "toast_self");
        try (ZipFile z = new ZipFile(apkFile)) {
            Set<String> avail = new HashSet<>();
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.startsWith("res/drawable-nodpi-v4/") && n.endsWith(".png")) {
                    avail.add(n.substring("res/drawable-nodpi-v4/".length(), n.length() - 4));
                }
            }
            LinkedHashMap<String, String> supp = ThemeArchive.supplementSystemSlots(
                fmt, base, id -> avail.contains(id) ? id : null, null);
            LinkedHashMap<String, String> exp = ThemeArchive.expandAliases(fmt, supp);
            File out = new File(outDir, "java_" + args[2].toLowerCase(Locale.ROOT) + "." + fmt.suffix);
            ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
                @Override public void icon(String key, OutputStream os) throws IOException {
                    BufferedImage src;
                    try (InputStream is = z.getInputStream(z.getEntry("res/drawable-nodpi-v4/" + key + ".png"))) { src = ImageIO.read(is); }
                    int sz = fmt.canvas();
                    int ins = fmt.inset();
                    BufferedImage dst = new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = dst.createGraphics();
                    g.drawImage(src, ins, ins, sz - 2 * ins, sz - 2 * ins, null);
                    g.dispose();
                    ImageIO.write(dst, "png", os);
                }
                @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                    BufferedImage img = new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
                    ImageIO.write(img, png ? "png" : "jpg", os);
                }
                @Override public boolean hasDynamicAsset(String relPath) {
                    if (relPath.startsWith("dynamic/")) return z.getEntry("assets/" + relPath) != null;
                    return z.getEntry("res/drawable-nodpi-v4/" + relPath + ".png") != null;
                }
                @Override public byte[] readDynamicMeta() throws IOException {
                    ZipEntry e = z.getEntry("assets/dynamic/meta.json");
                    if (e == null) return null;
                    try (InputStream is = z.getInputStream(e)) { return is.readAllBytes(); }
                }
                @Override public boolean renderVivoWeatherSprite(String relPath, int targetSize, int targetInset, OutputStream os) throws IOException {
                    dynamicAsset(relPath, targetSize, targetInset, 0, os);
                    return true;
                }
                @Override public void dynamicAsset(String relPath, int size, int inset, OutputStream os) throws IOException {
                    dynamicAsset(relPath, size, inset, 0, os);
                }
                @Override public void dynamicAsset(String relPath, int size, int inset, int rotateDegrees, OutputStream os) throws IOException {
                    String path = relPath.startsWith("dynamic/") ? "assets/" + relPath : "res/drawable-nodpi-v4/" + relPath + ".png";
                    BufferedImage src;
                    try (InputStream is = z.getInputStream(z.getEntry(path))) { src = ImageIO.read(is); }
                    BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = dst.createGraphics();
                    if (rotateDegrees != 0) {
                        g.rotate(Math.toRadians(rotateDegrees), size / 2.0, size / 2.0);
                    }
                    g.drawImage(src, inset, inset, size - 2 * inset, size - 2 * inset, null);
                    g.dispose();
                    ImageIO.write(dst, "png", os);
                }
            };
            try (OutputStream os = new FileOutputStream(out)) {
                ThemeArchive.write(os, fmt, "ToastDyn", "ToastDyn", "Brhiza", "1.0.0", "16000", exp, renderer, outDir, null, true);
            }
        }
    }
}
''',
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "--release", "11", "-encoding", "UTF-8", "-d", classes_dir,
                 *(ROOT / "framework/src/iconkit").glob("*.java"), driver],
                check=True,
            )

            cases = [
                ("itz", "ITZ", "py_dyn.itz"),
                ("mtz", "MTZ", "py_dyn.mtz"),
                ("hwt", "HWT", "py_dyn.hwt"),
                ("hnt", "HNT", "py_dyn.hnt"),
                ("theme", "COLOR", "py_dyn.theme"),
                ("magisk", "MAGISK", "py_dyn_magisk.zip"),
            ]
            for py_fmt, java_fmt, py_name in cases:
                py_out = tmp_path / py_name
                subprocess.run(
                    [sys.executable, str(ROOT / "framework/export_themes.py"),
                     str(apk_path), str(py_out),
                     "--title", "ToastDyn", "--version", "1.0.0", "--author", "Brhiza", "--dynamic-icons"],
                    check=True, capture_output=True,
                )
                subprocess.run(
                    ["java", "-ea", "-cp", str(classes_dir), "JavaDynParity",
                     str(apk_path), str(tmp_path), java_fmt],
                    check=True,
                )
                java_ext = "zip" if java_fmt == "MAGISK" else py_fmt
                java_out = tmp_path / f"java_{java_fmt.lower()}.{java_ext}"

                py_report = audit_themes.audit_theme(py_out, fmt=py_fmt)
                java_report = audit_themes.audit_theme(java_out, fmt=py_fmt)
                self.assertTrue(py_report["ok"], f"Python {py_fmt} dyn errors: {py_report['errors']}")
                self.assertEqual(py_report["warnings"], [], f"Python {py_fmt} dyn warnings: {py_report['warnings']}")
                self.assertTrue(java_report["ok"], f"Java {java_fmt} dyn errors: {java_report['errors']}")
                self.assertEqual(java_report["warnings"], [], f"Java {java_fmt} dyn warnings: {java_report['warnings']}")
                self.assertEqual(py_report["metrics"]["dynamic_icons"], java_report["metrics"]["dynamic_icons"])

                def _dyn_paths(archive_path: Path, fmt: str) -> set[str]:
                    cfg = export_themes.FORMATS[fmt]
                    with ZipFile(archive_path) as outer:
                        if cfg["nested"]:
                            extra = {n for n in outer.namelist() if n.endswith(".android.launcher")}
                            with ZipFile(BytesIO(outer.read("icons"))) as inner:
                                dyn = {
                                    n for n in inner.namelist()
                                    if not n.endswith("/") and (n.startswith("fancy_icons/") or n.startswith("dynamic_icons/"))
                                }
                            return dyn | extra
                        return {
                            n for n in outer.namelist()
                            if not n.endswith("/") and n.startswith("icons/dynamic_icon/")
                        }

                self.assertEqual(
                    _dyn_paths(py_out, py_fmt),
                    _dyn_paths(java_out, py_fmt),
                    f"Dynamic asset path mismatch for {py_fmt}",
                )
                if py_fmt == "itz":
                    with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                        for rel in (
                            "icons/dynamic_icon/com.vivo.weather/manifest.xml",
                            "icons/dynamic_icon/com.vivo.weather/dynamic_weather_degree.png",
                            "icons/dynamic_icon/com.vivo.weather/dynamic_weather_minus.png",
                        ):
                            self.assertEqual(pz.read(rel), jz.read(rel), f"ITZ weather parity mismatch: {rel}")

    def test_python_java_styled_dynamic_parity(self):
        font_path = Path("/Users/alice/Documents/github/tusi-studio/studio/dynamic_fonts/silkscreen-bold-digits.ttf")
        if not font_path.is_file():
            self.skipTest("缺少私有工作室测试字体 silkscreen-bold-digits.ttf")
        font_bytes = font_path.read_bytes()
        sample_png_buf = BytesIO()
        Image.new("RGBA", (64, 64), (220, 232, 244, 255)).save(sample_png_buf, "PNG")
        sample_png = sample_png_buf.getvalue()
        fallback_ids = sorted({
            fb["drawable"]
            for vdata in theme_vendors.VENDORS.values()
            for fb in vdata["fallbacks"]
        })
        meta_bytes = (
            b'{"calendarUseBg":true,"calendarAntiAlias":false,"calendarDateColor":"#252328",'
            b'"weatherTextColor":"#252328","weatherPillFill":"#FFFFFEF9",'
            b'"weatherPillBorder":"#252328","weatherPillBorderWidth":2,"weatherPillRadius":0}'
        )
        appfilter_xml = (
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.miui.weather2/com.miui.weather2.ActivityWeatherMain}" drawable="toast_self"/>\n'
            '</resources>\n'
        )
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            apk_path = tmp_path / "styled_sample.apk"
            with ZipFile(apk_path, "w") as z:
                z.writestr("assets/appfilter.xml", appfilter_xml.encode("utf-8"))
                z.writestr("assets/aliases.tsv", b"")
                for key in set(fallback_ids) | {"toast_self"}:
                    z.writestr(f"res/drawable-nodpi-v4/{key}.png", sample_png)
                for name in (
                    "calendar_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png",
                    "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
                    "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
                ):
                    z.writestr(f"assets/dynamic/{name}", sample_png)
                z.writestr("assets/dynamic/digits.ttf", font_bytes)
                z.writestr("assets/dynamic/meta.json", meta_bytes)

            classes_dir = tmp_path / "classes"
            classes_dir.mkdir()
            driver = tmp_path / "JavaStyledParity.java"
            driver.write_text(
                '''import iconkit.ThemeArchive;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
public class JavaStyledParity {
    public static void main(String[] args) throws Exception {
        File apkFile = new File(args[0]);
        File outDir = new File(args[1]);
        ThemeArchive.Format fmt = ThemeArchive.Format.valueOf(args[2]);
        Map<String, String> base = new LinkedHashMap<>();
        base.put("com.miui.weather2", "toast_self");
        try (ZipFile z = new ZipFile(apkFile)) {
            LinkedHashMap<String, String> exp = ThemeArchive.expandAliases(fmt, base);
            File out = new File(outDir, "java_" + args[2].toLowerCase(Locale.ROOT) + "." + fmt.suffix);
            ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
                @Override public void icon(String key, OutputStream os) throws IOException {
                    int sz = fmt.canvas();
                    ImageIO.write(new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB), "png", os);
                }
                @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
                @Override public boolean hasDynamicAsset(String relPath) {
                    return z.getEntry("assets/" + relPath) != null;
                }
                @Override public byte[] readDynamicMeta() throws IOException {
                    try (InputStream is = z.getInputStream(z.getEntry("assets/dynamic/meta.json"))) { return is.readAllBytes(); }
                }
                @Override public byte[] readDynamicFont() throws IOException {
                    try (InputStream is = z.getInputStream(z.getEntry("assets/dynamic/digits.ttf"))) { return is.readAllBytes(); }
                }
                @Override public boolean renderStyledCalendarDay(int day, int size, int inset, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB), "png", os);
                    return true;
                }
                @Override public boolean renderVivoWeatherSprite(String relPath, int targetSize, int targetInset, OutputStream os) throws IOException {
                    dynamicAsset(relPath, targetSize, targetInset, 0, os);
                    return true;
                }
                @Override public void dynamicAsset(String relPath, int size, int inset, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB), "png", os);
                }
            };
            try (OutputStream os = new FileOutputStream(out)) {
                ThemeArchive.write(os, fmt, "StyledDyn", "StyledDyn", "Brhiza", "1.0.0", "16000", exp, renderer, outDir, null, true);
            }
        }
    }
}
''',
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "--release", "11", "-encoding", "UTF-8", "-d", classes_dir,
                 *(ROOT / "framework/src/iconkit").glob("*.java"), driver],
                check=True,
            )
            for py_fmt, java_fmt in (("mtz", "MTZ"), ("hwt", "HWT"), ("hnt", "HNT"), ("itz", "ITZ")):
                py_out = tmp_path / f"py_styled.{py_fmt}"
                subprocess.run(
                    [sys.executable, str(ROOT / "framework/export_themes.py"),
                     str(apk_path), str(py_out),
                     "--title", "StyledDyn", "--version", "1.0.0", "--author", "Brhiza", "--dynamic-icons"],
                    check=True, capture_output=True,
                )
                subprocess.run(
                    ["java", "-ea", "-cp", str(classes_dir), "JavaStyledParity",
                     str(apk_path), str(tmp_path), java_fmt],
                    check=True,
                )
                java_out = tmp_path / f"java_{java_fmt.lower()}.{py_fmt}"
                py_rep = audit_themes.audit_theme(py_out, fmt=py_fmt)
                java_rep = audit_themes.audit_theme(java_out, fmt=py_fmt)
                self.assertTrue(py_rep["ok"], f"py {py_fmt}: {py_rep['errors']}")
                self.assertTrue(java_rep["ok"], f"java {java_fmt}: {java_rep['errors']}")
                if py_fmt == "mtz":
                    with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                        with ZipFile(BytesIO(pz.read("icons"))) as pi, ZipFile(BytesIO(jz.read("icons"))) as ji:
                            self.assertEqual(
                                pi.read("fancy_icons/com.miui.weather2/manifest.xml"),
                                ji.read("fancy_icons/com.miui.weather2/manifest.xml"),
                            )
                            self.assertEqual(
                                pi.read("fancy_icons/com.miui.weather2/digits.ttf"),
                                ji.read("fancy_icons/com.miui.weather2/digits.ttf"),
                            )
                elif py_fmt in ("hwt", "hnt"):
                    launcher = "com.hihonor.android.launcher" if py_fmt == "hnt" else "com.huawei.android.launcher"
                    with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                        self.assertNotIn(launcher, pz.namelist())
                        self.assertNotIn(launcher, jz.namelist())

    def test_python_java_full_theme_parity_and_audit(self):
        theme_meta = (
            '{"schemaVersion":1,"style":"toast","displayName":"吐司拟物主题",'
            '"palette":{"accent":"#C86432","qsActiveBg":"#C86432","folderBgLight":"#CCFAF3E8"},'
            '"lockscreen":{"clockColor":"#FFF8EE","dateColor":"#E8D9C5","unlockHint":"上滑解锁","styleVariant":"skeuo"},'
            '"launcher":{"folderCornerRadius":22,"indicatorActive":"#C86432"}}'
        ).encode("utf-8")
        wall_buf = BytesIO()
        Image.new("RGB", (320, 640), (242, 232, 218)).save(wall_buf, "WEBP", quality=80)
        wall_webp = wall_buf.getvalue()
        land_buf = BytesIO()
        Image.new("RGB", (640, 400), (238, 226, 210)).save(land_buf, "WEBP", quality=80)
        land_webp = land_buf.getvalue()
        ui_buf = BytesIO()
        Image.new("RGBA", (96, 96), (200, 100, 50, 220)).save(ui_buf, "PNG")
        ui_png = ui_buf.getvalue()
        fallback_ids = sorted({
            fb["drawable"]
            for vdata in theme_vendors.VENDORS.values()
            for fb in vdata["fallbacks"]
        })
        appfilter_xml = (
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.demo.app/com.demo.app.Main}" drawable="toast_self"/>\n'
            '</resources>\n'
        )
        theme_files = {
            "theme/theme.json": theme_meta,
            "theme/wallpaper_home_light.webp": wall_webp,
            "theme/wallpaper_home_dark.webp": wall_webp,
            "theme/wallpaper_lock.webp": wall_webp,
            "theme/wallpaper_land.webp": land_webp,
            **{f"theme/{n}": ui_png for n in (
                "folder_bg.png", "folder_bg_dark.png", "indicator_active.png", "indicator_inactive.png",
                "qs_tile_on.png", "qs_tile_off.png", "qs_tile_off_dark.png", "status_battery_frame.png",
                "lock_clock_frame.png", "lock_badge.png", "lock_charge_icon.png",
                "clock_dial_day.png", "clock_hand_hour.png", "clock_hand_minute.png", "clock_hand_second.png",
                "dial_btn.png", "dial_btn_dark.png", "dial_call.png",
                "mms_bubble_out.png", "mms_bubble_in.png",
                *(f"status_wifi_{i}.png" for i in range(5)),
                *(f"status_signal_{i}.png" for i in range(5)),
            )},
            **{f"theme/settings/{k}.png": ui_png for k in (
                "wifi", "bt", "display", "sound", "battery", "storage", "security", "about"
            )},
        }
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            apk_path = tmp_path / "full_parity.apk"
            with ZipFile(apk_path, "w") as z:
                z.writestr("assets/appfilter.xml", appfilter_xml.encode("utf-8"))
                z.writestr("assets/aliases.tsv", b"")
                for key in set(fallback_ids) | {"toast_self"}:
                    z.writestr(f"res/drawable-nodpi-v4/{key}.png", ui_png)
                for rel, raw in theme_files.items():
                    z.writestr(f"assets/{rel}", raw)

            classes_dir = tmp_path / "classes"
            classes_dir.mkdir()
            driver = tmp_path / "JavaFullParity.java"
            driver.write_text(
                '''import iconkit.ThemeArchive;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
public class JavaFullParity {
    public static void main(String[] args) throws Exception {
        File apkFile = new File(args[0]);
        File outDir = new File(args[1]);
        ThemeArchive.Format fmt = ThemeArchive.Format.valueOf(args[2]);
        Map<String, String> base = new LinkedHashMap<>();
        base.put("com.demo.app", "toast_self");
        try (ZipFile z = new ZipFile(apkFile)) {
            Set<String> avail = new HashSet<>();
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.startsWith("res/drawable-nodpi-v4/") && n.endsWith(".png")) {
                    avail.add(n.substring("res/drawable-nodpi-v4/".length(), n.length() - 4));
                }
            }
            LinkedHashMap<String, String> supp = ThemeArchive.supplementSystemSlots(
                fmt, base, id -> avail.contains(id) ? id : null, null);
            LinkedHashMap<String, String> exp = ThemeArchive.expandAliases(fmt, supp);
            File out = new File(outDir, "java_full_" + args[2].toLowerCase(Locale.ROOT) + "." + fmt.suffix);
            ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
                @Override public void icon(String key, OutputStream os) throws IOException {
                    int sz = fmt.canvas();
                    ImageIO.write(new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB), "png", os);
                }
                @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
                @Override public boolean hasFullThemeAsset(String relPath) {
                    return z.getEntry("assets/" + relPath) != null;
                }
                @Override public byte[] readFullThemeMeta() throws IOException {
                    try (InputStream is = z.getInputStream(z.getEntry("assets/theme/theme.json"))) { return is.readAllBytes(); }
                }
                @Override public byte[] readFullThemeAssetBytes(String relPath) throws IOException {
                    ZipEntry e = z.getEntry("assets/" + relPath);
                    if (e == null) return null;
                    try (InputStream is = z.getInputStream(e)) { return is.readAllBytes(); }
                }
                @Override public void themeImage(String relPath, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
                @Override public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
            };
            try (OutputStream os = new FileOutputStream(out)) {
                ThemeArchive.write(os, fmt, "FullParity", "FullParity", "Brhiza", "1.0.0", "16000", exp, renderer, outDir, null, false, true);
            }
        }
    }
}
''',
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "--release", "11", "-encoding", "UTF-8", "-d", classes_dir,
                 *(ROOT / "framework/src/iconkit").glob("*.java"), driver],
                check=True,
            )
            for py_fmt, java_fmt in (("itz", "ITZ"), ("hwt", "HWT"), ("hnt", "HNT"), ("mtz", "MTZ"), ("theme", "COLOR")):
                py_out = tmp_path / f"py_full.{py_fmt}"
                subprocess.run(
                    [sys.executable, str(ROOT / "framework/export_themes.py"),
                     str(apk_path), str(py_out),
                     "--title", "FullParity", "--version", "1.0.0", "--author", "Brhiza", "--full-theme"],
                    check=True, capture_output=True,
                )
                subprocess.run(
                    ["java", "-ea", "-cp", str(classes_dir), "JavaFullParity",
                     str(apk_path), str(tmp_path), java_fmt],
                    check=True,
                )
                java_out = tmp_path / f"java_full_{java_fmt.lower()}.{py_fmt}"
                py_rep = audit_themes.audit_theme(py_out, fmt=py_fmt)
                java_rep = audit_themes.audit_theme(java_out, fmt=py_fmt)
                self.assertTrue(py_rep["ok"], f"py full {py_fmt}: {py_rep['errors']}")
                self.assertEqual(py_rep["warnings"], [], f"py full {py_fmt} warnings: {py_rep['warnings']}")
                self.assertTrue(java_rep["ok"], f"java full {java_fmt}: {java_rep['errors']}")
                self.assertEqual(java_rep["warnings"], [], f"java full {java_fmt} warnings: {java_rep['warnings']}")
                self.assertEqual(py_rep["metrics"]["full_theme_modules"], java_rep["metrics"]["full_theme_modules"])

                with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                    self.assertEqual(set(pz.namelist()), set(jz.namelist()), f"Full theme outer entries mismatch for {py_fmt}")
                    for outer_xml in ("unlock/theme.xml", "unlock/lockscreen/manifest.xml"):
                        if outer_xml in pz.namelist():
                            self.assertEqual(pz.read(outer_xml), jz.read(outer_xml), f"XML mismatch {py_fmt}:{outer_xml}")
                    for mod in (
                        "assets", "miui.systemui.plugin", "com.miui.home", "com.miui.securitycenter",
                        "framework-miui-res", "framework-res-hwext", "framework-res-hnext",
                        "com.huawei.android.launcher", "com.hihonor.android.launcher",
                        "com.hihonor.filemanager", "com.hihonor.deskclock", "com.hihonor.calendar",
                        "com.hihonor.notepad", "com.android.systemui.notification",
                        "com.coloros.alarmclock", "clock_2x4",
                        "com.android.systemui", "com.vivo.systemuiplugin", "com.android.settings", "com.android.contacts",
                        "com.huawei.contacts", "com.hihonor.contacts", "com.android.mms", "com.hihonor.mms",
                        "com.android.dialer", "com.android.incallui", "com.android.launcher",
                        "com.android.filemanager", "com.bbk.launcher2", "com.vivo.puresearch",
                        "com.vivo.timerwidget", "com.vivo.widget.gallery", "com.vivo.card",
                        "com.vivo.originui.aar", "com.vivo.originui", "originui",
                        "com.vivo.wallet", "com.android.bbkcalculator", "com.vivo.weather",
                        "com.android.packageinstaller", "vivo", "framework-res", "lockscreen",
                    ):
                        if mod in pz.namelist():
                            with ZipFile(BytesIO(pz.read(mod))) as pm, ZipFile(BytesIO(jz.read(mod))) as jm:
                                self.assertEqual(set(pm.namelist()), set(jm.namelist()), f"Nested entries mismatch for {py_fmt}:{mod}")
                                for xml_name in pm.namelist():
                                    if xml_name.endswith(".xml"):
                                        self.assertEqual(pm.read(xml_name), jm.read(xml_name), f"XML mismatch {py_fmt}:{mod}/{xml_name}")
                    if py_fmt == "itz":
                        with ZipFile(BytesIO(pz.read("lockscreen"))) as pl, ZipFile(BytesIO(jz.read("lockscreen"))) as jl:
                            with ZipFile(BytesIO(pl.read("lockscreen.itz"))) as pi, ZipFile(BytesIO(jl.read("lockscreen.itz"))) as ji:
                                self.assertEqual(pi.read("description.xml"), ji.read("description.xml"), "XML mismatch itz:lockscreen.itz/description.xml")
                                with ZipFile(BytesIO(pi.read("lockscreen/1720772889149.zip"))) as pin, ZipFile(BytesIO(ji.read("lockscreen/1720772889149.zip"))) as jin:
                                    self.assertEqual(pin.read("manifest.xml"), jin.read("manifest.xml"), "XML mismatch itz:lockscreen/manifest.xml")

    def test_v9_control_center_python_java_parity(self):
        theme_meta = (
            '{"schemaVersion":1,"style":"liuli","displayName":"吐司琉璃主题",'
            '"palette":{"accent":"#2E86AB","accentSecondary":"#1B5E7A",'
            '"surfaceLight":"#F0F7FA","surfaceCardLight":"#FFFFFF","textPrimaryDark":"#EAF6FA",'
            '"qsActiveBg":"#2E86AB","folderBgLight":"#CCF0F7FA"},'
            '"lockscreen":{"clockColor":"#FFFFFF","dateColor":"#DCEEF5","unlockHint":"上滑解锁","styleVariant":"glass"},'
            '"launcher":{"folderCornerRadius":22,"indicatorActive":"#2E86AB"}}'
        ).encode("utf-8")
        wall_buf = BytesIO()
        Image.new("RGB", (320, 640), (242, 232, 218)).save(wall_buf, "WEBP", quality=80)
        land_buf = BytesIO()
        Image.new("RGB", (640, 400), (238, 226, 210)).save(land_buf, "WEBP", quality=80)
        webp_buf = BytesIO()
        Image.new("RGBA", (32, 32), (200, 90, 40, 255)).save(webp_buf, "WEBP", lossless=True)
        png_off_buf = BytesIO()
        Image.new("RGBA", (32, 32), (74, 63, 53, 255)).save(png_off_buf, "PNG")
        png_vol_buf = BytesIO()
        Image.new("RGBA", (32, 32), (10, 20, 30, 255)).save(png_vol_buf, "PNG")
        png_music_buf = BytesIO()
        Image.new("RGBA", (32, 32), (235, 245, 250, 255)).save(png_music_buf, "PNG")
        png_footer_buf = BytesIO()
        Image.new("RGBA", (32, 32), (220, 238, 246, 255)).save(png_footer_buf, "PNG")
        png_power_buf = BytesIO()
        Image.new("RGBA", (32, 32), (46, 134, 171, 255)).save(png_power_buf, "PNG")
        assets = {
            "theme/theme.json": theme_meta,
            "theme/wallpaper_home_light.webp": wall_buf.getvalue(),
            "theme/wallpaper_home_dark.webp": wall_buf.getvalue(),
            "theme/wallpaper_lock.webp": wall_buf.getvalue(),
            "theme/wallpaper_land.webp": land_buf.getvalue(),
            # Legacy qs/cc/focus assets must be ignored identically by Python and Java.
            "theme/qs/qs_wifi_on.webp": webp_buf.getvalue(),
            "theme/qs/qs_wifi_off.png": png_off_buf.getvalue(),
            "theme/focus/sleep_on.webp": webp_buf.getvalue(),
            "theme/focus/sleep_off.png": png_off_buf.getvalue(),
            "theme/cc/cc_setting.png": png_off_buf.getvalue(),
            "theme/cc/cc_volume_speaker.png": png_off_buf.getvalue(),
            # Kept assets
            "theme/qs_music_tile_bg.png": png_music_buf.getvalue(),
            "theme/footer_volume_bg.png": png_footer_buf.getvalue(),
            "theme/vol/vol_media_light.png": png_vol_buf.getvalue(),
            "theme/vol/vol_media_mute_light.png": png_vol_buf.getvalue(),
            **{f"theme/power/{pk}.png": png_power_buf.getvalue() for pk in ("reboot", "shutdown", "sos", "update")},
        }
        fallback_ids = sorted({
            fb["drawable"]
            for vdata in theme_vendors.VENDORS.values()
            for fb in vdata["fallbacks"]
        })
        appfilter_xml = (
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.demo.app/com.demo.app.Main}" drawable="toast_self"/>\n'
            '</resources>\n'
        )
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            apk_path = tmp_path / "v81_parity.apk"
            with ZipFile(apk_path, "w") as z:
                z.writestr("assets/appfilter.xml", appfilter_xml.encode("utf-8"))
                z.writestr("assets/aliases.tsv", b"")
                for key in set(fallback_ids) | {"toast_self"}:
                    z.writestr(f"res/drawable-nodpi-v4/{key}.png", png_off_buf.getvalue())
                for rel, raw in assets.items():
                    z.writestr(f"assets/{rel}", raw)
            classes_dir = tmp_path / "classes"
            classes_dir.mkdir()
            driver = tmp_path / "JavaV81Parity.java"
            driver.write_text(
                '''import iconkit.ThemeArchive;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
public class JavaV81Parity {
    public static void main(String[] args) throws Exception {
        File apkFile = new File(args[0]);
        File outDir = new File(args[1]);
        ThemeArchive.Format fmt = ThemeArchive.Format.ITZ;
        Map<String, String> base = new LinkedHashMap<>();
        base.put("com.demo.app", "toast_self");
        try (ZipFile z = new ZipFile(apkFile)) {
            LinkedHashMap<String, String> exp = ThemeArchive.expandAliases(fmt, base);
            File out = new File(outDir, "java_v81.itz");
            ThemeArchive.Renderer renderer = new ThemeArchive.Renderer() {
                @Override public void icon(String key, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(fmt.canvas(), fmt.canvas(), BufferedImage.TYPE_INT_ARGB), "png", os);
                }
                @Override public void preview(int off, int cols, int rows, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
                @Override public boolean hasFullThemeAsset(String relPath) { return z.getEntry("assets/" + relPath) != null; }
                @Override public byte[] readFullThemeMeta() throws IOException {
                    try (InputStream is = z.getInputStream(z.getEntry("assets/theme/theme.json"))) { return is.readAllBytes(); }
                }
                @Override public byte[] readFullThemeAssetBytes(String relPath) throws IOException {
                    ZipEntry e = z.getEntry("assets/" + relPath);
                    if (e == null) return null;
                    try (InputStream is = z.getInputStream(e)) { return is.readAllBytes(); }
                }
                @Override public void themeImage(String relPath, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
                @Override public void renderFullPreview(String kind, int w, int h, boolean png, OutputStream os) throws IOException {
                    ImageIO.write(new BufferedImage(w, h, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), png ? "png" : "jpg", os);
                }
            };
            try (OutputStream os = new FileOutputStream(out)) {
                ThemeArchive.write(os, fmt, "V81Parity", "V81Parity", "Brhiza", "1.0.0", "16000", exp, renderer, outDir, null, false, true);
            }
        }
    }
}
''',
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "--release", "11", "-encoding", "UTF-8", "-d", classes_dir,
                 *(ROOT / "framework/src/iconkit").glob("*.java"), driver],
                check=True,
            )
            py_out = tmp_path / "py_v81.itz"
            subprocess.run(
                [sys.executable, str(ROOT / "framework/export_themes.py"),
                 str(apk_path), str(py_out),
                 "--title", "V81Parity", "--version", "1.0.0", "--author", "Brhiza", "--full-theme"],
                check=True, capture_output=True,
            )
            subprocess.run(["java", "-ea", "-cp", str(classes_dir), "JavaV81Parity", str(apk_path), str(tmp_path)], check=True)
            java_out = tmp_path / "java_v81.itz"
            py_rep = audit_themes.audit_theme(py_out, fmt="itz")
            java_rep = audit_themes.audit_theme(java_out, fmt="itz")
            self.assertTrue(py_rep["ok"], f"py v81: {py_rep['errors']}")
            self.assertTrue(java_rep["ok"], f"java v81: {java_rep['errors']}")
            with ZipFile(py_out) as pz, ZipFile(java_out) as jz:
                for mod in ("com.vivo.systemuiplugin", "com.android.systemui"):
                    with ZipFile(BytesIO(pz.read(mod))) as pm, ZipFile(BytesIO(jz.read(mod))) as jm:
                        self.assertEqual(set(pm.namelist()), set(jm.namelist()), f"v9 entry mismatch in {mod}")
                        for fn in pm.namelist():
                            if mod == "com.vivo.systemuiplugin":
                                self.assertFalse(
                                    fn.startswith(("vivo_super_qs_", "vivo_quick_settings_", "vivo_qs_focus_mode_", "qs_control_center_music_icon_")),
                                    f"v9 forbidden plugin entry: {fn}",
                                )
                            elif mod == "com.android.systemui":
                                self.assertFalse(fn.startswith("vivo_qs_focus_mode_"), f"v9 forbidden sysui entry: {fn}")
                            if fn.endswith(".xml"):
                                self.assertEqual(pm.read(fn), jm.read(fn), f"v9 xml mismatch in {mod}/{fn}")
                            elif fn.endswith((".png", ".webp")):
                                if mod == "com.vivo.systemuiplugin" or (
                                    not fn.endswith(".9.png")
                                    and not fn.startswith(("vivo_battery_", "vivo_save_mode_battery_"))
                                ):
                                    self.assertEqual(pm.read(fn), jm.read(fn), f"v9 byte mismatch in {mod}/{fn}")
                                else:
                                    # Procedurally rendered PNGs differ in zlib compression level between Pillow and Java Deflater.
                                    with Image.open(BytesIO(pm.read(fn))) as pi, Image.open(BytesIO(jm.read(fn))) as ji:
                                        self.assertEqual(pi.size, ji.size, f"v9 size mismatch in {mod}/{fn}")


if __name__ == "__main__":
    unittest.main()
