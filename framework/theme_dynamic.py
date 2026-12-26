"""Optional cross-vendor dynamic icon writers (calendar, clock, weather) matching ThemeDynamicIcons.java."""
from __future__ import annotations

from io import BytesIO
from pathlib import Path
import re
import shutil
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageFont

MIUI_SIZE = 182
HW_SIZE = 192
COLOR_SIZE = 192

CALENDAR_BG = "dynamic/calendar_bg.png"
CALENDAR_BG_DARK = "dynamic/calendar_bg_dark.png"
DIGITS_FONT = "dynamic/digits.ttf"
CLOCK_BG = "dynamic/clock_bg.png"
CLOCK_DIAL = "dynamic/clock_dial.png"
CLOCK_HOUR = "dynamic/clock_hour.png"
CLOCK_MINUTE = "dynamic/clock_minute.png"
CLOCK_SECOND = "dynamic/clock_second.png"
WEATHER_BG = "dynamic/weather_bg.png"

WEATHER_KEYS = (
    "dynamic/weather_sunny.png",
    "dynamic/weather_cloudy.png",
    "dynamic/weather_overcast.png",
    "dynamic/weather_fog.png",
    "dynamic/weather_rain.png",
    "dynamic/weather_heavy_rain.png",
    "dynamic/weather_thunder.png",
    "dynamic/weather_snow.png",
    "dynamic/weather_night_clear.png",
    "dynamic/weather_night_cloudy.png",
)

WEATHER_HW_NAMES = (
    "sunny.png",
    "cloudy.png",
    "overcast.png",
    "fog.png",
    "rain.png",
    "heavy-rain.png",
    "thunder.png",
    "snow.png",
    "clear-night.png",
    "most-cloudy-night.png",
)

VIVO_WEATHER_MAP = (
    ("dynamic/weather_sunny.png", "dynamic_weather_sun.png"),
    ("dynamic/weather_cloudy.png", "dynamic_weather_cloudy.png"),
    ("dynamic/weather_overcast.png", "dynamic_weather_overcast.png"),
    ("dynamic/weather_fog.png", "dynamic_weather_fog.png"),
    ("dynamic/weather_fog.png", "dynamic_weather_haze.png"),
    ("dynamic/weather_rain.png", "dynamic_weather_rain.png"),
    ("dynamic/weather_thunder.png", "dynamic_weather_thunder.png"),
    ("dynamic/weather_snow.png", "dynamic_weather_snow.png"),
)

APK_WEATHER_MAP = (
    ("weather_sunny.png", "ic_dynamic_weather_sunny"),
    ("weather_cloudy.png", "ic_dynamic_weather_cloudy"),
    ("weather_overcast.png", "ic_dynamic_weather_overcast"),
    ("weather_rain.png", "ic_dynamic_weather_rain"),
    ("weather_heavy_rain.png", "ic_dynamic_weather_downpour"),
    ("weather_snow.png", "ic_dynamic_weather_snow"),
    ("weather_thunder.png", "ic_dynamic_weather_thundershower"),
    ("weather_fog.png", "ic_dynamic_weather_fog"),
)

MIUI_EXTRA_RES = (
    'extraResources="sw720-den320::0.7407,sw1080-den440::0.9259,sw1440-den640::1.2346" '
    'extraScales="sw720-den320:0.7473,sw1080-den440:0.9231,sw1440-den640:1.2307"'
)

MAML_WEATHER_EXPR = (
    "ifelse(eq(#weather_type,0),ifelse(lt(#hour24,6)+ge(#hour24,19),8,0),"
    "ifelse(eq(#weather_type,1),ifelse(lt(#hour24,6)+ge(#hour24,19),9,1),"
    "ifelse(eq(#weather_type,2),2,"
    "ifelse(eq(#weather_type,3)+ge(#weather_type,18)*le(#weather_type,21)"
    "+eq(#weather_type,23)+eq(#weather_type,24),3,"
    "ifelse(ge(#weather_type,4)*le(#weather_type,6),5,"
    "ifelse(eq(#weather_type,7)+eq(#weather_type,22),6,"
    "ifelse(ge(#weather_type,8)*le(#weather_type,11),4,"
    "ifelse(ge(#weather_type,12)*le(#weather_type,17),7,0))))))))"
)

DEFAULT_CAL_DATE = "#FF222222"
DEFAULT_CAL_WEEK = "#FFD93829"
DEFAULT_CAL_SHADOW = "#00000000"
DEFAULT_WEATHER_TEXT = "#FFFFFFFF"


def _read_color(text: str, key: str, fallback: str) -> str:
    m = re.search(rf'"{re.escape(key)}"\s*:\s*"(#[0-9A-Fa-f]{{6,8}})"', text)
    if not m:
        return fallback
    raw = m.group(1).upper()
    if len(raw) == 7:
        return "#FF" + raw[1:]
    if len(raw) == 9:
        return raw
    return fallback


def _read_bool(text: str, key: str, fallback: bool) -> bool:
    m = re.search(rf'"{re.escape(key)}"\s*:\s*(true|false)', text)
    if not m:
        return fallback
    return m.group(1) == "true"


def _read_float(text: str, key: str, fallback: float) -> float:
    m = re.search(rf'"{re.escape(key)}"\s*:\s*(-?[0-9]+(?:\.[0-9]+)?)', text)
    if not m:
        return fallback
    try:
        return float(m.group(1))
    except ValueError:
        return fallback


