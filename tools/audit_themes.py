#!/usr/bin/env python3
"""独立跨厂商主题包体检工具（对标 HomeTint、VFont、originos-itz-theme-studio、android-theme-tool、miui-perfect-icons）。

只使用 Python 标准库（若已安装 Pillow，额外检查关键图片尺寸与格式）；既可作为命令行工具批量体检，
也可被测试脚本直接导入调用 ``audit_theme()``。
"""
from __future__ import annotations

import argparse
from io import BytesIO
import json
from pathlib import Path
import re
import struct
import sys
import xml.etree.ElementTree as ET
from zipfile import BadZipFile, ZIP_STORED, ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "framework"))
from theme_vendors import REQUIRED_FILES, VENDORS, format_max_bytes

try:
    from PIL import Image
except ImportError:  # pragma: no cover
    Image = None

MIB = 1024 * 1024
EDITOR_VERSION_RE = re.compile(r"[0-9]{4,6}")
ASCII_STEM_RE = re.compile(r"[A-Za-z0-9_ ]+")
DIGITS_9_RE = re.compile(r"[1-9][0-9]{8}")
COLOR_SKIP_EXACT = {"themeInfo.xml", "themeinfo.xml"}
COLOR_SKIP_PREFIX = ("picture/", "previews/", "descriptions/", "resources/")
COLOR_VER_RE = re.compile(r"^(.*)_(\d{2,3})$")

HYPEROS_ALIASES = tuple(tuple(p) for p in VENDORS["hyperos"]["aliases"])
HUAWEI_HONOR_ALIASES = tuple(tuple(p) for p in VENDORS["huawei_honor"]["aliases"])
VIVO_ALIASES = tuple(tuple(p) for p in VENDORS["vivo"]["aliases"])
COLOROS_ALIASES = tuple(tuple(p) for p in VENDORS["coloros"]["aliases"])

FORMAT_MAX_BYTES = format_max_bytes()
HWT_HNT_REQUIRED = REQUIRED_FILES["hwt_hnt"]
MTZ_REQUIRED = REQUIRED_FILES["mtz"]
ITZ_REQUIRED = REQUIRED_FILES["itz"]
COLOR_REQUIRED = REQUIRED_FILES["color"]
MAGISK_REQUIRED = REQUIRED_FILES["magisk"]


def detect_format(path: Path, explicit: str | None = None) -> str:
    if explicit:
        fmt = explicit.lower().lstrip(".")
        if fmt not in FORMAT_MAX_BYTES:
            raise ValueError(f"不支持的主题格式：{explicit}")
        return fmt
    lower_name = path.name.lower()
    if lower_name.endswith("magisk.zip"):
        return "magisk"
    suffix = path.suffix.lower().lstrip(".")
    if suffix in ("itz", "mtz", "hwt", "hnt", "theme"):
        return suffix
    with ZipFile(path) as zf:
        names = set(zf.namelist())
    if "module.prop" in names and "customize.sh" in names:
        return "magisk"
    if "themeInfo.xml" in names:
        return "theme"
    if "com.miui.home" in names:
        return "mtz"
    if "launcher/iconsize.xml" in names:
        return "itz"
    if "description.xml" in names:
        with ZipFile(path) as zf:
            text = zf.read("description.xml").decode("utf-8", errors="ignore")
        if "<HnTheme" in text:
            return "hnt"
        if "<HwTheme" in text:
            return "hwt"
        if "miuiAdapterVersion" in text or "uiVersion" in text:
            return "mtz"
        return "itz"
    raise ValueError(f"无法自动识别主题格式：{path.name}，请通过 --format 指定")


def _check_safe_path(name: str, is_dir: bool) -> str | None:
    if not name or name.startswith("/") or "\\" in name or ":" in name:
        return "路径非法（空路径、绝对路径或含反斜杠/冒号）"
    if any(ord(ch) < 32 or ord(ch) == 127 for ch in name):
        return "路径包含控制字符"
    trimmed = name[:-1] if is_dir else name
    if not trimmed:
        return "目录路径为空"
    parts = trimmed.split("/")
    if any(p in ("", ".", "..") for p in parts):
        return "路径包含空段或越界段（. / ..）"
    return None


