from io import BytesIO
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from audit_themes import audit_theme

EXPORT_SCRIPT = ROOT / "framework" / "export_themes.py"


def _make_png(color, size=192) -> bytes:
    img = Image.new("RGBA", (size, size), color)
    buf = BytesIO()
    img.save(buf, "PNG")
    return buf.getvalue()


def _make_webp(color, size=192) -> bytes:
    img = Image.new("RGBA", (size, size), color)
    buf = BytesIO()
    img.save(buf, "WEBP", lossless=True)
    return buf.getvalue()


def _build_synthetic_apk(apk_path: Path):
    appfilter = """<?xml version="1.0" encoding="utf-8"?>
<resources>
  <item component="ComponentInfo{com.xiaomi.market/com.xiaomi.market.MarketActivity}" drawable="market_alias" />
  <item component="ComponentInfo{com.miui.weather2/com.miui.weather2.ActivityWeatherMain}" drawable="weather" />
  <item component="ComponentInfo{com.miui.gallery/com.miui.gallery.activity.HomePageActivity}" drawable="gallery" />
  <item component="ComponentInfo{com.miui.calculator/com.miui.calculator.cal.CalculatorActivity}" drawable="calc" />
  <item component="ComponentInfo{com.miui.supermarket/com.miui.supermarket.Custom}" drawable="explicit_supermarket" />
  <item component="ComponentInfo{com.synology.DSfile/com.synology.DSfile.Main}" drawable="dsfile_a" />
  <item component="ComponentInfo{com.synology.dsfile/com.synology.dsfile.Main}" drawable="dsfile_b" />
  <item component="ComponentInfo{com.demo.multi/com.demo.multi.DialerActivity}" drawable="dialer" />
  <item component="ComponentInfo{com.demo.multi/com.demo.multi.ContactsActivity}" drawable="contacts" />
  <item component="ComponentInfo{com.android.contacts/com.android.contacts.activities.TwelveKeyDialer}" drawable="icon55084832" />
  <item component="ComponentInfo{com.android.contacts/com.android.contacts.activities.DialtactsActivity}" drawable="icon55084832" />
  <item component="ComponentInfo{com.android.contacts/com.android.contacts.activities.PeopleActivity}" drawable="icon051c2cc1" />
  <item component="ComponentInfo{com.huawei.contacts/com.android.contacts.activities.DialtactsActivity}" drawable="icon55084832" />
  <item component="ComponentInfo{com.huawei.contacts/com.android.contacts.activities.PeopleActivity}" drawable="icon051c2cc1" />
  <item component="ComponentInfo{com.hihonor.contacts/com.android.contacts.activities.DialtactsActivity}" drawable="icon55084832" />
  <item component="ComponentInfo{com.hihonor.contacts/com.android.contacts.activities.PeopleActivity}" drawable="icon051c2cc1" />
  <item component="ComponentInfo{com.android.dialer/com.android.dialer.DialtactsActivity}" drawable="icon55084832" />
  <item component="ComponentInfo{com.android.dialer/com.android.contacts.activities.PeopleActivity}" drawable="icon051c2cc1" />
  <item component="ComponentInfo{com.huawei.browser/com.huawei.browser.Main}" drawable="browser" />
  <item component="ComponentInfo{com.android.browser/com.android.browser.Main}" drawable="browser" />
  <item component="ComponentInfo{com.android.bbkcalculator/com.android.bbkcalculator.Main}" drawable="calc" />
  <item component="ComponentInfo{com.heytap.themestore/com.heytap.themestore.Main}" drawable="icon9f79cdd9" />
  <item component="ComponentInfo{com.coloros.soundrecorder/oppo.multimedia.soundrecorder.RecorderActivity}" drawable="iconf77dd4e4" />
  <item component="ComponentInfo{com.coloros.soundrecorder/oplus.multimedia.soundrecorder.filebrowser.BrowseFile}" drawable="icon2cdf3b19" />
  <item component="ComponentInfo{com.miui.fm/com.miui.fm.Main}" drawable="fm" />
  <item component="ComponentInfo{com.huawei.fans/com.huawei.fans.Main}" drawable="fans" />
  <item component="ComponentInfo{com.oplus.games/com.oplus.games.Main}" drawable="games" />
</resources>
"""
    aliases = "market_alias\tmarket\n"
    drawables = {
        "market": _make_png((255, 110, 40, 255)),
        "weather": _make_webp((60, 150, 240, 255)),
        "gallery": _make_png((80, 200, 120, 255)),
        "calc": _make_png((50, 50, 50, 255)),
        "explicit_supermarket": _make_png((180, 30, 30, 255)),
        "dsfile_a": _make_png((20, 120, 200, 255)),
        "dsfile_b": _make_png((20, 120, 200, 255)),
        "dialer": _make_png((30, 180, 90, 255)),
        "contacts": _make_png((230, 160, 40, 255)),
        "browser": _make_png((15, 130, 240, 255)),
        "icon8ac90cfc": _make_png((90, 90, 180, 255)),
        "icon9f79cdd9": _make_png((240, 90, 120, 255)),
        "iconf77dd4e4": _make_png((200, 60, 60, 255)),
        "icon2cdf3b19": _make_png((200, 80, 80, 255)),
        "icon051c2cc1": _make_png((230, 160, 40, 255)),
        "icon55084832": _make_png((30, 180, 90, 255)),
        "icon891a20f7": _make_png((70, 160, 245, 255)),
        "toast_app_market": _make_png((50, 190, 140, 255)),
        "fm": _make_png((245, 130, 50, 255)),
        "fans": _make_png((220, 40, 60, 255)),
        "games": _make_png((110, 80, 230, 255)),
    }
    with ZipFile(apk_path, "w", compression=ZIP_DEFLATED) as zf:
        zf.writestr("assets/appfilter.xml", appfilter.encode("utf-8"))
        zf.writestr("assets/aliases.tsv", aliases.encode("utf-8"))
        for key, raw in drawables.items():
            ext = ".webp" if key == "weather" else ".png"
            zf.writestr(f"res/drawable-nodpi-v4/{key}{ext}", raw)