def _fmt_float(v: float) -> str:
    if abs(v - round(v)) < 0.001:
        return str(int(round(v)))
    return f"{v:.1f}"


def _parse_argb_rgba(hex_str: str) -> tuple[int, int, int, int]:
    h = hex_str.lstrip("#")
    if len(h) == 8:
        return (int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16), int(h[0:2], 16))
    if len(h) == 6:
        return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
    return (34, 34, 34, 255)


def _parse_meta_text(text: str) -> dict:
    return {
        "calendarDateColor": _read_color(text, "calendarDateColor", DEFAULT_CAL_DATE),
        "calendarWeekdayColor": _read_color(text, "calendarWeekdayColor", DEFAULT_CAL_WEEK),
        "calendarShadowColor": _read_color(text, "calendarShadowColor", DEFAULT_CAL_SHADOW),
        "weatherTextColor": _read_color(text, "weatherTextColor", DEFAULT_WEATHER_TEXT),
        "calendarUseBg": _read_bool(text, "calendarUseBg", False),
        "calendarDateX": _read_float(text, "calendarDateX", 0.50),
        "calendarDateY": _read_float(text, "calendarDateY", 0.585),
        "calendarDateSize": _read_float(text, "calendarDateSize", 0.33),
        "calendarDateRotate": _read_float(text, "calendarDateRotate", 0.0),
        "calendarDateStrokeColor": _read_color(text, "calendarDateStrokeColor", "#00000000"),
        "calendarDateStrokeWidth": _read_float(text, "calendarDateStrokeWidth", 0.0),
        "calendarDateShadowColor": _read_color(text, "calendarDateShadowColor", "#00000000"),
        "calendarDateShadowDy": _read_float(text, "calendarDateShadowDy", 0.0),
        "calendarAntiAlias": _read_bool(text, "calendarAntiAlias", True),
        "weatherTextSize": _read_float(text, "weatherTextSize", 0.14),
        "weatherPillY": _read_float(text, "weatherPillY", 0.815),
        "weatherPillFill": _read_color(text, "weatherPillFill", ""),
        "weatherPillBorder": _read_color(text, "weatherPillBorder", "#00000000"),
        "weatherPillBorderWidth": _read_float(text, "weatherPillBorderWidth", 1.5),
        "weatherPillRadius": _read_float(text, "weatherPillRadius", 16.0),
    }


def load_meta(apk: ZipFile) -> dict:
    try:
        text = apk.read("assets/dynamic/meta.json").decode("utf-8", errors="ignore")
    except KeyError:
        text = ""
    return _parse_meta_text(text)


def has_asset(apk: ZipFile, rel_path: str) -> bool:
    names = apk.namelist()
    if rel_path.startswith("dynamic/"):
        return ("assets/" + rel_path) in names
    base = f"res/drawable-nodpi-v4/{rel_path}"
    return (base + ".webp") in names or (base + ".png") in names


def _read_asset_bytes(apk: ZipFile, rel_path: str) -> bytes:
    if rel_path.startswith("dynamic/"):
        return apk.read("assets/" + rel_path)
    base = f"res/drawable-nodpi-v4/{rel_path}"
    try:
        return apk.read(base + ".webp")
    except KeyError:
        return apk.read(base + ".png")


def _render_asset_png(apk: ZipFile, rel_path: str, size: int, inset: int = 0, rotate_deg: int = 0) -> bytes:
    raw = _read_asset_bytes(apk, rel_path)
    with Image.open(BytesIO(raw)) as im:
        if im.format not in ("PNG", "WEBP") or im.width != im.height or im.width > 2048:
            raise ValueError(f"动态图标素材需为方形 PNG/WebP：{rel_path}")
        side = size - 2 * inset
        layer = im.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS)
        if rotate_deg == 180:
            layer = layer.transpose(Image.Transpose.ROTATE_180)
        elif rotate_deg:
            layer = layer.rotate(-rotate_deg, resample=Image.Resampling.BICUBIC)
        if inset:
            canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            canvas.alpha_composite(layer, (inset, inset))
            layer = canvas
        buf = BytesIO()
        layer.save(buf, "PNG", compress_level=6)
        return buf.getvalue()


def _hex_to_rgb_int(argb_hex: str) -> int:
    if argb_hex and len(argb_hex) == 9 and argb_hex.startswith("#"):
        return int(argb_hex[3:], 16)
    return 0x222222


def has_full_calendar_sprites(apk: ZipFile) -> bool:
    return all(has_asset(apk, f"calendar_d{day}") for day in range(1, 32))


def has_all_calendar_digits(apk: ZipFile) -> bool:
    return all(has_asset(apk, f"dynamic/calendar_digit_{d}.png") for d in range(10))


def has_clock_assets(apk: ZipFile) -> bool:
    return (
        has_asset(apk, CLOCK_DIAL)
        and has_asset(apk, CLOCK_HOUR)
        and has_asset(apk, CLOCK_MINUTE)
    )


def has_dynamic_font(apk: ZipFile) -> bool:
    return has_asset(apk, DIGITS_FONT)


def use_styled_calendar(apk: ZipFile, meta: dict) -> bool:
    if not has_asset(apk, CALENDAR_BG) or not has_dynamic_font(apk):
        return False
    return bool(meta.get("calendarUseBg")) or not has_full_calendar_sprites(apk)