def _check_zip_container(zf: ZipFile, label: str, errors: list[str]) -> list[str]:
    bad_crc = zf.testzip()
    if bad_crc is not None:
        errors.append(f"[{label}] ZIP CRC 校验失败：{bad_crc}")
    infos = zf.infolist()
    names = {info.filename for info in infos}
    seen_lower: set[str] = set()
    for info in infos:
        name = info.filename
        is_dir = info.is_dir()
        path_err = _check_safe_path(name, is_dir)
        if path_err:
            errors.append(f"[{label}] {path_err}：{name}")
            continue
        if (info.flag_bits & 0x08) != 0:
            errors.append(f"[{label}] 包含 Data Descriptor 标志（bit 3）：{name}")
        if info.create_system != 0:
            errors.append(f"[{label}] 非 DOS/FAT 来源（create_system={info.create_system}）：{name}")
        if zf.fp is not None:
            try:
                pos = zf.fp.tell()
                zf.fp.seek(info.header_offset)
                lfh = zf.fp.read(30)
                zf.fp.seek(pos)
                if len(lfh) == 30 and lfh[:4] == b"PK\x03\x04":
                    lfh_flags, lfh_method, lfh_crc, lfh_csize, lfh_size = struct.unpack(
                        "<HHIII", lfh[6:10] + lfh[14:26]
                    )
                    if (lfh_flags & 0x08) != 0:
                        errors.append(f"[{label}] LFH 包含 Data Descriptor 标志（bit 3）：{name}")
                    if (lfh_flags != info.flag_bits or lfh_method != info.compress_type
                            or lfh_crc != info.CRC or lfh_csize != info.compress_size
                            or lfh_size != info.file_size):
                        errors.append(f"[{label}] LFH 与中央目录头不一致：{name}")
            except OSError:
                pass
        expected_attr = 0x10 if is_dir else 0x20
        if info.external_attr != expected_attr:
            errors.append(f"[{label}] DOS 属性异常（{info.external_attr:#x} != {expected_attr:#x}）：{name}")
        if is_dir:
            if info.compress_type != ZIP_STORED or info.file_size != 0:
                errors.append(f"[{label}] 目录项须为 STORED 且大小为 0：{name}")
        elif info.file_size > 0 and (info.CRC == 0 or info.compress_size == 0):
            errors.append(f"[{label}] 非空文件缺少有效 CRC 或压缩大小：{name}")
        low = name if label.endswith(":com.vivo.card") else name.lower()
        if low in seen_lower:
            errors.append(f"[{label}] 存在大小写重名条目：{name}")
        seen_lower.add(low)
        trimmed = name.rstrip("/")
        if "/" in trimmed:
            parts = trimmed.split("/")[:-1]
            acc = ""
            for part in parts:
                acc += part + "/"
                if acc not in names:
                    errors.append(f"[{label}] 缺少显式父目录项：{acc}（针对 {name}）")
    return [i.filename for i in infos]


def _parse_xml(zf: ZipFile, name: str, label: str, errors: list[str]) -> ET.Element | None:
    try:
        raw = zf.read(name)
    except KeyError:
        errors.append(f"[{label}] 缺少 XML 文件：{name}")
        return None
    try:
        return ET.fromstring(raw)
    except ET.ParseError as exc:
        errors.append(f"[{label}] XML 解析失败（{name}）：{exc}")
        return None


def _open_nested(outer: ZipFile, name: str, label: str, errors: list[str]) -> ZipFile | None:
    if name not in outer.namelist():
        errors.append(f"[{label}] 缺少内嵌模块 ZIP：{name}")
        return None
    raw = outer.read(name)
    try:
        zf = ZipFile(BytesIO(raw))
    except BadZipFile as exc:
        errors.append(f"[{label}] 内嵌模块不是有效 ZIP（{name}）：{exc}")
        return None
    # 最小 22 字节空 ZIP 不包含任何条目，跳过 create_system 等条目检查，仅校验完整性。
    if zf.infolist():
        _check_zip_container(zf, f"{label}:{name}", errors)
    else:
        bad = zf.testzip()
        if bad is not None:
            errors.append(f"[{label}:{name}] ZIP CRC 校验失败：{bad}")
    return zf


def _png_size(raw: bytes) -> tuple[int, int] | None:
    if len(raw) >= 24 and raw[:8] == b"\x89PNG\r\n\x1a\n" and raw[12:16] == b"IHDR":
        return struct.unpack(">II", raw[16:24])
    if Image is not None:
        with Image.open(BytesIO(raw)) as im:
            return im.size
    return None


def _check_image_size(zf: ZipFile, name: str, expected: tuple[int, int], label: str, warnings: list[str]):
    if Image is None or name not in zf.namelist():
        return
    try:
        with Image.open(BytesIO(zf.read(name))) as im:
            if im.size != expected:
                warnings.append(f"[{label}] {name} 尺寸为 {im.size[0]}×{im.size[1]}，建议 {expected[0]}×{expected[1]}")
    except Exception as exc:
        warnings.append(f"[{label}] 无法读取图片尺寸（{name}）：{exc}")


def _color_base_name(name: str) -> str:
    m = COLOR_VER_RE.match(name)
    return m.group(1) if m else name


