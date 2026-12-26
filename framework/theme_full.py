"""Full-style cross-vendor theme module writers matching ThemeFullPack.java."""
from __future__ import annotations

from io import BytesIO
import json
from pathlib import Path
import struct
from zipfile import ZipFile
import zlib

from PIL import Image, ImageDraw, ImageFont

META_PATH = "theme/theme.json"
WALL_HOME_LIGHT = "theme/wallpaper_home_light.webp"
WALL_HOME_DARK = "theme/wallpaper_home_dark.webp"
WALL_LOCK = "theme/wallpaper_lock.webp"
WALL_LAND = "theme/wallpaper_land.webp"
GALLERY_CARD_ART = "theme/gallery_card_art.webp"
UI_BG_LIGHT = "theme/ui_window_bg_light.webp"
UI_BG_DARK = "theme/ui_window_bg_dark.webp"

SETTINGS_KINDS = ("wifi", "bt", "display", "sound", "battery", "storage", "security", "about")

COLOR_PACKAGES = (
    "icons", "wallpaper", "lockscreen", "com.android.systemui", "com.oppo.launcher",
    "com.android.settings", "com.android.contacts", "com.android.mms", "framework-res",
)

VIVO_BACKDROP_SLOTS = (
    "launcher/icon_bg_default.png",
    "launcher/icon_bg_one.png",
    "launcher/icon_bg_two.png",
    "launcher/icon_bg_three.png",
    "launcher/icon_bg_four.png",
    "launcher/icon_bg_five.png",
    "launcher/icon_bg_six.png",
    "launcher/icon_bg_seven.png",
    "launcher/icon_border.png",
    "launcher/icon_border_two.png",
    "launcher/icon_cover.png",
)


def _norm_color(raw: str | None, fallback: str) -> str:
    if not raw or not isinstance(raw, str):
        return fallback
    s = raw.strip().upper()
    if not s.startswith("#"):
        return fallback
    if len(s) == 7:
        return "#FF" + s[1:]
    return s if len(s) == 9 else fallback


def has_full_theme(apk: ZipFile) -> bool:
    return ("assets/" + META_PATH) in apk.namelist()


def _has_asset(apk: ZipFile, rel_path: str) -> bool:
    return ("assets/" + rel_path) in apk.namelist()


def load_meta(apk: ZipFile) -> dict:
    try:
        raw = json.loads(apk.read("assets/" + META_PATH).decode("utf-8"))
    except (KeyError, ValueError):
        raw = {}
    pal = raw.get("palette") or {}
    ls = raw.get("lockscreen") or {}
    ln = raw.get("launcher") or {}
    return {
        "style": str(raw.get("style") or "toast"),
        "displayName": str(raw.get("displayName") or "吐司主题"),
        "accent": _norm_color(pal.get("accent"), "#FFC86432"),
        "accentSecondary": _norm_color(pal.get("accentSecondary"), "#FF8C5A3C"),
        "accentPressed": _norm_color(pal.get("accentPressed"), "#FFA84E24"),
        "surfaceLight": _norm_color(pal.get("surfaceLight"), "#FFFAF5EE"),
        "surfaceDark": _norm_color(pal.get("surfaceDark"), "#FF1E1B18"),
        "surfaceCardLight": _norm_color(pal.get("surfaceCardLight"), "#FFFFFBF5"),
        "surfaceCardDark": _norm_color(pal.get("surfaceCardDark"), "#FF2A2521"),
        "textPrimaryLight": _norm_color(pal.get("textPrimaryLight"), "#FF262320"),
        "textPrimaryDark": _norm_color(pal.get("textPrimaryDark"), "#FFF5EFE6"),
        "textSecondaryLight": _norm_color(pal.get("textSecondaryLight"), "#FF6E655D"),
        "textSecondaryDark": _norm_color(pal.get("textSecondaryDark"), "#FFB8ADA0"),
        "folderBgLight": _norm_color(pal.get("folderBgLight"), "#CCFAF3E8"),
        "folderBgDark": _norm_color(pal.get("folderBgDark"), "#CC2B2520"),
        "folderTextLight": _norm_color(pal.get("folderTextLight"), "#FF2B241E"),
        "folderTextDark": _norm_color(pal.get("folderTextDark"), "#FFF5EFE6"),
        "qsActiveBg": _norm_color(pal.get("qsActiveBg"), "#FFC86432"),
        "qsInactiveBgLight": _norm_color(pal.get("qsInactiveBgLight"), "#B3E8DED0"),
        "qsInactiveBgDark": _norm_color(pal.get("qsInactiveBgDark"), "#B33B342E"),
        "qsIconActive": _norm_color(pal.get("qsIconActive"), "#FFFFFBF5"),
        "qsIconInactiveLight": _norm_color(pal.get("qsIconInactiveLight"), "#FF4A4037"),
        "qsIconInactiveDark": _norm_color(pal.get("qsIconInactiveDark"), "#FFE6DCD0"),
        "statusBarTintLight": _norm_color(pal.get("statusBarTintLight"), "#FF262320"),
        "statusBarTintDark": _norm_color(pal.get("statusBarTintDark"), "#FFF5EFE6"),
        "dialerBgLight": _norm_color(pal.get("dialerBgLight"), "#FFF6F0E6"),
        "dialerBgDark": _norm_color(pal.get("dialerBgDark"), "#FF1E1B18"),
        "dialerKeyBgLight": _norm_color(pal.get("dialerKeyBgLight"), "#FFFFFDF9"),
        "dialerKeyBgDark": _norm_color(pal.get("dialerKeyBgDark"), "#FF2D2723"),
        "dialerCallBtn": _norm_color(pal.get("dialerCallBtn"), "#FF3E8E5A"),
        "mmsBubbleOut": _norm_color(pal.get("mmsBubbleOut"), "#FFC86432"),
        "mmsBubbleOutText": _norm_color(pal.get("mmsBubbleOutText"), "#FFFFFBF5"),
        "mmsBubbleInLight": _norm_color(pal.get("mmsBubbleInLight"), "#FFEDE4D7"),
        "mmsBubbleInDark": _norm_color(pal.get("mmsBubbleInDark"), "#FF332C26"),
        "settingsBgLight": _norm_color(pal.get("settingsBgLight"), "#FFF5EFE6"),
        "settingsBgDark": _norm_color(pal.get("settingsBgDark"), "#FF1B1815"),
        "settingsCardLight": _norm_color(pal.get("settingsCardLight"), "#FFFFFDF9"),
        "settingsCardDark": _norm_color(pal.get("settingsCardDark"), "#FF28231F"),
        "clockColor": _norm_color(ls.get("clockColor"), "#FFFFF8EE"),
        "dateColor": _norm_color(ls.get("dateColor"), "#FFE8D9C5"),
        "hintColor": _norm_color(ls.get("hintColor"), "#CCF5EDE2"),
        "pillFill": _norm_color(ls.get("pillFill"), "#B82A221C"),
        "pillBorder": _norm_color(ls.get("pillBorder"), "#80E6D7C3"),
        "pillRadius": int(ls.get("pillRadius", 22)),
        "clockYRatio": float(ls.get("clockYRatio", 0.19)),
        "clockSize": int(ls.get("clockSize", 138)),
        "dateSize": int(ls.get("dateSize", 34)),
        "antiAlias": bool(ls.get("antiAlias", True)),
        "unlockHint": str(ls.get("unlockHint") or "上滑解锁"),
        "styleVariant": str(ls.get("styleVariant") or "skeuo"),
        "folderCornerRadius": int(ln.get("folderCornerRadius", 22)),
        "indicatorActive": _norm_color(ln.get("indicatorActive"), "#FFC86432"),
        "indicatorInactive": _norm_color(ln.get("indicatorInactive"), "#80C7B9A8"),
    }


def _xml_esc(s: str) -> str:
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;").replace("'", "&apos;")


def _color_xml(root_tag: str, mapping: list[tuple[str, str]]) -> bytes:
    lines = ['<?xml version="1.0" encoding="utf-8"?>', f"<{root_tag}>"]
    for k, v in mapping:
        lines.append(f'  <color name="{k}">{v}</color>')
    lines.append(f"</{root_tag}>")
    return ("\n".join(lines) + "\n").encode("utf-8")


def _read_raw_if_present(apk: ZipFile, rel_path: str) -> bytes | None:
    return apk.read("assets/" + rel_path) if _has_asset(apk, rel_path) else None


SUPERCARD_OBF_CAM_LG_576 = ("2W.webp", "Uf.webp", "7R.webp", "yX.webp", "LT.webp", "WN.webp", "1X.webp", "3-.webp")
SUPERCARD_OBF_CAM_LG_864 = ("lm.webp", "Rl.webp", "sQ1.webp", "73.webp", "qr.webp", "8a.webp", "4-.webp", "ym.webp", "ts.webp")
SUPERCARD_OBF_CAM_LG_1152 = ("eM.webp", "rH.webp", "HE.webp", "bR.webp", "yw1.webp", "81.webp", "yI.webp")
SUPERCARD_OBF_CAM_SM_108 = ("9e.webp", "4y.webp", "kA.webp", "8B.webp", "5k.webp", "qg1.webp", "xn.webp", "EN.webp")
SUPERCARD_OBF_CAM_SM_162 = ("B5.webp", "h3.webp", "tH.webp", "hl1.webp", "ZY1.webp", "bv.webp", "F4.webp", "IK.webp")
SUPERCARD_OBF_CAM_SM_216 = ("8U.webp", "pa.webp", "-a.webp", "sM.webp", "Z7.webp", "T9.webp", "AJ.webp", "x5.webp")
SUPERCARD_OBF_PAY_LG_576 = ("0e.webp", "u_.webp", "v3.webp", "pT.webp", "PL.webp", "tG.webp", "El.webp", "TI.webp", "_D.webp", "yJ1.webp", "80.webp", "g_.webp", "RE.webp", "CA.webp", "lO.webp")
SUPERCARD_OBF_PAY_LG_864 = ("-9.webp", "Z1.webp", "G4.webp", "eh.webp", "LV.webp", "KQ.webp", "xB.webp", "1M.webp", "94.webp", "Qf.webp", "-X.webp", "d8.webp", "BJ.webp", "t7.webp", "zU.webp")
SUPERCARD_OBF_PAY_LG_1152 = ("Kh.webp", "qs1.webp", "x8.webp", "Rk.webp", "9m.webp", "ZJ.webp", "iB.webp", "qO.webp", "w1.webp", "89.webp", "U41.webp", "Mf.webp", "cz.webp", "wq.webp", "pU.webp")
SUPERCARD_OBF_PAY_SM_108_WEBP = ("3V.webp", "Y4.webp", "MT.webp", "sX.webp", "w3.webp", "E0.webp", "qv.webp", "pj.webp", "gy.webp", "uC.webp", "_K.webp", "Ib.webp", "Ex.webp")
SUPERCARD_OBF_PAY_SM_162_WEBP = ("u2.webp", "Ni.webp", "LZ.webp", "6m.webp", "yY.webp", "Rh.webp", "0V.webp", "2G.webp", "2A.webp", "Mq.webp", "ey.webp", "nT.webp", "xa.webp")
SUPERCARD_OBF_PAY_SM_216_WEBP = ("Wh.webp", "5T.webp", "eq.webp", "Ns.webp", "AV.webp", "uR.webp", "xY.webp", "6j1.webp", "ZR.webp", "0T.webp", "A5.webp", "yJ.webp", "fG.webp")
SUPERCARD_OBF_PAY_SM_108_PNG = ("K7.png", "QT.png")
SUPERCARD_OBF_PAY_SM_162_PNG = ("nZ.png", "rp.png")
SUPERCARD_OBF_PAY_SM_216_PNG = ("Nu.png", "uW.png")
SUPERCARD_OBF_MEM_576 = ("bN.webp", "Jh.webp")
SUPERCARD_OBF_STG_864 = ("jK.webp",)

POWER_MENU_MAP = (
    ("reboot", "vivo_reboot_image.png"),
    ("shutdown", "vivo_shutdown_image.png"),
    ("sos", "vivo_shutdown_sos_button.png"),
    ("update", "vivo_shutdown_dialog_update.png"),
)

QS_BATTERY_STYLE_PALETTES = {
    "toast": (
        ("vivo_qs_battery_default_color", "#FF8C4E2B"),
        ("vivo_qs_battery_click_color", "#FFFFFDF9"),
        ("vivo_qs_battery_default_theme_bg_color", "#38C85A2B"),
        ("vivo_qs_battery_default_theme_fill_color", "#FF8C4E2B"),
        ("vivo_qs_battery_default_theme_bg_active_color", "#40FFFDF9"),
        ("vivo_qs_battery_default_theme_fill_active_color", "#FFC85A2B"),
        ("vivo_qs_battery_black_theme_bg_color", "#40F5EFE6"),
        ("vivo_qs_battery_black_thme_fill_color", "#FFE0B999"),
        ("vivo_qs_battery_black_theme_bg_active_color", "#40FFFDF9"),
        ("vivo_qs_battery_black_thme_fill_active_color", "#FFC85A2B"),
        ("vivo_qs_battery_spring_theme_bg_color", "#38C85A2B"),
        ("vivo_qs_battery_spring_thme_fill_color", "#FF8C4E2B"),
        ("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFDF9"),
        ("vivo_qs_battery_spring_thme_fill_active_color", "#FFC85A2B"),
        ("vivo_qs_battery_merge_normal_bg_color", "#38C85A2B"),
        ("vivo_qs_battery_merge_normal_fill_color", "#FF8C4E2B"),
        ("vivo_qs_battery_merge_dark_bg_color", "#40F5EFE6"),
        ("vivo_qs_battery_merge_dark_fill_color", "#FFE8C6A8"),
        ("vivo_qs_battery_merge_bg_active_color", "#40FFFDF9"),
        ("vivo_qs_battery_merge_fill_active_color", "#FFC85A2B"),
    ),
    "sugar": (
        ("vivo_qs_battery_default_color", "#FFD4668C"),
        ("vivo_qs_battery_click_color", "#FFFFFFFF"),
        ("vivo_qs_battery_default_theme_bg_color", "#38E85D88"),
        ("vivo_qs_battery_default_theme_fill_color", "#FFD4668C"),
        ("vivo_qs_battery_default_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_default_theme_fill_active_color", "#FFE85D88"),
        ("vivo_qs_battery_black_theme_bg_color", "#40FDECF2"),
        ("vivo_qs_battery_black_thme_fill_color", "#FFF4B6CB"),
        ("vivo_qs_battery_black_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_black_thme_fill_active_color", "#FFE85D88"),
        ("vivo_qs_battery_spring_theme_bg_color", "#38E85D88"),
        ("vivo_qs_battery_spring_thme_fill_color", "#FFD4668C"),
        ("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_spring_thme_fill_active_color", "#FFE85D88"),
        ("vivo_qs_battery_merge_normal_bg_color", "#38E85D88"),
        ("vivo_qs_battery_merge_normal_fill_color", "#FFD4668C"),
        ("vivo_qs_battery_merge_dark_bg_color", "#40FDECF2"),
        ("vivo_qs_battery_merge_dark_fill_color", "#FFF8C4D6"),
        ("vivo_qs_battery_merge_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_merge_fill_active_color", "#FFE85D88"),
    ),
    "voxel": (
        ("vivo_qs_battery_default_color", "#FF3B82F6"),
        ("vivo_qs_battery_click_color", "#FFFFFFFF"),
        ("vivo_qs_battery_default_theme_bg_color", "#382563EB"),
        ("vivo_qs_battery_default_theme_fill_color", "#FF3B82F6"),
        ("vivo_qs_battery_default_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_default_theme_fill_active_color", "#FFEA580C"),
        ("vivo_qs_battery_black_theme_bg_color", "#40EEF3F8"),
        ("vivo_qs_battery_black_thme_fill_color", "#FF93C5FD"),
        ("vivo_qs_battery_black_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_black_thme_fill_active_color", "#FFEA580C"),
        ("vivo_qs_battery_spring_theme_bg_color", "#382563EB"),
        ("vivo_qs_battery_spring_thme_fill_color", "#FF3B82F6"),
        ("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_spring_thme_fill_active_color", "#FFEA580C"),
        ("vivo_qs_battery_merge_normal_bg_color", "#382563EB"),
        ("vivo_qs_battery_merge_normal_fill_color", "#FF3B82F6"),
        ("vivo_qs_battery_merge_dark_bg_color", "#40EEF3F8"),
        ("vivo_qs_battery_merge_dark_fill_color", "#FF93C5FD"),
        ("vivo_qs_battery_merge_bg_active_color", "#40FFFFFF"),
        ("vivo_qs_battery_merge_fill_active_color", "#FFEA580C"),
    ),
}

def _qs_battery_colors(m: dict) -> tuple[tuple[str, str], ...]:
    style_key = (m.get("style") or "").strip().lower()
    if style_key in QS_BATTERY_STYLE_PALETTES:
        return QS_BATTERY_STYLE_PALETTES[style_key]
    off_col = m["accentSecondary"]
    off_bg = _with_alpha_hex(m["accent"], "38")
    active_bg = _with_alpha_hex(m["surfaceCardLight"], "40")
    dark_bg = _with_alpha_hex(m["surfaceLight"], "40")
    dark_fill = _blend_hex(m["textPrimaryDark"], m["accent"], 0.35)
    merge_dark_fill = _blend_hex(m["textPrimaryDark"], m["accent"], 0.28)
    return (
        ("vivo_qs_battery_default_color", off_col),
        ("vivo_qs_battery_click_color", m["surfaceCardLight"]),
        ("vivo_qs_battery_default_theme_bg_color", off_bg),
        ("vivo_qs_battery_default_theme_fill_color", off_col),
        ("vivo_qs_battery_default_theme_bg_active_color", active_bg),
        ("vivo_qs_battery_default_theme_fill_active_color", m["accent"]),
        ("vivo_qs_battery_black_theme_bg_color", dark_bg),
        ("vivo_qs_battery_black_thme_fill_color", dark_fill),
        ("vivo_qs_battery_black_theme_bg_active_color", active_bg),
        ("vivo_qs_battery_black_thme_fill_active_color", m["accent"]),
        ("vivo_qs_battery_spring_theme_bg_color", off_bg),
        ("vivo_qs_battery_spring_thme_fill_color", off_col),
        ("vivo_qs_battery_spring_theme_bg_active_color", active_bg),
        ("vivo_qs_battery_spring_thme_fill_active_color", m["accent"]),
        ("vivo_qs_battery_merge_normal_bg_color", off_bg),
        ("vivo_qs_battery_merge_normal_fill_color", off_col),
        ("vivo_qs_battery_merge_dark_bg_color", dark_bg),
        ("vivo_qs_battery_merge_dark_fill_color", merge_dark_fill),
        ("vivo_qs_battery_merge_bg_active_color", active_bg),
        ("vivo_qs_battery_merge_fill_active_color", m["accent"]),
    )



def _center_crop(im: Image.Image, w: int, h: int, mode: str) -> Image.Image:
    conv = im.convert(mode)
    sw, sh = conv.size
    tr = w / h
    sr = sw / sh
    if sr > tr:
        nw = round(sh * tr)
        left = (sw - nw) // 2
        conv = conv.crop((left, 0, left + nw, sh))
    else:
        nh = round(sw / tr)
        top = (sh - nh) // 2
        conv = conv.crop((0, top, sw, top + nh))
    return conv.resize((w, h), Image.Resampling.LANCZOS)


def render_theme_image(apk: ZipFile, rel_path: str, w: int, h: int, png: bool = False) -> bytes:
    raw = apk.read("assets/" + rel_path)
    with Image.open(BytesIO(raw)) as im:
        if png:
            out = im.convert("RGBA").resize((w, h), Image.Resampling.LANCZOS)
            buf = BytesIO()
            out.save(buf, "PNG", compress_level=6)
            return buf.getvalue()
        out = _center_crop(im, w, h, "RGB")
        buf = BytesIO()
        out.save(buf, "JPEG", quality=86)
        return buf.getvalue()


def _parse_argb(hex_str: str) -> tuple[int, int, int, int]:
    h = hex_str.lstrip("#")
    if len(h) == 8:
        return (int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16), int(h[0:2], 16))
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def _load_cjk_font(size: int):
    for fp in (
        "/System/Library/Fonts/Hiragino Sans GB.ttc",
        "/System/Library/Fonts/STHeiti Medium.ttc",
        "/System/Library/Fonts/PingFang.ttc",
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
    ):
        if Path(fp).is_file():
            try:
                return ImageFont.truetype(fp, size)
            except Exception:
                continue
    return ImageFont.load_default()