def render_styled_calendar_png(apk: ZipFile, day: int, size: int, inset: int, meta: dict,
                               bg_key: str = CALENDAR_BG, text_color_override: str | None = None) -> bytes:
    """Render a single styled calendar day PNG using calendar_bg + digits.ttf + meta typography."""
    raw_bg = _read_asset_bytes(apk, bg_key)
    font_bytes = _read_asset_bytes(apk, DIGITS_FONT)
    aa = bool(meta.get("calendarAntiAlias", True))
    resample = Image.Resampling.LANCZOS if aa else Image.Resampling.NEAREST
    side = size - 2 * inset
    with Image.open(BytesIO(raw_bg)) as im:
        layer = im.convert("RGBA").resize((side, side), resample)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(layer, (inset, inset))

    text = str(day)
    font_px = max(8, int(round(side * float(meta["calendarDateSize"]))))
    font = ImageFont.truetype(BytesIO(font_bytes), font_px)
    fill_rgba = _parse_argb_rgba(text_color_override or meta["calendarDateColor"])
    stroke_rgba = _parse_argb_rgba(meta["calendarDateStrokeColor"])
    stroke_w = int(round(side * float(meta["calendarDateStrokeWidth"]))) if stroke_rgba[3] > 0 else 0
    shadow_rgba = _parse_argb_rgba(meta["calendarDateShadowColor"])
    shadow_dy = side * float(meta["calendarDateShadowDy"])
    rot = float(meta["calendarDateRotate"])

    cx = inset + side * float(meta["calendarDateX"])
    cy = inset + side * float(meta["calendarDateY"])

    # Center on actual glyph ink bounding box (fixes fonts like Silkscreen with tall top metrics).
    tmp_draw = ImageDraw.Draw(Image.new("RGBA", (1, 1)))
    if not aa:
        tmp_draw.fontmode = "1"
    bb = tmp_draw.textbbox((0, 0), text, font=font, stroke_width=stroke_w)
    tx_off = -(bb[0] + bb[2]) / 2.0
    ty_off = -(bb[1] + bb[3]) / 2.0

    # Draw text onto a centered scratch layer so rotation pivots accurately around (cx, cy).
    txt_layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    td = ImageDraw.Draw(txt_layer)
    if not aa:
        td.fontmode = "1"
    if shadow_rgba[3] > 0 and abs(shadow_dy) > 0.1:
        td.text((cx + tx_off, cy + ty_off + shadow_dy), text, font=font, fill=shadow_rgba)
    if stroke_w > 0 and stroke_rgba[3] > 0:
        td.text((cx + tx_off, cy + ty_off), text, font=font, fill=fill_rgba,
                stroke_width=stroke_w, stroke_fill=stroke_rgba)
    else:
        td.text((cx + tx_off, cy + ty_off), text, font=font, fill=fill_rgba)
    if abs(rot) > 0.05:
        txt_layer = txt_layer.rotate(rot, resample=(Image.Resampling.BICUBIC if aa else Image.Resampling.NEAREST),
                                     center=(cx, cy))
    canvas.alpha_composite(txt_layer)
    buf = BytesIO()
    canvas.save(buf, "PNG", compress_level=6)
    return buf.getvalue()


def needs_huawei_honor_launcher(apk: ZipFile, fmt: str) -> bool:
    if fmt not in ("hwt", "hnt"):
        return False
    meta = load_meta(apk)
    if has_full_calendar_sprites(apk) or use_styled_calendar(apk, meta):
        return False
    return has_asset(apk, CALENDAR_BG)


def miui_transform_config(use_dynamic: bool) -> bytes:
    flag = "true" if use_dynamic else "false"
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        "<IconTransform>\n"
        '  <Config name="SupportLayerIcon" value="false"/>\n'
        f'  <Config name="UseDynamicIcon" value="{flag}"/>\n'
        '  <Config name="ConfigIconMask" value="M100 63.2218C100 73.8128 100 79.1083 98.1974 84.809C95.9321 91.0327 91.0295 95.9353 84.8058 98.2006C79.7827 99.7891 75.0686 99.9776 66.7731 100H50H33.2269C24.9314 99.9776 20.2173 99.7891 15.1942 98.2006C8.97051 95.9353 4.06795 91.0327 1.80256 84.809C0 79.1083 0 73.8128 0 63.2218V50V36.7782C0 26.1872 0 20.8917 1.80256 15.191C4.06795 8.96731 8.97051 4.06474 15.1942 1.79936C20.2173 0.210897 24.9314 0.0224359 33.2269 0H50H66.7731C75.0686 0.0224359 79.7827 0.210897 84.8058 1.79936C91.0295 4.06474 95.9321 8.96731 98.1974 15.191C100 20.8917 100 26.1872 100 36.7782V50V63.2218Z"/>\n'
        "  <PointsMapping>\n"
        '    <Point fromX="0.0" fromY="0.0" toX="9.0" toY="9.0"/>\n'
        '    <Point fromX="0.0" fromY="90.0" toX="9.0" toY="81.0"/>\n'
        '    <Point fromX="90.0" fromY="90.0" toX="81.0" toY="81.0"/>\n'
        '    <Point fromX="90.0" fromY="0.0" toX="81.0" toY="9.0"/>\n'
        "  </PointsMapping>\n"
        '  <OverridedIrregularContentWidth value="54dp"/>\n'
        '  <OverridedIrregularContentHeight value="54dp"/>\n'
        "</IconTransform>\n"
    ).encode("utf-8")