def _audit_fancy_icons(zf: ZipFile, label: str, errors: list[str]) -> int:
    inames = zf.namelist()
    dirs = [n for n in inames if n.startswith("fancy_icons/") and n.endswith("/")]
    files = [n for n in inames if n.startswith("fancy_icons/") and not n.endswith("/")]
    if not dirs and not files:
        return 0
    for d in dirs:
        if not any(f.startswith(d) for f in files):
            errors.append(f"[{label}] 禁止包含空的动态图标目录：{d}")
    groups = sorted({n.split("/")[1] for n in files if len(n.split("/")) >= 3})
    if "fancy_icons/" in dirs and not groups:
        errors.append(f"[{label}] 禁止包含空的 fancy_icons/ 目录")
    for grp in groups:
        prefix = f"fancy_icons/{grp}/"
        grp_files = [f for f in files if f.startswith(prefix)]
        pngs = [f for f in grp_files if f.endswith(".png")]
        if not pngs:
            errors.append(f"[{label}] 动态图标目录缺少 PNG 资源：{prefix}")
        manifest = prefix + "manifest.xml"
        if manifest not in grp_files:
            errors.append(f"[{label}] 动态图标目录缺少 manifest.xml：{prefix}")
        else:
            root = _parse_xml(zf, manifest, label, errors)
            if root is not None and root.tag != "Icon":
                errors.append(f"[{label}] 动态图标 manifest.xml 根节点须为 <Icon>：{manifest} -> <{root.tag}>")
    return len(groups)


def _audit_miui_dynamic_flag(icons: ZipFile, tc: ET.Element | None, label: str,
                             errors: list[str], metrics: dict):
    groups = _audit_fancy_icons(icons, label, errors)
    metrics["dynamic_icons"] = groups
    if tc is None:
        return
    use_dyn = None
    for cfg in tc.findall("Config"):
        if cfg.get("name") == "UseDynamicIcon":
            use_dyn = (cfg.get("value") or "").strip().lower()
            break
    if use_dyn is not None:
        expected = "true" if groups > 0 else "false"
        if use_dyn != expected:
            errors.append(f"[{label}] transform_config.xml UseDynamicIcon={use_dyn} 与 fancy_icons 组数 {groups} 不一致")


def _audit_hw_dynamic_icons(outer: ZipFile, icons: ZipFile, fmt: str, label: str,
                            errors: list[str], metrics: dict):
    inames = icons.namelist()
    dirs = [n for n in inames if n.startswith("dynamic_icons/") and n.endswith("/")]
    files = [n for n in inames if n.startswith("dynamic_icons/") and not n.endswith("/")]
    for d in dirs:
        if not any(f.startswith(d) for f in files):
            errors.append(f"[{label}:icons] 禁止包含空的动态图标目录：{d}")
    groups = sorted({n.split("/")[1] for n in files if len(n.split("/")) >= 3})
    metrics["dynamic_icons"] = len(groups)
    for f in files:
        if f.endswith(".png"):
            sz = _png_size(icons.read(f))
            if sz != (192, 192):
                errors.append(f"[{label}:icons] 动态图标 PNG 尺寸须为 192×192：{f} -> {sz}")
    launcher_name = "com.hihonor.android.launcher" if fmt == "hnt" else "com.huawei.android.launcher"
    if launcher_name in outer.namelist():
        lz = _open_nested(outer, launcher_name, label, errors)
        if lz is not None:
            with lz:
                expected_root = "resources" if fmt == "hnt" else "hwthemes"
                root = _parse_xml(lz, "theme.xml", f"{label}:{launcher_name}", errors)
                if root is not None and root.tag != expected_root:
                    errors.append(f"[{label}:{launcher_name}] theme.xml 根节点须为 <{expected_root}>，实际为 <{root.tag}>")
                if fmt == "hnt":
                    night = _parse_xml(lz, "night/theme.xml", f"{label}:{launcher_name}", errors)
                    if night is not None and night.tag != "resources":
                        errors.append(f"[{label}:{launcher_name}] night/theme.xml 根节点须为 <resources>，实际为 <{night.tag}>")


FULL_THEME_MODULE_NAMES = (
    "lockscreen",
    "clock_2x4",
    "com.android.systemui",
    "com.vivo.systemuiplugin",
    "com.android.settings",
    "com.android.contacts",
    "com.android.incallui",
    "com.android.mms",
    "com.android.phone",
    "com.android.dialer",
    "com.android.camera",
    "com.android.filemanager",
    "com.android.BBKClock",
    "com.android.bbkcalculator",
    "com.android.packageinstaller",
    "com.vivo.puresearch",
    "com.vivo.timerwidget",
    "com.vivo.dream.clock",
    "com.vivo.widget.calendar",
    "com.vivo.dream.music",
    "com.vivo.widget.cleanspeed",
    "com.vivo.countdownwidget",
    "com.vivo.devicepower",
    "com.vivo.widget.gallery",
    "com.vivo.card",
    "com.vivo.wallet",
    "com.vivo.weather",
    "com.vivo.originui.aar",
    "com.vivo.originui",
    "originui",
    "com.miui.home",
    "framework-miui-res",
    "framework-res-hwext",
    "framework-res-hnext",
    "com.huawei.android.launcher",
    "com.hihonor.android.launcher",
    "com.bbk.launcher2",
    "vivo",
    "com.oppo.launcher",
    "framework-res",
)