def _rewrite_zip(src: Path, dst: Path, mutate):
    with ZipFile(src, "r") as zin, ZipFile(dst, "w") as zout:
        entries = [(info, zin.read(info.filename)) for info in zin.infolist()]
        updated = mutate(entries)
        for info, data in updated:
            zi = ZipInfo(info.filename, date_time=info.date_time)
            zi.create_system = info.create_system
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zi.flag_bits = info.flag_bits
            zout.writestr(zi, data)


class ThemeExportAndAuditTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls._tmp = tempfile.TemporaryDirectory()
        cls.root = Path(cls._tmp.name)
        cls.apk = cls.root / "synthetic.apk"
        _build_synthetic_apk(cls.apk)
        cls.outputs = {}
        cases = [
            ("itz", "toast_320.itz", []),
            ("itz_compat", "toast_192.itz", ["--vivo-compat"]),
            ("mtz", "toast_custom.mtz", []),
            ("hwt", "toast_custom.hwt", []),
            ("hnt", "toast_custom.hnt", []),
            ("theme", "toast_custom.theme", []),
            ("magisk", "toast_magisk.zip", ["--magisk"]),
            ("magisk_vivo", "toast_vivo_magisk.zip", ["--magisk", "--vivo-style"]),
        ]
        for key, filename, extra in cases:
            out = cls.root / filename
            subprocess.run(
                [sys.executable, str(EXPORT_SCRIPT), str(cls.apk), str(out),
                 "--title", "吐司测试", "--author", "Brhiza", "--version", "1.9.8", *extra],
                check=True,
                capture_output=True,
                text=True,
            )
            cls.outputs[key] = out

    @classmethod
    def tearDownClass(cls):
        cls._tmp.cleanup()

    def test_all_eight_exports_pass_strict_audit(self):
        for key, path in self.outputs.items():
            report = audit_theme(path)
            self.assertTrue(report["ok"], f"{key} 存在错误：{report['errors']}")
            self.assertEqual(report["warnings"], [], f"{key} 存在提示：{report['warnings']}")

    def test_dimensions_and_vendor_specifics(self):
        # ITZ 320 with >=34px transparent margin + vivo aliases + dialer package fallback
        with ZipFile(self.outputs["itz"]) as zf:
            names = set(zf.namelist())
            self.assertIn("icons/com.bbk.calculator.png", names)
            self.assertIn("icons/com.android.dialer.BBKTwelveKeyDialer.png", names)
            self.assertIn("launcher/xxxhdpi/iconsize.xml", names)
            self.assertIn(b"<originostheme>1</originostheme>", zf.read("launcher/iconsize.xml"))
            with Image.open(BytesIO(zf.read("icons/com.android.dialer.png"))) as im:
                self.assertEqual(im.getpixel((160, 160)), (30, 180, 90, 255))
            with Image.open(BytesIO(zf.read("icons/com.miui.gallery.png"))) as im:
                self.assertEqual(im.size, (320, 320))
                bbox = im.split()[3].getbbox()
                self.assertTrue(bbox[0] >= 34 and bbox[1] >= 34 and bbox[2] <= 286 and bbox[3] <= 286)

        # ITZ compat 192
        with ZipFile(self.outputs["itz_compat"]) as zf:
            with Image.open(BytesIO(zf.read("icons/com.miui.gallery.png"))) as im:
                self.assertEqual(im.size, (192, 192))

        # MTZ 256 + Activity rescue + HyperOS aliases + lock toggle + theme store fallback + com.miui.home
        with ZipFile(self.outputs["mtz"]) as zf:
            self.assertEqual(len(zf.read("com.miui.home")), 22)
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                names = set(icons.namelist())
                self.assertIn("res/drawable-xxhdpi/com.miui.weather.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.gallery.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.calculator2.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.phone.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.providers.contacts.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.providers.contacts.CallLogProvider.png", names)
                self.assertIn("res/drawable-xxhdpi/status_bar_toggle_lock.png", names)
                self.assertIn("res/drawable-xxhdpi/status_bar_toggle_lock_on.png", names)
                self.assertIn("res/drawable-xxhdpi/com.android.thememanager.png", names)
                self.assertIn("res/drawable-xxhdpi/com.miui.themestore.png", names)
                self.assertIn("res/drawable-xxhdpi/com.miui.fmradio.png", names)
                self.assertIn("res/drawable-xxhdpi/com.miui.browser.png", names)
                self.assertIn("res/drawable-xxhdpi/com.miui.cloudservice.png", names)
                tc = icons.read("transform_config.xml")
                self.assertIn(b"<PointsMapping>", tc)
                self.assertIn(b"54dp", tc)
                self.assertIn("res/drawable-xxhdpi/com.miui.micloudsync.png", names)
                self.assertIn("res/drawable-xxhdpi/com.demo.multi.DialerActivity.png", names)
                self.assertIn("res/drawable-xxhdpi/com.demo.multi.ContactsActivity.png", names)
                # Explicit com.miui.supermarket must not be overwritten by com.xiaomi.market alias
                self.assertEqual(
                    Image.open(BytesIO(icons.read("res/drawable-xxhdpi/com.miui.supermarket.png"))).getpixel((96, 96)),
                    (180, 30, 30, 255),
                )
                with Image.open(BytesIO(icons.read("res/drawable-xxhdpi/com.miui.weather.png"))) as im:
                    self.assertEqual(im.size, (256, 256))

        # HWT & HNT 2160x2160 home wallpaper, landscape previews, shared-Activity contacts & Honor aliases
        for key in ("hwt", "hnt"):
            with ZipFile(self.outputs[key]) as zf:
                with Image.open(BytesIO(zf.read("wallpaper/home_wallpaper_0.jpg"))) as im:
                    self.assertEqual(im.size, (2160, 2160))
                self.assertIn("preview/preview_widget_1.jpg", zf.namelist())
                self.assertIn("preview/preview_land_unlock_0.jpg", zf.namelist())
                self.assertIn("preview/preview_land_widget_0.jpg", zf.namelist())
                with ZipFile(BytesIO(zf.read("icons"))) as icons:
                    inames = set(icons.namelist())
                    self.assertIn("com.huawei.contacts.png", inames)
                    self.assertIn("com.hihonor.contacts.png", inames)
                    self.assertIn("com.hihonor.android.browser.png", inames)
                    self.assertIn("com.hihonor.hncloud.png", inames)
                    self.assertIn("com.honor.club.png", inames)
        with ZipFile(self.outputs["hnt"]) as zf:
            self.assertNotIn(b"<screen>", zf.read("description.xml"))

        # ColorOS allApps.xml rescues system multi-icon packages, aliases & shares duplicate PNGs
        with ZipFile(self.outputs["theme"]) as zf:
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                idx = ET.fromstring(icons.read("allApps.xml"))
                pngs = {n for n in icons.namelist() if n.startswith("res/drawable-xxhdpi/") and n.endswith(".png")}
                self.assertGreater(len(idx), len(pngs))
                self.assertEqual({"res/drawable-xxhdpi/" + el.attrib["name"] for el in idx}, pngs)
                pkgs = {el.attrib["package"] for el in idx}
                for req in ("com.android.contacts", "com.android.dialer", "com.android.phone", "com.coloros.soundrecorder", "com.nearme.themespace", "com.coloros.gamespaceui", "com.oneplus.market"):
                    self.assertIn(req, pkgs)

        # Magisk default 256 with HyperOS aliases; vivo-style 320 without HyperOS aliases
        with ZipFile(self.outputs["magisk"]) as zf:
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                names = set(icons.namelist())
                self.assertIn("res/drawable-xxhdpi/com.android.gallery.png", names)
                with Image.open(BytesIO(icons.read("res/drawable-xxhdpi/com.android.gallery.png"))) as im:
                    self.assertEqual(im.size, (256, 256))
        with ZipFile(self.outputs["magisk_vivo"]) as zf:
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                names = set(icons.namelist())
                self.assertNotIn("res/drawable-xxhdpi/com.android.gallery.png", names)
                with Image.open(BytesIO(icons.read("res/drawable-xxhdpi/com.miui.gallery.png"))) as im:
                    self.assertEqual(im.size, (320, 320))

    def test_audit_catches_real_vendor_defects(self):
        # 1. Fake <VivoTheme> root (like OriginIcon)
        bad_root = self.root / "bad_root.itz"
        _rewrite_zip(
            self.outputs["itz"],
            bad_root,
            lambda entries: [(i, b"<VivoTheme><title>x</title></VivoTheme>" if i.filename == "description.xml" else d)
                             for i, d in entries],
        )
        rep = audit_theme(bad_root)
        self.assertFalse(rep["ok"])
        self.assertTrue(any("VivoTheme" in e for e in rep["errors"]))

        # 2. ITZ containing fonts/
        bad_font = self.root / "bad_font.itz"
        def add_font(entries):
            di = ZipInfo("fonts/")
            di.create_system = 0
            di.external_attr = 0x10
            fi = ZipInfo("fonts/demo.ttf")
            fi.create_system = 0
            fi.external_attr = 0x20
            return [*entries, (di, b""), (fi, b"font")]
        _rewrite_zip(self.outputs["itz"], bad_font, add_font)
        self.assertTrue(any("fonts/" in e for e in audit_theme(bad_font)["errors"]))

        # 3. ITZ containing binary npTc .9.png
        bad_nine = self.root / "bad_nine.itz"
        def add_nine(entries):
            fi = ZipInfo("launcher/demo.9.png")
            fi.create_system = 0
            fi.external_attr = 0x20
            return [*entries, (fi, b"\x89PNG\r\n\x1a\nxxxxnpTcxxxx")]
        _rewrite_zip(self.outputs["itz"], bad_nine, add_nine)
        self.assertTrue(any("npTc" in e for e in audit_theme(bad_nine)["errors"]))

        # 4. ColorOS ghost picture module in packageInfo
        bad_color = self.root / "bad_color.theme"
        _rewrite_zip(
            self.outputs["theme"],
            bad_color,
            lambda entries: [
                (i, d.replace(b'<package name="wallpaper" version="001" />',
                              b'<package name="wallpaper" version="001" /><package name="picture" version="001" />')
                 if i.filename == "themeInfo.xml" else d)
                for i, d in entries
            ],
        )
        rep = audit_theme(bad_color)
        self.assertFalse(rep["ok"])
        self.assertTrue(any("picture" in e for e in rep["errors"]))

        # 5. HWT filename containing hyphen -> warning
        bad_name = self.root / "toast-custom.hwt"
        bad_name.write_bytes(self.outputs["hwt"].read_bytes())
        rep = audit_theme(bad_name)
        self.assertTrue(any("连字符" in w for w in rep["warnings"]))

        # 6. ZIP entry carrying Data Descriptor flag (bit 3) — patch header bytes directly
        # because Python's ZipFile.writestr() strips flag_bits bit 3 on write.
        bad_dd = self.root / "bad_dd.itz"
        raw = bytearray(self.outputs["itz"].read_bytes())
        lfh = raw.find(b"PK\x03\x04")
        cdh = raw.find(b"PK\x01\x02")
        self.assertGreaterEqual(lfh, 0)
        self.assertGreaterEqual(cdh, 0)
        raw[lfh + 6] |= 0x08
        raw[cdh + 8] |= 0x08
        bad_dd.write_bytes(raw)
        self.assertTrue(any("Data Descriptor" in e for e in audit_theme(bad_dd)["errors"]))

        # 7. MTZ missing com.miui.home and missing HyperOS alias
        bad_mtz = self.root / "bad.mtz"
        def break_mtz(entries):
            out = []
            for i, d in entries:
                if i.filename == "com.miui.home":
                    continue
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            if ii.filename == "res/drawable-xxhdpi/com.miui.weather.png":
                                continue
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, zin.read(ii.filename))
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.outputs["mtz"], bad_mtz, break_mtz)
        rep = audit_theme(bad_mtz)
        self.assertFalse(rep["ok"])
        self.assertTrue(any("com.miui.home" in e for e in rep["errors"]))
        self.assertTrue(any("HyperOS" in w for w in rep["warnings"]))

        # 8. HWT missing Honor browser alias -> warning
        bad_hwt = self.root / "bad_alias.hwt"
        def break_hwt(entries):
            out = []
            for i, d in entries:
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            if ii.filename == "com.hihonor.android.browser.png":
                                continue
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, zin.read(ii.filename))
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.outputs["hwt"], bad_hwt, break_hwt)
        rep = audit_theme(bad_hwt)
        self.assertTrue(any("华为/荣耀" in w for w in rep["warnings"]))

    def test_itz_prioritizes_vendor_system_keys_under_cap(self):
        out = self.root / "truncated.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(self.apk), str(out),
             "--title", "吐司截断测试", "--author", "Brhiza", "--version", "1.9.8", "--max-icons", "10"],
            check=True,
            capture_output=True,
            text=True,
        )
        with ZipFile(out) as zf:
            names = {n for n in zf.namelist() if n.startswith("icons/") and n.endswith(".png")}
            self.assertEqual(len(names), 10)
            for req in (
                "icons/com.android.bbkcalculator.png",
                "icons/com.bbk.calculator.png",
                "icons/com.android.dialer.png",
                "icons/com.android.dialer.BBKTwelveKeyDialer.png",
            ):
                self.assertIn(req, names)
            for cut in ("icons/com.demo.multi.ContactsActivity.png", "icons/com.miui.gallery.png", "icons/com.coloros.soundrecorder.png"):
                self.assertNotIn(cut, names)

    def test_dynamic_icons_modes_and_audit_defects(self):
        # 1. 31-day calendar sprite APK (mirrors existing toast/sugar/voxel)
        sprite_apk = self.root / "sprite.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(sprite_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            for day in range(1, 32):
                dst.writestr(f"res/drawable-nodpi-v4/calendar_d{day}.png", _make_png((day * 7 % 255, 100, 180, 255)))

        for fmt_name in ("mtz", "hnt", "theme", "itz"):
            out = self.root / f"sprite_dyn.{fmt_name}"
            subprocess.run(
                [sys.executable, str(EXPORT_SCRIPT), str(sprite_apk), str(out),
                 "--title", "SpriteDyn", "--author", "Brhiza", "--version", "1.0.0", "--dynamic-icons"],
                check=True, capture_output=True, text=True,
            )
            rep = audit_theme(out)
            self.assertTrue(rep["ok"], f"{fmt_name} sprite errors: {rep['errors']}")
            self.assertEqual(rep["warnings"], [], f"{fmt_name} sprite warnings: {rep['warnings']}")
            self.assertEqual(rep["metrics"]["dynamic_icons"], 1)
            if fmt_name == "hnt":
                with ZipFile(out) as zf:
                    self.assertNotIn("com.hihonor.android.launcher", zf.namelist())
                    with ZipFile(BytesIO(zf.read("icons"))) as inner:
                        self.assertIn("dynamic_icons/com.android.calendar/calendar31.png", inner.namelist())
                        self.assertNotIn("dynamic_icons/com.android.calendar/ic_calendar_background.png", inner.namelist())
            elif fmt_name == "itz":
                with ZipFile(out) as zf:
                    self.assertIn("icons/dynamic_icon/com.bbk.calendar/1.png", zf.namelist())
                    self.assertIn("icons/dynamic_icon/com.bbk.calendar/31.png", zf.namelist())
                    self.assertIn(b"<dateimage>true</dateimage>", zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml"))

        # 2. Full dynamic assets APK (calendar_bg + digits + clock + weather + meta.json)
        # Use an asymmetric clock_hour PNG so we can verify exact 180° rotation for OriginOS.
        asym = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        for x in range(28, 36):
            for y in range(4, 24):
                asym.putpixel((x, y), (255, 0, 0, 255))
        asym_buf = BytesIO()
        asym.save(asym_buf, "PNG")
        asym_png = asym_buf.getvalue()

        full_apk = self.root / "full_dyn.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(full_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            for name in (
                "calendar_bg.png", "calendar_bg_dark.png",
                "clock_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png", "clock_second.png",
                "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_rain.png",
                *(f"calendar_digit_{d}.png" for d in range(10)),
            ):
                payload = asym_png if name == "clock_hour.png" else _make_png((120, 160, 220, 255))
                dst.writestr(f"assets/dynamic/{name}", payload)
            dst.writestr("assets/dynamic/meta.json", b'{"calendarDateColor":"#112233","weatherTextColor":"#FAFAFA"}')

        expected_groups = {"mtz": 3, "hwt": 3, "hnt": 3, "itz": 3, "theme": 2, "magisk": 3}
        for fmt_name, exp in expected_groups.items():
            out_name = "full_dyn_magisk.zip" if fmt_name == "magisk" else f"full_dyn.{fmt_name}"
            out = self.root / out_name
            extra = ["--magisk"] if fmt_name == "magisk" else []
            subprocess.run(
                [sys.executable, str(EXPORT_SCRIPT), str(full_apk), str(out),
                 "--title", "FullDyn", "--author", "Brhiza", "--version", "1.0.0", "--dynamic-icons", *extra],
                check=True, capture_output=True, text=True,
            )
            rep = audit_theme(out)
            self.assertTrue(rep["ok"], f"{fmt_name} full dyn errors: {rep['errors']}")
            self.assertEqual(rep["warnings"], [], f"{fmt_name} full dyn warnings: {rep['warnings']}")
            self.assertEqual(rep["metrics"]["dynamic_icons"], exp, f"{fmt_name} dynamic_icons count mismatch")
            if fmt_name == "itz":
                with ZipFile(out) as zf:
                    with Image.open(BytesIO(zf.read("icons/dynamic_icon/com.android.BBKClock/clock_hour.png"))) as im:
                        # Source red bar was at top (y=4..24); after 180° rotation inside 320px/inset=34, bottom should be red and top transparent.
                        self.assertEqual(im.getpixel((160, 260))[3], 255)
                        self.assertEqual(im.getpixel((160, 60))[3], 0)
                    self.assertIn(b"<enableSecond>true</enableSecond>", zf.read("icons/dynamic_icon/com.android.BBKClock/manifest.xml"))
                    self.assertIn(b"<enableWeather>true</enableWeather>", zf.read("icons/dynamic_icon/com.vivo.weather/manifest.xml"))

        # 3. Audit negative cases for dynamic icons
        # 3a. Empty dynamic_icons/ directory in HNT
        bad_empty = self.root / "bad_empty_dyn.hnt"
        def add_empty_dyn(entries):
            out = []
            for i, d in entries:
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, zin.read(ii.filename))
                        di = ZipInfo("dynamic_icons/")
                        di.create_system = 0
                        di.external_attr = 0x10
                        zout.writestr(di, b"")
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.outputs["hnt"], bad_empty, add_empty_dyn)
        self.assertTrue(any("空的动态图标目录" in e for e in audit_theme(bad_empty)["errors"]))

        # 3b. MTZ UseDynamicIcon=false while fancy_icons/ exists
        bad_flag = self.root / "bad_flag.mtz"
        def break_flag(entries):
            out = []
            for i, d in entries:
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            data = zin.read(ii.filename)
                            if ii.filename == "transform_config.xml":
                                data = data.replace(b'UseDynamicIcon" value="true"', b'UseDynamicIcon" value="false"')
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, data)
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.root / "full_dyn.mtz", bad_flag, break_flag)
        self.assertTrue(any("UseDynamicIcon" in e for e in audit_theme(bad_flag)["errors"]))

        # 3c. Broken manifest.xml inside fancy_icons/
        bad_manifest = self.root / "bad_manifest.mtz"
        def break_manifest(entries):
            out = []
            for i, d in entries:
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            data = zin.read(ii.filename)
                            if ii.filename == "fancy_icons/com.android.calendar/manifest.xml":
                                data = b"<WrongRoot/>"
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, data)
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.root / "full_dyn.mtz", bad_manifest, break_manifest)
        self.assertTrue(any("manifest.xml" in e for e in audit_theme(bad_manifest)["errors"]))

        # 3d. ITZ dynamic_icon missing manifest.xml
        bad_itz_dyn = self.root / "bad_itz_dyn.itz"
        _rewrite_zip(
            self.root / "full_dyn.itz",
            bad_itz_dyn,
            lambda entries: [(i, d) for i, d in entries if i.filename != "icons/dynamic_icon/com.android.BBKClock/manifest.xml"],
        )
        self.assertTrue(any("manifest.xml" in e for e in audit_theme(bad_itz_dyn)["errors"]))

    def test_stage_apk_dynamic_resources(self):
        sys.path.insert(0, str(ROOT / "framework"))
        import theme_dynamic

        dyn_src = self.root / "apk_dyn_src"
        dyn_src.mkdir()
        for name in (
            "calendar_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png",
            "weather_sunny.png", "weather_rain.png",
        ):
            (dyn_src / name).write_bytes(_make_png((90, 150, 230, 255)))
        (dyn_src / "meta.json").write_text('{"calendarDateColor":"#112233","weatherTextColor":"#FAFAFA"}', encoding="utf-8")

        res_dir = self.root / "apk_res_stage"
        (res_dir / "raw").mkdir(parents=True)
        keep_qr = res_dir / "raw/reward_qr.png"
        keep_qr.write_bytes(b"KEEP_QR")

        count = theme_dynamic.stage_apk_dynamic_resources(dyn_src, res_dir)
        self.assertEqual(count, 3)
        self.assertEqual(keep_qr.read_bytes(), b"KEEP_QR")
        for xml_name in ("calendar.xml", "clock.xml", "weather.xml"):
            xml_path = res_dir / "raw" / xml_name
            self.assertTrue(xml_path.is_file())
            ET.fromstring(xml_path.read_bytes())
        self.assertIn("#FF112233", (res_dir / "raw/calendar.xml").read_text(encoding="utf-8"))
        self.assertIn("#FFFAFAFA", (res_dir / "raw/weather.xml").read_text(encoding="utf-8"))
        self.assertIn('res="ic_dynamic_weather_rain"', (res_dir / "raw/weather.xml").read_text(encoding="utf-8"))
        self.assertIn('res="ic_dynamic_weather_sunny"', (res_dir / "raw/weather.xml").read_text(encoding="utf-8"))
        for stem in (
            "ic_dynamic_calendar", "ic_dynamic_clock_background", "ic_dynamic_clock_hour_hand",
            "ic_dynamic_clock_minute_hand", "ic_dynamic_weather_sunny", "ic_dynamic_weather_rain",
        ):
            self.assertTrue((res_dir / "drawable-xxhdpi" / f"{stem}.png").is_file())
        self.assertFalse((res_dir / "drawable-nodpi").exists())

    def test_styled_font_and_weather_pill_export(self):
        font_path = Path("/Users/alice/Documents/github/tusi-studio/studio/dynamic_fonts/silkscreen-bold-digits.ttf")
        if not font_path.is_file():
            self.skipTest("缺少私有工作室测试字体 silkscreen-bold-digits.ttf")
        font_bytes = font_path.read_bytes()
        styled_apk = self.root / "styled_dyn.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(styled_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            # Include old 31-day sprites to verify calendarUseBg=true overrides them.
            for day in range(1, 32):
                dst.writestr(f"res/drawable-nodpi-v4/calendar_d{day}.png", _make_png((200, 0, 0, 255)))
            for name in (
                "calendar_bg.png", "calendar_bg_dark.png",
                "clock_dial.png", "clock_hour.png", "clock_minute.png", "clock_second.png",
                "weather_bg.png", "weather_sunny.png", "weather_rain.png",
            ):
                dst.writestr(f"assets/dynamic/{name}", _make_png((235, 240, 248, 255)))
            dst.writestr("assets/dynamic/digits.ttf", font_bytes)
            dst.writestr(
                "assets/dynamic/meta.json",
                (
                    '{"calendarUseBg":true,"calendarAntiAlias":false,"calendarDateColor":"#252328",'
                    '"calendarDateY":0.59,"calendarDateSize":0.30,'
                    '"weatherTextColor":"#252328","weatherPillFill":"#FFFFFEF9",'
                    '"weatherPillBorder":"#252328","weatherPillBorderWidth":2,"weatherPillRadius":0}'
                ).encode("utf-8"),
            )

        for fmt_name, exp in (("mtz", 3), ("hwt", 3), ("hnt", 3), ("itz", 3), ("theme", 2)):
            out = self.root / f"styled_dyn.{fmt_name}"
            subprocess.run(
                [sys.executable, str(EXPORT_SCRIPT), str(styled_apk), str(out),
                 "--title", "Styled", "--author", "Brhiza", "--version", "1.0.0", "--dynamic-icons"],
                check=True, capture_output=True, text=True,
            )
            rep = audit_theme(out)
            self.assertTrue(rep["ok"], f"{fmt_name} styled errors: {rep['errors']}")
            self.assertEqual(rep["metrics"]["dynamic_icons"], exp)
            with ZipFile(out) as zf:
                if fmt_name == "mtz":
                    with ZipFile(BytesIO(zf.read("icons"))) as inner:
                        self.assertEqual(inner.read("fancy_icons/com.miui.weather2/digits.ttf"), font_bytes)
                        xml = inner.read("fancy_icons/com.miui.weather2/manifest.xml").decode("utf-8")
                        self.assertIn('fontPath="digits.ttf"', xml)
                        self.assertIn("<Rectangle ", xml)
                        self.assertIn('cornerRadius="0,0"', xml)
                        self.assertIn('fillColor="#FFFFFEF9"', xml)
                        cal25 = Image.open(BytesIO(inner.read("fancy_icons/com.android.calendar/calendar_d_25.png")))
                        self.assertNotEqual(cal25.getpixel((91, 91))[:3], (200, 0, 0))
                elif fmt_name == "hwt":
                    self.assertNotIn("com.huawei.android.launcher", zf.namelist())
                elif fmt_name == "hnt":
                    self.assertNotIn("com.hihonor.android.launcher", zf.namelist())
                elif fmt_name == "itz":
                    self.assertIn(b"<dateimage>true</dateimage>", zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml"))


if __name__ == "__main__":
    unittest.main()