def _calendar_sprite_manifest(size: int, include_miui_extra: bool) -> bytes:
    half = size // 2
    extra = f" {MIUI_EXTRA_RES}" if include_miui_extra else ""
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f'<Icon version="1" frameRate="0" width="{size}" height="{size}" '
        f'useVariableUpdater="DateTime.Day" resDensity="480"{extra}>\n'
        "  <VariableBinders>\n"
        '    <BroadcastBinder action="android.intent.action.TIME_SET"/>\n'
        '    <BroadcastBinder action="android.intent.action.DATE_CHANGED"/>\n'
        "  </VariableBinders>\n"
        f'  <Image x="{half}" y="{half}" align="center" alignV="center" src="calendar_d.png" srcid="#date"/>\n'
        "</Icon>\n"
    ).encode("utf-8")


def _calendar_bg_manifest(size: int, include_miui_extra: bool, has_digits: bool, meta: dict[str, str]) -> bytes:
    half = size // 2
    extra = f" {MIUI_EXTRA_RES}" if include_miui_extra else ""
    if has_digits:
        dy = half + (6 if size >= 192 else 5)
        num_node = f'  <ImageNumber x="{half}" y="{dy}" align="center" alignV="center" src="date.png" number="#date"/>\n'
    else:
        dy = half + (12 if size >= 192 else 11)
        font_size = 82 if size >= 192 else 78
        num_node = (
            f'  <DateTime x="{half}" y="{dy}" align="center" alignV="center" '
            f'size="{font_size}" color="{meta["calendarDateColor"]}" format="d"/>\n'
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f'<Icon version="1" frameRate="0" width="{size}" height="{size}" '
        f'useVariableUpdater="DateTime.Day" resDensity="480"{extra}>\n'
        "  <VariableBinders>\n"
        '    <BroadcastBinder action="android.intent.action.TIME_SET"/>\n'
        '    <BroadcastBinder action="android.intent.action.DATE_CHANGED"/>\n'
        "  </VariableBinders>\n"
        f'  <Image x="{half}" y="{half}" align="center" alignV="center" src="icon_bg.png"/>\n'
        f"{num_node}"
        "</Icon>\n"
    ).encode("utf-8")


def _clock_manifest(size: int, include_miui_extra: bool, has_bg: bool, has_second: bool) -> bytes:
    half = size // 2
    extra = f" {MIUI_EXTRA_RES}" if include_miui_extra else ""
    updater = "DateTime.Second" if has_second else "DateTime.Minute"
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        f'<Icon version="1" frameRate="1" width="{size}" height="{size}" resDensity="480"{extra} useVariableUpdater="{updater}">',
        '  <Var name="hour_angle_raw" expression="#hour12*30+#minute/2"/>',
        '  <Var name="minute_angle_raw" expression="#minute*6+#second/10"/>',
    ]
    if has_second:
        lines.append('  <Var name="second_angle" expression="#second*6"/>')
    lines.append(f'  <Image x="{half}" y="{half}" align="center" alignV="center" src="icon_bg.png"/>')
    if has_bg:
        lines.append(f'  <Image x="{half}" y="{half}" align="center" alignV="center" src="clock_dial.png"/>')
    lines.append(
        f'  <Image x="{half}" y="{half}" align="center" alignV="center" pivotX="{half}" pivotY="{half}" '
        'src="clock_hour.png" rotation="#hour_angle_raw"/>'
    )
    lines.append(
        f'  <Image x="{half}" y="{half}" align="center" alignV="center" pivotX="{half}" pivotY="{half}" '
        'src="clock_minute.png" rotation="#minute_angle_raw"/>'
    )
    if has_second:
        lines.append(
            f'  <Image x="{half}" y="{half}" align="center" alignV="center" pivotX="{half}" pivotY="{half}" '
            'src="clock_second.png" rotation="#second_angle"/>'
        )
    lines.append("</Icon>")
    return ("\n".join(lines) + "\n").encode("utf-8")


def _weather_manifest(meta: dict, has_font: bool = False) -> bytes:
    text_size = max(16, int(round(MIUI_SIZE * float(meta["weatherTextSize"]))))
    text_y = int(round(MIUI_SIZE * float(meta["weatherPillY"])))
    font_attr = ' fontPath="digits.ttf"' if has_font else ""
    pill_xml = ""
    pill_fill = meta.get("weatherPillFill", "")
    if pill_fill:
        pill_h = max(36, text_size + 14)
        pill_w = max(74, int(round(text_size * 3.0)))
        rad = _fmt_float(max(0.0, float(meta["weatherPillRadius"])))
        border = meta.get("weatherPillBorder") or "#00000000"
        bw = _fmt_float(max(0.0, float(meta["weatherPillBorderWidth"])))
        pill_xml = (
            f'  <Rectangle x="91" y="{text_y}" w="{pill_w}" h="{pill_h}" '
            f'align="center" alignV="center" cornerRadius="{rad},{rad}" '
            f'fillColor="{pill_fill}" strokeColor="{border}" weight="{bw}" '
            'strokeAlign="inner" visibility="#has_weather"/>\n'
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f'<Icon version="1" frameRate="0" width="{MIUI_SIZE}" height="{MIUI_SIZE}" '
        f'resDensity="480" {MIUI_EXTRA_RES} useVariableUpdater="DateTime.Hour">\n'
        "  <ExternalCommands>\n"
        '    <Trigger action="init,resume">\n'
        '      <BinderCommand name="weather" command="refresh"/>\n'
        "    </Trigger>\n"
        "  </ExternalCommands>\n"
        "  <VariableBinders>\n"
        '    <ContentProviderBinder name="weather" uri="content://weather/actualWeatherData/1" '
        'columns="city_name,description,temperature,weather_type" countName="has_weather">\n'
        '      <Variable name="weather_type" type="int" column="weather_type"/>\n'
        '      <Variable name="weather_temp" type="string" column="temperature"/>\n'
        "    </ContentProviderBinder>\n"
        "  </VariableBinders>\n"
        f'  <Var name="weather_pic" expression="{MAML_WEATHER_EXPR}"/>\n'
        '  <Image x="91" y="91" align="center" alignV="center" src="weather.png" srcid="#weather_pic"/>\n'
        f"{pill_xml}"
        f'  <Text x="91" y="{text_y}" align="center" alignV="center" size="{text_size}" '
        f'color="{meta["weatherTextColor"]}"{font_attr} '
        "textExp=\"#weather_temp+'°'\" visibility=\"#has_weather\"/>\n"
        "</Icon>\n"
    ).encode("utf-8")