def _audit_nested_zip_contents(zf: ZipFile, label: str, errors: list[str], metrics: dict, depth: int = 0):
    mnames = zf.namelist()
    if not mnames:
        errors.append(f"[{label}] 完整主题模块 ZIP 为空")
        return
    for entry_name in mnames:
        if entry_name.endswith("/"):
            continue
        if entry_name.lower().endswith(".9.png") and b"npTc" in zf.read(entry_name):
            if entry_name.startswith("res/drawable-sw360dp-"):
                metrics["sw360dp_nptc"] = metrics.get("sw360dp_nptc", 0) + 1
            else:
                metrics["binary_nptc"] = metrics.get("binary_nptc", 0) + 1
                errors.append(f"[{label}] 检测到二进制 npTc 点九图（OriginOS 6/7 会拒载整包）：{entry_name}")
        if entry_name.endswith(".xml"):
            _parse_xml(zf, entry_name, label, errors)
        elif depth < 2 and entry_name.lower().endswith((".itz", ".zip")):
            sub = _open_nested(zf, entry_name, label, errors)
            if sub is not None:
                with sub:
                    _audit_nested_zip_contents(sub, f"{label}:{entry_name}", errors, metrics, depth + 1)


FORBIDDEN_CC_PLUGIN_PREFIXES = (
    "vivo_super_qs_",
    "vivo_quick_settings_",
    "vivo_qs_focus_mode_",
    "qs_control_center_music_icon_",
)

QS_BATTERY_COLOR_KEYS = frozenset({
    "vivo_qs_battery_default_color",
    "vivo_qs_battery_click_color",
    "vivo_qs_battery_default_theme_bg_color",
    "vivo_qs_battery_default_theme_fill_color",
    "vivo_qs_battery_default_theme_bg_active_color",
    "vivo_qs_battery_default_theme_fill_active_color",
    "vivo_qs_battery_black_theme_bg_color",
    "vivo_qs_battery_black_thme_fill_color",
    "vivo_qs_battery_black_theme_bg_active_color",
    "vivo_qs_battery_black_thme_fill_active_color",
    "vivo_qs_battery_spring_theme_bg_color",
    "vivo_qs_battery_spring_thme_fill_color",
    "vivo_qs_battery_spring_theme_bg_active_color",
    "vivo_qs_battery_spring_thme_fill_active_color",
    "vivo_qs_battery_merge_normal_bg_color",
    "vivo_qs_battery_merge_normal_fill_color",
    "vivo_qs_battery_merge_dark_bg_color",
    "vivo_qs_battery_merge_dark_fill_color",
    "vivo_qs_battery_merge_bg_active_color",
    "vivo_qs_battery_merge_fill_active_color",
})


def _audit_full_theme_modules(outer: ZipFile, names: list[str], fmt: str, label: str,
                              errors: list[str], metrics: dict):
    name_set = set(names)
    checked = 0
    for mod in FULL_THEME_MODULE_NAMES:
        if mod not in name_set:
            continue
        # Skip legacy empty com.miui.home shell in icon-only MTZ packages.
        if mod == "com.miui.home" and outer.getinfo(mod).file_size <= 22:
            continue
        mz = _open_nested(outer, mod, label, errors)
        if mz is None:
            continue
        with mz:
            _audit_nested_zip_contents(mz, f"{label}:{mod}", errors, metrics)
            if mod == "com.vivo.card":
                obf = [
                    n for n in mz.namelist()
                    if not n.endswith("/") and not n.startswith("bg_") and n.lower().endswith((".webp", ".png"))
                ]
                metrics["supercard_obf_count"] = len(obf)
            elif mod == "com.android.systemui":
                for fn in mz.namelist():
                    if fn.startswith("vivo_qs_focus_mode_"):
                        errors.append(f"[{label}:{mod}] v9.0 禁止注入专注模式图标覆盖：{fn}")
            elif mod == "com.vivo.systemuiplugin":
                imgs = [n for n in mz.namelist() if not n.endswith("/") and n.lower().endswith((".png", ".webp"))]
                metrics["cc_plugin_entries"] = len(imgs)
                for fn in imgs:
                    raw = mz.read(fn)
                    if not raw:
                        errors.append(f"[{label}:{mod}] 空图片资源：{fn}")
                    elif fn.startswith(FORBIDDEN_CC_PLUGIN_PREFIXES):
                        errors.append(f"[{label}:{mod}] v9.0 禁止注入控制栏开关/按钮覆盖图：{fn}")
                if "theme_values.xml" in mz.namelist():
                    tv_root = _parse_xml(mz, "theme_values.xml", f"{label}:{mod}", errors)
                    if tv_root is not None:
                        present_cols = {el.get("name") for el in tv_root.findall("color") if el.get("name")}
                        missing_bat = sorted(QS_BATTERY_COLOR_KEYS - present_cols)
                        if missing_bat:
                            errors.append(f"[{label}:{mod}] 缺少省电模式电池配色键：{missing_bat[:5]}")
            checked += 1
    if fmt == "itz" and "lockscreen/manifest.xml" in name_set:
        _parse_xml(outer, "lockscreen/manifest.xml", label, errors)
        checked += 1
    metrics["full_theme_modules"] = checked