def render_full_preview(apk: ZipFile, samples: list[bytes], meta: dict, kind: str, w: int, h: int, png: bool = False) -> bytes:
    wall_key = WALL_LAND if kind == "land" else (WALL_LOCK if kind == "lock" else WALL_HOME_LIGHT)
    if _has_asset(apk, wall_key):
        with Image.open(BytesIO(apk.read("assets/" + wall_key))) as im:
            base = _center_crop(im, w, h, "RGBA")
    else:
        base = Image.new("RGBA", (w, h), _parse_argb(meta["surfaceLight"]))

    if kind == "lock":
        # Draw clock frame + badge + 08:08 (Huawei/Honor spec) with geometric colon + CJK date & hint.
        scale = w / 1080.0
        clock_y = int(round(h * meta["clockYRatio"]))
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            with Image.open(BytesIO(apk.read("assets/theme/lock_clock_frame.png"))) as fr:
                fw, fh = max(1, int(round(640 * scale))), max(1, int(round(260 * scale)))
                fr = fr.convert("RGBA").resize((fw, fh), Image.Resampling.LANCZOS)
                base.alpha_composite(fr, (w // 2 - fw // 2, clock_y - fh // 2))
        if _has_asset(apk, "theme/lock_badge.png"):
            with Image.open(BytesIO(apk.read("assets/theme/lock_badge.png"))) as bd:
                bs = max(1, int(round(92 * scale)))
                bd = bd.convert("RGBA").resize((bs, bs), Image.Resampling.LANCZOS)
                base.alpha_composite(bd, (w // 2 - bs // 2, clock_y - int(round(178 * scale)) - bs // 2))
        draw = ImageDraw.Draw(base)
        font_bytes = None
        if _has_asset(apk, "dynamic/digits.ttf"):
            font_bytes = apk.read("assets/dynamic/digits.ttf")
        c_size = max(18, int(round(meta["clockSize"] * scale * 0.85)))
        d_size = max(18, int(round(meta["dateSize"] * scale * 1.15)))
        h_size = max(16, int(round(32 * scale)))
        try:
            c_font = ImageFont.truetype(BytesIO(font_bytes), c_size) if font_bytes else _load_cjk_font(c_size)
        except Exception:
            c_font = _load_cjk_font(c_size)
        d_font = _load_cjk_font(d_size)
        h_font = _load_cjk_font(h_size)
        c_col = _parse_argb(meta["clockColor"])
        cx = w // 2
        mid_y = clock_y - int(round(22 * scale))
        dot_r = max(4, int(round(c_size * 0.08)))
        dot_gap = max(10, int(round(c_size * 0.22)))
        num_gap = max(14, int(round(c_size * 0.24)))
        draw.text((cx - num_gap, mid_y), "08", font=c_font, fill=c_col, anchor="rm")
        draw.text((cx + num_gap, mid_y), "08", font=c_font, fill=c_col, anchor="lm")
        for dy in (-dot_gap, dot_gap):
            if meta["styleVariant"] == "voxel":
                draw.rectangle([cx - dot_r, mid_y + dy - dot_r, cx + dot_r, mid_y + dy + dot_r], fill=c_col)
            else:
                draw.ellipse([cx - dot_r, mid_y + dy - dot_r, cx + dot_r, mid_y + dy + dot_r], fill=c_col)
        draw.text((cx, clock_y + int(round(78 * scale))), "12月26日 星期六", font=d_font, fill=_parse_argb(meta["dateColor"]), anchor="mm")
        draw.text((cx, int(round(h * 0.90))), meta["unlockHint"], font=h_font, fill=_parse_argb(meta["hintColor"]), anchor="mm")
    else:
        offset = 32 if kind == "icons2" else 0
        cols, rows = (6, 4) if kind == "land" else ((3, 2) if h < 420 else ((2, 2) if w == h and w <= 700 else (4, 6)))
        top_pad = int(h * (0.14 if kind == "home" else 0.08))
        bottom_pad = int(h * (0.16 if kind == "home" else 0.08))
        usable_h = max(1, h - top_pad - bottom_pad)
        cell = min(w // cols, usable_h // rows)
        side = max(1, int(cell * 0.72))
        decoded = []
        for raw in samples:
            with Image.open(BytesIO(raw)) as im:
                decoded.append(im.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS))
        if kind == "home" and _has_asset(apk, "theme/folder_bg.png") and rows >= 4:
            # Show a themed 2x2 folder tile in the first slot for authenticity.
            with Image.open(BytesIO(apk.read("assets/theme/folder_bg.png"))) as fb:
                fb = fb.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS)
                mini = max(1, side // 3)
                for j in range(4):
                    m_ic = decoded[j % len(decoded)].resize((mini, mini), Image.Resampling.LANCZOS)
                    mx = side // 2 + (-1 if j % 2 == 0 else 1) * (mini // 2 + 2) - mini // 2
                    my = side // 2 + (-1 if j < 2 else 1) * (mini // 2 + 2) - mini // 2
                    fb.alpha_composite(m_ic, (mx, my))
                decoded[0] = fb
        for i in range(cols * rows):
            if not decoded:
                break
            tile = decoded[(offset + i) % len(decoded)]
            cx = (2 * (i % cols) + 1) * w // (2 * cols)
            cy = top_pad + (2 * (i // cols) + 1) * usable_h // (2 * rows)
            base.alpha_composite(tile, (cx - side // 2, cy - side // 2))
        if kind == "home" and h >= 900:
            # Frosted dock pill at bottom with 4 icons.
            dock_w = int(w * 0.88)
            dock_h = int(side * 1.38)
            dock_x = (w - dock_w) // 2
            dock_y = h - bottom_pad + int(bottom_pad * 0.14)
            dock_overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            dd = ImageDraw.Draw(dock_overlay)
            dd.rounded_rectangle(
                [dock_x, dock_y, dock_x + dock_w, min(h - 10, dock_y + dock_h)],
                radius=max(12, int(meta["folderCornerRadius"] * (w / 1080.0) * 1.8)),
                fill=_parse_argb(meta["folderBgLight"]),
            )
            base = Image.alpha_composite(base, dock_overlay)
            for k in range(min(4, len(decoded))):
                dcx = dock_x + (2 * k + 1) * dock_w // 8
                dcy = dock_y + dock_h // 2
                base.alpha_composite(decoded[(16 + k) % len(decoded)], (dcx - side // 2, dcy - side // 2))

    buf = BytesIO()
    if png:
        base.save(buf, "PNG", compress_level=6)
    else:
        base.convert("RGB").save(buf, "JPEG", quality=88)
    return buf.getvalue()


def _system_ui_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    return [
        ("qs_tile_active_background_color", m["qsActiveBg"]),
        ("qs_tile_inactive_background_color", m["qsInactiveBgDark"] if dark else m["qsInactiveBgLight"]),
        ("qs_tile_icon_active_color", m["qsIconActive"]),
        ("qs_tile_icon_inactive_color", m["qsIconInactiveDark"] if dark else m["qsIconInactiveLight"]),
        ("qs_tile_label_text_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
        ("status_bar_tint_color", m["statusBarTintDark"] if dark else m["statusBarTintLight"]),
        ("control_center_accent_color", m["accent"]),
        ("notification_card_background_color", m["surfaceCardDark"] if dark else m["surfaceCardLight"]),
        ("notification_primary_text_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
        ("notification_secondary_text_color", m["textSecondaryDark"] if dark else m["textSecondaryLight"]),
    ]


def _framework_colors(m: dict, dark: bool, hw: bool) -> list[tuple[str, str]]:
    if hw:
        return [
            ("emui_accent", m["accent"]),
            ("emui_accent_pressed", m["accentPressed"]),
            ("emui_color_primary", m["accent"]),
            ("emui_color_bg", m["surfaceDark"] if dark else m["surfaceLight"]),
            ("emui_color_card_bg", m["surfaceCardDark"] if dark else m["surfaceCardLight"]),
            ("emui_text_primary", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
            ("emui_text_secondary", m["textSecondaryDark"] if dark else m["textSecondaryLight"]),
        ]
    return [
        ("accent_color", m["accent"]),
        ("accent_color_pressed", m["accentPressed"]),
        ("color_accent_secondary", m["accentSecondary"]),
        ("window_background_color", m["surfaceDark"] if dark else m["surfaceLight"]),
        ("card_background_color", m["surfaceCardDark"] if dark else m["surfaceCardLight"]),
        ("text_primary_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
        ("text_secondary_color", m["textSecondaryDark"] if dark else m["textSecondaryLight"]),
    ]


def _launcher_colors(m: dict, dark: bool, dyn: dict | None = None) -> list[tuple[str, str]]:
    rows = [
        ("folder_background_color", m["folderBgDark"] if dark else m["folderBgLight"]),
        ("folder_title_text_color", m["folderTextDark"] if dark else m["folderTextLight"]),
        ("workspace_indicator_active_color", m["indicatorActive"]),
        ("workspace_indicator_inactive_color", m["indicatorInactive"]),
    ]
    if dyn is not None:
        rows.extend([
            ("calendar_dynamic_date", dyn["calendarDateColor"]),
            ("calendar_dynamic", dyn["calendarWeekdayColor"]),
            ("calendar_dynamic_shadow", dyn["calendarShadowColor"]),
        ])
    return rows


def _settings_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    return [
        ("settings_background_color", m["settingsBgDark"] if dark else m["settingsBgLight"]),
        ("settings_card_background_color", m["settingsCardDark"] if dark else m["settingsCardLight"]),
        ("settings_accent_color", m["accent"]),
        ("settings_title_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
        ("settings_summary_color", m["textSecondaryDark"] if dark else m["textSecondaryLight"]),
    ]


def _contacts_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    return [
        ("dialer_background_color", m["dialerBgDark"] if dark else m["dialerBgLight"]),
        ("dialer_key_background_color", m["dialerKeyBgDark"] if dark else m["dialerKeyBgLight"]),
        ("dialer_call_button_color", m["dialerCallBtn"]),
        ("contacts_accent_color", m["accent"]),
        ("contacts_primary_text_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
    ]


def _mms_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    return [
        ("mms_bubble_out_color", m["mmsBubbleOut"]),
        ("mms_bubble_out_text_color", m["mmsBubbleOutText"]),
        ("mms_bubble_in_color", m["mmsBubbleInDark"] if dark else m["mmsBubbleInLight"]),
        ("mms_bubble_in_text_color", m["textPrimaryDark"] if dark else m["textPrimaryLight"]),
        ("mms_accent_color", m["accent"]),
    ]


def _vivo_iconsize_xml(m: dict, xxxhdpi: bool) -> bytes:
    rad = 14 if m["folderCornerRadius"] <= 8 else (66 if m["folderCornerRadius"] >= 28 else 48)
    folder_hex = "#" + m["folderBgLight"][1:].lower() if len(m["folderBgLight"]) == 9 else "#80f7f7f7"
    title_hex = "#e6" + m["folderTextLight"][3:].lower() if len(m["folderTextLight"]) == 9 else "#e6261e18"
    if xxxhdpi:
        r3 = 20 if m["folderCornerRadius"] <= 8 else (92 if m["folderCornerRadius"] >= 28 else 66)
        return (
            '<?xml version="1.0" encoding="UTF-8"?>\n<ICONSIZE>\n'
            "  <width>52</width>\n  <height>52</height>\n  <leftoffset>0</leftoffset>\n  <topoffset>0</topoffset>\n"
            "  <foldericonwidth>42</foldericonwidth>\n  <foldericonheight>42</foldericonheight>\n"
            "  <folderpreviewcolumn>3</folderpreviewcolumn>\n  <folderpreviewrow>3</folderpreviewrow>\n"
            "  <folderpreviewpadding>0</folderpreviewpadding>\n  <version>1</version>\n"
            "  <supporticonraduischange>1</supporticonraduischange>\n"
            "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
            f"  <defaultvariableiconradius>{r3}</defaultvariableiconradius>\n"
            "  <variableiconminradius>12</variableiconminradius>\n  <variableiconmaxradius>132</variableiconmaxradius>\n"
            f"  <roundiconradius>132</roundiconradius>\n  <shape>1</shape>\n  <folder_color>{folder_hex}</folder_color>\n"
            f"  <folder_title_color>{title_hex}</folder_title_color>\n"
            "  <originostheme>1</originostheme>\n</ICONSIZE>\n"
        ).encode("utf-8")
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n<ICONSIZE>\n'
        "  <width>63</width>\n  <height>63</height>\n  <leftoffset>0</leftoffset>\n  <topoffset>0</topoffset>\n"
        "  <foldericonwidth>46</foldericonwidth>\n  <foldericonheight>46</foldericonheight>\n"
        "  <folderpreviewcolumn>3</folderpreviewcolumn>\n  <folderpreviewrow>3</folderpreviewrow>\n"
        "  <folderpreviewpadding>0</folderpreviewpadding>\n  <version>1</version>\n"
        "  <supporticonraduischange>1</supporticonraduischange>\n"
        "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
        f"  <defaultvariableiconradius>{rad}</defaultvariableiconradius>\n"
        "  <variableiconminradius>12</variableiconminradius>\n  <variableiconmaxradius>99</variableiconmaxradius>\n"
        f"  <roundiconradius>99</roundiconradius>\n  <folder_color>{folder_hex}</folder_color>\n"
        f"  <folder_title_color>{title_hex}</folder_title_color>\n"
        "  <originostheme>1</originostheme>\n</ICONSIZE>\n"
    ).encode("utf-8")


def _encode_solid_rgba_png(w: int, h: int, fill_hex: str) -> bytes:
    im = Image.new("RGBA", (w, h), _parse_argb(fill_hex))
    buf = BytesIO()
    im.save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def _encode_transparent_png(w: int, h: int) -> bytes:
    buf = BytesIO()
    Image.new("RGBA", (w, h), (0, 0, 0, 0)).save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def _encode_rounded_mask_png(w: int, h: int, pad: int, radius: int) -> bytes:
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([pad, pad, w - 1 - pad, h - 1 - pad], radius=radius, fill=(0, 0, 0, 255))
    buf = BytesIO()
    im.save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def _render_clean_bar_pair(w: int, h: int, fill_hex: str, divider_hex: str | None = None,
                           bottom_bar: bool = False) -> tuple[bytes, bytes]:
    fill = _parse_argb(fill_hex)
    div = _parse_argb(divider_hex) if divider_hex else fill
    buf = bytearray(w * h * 4)
    for y in range(h):
        use_div = divider_hex is not None and ((y == 0) if bottom_bar else (y == h - 1))
        col = div if use_div else fill
        for x in range(w):
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    sx0, sx1 = max(0, w // 2 - 2), min(w - 1, w // 2 + 2)
    sy0, sy1 = max(0, h // 2 - 2), min(h - 1, h // 2 + 2)
    src_9 = _encode_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    cmp_9 = _encode_compiled_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    return (src_9, cmp_9)


def _render_soft_pill_pair(w: int, h: int, fill_hex: str, hairline_hex: str, radius: int) -> tuple[bytes, bytes]:
    fill = _parse_argb(fill_hex)
    hair = _parse_argb(hairline_hex)
    r = float(min(radius, min(w, h) // 2))
    buf = bytearray(w * h * 4)
    for y in range(h):
        py = y + 0.5
        for x in range(w):
            px = x + 0.5
            a = _round_rect_alpha(px, py, 0.0, 0.0, float(w), float(h), r)
            if a == 0:
                continue
            inner_a = _round_rect_alpha(px, py, 1.5, 1.5, float(w) - 1.5, float(h) - 1.5, max(0.0, r - 1.5))
            col = hair if inner_a == 0 else fill
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    sx0, sx1 = max(0, w // 2 - 2), min(w - 1, w // 2 + 2)
    sy0, sy1 = max(0, h // 2 - 2), min(h - 1, h // 2 + 2)
    src_9 = _encode_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 20, w - 21, 10, h - 11)
    cmp_9 = _encode_compiled_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 20, w - 21, 10, h - 11)
    return (src_9, cmp_9)


def _maml_colon_nodes(cx: int, mid_y: int, c_size: int, color: str, variant: str) -> str:
    dot_r = max(6, c_size // 16)
    dot_gap = max(16, c_size // 5)
    if variant == "voxel":
        side = dot_r * 2
        return (
            f'  <Rectangle x="{cx}" y="{mid_y - dot_gap}" w="{side}" h="{side}" align="center" alignV="center" fillColor="{color}"/>\n'
            f'  <Rectangle x="{cx}" y="{mid_y + dot_gap}" w="{side}" h="{side}" align="center" alignV="center" fillColor="{color}"/>\n'
        )
    return (
        f'  <Circle x="{cx}" y="{mid_y - dot_gap}" r="{dot_r}" fillColor="{color}"/>\n'
        f'  <Circle x="{cx}" y="{mid_y + dot_gap}" r="{dot_r}" fillColor="{color}"/>\n'
    )


def _maml_lockscreen_xml(m: dict, has_font: bool) -> bytes:
    clock_y = int(round(2340 * m["clockYRatio"]))
    mid_y = clock_y - 18
    date_y = clock_y + 96
    c_size = m["clockSize"]
    num_gap = max(24, c_size // 4)
    font_attr = ' fontPath="digits.ttf"' if has_font else ""
    colon = _maml_colon_nodes(540, mid_y, c_size, m["clockColor"], m["styleVariant"])
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Lockscreen version="3" frameRate="30" screenWidth="1080">\n'
        '  <Var name="unlock_y" expression="0" const="true"/>\n'
        '  <Image x="0" y="0" w="1080" h="2340" src="lock_bg.jpg"/>\n'
        f'  <Image x="540" y="{clock_y}" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        f'  <Image x="540" y="{clock_y - 178}" w="92" h="92" align="center" alignV="center" src="lock_badge.png"/>\n'
        f'  <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="HH"/>\n'
        f"{colon}"
        f'  <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="mm"/>\n'
        f'  <DateTime x="540" y="{date_y}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        f'  <Text x="540" y="2120" align="center" alignV="center" size="28" color="{m["hintColor"]}" text="{_xml_esc(m["unlockHint"])}"/>\n'
        '  <Unlocker name="unlocker" bounceInitSpeed="2000">\n'
        '    <StartPoint x="140" y="1960" w="800" h="340"/>\n'
        '    <EndPoint x="140" y="1520" w="800" h="240"/>\n'
        '  </Unlocker>\n'
        "</Lockscreen>\n"
    ).encode("utf-8")


def _maml_clock_2x4_xml(m: dict, has_font: bool) -> bytes:
    c_size = max(88, m["clockSize"] - 20)
    mid_y = 160
    num_gap = max(24, c_size // 4)
    font_attr = ' fontPath="digits.ttf"' if has_font else ""
    colon = _maml_colon_nodes(540, mid_y, c_size, m["clockColor"], m["styleVariant"])
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Clock version="1" frameRate="1" screenWidth="1080">\n'
        '  <Image x="540" y="180" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        f'  <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="HH"/>\n'
        f"{colon}"
        f'  <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="mm"/>\n'
        f'  <DateTime x="540" y="245" align="center" alignV="center" size="{max(24, m["dateSize"] - 4)}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        "</Clock>\n"
    ).encode("utf-8")


def _huawei_unlock_xml(m: dict) -> bytes:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n<HWTheme>\n'
        '  <item style="magazine"/>\n'
        '  <item wallpaper="unlock_wallpaper_0.jpg"/>\n'
        f'  <item clockColor="{m["clockColor"]}"/>\n'
        f'  <item dateColor="{m["dateColor"]}"/>\n'
        f'  <item accentColor="{m["accent"]}"/>\n'
        "</HWTheme>\n"
    ).encode("utf-8")


def _with_alpha_hex(argb_hex: str, alpha_hex: str) -> str:
    h = argb_hex.lstrip("#").upper()
    rgb = h[2:] if len(h) == 8 else h
    return f"#{alpha_hex.upper()}{rgb}"


def _blend_hex(base_hex: str, tint_hex: str, ratio: float) -> str:
    br, bg, bb, ba = _parse_argb(base_hex)
    tr, tg, tb, _ = _parse_argb(tint_hex)
    r = max(0, min(255, int(br + (tr - br) * ratio + 0.5)))
    g = max(0, min(255, int(bg + (tg - bg) * ratio + 0.5)))
    b = max(0, min(255, int(bb + (tb - bb) * ratio + 0.5)))
    return f"#{ba:02X}{r:02X}{g:02X}{b:02X}"


def _vivo_theme_values_xml(
    colors: list[tuple[str, str]] = (),
    drawables: list[tuple[str, str]] = (),
    dimens: list[tuple[str, str]] = (),
    arrays: list[tuple[str, list[str]]] = (),
    bools: list[tuple[str, bool]] = (),
) -> bytes:
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<vivo_theme_values>"]
    for k, v in bools:
        lines.append(f'  <bool name="{k}">{"true" if v else "false"}</bool>')
    for k, v in dimens:
        lines.append(f'  <dimen name="{k}">{v}</dimen>')
    for k, v in drawables:
        lines.append(f'  <drawable name="{k}">{v}</drawable>')
    for k, v in colors:
        lines.append(f'  <color name="{k}">{v}</color>')
    for name, items in arrays:
        lines.append(f'  <array name="{name}">')
        for item in items:
            lines.append(f"    <item>{item}</item>")
        lines.append("  </array>")
    lines.append("</vivo_theme_values>")
    return ("\n".join(lines) + "\n").encode("utf-8")


def _round_rect_alpha(px: float, py: float, x0: float, y0: float, x1: float, y1: float, r: float) -> int:
    if px < x0 or px > x1 or py < y0 or py > y1:
        return 0
    if r <= 0:
        return 255
    ix0, iy0, ix1, iy1 = x0 + r, y0 + r, x1 - r, y1 - r
    cx = ix0 if px < ix0 else (ix1 if px > ix1 else -1.0)
    cy = iy0 if py < iy0 else (iy1 if py > iy1 else -1.0)
    if cx < 0 or cy < 0:
        return 255
    dx, dy = px - cx, py - cy
    return 255 if (dx * dx + dy * dy <= r * r) else 0


def _lighten(col: tuple[int, int, int, int], amt: float) -> tuple[int, int, int, int]:
    return (
        min(255, round(col[0] + (255 - col[0]) * amt)),
        min(255, round(col[1] + (255 - col[1]) * amt)),
        min(255, round(col[2] + (255 - col[2]) * amt)),
        col[3],
    )


def _darken(col: tuple[int, int, int, int], amt: float) -> tuple[int, int, int, int]:
    return (
        max(0, round(col[0] * (1.0 - amt))),
        max(0, round(col[1] * (1.0 - amt))),
        max(0, round(col[2] * (1.0 - amt))),
        col[3],
    )


def _build_nptc_chunk(x_divs: list[int], y_divs: list[int], colors: list[int],
                      pad_l: int, pad_r: int, pad_t: int, pad_b: int) -> bytes:
    header = struct.pack(
        ">BBBBIIIIIII",
        0, len(x_divs), len(y_divs), len(colors),
        0, 0,
        pad_l, pad_r, pad_t, pad_b,
        0,
    )
    return (
        header
        + struct.pack(f">{len(x_divs)}i", *x_divs)
        + struct.pack(f">{len(y_divs)}i", *y_divs)
        + struct.pack(f">{len(colors)}i", *colors)
    )


def _inject_nptc_after_ihdr(png_bytes: bytes, nptc_data: bytes) -> bytes:
    if len(png_bytes) < 33 or png_bytes[:2] != b"\x89P":
        raise ValueError("无效 PNG 数据，无法注入 npTc 块")
    ihdr_len = struct.unpack(">I", png_bytes[8:12])[0]
    insert_at = 8 + 12 + ihdr_len
    ctype = b"npTc"
    chunk = struct.pack(">I", len(nptc_data)) + ctype + nptc_data + struct.pack(">I", zlib.crc32(ctype + nptc_data) & 0xFFFFFFFF)
    return png_bytes[:insert_at] + chunk + png_bytes[insert_at:]


def _inject_full_stretch_nptc(png_bytes: bytes, w: int, h: int) -> bytes:
    return _inject_nptc_after_ihdr(png_bytes, _build_nptc_chunk([0, w], [0, h], [1], 0, 0, 0, 0))


def _encode_compiled_nine_patch_png(w: int, h: int, buf: bytearray,
                                    sx0: int, sx1: int, sy0: int, sy1: int,
                                    px0: int, px1: int, py0: int, py1: int,
                                    compress_level: int = 1) -> bytes:
    im = Image.frombytes("RGBA", (w, h), bytes(buf))
    out = BytesIO()
    im.save(out, "PNG", compress_level=compress_level)
    x0 = max(0, min(w - 1, sx0))
    x1 = max(x0 + 1, min(w, sx1 + 1))
    y0 = max(0, min(h - 1, sy0))
    y1 = max(y0 + 1, min(h, sy1 + 1))
    nx = (1 if x0 > 0 else 0) + 1 + (1 if x1 < w else 0)
    ny = (1 if y0 > 0 else 0) + 1 + (1 if y1 < h else 0)
    pad_l = max(0, px0)
    pad_r = max(0, w - 1 - px1)
    pad_t = max(0, py0)
    pad_b = max(0, h - 1 - py1)
    nptc = _build_nptc_chunk([x0, x1], [y0, y1], [1] * (nx * ny), pad_l, pad_r, pad_t, pad_b)
    return _inject_nptc_after_ihdr(out.getvalue(), nptc)


def _encode_nine_patch_png(w: int, h: int, buf: bytearray,
                           sx0: int, sx1: int, sy0: int, sy1: int,
                           px0: int, px1: int, py0: int, py1: int,
                           compress_level: int = 1) -> bytes:
    nw, nh = w + 2, h + 2
    im = Image.new("RGBA", (nw, nh), (0, 0, 0, 0))
    px = im.load()
    for y in range(h):
        row_off = y * w * 4
        for x in range(w):
            i = row_off + x * 4
            px[x + 1, y + 1] = (buf[i], buf[i + 1], buf[i + 2], buf[i + 3])
    for x in range(max(0, sx0), min(w, sx1 + 1)):
        px[x + 1, 0] = (0, 0, 0, 255)
    for y in range(max(0, sy0), min(h, sy1 + 1)):
        px[0, y + 1] = (0, 0, 0, 255)
    for x in range(max(0, px0), min(w, px1 + 1)):
        px[x + 1, nh - 1] = (0, 0, 0, 255)
    for y in range(max(0, py0), min(h, py1 + 1)):
        px[nw - 1, y + 1] = (0, 0, 0, 255)
    out = BytesIO()
    im.save(out, "PNG", compress_level=compress_level)
    return out.getvalue()


def _render_image_nine_patch(apk: ZipFile, rel_path: str, w: int, h: int, fallback_hex: str) -> bytes:
    if not _has_asset(apk, rel_path):
        return _render_solid_nine_patch(min(w, 64), min(h, 96), fallback_hex)
    with Image.open(BytesIO(apk.read("assets/" + rel_path))) as src:
        fitted = _center_crop(src, w, h, "RGBA")
    nw, nh = w + 2, h + 2
    im = Image.new("RGBA", (nw, nh), (0, 0, 0, 0))
    im.paste(fitted, (1, 1))
    px = im.load()
    for x in range(1, nw - 1):
        px[x, 0] = (0, 0, 0, 255)
        px[x, nh - 1] = (0, 0, 0, 255)
    for y in range(1, nh - 1):
        px[0, y] = (0, 0, 0, 255)
        px[nw - 1, y] = (0, 0, 0, 255)
    out = BytesIO()
    im.save(out, "PNG", compress_level=6)
    return out.getvalue()


def _render_image_compiled_nine_patch(apk: ZipFile, rel_path: str, w: int, h: int, fallback_hex: str) -> bytes:
    if not _has_asset(apk, rel_path):
        return _render_solid_nine_patch_pair(min(w, 64), min(h, 96), fallback_hex)[1]
    with Image.open(BytesIO(apk.read("assets/" + rel_path))) as src:
        fitted = _center_crop(src, w, h, "RGBA")
    out = BytesIO()
    fitted.save(out, "PNG", compress_level=6)
    return _inject_full_stretch_nptc(out.getvalue(), w, h)


def _build_crafted_card_buf(w: int, h: int, fill_hex: str, border_hex: str,
                            highlight_hex: str, shadow_hex: str,
                            radius: int, variant: str, border_w: int = 2) -> bytearray:
    fill = _parse_argb(fill_hex)
    border = _parse_argb(border_hex)
    hi = _parse_argb(highlight_hex)
    sh = _parse_argb(shadow_hex)
    r = 0.0 if variant == "voxel" else float(min(radius, min(w, h) // 2))
    buf = bytearray(w * h * 4)
    for y in range(h):
        py = y + 0.5
        for x in range(w):
            px = x + 0.5
            if variant == "voxel" and radius >= 4:
                step = min(4, max(2, radius))
                in_corner = (x < step or x >= w - step) and (y < step or y >= h - step)
                a = 0 if in_corner else 255
                on_border = a > 0 and (
                    x < border_w or x >= w - border_w or y < border_w or y >= h - border_w
                    or ((x < step + border_w or x >= w - step - border_w) and (y < step + border_w or y >= h - step - border_w))
                )
                on_shadow = a > 0 and not on_border and y >= h - border_w - 4
                on_hi = a > 0 and not on_border and y < border_w + 2
            else:
                a = _round_rect_alpha(px, py, 0.0, 0.0, float(w), float(h), r)
                inner_a = _round_rect_alpha(px, py, float(border_w), float(border_w), float(w - border_w), float(h - border_w), max(0.0, r - border_w)) if border_w > 0 else a
                on_border = a > 0 and inner_a == 0
                on_shadow = a > 0 and not on_border and y >= h - border_w - 2
                on_hi = a > 0 and not on_border and y < border_w + 2
            if a == 0:
                continue
            col = border if on_border else (sh if on_shadow else (hi if on_hi else fill))
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    return buf


def _render_crafted_card_nine_patch(w: int, h: int, fill_hex: str, border_hex: str,
                                    highlight_hex: str, shadow_hex: str,
                                    radius: int, variant: str, border_w: int = 2,
                                    pad_x: int = 12, pad_y: int = 8) -> bytes:
    buf = _build_crafted_card_buf(w, h, fill_hex, border_hex, highlight_hex, shadow_hex, radius, variant, border_w)
    cx = w // 2
    cy = h // 2
    return _encode_nine_patch_png(
        w, h, buf,
        max(0, cx - 2), min(w - 1, cx + 2),
        max(0, cy - 2), min(h - 1, cy + 2),
        min(pad_x, cx), max(cx, w - 1 - pad_x),
        min(pad_y, cy), max(cy, h - 1 - pad_y),
    )


def _card_hi_sh_hex(fill_hex: str, variant: str) -> tuple[str, str]:
    fill = _parse_argb(fill_hex)
    hi_t = _lighten(fill, 0.45)
    sh_t = _darken(fill, 0.14 if variant == "voxel" else (0.06 if variant == "sugar" else 0.08))
    hi_hex = f"#{hi_t[3]:02X}{hi_t[0]:02X}{hi_t[1]:02X}{hi_t[2]:02X}"
    sh_hex = f"#{sh_t[3]:02X}{sh_t[0]:02X}{sh_t[1]:02X}{sh_t[2]:02X}"
    return hi_hex, sh_hex


def _render_card_nine_patch(w: int, h: int, fill_hex: str, border_hex: str,
                            radius: int, variant: str, border_w: int = 2,
                            pad_x: int = 12, pad_y: int = 8) -> bytes:
    hi_hex, sh_hex = _card_hi_sh_hex(fill_hex, variant)
    return _render_crafted_card_nine_patch(w, h, fill_hex, border_hex, hi_hex, sh_hex, radius, variant, border_w, pad_x, pad_y)


def _render_card_nine_patch_pair(w: int, h: int, fill_hex: str, border_hex: str,
                                 radius: int, variant: str, border_w: int = 2,
                                 pad_x: int = 12, pad_y: int = 8) -> tuple[bytes, bytes]:
    hi_hex, sh_hex = _card_hi_sh_hex(fill_hex, variant)
    buf = _build_crafted_card_buf(w, h, fill_hex, border_hex, hi_hex, sh_hex, radius, variant, border_w)
    cx = w // 2
    cy = h // 2
    sx0, sx1 = max(0, cx - 2), min(w - 1, cx + 2)
    sy0, sy1 = max(0, cy - 2), min(h - 1, cy + 2)
    uncompiled = _encode_nine_patch_png(
        w, h, buf, sx0, sx1, sy0, sy1,
        min(pad_x, cx), max(cx, w - 1 - pad_x),
        min(pad_y, cy), max(cy, h - 1 - pad_y),
    )
    compiled = _encode_compiled_nine_patch_png(
        w, h, buf, sx0, sx1, sy0, sy1,
        min(pad_x, cx), max(cx, w - 1 - pad_x),
        min(pad_y, cy), max(cy, h - 1 - pad_y),
    )
    return uncompiled, compiled


def _build_titlebar_buf(w: int, h: int, fill_hex: str, accent_hex: str,
                        border_hex: str, variant: str, bottom_bar: bool = False) -> bytearray:
    fill = _parse_argb(fill_hex)
    accent = _parse_argb(accent_hex)
    border = _parse_argb(border_hex)
    buf = bytearray(w * h * 4)
    for y in range(h):
        for x in range(w):
            col = fill
            if variant == "voxel":
                edge_y = y < 4 if bottom_bar else y >= h - 4
                sub_y = (4 <= y < 6) if bottom_bar else (h - 6 <= y < h - 4)
                if edge_y:
                    col = accent if (x // 8) % 2 == 0 else border
                elif sub_y:
                    col = _darken(fill, 0.10)
            elif variant == "skeuo":
                edge_y = y < 2 if bottom_bar else y >= h - 2
                stitch_y = (5 <= y < 7) if bottom_bar else (h - 7 <= y < h - 5)
                if edge_y:
                    col = border
                elif stitch_y and (x % 8) < 4:
                    col = (accent[0], accent[1], accent[2], 145)
            else:
                edge_y = y < 3 if bottom_bar else y >= h - 3
                if edge_y:
                    col = (accent[0], accent[1], accent[2], 96) if ((bottom_bar and y == 0) or (not bottom_bar and y == h - 1)) else _lighten(accent, 0.55)
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    return buf


def _render_titlebar_nine_patch(w: int, h: int, fill_hex: str, accent_hex: str,
                                border_hex: str, variant: str, bottom_bar: bool = False) -> bytes:
    buf = _build_titlebar_buf(w, h, fill_hex, accent_hex, border_hex, variant, bottom_bar)
    cx = w // 2
    cy = h // 2
    return _encode_nine_patch_png(
        w, h, buf,
        max(0, cx - 2), min(w - 1, cx + 2),
        max(0, cy - 2), min(h - 1, cy + 2),
        0, w - 1, 0, h - 1,
    )


def _render_titlebar_nine_patch_pair(w: int, h: int, fill_hex: str, accent_hex: str,
                                     border_hex: str, variant: str, bottom_bar: bool = False) -> tuple[bytes, bytes]:
    buf = _build_titlebar_buf(w, h, fill_hex, accent_hex, border_hex, variant, bottom_bar)
    cx = w // 2
    cy = h // 2
    sx0, sx1 = max(0, cx - 2), min(w - 1, cx + 2)
    sy0, sy1 = max(0, cy - 2), min(h - 1, cy + 2)
    src_9 = _encode_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    cmp_9 = _encode_compiled_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    return (src_9, cmp_9)


def _render_solid_nine_patch_pair(w: int, h: int, fill_hex: str, top_line_hex: str | None = None,
                                  bot_line_hex: str | None = None) -> tuple[bytes, bytes]:
    fill = _parse_argb(fill_hex)
    top_c = _parse_argb(top_line_hex) if top_line_hex else fill
    bot_c = _parse_argb(bot_line_hex) if bot_line_hex else fill
    buf = bytearray(w * h * 4)
    for y in range(h):
        col = top_c if (top_line_hex and y < 2) else (bot_c if (bot_line_hex and y >= h - 2) else fill)
        for x in range(w):
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    sx0, sx1 = max(0, w // 2 - 2), min(w - 1, w // 2 + 2)
    sy0, sy1 = max(0, h // 2 - 2), min(h - 1, h // 2 + 2)
    src_9 = _encode_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    cmp_9 = _encode_compiled_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    return (src_9, cmp_9)


def _render_transparent_nine_patch_pair(w: int, h: int) -> tuple[bytes, bytes]:
    buf = bytearray(w * h * 4)
    sx0, sx1 = max(0, w // 2 - 2), min(w - 1, w // 2 + 2)
    sy0, sy1 = max(0, h // 2 - 2), min(h - 1, h // 2 + 2)
    src_9 = _encode_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    cmp_9 = _encode_compiled_nine_patch_png(w, h, buf, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1)
    return (src_9, cmp_9)


def _render_solid_nine_patch(w: int, h: int, fill_hex: str, top_line_hex: str | None = None,
                             bot_line_hex: str | None = None) -> bytes:
    fill = _parse_argb(fill_hex)
    top_c = _parse_argb(top_line_hex) if top_line_hex else fill
    bot_c = _parse_argb(bot_line_hex) if bot_line_hex else fill
    buf = bytearray(w * h * 4)
    for y in range(h):
        col = top_c if (top_line_hex and y < 2) else (bot_c if (bot_line_hex and y >= h - 2) else fill)
        for x in range(w):
            i = (y * w + x) * 4
            buf[i] = col[0]
            buf[i + 1] = col[1]
            buf[i + 2] = col[2]
            buf[i + 3] = col[3]
    return _encode_nine_patch_png(
        w, h, buf,
        max(0, w // 2 - 2), min(w - 1, w // 2 + 2),
        max(0, h // 2 - 2), min(h - 1, h // 2 + 2),
        0, w - 1, 0, h - 1,
    )


def _point_in_poly(px: float, py: float, poly: list[tuple[float, float]]) -> bool:
    inside = False
    n = len(poly)
    j = n - 1
    for i in range(n):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if ((yi > py) != (yj > py)) and (px < (xj - xi) * (py - yi) / max(1e-9, yj - yi) + xi):
            inside = not inside
        j = i
    return inside


def _render_vivo_battery(level: int, white: bool, charging: bool, m: dict, engine_charge: bool = False,
                         *, w_override: int | None = None, h_override: int | None = None,
                         kind: str = "normal") -> bytes:
    """4x supersampled silky anti-aliased status-bar battery sprite matching flagship OriginOS geometry."""
    scale = 4
    is_charge = charging or kind in ("charge", "engine", "flash", "percent_in_charge", "save_charge")
    is_double_bolt = engine_charge or kind in ("engine", "flash")
    is_percent_in = kind in ("percent_in", "percent_in_charge")
    is_save = kind in ("save", "save_charge")
    if w_override is not None and h_override is not None:
        w, h = w_override, h_override
    elif kind == "flash":
        w, h = 112, 30
    elif is_double_bolt:
        w, h = 108, 30
    elif kind == "percent_in":
        w, h = 72, 30
    elif is_charge:
        w, h = 96, 30
    else:
        w, h = 72, 30

    variant = m["styleVariant"]
    body_r = 2.0 if variant == "voxel" else 5.0
    fill_r = 1.0 if variant == "voxel" else 2.2
    stroke_w = 1.8
    bx0, by0, bx1, by1 = 2.5, 4.0, 62.5, float(h) - 4.0
    stroke = (255, 255, 255, 255) if white else (38, 30, 24, 255)
    trough = (255, 255, 255, 52) if white else (38, 30, 24, 28)
    if white:
        base_fill = (255, 255, 255, 112 if is_percent_in else 255)
    elif is_save:
        base_fill = (212, 138, 43, 255)
    elif kind == "flash":
        base_fill = (217, 107, 39, 255)
    elif kind == "engine" or engine_charge:
        base_fill = (212, 138, 43, 255)
    elif is_charge:
        base_fill = (59, 154, 96, 124 if is_percent_in else 255)
    elif level <= 3:
        base_fill = (201, 74, 56, 124 if is_percent_in else 255)
    else:
        txt = _parse_argb(m["textPrimaryLight"])
        base_fill = (txt[0], txt[1], txt[2], 108 if is_percent_in else 255)
    bolt_col = stroke if white else ((217, 107, 39, 255) if kind == "flash" else ((212, 138, 43, 255) if (kind == "engine" or engine_charge) else (59, 154, 96, 255)))
    bolt_polys: list[list[tuple[float, float]]] = []
    if is_charge:
        def _bolt_at(cx_b: float, cy_b: float, sc_b: float) -> list[tuple[float, float]]:
            return [
                (cx_b + 2.2 * sc_b, cy_b - 9.5 * sc_b),
                (cx_b - 5.2 * sc_b, cy_b + 0.8 * sc_b),
                (cx_b - 0.3 * sc_b, cy_b + 0.8 * sc_b),
                (cx_b - 2.4 * sc_b, cy_b + 9.5 * sc_b),
                (cx_b + 5.2 * sc_b, cy_b - 1.1 * sc_b),
                (cx_b + 0.4 * sc_b, cy_b - 1.1 * sc_b),
            ]
        bolt_polys.append(_bolt_at(82.0, h / 2.0, 1.0))
        if is_double_bolt:
            bolt_polys.append(_bolt_at(96.5 if kind != "flash" else 98.0, h / 2.0, 0.92))

    ratio = (level + 1) / 20.0
    ix0, iy0, ix1, iy1 = bx0 + stroke_w + 1.5, by0 + stroke_w + 1.5, bx1 - stroke_w - 1.5, by1 - stroke_w - 1.5
    fill_x1 = ix0 + max(2.2, (ix1 - ix0) * ratio)
    nub_x0, nub_y0, nub_x1, nub_y1 = bx1 + 1.5, h / 2.0 - 4.2, bx1 + 4.8, h / 2.0 + 4.2

    sw, sh = w * scale, h * scale
    buf = bytearray(sw * sh * 4)
    inv_s = 1.0 / scale
    for sy in range(sh):
        py = (sy + 0.5) * inv_s
        row_off = sy * sw * 4
        for sx in range(sw):
            px_f = (sx + 0.5) * inv_s
            col = None
            in_outer = _round_rect_alpha(px_f, py, bx0, by0, bx1, by1, body_r) > 0
            in_inner = _round_rect_alpha(px_f, py, bx0 + stroke_w, by0 + stroke_w, bx1 - stroke_w, by1 - stroke_w, max(0.0, body_r - stroke_w)) > 0
            if in_outer and not in_inner:
                col = stroke
            elif _round_rect_alpha(px_f, py, nub_x0, nub_y0, nub_x1, nub_y1, 1.8) > 0:
                col = stroke
            elif in_inner:
                col = trough
                if (ix0 <= px_f <= fill_x1 and iy0 <= py <= iy1
                        and not (variant == "voxel" and ((int(px_f - ix0)) % 7 == 6))
                        and _round_rect_alpha(px_f, py, ix0, iy0, fill_x1, iy1, fill_r) > 0):
                    col = base_fill
            elif bolt_polys:
                for poly in bolt_polys:
                    if _point_in_poly(px_f, py, poly):
                        col = bolt_col
                        break
            if col is not None:
                i = row_off + sx * 4
                buf[i] = col[0]
                buf[i + 1] = col[1]
                buf[i + 2] = col[2]
                buf[i + 3] = col[3]
    hi_im = Image.frombytes("RGBA", (sw, sh), bytes(buf))
    lo_im = hi_im.resize((w, h), Image.Resampling.BOX)
    out = BytesIO()
    lo_im.save(out, "PNG", compress_level=6)
    return out.getvalue()


def _vivo_lockscreen_xml(m: dict) -> bytes:
    clock_y = int(round(2340 * m["clockYRatio"]))
    mid_y = clock_y - 18
    date_y = clock_y + 96
    c_size = m["clockSize"]
    num_gap = max(24, c_size // 4)
    colon = _maml_colon_nodes(540, mid_y, c_size, m["clockColor"], m["styleVariant"])
    dial_y = 310
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Lockscreen version="1" frameRate="60" screenWidth="1080" vibrate="false">\n'
        '  <Var name="clock_mode" expression="0"/>\n'
        '  <Var name="drawer_open" expression="0"/>\n'
        '  <Image x="0" y="0" w="1080" h="2340" src="lock_bg.jpg"/>\n'
        '  <Group visibility="eq(#clock_mode,0)">\n'
        f'    <Image x="540" y="{clock_y}" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        f'    <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="HH"/>\n'
        f"{colon}"
        f'    <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="mm"/>\n'
        f'    <DateTime x="790" y="{mid_y + 28}" align="left" alignV="center" size="34" color="{m["dateColor"]}" format="ss"/>\n'
        f'    <DateTime x="540" y="{date_y}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,1)">\n'
        f'    <DateTime x="540" y="{clock_y - 68}" align="center" alignV="center" size="184" color="{m["clockColor"]}" format="HH"/>\n'
        f'    <Rectangle x="540" y="{clock_y + 38}" w="180" h="4" align="center" alignV="center" fillColor="#FFD4A259"/>\n'
        f'    <DateTime x="540" y="{clock_y + 148}" align="center" alignV="center" size="184" color="{m["accent"]}" format="mm"/>\n'
        f'    <DateTime x="540" y="{clock_y + 282}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,2)">\n'
        f'    <Image x="330" y="{dial_y}" w="420" h="420" src="clock_dial_day.png"/>\n'
        f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="(#hour12*30)+(#minute*0.5)" src="clock_hand_hour.png"/>\n'
        f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="#minute*6" src="clock_hand_minute.png"/>\n'
        f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="#second*6" src="clock_hand_second.png"/>\n'
        f'    <DateTime x="540" y="{dial_y + 474}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        f'  <Button x="220" y="{clock_y - 120}" w="640" h="460">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="clock_mode" expression="(#clock_mode+1)%3"/></Trigger></Triggers>\n'
        '  </Button>\n'
        f'  <Image x="540" y="{clock_y - 178}" w="92" h="92" align="center" alignV="center" src="lock_badge.png"/>\n'
        f'  <Button x="470" y="{clock_y - 248}" w="140" h="140">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="drawer_open" expression="1-#drawer_open"/></Trigger></Triggers>\n'
        '  </Button>\n'
        '  <Group visibility="eq(#drawer_open,1)">\n'
        f'    <Rectangle x="540" y="{clock_y + 390}" w="620" h="88" cornerRadius="44,44" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
        f'    <Text x="540" y="{clock_y + 390}" align="center" alignV="center" size="28" color="{m["clockColor"]}" format="电量 %d%%  ·  %s" paras="#battery_level,@displayName"/>\n'
        '  </Group>\n'
        f'  <Var name="displayName" expression="\'{_xml_esc(m["displayName"])}\'" type="string"/>\n'
        '  <Group visibility="eq(#battery_state,1)+eq(#battery_state,3)">\n'
        '    <Image x="468" y="1852" w="48" h="48" align="center" alignV="center" src="lock_charge_icon.png"/>\n'
        f'    <Text x="510" y="1852" align="left" alignV="center" size="30" color="#FFE8C280" format="正在充电 %d%%" paras="#battery_level"/>\n'
        '  </Group>\n'
        f'  <Text x="540" y="2120" align="center" alignV="center" size="28" color="{m["hintColor"]}" text="{_xml_esc(m["unlockHint"])}"/>\n'
        '  <Unlocker name="unlocker" bounceInitSpeed="2000">\n'
        '    <StartPoint x="140" y="1960" w="800" h="340"/>\n'
        '    <EndPoint x="140" y="1520" w="800" h="240"/>\n'
        '  </Unlocker>\n'
        "</Lockscreen>\n"
    ).encode("utf-8")


def _vivo_lockscreen_desc_xml(m: dict) -> bytes:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n<theme>\n'
        "  <id>1720772889149</id>\n"
        "  <version><![CDATA[3.0.0]]></version>\n"
        f'  <titles><title locale="zh_CN"><![CDATA[{_xml_esc(m["displayName"])}]]></title></titles>\n'
        '  <authors><author locale="zh_CN"><![CDATA[Brhiza]]></author></authors>\n'
        '  <designers><designer locale="zh_CN"><![CDATA[Brhiza]]></designer></designers>\n'
        '  <descriptions><description locale="zh_CN"/></descriptions>\n'
        "</theme>\n"
    ).encode("utf-8")


def _build_nested_zip_bytes(work_dir: Path, zip_cls, files: dict[str, bytes]) -> bytes:
    mod_path = work_dir / f".tmp_{len(files)}.zip"
    with zip_cls(mod_path) as mz:
        for path, data in files.items():
            if not mz.put_bytes(path, data, deflate=path.endswith(".xml")):
                raise ValueError(f"无法写入嵌套主题文件：{path}")
    raw = mod_path.read_bytes()
    mod_path.unlink(missing_ok=True)
    return raw


VIVO_QS_SWITCHERS = (
    "wifi", "bt", "apn", "flashlight", "offline", "gps", "nfc", "silent_mode",
    "vibrate", "portrait", "low_power_mode", "nightmode", "eye_protection",
    "wifi_ap", "vivoshare", "zen_mode", "drivermode", "floating_ball",
)


def _put_nested_zip(outer, mod_name: str, work_dir: Path, zip_cls, files: dict[str, bytes]):
    mod_path = work_dir / f".mod_{mod_name}"
    with zip_cls(mod_path, case_sensitive=(mod_name == "com.vivo.card")) as mz:
        for path, data in files.items():
            if not mz.put_bytes(path, data, deflate=path.endswith(".xml")):
                raise ValueError(f"无法写入主题模块文件：{mod_name}/{path}")
    if not outer.put_file(mod_name, mod_path):
        raise ValueError(f"导出主题包超出厂商容量上限，无法写入模块：{mod_name}")
    mod_path.unlink(missing_ok=True)


def _sysui_files(apk: ZipFile) -> dict[str, bytes]:
    p = "res/drawable-xxhdpi/"
    out: dict[str, bytes] = {}
    for src, dst in (
        ("theme/qs_tile_on.png", "qs_tile_on.png"),
        ("theme/qs_tile_off.png", "qs_tile_off.png"),
        ("theme/qs_tile_off_dark.png", "qs_tile_off_dark.png"),
        ("theme/status_battery_frame.png", "stat_sys_battery.png"),
    ):
        if _has_asset(apk, src):
            w, h = (64, 64) if "battery" in src else (168, 168)
            out[p + dst] = render_theme_image(apk, src, w, h, True)
    for i in range(5):
        if _has_asset(apk, f"theme/status_wifi_{i}.png"):
            out[f"{p}stat_sys_wifi_signal_{i}.png"] = render_theme_image(apk, f"theme/status_wifi_{i}.png", 64, 64, True)
        if _has_asset(apk, f"theme/status_signal_{i}.png"):
            out[f"{p}stat_sys_signal_{i}.png"] = render_theme_image(apk, f"theme/status_signal_{i}.png", 64, 64, True)
    return out


def _launcher_files(apk: ZipFile) -> dict[str, bytes]:
    p = "res/drawable-xxhdpi/"
    out: dict[str, bytes] = {}
    for src, dst, sz in (
        ("theme/folder_bg.png", "folder_bg.png", (256, 256)),
        ("theme/folder_bg_dark.png", "folder_bg_dark.png", (256, 256)),
        ("theme/indicator_active.png", "page_indicator_focused.png", (48, 48)),
        ("theme/indicator_inactive.png", "page_indicator_normal.png", (48, 48)),
    ):
        if _has_asset(apk, src):
            out[p + dst] = render_theme_image(apk, src, sz[0], sz[1], True)
    return out


def _settings_files(apk: ZipFile) -> dict[str, bytes]:
    p = "res/drawable-xxhdpi/"
    out: dict[str, bytes] = {}
    for kind in SETTINGS_KINDS:
        src = f"theme/settings/{kind}.png"
        if _has_asset(apk, src):
            out[f"{p}ic_settings_{kind}.png"] = render_theme_image(apk, src, 96, 96, True)
    return out


def _dialer_files(apk: ZipFile) -> dict[str, bytes]:
    p = "res/drawable-xxhdpi/"
    out: dict[str, bytes] = {}
    for name in ("dial_btn.png", "dial_btn_dark.png", "dial_call.png"):
        if _has_asset(apk, "theme/" + name):
            out[p + name] = render_theme_image(apk, "theme/" + name, 168, 168, True)
    return out


def _mms_files(apk: ZipFile) -> dict[str, bytes]:
    p = "res/drawable-xxhdpi/"
    out: dict[str, bytes] = {}
    for name in ("mms_bubble_out.png", "mms_bubble_in.png"):
        if _has_asset(apk, "theme/" + name):
            out[p + name] = render_theme_image(apk, "theme/" + name, 192, 96, True)
    return out


def _encode_transparent_168() -> bytes:
    buf = BytesIO()
    Image.new("RGBA", (168, 168), (0, 0, 0, 0)).save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def _encode_mask_168() -> bytes:
    im = Image.new("RGBA", (168, 168), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([28, 28, 139, 139], radius=24, fill=(0, 0, 0, 255))
    buf = BytesIO()
    im.save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def write_full_shell(apk: ZipFile, outer, fmt: str, samples: list[bytes],
                     work_dir: Path, zip_cls, dyn_meta: dict | None = None,
                     legacy_sw360_nptc: bool = False) -> int:
    m = load_meta(apk)
    modules = 0
    home_h = 2376 if fmt == "itz" else 2160
    home_prev = render_full_preview(apk, samples, m, "home", 1080, home_h, False)
    lock_prev = render_full_preview(apk, samples, m, "lock", 1080, home_h, False)

    if fmt in ("hwt", "hnt"):
        is_honor = fmt == "hnt"
        root_tag = "resources" if is_honor else "hwthemes"
        fw_mod = "framework-res-hnext" if is_honor else "framework-res-hwext"
        launcher_mod = "com.hihonor.android.launcher" if is_honor else "com.huawei.android.launcher"

        outer.put_bytes("wallpaper/home_wallpaper_0.jpg", render_theme_image(apk, WALL_HOME_LIGHT, 2160, 2160, False))
        outer.put_bytes("wallpaper/unlock_wallpaper_0.jpg", render_theme_image(apk, WALL_LOCK, 1080, 2160, False))
        outer.put_bytes("unlock/theme.xml", _huawei_unlock_xml(m), deflate=True)
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            outer.put_bytes("unlock/lock_clock_frame.png", render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, True))
        if _has_asset(apk, "theme/lock_badge.png"):
            outer.put_bytes("unlock/lock_badge.png", render_theme_image(apk, "theme/lock_badge.png", 160, 160, True))
        outer.put_bytes("preview/cover.jpg", render_full_preview(apk, samples, m, "home", 1080, 1920, False))
        outer.put_bytes("preview/icon_small.jpg", render_full_preview(apk, samples, m, "icons", 510, 345 if is_honor else 340, False))
        outer.put_bytes("preview/icon_small_1.jpg", render_full_preview(apk, samples, m, "icons", 640, 640, False))
        outer.put_bytes("preview/preview_icons_0.jpg", home_prev)
        outer.put_bytes("preview/preview_icons_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160, False))
        outer.put_bytes("preview/preview_unlock_0.jpg", lock_prev)
        outer.put_bytes("preview/preview_widget_0.jpg", home_prev)
        outer.put_bytes("preview/preview_widget_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160, False))
        land_prev = render_full_preview(apk, samples, m, "land", 2560, 1600, False)
        outer.put_bytes("preview/preview_land_icons_0.jpg", land_prev)
        outer.put_bytes("preview/preview_land_unlock_0.jpg", render_theme_image(apk, WALL_LAND, 2560, 1600, False))
        outer.put_bytes("preview/preview_land_widget_0.jpg", land_prev)

        _put_nested_zip(outer, fw_mod, work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _framework_colors(m, False, True)),
            "night/theme.xml": _color_xml(root_tag, _framework_colors(m, True, True)),
        })
        modules += 1

        l_files = {
            "theme.xml": _color_xml(root_tag, _launcher_colors(m, False, dyn_meta)),
            "night/theme.xml": _color_xml(root_tag, _launcher_colors(m, True, dyn_meta)),
            **_launcher_files(apk),
        }
        _put_nested_zip(outer, launcher_mod, work_dir, zip_cls, l_files)
        modules += 1

        _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _system_ui_colors(m, False)),
            "night/theme.xml": _color_xml(root_tag, _system_ui_colors(m, True)),
            **_sysui_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.settings", work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _settings_colors(m, False)),
            "night/theme.xml": _color_xml(root_tag, _settings_colors(m, True)),
            **_settings_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _contacts_colors(m, False)),
            "night/theme.xml": _color_xml(root_tag, _contacts_colors(m, True)),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _mms_colors(m, False)),
            "night/theme.xml": _color_xml(root_tag, _mms_colors(m, True)),
            **_mms_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.phone", work_dir, zip_cls, {
            "theme.xml": _color_xml(root_tag, _contacts_colors(m, False)),
            "night/theme.xml": _color_xml(root_tag, _contacts_colors(m, True)),
            **_dialer_files(apk),
        })
        modules += 1
        return modules

    if fmt == "mtz":
        lock_bg = render_theme_image(apk, WALL_LOCK, 1080, 2160, False)
        outer.put_bytes("wallpaper/default_wallpaper.jpg", render_theme_image(apk, WALL_HOME_LIGHT, 1080, 2160, False))
        outer.put_bytes("wallpaper/default_lock_wallpaper.jpg", lock_bg)
        outer.put_bytes("preview/preview_icons_0.jpg", home_prev)
        outer.put_bytes("preview/preview_launcher_0.jpg", home_prev)
        outer.put_bytes("preview/en_US_icons_0.jpg", home_prev)
        outer.put_bytes("preview/en_US_launcher_0.jpg", home_prev)
        outer.put_bytes("preview/preview_lockscreen_0.jpg", lock_prev)

        font_bytes = apk.read("assets/dynamic/digits.ttf") if _has_asset(apk, "dynamic/digits.ttf") else None
        has_font = bool(font_bytes)

        lock = {"advance/manifest.xml": _maml_lockscreen_xml(m, has_font), "advance/lock_bg.jpg": lock_bg}
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            lock["advance/lock_clock_frame.png"] = render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, True)
        if _has_asset(apk, "theme/lock_badge.png"):
            lock["advance/lock_badge.png"] = render_theme_image(apk, "theme/lock_badge.png", 160, 160, True)
        if has_font and font_bytes is not None:
            lock["advance/digits.ttf"] = font_bytes
        _put_nested_zip(outer, "lockscreen", work_dir, zip_cls, lock)
        modules += 1

        clock = {"advance/manifest.xml": _maml_clock_2x4_xml(m, has_font)}
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            clock["advance/lock_clock_frame.png"] = render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, True)
        if has_font and font_bytes is not None:
            clock["advance/digits.ttf"] = font_bytes
        _put_nested_zip(outer, "clock_2x4", work_dir, zip_cls, clock)
        modules += 1

        _put_nested_zip(outer, "com.miui.home", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _launcher_colors(m, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _launcher_colors(m, True)),
            **_launcher_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _system_ui_colors(m, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _system_ui_colors(m, True)),
            **_sysui_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "framework-miui-res", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _framework_colors(m, False, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _framework_colors(m, True, False)),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.settings", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _settings_colors(m, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _settings_colors(m, True)),
            **_settings_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _contacts_colors(m, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _contacts_colors(m, True)),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("MIUI_Theme_Values", _mms_colors(m, False)),
            "nightmode/theme_values.xml": _color_xml("MIUI_Theme_Values", _mms_colors(m, True)),
            **_mms_files(apk),
        })
        modules += 1
        return modules

    if fmt == "itz":
        lock_bg = render_theme_image(apk, WALL_LOCK, 1440, 3200, False)
        variant = m["styleVariant"]
        rad = m["folderCornerRadius"]
        accent_alpha = _with_alpha_hex(m["accent"], "80")
        outer.put_bytes("wallpaper/default_wallpaper.jpg", render_theme_image(apk, WALL_HOME_LIGHT, 1440, 3200, False))
        outer.put_bytes("wallpaper/default_lock_wallpaper.jpg", lock_bg)
        outer.put_bytes("wallpaper/default_wallpaper_dark.jpg", render_theme_image(apk, WALL_HOME_DARK, 1440, 3200, False))
        outer.put_bytes("wallpaper/default_wallpaper_fold.jpg", render_theme_image(apk, WALL_LAND, 2560, 1600, False))

        # Launcher assets (OriginOS 4-7 iconsize + inset black mask + framed bg + app_group_info.xml)
        outer.put_bytes("launcher/iconsize.xml", _vivo_iconsize_xml(m, False), deflate=True)
        outer.put_bytes("launcher/xxxhdpi/iconsize.xml", _vivo_iconsize_xml(m, True), deflate=True)
        outer.put_bytes(
            "launcher/app_group_info.xml",
            (
                "<AppGroupIcon>\n"
                '  <dimen name="app_group_display_size">136px</dimen>\n'
                '  <dimen name="icon_display_size">128px</dimen>\n'
                '  <dimen name="app_group_icon_display_size">50px</dimen>\n'
                '  <dimen name="app_group_icon_back_plane_size">78px</dimen>\n'
                "</AppGroupIcon>\n"
            ).encode("utf-8"),
            deflate=True,
        )
        raw_mask = _read_raw_if_present(apk, "theme/launcher_icon_mask.png")
        outer.put_bytes("launcher/icon_mask.png", raw_mask if raw_mask is not None else _encode_mask_168())
        trans_168 = _encode_transparent_168()
        trans_240_buf = BytesIO()
        Image.new("RGBA", (240, 240), (0, 0, 0, 0)).save(trans_240_buf, "PNG", compress_level=6)
        trans_240 = trans_240_buf.getvalue()
        raw_bg_solid = _read_raw_if_present(apk, "theme/launcher_icon_bg_solid.png")
        raw_bg_frost = _read_raw_if_present(apk, "theme/launcher_icon_bg_frost.png")
        raw_folder_dark = _read_raw_if_present(apk, "theme/launcher_icon_folder_dark.png")
        for slot in VIVO_BACKDROP_SLOTS:
            if raw_bg_solid is not None and slot in ("launcher/icon_bg_default.png", "launcher/icon_bg_one.png"):
                outer.put_bytes(slot, raw_bg_frost if raw_bg_frost is not None else raw_bg_solid)
            elif raw_bg_solid is not None and slot.startswith("launcher/icon_bg_"):
                outer.put_bytes(slot, raw_bg_solid)
            elif raw_bg_solid is not None and slot == "launcher/icon_cover.png":
                outer.put_bytes(slot, trans_240)
            else:
                outer.put_bytes(slot, trans_168)
        if raw_bg_solid is not None:
            outer.put_bytes("launcher/icon_pattern.png", raw_bg_solid)
        if raw_bg_frost is not None:
            outer.put_bytes("launcher/icon_folder_light.png", raw_bg_frost)
        if raw_folder_dark is not None:
            outer.put_bytes("launcher/icon_folder.png", raw_folder_dark)
        if _has_asset(apk, "theme/folder_bg.png"):
            fbg_256 = render_theme_image(apk, "theme/folder_bg.png", 256, 256, True)
            outer.put_bytes("launcher/folder_bg.png", fbg_256)
            outer.put_bytes("launcher/app_folder_icon.png", render_theme_image(apk, "theme/folder_bg.png", 230, 230, True))
            outer.put_bytes("launcher/folder_icon.png", render_theme_image(apk, "theme/folder_bg.png", 204, 204, True))
        if _has_asset(apk, "theme/folder_bg_dark.png"):
            outer.put_bytes("launcher/folder_bg_dark.png", render_theme_image(apk, "theme/folder_bg_dark.png", 256, 256, True))
        if raw_bg_solid is not None:
            for idx in range(1, 7):
                outer.put_bytes(f"launcher/folder_icon_cover_0{idx}.png", trans_240)
        else:
            cover_src = "theme/folder_icon_cover.png" if _has_asset(apk, "theme/folder_icon_cover.png") else ("theme/folder_bg.png" if _has_asset(apk, "theme/folder_bg.png") else None)
            if cover_src is not None:
                cover_204 = render_theme_image(apk, cover_src, 204, 204, True)
                for idx in range(1, 7):
                    outer.put_bytes(f"launcher/folder_icon_cover_0{idx}.png", cover_204)
        if _has_asset(apk, "theme/dock_bar_bg.png"):
            outer.put_bytes("launcher/launcher_bottom_bar_bg.png", render_theme_image(apk, "theme/dock_bar_bg.png", 1080, 240, True))
        if _has_asset(apk, "theme/indicator_active.png"):
            outer.put_bytes("launcher/page_indicator_focused.png", render_theme_image(apk, "theme/indicator_active.png", 48, 48, True))
        if _has_asset(apk, "theme/indicator_inactive.png"):
            outer.put_bytes("launcher/page_indicator_normal.png", render_theme_image(apk, "theme/indicator_inactive.png", 48, 48, True))

        # Previews & thumbnails
        home_png = render_full_preview(apk, samples, m, "home", 1080, 2376, True)
        outer.put_bytes("preview/preview_launcher_0.jpg", home_prev)
        outer.put_bytes("preview/preview_lockscreen_0.jpg", lock_prev)
        outer.put_bytes("preview/preview_launcher_1.png", home_png)
        outer.put_bytes("thumb/thumb_0.png", home_png)
        outer.put_bytes("thumbnail.png", render_full_preview(apk, samples, m, "home", 540, 720, True))

        # Real nested lockscreen -> lockscreen.itz -> lockscreen/1720772889149.zip
        ls_inner: dict[str, bytes] = {
            "lockInfo.xml": b'<?xml version="1.0" encoding="utf-8" standalone="yes"?><Ibimuyu><LockName>ToastLock</LockName></Ibimuyu>',
            "manifest.xml": _vivo_lockscreen_xml(m),
            "lock_bg.jpg": lock_bg,
        }
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            ls_inner["lock_clock_frame.png"] = render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, True)
        if _has_asset(apk, "theme/lock_badge.png"):
            ls_inner["lock_badge.png"] = render_theme_image(apk, "theme/lock_badge.png", 160, 160, True)
        for src_rel, dst_name, sz in (
            ("theme/clock_dial_day.png", "clock_dial_day.png", (420, 420)),
            ("theme/clock_hand_hour.png", "clock_hand_hour.png", (420, 420)),
            ("theme/clock_hand_minute.png", "clock_hand_minute.png", (420, 420)),
            ("theme/clock_hand_second.png", "clock_hand_second.png", (420, 420)),
            ("theme/lock_charge_icon.png", "lock_charge_icon.png", (80, 80)),
        ):
            if _has_asset(apk, src_rel):
                ls_inner[dst_name] = render_theme_image(apk, src_rel, sz[0], sz[1], True)
        ls_inner_zip = _build_nested_zip_bytes(work_dir, zip_cls, ls_inner)
        ls_itz_bytes = _build_nested_zip_bytes(work_dir, zip_cls, {
            "description.xml": _vivo_lockscreen_desc_xml(m),
            "lockscreen/1720772889149.zip": ls_inner_zip,
            "preview/preview_lockscreen_0.jpg": lock_prev,
        })
        _put_nested_zip(outer, "lockscreen", work_dir, zip_cls, {
            "lockscreen.itz": ls_itz_bytes,
            "bg.jpg": lock_bg,
        })
        modules += 1

        # SystemUI (Control Center tiles, 20-level battery sprites, sliders, statusbar, real <vivo_theme_values>)
        sysui_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("vivo_switcher_text_light", m["accent"]),
                ("color_internet_center_light", m["accent"]),
                ("vivo_upslide_background", m["surfaceDark"]),
                ("vivo_upslide_switcher_order_background", m["surfaceCardDark"]),
                ("vivo_upslide_switcher_order_area_background", m["surfaceCardDark"]),
                ("vivo_upslide_switcher_text_color_dark", m["textPrimaryDark"]),
                ("vivo_statusbar_expended_text_color", m["textPrimaryLight"]),
                ("vivo_battery_color_dark", m["textPrimaryLight"]),
                ("vivo_battery_color_light", "#FFFFFDF9"),
                ("vivo_battery_icon_color_dark", m["textPrimaryLight"]),
                ("vivo_battery_icon_color_light", "#FFFFFDF9"),
                ("vivo_battery_color_percent_in_dark", _with_alpha_hex(m["textPrimaryLight"], "B3")),
                ("vivo_battery_color_percent_in_light", "#B8FFFDF9"),
                ("vivo_battery_color_percent_in_light_full", "#FFFFFDF9"),
                ("vivo_battery_color_level_low", "#FFC94A38"),
                ("vivo_battery_color_save_mode", "#FFD48A2B"),
                ("vivo_battery_color_engine_charge", "#FF3B9A60"),
                ("vivo_battery_text_color_black", m["textPrimaryLight"]),
                ("vivo_battery_text_color_white", "#FFFFFDF9"),
                ("vivo_qs_tile_active_color_default", m["accent"]),
                ("vivo_qs_tile_color_blue", m["accent"]),
                ("vivo_theme_default", m["accent"]),
                ("vivo_highlight_text_color", m["accent"]),
                ("vivo_qs_tile_label_color", "#FFFFFBF5"),
                ("vivo_qs_tile_text_dark_color", m["textPrimaryLight"]),
                ("vivo_panel_floor_cover_color", _with_alpha_hex(m["surfaceLight"], "66")),
                ("vivo_panel_floor_cover_color_for_static_bg", _with_alpha_hex(m["surfaceLight"], "85")),
                ("vivo_panel_floor_cover_color_panel", _with_alpha_hex(m["surfaceLight"], "66")),
                ("vivo_panel_floor_cover_night_color", _with_alpha_hex(m["surfaceDark"], "99")),
                ("vivo_panel_floor_cover_normal_color", _with_alpha_hex(m["surfaceLight"], "9E")),
            ]),
        }
        for lvl in range(20):
            tag = f"{lvl:02d}"
            sysui_files[f"vivo_battery_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, False, m, kind="normal")
            sysui_files[f"vivo_battery_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, False, m, kind="normal")
            sysui_files[f"vivo_battery_charge_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, True, m, kind="charge")
            sysui_files[f"vivo_battery_charge_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, True, m, kind="charge")
            sysui_files[f"vivo_battery_engine_charge_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, True, m, engine_charge=True, kind="engine")
            sysui_files[f"vivo_battery_engine_charge_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, True, m, engine_charge=True, kind="engine")
            sysui_files[f"vivo_battery_flash_charge_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, True, m, kind="flash")
            sysui_files[f"vivo_battery_flash_charge_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, True, m, kind="flash")
            sysui_files[f"vivo_battery_percent_in_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, False, m, kind="percent_in")
            sysui_files[f"vivo_battery_percent_in_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, False, m, kind="percent_in")
            sysui_files[f"vivo_battery_percent_in_charge_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, True, m, kind="percent_in_charge")
            sysui_files[f"vivo_battery_percent_in_charge_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, True, m, kind="percent_in_charge")
            sysui_files[f"vivo_save_mode_battery_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, False, m, kind="save")
            sysui_files[f"vivo_save_mode_battery_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, False, m, kind="save")
            sysui_files[f"vivo_save_mode_battery_charge_20_{tag}_color.png"] = _render_vivo_battery(lvl, False, True, m, kind="save_charge")
            sysui_files[f"vivo_save_mode_battery_charge_20_{tag}_white.png"] = _render_vivo_battery(lvl, True, True, m, kind="save_charge")
        if _has_asset(apk, "theme/qs_tile_on.png") and _has_asset(apk, "theme/qs_tile_off.png"):
            qs_on_120 = render_theme_image(apk, "theme/qs_tile_on.png", 120, 120, True)
            qs_off_120 = render_theme_image(apk, "theme/qs_tile_off.png", 120, 120, True)
            for sw in VIVO_QS_SWITCHERS:
                sysui_files[f"vivo_upslide_switcher_{sw}_on.png"] = qs_on_120
                sysui_files[f"vivo_upslide_switcher_{sw}_off.png"] = qs_off_120
        br_bg = _render_card_nine_patch(120, 64, m["surfaceCardLight"], m["accent"], min(rad, 24), variant, 2, 12, 8)
        vol_dlg_u, vol_dlg_c = _render_card_nine_patch_pair(196, 196, m["surfaceCardLight"], m["indicatorInactive"], min(rad, 24), variant, 2, 12, 12)
        vol_pnl = _render_card_nine_patch(96, 84, m["surfaceCardLight"], m["indicatorInactive"], min(rad, 20), variant, 2, 10, 10)
        sb_bg_u, sb_bg_c = _render_clean_bar_pair(12, 65, m["surfaceLight"])
        sb_title_u, sb_title_c = _render_clean_bar_pair(60, 75, m["surfaceLight"])
        sysui_files["vivo_brightness_layout_background.9.png"] = br_bg
        sysui_files["vivo_volume_dialog_background.9.png"] = vol_dlg_u
        sysui_files["vivo_volume_panel_background.9.png"] = vol_pnl
        sysui_files["vivo_statusbar_background.9.png"] = sb_bg_u
        sysui_files["vivo_statusbar_title_bg.9.png"] = sb_title_u
        if legacy_sw360_nptc:
            sysui_files["res/drawable-sw360dp-xxhdpi/vivo_volume_dialog_background.9.png"] = vol_dlg_c
            sysui_files["res/drawable-sw360dp-xxhdpi/vivo_statusbar_background.9.png"] = sb_bg_c
            sysui_files["res/drawable-sw360dp-xxhdpi/vivo_statusbar_title_bg.9.png"] = sb_title_c
        sysui_files["vivo_upslide_seekbar_progress_background.9.png"] = _render_card_nine_patch(64, 16, m["qsInactiveBgLight"], m["qsInactiveBgLight"], 8, variant, 0, 4, 2)
        sysui_files["vivo_upslide_seekbar_progress_progress.9.png"] = _render_card_nine_patch(64, 16, m["accent"], m["accent"], 8, variant, 0, 4, 2)
        # Status bar companion icons (alarm, silent, vibrate)
        for src_rel, dst_name in (
            ("theme/status_alarm.png", "stat_sys_alarm.png"),
            ("theme/status_silent.png", "stat_sys_ringer_silent.png"),
            ("theme/status_vibrate.png", "stat_sys_ringer_vibrate.png"),
        ):
            raw_st = _read_raw_if_present(apk, src_rel)
            if raw_st is not None:
                sysui_files[dst_name] = raw_st
        # v9.0: keep native vector switches; only inject theme colors, music/footer bg, vol/*, power/*, lockscreen sprites.
        plugin_extra: dict[str, bytes] = {}
        # Volume panel glyphs (OS4 & OS6/7)
        vol_map = (
            ("media", ("vivo_volume_ic_audio_vol.png", "vivo_volume_ic_audio_bt.png"), "vivo_volume_ic_audio_vol_new"),
            ("media_mute", ("vivo_volume_ic_audio_vol_mute.png", "vivo_volume_ic_audio_bt_mute.png",
                            "vivo_volume_ic_audio_ring_notif_mute.png", "vivo_volume_ic_audio_noti_mute.png",
                            "vivo_volume_ic_ringer_silent.png"), "vivo_volume_ic_audio_vol_mute_new"),
            ("ring", ("vivo_volume_ic_audio_ring_notif.png", "vivo_volume_ic_audio_ring_notif_vibrate.png",
                      "vivo_volume_ic_ringer_nofi.png", "vivo_volume_ic_ringer_vibrate.png"), "vivo_volume_ic_audio_ring_notif_new"),
            ("noti", ("vivo_volume_ic_audio_noti.png",), "vivo_volume_ic_audio_noti_new"),
            ("clock", ("vivo_volume_ic_audio_clock.png", "vivo_volume_ic_audio_clock_mute.png"), "vivo_volume_ic_audio_clock_new"),
        )
        for v_kind, os4_names, os6_base in vol_map:
            v_light = _read_raw_if_present(apk, f"theme/vol/vol_{v_kind}_light.png")
            v_dark = _read_raw_if_present(apk, f"theme/vol/vol_{v_kind}_dark.png")
            if v_light is not None:
                for fn in os4_names:
                    plugin_extra[fn] = v_light
                    sysui_files[fn] = v_light
                plugin_extra[f"{os6_base}.png"] = v_light
                sysui_files[f"{os6_base}.png"] = v_light
            if v_dark is not None:
                plugin_extra[f"{os6_base}_dark.png"] = v_dark
                sysui_files[f"{os6_base}_dark.png"] = v_dark
        # Music tile & legacy footer volume card backgrounds
        raw_music_bg = _read_raw_if_present(apk, "theme/qs_music_tile_bg.png")
        if raw_music_bg is not None:
            plugin_extra["control_center_music_qs_tile_bg.png"] = raw_music_bg
        raw_footer_vol = _read_raw_if_present(apk, "theme/footer_volume_bg.png")
        if raw_footer_vol is not None:
            plugin_extra["vivo_footer_volume_bg.png"] = raw_footer_vol
        # Power Menu 4 icons (OS 4-7)
        for p_key, p_dst in POWER_MENU_MAP:
            raw_pw = _read_raw_if_present(apk, f"theme/power/{p_key}.png")
            if raw_pw is not None:
                sysui_files[p_dst] = raw_pw
                plugin_extra[p_dst] = raw_pw
        # Lockscreen native components (PIN, dots, shortcuts, unlock indicator, charge icon)
        for src_rel, p_names, s_names in (
            ("theme/lock_unlock_indicator_dark.png",
             ("vivo_keyguard_nature_unlock_indicator_dark.png", "vivo_keyguard_nature_unlock_indicator_dark_shaow.png"),
             ()),
            ("theme/lock_unlock_indicator_white.png",
             ("vivo_keyguard_nature_unlock_indicator_white.png", "vivo_keyguard_nature_unlock_indicator_white_shaow.png"),
             ()),
            ("theme/lock_pin_key_bg.png",
             ("keyguard_pin_key_bg.png",), ("keyguard_pin_key_bg.png",)),
            ("theme/lock_pin_dot_empty.png",
             ("keyguard_pin_dot_empty.png",), ("keyguard_pin_dot_empty.png",)),
            ("theme/lock_pin_dot_filled.png",
             ("keyguard_pin_dot_filled.png",), ("keyguard_pin_dot_filled.png",)),
            ("theme/lock_quick_bg.png",
             ("vivo_keyguard_shortcut_bg.png",), ("vivo_keyguard_shortcut_bg.png",)),
            ("theme/lock_charge_icon.png",
             ("vivo_keyguard_quick_charge_background.png",), ("vivo_keyguard_quick_charge_background.png",)),
        ):
            raw_ls = _read_raw_if_present(apk, src_rel)
            if raw_ls is not None:
                for fn in p_names:
                    plugin_extra[fn] = raw_ls
                for fn in s_names:
                    sysui_files[fn] = raw_ls
        _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, sysui_files)
        modules += 1

        # OriginOS 4-7 Control Center (com.vivo.systemuiplugin — whitelisted in mSupportGlobalThemePackagesFos)
        plugin_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(
                bools=[
                    ("new_style", True),
                    ("is_color_style", True),
                ],
                colors=[
                    ("vivo_qs_tile_active_color_default", m["accent"]),
                    ("vivo_qs_tile_color_blue", m["accent"]),
                    ("vivo_qs_tile_color_blue_normal", m["accent"]),
                    ("vivo_qs_tile_icon_color_them_default_on", m["accent"]),
                    ("vivo_qs_tile_icon_color_them_default_on2", "#FFD48A2B"),
                    ("vivo_qs_tile_icon_color_them_default_on8", m["accent"]),
                    ("vivo_qs_tile_whole_theme_main_color", m["accent"]),
                    ("vivo_qs_tile_whole_theme_main_color_local", m["accent"]),
                    ("vivo_qs_tile_whole_theme_icon_color_active", m["accent"]),
                    ("vivo_qs_tile_whole_theme_icon_color_active_local", m["accent"]),
                    ("vivo_qs_tile_whole_theme_22_bg_color_active", m["accent"]),
                    ("vivo_qs_tile_whole_theme_11_bg_color_active", _with_alpha_hex(m["surfaceCardLight"], "E6")),
                    ("vivo_qs_tile_whole_theme_12_bg_color_active", _with_alpha_hex(m["surfaceCardLight"], "E6")),
                    ("vivo_qs_tile_whole_theme_11_bg_color_inactive", _with_alpha_hex(m["accent"], "40")),
                    ("vivo_qs_tile_whole_theme_special_bg_color_inactive", _with_alpha_hex(m["accent"], "40")),
                    ("vivo_volume_default_color_blue", m["accent"]),
                    ("vigour_color_track_gradient_startcolor", m["accent"]),
                    ("vigour_color_track_gradient_startcolor_for_gray", m["accent"]),
                    ("vivo_volume_whole_theme_progress_color_light", m["accent"]),
                    ("vivo_volume_whole_theme_progress_color_dark", m["accent"]),
                    ("vivo_volume_whole_theme_background_color_light", _with_alpha_hex(m["qsInactiveBgLight"], "EB")),
                    ("vivo_volume_whole_theme_background_color_dark", _with_alpha_hex(m["qsInactiveBgDark"], "E6")),
                    ("vivo_volume_whole_theme_icon_color_light", m["textPrimaryLight"]),
                    ("vivo_volume_whole_theme_icon_color_dark", m["textPrimaryDark"]),
                    ("vivo_volume_whole_theme_sheet_bg_color_light", _with_alpha_hex(m["surfaceCardLight"], "F2")),
                    ("vivo_volume_whole_theme_sheet_bg_color_dark", _with_alpha_hex(m["surfaceCardDark"], "F2")),
                    ("vivo_volume_whole_theme_sheet_font_color_light", _with_alpha_hex(m["textPrimaryLight"], "CC")),
                    ("vivo_volume_whole_theme_sheet_font_color_dark", _with_alpha_hex(m["textPrimaryDark"], "E6")),
                    ("vivo_volume_whole_theme_tip_bg_color_light", _with_alpha_hex(m["surfaceCardLight"], "F5")),
                    ("vivo_volume_whole_theme_tip_bg_color_dark", _with_alpha_hex(m["surfaceCardDark"], "F5")),
                    ("vivo_volume_whole_theme_tip_font_color_light", m["textPrimaryLight"]),
                    ("vivo_volume_whole_theme_tip_font_color_dark", m["textPrimaryDark"]),
                    ("vivo_volume_whole_theme_tip_icon_color_light", m["textPrimaryLight"]),
                    ("vivo_volume_whole_theme_tip_icon_color_dark", m["accent"]),
                    ("vivo_volume_seekbar_color_for_blur_new", m["accent"]),
                    ("vivo_volume_seekbar_color_for_no_blur_new", m["accent"]),
                    ("vivo_volume_seekbar_color_for_gray", m["accent"]),
                    ("vivo_volume_seekbar_bg_color_for_brief_dialog_row_no_blur_new", _with_alpha_hex(m["qsInactiveBgLight"], "EB")),
                    ("vivo_volume_seekbar_bg_color_for_expand_dialog_row_blur_new", _with_alpha_hex(m["qsInactiveBgLight"], "EB")),
                    ("vivo_volume_seekbar_bg_color_for_expand_dialog_row_no_blur_new", _with_alpha_hex(m["qsInactiveBgLight"], "EB")),
                    ("vivo_volume_dialog_color_normal_new", _with_alpha_hex(m["surfaceCardLight"], "F2")),
                    ("vivo_volume_dialog_color_night_mode_new", _with_alpha_hex(m["surfaceCardDark"], "F2")),
                    ("vivo_volume_icon_color_for_light_mode_new", m["textPrimaryLight"]),
                    ("vivo_volume_icon_color_for_night_mode_new", m["textPrimaryDark"]),
                    ("vivo_volume_icon_color_for_theme", m["textPrimaryLight"]),
                    ("vivo_footer_volume_background_color", _with_alpha_hex(m["qsInactiveBgLight"], "EB")),
                    ("vivo_footer_volume_progress_color", m["accent"]),
                    ("vivo_qs_volume_detail_item_select_color", m["accent"]),
                    ("vivo_qs_tile_disable_color_default", _with_alpha_hex(m["surfaceCardLight"], "99")),
                    ("vivo_qs_tile_group_bg_color_active_theme_default", _with_alpha_hex(m["surfaceCardLight"], "F2")),
                    ("vivo_qs_focus_mode_bg_active_color", _with_alpha_hex(m["accent"], "E6")),
                    ("vivo_qs_focus_mode_bg_un_active_color", _with_alpha_hex(m["surfaceCardLight"], "CC")),
                    ("vivo_qs_music_bg_disabled_color", _with_alpha_hex(m["surfaceCardLight"], "E0")),
                    ("vivo_qs_tile_tint_active", "#FFFFFBF5"),
                    ("vivo_qs_tile_tint_inactive", m["textSecondaryLight"]),
                    ("vivo_qs_tile_icon_color_them_default_off", _with_alpha_hex(m["textPrimaryLight"], "99")),
                    ("vivo_qs_tile_text_color_active_theme_default", m["accent"]),
                    ("vivo_qs_tile_text_color_theme_default", m["textPrimaryLight"]),
                    ("vivo_qs_tile_label_color", "#FFFFFBF5"),
                    ("vivo_qs_tile_name_color", _with_alpha_hex(m["textPrimaryLight"], "99")),
                    ("vivo_qs_tile_text_dark_color", m["textPrimaryLight"]),
                    ("vivo_qs_brightness_detail_bar_background_color", _with_alpha_hex(m["qsInactiveBgLight"], "CC")),
                    ("vivo_qs_brightness_detail_bar_progress_color", m["surfaceCardLight"]),
                    ("vivo_qs_brightness_slide_mirror_bg", _with_alpha_hex(m["qsInactiveBgLight"], "99")),
                    ("vivo_volume_row_slide_background", _with_alpha_hex(m["qsInactiveBgLight"], "CC")),
                    ("vivo_volume_dialog_color_normal", m["surfaceCardLight"]),
                    ("vivo_volume_dialog_icon_frame_color_normal", m["surfaceCardLight"]),
                    ("vivo_panel_floor_cover_color", _with_alpha_hex(m["surfaceLight"], "66")),
                    ("vivo_panel_floor_cover_color_for_static_bg", _with_alpha_hex(m["surfaceLight"], "85")),
                    ("vivo_panel_floor_cover_color_panel", _with_alpha_hex(m["surfaceLight"], "66")),
                    ("vivo_panel_floor_cover_night_color", _with_alpha_hex(m["surfaceDark"], "99")),
                    ("vivo_panel_floor_cover_normal_color", _with_alpha_hex(m["surfaceLight"], "9E")),
                    *_qs_battery_colors(m),
                    ("vivo_battery_color_dark", m["textPrimaryLight"]),
                    ("vivo_battery_color_light", "#FFFFFDF9"),
                    ("vivo_battery_icon_color_dark", m["textPrimaryLight"]),
                    ("vivo_battery_icon_color_light", "#FFFFFDF9"),
                    ("vivo_battery_color_percent_in_dark", _with_alpha_hex(m["textPrimaryLight"], "B3")),
                    ("vivo_battery_color_percent_in_light", "#B8FFFDF9"),
                    ("vivo_battery_color_percent_in_light_full", "#FFFFFDF9"),
                    ("vivo_battery_color_level_low", "#FFC94A38"),
                    ("vivo_battery_color_save_mode", "#FFD48A2B"),
                    ("vivo_battery_color_engine_charge", "#FF3B9A60"),
                    ("vivo_battery_text_color_black", m["textPrimaryLight"]),
                    ("vivo_battery_text_color_white", "#FFFFFDF9"),
                    ("vivo_theme_default", m["accent"]),
                    ("vivo_highlight_text_color", m["accent"]),
                    ("vivo_qs_music_blue_white_color", m["accent"]),
                    ("vivo_qs_tile_text_color_active_theme_blue_green", "#FFFFFBF5"),
                    ("vivo_qs_focus_mode_bg_active_color_for_style_two", _with_alpha_hex(m["accent"], "E6")),
                    ("vivo_qs_focus_mode_bg_un_active_color_for_style_two", _with_alpha_hex(m["surfaceCardLight"], "CC")),
                    ("vivo_qs_focus_mode_title_active_color", m["textPrimaryLight"]),
                    ("vivo_qs_focus_mode_title_un_active_color", _with_alpha_hex(m["textPrimaryLight"], "87")),
                    ("vivo_qs_tile_color_disabled", _with_alpha_hex(m["surfaceCardLight"], "A6")),
                    ("vivo_volume_row_header_text_color", m["textPrimaryLight"]),
                    ("vivo_volume_icon_color_for_night_mode", m["textPrimaryDark"]),
                ],
            ),
            **plugin_extra,
        }
        _put_nested_zip(outer, "com.vivo.systemuiplugin", work_dir, zip_cls, plugin_files)
        modules += 1

        warm_card = _blend_hex(m["surfaceLight"], m["accent"], 0.04)
        clock_card = _blend_hex(m["surfaceLight"], m["accent"], 0.05)

        # Global vivo framework (full-bleed crafted canvases, real switches, styled cards/bars/dialogs/controls)
        def _put_vivo_pair(name: str, pair: tuple[bytes, bytes]):
            vivo_files[name] = pair[0]
            if legacy_sw360_nptc:
                vivo_files[f"res/drawable-sw360dp-xxhdpi/{name}"] = pair[1]

        vivo_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(
                dimens=[("vigour_bool_btn_hand_maxwidth", "0dp")],
                drawables=[
                    ("preference_background_color", warm_card),
                    ("search_resoult_bg_light", m["surfaceLight"]),
                    ("search_resoult_bg_dark", m["surfaceDark"]),
                ],
                colors=[
                    ("originui_vclickdrawable_card_click_background_global_theme", "#00FFFFFF"),
                    ("vivo_window_statusbar_bg_color", m["surfaceLight"]),
                    ("window_Title_Shadow_Color_light", "#00000000"),
                    ("window_Title_Shadow_Color_dark", "#00000000"),
                    ("windowTitleShadowColor", "#00000000"),
                    ("window_Title_Color_light", m["textPrimaryLight"]),
                    ("window_Title_Color_dark", m["textPrimaryDark"]),
                    ("windowTitleColor", m["textPrimaryLight"]),
                    ("title_btn_text_defualt_normal_light", m["accent"]),
                    ("title_btn_text_defualt_normal_dark", m["accent"]),
                    ("title_btn_text_defualt_normal", m["accent"]),
                    ("title_btn_text_defualt_pressed_light", accent_alpha),
                    ("title_btn_text_defualt_pressed_dark", accent_alpha),
                    ("title_btn_text_defualt_pressed", accent_alpha),
                    ("color_communication_center_light", m["accent"]),
                    ("color_communication_center_dark", m["accent"]),
                    ("color_communication_center_normal", m["accent"]),
                    ("color_communication_center_pressed", accent_alpha),
                    ("color_communication_center_disabled", accent_alpha),
                    ("color_personal_center_light", m["accent"]),
                    ("color_personal_center_dark", m["accent"]),
                    ("color_persional_center_normal", m["accent"]),
                    ("color_persional_center_pressed", accent_alpha),
                    ("color_persional_center_disabled", accent_alpha),
                    ("color_internet_center_light", m["accent"]),
                    ("color_internet_center_dark", m["accent"]),
                    ("color_internet_center_normal", m["accent"]),
                    ("color_internet_center_pressed", accent_alpha),
                    ("color_internet_center_disabled", accent_alpha),
                    ("color_multimedia_center_light", m["accent"]),
                    ("color_multimedia_center_dark", m["accent"]),
                    ("color_multimedia_center_normal", m["accent"]),
                    ("color_multimedia_center_pressed", accent_alpha),
                    ("color_multimedia_center_disabled", accent_alpha),
                    ("selected_item_color_light", m["accent"]),
                    ("selected_item_color_dark", m["accent"]),
                    ("vivoSelectedItemColor", m["accent"]),
                    ("contextmenu_item_textmore_normal_light", m["accent"]),
                    ("contextmenu_item_textmore_normal_dark", m["accent"]),
                    ("contextmenu_item_textmore_normal", m["accent"]),
                    ("contextmenu_item_textmore_pressed_light", accent_alpha),
                    ("contextmenu_item_textmore_pressed_dark", accent_alpha),
                    ("contextmenu_item_textmore_pressed", accent_alpha),
                    ("primary_text_normal_light", m["textPrimaryLight"]),
                    ("primary_text_normal_dark", m["textPrimaryDark"]),
                    ("preference_title_text_color", m["textPrimaryLight"]),
                    ("text_normal_color", m["textPrimaryLight"]),
                    ("secondary_text_normal_light", m["textSecondaryLight"]),
                    ("secondary_text_normal_dark", m["textSecondaryDark"]),
                    ("preference_summary_text_color", m["textSecondaryLight"]),
                    ("vivoPreferenceCatetoryColor", m["accent"]),
                    ("vivoPreferenceCatetoryColorLight", m["accent"]),
                    ("vivoPreferenceCatetoryColorDark", m["accent"]),
                    ("vivoPreferenceSummaryColor", m["textSecondaryLight"]),
                    ("vivoPreferenceSummaryColorLight", m["textSecondaryLight"]),
                    ("vivoPreferenceSummaryColorDark", m["textSecondaryDark"]),
                    ("dialog_title_color", m["textPrimaryLight"]),
                    ("dialog_text_color", m["textSecondaryLight"]),
                    ("dialog_btn_text_normal_light", m["accent"]),
                    ("dialog_btn_text_normal_dark", m["accent"]),
                    ("dialog_btn_text_normal", m["accent"]),
                    ("edittext_hint_color_light", m["textSecondaryLight"]),
                    ("edittext_hint_color_dark", m["textSecondaryDark"]),
                    ("round_edittext_color_light", m["textPrimaryLight"]),
                    ("round_edittext_color_dark", m["textPrimaryDark"]),
                ],
            ),
        }
        win_l_1600 = _render_image_nine_patch(apk, UI_BG_LIGHT, 720, 1600, m["surfaceLight"])
        win_l_1600_c = _render_image_compiled_nine_patch(apk, UI_BG_LIGHT, 720, 1600, m["surfaceLight"])
        win_d_1600 = _render_image_nine_patch(apk, UI_BG_DARK, 720, 1600, m["surfaceDark"])
        win_d_1600_c = _render_image_compiled_nine_patch(apk, UI_BG_DARK, 720, 1600, m["surfaceDark"])
        win_l_19x5 = _render_image_nine_patch(apk, UI_BG_LIGHT, 720, 1560, m["surfaceLight"])
        win_l_20x5 = _render_image_nine_patch(apk, UI_BG_LIGHT, 720, 1640, m["surfaceLight"])
        ui_bg_l_png = render_theme_image(apk, UI_BG_LIGHT, 1080, 2400, True) if _has_asset(apk, UI_BG_LIGHT) else None
        ui_bg_d_png = render_theme_image(apk, UI_BG_DARK, 1080, 2400, True) if _has_asset(apk, UI_BG_DARK) else None
        if ui_bg_l_png is not None:
            vivo_files["vigour_window_bg_light.png"] = ui_bg_l_png
            vivo_files["vigour_window_settting_background_light.png"] = ui_bg_l_png
        if ui_bg_d_png is not None:
            vivo_files["vigour_window_bg_dark.png"] = ui_bg_d_png
            vivo_files["vigour_window_settting_background_dark.png"] = ui_bg_d_png
        _put_vivo_pair("vigour_window_bg_light.9.png", (win_l_1600, win_l_1600_c))
        _put_vivo_pair("vigour_window_bg_dark.9.png", (win_d_1600, win_d_1600_c))
        vivo_files["res/drawable-19x5-9/vigour_window_bg_light.9.png"] = win_l_19x5
        vivo_files["res/drawable-20x5-9/vigour_window_bg_light.9.png"] = win_l_20x5
        _put_vivo_pair("vigour_window_settting_background_light.9.png", (win_l_1600, win_l_1600_c))
        _put_vivo_pair("vigour_window_settting_background_dark.9.png", (win_d_1600, win_d_1600_c))
        vivo_files["res/drawable-19x5-9/vigour_window_settting_background_light.9.png"] = win_l_19x5
        vivo_files["res/drawable-20x5-9/vigour_window_settting_background_light.9.png"] = win_l_20x5

        _put_vivo_pair("vigour_activity_title_bar_bg_light.9.png", _render_clean_bar_pair(176, 138, m["surfaceLight"]))
        _put_vivo_pair("vigour_activity_title_bar_bg_dark.9.png", _render_clean_bar_pair(176, 138, m["surfaceDark"]))
        _put_vivo_pair("vigour_bottom_bar_bg_light.9.png", _render_clean_bar_pair(176, 138, warm_card, "#18261E18", True))
        _put_vivo_pair("vigour_bottom_bar_bg_dark.9.png", _render_clean_bar_pair(176, 138, m["surfaceCardDark"], "#20FFFFFF", True))

        card_r = min(rad, 28)
        pref_176_t = _render_transparent_nine_patch_pair(176, 138)
        pref_50_t = _render_transparent_nine_patch_pair(50, 140)
        _put_vivo_pair("vigour_preference_round_bg_light.9.png", pref_176_t)
        _put_vivo_pair("vigour_preference_round_bg_dark.9.png", pref_176_t)
        _put_vivo_pair("vigour_preference_round_bg_selected_light.9.png", _render_card_nine_patch_pair(176, 138, m["mmsBubbleInLight"], m["mmsBubbleInLight"], card_r, variant, 0, 20, 12))
        _put_vivo_pair("vigour_preference_round_bg_selected_dark.9.png", _render_card_nine_patch_pair(176, 138, m["mmsBubbleInDark"], m["mmsBubbleInDark"], card_r, variant, 0, 20, 12))
        _put_vivo_pair("vigour_preference_bottom_bg_light.9.png", pref_176_t)
        _put_vivo_pair("vigour_preference_bottom_bg_dark.9.png", pref_176_t)
        _put_vivo_pair("vigour_preference_bottom_bg_selected_light.9.png", _render_card_nine_patch_pair(176, 138, m["mmsBubbleInLight"], m["mmsBubbleInLight"], card_r, variant, 0, 20, 12))
        _put_vivo_pair("vigour_preference_bottom_bg_selected_dark.9.png", _render_card_nine_patch_pair(176, 138, m["mmsBubbleInDark"], m["mmsBubbleInDark"], card_r, variant, 0, 20, 12))
        _put_vivo_pair("vigour_preference_top_bg_normal_light.9.png", pref_50_t)
        _put_vivo_pair("vigour_preference_top_bg_normal_dark.9.png", pref_50_t)
        _put_vivo_pair("vigour_preference_top_bg_selected_light.9.png", _render_card_nine_patch_pair(50, 140, m["mmsBubbleInLight"], m["mmsBubbleInLight"], card_r, variant, 0, 12, 12))
        _put_vivo_pair("vigour_preference_top_bg_selected_dark.9.png", _render_card_nine_patch_pair(50, 140, m["mmsBubbleInDark"], m["mmsBubbleInDark"], card_r, variant, 0, 12, 12))
        _put_vivo_pair("vigour_preference_unround_bg_light.9.png", pref_50_t)
        _put_vivo_pair("vigour_preference_unround_bg_dark.9.png", pref_50_t)
        search_l_pair = _render_soft_pill_pair(160, 90, "#F2FAF3E8", "#288C6D53", 44)
        search_d_pair = _render_soft_pill_pair(160, 90, "#CC26201C", "#2EFFFFFF", 44)
        _put_vivo_pair("vigour_list_search_bg_normal_light.9.png", search_l_pair)
        _put_vivo_pair("vigour_list_search_bg_normal_dark.9.png", search_d_pair)
        _put_vivo_pair("vigour_list_search_bar_bg_light.9.png", search_l_pair)
        dlg_l_pair = _render_card_nine_patch_pair(160, 120, m["surfaceCardLight"], m["accent"], card_r, variant, 3, 20, 14)
        dlg_d_pair = _render_card_nine_patch_pair(160, 120, m["surfaceCardDark"], m["accent"], card_r, variant, 3, 20, 14)
        dlg_l_src9 = _read_raw_if_present(apk, "theme/dialog_full_light.9.png") or dlg_l_pair[0]
        dlg_d_src9 = _read_raw_if_present(apk, "theme/dialog_full_dark.9.png") or dlg_d_pair[0]
        dlg_l_out = (dlg_l_src9, dlg_l_pair[1])
        dlg_d_out = (dlg_d_src9, dlg_d_pair[1])
        for part in ("full", "top", "middle", "bottom"):
            _put_vivo_pair(f"vigour_dialog_{part}_light.9.png", dlg_l_out)
            _put_vivo_pair(f"vigour_dialog_{part}_dark.9.png", dlg_d_out)
        _put_vivo_pair("vigour_dialog_full_light_os2.9.png", dlg_l_out)
        for src_rel, dst_name in (
            ("theme/dialog_close_light.png", "vigour_dialog_close_btn_light.png"),
            ("theme/dialog_close_dark.png", "vigour_dialog_close_btn_dark.png"),
        ):
            raw_cl = _read_raw_if_present(apk, src_rel)
            if raw_cl is not None:
                vivo_files[dst_name] = raw_cl
        vivo_files["vigour_divider_horizontal_light.9.png"] = _render_solid_nine_patch(24, 2, m["indicatorInactive"])
        vivo_files["vigour_divider_horizontal_dark.9.png"] = _render_solid_nine_patch(24, 2, m["qsInactiveBgDark"])

        # Real OriginOS switch controls (bg on/off + OS4/OS6-7 aliases + 0-npTc thumb + handleft/handright)
        for src_name, dst_base, sz in (
            ("theme/switch_track_on.png", "vigour_bool_btn_bg_on", (150, 90)),
            ("theme/switch_track_off.png", "vigour_bool_btn_bg_off", (150, 90)),
            ("theme/switch_thumb_normal.png", "vigour_bool_btn_hand_normal", (60, 60)),
            ("theme/switch_thumb_disabled.png", "vigour_bool_btn_hand_disabled", (60, 60)),
            ("theme/check_on.png", "vigour_btn_check_on_normal", (117, 116)),
            ("theme/check_off.png", "vigour_btn_check_off_normal", (117, 116)),
            ("theme/radio_on.png", "vigour_btn_radio_on_normal", (117, 116)),
            ("theme/radio_off.png", "vigour_btn_radio_off_normal", (117, 116)),
            ("theme/seek_thumb.png", "vigour_seek_thumb_normal", (88, 88)),
        ):
            if _has_asset(apk, src_name):
                img_bytes = render_theme_image(apk, src_name, sz[0], sz[1], True)
                vivo_files[f"{dst_base}_light.png"] = img_bytes
                vivo_files[f"{dst_base}_dark.png"] = img_bytes
        sw_on_raw = _read_raw_if_present(apk, "theme/switch_track_on.png")
        sw_off_raw = _read_raw_if_present(apk, "theme/switch_track_off.png")
        if sw_on_raw is not None:
            vivo_files["vigour_bool_btn_bg_press.png"] = sw_on_raw
            vivo_files["vigour_switch_btn_bg_on_light.png"] = sw_on_raw
        if sw_off_raw is not None:
            vivo_files["vigour_bool_btn_bg_normal.png"] = sw_off_raw
            vivo_files["vigour_switch_btn_bg_off_light.png"] = sw_off_raw
        th_n9 = _read_raw_if_present(apk, "theme/switch_thumb_normal.9.png")
        if th_n9 is not None:
            vivo_files["vigour_bool_btn_hand_normal_light.9.png"] = th_n9
            vivo_files["vigour_bool_btn_hand_normal_dark.9.png"] = th_n9
            vivo_files["vigour_switch_btn_hand_normal_light.9.png"] = th_n9
        th_d9 = _read_raw_if_present(apk, "theme/switch_thumb_disabled.9.png")
        if th_d9 is not None:
            vivo_files["vigour_bool_btn_hand_disabled_light.9.png"] = th_d9
            vivo_files["vigour_bool_btn_hand_disabled_dark.9.png"] = th_d9
        hl_buf = BytesIO()
        Image.new("RGBA", (6, 42), (0, 0, 0, 0)).save(hl_buf, "PNG", compress_level=6)
        hr_buf = BytesIO()
        Image.new("RGBA", (31, 31), (0, 0, 0, 0)).save(hr_buf, "PNG", compress_level=6)
        for state in ("normal", "disabled"):
            for mode_tag in ("light", "dark"):
                vivo_files[f"vigour_bool_btn_handleft_{state}_{mode_tag}.png"] = hl_buf.getvalue()
                vivo_files[f"vigour_bool_btn_handright_{state}_{mode_tag}.png"] = hr_buf.getvalue()
        _put_nested_zip(outer, "vivo", work_dir, zip_cls, vivo_files)
        modules += 1

        # Launcher (real <vivo_theme_values>: dark-ink icon_title_color, badge_bg_color, dialogs & popups)
        fb_u, fb_c = _render_card_nine_patch_pair(220, 259, m["folderBgLight"], "#73FFF6E8", 36, variant, 2, 18, 18)
        launcher_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("icon_title_shadow_color", "#00FFFFFF"),
                ("icon_title_color", m["folderTextLight"]),
                ("icon_title_color_black_style", m["folderTextLight"]),
                ("badge_bg_color", m["accent"]),
                ("internal_widget_management_primary_color", m["textPrimaryLight"]),
                ("internal_widget_management_secondary_color", m["textSecondaryLight"]),
                ("internal_widget_management_already_installed_color", m["accent"]),
                ("internal_widget_management_need_install_color", m["textSecondaryLight"]),
            ]),
            "folder_background.9.png": fb_u,
            "originui_dialog_background_rom13_5.9.png": dlg_l_src9,
            "originui_sheet_bg_rom14_0.9.png": dlg_l_src9,
            "vigour_dialog_full_light.9.png": dlg_l_src9,
            "launcher_vigour_popup_background.9.png": dlg_l_pair[0],
            "launcher_vigour_popup_background_night.9.png": dlg_d_pair[0],
        }
        if legacy_sw360_nptc:
            launcher_files["res/drawable-sw360dp-xxhdpi/folder_background.9.png"] = fb_c
        _put_nested_zip(outer, "com.bbk.launcher2", work_dir, zip_cls, launcher_files)
        modules += 1

        # Settings (real <vivo_theme_values> + OS 4-7 category icons + About Phone ROM 14-17 banners)
        settings_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("preference_background_color", warm_card),
                ("origin_settings_bg", "#00000000"),
                ("origin_settings_bg_rom13", "#00000000"),
                ("origin_settings_bg_rom15", "#00000000"),
                ("origin_settings_bg_rom16", "#00000000"),
                ("preference_card_background_rom15_0", warm_card),
                ("preference_card_background_rom16_0", warm_card),
                ("originui_vtoolbar_aiosbg_color_light", m["surfaceLight"]),
                ("originui_vtoolbar_aiosbg_color_dark", m["surfaceDark"]),
                ("dashboard_summary_color", m["textSecondaryLight"]),
            ]),
            "divider_62dip.9.png": _render_solid_nine_patch(64, 2, m["indicatorInactive"]),
        }
        for src_key, dst_names, sz in (
            ("display", ("ic_settings_display_high.png", "ic_settings_display_low.png", "ic_settings_display.png",
                         "ic_settings_light_item.png", "ic_settings_theme_item.png", "com_android_systemui.png"), 96),
            ("sound", ("ic_settings_sound_high.png", "ic_settings_sound_low.png", "ic_settings_sound_item.png"), 96),
            ("wifi", ("ic_settings_network.png", "ic_settings_network_item.png", "ic_settings_wifi_bbk_item.png",
                      "ic_extra_network_connection_settings.png", "ic_settings_satellite_communication.png",
                      "ic_settings_network_disable.png"), 96),
            ("bt", ("ic_settings_bluetooth.png", "ic_settings_bluetooth_item.png"), 96),
            ("battery", ("ic_settings_battery_white.png", "com_iqoo_powersaving.png"), 96),
            ("storage", ("ic_settings_memory.png", "ic_settings_ram_item.png"), 96),
            ("security", ("ic_settings_security.png", "ic_vivo_privacy.png", "ic_application_permission_settings.png"), 96),
            ("aod", ("ic_settings_aod.png",), 96),
            ("finger_face", ("ic_settings_finger_face.png", "ic_settings_finger.png", "ic_settings_face.png"), 96),
            ("game", ("ic_settings_game.png",), 96),
            ("jovi", ("ic_settings_jovi.png", "ic_ai_settings.png"), 96),
            ("accounts", ("ic_settings_accounts.png", "ic_settings_account_item.png", "ic_wallet_and_payment.png"), 96),
            ("accessibility", ("ic_settings_accessibility.png", "ic_shortcut_accessibility_settings.png", "ic_settings_screentime.png"), 96),
            ("about", ("ic_settings_about_device.png", "ic_about_phone.png", "ic_settings_airplane_item.png",
                       "ic_settings_backup.png", "ic_settings_date_time.png", "ic_settings_language.png",
                       "ic_settings_location.png", "ic_settings_emergency.png", "ic_settings_general_item.png"), 96),
            ("update", ("ic_system_management_settings.png", "ic_system_update.png", "ic_system_update_1.png"), 96),
            ("fan", ("ic_cooling_fan_image.png", "set_fan_light_layer0.png", "set_fan_layer1.png"), 144),
        ):
            src_rel = f"theme/settings/{src_key}.png"
            if _has_asset(apk, src_rel):
                ic_bytes = render_theme_image(apk, src_rel, sz, sz, True)
                for fn in dst_names:
                    settings_files[fn] = ic_bytes
        trans_84_buf = BytesIO()
        Image.new("RGBA", (84, 84), (0, 0, 0, 0)).save(trans_84_buf, "PNG", compress_level=6)
        trans_84 = trans_84_buf.getvalue()
        for tfn in ("ic_system_update_2.png", "set_fan_light_layer1.png", "set_fan_light_layer2.png"):
            settings_files[tfn] = trans_84
        if _has_asset(apk, "theme/settings/wifi.png"):
            wifi_ic = render_theme_image(apk, "theme/settings/wifi.png", 72, 72, True)
            for lvl in range(1, 5):
                settings_files[f"ic_wifi_{lvl}_share.png"] = wifi_ic
                settings_files[f"ic_wifi_{lvl}_wifi6.png"] = wifi_ic
                settings_files[f"ic_wifi_{lvl}_wifi6_rom13.png"] = wifi_ic
                settings_files[f"ic_wifi_lock_signal_{lvl}_rom13.png"] = wifi_ic
        if _has_asset(apk, "theme/settings/bt.png"):
            bt_ic = render_theme_image(apk, "theme/settings/bt.png", 72, 72, True)
            for bn in ("ic_bt_default_image.png", "ic_bt_headphones_a2dp.png", "ic_bt_headset_hfp.png", "ic_bt_cellphone.png", "ic_bt_laptop.png"):
                settings_files[bn] = bt_ic
        if _has_asset(apk, "theme/settings/security.png"):
            sec_ic = render_theme_image(apk, "theme/settings/security.png", 72, 72, True)
            settings_files["lock.png"] = sec_ic
            settings_files["key.png"] = sec_ic
        if _has_asset(apk, "theme/settings/about.png"):
            settings_files["ic_scan.png"] = render_theme_image(apk, "theme/settings/about.png", 72, 72, True)
        ab_os_webp = _read_raw_if_present(apk, "theme/about_banner_os.webp")
        ab_glow_webp = _read_raw_if_present(apk, "theme/about_banner_glow.webp")
        if ab_os_webp is not None:
            for nm in ("about_phone_origin_os_rom14", "about_phone_origin_os_rom15", "about_phone_origin_os_rom16",
                       "about_phone_origin_os_rom16_bg", "about_phone_origin_os_rom17", "CJo", "UU2"):
                settings_files[f"{nm}.webp"] = ab_os_webp
        if ab_glow_webp is not None:
            for nm in ("about_phone_origin_os_rom14_land", "about_phone_origin_os_rom15_land",
                       "about_phone_origin_os_rom16_land", "about_phone_origin_os_rom17_land", "To8", "mkk"):
                settings_files[f"{nm}.webp"] = ab_glow_webp
        if _has_asset(apk, "theme/about_banner_os.png"):
            ab_png = render_theme_image(apk, "theme/about_banner_os.png", 1248, 824, True)
            for nm in ("about_phone_origin_os_rom14", "about_phone_origin_os_rom15", "about_phone_origin_os_rom16",
                       "about_phone_origin_os_rom16_bg", "about_phone_origin_os_rom17", "CJo", "UU2"):
                settings_files[f"{nm}.png"] = ab_png
        if _has_asset(apk, "theme/about_banner_glow.png"):
            ag_png = render_theme_image(apk, "theme/about_banner_glow.png", 1440, 995, True)
            for nm in ("about_phone_origin_os_rom14_land", "about_phone_origin_os_rom15_land",
                       "about_phone_origin_os_rom16_land", "about_phone_origin_os_rom17_land", "To8", "mkk"):
                settings_files[f"{nm}.png"] = ag_png
        _put_nested_zip(outer, "com.android.settings", work_dir, zip_cls, settings_files)
        modules += 1

        # Shared full-size Dialpad & Tab art for both Dialer & Contacts
        shared_dial_imgs: dict[str, bytes] = {}
        if _has_asset(apk, "theme/dialpad_bg.png"):
            dp_full = render_theme_image(apk, "theme/dialpad_bg.png", 1080, 612, True)
            for dn in (
                "bbk_dialpad_background.png",
                "bbk_dialpad_background_small.png",
                "bbk_dialpad_background_small_down.png",
                "bbk_dialpad_background_stroke.png",
                "bbk_dialpad_background_small_stroke.png",
                "bbk_dialpad_background_small_down_stroke.png",
                "dialer_bbk_dialpad_background.png",
                "dialer_bbk_dialpad_background_stroke.png",
            ):
                shared_dial_imgs[dn] = dp_full
        key_src = "theme/dial_key_sel.png" if _has_asset(apk, "theme/dial_key_sel.png") else ("theme/dial_btn.png" if _has_asset(apk, "theme/dial_btn.png") else None)
        if key_src is not None:
            dk_bytes = render_theme_image(apk, key_src, 360, 153, True)
            for k in ("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "star", "pound"):
                shared_dial_imgs[f"bbk_dialer_{k}_sel.png"] = dk_bytes
                shared_dial_imgs[f"dialer_bbk_dialer_{k}_sel.png"] = dk_bytes
        if _has_asset(apk, "theme/dial_call_pill.png"):
            cp_nor = render_theme_image(apk, "theme/dial_call_pill.png", 361, 132, True)
            cp_sel = render_theme_image(apk, "theme/dial_call_pill_sel.png", 361, 132, True) if _has_asset(apk, "theme/dial_call_pill_sel.png") else cp_nor
            shared_dial_imgs["bbk_dialer_call.png"] = cp_nor
            shared_dial_imgs["bbk_dialer_call_sel.png"] = cp_sel
            shared_dial_imgs["bg_dialpad_call_default.png"] = render_theme_image(apk, "theme/dial_call_pill.png", 420, 186, True)
            sim_pill = render_theme_image(apk, "theme/dial_call_pill.png", 306, 186, True)
            shared_dial_imgs["bg_dialpad_call_sim1.png"] = sim_pill
            shared_dial_imgs["bg_dialpad_call_sim2.png"] = sim_pill
        elif _has_asset(apk, "theme/dial_call.png"):
            dc_bytes = render_theme_image(apk, "theme/dial_call.png", 168, 168, True)
            shared_dial_imgs["bg_dialpad_call_default.png"] = dc_bytes
            shared_dial_imgs["bg_dialpad_call_sim1.png"] = dc_bytes
        if _has_asset(apk, "theme/dial_call_fab.png"):
            shared_dial_imgs["ic_dialpad_call_default.png"] = render_theme_image(apk, "theme/dial_call_fab.png", 228, 228, True)
            fab_198 = render_theme_image(apk, "theme/dial_call_fab.png", 198, 198, True)
            shared_dial_imgs["ic_theme_os2_bbk_dialer_call.png"] = fab_198
            shared_dial_imgs["ic_theme_os2_bbk_dialer_call_press.png"] = fab_198
        if _has_asset(apk, "theme/dial_del.png"):
            del_128 = render_theme_image(apk, "theme/dial_del.png", 128, 128, True)
            shared_dial_imgs["bbk_dialer_del.png"] = del_128
            shared_dial_imgs["bbk_dialer_del_gray.png"] = del_128
            shared_dial_imgs["bbk_dialer_del_sel.png"] = del_128
        for tab_name in ("dialer", "contact", "collect"):
            nor_rel = f"theme/dial_tab_{tab_name}_nor.png"
            sel_rel = f"theme/dial_tab_{tab_name}_sel.png"
            if _has_asset(apk, nor_rel):
                shared_dial_imgs[f"theme_bottom_{tab_name}_default.png"] = render_theme_image(apk, nor_rel, 72, 72, True)
            if _has_asset(apk, sel_rel):
                shared_dial_imgs[f"theme_bottom_{tab_name}_sel.png"] = render_theme_image(apk, sel_rel, 72, 72, True)
        # Clean uniform Dialer bottom & edit bars (matched to dialer key surface for seamless transition)
        bottom_bar_bg = _encode_solid_rgba_png(1080, 168, m["dialerKeyBgLight"])
        edit_bar_bg = _encode_solid_rgba_png(1080, 154, m["dialerKeyBgLight"])
        shared_dial_imgs["bbk_dialer_bottom_bg.png"] = bottom_bar_bg
        shared_dial_imgs["bbk_dialer_edittext_bg.png"] = edit_bar_bg
        shared_dial_imgs["dialer_bbk_dialer_bottom_bg.png"] = bottom_bar_bg
        shared_dial_imgs["dialer_bbk_dialer_edittext_bg.png"] = edit_bar_bg
        shared_dial_imgs["list_section_header.9.png"] = _render_transparent_nine_patch_pair(48, 48)[0]

        # Dialer
        dialer_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("theme_brand_color", m["accent"]),
                ("theme_brand_color_alpha", accent_alpha),
                ("calllog_fragment_statusbar_color_withouttitle", m["dialerBgLight"]),
                ("calllog_fragment_statusbar_color_withtitle", m["dialerBgLight"]),
                ("recent_calls_mode_color_select", m["surfaceCardLight"]),
                ("recent_calls_mode_color_default", m["accent"]),
                ("dialButton_text_color", m["textPrimaryLight"]),
                ("dialer_text_color", m["textPrimaryLight"]),
                ("fab_new_icon_bg", m["accent"]),
                ("theme_fab_bg_color", m["accent"]),
                ("dialer_fab_icon_bg", m["accent"]),
                ("floatingbtn_stroke_color", m["accent"]),
                ("colorPopupBackground", m["surfaceCardLight"]),
            ]),
            **shared_dial_imgs,
        }
        _put_nested_zip(outer, "com.android.dialer", work_dir, zip_cls, dialer_files)
        modules += 1

        # Contacts (with shared dialpad assets + letter_tile_colors array)
        contacts_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(
                colors=[
                    ("calllog_fragment_statusbar_color_withouttitle", m["dialerBgLight"]),
                    ("calllog_fragment_statusbar_color_withtitle", m["dialerBgLight"]),
                    ("recent_calls_mode_color_select", m["surfaceCardLight"]),
                    ("recent_calls_mode_color_default", m["accent"]),
                    ("tab_indicator_color", m["accent"]),
                    ("contact_tab_pressed_rom13", m["accent"]),
                    ("contact_tab_unpressed_rom13", m["textSecondaryLight"]),
                    ("contact_list_title_color", m["textPrimaryLight"]),
                    ("dialer_text_color", m["textPrimaryLight"]),
                    ("dialer_call_bg", m["dialerBgLight"]),
                    ("vivo_contacts_list_and_index_header_bg_color", "#00000000"),
                ],
                arrays=[
                    ("letter_tile_colors", [m["accent"], m["accentSecondary"], m["dialerCallBtn"], m["qsActiveBg"], m["accentPressed"], m["indicatorActive"]]),
                ],
            ),
            **shared_dial_imgs,
        }
        if ui_bg_l_png is not None:
            contacts_files["contact_bg.png"] = ui_bg_l_png
        if _has_asset(apk, "theme/dialpad_bg.png"):
            contacts_files["dialpad_bg.png"] = render_theme_image(apk, "theme/dialpad_bg.png", 1080, 612, True)
        _put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, contacts_files)
        modules += 1

        # InCallUI
        incall_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("incoming_dividerline_color", m["surfaceCardLight"]),
                ("incall_primary_text", m["textPrimaryDark"]),
                ("incall_button_normal", m["surfaceCardDark"]),
                ("incall_button_pressed", m["accent"]),
                ("incall_button_disable", _with_alpha_hex(m["textSecondaryDark"], "80")),
                ("end_button_text_color", "#FFFFFFFF"),
            ]),
        }
        if ui_bg_d_png is not None:
            incall_files["incall_bg.png"] = ui_bg_d_png
        _put_nested_zip(outer, "com.android.incallui", work_dir, zip_cls, incall_files)
        modules += 1

        # MMS (full-bleed crafted canvas + styled bubbles + smart OTP cards + empty illustration)
        bubble_r = min(rad, 22)
        sms_l_u, sms_l_c = _render_card_nine_patch_pair(176, 138, m["mmsBubbleInLight"], m["indicatorInactive"], bubble_r, variant, 2, 16, 12)
        sms_r_u, sms_r_c = _render_card_nine_patch_pair(176, 138, m["mmsBubbleOut"], m["accentPressed"], bubble_r, variant, 2, 16, 12)
        sms_rp = _render_card_nine_patch(176, 138, m["accentPressed"], m["accentPressed"], bubble_r, variant, 2, 16, 12)
        sms_card_u, sms_card_c = _render_card_nine_patch_pair(100, 98, m["surfaceCardLight"], m["indicatorInactive"], bubble_r, variant, 2, 14, 12)
        sms_card_src = _read_raw_if_present(apk, "theme/sms_card_bg.9.png") or sms_card_u
        sms_card_p_src = _read_raw_if_present(apk, "theme/sms_card_bg_pressed.9.png") or sms_card_src
        mms_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("mms_title_text_color", m["accent"]),
                ("compose_send_text_color", m["accent"]),
                ("compose_send_text_color_alpha", accent_alpha),
                ("context_font_color", m["mmsBubbleOutText"]),
                ("from_context_font_color", m["textPrimaryLight"]),
                ("recent_contact_background", m["surfaceCardLight"]),
                ("conversation_list_item_contact_font_color", m["textPrimaryLight"]),
                ("rcs_progress_bar_color", m["accent"]),
                ("rcs_new_conversation_bg_color", m["accent"]),
                ("rcs_header_view_bg_color", m["accent"]),
            ]),
            "sms_left_bg.9.png": sms_l_u,
            "sms_left_pressed_bg.9.png": sms_l_u,
            "sms_right_bg.9.png": sms_r_u,
            "sms_right_bg_night.9.png": sms_r_u,
            "sms_right_pressed_bg.9.png": sms_rp,
            "mms_bg.9.png": win_l_1600,
            "compose_content_bg.9.png": win_l_1600,
            "compose_bottom_bg.9.png": _render_clean_bar_pair(176, 138, m["surfaceCardLight"], "#18261E18", True)[0],
            "compose_head_bg.9.png": _render_clean_bar_pair(176, 138, m["surfaceLight"])[0],
            "edittext_bg.9.png": _render_soft_pill_pair(120, 72, "#E6FFFFFF", "#246D5E52", 34)[0],
            "sms_card_view_bg.9.png": sms_card_src,
            "sms_card_view_bg_pressed.9.png": sms_card_p_src,
        }
        if legacy_sw360_nptc:
            mms_files["res/drawable-sw360dp-xxhdpi/sms_left_bg.9.png"] = sms_l_c
            mms_files["res/drawable-sw360dp-xxhdpi/sms_right_bg.9.png"] = sms_r_c
            mms_files["res/drawable-sw360dp-xxhdpi/compose_content_bg.9.png"] = win_l_1600_c
            mms_files["res/drawable-sw360dp-xxhdpi/sms_card_view_bg.9.png"] = sms_card_c
        raw_verify = _read_raw_if_present(apk, "theme/sms_verify_icon.png")
        if raw_verify is not None:
            mms_files["ic_verify_core_default_mms.png"] = raw_verify
            mms_files["ic_verify_core_icon.png"] = raw_verify
        if _has_asset(apk, "theme/mms_empty.png"):
            mms_emp = render_theme_image(apk, "theme/mms_empty.png", 285, 198, True)
            mms_files["no_item_image_big.png"] = mms_emp
            mms_files["no_item_common_icon.png"] = mms_emp
            mms_files["res/drawable-sw360dp-xxhdpi/no_item_common_icon.png"] = mms_emp
            mms_files["ic_no_item_to_show_icon.png"] = mms_emp
            mms_files["res/drawable-sw360dp-xxhdpi/ic_no_item_to_show_icon.png"] = mms_emp
        _put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, mms_files)
        modules += 1

        # FileManager (soft frosted pill search box + 12 crafted category/file icons)
        fm_search_u, fm_search_c = _render_soft_pill_pair(160, 90, "#F2FAF3E8", "#288C6D53", 44)
        fm_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("global_theme_color_black", m["accent"]),
                ("bottom_tab_bar_background_color", m["surfaceLight"]),
                ("bottom_tab_bar_bg_shadow_color", m["surfaceLight"]),
                ("bottom_tab_bar_bg_stroke", m["dialerKeyBgLight"]),
                ("recent_lv_title_header_bg", m["surfaceLight"]),
                ("category_button_normal", "#00FFFFFF"),
                ("app_item_bg_color", "#00FFFFFF"),
                ("category_name_color", m["textPrimaryLight"]),
                ("text_color_primary", m["textPrimaryLight"]),
                ("common_bottom_text_pressed", accent_alpha),
            ]),
            "file_list_search_bg_normal_light.9.png": fm_search_u,
        }
        if legacy_sw360_nptc:
            fm_files["res/drawable-sw360dp-xxhdpi/file_list_search_bg_normal_light.9.png"] = fm_search_c
        for src_key, dst_name, sz in (
            ("folder", "folder_svg.png", 90),
            ("doc", "doc_file_svg.png", 90),
            ("pdf", "pdf_file_svg.png", 90),
            ("xls", "xls_file_svg.png", 90),
            ("txt", "txt_file_svg.png", 90),
            ("local", "item_local_file.png", 72),
            ("backup", "item_backup.png", 72),
            ("download", "category_download.png", 90),
            ("wechat", "category_wechat.png", 90),
            ("qq", "category_qq.png", 90),
            ("screenshot", "category_smartshot.png", 90),
            ("recorder", "category_recorder.png", 90),
        ):
            src_rel = f"theme/fm/{src_key}.png"
            if _has_asset(apk, src_rel):
                fm_files[dst_name] = render_theme_image(apk, src_rel, sz, sz, True)
        _put_nested_zip(outer, "com.android.filemanager", work_dir, zip_cls, fm_files)
        modules += 1

        # BBKClock (full-bleed crafted canvas + styled analog dial + stopwatch/timer buttons)
        clock_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("theme_color", m["accent"]),
                ("switch_on_bg_end_color", m["accent"]),
                ("multiDisplay_text_blue", m["accent"]),
                ("clock_origin", m["textPrimaryLight"]),
                ("color_stopwatch_point", m["accent"]),
                ("color_timer_text_color", m["textPrimaryLight"]),
                ("alarm_label_normal", m["textPrimaryLight"]),
                ("alarm_repeat_select", m["accent"]),
                ("text_dark", m["textPrimaryLight"]),
                ("theme_color_secondary", m["indicatorInactive"]),
                ("card_background", clock_card),
                ("world_list_nomal", clock_card),
                ("color_timer_list_item_normal_background", clock_card),
                ("jishi_picker_bg", m["dialerKeyBgLight"]),
            ]),
            "bbk_clockstyle_bg.9.png": win_l_1600,
        }
        if legacy_sw360_nptc:
            clock_files["res/drawable-sw360dp-xxhdpi/bbk_clockstyle_bg.9.png"] = win_l_1600_c
        for src_rel, dst_name, sz in (
            ("theme/clock_dial_day.png", "clock_dial_day.png", (568, 568)),
            ("theme/clock_dial_day.png", "clock_dial.png", (600, 600)),
            ("theme/clock_dial_night.png", "clock_dial_night.png", (568, 568)),
            ("theme/clock_dial_day.png", "clock_plate_day_2_0.png", (600, 600)),
            ("theme/clock_dial_day.png", "clock_plate_day_6_0.png", (600, 600)),
            ("theme/clock_dial_night.png", "clock_plate_night_2_0.png", (600, 600)),
            ("theme/clock_dial_night.png", "clock_plate_night_6_0.png", (600, 600)),
            ("theme/clock_dial_day.png", "clock_plate_bg_circle.png", (600, 600)),
            ("theme/clock_dial_day.png", "clock_plate_normal_bg_circle.png", (600, 600)),
            ("theme/clock_hand_hour.png", "clock_hand_hour.png", (600, 600)),
            ("theme/clock_hand_hour.png", "clock_hand_hour_day_2_0.png", (600, 600)),
            ("theme/clock_hand_hour.png", "clock_hand_hour_day_6_0.png", (600, 600)),
            ("theme/clock_hand_hour.png", "clock_hand_hour_night_2_0.png", (600, 600)),
            ("theme/clock_hand_hour.png", "clock_hand_hour_night_6_0.png", (600, 600)),
            ("theme/clock_hand_minute.png", "clock_hand_minute.png", (600, 600)),
            ("theme/clock_hand_minute.png", "clock_hand_minute_day_2_0.png", (600, 600)),
            ("theme/clock_hand_minute.png", "clock_hand_minute_day_6_0.png", (600, 600)),
            ("theme/clock_hand_minute.png", "clock_hand_minute_night_2_0.png", (600, 600)),
            ("theme/clock_hand_minute.png", "clock_hand_minute_night_6_0.png", (600, 600)),
            ("theme/clock_hand_second.png", "clock_hand_second.png", (600, 600)),
            ("theme/clock_hand_second.png", "clock_hand_second_day_2_0.png", (600, 600)),
            ("theme/clock_hand_second.png", "clock_hand_second_day_6_0.png", (600, 600)),
            ("theme/clock_hand_second.png", "clock_hand_second_night_2_0.png", (600, 600)),
            ("theme/clock_hand_second.png", "clock_hand_second_night_6_0.png", (600, 600)),
            ("theme/clock_btn_start.png", "start_button.png", (252, 252)),
            ("theme/clock_btn_end.png", "end_button.png", (252, 252)),
            ("theme/clock_btn_reset.png", "reset_button.png", (252, 252)),
        ):
            if _has_asset(apk, src_rel):
                clock_files[dst_name] = render_theme_image(apk, src_rel, sz[0], sz[1], True)
        if _has_asset(apk, UI_BG_LIGHT):
            clock_files["world_clock_bg.png"] = render_theme_image(apk, UI_BG_LIGHT, 1080, 1920, True)
        _put_nested_zip(outer, "com.android.BBKClock", work_dir, zip_cls, clock_files)
        modules += 1

        # Global Search (puresearch) sheer overlay frame & capsule rim (all 10 names across root/xxhdpi/xxxhdpi)
        ps_pill_r = 4 if variant == "voxel" else 72
        ps_card_r = 4 if variant == "voxel" else 56
        ps_rect_r = 4 if variant == "voxel" else 32
        ps_l_fill = _with_alpha_hex(m["surfaceCardLight"], "20")
        ps_l_card = _with_alpha_hex(m["surfaceCardLight"], "18")
        ps_l_border = _with_alpha_hex(m["accentSecondary"], "7A")
        ps_l_hair = _with_alpha_hex(m["accentSecondary"], "66")
        ps_d_fill = _with_alpha_hex(m["surfaceCardDark"], "1E")
        ps_d_card = _with_alpha_hex(m["surfaceCardDark"], "1A")
        ps_d_border = _with_alpha_hex(m["textPrimaryDark"], "70")
        ps_d_hair = _with_alpha_hex(m["textPrimaryDark"], "5C")
        ps_box_l = _render_card_nine_patch_pair(269, 158, ps_l_fill, ps_l_border, ps_pill_r, variant, 2, 24, 16)
        ps_box_d = _render_card_nine_patch_pair(269, 158, ps_d_fill, ps_d_border, ps_pill_r, variant, 2, 24, 16)
        ps_r47_l = _render_card_nine_patch_pair(269, 202, ps_l_card, ps_l_hair, ps_card_r, variant, 2, 20, 16)
        ps_r47_d = _render_card_nine_patch_pair(269, 202, ps_d_card, ps_d_hair, ps_card_r, variant, 2, 20, 16)
        ps_r59_l = _render_card_nine_patch_pair(269, 170, ps_l_card, ps_l_hair, ps_card_r, variant, 2, 20, 16)
        ps_r59_d = _render_card_nine_patch_pair(269, 170, ps_d_card, ps_d_hair, ps_card_r, variant, 2, 20, 16)
        ps_bg47_l = _render_card_nine_patch_pair(269, 202, ps_l_card, ps_l_hair, ps_rect_r, variant, 2, 20, 16)
        ps_bg47_d = _render_card_nine_patch_pair(269, 202, ps_d_card, ps_d_hair, ps_rect_r, variant, 2, 20, 16)
        ps_bg59_l = _render_card_nine_patch_pair(269, 170, ps_l_card, ps_l_hair, ps_rect_r, variant, 2, 20, 16)
        ps_bg59_d = _render_card_nine_patch_pair(269, 170, ps_d_card, ps_d_hair, ps_rect_r, variant, 2, 20, 16)
        ps_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("global_theme_font_black", m["textPrimaryLight"]),
                ("global_theme_font_black_os2", m["textPrimaryLight"]),
                ("global_theme_font_white", m["textPrimaryDark"]),
                ("global_theme_font_white_os2", m["textPrimaryDark"]),
            ]),
        }
        for fname, pair in (
            # OriginOS puresearch polarity: *_black* pairs with black text on light wallpapers; *_white* pairs with white text on dark wallpapers.
            ("global_theme_search_box_bg_black.9.png", ps_box_l),
            ("global_theme_search_box_bg_white.9.png", ps_box_d),
            ("global_theme_bg_round_black_47.9.png", ps_r47_l),
            ("global_theme_bg_round_white_47.9.png", ps_r47_d),
            ("global_theme_bg_round_black_59.9.png", ps_r59_l),
            ("global_theme_bg_round_white_59.9.png", ps_r59_d),
            ("global_theme_bg_black_47.9.png", ps_bg47_l),
            ("global_theme_bg_white_47.9.png", ps_bg47_d),
            ("global_theme_bg_black_59.9.png", ps_bg59_l),
            ("global_theme_bg_white_59.9.png", ps_bg59_d),
        ):
            ps_files[fname] = pair[0]
            if legacy_sw360_nptc:
                ps_files[f"res/drawable-sw360dp-xxhdpi/{fname}"] = pair[1]
                ps_files[f"res/drawable-sw360dp-xxxhdpi/{fname}"] = pair[1]
        _put_nested_zip(outer, "com.vivo.puresearch", work_dir, zip_cls, ps_files)
        modules += 1

        # OriginOS atomic widget modules (timerwidget full shadow/perspective palette + gallery artwork + companion widgets)
        timer_bg_light = _blend_hex(m["surfaceLight"], m["accent"], 0.08)
        timer_colors = [
            ("light_wallpaper_color", m["surfaceLight"]),
            ("background_color", m["surfaceDark"]),
            ("default_widget_bg_color", timer_bg_light),
            ("time_shadow_widget_background", timer_bg_light),
            ("time_shadow_widget_night_background", m["surfaceCardDark"]),
            ("time_shadow_time_color", m["textPrimaryLight"]),
            ("time_shadow_time_night_color", m["textPrimaryDark"]),
            ("time_shadow_text_color", m["textSecondaryLight"]),
            ("time_shadow_text_night_color", m["textSecondaryDark"]),
            ("time_shadow_bg_red_color", _blend_hex(m["surfaceCardLight"], m["accent"], 0.28)),
            ("time_shadow_bg_blue_color", _blend_hex(m["surfaceCardLight"], m["textSecondaryLight"], 0.22)),
            ("time_shadow_bg_red_night_color", _blend_hex(m["surfaceCardDark"], m["accent"], 0.42)),
            ("time_shadow_bg_blue_night_color", _blend_hex(m["surfaceCardDark"], m["textSecondaryDark"], 0.24)),
            ("time_perspective_widget_background", timer_bg_light),
            ("time_perspective_widget_night_background", m["surfaceCardDark"]),
            ("time_perspective_hour_color", m["textPrimaryLight"]),
            ("time_perspective_hour_night_color", m["textPrimaryDark"]),
            ("time_perspective_minute_color", m["accent"]),
            ("time_perspective_minute_night_color", m["accent"]),
            ("time_perspective_date_text_color", m["textSecondaryLight"]),
            ("time_perspective_date_text_night_color", m["textSecondaryDark"]),
            ("time_perspective_round_point_color", m["accent"]),
            ("time_perspective_round_point_night_color", m["accent"]),
            ("time_perspective_numb_color", m["accentSecondary"]),
            ("time_perspective_numb_night_color", m["accentSecondary"]),
        ]
        for w_mod, w_colors in (
            ("com.vivo.timerwidget", timer_colors),
            ("com.vivo.dream.clock", [("dream_clock_date", m["textPrimaryDark"])]),
            ("com.vivo.widget.calendar", [("try_to_say_color_night", m["textPrimaryDark"]), ("color_white", m["surfaceCardLight"]), ("common_text_color_night", m["textPrimaryDark"]), ("create_success_mark_color", m["accent"])]),
            ("com.vivo.dream.music", [("color_lrc_normal", m["textPrimaryDark"]), ("dream_music_song_name", m["textPrimaryDark"]), ("dream_music_artist", m["textSecondaryDark"]), ("color_no_lrc", _with_alpha_hex(m["textSecondaryDark"], "80"))]),
            ("com.vivo.widget.cleanspeed", [("clean_widget_view_background_color_global_theme", m["surfaceDark"]), ("clean_widget_view_background_color_light_global_theme", m["surfaceCardLight"])]),
            ("com.vivo.countdownwidget", [("countdown_bg_color_night", m["surfaceDark"]), ("color_white", m["surfaceCardLight"])]),
            ("com.vivo.devicepower", [("black_blank_progress_background", _with_alpha_hex(m["qsInactiveBgDark"], "80")), ("black_progress_background", m["accent"]), ("black_widget_background", m["surfaceDark"])]),
        ):
            _put_nested_zip(outer, w_mod, work_dir, zip_cls, {
                "theme_values.xml": _vivo_theme_values_xml(colors=w_colors),
            })
            modules += 1

        # Gallery atomic widget (com.vivo.widget.gallery — whitelisted in mSupportGlobalThemePackagesFos)
        gallery_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("color_background", m["surfaceCardLight"]),
                ("default_widget_bg_color", m["surfaceCardLight"]),
                ("textcolor", "#FFFFFBF5"),
            ]),
        }
        gal_cover_key = GALLERY_CARD_ART if _has_asset(apk, GALLERY_CARD_ART) else WALL_LOCK
        if _has_asset(apk, gal_cover_key):
            raw_cover = apk.read("assets/" + gal_cover_key)
            gallery_files["sample_1.webp"] = raw_cover
            gallery_files["sample_1_os_2_5.webp"] = raw_cover
            gallery_files["res/raw/sample_1_os_2_5.webp"] = raw_cover
            gallery_files["res/mipmap-hdpi/icon_preview_os_2_5_bg.webp"] = raw_cover
            gallery_files["icon_preview.png"] = render_theme_image(apk, gal_cover_key, 512, 512, True)
        if _has_asset(apk, WALL_HOME_LIGHT):
            raw_home = apk.read("assets/" + WALL_HOME_LIGHT)
            gallery_files["sample_2.webp"] = raw_home
            gallery_files["res/raw/sample_2.webp"] = raw_home
            gallery_files["icon_preview_2x3.png"] = render_theme_image(apk, WALL_HOME_LIGHT, 512, 512, True)
        if _has_asset(apk, WALL_LAND):
            gallery_files["sample_3.webp"] = apk.read("assets/" + WALL_LAND)
            gallery_files["icon_preview_3x2.png"] = render_theme_image(apk, WALL_LAND, 512, 512, True)
        _put_nested_zip(outer, "com.vivo.widget.gallery", work_dir, zip_cls, gallery_files)
        modules += 1

        # Camera packet pinned shortcut multi-path module (198x198 matching VivoCamera.apk native drawable)
        if _has_asset(apk, "theme/camera_packet_icon.png"):
            cam_icon = render_theme_image(apk, "theme/camera_packet_icon.png", 198, 198, True)
            _put_nested_zip(outer, "com.android.camera", work_dir, zip_cls, {
                "ic_launcher_camera_packet.png": cam_icon,
                "res/drawable/ic_launcher_camera_packet.png": cam_icon,
                "res/drawable-sw360dp-xxhdpi/ic_launcher_camera_packet.png": cam_icon,
                "res/drawable-xxhdpi/ic_launcher_camera_packet.png": cam_icon,
                "res/drawable-xxxhdpi/ic_launcher_camera_packet.png": cam_icon,
                "ic_camera_packet_shortcut_edit.png": cam_icon,
            })
            modules += 1

        # SuperCard (com.vivo.card): OS 4 readable PNG slots + ALL 49 groups / 141 AAPT2 obfuscated OS 6/7 slots
        cam_576_w = _read_raw_if_present(apk, "theme/supercard_camera_576.webp")
        cam_864_w = _read_raw_if_present(apk, "theme/supercard_camera_864.webp") or cam_576_w
        cam_1152_w = _read_raw_if_present(apk, "theme/supercard_camera_1152.webp") or cam_864_w
        cam_sm_108_w = _read_raw_if_present(apk, "theme/supercard_camera_small.webp")
        cam_sm_162_w = _read_raw_if_present(apk, "theme/supercard_camera_small_162.webp") or cam_sm_108_w
        cam_sm_216_w = _read_raw_if_present(apk, "theme/supercard_camera_small_216.webp") or cam_sm_162_w
        cam_png = _read_raw_if_present(apk, "theme/supercard_camera_576.png")
        cam_sm_png = _read_raw_if_present(apk, "theme/supercard_camera_small.png")
        pay_576_w = _read_raw_if_present(apk, "theme/supercard_pay_576.webp")
        pay_864_w = _read_raw_if_present(apk, "theme/supercard_pay_864.webp") or pay_576_w
        pay_1152_w = _read_raw_if_present(apk, "theme/supercard_pay_1152.webp") or pay_864_w
        pay_sm_108_w = _read_raw_if_present(apk, "theme/supercard_pay_small.webp")
        pay_sm_162_w = _read_raw_if_present(apk, "theme/supercard_pay_small_162.webp") or pay_sm_108_w
        pay_sm_216_w = _read_raw_if_present(apk, "theme/supercard_pay_small_216.webp") or pay_sm_162_w
        pay_png = _read_raw_if_present(apk, "theme/supercard_pay_576.png")
        pay_sm_108_p = _read_raw_if_present(apk, "theme/supercard_pay_small.png")
        pay_sm_162_p = _read_raw_if_present(apk, "theme/supercard_pay_small_162.png") or pay_sm_108_p
        pay_sm_216_p = _read_raw_if_present(apk, "theme/supercard_pay_small_216.png") or pay_sm_162_p
        mem_576_w = _read_raw_if_present(apk, "theme/supercard_memory_576.webp") or pay_576_w
        mem_576_p = _read_raw_if_present(apk, "theme/supercard_memory_576.png") or pay_png
        stg_864_w = _read_raw_if_present(apk, "theme/supercard_staging_864.webp") or pay_864_w
        stg_864_p = _read_raw_if_present(apk, "theme/supercard_staging_864.png") or pay_png
        card_files: dict[str, bytes] = {}
        if cam_png is not None:
            for i in range(1, 10):
                card_files[f"bg_camera_card0{i}.png"] = cam_png
            card_files["bg_camera_card04_iqoo.png"] = cam_png
            card_files["bg_camera_card06_iqoo.png"] = cam_png
        if cam_sm_png is not None:
            for i in range(1, 8):
                card_files[f"bg_camera_small_0{i}.png"] = cam_sm_png
            card_files["bg_camera_small_04_iqoo.png"] = cam_sm_png
            card_files["bg_camera_small_06_iqoo.png"] = cam_sm_png
        if pay_png is not None:
            for i in range(0, 16):
                card_files[f"bg_paycard{i:02d}.png"] = pay_png
            card_files["bg_paycard01_iqoo.png"] = pay_png
            card_files["bg_paycard06_iqoo.png"] = pay_png
        if pay_sm_108_p is not None:
            for i in range(0, 16):
                card_files[f"bg_paycard_small_{i:02d}.png"] = pay_sm_108_p
            card_files["bg_paycard_small_01_iqoo.png"] = pay_sm_108_p
            card_files["bg_paycard_small_06_iqoo.png"] = pay_sm_108_p
            for fn in SUPERCARD_OBF_PAY_SM_108_PNG:
                card_files[fn] = pay_sm_108_p
            for fn in SUPERCARD_OBF_PAY_SM_162_PNG:
                card_files[fn] = pay_sm_162_p
            for fn in SUPERCARD_OBF_PAY_SM_216_PNG:
                card_files[fn] = pay_sm_216_p
        if mem_576_p is not None:
            card_files["bg_memory_card_holder_cn.png"] = mem_576_p
            card_files["bg_memory_card_holder_en.png"] = mem_576_p
        if stg_864_p is not None:
            card_files["bg_staging_card_holder.png"] = stg_864_p
        for arr, data in (
            (SUPERCARD_OBF_CAM_LG_576, cam_576_w),
            (SUPERCARD_OBF_CAM_LG_864, cam_864_w),
            (SUPERCARD_OBF_CAM_LG_1152, cam_1152_w),
            (SUPERCARD_OBF_CAM_SM_108, cam_sm_108_w),
            (SUPERCARD_OBF_CAM_SM_162, cam_sm_162_w),
            (SUPERCARD_OBF_CAM_SM_216, cam_sm_216_w),
            (SUPERCARD_OBF_PAY_LG_576, pay_576_w),
            (SUPERCARD_OBF_PAY_LG_864, pay_864_w),
            (SUPERCARD_OBF_PAY_LG_1152, pay_1152_w),
            (SUPERCARD_OBF_PAY_SM_108_WEBP, pay_sm_108_w),
            (SUPERCARD_OBF_PAY_SM_162_WEBP, pay_sm_162_w),
            (SUPERCARD_OBF_PAY_SM_216_WEBP, pay_sm_216_w),
            (SUPERCARD_OBF_MEM_576, mem_576_w),
            (SUPERCARD_OBF_STG_864, stg_864_w),
        ):
            if data is not None:
                for fn in arr:
                    card_files[fn] = data
        if card_files:
            _put_nested_zip(outer, "com.vivo.card", work_dir, zip_cls, card_files)
            modules += 1

        # OriginUI shared modules (OS 5/6/7 global dialogs & bottom sheets)
        originui_xml = _vivo_theme_values_xml(colors=[
            ("originui_vclickdrawable_card_click_background_global_theme", "#00FFFFFF"),
            ("dialog_title_color", m["textPrimaryLight"]),
            ("dialog_text_color", m["textSecondaryLight"]),
            ("dialog_btn_text_normal", m["accent"]),
            ("originui_dialog_bg_color_light", m["surfaceCardLight"]),
            ("originui_dialog_bg_color_dark", m["surfaceCardDark"]),
        ])
        originui_card_png = _read_raw_if_present(apk, "theme/dialog_full_light.png")
        if originui_card_png is None:
            buf_oi = BytesIO()
            Image.new("RGBA", (1034, 552), _parse_argb(m["surfaceCardLight"])).save(buf_oi, "PNG", compress_level=6)
            originui_card_png = buf_oi.getvalue()
        originui_files = {
            "theme_values.xml": originui_xml,
            "originui_dialog_background_rom13_5.png": originui_card_png,
            "originui_sheet_bg_rom14_0.png": originui_card_png,
            "mtrl_dialog_background.png": originui_card_png,
        }
        for oi_mod in ("com.vivo.originui.aar", "com.vivo.originui", "originui"):
            _put_nested_zip(outer, oi_mod, work_dir, zip_cls, originui_files)
            modules += 1

        # Wallet card module (com.vivo.wallet)
        def _wallet_card(key: str, fallback_hex: str) -> bytes:
            raw_w = _read_raw_if_present(apk, f"theme/wallet/card_{key}.png")
            if raw_w is not None:
                return raw_w
            buf_w = BytesIO()
            Image.new("RGB", (960, 600), _parse_argb(fallback_hex)[:3]).save(buf_w, "PNG", compress_level=6)
            return buf_w.getvalue()

        w_caramel = _wallet_card("caramel", m["accent"])
        w_walnut = _wallet_card("walnut", m["surfaceDark"])
        w_sage = _wallet_card("sage", "#FF5C7057")
        w_terra = _wallet_card("terra", m["accentPressed"])
        w_slate = _wallet_card("slate", "#FF556B82")
        _put_nested_zip(outer, "com.vivo.wallet", work_dir, zip_cls, {
            "card_bag_open_card_bg.png": w_caramel,
            "bank_card_add_card_bg.png": w_terra,
            "bank_card_bg_blue.png": w_slate,
            "bank_card_bg_green.png": w_sage,
            "bank_card_bg_red.png": w_terra,
            "bank_card_bg_yellow.png": w_caramel,
            "bank_card_bg_gray.png": w_walnut,
            "buscard_select_card_bg.png": w_sage,
            "buscard_custom_select_card_bg.png": w_sage,
            "ic_nfccard_bg.png": w_terra,
            "id_card_bg.png": w_walnut,
            "home_personal_card_bg.png": w_caramel,
        })
        modules += 1

        # Calculator, Weather & PackageInstaller modules (OS 5/6/7)
        calc_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("theme_color", m["accent"]),
                ("color_accent", m["accent"]),
                ("window_background", m["surfaceLight"]),
            ]),
        }
        if ui_bg_l_png is not None:
            calc_files["calculator_bg.png"] = ui_bg_l_png
        _put_nested_zip(outer, "com.android.bbkcalculator", work_dir, zip_cls, calc_files)
        modules += 1

        weather_files: dict[str, bytes] = {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("theme_color", m["accent"]),
                ("text_primary", m["textPrimaryLight"]),
            ]),
        }
        if ui_bg_l_png is not None:
            weather_files["weather_bg.png"] = ui_bg_l_png
        _put_nested_zip(outer, "com.vivo.weather", work_dir, zip_cls, weather_files)
        modules += 1

        _put_nested_zip(outer, "com.android.packageinstaller", work_dir, zip_cls, {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("dialog_title_color", m["textPrimaryLight"]),
                ("dialog_text_color", m["textSecondaryLight"]),
                ("dialog_btn_text_normal", m["accent"]),
                ("theme_color", m["accent"]),
            ]),
        })
        modules += 1

        _put_nested_zip(outer, "framework-res", work_dir, zip_cls, {
            "theme_values.xml": _vivo_theme_values_xml(colors=[
                ("alert_dialog_title", m["textPrimaryLight"]),
            ]),
        })
        modules += 1
        return modules

    if fmt == "theme":
        lock_bg = render_theme_image(apk, WALL_LOCK, 1080, 2400, False)
        _put_nested_zip(outer, "wallpaper", work_dir, zip_cls, {
            "res/drawable-xxhdpi/oppo_default_wallpaper.jpg": render_theme_image(apk, WALL_HOME_LIGHT, 1080, 2400, False),
            "res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg": lock_bg,
        })
        modules += 1

        outer.put_bytes("picture/res/drawable-xxhdpi/preview_lock.png", render_full_preview(apk, samples, m, "lock", 1080, 2160, True))
        outer.put_bytes("picture/res/drawable-xxhdpi/preview_menu.png", render_full_preview(apk, samples, m, "home", 1080, 2160, True))
        outer.put_bytes("picture/res/drawable-xxhdpi/preview_third.png", render_full_preview(apk, samples, m, "icons2", 1080, 2160, True))
        outer.put_bytes("picture/res/drawable-xxhdpi/thumbnail.png", render_full_preview(apk, samples, m, "home", 540, 720, True))

        lock = {"advance/manifest.xml": _maml_lockscreen_xml(m, False), "advance/lock_bg.jpg": lock_bg}
        if _has_asset(apk, "theme/lock_clock_frame.png"):
            lock["advance/lock_clock_frame.png"] = render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, True)
        if _has_asset(apk, "theme/lock_badge.png"):
            lock["advance/lock_badge.png"] = render_theme_image(apk, "theme/lock_badge.png", 160, 160, True)
        _put_nested_zip(outer, "lockscreen", work_dir, zip_cls, lock)
        modules += 1

        _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _system_ui_colors(m, False)),
            "night/theme_values.xml": _color_xml("resources", _system_ui_colors(m, True)),
            **_sysui_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.oppo.launcher", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _launcher_colors(m, False)),
            "night/theme_values.xml": _color_xml("resources", _launcher_colors(m, True)),
            **_launcher_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.settings", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _settings_colors(m, False)),
            "night/theme_values.xml": _color_xml("resources", _settings_colors(m, True)),
            **_settings_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _contacts_colors(m, False)),
            "night/theme_values.xml": _color_xml("resources", _contacts_colors(m, True)),
        })
        modules += 1

        _put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _mms_colors(m, False)),
            "night/theme_values.xml": _color_xml("resources", _mms_colors(m, True)),
            **_mms_files(apk),
        })
        modules += 1

        _put_nested_zip(outer, "framework-res", work_dir, zip_cls, {
            "theme_values.xml": _color_xml("resources", _framework_colors(m, False, False)),
            "night/theme_values.xml": _color_xml("resources", _framework_colors(m, True, False)),
        })
        modules += 1
        return modules

    return 0