def _put_all(archive, files: list[tuple[str, bytes]]) -> bool:
    for path, data in files:
        if not archive.put_bytes(path, data, deflate=path.endswith(".xml")):
            return False
    return True


def _write_fancy_calendar(apk: ZipFile, inner, directory: str, size: int,
                          include_miui_extra: bool, meta: dict) -> bool:
    files: list[tuple[str, bytes]] = []
    if use_styled_calendar(apk, meta):
        for day in range(1, 32):
            files.append((f"{directory}/calendar_d_{day}.png", render_styled_calendar_png(apk, day, size, 0, meta)))
        files.append((f"{directory}/manifest.xml", _calendar_sprite_manifest(size, include_miui_extra)))
        return _put_all(inner, files)
    if has_full_calendar_sprites(apk):
        for day in range(1, 32):
            files.append((f"{directory}/calendar_d_{day}.png", _render_asset_png(apk, f"calendar_d{day}", size)))
        files.append((f"{directory}/manifest.xml", _calendar_sprite_manifest(size, include_miui_extra)))
        return _put_all(inner, files)
    if has_asset(apk, CALENDAR_BG):
        files.append((f"{directory}/icon_bg.png", _render_asset_png(apk, CALENDAR_BG, size)))
        has_digits = has_all_calendar_digits(apk)
        if has_digits:
            for d in range(10):
                files.append((f"{directory}/date_{d}.png", _render_asset_png(apk, f"dynamic/calendar_digit_{d}.png", size)))
        files.append((f"{directory}/manifest.xml", _calendar_bg_manifest(size, include_miui_extra, has_digits, meta)))
        return _put_all(inner, files)
    return False


def _write_fancy_clock(apk: ZipFile, inner, directory: str, size: int, include_miui_extra: bool) -> bool:
    if not has_clock_assets(apk):
        return False
    has_bg = has_asset(apk, CLOCK_BG)
    has_second = has_asset(apk, CLOCK_SECOND)
    files: list[tuple[str, bytes]] = [
        (f"{directory}/icon_bg.png", _render_asset_png(apk, CLOCK_BG if has_bg else CLOCK_DIAL, size)),
    ]
    if has_bg:
        files.append((f"{directory}/clock_dial.png", _render_asset_png(apk, CLOCK_DIAL, size)))
    files.append((f"{directory}/clock_hour.png", _render_asset_png(apk, CLOCK_HOUR, size)))
    files.append((f"{directory}/clock_minute.png", _render_asset_png(apk, CLOCK_MINUTE, size)))
    if has_second:
        files.append((f"{directory}/clock_second.png", _render_asset_png(apk, CLOCK_SECOND, size)))
    files.append((f"{directory}/manifest.xml", _clock_manifest(size, include_miui_extra, has_bg, has_second)))
    return _put_all(inner, files)


def _write_miui_weather(apk: ZipFile, inner, meta: dict) -> bool:
    if not has_asset(apk, WEATHER_KEYS[0]):
        return False
    files: list[tuple[str, bytes]] = []
    for idx, key in enumerate(WEATHER_KEYS):
        chosen = key if has_asset(apk, key) else WEATHER_KEYS[0]
        files.append((f"fancy_icons/com.miui.weather2/weather_{idx}.png", _render_asset_png(apk, chosen, MIUI_SIZE)))
    has_font = has_dynamic_font(apk)
    if has_font:
        font_bytes = _read_asset_bytes(apk, DIGITS_FONT)
        if font_bytes:
            files.append(("fancy_icons/com.miui.weather2/digits.ttf", font_bytes))
        else:
            has_font = False
    files.append(("fancy_icons/com.miui.weather2/manifest.xml", _weather_manifest(meta, has_font)))
    return _put_all(inner, files)