def _audit_color(outer: ZipFile, names: list[str], label: str, device_color_editor: str | None,
                 errors: list[str], warnings: list[str], metrics: dict):
    root = _parse_xml(outer, "themeInfo.xml", label, errors)
    if root is None:
        return
    if root.tag not in ("OplusSmartPhoneThemeInfo", "OppoSmartPhoneThemeInfo"):
        errors.append(f"[{label}] themeInfo.xml 根节点非法：{root.tag}")
    editor = (root.findtext("EditorVersion") or "").strip()
    if not EDITOR_VERSION_RE.fullmatch(editor):
        errors.append(f"[{label}] EditorVersion 格式异常：{editor or '(空)'}")
    elif device_color_editor and editor != device_color_editor:
        errors.append(f"[{label}] EditorVersion 与目标设备不一致（主题 {editor} != 设备 {device_color_editor}）")
    if not (root.findtext("UUID") or "").strip():
        errors.append(f"[{label}] themeInfo.xml 缺少 UUID")

    declared = {}
    pkg_info = root.find("packageInfo")
    if pkg_info is None:
        errors.append(f"[{label}] themeInfo.xml 缺少 <packageInfo>")
    else:
        for node in pkg_info.findall("package"):
            mod = node.get("name")
            if mod:
                declared[mod] = node.get("version") or "001"
    files = [n for n in names if not n.endswith("/")]
    present_bases = {
        _color_base_name(n)
        for n in files
        if n not in COLOR_SKIP_EXACT and not n.startswith(COLOR_SKIP_PREFIX)
    }
    undeclared = sorted(present_bases - set(declared))
    ghost = sorted(set(declared) - present_bases)
    if undeclared:
        errors.append(f"[{label}] 存在未在 <packageInfo> 声明的模块：{', '.join(undeclared)}")
    if ghost:
        errors.append(f"[{label}] <packageInfo> 声明了不存在的幽灵模块：{', '.join(ghost)}")
    name_set = set(names)
    for req in COLOR_REQUIRED:
        if req not in name_set:
            errors.append(f"[{label}] 缺少必备预览文件：{req}")

    wall = _open_nested(outer, "wallpaper", label, errors)
    if wall is not None:
        with wall:
            wnames = set(wall.namelist())
            for req in (
                "res/drawable-xxhdpi/oppo_default_wallpaper.jpg",
                "res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg",
            ):
                if req not in wnames:
                    errors.append(f"[{label}:wallpaper] 缺少 {req}")

    icons = _open_nested(outer, "icons", label, errors)
    if icons is not None:
        with icons:
            inames = set(icons.namelist())
            prefix = "res/drawable-xxhdpi/"
            pngs = {n for n in inames if n.startswith(prefix) and n.endswith(".png") and "/" not in n[len(prefix):]}
            metrics["unique_pngs"] = len(pngs)
            metrics["icons"] = len(pngs)
            if not pngs:
                errors.append(f"[{label}:icons] 未找到 {prefix}*.png 图标")
            idx = _parse_xml(icons, "allApps.xml", f"{label}:icons", errors)
            if idx is not None:
                if idx.tag != "iconinfo":
                    errors.append(f"[{label}:icons] allApps.xml 根节点非法：{idx.tag}")
                metrics["icons"] = len(idx)
                referenced = {prefix + (el.attrib.get("name") or "") for el in idx}
                missing = sorted(referenced - pngs)
                if missing:
                    errors.append(f"[{label}:icons] allApps.xml 引用了不存在的 PNG（前 5 项）：{', '.join(missing[:5])}")
                orphans = sorted(pngs - referenced)
                if orphans:
                    warnings.append(f"[{label}:icons] 存在 {len(orphans)} 个未被 allApps.xml 引用的孤立 PNG（前 5 项）：{', '.join(orphans[:5])}")
                pkgs_lower = {el.attrib["package"].lower() for el in idx if el.attrib.get("package")}
                _check_vendor_aliases(pkgs_lower, COLOROS_ALIASES, "ColorOS", f"{label}:icons", warnings)
            metrics["dynamic_icons"] = _audit_fancy_icons(icons, f"{label}:icons", errors)


