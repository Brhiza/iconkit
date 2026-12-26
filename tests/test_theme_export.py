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

        # HWT & HNT 2160x2160 home wallpaper, landscape previews, clean unlock XML & split vendor aliases
        with ZipFile(self.outputs["hwt"]) as zf:
            with Image.open(BytesIO(zf.read("wallpaper/home_wallpaper_0.jpg"))) as im:
                self.assertEqual(im.size, (2160, 2160))
            self.assertEqual(ET.fromstring(zf.read("unlock/theme.xml")).tag, "HWTheme")
            self.assertNotIn(b"clockColor", zf.read("unlock/theme.xml"))
            self.assertIn("preview/preview_widget_1.jpg", zf.namelist())
            self.assertIn("preview/preview_land_unlock_0.jpg", zf.namelist())
            self.assertIn("preview/preview_land_widget_0.jpg", zf.namelist())
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                inames = set(icons.namelist())
                self.assertIn("com.huawei.contacts.png", inames)
                self.assertNotIn("com.hihonor.android.browser.png", inames)
                self.assertNotIn("com.honor.club.png", inames)
        with ZipFile(self.outputs["hnt"]) as zf:
            self.assertNotIn(b"<screen>", zf.read("description.xml"))
            self.assertEqual(ET.fromstring(zf.read("unlock/theme.xml")).tag, "HnTheme")
            self.assertNotIn(b"clockColor", zf.read("unlock/theme.xml"))
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                inames = set(icons.namelist())
                self.assertIn("com.hihonor.contacts.png", inames)
                self.assertIn("com.hihonor.android.browser.png", inames)
                self.assertIn("com.hihonor.hncloud.png", inames)
                self.assertIn("com.honor.club.png", inames)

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

        # Magisk default 256 with HyperOS aliases & service.sh; vivo-style 320 without HyperOS aliases or transform_config.xml
        with ZipFile(self.outputs["magisk"]) as zf:
            self.assertIn("service.sh", zf.namelist())
            self.assertNotIn(b"/data/user/0", zf.read("post-fs-data.sh"))
            self.assertIn(b"com.xiaomi.market", zf.read("service.sh"))
            self.assertIn(b"/mi_ext/product/media/theme/default", zf.read("customize.sh"))
            self.assertIn(b"fancy_icons/", zf.read("customize.sh"))
            self.assertIn(b"seed_missing", zf.read("post-fs-data.sh"))
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                names = set(icons.namelist())
                self.assertIn("res/drawable-xxhdpi/com.android.gallery.png", names)
                with Image.open(BytesIO(icons.read("res/drawable-xxhdpi/com.android.gallery.png"))) as im:
                    self.assertEqual(im.size, (256, 256))
        with ZipFile(self.outputs["magisk_vivo"]) as zf:
            with ZipFile(BytesIO(zf.read("icons"))) as icons:
                names = set(icons.namelist())
                self.assertNotIn("transform_config.xml", names)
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

        # 8. HNT missing Honor browser alias -> warning, wrong unlock root -> error
        bad_hnt = self.root / "bad_alias.hnt"
        def break_hnt(entries):
            out = []
            for i, d in entries:
                if i.filename == "unlock/theme.xml":
                    d = b'<?xml version="1.0" encoding="utf-8"?><HWTheme><item style="magazine"/></HWTheme>'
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
        _rewrite_zip(self.outputs["hnt"], bad_hnt, break_hnt)
        rep = audit_theme(bad_hnt)
        self.assertTrue(any("荣耀" in w for w in rep["warnings"]))
        self.assertTrue(any("HnTheme" in e for e in rep["errors"]))

        # 9. Magisk missing service.sh & post-fs-data.sh touching /data/user/0 -> errors
        bad_magisk = self.root / "bad_magisk.zip"
        _rewrite_zip(
            self.outputs["magisk"],
            bad_magisk,
            lambda entries: [
                (i, d + b"\nrm -rf /data/user/0/com.xiaomi.market/*\n" if i.filename == "post-fs-data.sh" else d)
                for i, d in entries
                if i.filename != "service.sh"
            ],
        )
        m_errs = audit_theme(bad_magisk)["errors"]
        self.assertTrue(any("service.sh" in e for e in m_errs))
        self.assertTrue(any("/data/user/0" in e for e in m_errs))

    def test_itz_prioritizes_vendor_system_keys_under_cap(self):
        out = self.root / "truncated.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(self.apk), str(out),
             "--title", "吐司截断测试", "--author", "Brhiza", "--version", "1.9.8", "--max-icons", "12"],
            check=True,
            capture_output=True,
            text=True,
        )
        with ZipFile(out) as zf:
            names = {n for n in zf.namelist() if n.startswith("icons/") and n.endswith(".png")}
            self.assertEqual(len(names), 12)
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
            self.assertEqual(rep["metrics"]["dynamic_icons"], 2 if fmt_name in ("mtz", "hnt", "theme") else 1)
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
                    self.assertIn(b"<calendartweek>false</calendartweek>", zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml"))
                    self.assertIn(b"<weektextsize>0</weektextsize>", zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml"))
                    self.assertIn(b"<weektopoffset>-300</weektopoffset>", zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml"))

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
                payload = src.read(item.filename)
                if item.filename == "assets/appfilter.xml":
                    payload = payload.decode("utf-8").replace(
                        "</resources>",
                        '  <item component="ComponentInfo{com.vivo.weather/com.vivo.weather.Main}" drawable="weather" />\n</resources>',
                    ).encode("utf-8")
                dst.writestr(item, payload)
            for name in (
                "calendar_bg.png", "calendar_bg_dark.png",
                "clock_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png", "clock_second.png",
                "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
                "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
                *(f"calendar_digit_{d}.png" for d in range(10)),
            ):
                payload = asym_png if name == "clock_hour.png" else _make_png((120, 160, 220, 255))
                dst.writestr(f"assets/dynamic/{name}", payload)
            dst.writestr("assets/dynamic/meta.json", b'{"calendarDateColor":"#112233","weatherTextColor":"#FAFAFA"}')

        expected_groups = {"mtz": 4, "hwt": 5, "hnt": 4, "itz": 3, "theme": 3, "magisk": 4}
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
                    clk_manifest = zf.read("icons/dynamic_icon/com.android.BBKClock/manifest.xml")
                    self.assertIn(b"<enableClock>false</enableClock>", clk_manifest)
                    self.assertIn(b"<enableSecond>true</enableSecond>", clk_manifest)
                    self.assertIn(b"<hourleftoffset>-120</hourleftoffset>", clk_manifest)
                    self.assertIn(b"<minleftoffset>-120</minleftoffset>", clk_manifest)
                    self.assertIn(b"<centerleftoffset>-120</centerleftoffset>", clk_manifest)
                    w_manifest = zf.read("icons/dynamic_icon/com.vivo.weather/manifest.xml")
                    self.assertIn(b"<weatherEnabled>true</weatherEnabled>", w_manifest)
                    self.assertIn(b"<version>3</version>", w_manifest)
                    self.assertNotIn(b"<enableWeather>", w_manifest)
                    self.assertIn(b"<degreetextcolor>16777215</degreetextcolor>", w_manifest)
                    self.assertIn(b"<temperaturetopoffset>0</temperaturetopoffset>", w_manifest)
                    self.assertIn(b"<temperaturetopoffset_46>0</temperaturetopoffset_46>", w_manifest)
                    self.assertIn(b"<tempnumtextsize>48</tempnumtextsize>", w_manifest)
                    self.assertIn(b"<tempoctextsize>44</tempoctextsize>", w_manifest)
                    self.assertIn(b"<tempnumtextsize_46>48</tempnumtextsize_46>", w_manifest)
                    self.assertIn(b"<tempoctextsize_46>44</tempoctextsize_46>", w_manifest)
                    for fn in (
                        "dynamic_weather_sun.png", "dynamic_weather_cloudy.png", "dynamic_weather_overcast.png",
                        "dynamic_weather_fog.png", "dynamic_weather_haze.png", "dynamic_weather_rain.png",
                        "dynamic_weather_thunder.png", "dynamic_weather_snow.png",
                        "dynamic_weather_bg.png", "dynamic_weather_degree.png", "dynamic_weather_minus.png",
                    ):
                        self.assertIn(f"icons/dynamic_icon/com.vivo.weather/{fn}", zf.namelist())
                    self.assertIn("icons/com.vivo.weather.WeatherMain.png", zf.namelist())

        # Default-ON check and explicit --no-dynamic-icons check
        default_on = self.root / "default_on_dyn.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(full_apk), str(default_on),
             "--title", "DefaultOn", "--author", "Brhiza", "--version", "1.0.0"],
            check=True, capture_output=True, text=True,
        )
        self.assertEqual(audit_theme(default_on)["metrics"]["dynamic_icons"], 3)
        forced_off = self.root / "forced_off_dyn.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(full_apk), str(forced_off),
             "--title", "ForcedOff", "--author", "Brhiza", "--version", "1.0.0", "--no-dynamic-icons"],
            check=True, capture_output=True, text=True,
        )
        self.assertEqual(audit_theme(forced_off)["metrics"]["dynamic_icons"], 0)

        # Verify sketch-style light weatherPillFill inverts to dark capsule behind centered white temp text.
        sketch_apk = self.root / "sketch_weather.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(sketch_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            for name in (
                "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
                "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
            ):
                dst.writestr(f"assets/dynamic/{name}", _make_png((250, 246, 238, 255)))
            dst.writestr(
                "assets/dynamic/meta.json",
                b'{"weatherTextColor":"#FF2C2623","weatherPillFill":"#F7FDF8EE","weatherPillBorder":"#FF2C2623","weatherPillBorderWidth":2,"weatherPillRadius":18}',
            )
        sketch_out = self.root / "sketch_weather.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(sketch_apk), str(sketch_out),
             "--title", "SketchWeather", "--author", "Brhiza", "--version", "1.0.0", "--dynamic-icons"],
            check=True, capture_output=True, text=True,
        )
        self.assertTrue(audit_theme(sketch_out)["ok"])
        with ZipFile(sketch_out) as zf:
            with Image.open(BytesIO(zf.read("icons/dynamic_icon/com.vivo.weather/dynamic_weather_cloudy.png"))) as im:
                r, g, b, a = im.getpixel((im.width // 2, int(im.height * 0.475)))
                lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                self.assertLess(lum, 90.0, f"浅底托风格须反色为深胶囊：rgb=({r},{g},{b}), lum={lum}")
                self.assertGreaterEqual(a, 220, f"胶囊透明度须 >= 220：a={a}")
            with Image.open(BytesIO(zf.read("icons/dynamic_icon/com.vivo.weather/dynamic_weather_bg.png"))) as bg_im:
                br, bg, bb, _ = bg_im.getpixel((bg_im.width // 2, int(bg_im.height * 0.475)))
                self.assertGreater(0.2126 * br + 0.7152 * bg + 0.0722 * bb, 200.0, "dynamic_weather_bg.png 应保持纯底图不叠胶囊")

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

        # 3c. Broken manifest.xml inside fancy_icons/ & missing com.xiaomi.calendar
        bad_manifest = self.root / "bad_manifest.mtz"
        def break_manifest(entries):
            out = []
            for i, d in entries:
                if i.filename == "icons":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            if ii.filename.startswith("fancy_icons/com.xiaomi.calendar/"):
                                continue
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
        bm_errs = audit_theme(bad_manifest)["errors"]
        self.assertTrue(any("manifest.xml" in e for e in bm_errs))
        self.assertTrue(any("com.xiaomi.calendar" in e for e in bm_errs))

        # 3d. ITZ dynamic_icon missing manifest.xml
        bad_itz_dyn = self.root / "bad_itz_dyn.itz"
        _rewrite_zip(
            self.root / "full_dyn.itz",
            bad_itz_dyn,
            lambda entries: [(i, d) for i, d in entries if i.filename != "icons/dynamic_icon/com.android.BBKClock/manifest.xml"],
        )
        self.assertTrue(any("manifest.xml" in e for e in audit_theme(bad_itz_dyn)["errors"]))

        # 3e. ITZ com.vivo.weather deprecated <enableWeather> & missing dynamic_weather_degree.png
        bad_itz_weather = self.root / "bad_itz_weather.itz"
        def poison_weather(entries):
            out_entries = []
            for i, d in entries:
                if i.filename == "icons/dynamic_icon/com.vivo.weather/dynamic_weather_degree.png":
                    continue
                if i.filename == "icons/dynamic_icon/com.vivo.weather/manifest.xml":
                    d = b'<ICON Version="3"><enableWeather>true</enableWeather></ICON>'
                out_entries.append((i, d))
            return out_entries
        _rewrite_zip(self.root / "full_dyn.itz", bad_itz_weather, poison_weather)
        w_errs = audit_theme(bad_itz_weather)["errors"]
        self.assertTrue(any("weatherEnabled" in e for e in w_errs))
        self.assertTrue(any("version" in e for e in w_errs))
        self.assertTrue(any("enableWeather" in e for e in w_errs))
        self.assertTrue(any("dynamic_weather_degree.png" in e for e in w_errs))

    def test_stage_apk_dynamic_resources(self):
        sys.path.insert(0, str(ROOT / "framework"))
        import theme_dynamic

        dyn_src = self.root / "apk_dyn_src"
        dyn_src.mkdir()
        for name in (
            "calendar_bg.png", "clock_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png",
            "clock_second.png", "weather_sunny.png", "weather_rain.png",
            "weather_night_clear.png", "weather_night_cloudy.png",
        ):
            (dyn_src / name).write_bytes(_make_png((90, 150, 230, 255), size=128))
        (dyn_src / "meta.json").write_text(
            '{"calendarDateColor":"#112233","weatherTextColor":"#2C2623","weatherPillFill":"#F7FDF8EE"}',
            encoding="utf-8",
        )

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
        cal_xml = (res_dir / "raw/calendar.xml").read_text(encoding="utf-8")
        clk_xml = (res_dir / "raw/clock.xml").read_text(encoding="utf-8")
        w_xml = (res_dir / "raw/weather.xml").read_text(encoding="utf-8")
        self.assertIn("#FF112233", cal_xml)
        self.assertIn('key="second_hand"', clk_xml)
        self.assertIn('res="ic_dynamic_clock_second_hand"', clk_xml)
        self.assertIn('alignX="center" alignY="center" offsetX="0dp"', w_xml)
        self.assertIn("#FFFFFFFF", w_xml)
        self.assertIn('value="1020" res="ic_dynamic_weather_night_clear"', w_xml)
        self.assertIn('value="1021" res="ic_dynamic_weather_night_cloudy"', w_xml)
        self.assertIn('res="ic_dynamic_weather_rain"', w_xml)
        self.assertIn('res="ic_dynamic_weather_sunny"', w_xml)
        for stem in (
            "ic_dynamic_calendar", "ic_dynamic_clock_background", "ic_dynamic_clock_hour_hand",
            "ic_dynamic_clock_minute_hand", "ic_dynamic_clock_second_hand",
            "ic_dynamic_weather_sunny", "ic_dynamic_weather_rain",
            "ic_dynamic_weather_night_clear", "ic_dynamic_weather_night_cloudy",
        ):
            p = res_dir / "drawable-xxhdpi" / f"{stem}.png"
            self.assertTrue(p.is_file())
            with Image.open(p) as im:
                self.assertEqual(im.size, (192, 192))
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
                "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
                "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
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

        for fmt_name, exp in (("mtz", 4), ("hwt", 5), ("hnt", 4), ("itz", 3), ("theme", 3)):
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
                    cal_manifest = zf.read("icons/dynamic_icon/com.bbk.calendar/manifest.xml")
                    self.assertIn(b"<dateimage>true</dateimage>", cal_manifest)
                    self.assertIn(b"<weektextsize>0</weektextsize>", cal_manifest)
                    self.assertIn(b"<weektopoffset>-300</weektopoffset>", cal_manifest)

    def test_full_theme_export_all_vendors_and_audit_negatives(self):
        theme_meta = (
            '{"schemaVersion":1,"style":"toast","displayName":"吐司拟物主题",'
            '"palette":{"accent":"#C86432","qsActiveBg":"#C86432","folderBgLight":"#CCFAF3E8"},'
            '"lockscreen":{"clockColor":"#FFF8EE","dateColor":"#E8D9C5","unlockHint":"上滑解锁","styleVariant":"skeuo"},'
            '"launcher":{"folderCornerRadius":22,"indicatorActive":"#C86432"}}'
        ).encode("utf-8")
        full_apk = self.root / "full_theme.apk"
        wall_buf = BytesIO()
        Image.new("RGB", (320, 640), (242, 232, 218)).save(wall_buf, "WEBP", quality=80)
        wall_webp = wall_buf.getvalue()
        land_buf = BytesIO()
        Image.new("RGB", (640, 400), (238, 226, 210)).save(land_buf, "WEBP", quality=80)
        land_webp = land_buf.getvalue()
        ui_png = _make_png((200, 100, 50, 220), size=96)
        with ZipFile(self.apk, "r") as src, ZipFile(full_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            dst.writestr("assets/theme/theme.json", theme_meta)
            dst.writestr("assets/theme/wallpaper_home_light.webp", wall_webp)
            dst.writestr("assets/theme/wallpaper_home_dark.webp", wall_webp)
            dst.writestr("assets/theme/wallpaper_lock.webp", wall_webp)
            dst.writestr("assets/theme/wallpaper_land.webp", land_webp)
            for name in (
                "folder_bg.png", "folder_bg_dark.png", "indicator_active.png", "indicator_inactive.png",
                "qs_tile_on.png", "qs_tile_off.png", "qs_tile_off_dark.png", "status_battery_frame.png",
                "lock_clock_frame.png", "lock_badge.png", "dial_btn.png", "dial_btn_dark.png", "dial_call.png",
                "mms_bubble_out.png", "mms_bubble_in.png",
                *(f"status_wifi_{i}.png" for i in range(5)),
                *(f"status_signal_{i}.png" for i in range(5)),
            ):
                dst.writestr(f"assets/theme/{name}", ui_png)
            for kind in ("wifi", "bt", "display", "sound", "battery", "storage", "security", "about"):
                dst.writestr(f"assets/theme/settings/{kind}.png", ui_png)
            for name in (
                "calendar_bg.png", "clock_dial.png", "clock_hour.png", "clock_minute.png",
                "weather_bg.png", "weather_sunny.png", "weather_cloudy.png", "weather_overcast.png",
                "weather_fog.png", "weather_rain.png", "weather_thunder.png", "weather_snow.png",
            ):
                dst.writestr(f"assets/dynamic/{name}", ui_png)
            dst.writestr("assets/dynamic/meta.json", b'{"calendarDateColor":"#262320","calendarWeekdayColor":"#D93829"}')

        for fmt_name, exp_min in (("itz", 11), ("hwt", 6), ("hnt", 11), ("mtz", 11), ("theme", 9)):
            out = self.root / f"toast_full_test.{fmt_name}"
            subprocess.run(
                [sys.executable, str(EXPORT_SCRIPT), str(full_apk), str(out),
                 "--title", "吐司完整测试", "--author", "Brhiza", "--version", "1.12.9",
                 "--full-theme", "--dynamic-icons"],
                check=True, capture_output=True, text=True,
            )
            rep = audit_theme(out)
            self.assertTrue(rep["ok"], f"{fmt_name} full errors: {rep['errors']}")
            self.assertEqual(rep["warnings"], [], f"{fmt_name} full warnings: {rep['warnings']}")
            self.assertGreaterEqual(rep["metrics"]["full_theme_modules"], exp_min, f"{fmt_name} modules low")
            if fmt_name == "itz":
                self.assertEqual(rep["metrics"]["binary_nptc"], 0)
                self.assertEqual(rep["metrics"]["sw360dp_nptc"], 0)
                with ZipFile(out) as zf:
                    names = set(zf.namelist())
                    for req in ("lockscreen", "vivo", "com.android.systemui", "com.vivo.systemuiplugin", "com.bbk.launcher2",
                                "com.android.settings", "com.android.dialer", "com.android.contacts",
                                "com.android.incallui", "com.android.mms", "com.android.filemanager",
                                "com.vivo.widget.gallery", "com.vivo.originui.aar", "com.vivo.originui", "originui",
                                "com.vivo.wallet", "com.android.bbkcalculator", "com.vivo.weather",
                                "com.android.packageinstaller", "launcher/app_group_info.xml", "framework-res"):
                        self.assertIn(req, names)
                    with ZipFile(BytesIO(zf.read("lockscreen"))) as lsz:
                        self.assertEqual([n for n in lsz.namelist() if not n.endswith("/")], ["lockscreen.itz"])
                        self.assertEqual(lsz.getinfo("lockscreen.itz").compress_type, ZIP_DEFLATED)
                        with ZipFile(BytesIO(lsz.read("lockscreen.itz"))) as li:
                            self.assertIn("lockscreen/1720772889149.zip", li.namelist())
                            self.assertIn("preview/preview_lockscreen_0.jpg", li.namelist())
                            self.assertIn("preview/preview_lockscreen_1.jpg", li.namelist())
                            dxml = li.read("description.xml").decode("utf-8")
                            self.assertIn("<![CDATA[-12]]>", dxml)
                            self.assertIn("<![CDATA[1720772889149]]>", dxml)
                            self.assertEqual(li.getinfo("lockscreen/1720772889149.zip").compress_type, ZIP_DEFLATED)
                            with ZipFile(BytesIO(li.read("lockscreen/1720772889149.zip"))) as lin:
                                vxml = lin.read("manifest.xml").decode("utf-8")
                                self.assertIn("clock_mode", vxml)
                                self.assertIn("max(#screen_height,2400)", vxml)
                                self.assertIn('cornerRadius="3,3"', vxml)
                                self.assertIn("正在充电", vxml)
                                self.assertIn("min(max(#battery_level,0),100)*4.8", vxml)
                                self.assertNotIn("#FFD4A259", vxml)
                                self.assertNotIn("#FFE8C280", vxml)
                    with ZipFile(BytesIO(zf.read("com.android.systemui"))) as sz:
                        self.assertIn(b"<vivo_theme_values>", sz.read("theme_values.xml"))
                        self.assertIn("vivo_battery_20_19_color.png", sz.namelist())
                        self.assertIn("vivo_battery_charge_20_00_white.png", sz.namelist())
                # Verify OS 4/5 dual-track compatibility mode also passes audit.
                out45 = self.root / "toast_full_os45.itz"
                subprocess.run(
                    [sys.executable, str(EXPORT_SCRIPT), str(full_apk), str(out45),
                     "--title", "吐司OS45测试", "--author", "Brhiza", "--version", "1.12.9",
                     "--full-theme", "--dynamic-icons", "--vivo-os", "os4-5"],
                    check=True, capture_output=True, text=True,
                )
                rep45 = audit_theme(out45)
                self.assertTrue(rep45["ok"], f"os4-5 errors: {rep45['errors']}")
                self.assertEqual(rep45["metrics"]["binary_nptc"], 0)
                self.assertGreater(rep45["metrics"]["sw360dp_nptc"], 0)
            if fmt_name == "hnt":
                with ZipFile(out) as zf:
                    self.assertIn("com.hihonor.contacts", zf.namelist())
                    self.assertIn("com.hihonor.mms", zf.namelist())
                    self.assertIn("com.android.incallui", zf.namelist())
                    self.assertIn("com.hihonor.filemanager", zf.namelist())
                    self.assertIn("com.hihonor.deskclock", zf.namelist())
                    self.assertIn("com.hihonor.calendar", zf.namelist())
                    self.assertIn("com.hihonor.notepad", zf.namelist())
                    self.assertIn("com.android.systemui.notification", zf.namelist())
                    self.assertIn(b'dynamicPath="lockscreen"', zf.read("unlock/theme.xml"))
                    self.assertIn(b"clock_mode", zf.read("unlock/lockscreen/manifest.xml"))
                    self.assertIn(b"#battery_level", zf.read("unlock/lockscreen/manifest.xml"))
                    self.assertNotIn("com.android.settings", zf.namelist())
                    self.assertNotIn("com.android.phone", zf.namelist())
                    self.assertEqual(ET.fromstring(zf.read("unlock/theme.xml")).tag, "HnTheme")
                    self.assertNotIn("unlock/lock_clock_frame.png", zf.namelist())
                    with ZipFile(BytesIO(zf.read("com.hihonor.notepad"))) as npz:
                        self.assertEqual(len(ET.fromstring(npz.read("theme.xml")).findall("color")), 15)
                    with ZipFile(BytesIO(zf.read("com.android.systemui.notification"))) as nfz:
                        self.assertIn(b"hnnotification_center_theme_color", nfz.read("theme.xml"))
                    with ZipFile(BytesIO(zf.read("com.hihonor.android.launcher"))) as lz:
                        self.assertIn(b"calendar_dynamic_date", lz.read("theme.xml"))
                        self.assertEqual(ET.fromstring(lz.read("theme.xml")).tag, "resources")
                    with ZipFile(BytesIO(zf.read("com.android.systemui"))) as stz:
                        self.assertIn("res/drawable-night-xxhdpi/volume_popup.9.png", stz.namelist())
            if fmt_name == "hwt":
                with ZipFile(out) as zf:
                    self.assertIn("framework-res-hwext", zf.namelist())
                    self.assertIn("com.android.contacts", zf.namelist())
                    self.assertIn("com.android.incallui", zf.namelist())
                    self.assertNotIn("com.huawei.contacts", zf.namelist())
                    self.assertNotIn("com.android.settings", zf.namelist())
                    self.assertNotIn("com.android.phone", zf.namelist())
                    self.assertEqual(ET.fromstring(zf.read("unlock/theme.xml")).tag, "HWTheme")
                    self.assertIn(b'dynamicPath="lockscreen"', zf.read("unlock/theme.xml"))
                    self.assertIn(b"clock_mode", zf.read("unlock/lockscreen/manifest.xml"))
                    self.assertNotIn("unlock/lock_clock_frame.png", zf.namelist())
            if fmt_name == "mtz":
                with ZipFile(out) as zf:
                    self.assertIn("miui.systemui.plugin", zf.namelist())
                    self.assertIn("com.miui.securitycenter", zf.namelist())
                    self.assertIn("framework-res", zf.namelist())
                    self.assertIn("framework-miui-res", zf.namelist())
                    with Image.open(BytesIO(zf.read("wallpaper/default_wallpaper.jpg"))) as im:
                        self.assertEqual(im.size, (1440, 3200))
                    with ZipFile(BytesIO(zf.read("lockscreen"))) as lsz:
                        mlxml = lsz.read("advance/manifest.xml")
                        self.assertIn(b"#screen_height", mlxml)
                        self.assertIn(b"clock_mode", mlxml)
                        self.assertIn(b"#battery_level", mlxml)
                    with ZipFile(BytesIO(zf.read("clock_2x4"))) as csz:
                        self.assertIn(b"widget_mode", csz.read("advance/manifest.xml"))
                    with ZipFile(BytesIO(zf.read("com.android.systemui"))) as sz:
                        self.assertIn(b'template="LightTemplate"', sz.read("theme_values.xml"))
                        self.assertIn("nightmode/res/drawable-xxhdpi/notification_heads_up_transparent_bg.9.png", sz.namelist())
            if fmt_name == "theme":
                with ZipFile(out) as zf:
                    self.assertIn("assets", zf.namelist())
                    self.assertIn("com.android.launcher", zf.namelist())
                    self.assertIn("com.android.incallui", zf.namelist())
                    self.assertIn("com.coloros.alarmclock", zf.namelist())
                    self.assertNotIn("com.oppo.launcher", zf.namelist())
                    self.assertNotIn("framework-res", zf.namelist())
                    with ZipFile(BytesIO(zf.read("lockscreen"))) as lsz:
                        for rm in ("advance/manifest.xml", "advance/19x9/manifest.xml", "advance/20x9/manifest.xml", "advance/11x5/manifest.xml"):
                            self.assertIn(rm, lsz.namelist())
                            rxml = lsz.read(rm)
                            self.assertIn(b"clock_mode", rxml)
                            self.assertIn(b"#battery_level", rxml)
                    with Image.open(BytesIO(zf.read("picture/res/drawable-xxhdpi/preview_menu.png"))) as im:
                        self.assertEqual(im.size, (1080, 2400))

        # Audit negative: broken XML inside nested module ZIP.
        bad_mod = self.root / "bad_mod.mtz"
        def break_mod(entries):
            out = []
            for i, d in entries:
                if i.filename == "com.android.systemui":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            payload = b"<broken" if ii.filename == "theme_values.xml" else zin.read(ii.filename)
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, payload)
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.root / "toast_full_test.mtz", bad_mod, break_mod)
        self.assertFalse(audit_theme(bad_mod)["ok"])

        # Audit negative: uncompiled .9.png (missing npTc) inside non-ITZ nested module ZIP.
        bad_nptc = self.root / "bad_nptc.hwt"
        def add_uncompiled_nine(entries):
            out = []
            for i, d in entries:
                if i.filename == "com.android.systemui":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, zin.read(ii.filename))
                        fi = ZipInfo("res/drawable-xxhdpi/uncompiled.9.png")
                        fi.create_system = 0
                        fi.external_attr = 0x20
                        zout.writestr(fi, b"\x89PNG\r\n\x1a\nxxxxIEND")
                    d = buf.getvalue()
                out.append((i, d))
            return out
        _rewrite_zip(self.root / "toast_full_test.hwt", bad_nptc, add_uncompiled_nine)
        self.assertTrue(any("npTc" in e for e in audit_theme(bad_nptc)["errors"]))

        # Audit negative: ColorOS missing declared package in packageInfo.
        bad_pkg = self.root / "bad_pkg.theme"
        _rewrite_zip(
            self.root / "toast_full_test.theme",
            bad_pkg,
            lambda entries: [
                (i, d.replace(b'<package name="com.coloros.alarmclock" version="001" />', b"") if i.filename == "themeInfo.xml" else d)
                for i, d in entries
            ],
        )
        self.assertTrue(any("com.coloros.alarmclock" in e for e in audit_theme(bad_pkg)["errors"]))

    def test_installed_packages_filter_keeps_only_installed_and_aliases(self):
        ext_apk = self.root / "installed_filter.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(ext_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                if item.filename == "assets/appfilter.xml":
                    xml_txt = src.read(item.filename).decode("utf-8").replace(
                        "</resources>",
                        '  <item component="ComponentInfo{com.ss.android.ugc.aweme/com.ss.android.ugc.aweme.main.MainActivity}" drawable="market" />\n'
                        '  <item component="ComponentInfo{com.xingin.xhs/com.xingin.xhs.index.v2.IndexActivityV2}" drawable="gallery" />\n'
                        '  <item component="ComponentInfo{com.uninstalled.filler/com.uninstalled.filler.Main}" drawable="calc" />\n'
                        "</resources>",
                    )
                    dst.writestr(item, xml_txt.encode("utf-8"))
                else:
                    dst.writestr(item, src.read(item.filename))
        pkg_file = self.root / "installed.txt"
        pkg_file.write_text(
            "package:com.ss.android.ugc.aweme\n"
            "package:com.xingin.xhs\n"
            "package:com.android.bbkcalculator\n",
            encoding="utf-8",
        )
        out = self.root / "installed_only.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(ext_apk), str(out),
             "--title", "仅本机测试", "--author", "Brhiza", "--version", "1.12.9",
             "--installed-packages", str(pkg_file)],
            check=True, capture_output=True, text=True,
        )
        rep = audit_theme(out)
        self.assertTrue(rep["ok"], f"installed_only errors: {rep['errors']}")
        self.assertEqual(rep["warnings"], [], f"installed_only warnings: {rep['warnings']}")
        with ZipFile(out) as zf:
            icons = {n for n in zf.namelist() if n.startswith("icons/") and n.endswith(".png")}
            self.assertIn("icons/com.ss.android.ugc.aweme.png", icons)
            self.assertIn("icons/com.xingin.xhs.png", icons)
            self.assertIn("icons/com.android.bbkcalculator.png", icons)
            self.assertIn("icons/com.bbk.calculator.png", icons)
            self.assertNotIn("icons/com.uninstalled.filler.png", icons)
            self.assertNotIn("icons/com.miui.gallery.png", icons)
            self.assertNotIn("icons/com.huawei.browser.png", icons)

    def test_v9_no_cc_switch_overrides_and_battery_20_colors(self):
        webp_anim = _make_webp((200, 90, 40, 255), size=48)
        png_off = _make_png((74, 63, 53, 255), size=48)
        png_vol = _make_png((10, 20, 30, 255), size=48)
        png_music_bg = _make_png((245, 232, 215, 255), size=48)
        png_footer_vol = _make_png((235, 222, 205, 255), size=48)
        png_power = _make_png((200, 100, 50, 255), size=48)
        theme_meta = (
            '{"schemaVersion":1,"style":"toast","displayName":"吐司拟物主题",'
            '"palette":{"accent":"#C86432","qsActiveBg":"#C86432","folderBgLight":"#CCFAF3E8"},'
            '"lockscreen":{"clockColor":"#FFF8EE","dateColor":"#E8D9C5","unlockHint":"上滑解锁","styleVariant":"skeuo"},'
            '"launcher":{"folderCornerRadius":22,"indicatorActive":"#C86432"}}'
        ).encode("utf-8")
        wall_buf = BytesIO()
        Image.new("RGB", (320, 640), (242, 232, 218)).save(wall_buf, "WEBP", quality=80)
        land_buf = BytesIO()
        Image.new("RGB", (640, 400), (238, 226, 210)).save(land_buf, "WEBP", quality=80)
        v9_apk = self.root / "v9_full.apk"
        with ZipFile(self.apk, "r") as src, ZipFile(v9_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            dst.writestr("assets/theme/theme.json", theme_meta)
            dst.writestr("assets/theme/wallpaper_home_light.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_home_dark.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_lock.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_land.webp", land_buf.getvalue())
            # Legacy qs/cc/focus files must be completely ignored by v9.0 engine.
            dst.writestr("assets/theme/qs/qs_wifi_on.webp", webp_anim)
            dst.writestr("assets/theme/qs/qs_wifi_off.png", png_off)
            dst.writestr("assets/theme/qs/qs_monster_off.png", png_off)
            dst.writestr("assets/theme/focus/sleep_on.webp", webp_anim)
            dst.writestr("assets/theme/focus/sleep_off.png", png_off)
            dst.writestr("assets/theme/cc/cc_setting.png", png_off)
            dst.writestr("assets/theme/cc/cc_music_play.png", png_off)
            dst.writestr("assets/theme/cc/cc_volume_speaker.png", png_off)
            dst.writestr("assets/theme/cc/cc_focus_guide.png", png_off)
            # Kept v9.0 assets
            dst.writestr("assets/theme/qs_music_tile_bg.png", png_music_bg)
            dst.writestr("assets/theme/footer_volume_bg.png", png_footer_vol)
            dst.writestr("assets/theme/vol/vol_media_light.png", png_vol)
            dst.writestr("assets/theme/vol/vol_media_mute_light.png", png_vol)
            for pk in ("reboot", "shutdown", "sos", "update"):
                dst.writestr(f"assets/theme/power/{pk}.png", png_power)

        out = self.root / "toast_v9.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(v9_apk), str(out),
             "--title", "V90测试", "--author", "Brhiza", "--version", "1.12.9", "--full-theme"],
            check=True, capture_output=True, text=True,
        )
        rep = audit_theme(out)
        self.assertTrue(rep["ok"], f"v9 errors: {rep['errors']}")
        self.assertEqual(rep["warnings"], [], f"v9 warnings: {rep['warnings']}")
        forbidden_prefixes = (
            "vivo_super_qs_", "vivo_quick_settings_", "vivo_qs_focus_mode_", "qs_control_center_music_icon_",
        )
        with ZipFile(out) as zf:
            with ZipFile(BytesIO(zf.read("com.vivo.systemuiplugin"))) as pz:
                for fn in pz.namelist():
                    self.assertFalse(fn.startswith(forbidden_prefixes), f"forbidden plugin entry: {fn}")
                self.assertEqual(pz.read("control_center_music_qs_tile_bg.png"), png_music_bg)
                self.assertEqual(pz.read("vivo_footer_volume_bg.png"), png_footer_vol)
                self.assertEqual(pz.read("vivo_volume_ic_audio_vol.png"), png_vol)
                for pw_fn in ("vivo_reboot_image.png", "vivo_shutdown_image.png", "vivo_shutdown_sos_button.png", "vivo_shutdown_dialog_update.png"):
                    self.assertEqual(pz.read(pw_fn), png_power)
                tv_xml = pz.read("theme_values.xml").decode("utf-8")
                self.assertIn("vivo_qs_battery_default_color", tv_xml)
                self.assertIn("vivo_qs_battery_click_color", tv_xml)
                self.assertIn("vivo_qs_battery_black_thme_fill_color", tv_xml)
                self.assertIn("vivo_qs_battery_spring_thme_fill_active_color", tv_xml)
                self.assertIn('name="vivo_qs_battery_default_theme_fill_color">#FF8C4E2B</color>', tv_xml)
            with ZipFile(BytesIO(zf.read("com.android.systemui"))) as sz:
                self.assertEqual(sz.read("vivo_volume_ic_audio_vol.png"), png_vol)
                for fn in sz.namelist():
                    self.assertFalse(fn.startswith("vivo_qs_focus_mode_"), f"forbidden sysui entry: {fn}")

        # Audit negative: injecting any forbidden CC switch/focus/music-btn override or dropping a battery key must fail.
        bad_v9 = self.root / "bad_v9_cc.itz"
        def poison_v9(entries):
            out_entries = []
            for i, d in entries:
                if i.filename == "com.vivo.systemuiplugin":
                    buf = BytesIO()
                    with ZipFile(BytesIO(d)) as zin, ZipFile(buf, "w") as zout:
                        for ii in zin.infolist():
                            payload = zin.read(ii.filename)
                            if ii.filename == "theme_values.xml":
                                payload = payload.replace(b"vivo_qs_battery_default_color", b"removed_key")
                            zi = ZipInfo(ii.filename, date_time=ii.date_time)
                            zi.create_system = ii.create_system
                            zi.compress_type = ii.compress_type
                            zi.external_attr = ii.external_attr
                            zi.flag_bits = ii.flag_bits
                            zout.writestr(zi, payload)
                        for bad_fn, bad_payload in (
                            ("vivo_super_qs_wifi_on.png", png_off),
                            ("vivo_super_qs_bt_on.webp", webp_anim),
                            ("vivo_quick_settings_fm_guide_active.png", png_off),
                            ("vivo_qs_focus_mode_sleep_on.png", png_off),
                            ("qs_control_center_music_icon_play.png", png_off),
                        ):
                            zi = ZipInfo(bad_fn)
                            zi.create_system = 0
                            zi.external_attr = 0x20
                            zout.writestr(zi, bad_payload)
                    d = buf.getvalue()
                out_entries.append((i, d))
            return out_entries
        _rewrite_zip(out, bad_v9, poison_v9)
        bad_errs = audit_theme(bad_v9)["errors"]
        self.assertTrue(any("vivo_super_qs_wifi_on.png" in e for e in bad_errs))
        self.assertTrue(any("vivo_super_qs_bt_on.webp" in e for e in bad_errs))
        self.assertTrue(any("vivo_quick_settings_fm_guide_active.png" in e for e in bad_errs))
        self.assertTrue(any("vivo_qs_focus_mode_sleep_on.png" in e for e in bad_errs))
        self.assertTrue(any("qs_control_center_music_icon_play.png" in e for e in bad_errs))
        self.assertTrue(any("省电模式电池配色键" in e for e in bad_errs))

        # Verify derived palette for non-toast/sugar/voxel style (e.g. liuli).
        liuli_apk = self.root / "v9_liuli.apk"
        liuli_meta = (
            '{"schemaVersion":1,"style":"liuli","displayName":"吐司琉璃主题",'
            '"palette":{"accent":"#2E86AB","accentSecondary":"#1B5E7A",'
            '"surfaceLight":"#F0F7FA","surfaceCardLight":"#FFFFFF","textPrimaryDark":"#EAF6FA"}}'
        ).encode("utf-8")
        with ZipFile(self.apk, "r") as src, ZipFile(liuli_apk, "w", compression=ZIP_DEFLATED) as dst:
            for item in src.infolist():
                dst.writestr(item, src.read(item.filename))
            dst.writestr("assets/theme/theme.json", liuli_meta)
            dst.writestr("assets/theme/wallpaper_home_light.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_home_dark.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_lock.webp", wall_buf.getvalue())
            dst.writestr("assets/theme/wallpaper_land.webp", land_buf.getvalue())
        liuli_out = self.root / "liuli_v9.itz"
        subprocess.run(
            [sys.executable, str(EXPORT_SCRIPT), str(liuli_apk), str(liuli_out),
             "--title", "Liuli90", "--author", "Brhiza", "--version", "1.0.0", "--full-theme"],
            check=True, capture_output=True, text=True,
        )
        self.assertTrue(audit_theme(liuli_out)["ok"])
        with ZipFile(liuli_out) as zf, ZipFile(BytesIO(zf.read("com.vivo.systemuiplugin"))) as pz:
            xml = pz.read("theme_values.xml").decode("utf-8")
            self.assertIn('name="vivo_qs_battery_black_thme_fill_color">#FFA8CFDE</color>', xml)
            self.assertIn('name="vivo_qs_battery_merge_dark_fill_color">#FFB5D7E4</color>', xml)


if __name__ == "__main__":
    unittest.main()