def write_inner_dynamic(apk: ZipFile, inner, fmt: str, vivo_style=None) -> int:
    if fmt == "magisk" and vivo_style is True:
        return 0
    meta = load_meta(apk)
    groups = 0

    if fmt in ("mtz", "magisk"):
        if _write_fancy_calendar(apk, inner, "fancy_icons/com.android.calendar", MIUI_SIZE, True, meta):
            groups += 1
        if _write_fancy_clock(apk, inner, "fancy_icons/com.android.deskclock", MIUI_SIZE, True):
            groups += 1
        if _write_miui_weather(apk, inner, meta):
            groups += 1
        return groups

    if fmt == "theme":
        if _write_fancy_calendar(apk, inner, "fancy_icons/ic_launcher_calendar", COLOR_SIZE, False, meta):
            groups += 1
        if _write_fancy_clock(apk, inner, "fancy_icons/ic_launcher_clock", COLOR_SIZE, False):
            groups += 1
        return groups

    if fmt in ("hwt", "hnt"):
        clock_pkg = "com.hihonor.deskclock" if fmt == "hnt" else "com.huawei.deskclock"
        weather_pkg = "com.hihonor.android.totemweather" if fmt == "hnt" else "com.huawei.android.totemweather"

        if use_styled_calendar(apk, meta):
            cal_files = [
                (f"dynamic_icons/com.android.calendar/calendar{day}.png", render_styled_calendar_png(apk, day, HW_SIZE, 0, meta))
                for day in range(1, 32)
            ]
            if _put_all(inner, cal_files):
                groups += 1
        elif has_full_calendar_sprites(apk):
            cal_files = [
                (f"dynamic_icons/com.android.calendar/calendar{day}.png", _render_asset_png(apk, f"calendar_d{day}", HW_SIZE))
                for day in range(1, 32)
            ]
            if _put_all(inner, cal_files):
                groups += 1
        elif has_asset(apk, CALENDAR_BG):
            bg = _render_asset_png(apk, CALENDAR_BG, HW_SIZE)
            if _put_all(inner, [
                ("dynamic_icons/com.android.calendar/ic_calendar_background.png", bg),
                ("dynamic_icons/com.android.calendar/calendar_background.png", bg),
            ]):
                groups += 1

        if has_clock_assets(apk):
            d = f"dynamic_icons/{clock_pkg}"
            clk_files: list[tuple[str, bytes]] = []
            if has_asset(apk, CLOCK_BG):
                clk_files.append((f"{d}/ic_deskclock_background.png", _render_asset_png(apk, CLOCK_BG, HW_SIZE)))
            clk_files.append((f"{d}/ic_deskclock_dial.png", _render_asset_png(apk, CLOCK_DIAL, HW_SIZE)))
            clk_files.append((f"{d}/ic_deskclock_hour.png", _render_asset_png(apk, CLOCK_HOUR, HW_SIZE)))
            clk_files.append((f"{d}/ic_deskclock_minute.png", _render_asset_png(apk, CLOCK_MINUTE, HW_SIZE)))
            if has_asset(apk, CLOCK_SECOND):
                clk_files.append((f"{d}/ic_deskclock_second.png", _render_asset_png(apk, CLOCK_SECOND, HW_SIZE)))
            if _put_all(inner, clk_files):
                groups += 1

        has_w_bg = has_asset(apk, WEATHER_BG)
        has_w_sunny = has_asset(apk, WEATHER_KEYS[0])
        if has_w_bg or has_w_sunny:
            d = f"dynamic_icons/{weather_pkg}"
            w_files = [
                (f"{d}/ic_weather_background.png", _render_asset_png(apk, WEATHER_BG if has_w_bg else WEATHER_KEYS[0], HW_SIZE)),
            ]
            for key, hw_name in zip(WEATHER_KEYS, WEATHER_HW_NAMES):
                if has_asset(apk, key):
                    w_files.append((f"{d}/{hw_name}", _render_asset_png(apk, key, HW_SIZE)))
            if _put_all(inner, w_files):
                groups += 1
        return groups

    return 0


def write_launcher_module(apk: ZipFile, outer, fmt: str, work_dir: Path, zip_cls) -> bool:
    if not needs_huawei_honor_launcher(apk, fmt):
        return False
    meta = load_meta(apk)
    is_honor = fmt == "hnt"
    module_name = "com.hihonor.android.launcher" if is_honor else "com.huawei.android.launcher"
    root_tag = "resources" if is_honor else "hwthemes"
    xml_bytes = (
        f'<?xml version="1.0" encoding="utf-8"?>\n<{root_tag}>\n'
        f'  <color name="calendar_dynamic_date">{meta["calendarDateColor"]}</color>\n'
        f'  <color name="calendar_dynamic">{meta["calendarWeekdayColor"]}</color>\n'
        f'  <color name="calendar_dynamic_shadow">{meta["calendarShadowColor"]}</color>\n'
        f"</{root_tag}>\n"
    ).encode("utf-8")
    mod_path = work_dir / module_name
    with zip_cls(mod_path) as lz:
        if not lz.put_bytes("theme.xml", xml_bytes, deflate=True):
            raise ValueError("无法写入桌面动态日历配置")
        if is_honor and not lz.put_bytes("night/theme.xml", xml_bytes, deflate=True):
            raise ValueError("无法写入荣耀暗色桌面动态日历配置")
    if not outer.put_file(module_name, mod_path):
        raise ValueError(f"导出主题包超出厂商容量上限，无法写入：{module_name}")
    return True