def _audit_itz(outer: ZipFile, names: list[str], label: str, errors: list[str], warnings: list[str], metrics: dict):
    root = _parse_xml(outer, "description.xml", label, errors)
    if root is not None:
        if root.tag != "theme":
            errors.append(f"[{label}] description.xml 根节点必须为 <theme>，实际为 <{root.tag}>")
        id_val = (root.findtext("id") or "").strip()
        if not DIGITS_9_RE.fullmatch(id_val) or id_val != (root.findtext("id3") or "").strip() or id_val != (root.findtext("uid") or "").strip():
            errors.append(f"[{label}] description.xml 的 id/id3/uid 必须为一致的 9 位数字")
        if root.find("titles") is None:
            errors.append(f"[{label}] description.xml 缺少 <titles>")
        if not (root.findtext("edition") or "").strip():
            errors.append(f"[{label}] description.xml 缺少 <edition>")
    font_files = [n for n in names if n.startswith("fonts/") and not n.endswith("/")]
    if font_files:
        errors.append(f"[{label}] OriginOS 主题禁止携带 fonts/ 目录（共 {len(font_files)} 项）")
    for n in names:
        if n.lower().endswith(".9.png") and b"npTc" in outer.read(n):
            errors.append(f"[{label}] 检测到二进制 npTc 块 .9.png：{n}")
    name_set = set(names)
    for req in ITZ_REQUIRED:
        if req not in name_set:
            errors.append(f"[{label}] 缺少必备文件：{req}")
    if "launcher/iconsize.xml" in name_set:
        _parse_xml(outer, "launcher/iconsize.xml", label, errors)
    if "launcher/xxxhdpi/iconsize.xml" in name_set:
        _parse_xml(outer, "launcher/xxxhdpi/iconsize.xml", label, errors)
    pngs = [n for n in names if n.startswith("icons/") and n.endswith(".png") and "/" not in n[len("icons/"):]]
    metrics["icons"] = len(pngs)
    if not pngs:
        errors.append(f"[{label}] icons/ 下未找到任何 .png 图标")
    elif len(pngs) > 2000:
        errors.append(f"[{label}] 静态图标数量超过 vivo 2000 上限：{len(pngs)}")
    elif len(pngs) < 2000:
        _check_vendor_aliases(_png_stems_lower(pngs), VIVO_ALIASES, "vivo", label, warnings)
    dyn_dirs = [n for n in names if n.startswith("icons/dynamic_icon/") and n.endswith("/")]
    dyn_files = [n for n in names if n.startswith("icons/dynamic_icon/") and not n.endswith("/")]
    for d in dyn_dirs:
        if not any(f.startswith(d) for f in dyn_files):
            errors.append(f"[{label}] 禁止包含空的动态图标目录：{d}")
    dyn_groups = sorted({n.split("/")[2] for n in dyn_files if len(n.split("/")) >= 4})
    metrics["dynamic_icons"] = len(dyn_groups)
    for grp in dyn_groups:
        manifest_path = f"icons/dynamic_icon/{grp}/manifest.xml"
        if manifest_path not in name_set:
            errors.append(f"[{label}] vivo 动态图标目录缺少 manifest.xml：icons/dynamic_icon/{grp}/")
        else:
            _parse_xml(outer, manifest_path, label, errors)
    if dyn_files and pngs:
        expected_sz = _png_size(outer.read(pngs[0]))
        for f in dyn_files:
            if f.endswith(".png") and expected_sz is not None:
                sz = _png_size(outer.read(f))
                if sz != expected_sz:
                    errors.append(f"[{label}] vivo 动态图标尺寸 {sz} 与静态图标 {expected_sz} 不一致：{f}")


def _png_stems_lower(png_names: list[str]) -> set[str]:
    return {Path(n).name[:-4].lower() for n in png_names if n.endswith(".png")}


def _check_vendor_aliases(
    stems_lower: set[str],
    pairs: tuple[tuple[str, str], ...],
    vendor_label: str,
    label: str,
    warnings: list[str],
):
    missing = [
        f"{src} -> {alias}"
        for src, alias in pairs
        if src.lower() in stems_lower and alias.lower() not in stems_lower
    ]
    if missing:
        warnings.append(f"[{label}] 缺少 {len(missing)} 组 {vendor_label} 历史系统别名：{'; '.join(missing[:5])}")


def _check_hyperos_aliases(png_names: list[str], label: str, warnings: list[str]):
    _check_vendor_aliases(_png_stems_lower(png_names), HYPEROS_ALIASES, "HyperOS", label, warnings)


def _audit_mtz(outer: ZipFile, names: list[str], label: str, errors: list[str], warnings: list[str], metrics: dict):
    root = _parse_xml(outer, "description.xml", label, errors)
    if root is not None:
        if root.tag != "theme":
            errors.append(f"[{label}] description.xml 根节点必须为 <theme>，实际为 <{root.tag}>")
        if not (root.findtext("uiVersion") or "").strip():
            errors.append(f"[{label}] description.xml 缺少 <uiVersion>")
        if not (root.findtext("miuiAdapterVersion") or "").strip():
            errors.append(f"[{label}] description.xml 缺少 <miuiAdapterVersion>")
    name_set = set(names)
    for req in MTZ_REQUIRED:
        if req not in name_set:
            errors.append(f"[{label}] 缺少必备条目：{req}")
    if "com.miui.home" in name_set:
        home = _open_nested(outer, "com.miui.home", label, errors)
        if home is not None:
            home.close()
    icons = _open_nested(outer, "icons", label, errors)
    if icons is not None:
        with icons:
            inames = icons.namelist()
            tc = _parse_xml(icons, "transform_config.xml", f"{label}:icons", errors)
            if tc is not None and tc.tag != "IconTransform":
                errors.append(f"[{label}:icons] transform_config.xml 根节点异常：{tc.tag}")
            prefix = "res/drawable-xxhdpi/"
            pngs = [n for n in inames if n.startswith(prefix) and n.endswith(".png") and "/" not in n[len(prefix):]]
            metrics["icons"] = len(pngs)
            if not pngs:
                errors.append(f"[{label}:icons] 未找到 {prefix}*.png 图标")
            else:
                _check_hyperos_aliases(pngs, f"{label}:icons", warnings)
            _audit_miui_dynamic_flag(icons, tc, f"{label}:icons", errors, metrics)


