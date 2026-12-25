"""Optional cross-vendor dynamic icon writers (calendar, clock, weather) matching ThemeDynamicIcons.java."""
from __future__ import annotations

from io import BytesIO
from pathlib import Path
import re
from zipfile import ZipFile

from PIL import Image

MIUI_SIZE = 182
HW_SIZE = 192
COLOR_SIZE = 192

CALENDAR_BG = "dynamic/calendar_bg.png"
CALENDAR_BG_DARK = "dynamic/calendar_bg_dark.png"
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


def load_meta(apk: ZipFile) -> dict[str, str]:
    try:
        text = apk.read("assets/dynamic/meta.json").decode("utf-8", errors="ignore")
    except KeyError:
        text = ""
    return {
        "calendarDateColor": _read_color(text, "calendarDateColor", DEFAULT_CAL_DATE),
        "calendarWeekdayColor": _read_color(text, "calendarWeekdayColor", DEFAULT_CAL_WEEK),
        "calendarShadowColor": _read_color(text, "calendarShadowColor", DEFAULT_CAL_SHADOW),
        "weatherTextColor": _read_color(text, "weatherTextColor", DEFAULT_WEATHER_TEXT),
    }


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


def _render_asset_png(apk: ZipFile, rel_path: str, size: int, inset: int = 0) -> bytes:
    raw = _read_asset_bytes(apk, rel_path)
    with Image.open(BytesIO(raw)) as im:
        if im.format not in ("PNG", "WEBP") or im.width != im.height or im.width > 2048:
            raise ValueError(f"动态图标素材需为方形 PNG/WebP：{rel_path}")
        side = size - 2 * inset
        layer = im.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS)
        if inset:
            canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            canvas.alpha_composite(layer, (inset, inset))
            layer = canvas
        buf = BytesIO()
        layer.save(buf, "PNG", compress_level=6)
        return buf.getvalue()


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


def needs_huawei_honor_launcher(apk: ZipFile, fmt: str) -> bool:
    if fmt not in ("hwt", "hnt"):
        return False
    if has_full_calendar_sprites(apk):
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


def _weather_manifest(meta: dict[str, str]) -> bytes:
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
        f'  <Text x="91" y="148" align="center" alignV="center" size="30" color="{meta["weatherTextColor"]}" '
        "textExp=\"#weather_temp+'°'\" visibility=\"#has_weather\"/>\n"
        "</Icon>\n"
    ).encode("utf-8")


def _put_all(archive, files: list[tuple[str, bytes]]) -> bool:
    for path, data in files:
        if not archive.put_bytes(path, data, deflate=path.endswith(".xml")):
            return False
    return True


def _write_fancy_calendar(apk: ZipFile, inner, directory: str, size: int,
                          include_miui_extra: bool, meta: dict[str, str]) -> bool:
    files: list[tuple[str, bytes]] = []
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


def _write_miui_weather(apk: ZipFile, inner, meta: dict[str, str]) -> bool:
    if not has_asset(apk, WEATHER_KEYS[0]):
        return False
    files: list[tuple[str, bytes]] = []
    for idx, key in enumerate(WEATHER_KEYS):
        chosen = key if has_asset(apk, key) else WEATHER_KEYS[0]
        files.append((f"fancy_icons/com.miui.weather2/weather_{idx}.png", _render_asset_png(apk, chosen, MIUI_SIZE)))
    files.append(("fancy_icons/com.miui.weather2/manifest.xml", _weather_manifest(meta)))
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

        if has_full_calendar_sprites(apk):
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
    if not has_asset(apk, CALENDAR_BG):
        return 0
    light = _render_asset_png(apk, CALENDAR_BG, size, inset)
    dark = _render_asset_png(apk, CALENDAR_BG_DARK, size, inset) if has_asset(apk, CALENDAR_BG_DARK) else light
    files = [
        ("icons/dynamic_icon/com.bbk.calendar/calendar_bg_1x1_0.png", light),
        ("icons/dynamic_icon/com.bbk.calendar/calendar_bg_1x1_1.png", light),
        ("icons/dynamic_icon/com.bbk.calendar/dark/calendar_bg_1x1_0.png", dark),
        ("icons/dynamic_icon/com.bbk.calendar/dark/calendar_bg_1x1_1.png", dark),
    ]
    return 1 if _put_all(outer, files) else 0