def write_vivo_dynamic(apk: ZipFile, outer, size: int, inset: int) -> int:
    meta = load_meta(apk)
    groups = 0
    # OriginOS DynamicCalendarIcon / DynamicWeatherIcon draw assets directly onto the cell without
    # static icon_mask scaling; use zero extra inset so dynamic icons match static icon dimensions.
    dyn_inset = 0
    # DynamicClockIcon scales manifest offsets by 4/3 (320/240) and draws full 320x320 hand bitmaps
    # starting from the dial center, so shift left/top by -(size * 3 // 8) = -120 (-> -160 px).
    clock_offset = -(size * 3 // 8) if size >= 300 else -(size // 2)

    # 1. Live calendar: styled dynamic sprites or 31-day sprites mode takes precedence over background mode.
    cal_dir = "icons/dynamic_icon/com.bbk.calendar/"
    if use_styled_calendar(apk, meta):
        cal_files = [
            (f"{cal_dir}{day}.png", render_styled_calendar_png(apk, day, size, dyn_inset, meta))
            for day in range(1, 32)
        ]
        manifest = (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<ICON Version="3">\n'
            "  <calendar>false</calendar>\n"
            "  <vivodefault>false</vivodefault>\n"
            "  <dateimage>true</dateimage>\n"
            "  <calendartweek>false</calendartweek>\n"
            "  <weektextsize>0</weektextsize>\n"
            "  <weektopoffset>-300</weektopoffset>\n"
            "  <calendardate>false</calendardate>\n"
            "</ICON>\n"
        ).encode("utf-8")
        cal_files.append((cal_dir + "manifest.xml", manifest))
        if _put_all(outer, cal_files):
            groups += 1
    elif has_full_calendar_sprites(apk):
        cal_files = [
            (f"{cal_dir}{day}.png", _render_asset_png(apk, f"calendar_d{day}", size, dyn_inset))
            for day in range(1, 32)
        ]
        manifest = (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<ICON Version="3">\n'
            "  <calendar>false</calendar>\n"
            "  <vivodefault>false</vivodefault>\n"
            "  <dateimage>true</dateimage>\n"
            "  <calendartweek>false</calendartweek>\n"
            "  <weektextsize>0</weektextsize>\n"
            "  <weektopoffset>-300</weektopoffset>\n"
            "  <calendardate>false</calendardate>\n"
            "</ICON>\n"
        ).encode("utf-8")
        cal_files.append((cal_dir + "manifest.xml", manifest))
        if _put_all(outer, cal_files):
            groups += 1
    elif has_asset(apk, CALENDAR_BG):
        light = _render_asset_png(apk, CALENDAR_BG, size, dyn_inset)
        dark = _render_asset_png(apk, CALENDAR_BG_DARK, size, dyn_inset) if has_asset(apk, CALENDAR_BG_DARK) else light
        week_rgb = _hex_to_rgb_int(meta["calendarWeekdayColor"])
        date_rgb = _hex_to_rgb_int(meta["calendarDateColor"])
        manifest = (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<ICON Version="3">\n'
            "  <calendar>false</calendar>\n"
            "  <vivodefault>false</vivodefault>\n"
            "  <dateimage>false</dateimage>\n"
            "  <calendartweek>true</calendartweek>\n"
            f"  <weektextcolor>{week_rgb}</weektextcolor>\n"
            "  <calendardate>true</calendardate>\n"
            f"  <datetextcolor>{date_rgb}</datetextcolor>\n"
            "</ICON>\n"
        ).encode("utf-8")
        cal_files = [
            (cal_dir + "calendar_bg.png", light),
            (cal_dir + "calendar_bg_1x1_0.png", light),
            (cal_dir + "calendar_bg_1x1_1.png", light),
            (cal_dir + "dark/calendar_bg_1x1_0.png", dark),
            (cal_dir + "dark/calendar_bg_1x1_1.png", dark),
            (cal_dir + "manifest.xml", manifest),
        ]
        if _put_all(outer, cal_files):
            groups += 1

    # 2. Live clock: OriginOS hands point to 6 o'clock, so rotate 12 o'clock hands by 180°.
    if has_clock_assets(apk):
        clk_dir = "icons/dynamic_icon/com.android.BBKClock/"
        has_second = has_asset(apk, CLOCK_SECOND)
        clk_files = [
            (clk_dir + "clock_dial.png", _render_asset_png(apk, CLOCK_DIAL, size, dyn_inset, 0)),
            (clk_dir + "clock_hour.png", _render_asset_png(apk, CLOCK_HOUR, size, dyn_inset, 180)),
            (clk_dir + "clock_minute.png", _render_asset_png(apk, CLOCK_MINUTE, size, dyn_inset, 180)),
        ]
        if has_second:
            clk_files.append((clk_dir + "clock_dial_center.png", _render_asset_png(apk, CLOCK_SECOND, size, dyn_inset, 180)))
        sec_flag = "true" if has_second else "false"
        manifest = (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<ICON Version="3">\n'
            "  <enableClock>false</enableClock>\n"
            f"  <enableSecond>{sec_flag}</enableSecond>\n"
            f"  <hourleftoffset>{clock_offset}</hourleftoffset>\n"
            f"  <hourtopoffset>{clock_offset}</hourtopoffset>\n"
            f"  <minleftoffset>{clock_offset}</minleftoffset>\n"
            f"  <mintopoffset>{clock_offset}</mintopoffset>\n"
            f"  <centerleftoffset>{clock_offset}</centerleftoffset>\n"
            f"  <centertopoffset>{clock_offset}</centertopoffset>\n"
            "</ICON>\n"
        ).encode("utf-8")
        clk_files.append((clk_dir + "manifest.xml", manifest))
        if _put_all(outer, clk_files):
            groups += 1

    # 3. Live weather: verified DynamicWeatherIcon state sprites + manifest.xml.
    if has_asset(apk, WEATHER_KEYS[0]):
        w_dir = "icons/dynamic_icon/com.vivo.weather/"
        w_files: list[tuple[str, bytes]] = []
        for src_key, dst_name in VIVO_WEATHER_MAP:
            if has_asset(apk, src_key):
                w_files.append((w_dir + dst_name, _render_asset_png(apk, src_key, size, dyn_inset, 0)))
        manifest = (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<ICON Version="3">\n'
            "  <enableWeather>true</enableWeather>\n"
            "</ICON>\n"
        ).encode("utf-8")
        w_files.append((w_dir + "manifest.xml", manifest))
        if _put_all(outer, w_files):
            groups += 1

    return groups


def _load_meta_from_dir(dynamic_src: Path) -> dict:
    meta_path = dynamic_src / "meta.json"
    text = meta_path.read_text(encoding="utf-8", errors="ignore") if meta_path.is_file() else ""
    return _parse_meta_text(text)


def stage_apk_dynamic_resources(dynamic_src: Path, res_dir: Path) -> int:
    """Generate OnePlus/ColorOS native res/raw/{calendar,clock,weather}.xml + drawable-xxhdpi/ic_dynamic_*.png."""
    if not dynamic_src.is_dir():
        return 0
    meta = _load_meta_from_dir(dynamic_src)
    xxhdpi_dir = res_dir / "drawable-xxhdpi"
    raw_dir = res_dir / "raw"
    groups = 0

    def _copy_drawable(src_name: str, res_stem: str):
        xxhdpi_dir.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(dynamic_src / src_name, xxhdpi_dir / f"{res_stem}.png")

    cal_bg = dynamic_src / "calendar_bg.png"
    if cal_bg.is_file() and not cal_bg.is_symlink():
        _copy_drawable("calendar_bg.png", "ic_dynamic_calendar")
        raw_dir.mkdir(parents=True, exist_ok=True)
        (raw_dir / "calendar.xml").write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            "<resources>\n"
            '  <item type="drawable" key="background">\n'
            '    <drawable value="" res="ic_dynamic_calendar"/>\n'
            "  </item>\n"
            '  <item type="text" key="day" alignX="center" alignY="center" offsetX="0dp" offsetY="2dp" '
            f'textSize="21dp" font="sans-serif" font_typeface="BOLD" color="{meta["calendarDateColor"]}"/>\n'
            "</resources>\n",
            encoding="utf-8",
        )
        groups += 1

    clk_files = ("clock_dial.png", "clock_hour.png", "clock_minute.png")
    if all((dynamic_src / n).is_file() and not (dynamic_src / n).is_symlink() for n in clk_files):
        _copy_drawable("clock_dial.png", "ic_dynamic_clock_background")
        _copy_drawable("clock_hour.png", "ic_dynamic_clock_hour_hand")
        _copy_drawable("clock_minute.png", "ic_dynamic_clock_minute_hand")
        raw_dir.mkdir(parents=True, exist_ok=True)
        (raw_dir / "clock.xml").write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            "<resources>\n"
            '  <item type="drawable" key="background">\n'
            '    <drawable value="" res="ic_dynamic_clock_background"/>\n'
            "  </item>\n"
            '  <item type="drawable" key="hour_hand">\n'
            '    <drawable value="" res="ic_dynamic_clock_hour_hand"/>\n'
            "  </item>\n"
            '  <item type="drawable" key="minute_hand">\n'
            '    <drawable value="" res="ic_dynamic_clock_minute_hand"/>\n'
            "  </item>\n"
            "</resources>\n",
            encoding="utf-8",
        )
        groups += 1

    sunny = dynamic_src / "weather_sunny.png"
    if sunny.is_file() and not sunny.is_symlink():
        present_res: dict[str, str] = {}
        for src_name, res_stem in APK_WEATHER_MAP:
            p = dynamic_src / src_name
            if p.is_file() and not p.is_symlink():
                _copy_drawable(src_name, res_stem)
                present_res[src_name] = res_stem

        def _pick(src_name: str) -> str:
            return present_res.get(src_name, "ic_dynamic_weather_sunny")

        code_entries = (
            ("", _pick("weather_sunny.png")),
            ("1001", _pick("weather_sunny.png")),
            ("1002", _pick("weather_sunny.png")),
            ("1003", _pick("weather_cloudy.png")),
            ("1004", _pick("weather_overcast.png")),
            ("1005", _pick("weather_rain.png")),
            ("1006", _pick("weather_rain.png")),
            ("1007", _pick("weather_rain.png")),
            ("1008", _pick("weather_heavy_rain.png")),
            ("1009", _pick("weather_heavy_rain.png")),
            ("1010", _pick("weather_snow.png")),
            ("1011", _pick("weather_snow.png")),
            ("1012", _pick("weather_snow.png")),
            ("1013", _pick("weather_snow.png")),
            ("1014", _pick("weather_snow.png")),
            ("1015", _pick("weather_thunder.png")),
            ("1016", _pick("weather_fog.png")),
            ("1017", _pick("weather_fog.png")),
            ("1018", _pick("weather_fog.png")),
            ("1019", _pick("weather_fog.png")),
            ("9999", _pick("weather_sunny.png")),
        )
        lines = [
            '<?xml version="1.0" encoding="utf-8"?>',
            "<resources>",
            '  <item type="drawable" key="background">',
            *(f'    <drawable value="{code}" res="{stem}"/>' for code, stem in code_entries),
            "  </item>",
            '  <item type="text" key="temp" alignX="left" alignY="center" offsetX="14dp" offsetY="10dp" '
            f'textSize="12dp" font="sans-serif" font_typeface="BOLD" color="{meta["weatherTextColor"]}"/>',
            "</resources>",
        ]
        raw_dir.mkdir(parents=True, exist_ok=True)
        (raw_dir / "weather.xml").write_text("\n".join(lines) + "\n", encoding="utf-8")
        groups += 1

    return groups