def _audit_hwt_hnt(outer: ZipFile, names: list[str], fmt: str, path: Path, label: str,
                   errors: list[str], warnings: list[str], metrics: dict):
    if not ASCII_STEM_RE.fullmatch(path.stem):
        warnings.append(f"[{label}] 文件名含非 ASCII 或连字符，华为/荣耀商店可能反复当成新主题：{path.name}")
    if len(names) > 20000:
        errors.append(f"[{label}] 顶层条目数超过 20000：{len(names)}")
    root = _parse_xml(outer, "description.xml", label, errors)
    if root is not None:
        expected_root = "HwTheme" if fmt == "hwt" else "HnTheme"
        if root.tag != expected_root:
            errors.append(f"[{label}] description.xml 根节点必须为 <{expected_root}>，实际为 <{root.tag}>")
        if fmt == "hnt":
            if root.find("screen") is not None:
                errors.append(f"[{label}] 荣耀 HNT description.xml 不应包含 <screen> 标签（防折叠屏适配异常）")
            extra_raw = root.findtext("extra") or ""
            try:
                extra = json.loads(extra_raw)
                if not isinstance(extra, dict) or "extraContentFlag" not in extra:
                    errors.append(f"[{label}] HNT extra JSON 缺少 extraContentFlag")
            except ValueError as exc:
                errors.append(f"[{label}] HNT extra 不是合法 JSON：{exc}")
    name_set = set(names)
    if "preview/" not in name_set:
        errors.append(f"[{label}] 缺少显式 preview/ 目录项")
    for req in HWT_HNT_REQUIRED:
        if req not in name_set:
            errors.append(f"[{label}] 缺少必备文件：{req}")
    _check_image_size(outer, "wallpaper/home_wallpaper_0.jpg", (2160, 2160), label, warnings)
    icons = _open_nested(outer, "icons", label, errors)
    if icons is not None:
        with icons:
            inames = icons.namelist()
            if len(inames) > 20000:
                errors.append(f"[{label}:icons] icons 模块条目超过 20000：{len(inames)}")
            pngs = [n for n in inames if n.endswith(".png") and "/" not in n]
            metrics["icons"] = len(pngs)
            if not pngs:
                errors.append(f"[{label}:icons] icons 模块未找到顶层 .png 图标")
            else:
                _check_vendor_aliases(_png_stems_lower(pngs), HUAWEI_HONOR_ALIASES, "华为/荣耀", f"{label}:icons", warnings)
            _audit_hw_dynamic_icons(outer, icons, fmt, label, errors, metrics)


def _audit_magisk(outer: ZipFile, names: list[str], label: str, errors: list[str], warnings: list[str], metrics: dict):
    name_set = set(names)
    for req in MAGISK_REQUIRED:
        if req not in name_set:
            errors.append(f"[{label}] 缺少必备条目：{req}")
    if "module.prop" in name_set:
        prop = dict(
            line.split("=", 1)
            for line in outer.read("module.prop").decode("utf-8", errors="replace").splitlines()
            if "=" in line
        )
        mod_id = prop.get("id", "")
        if not re.fullmatch(r"[a-z0-9_]+", mod_id):
            errors.append(f"[{label}] module.prop id 格式非法：{mod_id}")
        elif re.search(r"\d", mod_id):
            errors.append(f"[{label}] module.prop id 不应包含数字：{mod_id}")
        for key in ("name", "version", "versionCode", "author"):
            if not prop.get(key):
                errors.append(f"[{label}] module.prop 缺少字段：{key}")
    for script in ("META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "uninstall.sh"):
        if script not in name_set:
            continue
        raw = outer.read(script)
        if raw.startswith(b"\xef\xbb\xbf"):
            errors.append(f"[{label}] 脚本含 UTF-8 BOM：{script}")
        if b"\r" in raw:
            errors.append(f"[{label}] 脚本含 CRLF 换行：{script}")
        if b"chattr" in raw:
            errors.append(f"[{label}] 脚本禁止包含 chattr：{script}")
    icons = _open_nested(outer, "icons", label, errors)
    if icons is not None:
        with icons:
            inames = icons.namelist()
            tc = _parse_xml(icons, "transform_config.xml", f"{label}:icons", errors)
            if tc is not None and tc.tag != "IconTransform":
                errors.append(f"[{label}:icons] transform_config.xml 根节点异常：{tc.tag}")
            prefix = "res/drawable-xxhdpi/"
            pngs = [n for n in inames if n.startswith(prefix) and n.endswith(".png") and "/" not in n[len(prefix):]]
            metrics["icons"] = len(pngs)
            if not pngs:
                errors.append(f"[{label}:icons] 未找到 {prefix}*.png 图标")
            else:
                size = _png_size(icons.read(pngs[0]))
                if size == (320, 320):
                    _check_vendor_aliases(_png_stems_lower(pngs), VIVO_ALIASES, "vivo", f"{label}:icons", warnings)
                else:
                    _check_hyperos_aliases(pngs, f"{label}:icons", warnings)
            _audit_miui_dynamic_flag(icons, tc, f"{label}:icons", errors, metrics)


def audit_theme(path: Path, fmt: str | None = None, device_color_editor: str | None = None) -> dict:
    """体检单个主题包并返回结构化报告字典。"""
    target = Path(path)
    errors: list[str] = []
    warnings: list[str] = []
    metrics: dict = {"bytes": 0, "entries": 0, "icons": 0, "dynamic_icons": 0, "full_theme_modules": 0, "binary_nptc": 0, "sw360dp_nptc": 0, "supercard_obf_count": 0, "cc_plugin_entries": 0}
    if not target.is_file():
        return {"file": str(target), "format": fmt or "unknown", "ok": False, "metrics": metrics,
                "errors": [f"找不到文件：{target}"], "warnings": warnings}

    metrics["bytes"] = target.stat().st_size
    detected = "unknown"
    try:
        detected = detect_format(target, fmt)
    except Exception as exc:
        return {"file": str(target), "format": detected, "ok": False, "metrics": metrics,
                "errors": [str(exc)], "warnings": warnings}

    cap = FORMAT_MAX_BYTES[detected]
    if cap is not None and metrics["bytes"] > cap:
        errors.append(f"[{target.name}] 文件体积超出上限：{metrics['bytes']} > {cap}")

    try:
        with ZipFile(target) as outer:
            names = _check_zip_container(outer, target.name, errors)
            metrics["entries"] = len(names)
            if detected == "theme":
                _audit_color(outer, names, target.name, device_color_editor, errors, warnings, metrics)
            elif detected == "itz":
                _audit_itz(outer, names, target.name, errors, warnings, metrics)
            elif detected == "mtz":
                _audit_mtz(outer, names, target.name, errors, warnings, metrics)
            elif detected in ("hwt", "hnt"):
                _audit_hwt_hnt(outer, names, detected, target, target.name, errors, warnings, metrics)
            elif detected == "magisk":
                _audit_magisk(outer, names, target.name, errors, warnings, metrics)
            if detected in ("theme", "itz", "mtz", "hwt", "hnt"):
                _audit_full_theme_modules(outer, names, detected, target.name, errors, metrics)
    except BadZipFile as exc:
        errors.append(f"[{target.name}] 不是有效的 ZIP 文件：{exc}")

    return {
        "file": str(target),
        "format": detected,
        "ok": not errors,
        "metrics": metrics,
        "errors": errors,
        "warnings": warnings,
    }


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description="跨厂商主题包独立体检工具")
    parser.add_argument("files", nargs="+", type=Path, help="待检查的主题文件")
    parser.add_argument("--format", dest="fmt", choices=sorted(FORMAT_MAX_BYTES), help="显式指定主题格式")
    parser.add_argument("--color-editor", help="目标 ColorOS 设备的 ro.oplus.theme.version（用于比对 EditorVersion）")
    parser.add_argument("--strict", action="store_true", help="将 warning 也视为失败退出码")
    parser.add_argument("--json", action="store_true", help="输出 JSON 格式报告")
    args = parser.parse_args(argv)

    reports = [audit_theme(p, args.fmt, args.color_editor) for p in args.files]
    failed = any((not r["ok"]) or (args.strict and r["warnings"]) for r in reports)

    if args.json:
        print(json.dumps(reports if len(reports) > 1 else reports[0], ensure_ascii=False, indent=2))
    else:
        for r in reports:
            m = r["metrics"]
            size_mib = m["bytes"] / MIB
            status = "通过" if r["ok"] and not (args.strict and r["warnings"]) else "未通过"
            extra_mod = f"，完整模块 {m['full_theme_modules']}" if m.get("full_theme_modules") else ""
            extra_dyn = f"，动态组 {m['dynamic_icons']}" if m.get("dynamic_icons") else ""
            print(f"[{status}] {Path(r['file']).name}（{r['format']}，{size_mib:.2f} MiB，{m['entries']} 条目，{m['icons']} 图标{extra_dyn}{extra_mod}）")
            for w in r["warnings"]:
                print(f"  [提示] {w}")
            for e in r["errors"]:
                print(f"  [错误] {e}")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
