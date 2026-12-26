"""Export lightweight complete vendor themes from a trusted local APK with PNG or WebP drawables."""
from __future__ import annotations

import argparse
import csv
import json
import os
import re
import subprocess
import time
import uuid
import xml.etree.ElementTree as ET
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo

from PIL import Image, ImageDraw

try:
    import theme_dynamic as _theme_dynamic
    import theme_full as _theme_full
    from theme_vendors import (
        DEFAULT_COLOR_EDITOR_VERSION,
        ENGINE_VERSION,
        FORMATS as _VENDOR_FORMATS,
        MIB,
        REQUIRED_FILES,
        is_vendor_system_key as _is_vendor_system_key,
        vendor_aliases as _vendor_aliases,
        vendor_fallbacks as _vendor_fallbacks,
    )
except ImportError:
    from . import theme_dynamic as _theme_dynamic
    from . import theme_full as _theme_full
    from .theme_vendors import (
        DEFAULT_COLOR_EDITOR_VERSION,
        ENGINE_VERSION,
        FORMATS as _VENDOR_FORMATS,
        MIB,
        REQUIRED_FILES,
        is_vendor_system_key as _is_vendor_system_key,
        vendor_aliases as _vendor_aliases,
        vendor_fallbacks as _vendor_fallbacks,
    )

EDITOR_VERSION_RE = re.compile(r"[0-9]{4,6}")
VALID_NAME = re.compile(r"[A-Za-z0-9_$]+(?:\.[A-Za-z0-9_$]+)*")
MIUI_TRANSFORM_CONFIG = _theme_dynamic.miui_transform_config(False)
EMPTY_ZIP = b"PK\x05\x06" + b"\x00" * 18
SYSTEM_PACKAGE_ALIASES: dict[str, tuple[str, ...]] = {
    # AOSP / vivo
    "com.android.contacts": ("com.android.dialer", "com.huawei.contacts", "com.hihonor.contacts"),
    "com.android.dialer": ("com.android.contacts",),
    "com.android.phone": ("com.android.dialer",),
    "com.vivo.browser": ("com.android.browser",),
    "com.android.browser": ("com.vivo.browser",),
    "com.vivo.gallery": ("com.android.gallery3d",),
    "com.android.gallery3d": ("com.vivo.gallery",),
    "com.android.bbkclock": ("com.android.deskclock",),
    "com.android.deskclock": ("com.android.bbkclock", "com.huawei.deskclock", "com.hihonor.deskclock"),
    "com.bbk.calendar": ("com.android.calendar",),
    "com.android.calendar": ("com.bbk.calendar", "com.xiaomi.calendar", "com.huawei.calendar", "com.hihonor.calendar"),
    "com.android.bbkcalculator": ("com.bbk.calculator", "com.vivo.calculator"),
    "com.bbk.calculator": ("com.android.bbkcalculator", "com.vivo.calculator"),
    "com.vivo.calculator": ("com.bbk.calculator", "com.android.bbkcalculator"),
    "com.android.notes": ("com.vivo.notes",),
    "com.vivo.notes": ("com.android.notes",),
    "com.android.videoplayer": ("com.vivo.video",),
    "com.vivo.video": ("com.android.videoplayer",),
    "com.bbk.cloud": ("com.vivo.cloud",),
    "com.vivo.cloud": ("com.bbk.cloud",),
    "com.vivo.space": ("com.vivo.tips",),
    "com.vivo.tips": ("com.vivo.space",),
    # Xiaomi / HyperOS
    "com.xiaomi.calendar": ("com.android.calendar",),
    "com.miui.weather2": ("com.miui.weather",),
    "com.miui.weather": ("com.miui.weather2",),
    "com.xiaomi.market": ("com.miui.supermarket",),
    "com.miui.supermarket": ("com.xiaomi.market",),
    "com.miui.securitymanager": ("com.miui.securitycenter",),
    "com.miui.securitycenter": ("com.miui.securitymanager",),
    "com.miui.fm": ("com.miui.fmradio",),
    "com.miui.fmradio": ("com.miui.fm",),
    "com.miui.findmy": ("com.xiaomi.finddevice",),
    "com.xiaomi.finddevice": ("com.miui.findmy",),
    "com.miui.password": ("com.miui.passwords",),
    "com.miui.passwords": ("com.miui.password",),
    "com.miui.themestore": ("com.android.thememanager",),
    "com.android.thememanager": ("com.miui.themestore",),
    "com.miui.miservice": ("com.mi.misupport",),
    "com.mi.misupport": ("com.miui.miservice",),
    # Huawei / Honor
    "com.huawei.contacts": ("com.android.contacts", "com.hihonor.contacts"),
    "com.hihonor.contacts": ("com.android.contacts", "com.huawei.contacts"),
    "com.huawei.himovie": ("com.huawei.himovie.overseas", "com.hihonor.hnvideoplayer", "com.hihonor.video"),
    "com.huawei.himovie.overseas": ("com.huawei.himovie",),
    "com.hihonor.hnvideoplayer": ("com.huawei.himovie", "com.hihonor.video"),
    "com.hihonor.video": ("com.huawei.himovie", "com.hihonor.hnvideoplayer"),
    "com.huawei.gamebox": ("com.huawei.gamecenter", "com.huawei.gamebox.global"),
    "com.huawei.gamecenter": ("com.huawei.gamebox", "com.huawei.gamebox.global"),
    "com.huawei.gamebox.global": ("com.huawei.gamebox", "com.huawei.gamecenter"),
    "com.huawei.hwireader": ("com.huawei.hwread.dz",),
    "com.huawei.hwread.dz": ("com.huawei.hwireader",),
    "com.huawei.hwsearch": ("com.huawei.search",),
    "com.huawei.search": ("com.huawei.hwsearch",),
    "com.huawei.mirror": ("com.android.hwmirror",),
    "com.android.hwmirror": ("com.huawei.mirror",),
    "com.huawei.browser": ("com.honor.browser", "com.hihonor.android.browser"),
    "com.honor.browser": ("com.huawei.browser", "com.hihonor.android.browser"),
    "com.hihonor.android.browser": ("com.huawei.browser", "com.honor.browser"),
    "com.huawei.music": ("com.hihonor.hnmusicplayer", "com.hihonor.music"),
    "com.hihonor.hnmusicplayer": ("com.huawei.music", "com.hihonor.music"),
    "com.hihonor.music": ("com.huawei.music", "com.hihonor.hnmusicplayer"),
    "com.android.mms": ("com.hihonor.mms",),
    "com.hihonor.mms": ("com.android.mms",),
    "com.huawei.camera": ("com.hihonor.camera", "com.honor.camera"),
    "com.hihonor.camera": ("com.huawei.camera", "com.honor.camera"),
    "com.honor.camera": ("com.huawei.camera", "com.hihonor.camera"),
    "com.huawei.calendar": ("com.android.calendar", "com.hihonor.calendar"),
    "com.hihonor.calendar": ("com.android.calendar", "com.huawei.calendar"),
    "com.huawei.deskclock": ("com.android.deskclock", "com.hihonor.deskclock"),
    "com.hihonor.deskclock": ("com.android.deskclock", "com.huawei.deskclock"),
    "com.huawei.calculator": ("com.hihonor.calculator",),
    "com.hihonor.calculator": ("com.huawei.calculator",),
    "com.huawei.photos": ("com.hihonor.photos",),
    "com.hihonor.photos": ("com.huawei.photos",),
    "com.huawei.hicloud": ("com.hihonor.hncloud",),
    "com.hihonor.hncloud": ("com.huawei.hicloud",),
    "com.huawei.kobackup": ("com.hihonor.kobackup",),
    "com.hihonor.kobackup": ("com.huawei.kobackup",),
    "com.huawei.tips": ("com.hihonor.tips",),
    "com.hihonor.tips": ("com.huawei.tips",),
    # ColorOS / OnePlus
    "com.heytap.themestore": ("com.nearme.themespace",),
    "com.nearme.themespace": ("com.heytap.themestore",),
    "com.heytap.market": ("com.oppo.market",),
    "com.oppo.market": ("com.heytap.market",),
    "com.coloros.weather2": ("com.coloros.weather", "com.oneplus.weather", "net.oneplus.weather"),
    "com.coloros.weather": ("com.coloros.weather2", "com.oneplus.weather", "net.oneplus.weather"),
    "com.oneplus.weather": ("com.coloros.weather2", "com.coloros.weather", "net.oneplus.weather"),
    "net.oneplus.weather": ("com.coloros.weather2", "com.coloros.weather", "com.oneplus.weather"),
    "com.heytap.yoli": ("com.coloros.video",),
    "com.coloros.video": ("com.heytap.yoli",),
    "com.coloros.soundrecorder": ("com.oneplus.soundrecorder",),
    "com.oneplus.soundrecorder": ("com.coloros.soundrecorder",),
    "com.oplus.games": ("com.coloros.gamespace", "com.oplus.gamespace", "com.oneplus.gamespace", "com.coloros.gamespaceui"),
    "com.coloros.gamespace": ("com.oplus.games", "com.oplus.gamespace", "com.oneplus.gamespace", "com.coloros.gamespaceui"),
    "com.oplus.gamespace": ("com.oplus.games", "com.coloros.gamespace", "com.oneplus.gamespace", "com.coloros.gamespaceui"),
    "com.oneplus.gamespace": ("com.oplus.games", "com.coloros.gamespace", "com.oplus.gamespace", "com.coloros.gamespaceui"),
    "com.coloros.gamespaceui": ("com.oplus.games", "com.coloros.gamespace", "com.oplus.gamespace", "com.oneplus.gamespace"),
    "com.coloros.calendar": ("com.oplus.calendar", "com.oneplus.calendar"),
    "com.oplus.calendar": ("com.coloros.calendar", "com.oneplus.calendar"),
    "com.oneplus.calendar": ("com.coloros.calendar", "com.oplus.calendar"),
    "com.coloros.alarmclock": ("com.oneplus.deskclock",),
    "com.oneplus.deskclock": ("com.coloros.alarmclock",),
}


def expand_installed_packages(pkgs_lower: set[str]) -> set[str]:
    expanded = set(pkgs_lower)
    for actual, aliases in SYSTEM_PACKAGE_ALIASES.items():
        if actual in pkgs_lower:
            expanded.update(aliases)
    return expanded


def _matches_installed_package(key: str, expanded_lower: set[str]) -> bool:
    stem = key.strip().lower()
    if not stem:
        return False
    if "." not in stem:
        return True
    if stem in expanded_lower:
        return True
    base = stem.split("_", 1)[0]
    if base in expanded_lower:
        return True
    cand = base
    while "." in cand:
        cand = cand.rsplit(".", 1)[0]
        if cand in expanded_lower:
            return True
    return False


def filter_installed_entries(entries: dict[str, str], installed_lower: set[str]) -> dict[str, str]:
    expanded = expand_installed_packages(installed_lower)
    return {k: v for k, v in entries.items() if _matches_installed_package(k, expanded)}


def _parse_package_lines(text: str) -> set[str]:
    out: set[str] = set()
    for line in text.splitlines():
        s = line.strip()
        if s.startswith("package:"):
            s = s[len("package:"):].strip()
        if s and " " not in s:
            out.add(s.lower())
    return out


def load_installed_packages(path: Path | None, adb_serial: str | None) -> set[str] | None:
    if path is not None:
        return _parse_package_lines(path.read_text(encoding="utf-8"))
    if adb_serial:
        res = subprocess.run(
            ["adb", "-s", adb_serial, "shell", "pm", "list", "packages"],
            check=True,
            capture_output=True,
            text=True,
        )
        return _parse_package_lines(res.stdout)
    return None


def load_core_drawable_ids() -> set[str]:
    tsv = Path(__file__).resolve().parents[1] / "design" / "core-apps.tsv"
    if not tsv.is_file():
        return set()
    ids: set[str] = set()
    for line in tsv.read_text(encoding="utf-8").splitlines():
        s = line.strip()
        if not s or s.startswith("#"):
            continue
        ids.add(s.split("\t", 1)[0].strip())
    return ids
FORMATS = {
    key: {
        "prefix": cfg["prefix"],
        "size": cfg["size"],
        "inset": cfg["inset"],
        "max_bytes": cfg["maxBytes"],
        "max_icons": cfg["maxIcons"],
        "nested": cfg["nested"],
        "activity": cfg["activity"],
    }
    for key, cfg in _VENDOR_FORMATS.items()
    if key in ("itz", "mtz", "hwt", "hnt", "theme", "magisk")
}
MAGISK_UPDATER_SCRIPT = b"#MAGISK\n"
MAGISK_UPDATE_BINARY = (
    "#!/sbin/sh\n"
    "umask 022\n"
    'ui_print() { echo "$1"; }\n'
    "require_new_magisk() {\n"
    '  ui_print "*******************************"\n'
    '  ui_print " Please install Magisk v20.4+! "\n'
    '  ui_print "*******************************"\n'
    "  exit 1\n"
    "}\n"
    "OUTFD=$2\n"
    "ZIPFILE=$3\n"
    "mount /data 2>/dev/null\n"
    "[ -f /data/adb/magisk/util_functions.sh ] || require_new_magisk\n"
    ". /data/adb/magisk/util_functions.sh\n"
    '[ "$MAGISK_VER_CODE" -lt 20400 ] && require_new_magisk\n'
    "install_module\n"
    "exit 0\n"
).encode("utf-8")
MAGISK_CUSTOMIZE = (
    "#!/system/bin/sh\n"
    "SKIPUNZIP=1\n"
    "\n"
    'ui_print "- 正在安装吐司图标模块..."\n'
    "\n"
    'unzip -oj "$ZIPFILE" module.prop post-fs-data.sh service.sh uninstall.sh -d "$MODPATH" >/dev/null 2>&1 || abort "! 模块解压失败"\n'
    "\n"
    "clear_caches() {\n"
    "  rm -rf /data/system/package_cache/* \\\n"
    "         /data/system/theme_magic/customized_icons/* \\\n"
    "         /data/system/customized_icons/* \\\n"
    "         /data/user/0/com.xiaomi.market/files/download_icon/* \\\n"
    "         /data/user/0/com.xiaomi.market/cache/icons/* 2>/dev/null || true\n"
    "}\n"
    "\n"
    "write_empty_zip() {\n"
    "  printf '\\120\\113\\005\\006\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000' > \"$1\"\n"
    "}\n"
    "\n"
    "map_mod_dir() {\n"
    '  case "$1" in\n'
    '    /system/*) echo "$MODPATH$1" ;;\n'
    '    /product/*|/vendor/*|/system_ext/*|/odm/*) echo "$MODPATH/system$1" ;;\n'
    '    *) echo "" ;;\n'
    "  esac\n"
    "}\n"
    "\n"
    'MIUI_VER="$(getprop ro.miui.ui.version.code 2>/dev/null)"\n'
    'VIVO_VER="$(getprop ro.vivo.os.build.display.id 2>/dev/null)"\n'
    "\n"
    'if [ -n "$MIUI_VER" ] || [ -d /mi_ext/product/media/theme/default ] || [ -d /product/media/theme/default ] || [ -d /system/media/theme/default ] || [ -d /vendor/media/theme/default ]; then\n'
    "  if [ -d /mi_ext/product/media/theme/default ]; then\n"
    '    REAL_MEDIA="$(readlink -f /mi_ext/product/media 2>/dev/null || echo /mi_ext/product/media)"\n'
    "  elif [ -d /product/media/theme/default ]; then\n"
    '    REAL_MEDIA="$(readlink -f /product/media 2>/dev/null || echo /product/media)"\n'
    "  elif [ -d /system/media/theme/default ]; then\n"
    '    REAL_MEDIA="$(readlink -f /system/media 2>/dev/null || echo /system/media)"\n'
    "  elif [ -d /vendor/media/theme/default ]; then\n"
    '    REAL_MEDIA="$(readlink -f /vendor/media 2>/dev/null || echo /vendor/media)"\n'
    "  elif [ -e /system/media ]; then\n"
    '    REAL_MEDIA="$(readlink -f /system/media 2>/dev/null || echo /system/media)"\n'
    "  elif [ -d /product/media ]; then\n"
    '    REAL_MEDIA="$(readlink -f /product/media 2>/dev/null || echo /product/media)"\n'
    "  else\n"
    '    abort "! 未找到主题目录"\n'
    "  fi\n"
    '  case "$REAL_MEDIA" in\n'
    '    /system/*) MOUNT_MEDIA="${REAL_MEDIA#/}" ;;\n'
    '    /product/*|/vendor/*|/system_ext/*|/odm/*) MOUNT_MEDIA="system$REAL_MEDIA" ;;\n'
    '    *) MOUNT_MEDIA="" ;;\n'
    "  esac\n"
    '  if [ -n "$MOUNT_MEDIA" ]; then\n'
    '    THEME_BASE="$MODPATH/$MOUNT_MEDIA/theme"\n'
    '    ui_print "- 检测到 MIUI / HyperOS（$REAL_MEDIA）"\n'
    "  else\n"
    '    THEME_BASE="$MODPATH/payload/miui/theme"\n'
    '    printf \'%s\\n\' "$REAL_MEDIA/theme" > "$MODPATH/.bind_target"\n'
    '    ui_print "- 检测到 MIUI / HyperOS 独立分区（$REAL_MEDIA）"\n'
    "  fi\n"
    '  mkdir -p "$THEME_BASE/default" "$THEME_BASE/miui_mod_icons"\n'
    '  unzip -oj "$ZIPFILE" icons -d "$THEME_BASE/default" >/dev/null 2>&1 || abort "! 写入 icons 失败"\n'
    '  unzip -oj "$THEME_BASE/default/icons" "res/drawable-xxhdpi/*.png" -d "$THEME_BASE/miui_mod_icons" >/dev/null 2>&1 || true\n'
    '  if ! unzip -l "$THEME_BASE/default/icons" 2>/dev/null | grep -q \'fancy_icons/\'; then\n'
    '    [ -n "$MOUNT_MEDIA" ] && REPLACE="/$MOUNT_MEDIA/theme/miui_mod_icons/dynamic"\n'
    '    write_empty_zip "$THEME_BASE/default/dynamicicons"\n'
    "  fi\n"
    "  clear_caches\n"
    'elif [ -n "$VIVO_VER" ] || [ -d /system/etc/theme/style/1/icons ] || [ -d /system/etc/theme/icons ]; then\n'
    "  if [ -d /system/etc/theme/style/1/icons ]; then\n"
    "    RAW_TARGET=/system/etc/theme/style/1/icons\n"
    "  elif [ -d /system/etc/theme/icons ]; then\n"
    "    RAW_TARGET=/system/etc/theme/icons\n"
    "  else\n"
    '    abort "! 未找到 OriginOS 图标目录"\n'
    "  fi\n"
    '  REAL_TARGET="$(readlink -f "$RAW_TARGET" 2>/dev/null || echo "$RAW_TARGET")"\n'
    '  MAPPED="$(map_mod_dir "$REAL_TARGET")"\n'
    '  if [ -n "$MAPPED" ]; then\n'
    '    TARGET_DIR="$MAPPED"\n'
    '    ui_print "- 检测到 OriginOS（$REAL_TARGET）"\n'
    "  else\n"
    '    TARGET_DIR="$MODPATH/payload/vivo_icons"\n'
    '    printf \'%s\\n\' "$REAL_TARGET" > "$MODPATH/.bind_dir"\n'
    '    ui_print "- 检测到 OriginOS 独立分区（$REAL_TARGET）"\n'
    "  fi\n"
    '  mkdir -p "$TARGET_DIR"\n'
    '  TMP_ICONS="$MODPATH/.icons.tmp"\n'
    '  unzip -oj "$ZIPFILE" icons -d "$MODPATH" >/dev/null 2>&1 || abort "! 读取 icons 失败"\n'
    '  mv -f "$MODPATH/icons" "$TMP_ICONS"\n'
    '  unzip -oj "$TMP_ICONS" "res/drawable-xxhdpi/*.png" -d "$TARGET_DIR" >/dev/null 2>&1 || { rm -f "$TMP_ICONS"; abort "! 展开图标失败"; }\n'
    '  rm -f "$TMP_ICONS"\n'
    "else\n"
    '  abort "! 当前系统暂不支持面具图标挂载"\n'
    "fi\n"
    "\n"
    'set_perm_recursive "$MODPATH" 0 0 0755 0644\n'
    'set_perm "$MODPATH/post-fs-data.sh" 0 0 0755\n'
    'set_perm "$MODPATH/service.sh" 0 0 0755\n'
    'set_perm "$MODPATH/uninstall.sh" 0 0 0755\n'
    'ui_print "- 完成，重启设备生效"\n'
).encode("utf-8")
MAGISK_POST_FS_DATA = (
    "#!/system/bin/sh\n"
    'MODDIR="${0%/*}"\n'
    "\n"
    "seed_missing() {\n"
    '  src_dir="$1"\n'
    '  dst_dir="$2"\n'
    '  [ -d "$src_dir" ] && [ -d "$dst_dir" ] || return 0\n'
    '  for f in "$src_dir"/*; do\n'
    '    [ -e "$f" ] || continue\n'
    '    b="${f##*/}"\n'
    '    [ -e "$dst_dir/$b" ] || cp -a "$f" "$dst_dir/$b" 2>/dev/null || true\n'
    "  done\n"
    "}\n"
    "\n"
    'if [ -f "$MODDIR/.bind_target" ]; then\n'
    '  TARGET="$(cat "$MODDIR/.bind_target" 2>/dev/null)"\n'
    '  SRC="$MODDIR/payload/miui/theme"\n'
    '  if [ -n "$TARGET" ] && [ -d "$SRC" ]; then\n'
    '    [ -f "$SRC/default/icons" ] && [ -f "$TARGET/default/icons" ] && mount --bind "$SRC/default/icons" "$TARGET/default/icons" 2>/dev/null || true\n'
    '    [ -f "$SRC/default/dynamicicons" ] && [ -f "$TARGET/default/dynamicicons" ] && mount --bind "$SRC/default/dynamicicons" "$TARGET/default/dynamicicons" 2>/dev/null || true\n'
    '    if [ -d "$SRC/miui_mod_icons" ] && [ -d "$TARGET/miui_mod_icons" ]; then\n'
    '      seed_missing "$TARGET/miui_mod_icons" "$SRC/miui_mod_icons"\n'
    '      mount --bind "$SRC/miui_mod_icons" "$TARGET/miui_mod_icons" 2>/dev/null || true\n'
    "    fi\n"
    "  fi\n"
    "fi\n"
    "\n"
    'if [ -f "$MODDIR/.bind_dir" ]; then\n'
    '  TARGET="$(cat "$MODDIR/.bind_dir" 2>/dev/null)"\n'
    '  SRC="$MODDIR/payload/vivo_icons"\n'
    '  if [ -n "$TARGET" ] && [ -d "$TARGET" ] && [ -d "$SRC" ]; then\n'
    '    seed_missing "$TARGET" "$SRC"\n'
    '    mount --bind "$SRC" "$TARGET" 2>/dev/null || true\n'
    "  fi\n"
    "fi\n"
).encode("utf-8")
MAGISK_SERVICE = (
    "#!/system/bin/sh\n"
    'while [ "$(getprop sys.boot_completed 2>/dev/null)" != "1" ]; do\n'
    "  sleep 2\n"
    "done\n"
    "for d in /data/user/0/com.xiaomi.market/files/download_icon /data/user/0/com.xiaomi.market/cache/icons; do\n"
    '  [ -d "$d" ] && rm -rf "$d"/* 2>/dev/null || true\n'
    "done\n"
).encode("utf-8")
MAGISK_UNINSTALL = (
    "#!/system/bin/sh\n"
    "rm -rf /data/system/package_cache/* \\\n"
    "       /data/system/theme_magic/customized_icons/* \\\n"
    "       /data/system/customized_icons/* \\\n"
    "       /data/user/0/com.xiaomi.market/files/download_icon/* \\\n"
    "       /data/user/0/com.xiaomi.market/cache/icons/* 2>/dev/null || true\n"
).encode("utf-8")
HUAWEI_UNLOCK = (
    '<?xml version="1.0" encoding="utf-8"?>\n'
    "<HWTheme>\n"
    '  <item style="magazine"/>\n'
    '  <item wallpaper="unlock_wallpaper_0.jpg"/>\n'
    "</HWTheme>\n"
).encode("utf-8")
HONOR_UNLOCK = (
    '<?xml version="1.0" encoding="utf-8"?>\n'
    "<HnTheme>\n"
    '  <item style="magazine"/>\n'
    '  <item wallpaper="unlock_wallpaper_0.jpg"/>\n'
    "</HnTheme>\n"
).encode("utf-8")
VIVO_ICONSIZE = (
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    "<ICONSIZE>\n"
    "  <width>63</width>\n"
    "  <height>63</height>\n"
    "  <leftoffset>0</leftoffset>\n"
    "  <topoffset>0</topoffset>\n"
    "  <foldericonwidth>46</foldericonwidth>\n"
    "  <foldericonheight>46</foldericonheight>\n"
    "  <folderpreviewcolumn>3</folderpreviewcolumn>\n"
    "  <folderpreviewrow>3</folderpreviewrow>\n"
    "  <folderpreviewpadding>0</folderpreviewpadding>\n"
    "  <version>1</version>\n"
    "  <supporticonraduischange>1</supporticonraduischange>\n"
    "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
    "  <defaultvariableiconradius>48</defaultvariableiconradius>\n"
    "  <variableiconminradius>12</variableiconminradius>\n"
    "  <variableiconmaxradius>99</variableiconmaxradius>\n"
    "  <roundiconradius>99</roundiconradius>\n"
    "  <folder_color>#80f7f7f7</folder_color>\n"
    "  <originostheme>1</originostheme>\n"
    "</ICONSIZE>\n"
).encode("utf-8")
VIVO_ICONSIZE_XXXHDPI = (
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    "<ICONSIZE>\n"
    "  <width>52</width>\n"
    "  <height>52</height>\n"
    "  <leftoffset>0</leftoffset>\n"
    "  <topoffset>0</topoffset>\n"
    "  <foldericonwidth>42</foldericonwidth>\n"
    "  <foldericonheight>42</foldericonheight>\n"
    "  <folderpreviewcolumn>3</folderpreviewcolumn>\n"
    "  <folderpreviewrow>3</folderpreviewrow>\n"
    "  <folderpreviewpadding>0</folderpreviewpadding>\n"
    "  <version>1</version>\n"
    "  <supporticonraduischange>1</supporticonraduischange>\n"
    "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
    "  <defaultvariableiconradius>66</defaultvariableiconradius>\n"
    "  <variableiconminradius>12</variableiconminradius>\n"
    "  <variableiconmaxradius>132</variableiconmaxradius>\n"
    "  <roundiconradius>132</roundiconradius>\n"
    "  <shape>1</shape>\n"
    "  <folder_color>#80f7f7f7</folder_color>\n"
    "  <originostheme>1</originostheme>\n"
    "</ICONSIZE>\n"
).encode("utf-8")


class CompliantZip:
    """ZIP writer emitting DOS attributes, explicit STORED folders, and no data descriptors."""

    def __init__(self, path: Path, max_bytes: int | None = None, case_sensitive: bool = False):
        self.path = path
        self.max_bytes = max_bytes
        self._case_sensitive = case_sensitive
        self._zf = ZipFile(path, "w", allowZip64=False)
        self._lower: set[str] = set()
        now = time.localtime()
        year = min(max(now.tm_year, 1980), 2107)
        self._date_time = (year, now.tm_mon, now.tm_mday, now.tm_hour, now.tm_min, now.tm_sec)
        self._bytes = 22  # EOCD

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        self._zf.close()

    @property
    def estimated_size(self) -> int:
        return self._bytes

    def _entry_overhead(self, name: str) -> int:
        return 30 + 46 + 2 * len(name.encode("utf-8"))

    def _key(self, name: str) -> str:
        return name if self._case_sensitive else name.lower()

    def _missing_parents(self, path: str) -> list[str]:
        parts = path.split("/")[:-1]
        out = []
        acc = ""
        for part in parts:
            acc += part + "/"
            if self._key(acc) not in self._lower:
                out.append(acc)
        return out

    def _make_info(self, name: str, compress_type: int, is_dir: bool) -> ZipInfo:
        zi = ZipInfo(name, date_time=self._date_time)
        zi.create_system = 0
        zi.compress_type = compress_type
        zi.external_attr = 0x10 if is_dir else 0x20
        zi.flag_bits = 0x0800
        return zi

    def add_dir(self, raw_name: str) -> bool:
        name = raw_name if raw_name.endswith("/") else raw_name + "/"
        if self._key(name) in self._lower:
            return False
        parents = self._missing_parents(name[:-1])
        add = self._entry_overhead(name) + sum(self._entry_overhead(p) for p in parents)
        if self.max_bytes is not None and self._bytes + add > self.max_bytes:
            return False
        for parent in parents:
            self._zf.writestr(self._make_info(parent, ZIP_STORED, True), b"")
            self._lower.add(self._key(parent))
            self._bytes += self._entry_overhead(parent)
        self._zf.writestr(self._make_info(name, ZIP_STORED, True), b"")
        self._lower.add(self._key(name))
        self._bytes += self._entry_overhead(name)
        return True

    def put_bytes(self, name: str, data: bytes, deflate: bool = False) -> bool:
        if self._key(name) in self._lower:
            return False
        parents = self._missing_parents(name)
        # Estimate using uncompressed payload as a conservative upper bound when deflating.
        add = self._entry_overhead(name) + len(data) + sum(self._entry_overhead(p) for p in parents)
        if self.max_bytes is not None and self._bytes + add > self.max_bytes:
            return False
        for parent in parents:
            self._zf.writestr(self._make_info(parent, ZIP_STORED, True), b"")
            self._lower.add(self._key(parent))
            self._bytes += self._entry_overhead(parent)
        method = ZIP_DEFLATED if deflate and data else ZIP_STORED
        self._zf.writestr(self._make_info(name, method, False), data, compresslevel=6 if method == ZIP_DEFLATED else None)
        info = self._zf.getinfo(name)
        self._lower.add(self._key(name))
        self._bytes += self._entry_overhead(name) + info.compress_size
        return True

    def put_file(self, name: str, src: Path) -> bool:
        if self._key(name) in self._lower:
            return False
        size = src.stat().st_size
        parents = self._missing_parents(name)
        add = self._entry_overhead(name) + size + sum(self._entry_overhead(p) for p in parents)
        if self.max_bytes is not None and self._bytes + add > self.max_bytes:
            return False
        for parent in parents:
            self._zf.writestr(self._make_info(parent, ZIP_STORED, True), b"")
            self._lower.add(self._key(parent))
            self._bytes += self._entry_overhead(parent)
        # Write via writestr + ZipInfo so both LFH and CD get uniform DOS attrs and no data descriptor.
        self._zf.writestr(self._make_info(name, ZIP_STORED, False), src.read_bytes())
        info = self._zf.getinfo(name)
        self._lower.add(self._key(name))
        self._bytes += self._entry_overhead(name) + info.compress_size
        return True


def is_dialer_package(package: str) -> bool:
    return package == "com.android.dialer" or package.endswith(".dialer") or package.endswith(".phone")


def is_dialer(full_cls: str) -> bool:
    simple = full_cls.rsplit(".", 1)[-1].lower()
    return any(tok in simple for tok in ("dial", "phone", "call", "twelvekey"))


def available_drawables(apk: ZipFile, aliases: dict[str, str]) -> set[str]:
    prefix = "res/drawable-nodpi-v4/"
    found: set[str] = set()
    for name in apk.namelist():
        if not name.startswith(prefix) or "/" in name[len(prefix):]:
            continue
        if name.endswith(".webp"):
            found.add(name[len(prefix):-5])
        elif name.endswith(".png"):
            found.add(name[len(prefix):-4])
    for alias_id, target_id in aliases.items():
        if target_id in found:
            found.add(alias_id)
    return found


def load_aliases(apk: ZipFile) -> dict[str, str]:
    if "assets/aliases.tsv" not in apk.namelist():
        return {}
    aliases: dict[str, str] = {}
    for line in apk.read("assets/aliases.tsv").decode("utf-8").splitlines():
        parts = line.split("\t")
        if len(parts) >= 2:
            aliases[parts[0]] = parts[1]
    return aliases


def parse_mapping(xml_bytes: bytes, aliases: dict[str, str] | None = None):
    alias_map = aliases or {}
    pkg_keys = defaultdict(set)
    pkg_items = defaultdict(list)
    for entry in ET.fromstring(xml_bytes):
        if entry.tag not in ("item", "package"):
            continue
        raw_key = entry.attrib["drawable"]
        if not re.fullmatch(r"[a-z0-9_]+", raw_key):
            raise ValueError(f"图片编号异常 {raw_key}")
        key = alias_map.get(raw_key, raw_key)
        if entry.tag == "item":
            match = re.fullmatch(r"ComponentInfo\{([\w.]+)/([^/{}]+)\}", entry.attrib["component"])
            if not match:
                raise ValueError("启动组件格式错误")
            package, cls = match[1], match[2]
            if cls.startswith("."):
                cls = package + cls
            if not VALID_NAME.fullmatch(package) or re.search(r"[\s\x00-\x1f\x7f]", cls):
                raise ValueError(f"组件格式异常 {package}/{cls}")
            pkg_keys[package].add(key)
            pkg_items[package].append((cls, key))
        else:
            package = entry.attrib["name"]
            if not VALID_NAME.fullmatch(package):
                raise ValueError(f"包名异常 {package}")
            pkg_keys[package].add(key)
    if not pkg_keys:
        raise ValueError("未找到图标映射")
    return pkg_keys, pkg_items


def resolve_entries(pkg_keys, pkg_items, allow_activity: bool):
    entries = {}
    rows = []
    for package in sorted(pkg_keys):
        keys = pkg_keys[package]
        if len(keys) == 1:
            entries[package] = next(iter(keys))
            continue
        if not allow_activity:
            rows.append((package, "多图跳过", " ".join(sorted(keys))))
            continue
        items = pkg_items.get(package, [])
        added = 0
        prefer_dialer = is_dialer_package(package)
        fallback = None
        for cls, key in items:
            if not VALID_NAME.fullmatch(cls) or cls == package:
                continue
            if cls not in entries:
                entries[cls] = key
                added += 1
            if fallback is None and (is_dialer(cls) if prefer_dialer else not is_dialer(cls)):
                fallback = key
        if fallback and package not in entries:
            entries[package] = fallback
            added += 1
        if added == 0:
            rows.append((package, "多图跳过", " ".join(sorted(keys))))
    return entries, rows


def is_vendor_system_key(fmt: str, key: str, vivo_style=None) -> bool:
    return _is_vendor_system_key(fmt, key, vivo_style)


def supplement_system_slots(
    fmt: str,
    entries: dict[str, str],
    available: set[str],
    aliases: dict[str, str] | None = None,
    vivo_style=None,
    installed_lower: set[str] | None = None,
) -> dict[str, str]:
    out = dict(entries)
    existing_lower = {k.lower() for k in out}
    alias_map = aliases or {}
    expanded_installed = expand_installed_packages(installed_lower) if installed_lower is not None else None
    for target, drawable_id, always in _vendor_fallbacks(fmt, vivo_style):
        low = target.lower()
        if low in existing_lower:
            continue
        if not always and expanded_installed is not None and not _matches_installed_package(target, expanded_installed):
            continue
        effective = alias_map.get(drawable_id, drawable_id)
        if effective in available:
            out[target] = effective
            existing_lower.add(low)
    return out


def expand_vendor_aliases(fmt: str, entries: dict[str, str], vivo_style=None) -> dict[str, str]:
    out = dict(entries)
    existing_lower = {k.lower() for k in out}
    for src, alias in _vendor_aliases(fmt, vivo_style):
        if src in out and alias.lower() not in existing_lower:
            out[alias] = out[src]
            existing_lower.add(alias.lower())
    return out


def expand_hyperos_aliases(entries: dict[str, str]) -> dict[str, str]:
    return expand_vendor_aliases("mtz", entries)


def ascii_title(title: str, version: str) -> str:
    clean = re.sub(r"\s+", " ", re.sub(r"[^A-Za-z0-9 _-]+", "", title)).strip()
    return clean if clean else f"Toast Icons {version}"


def description(fmt: str, args, full_theme: bool = False) -> bytes:
    title = args.title
    en_title = args.ascii_title or ascii_title(title, args.version)
    author = args.author
    ver = args.version
    now_ms = str(time.time_ns() // 1_000_000)

    if fmt == "itz":
        root = ET.Element("theme")
        short_id = str(100_000_000 + (int(time.time()) % 899_999_999))
        for tag, val in (("id", short_id), ("id3", short_id), ("uid", short_id), ("edition", "7"), ("version", ver)):
            ET.SubElement(root, tag).text = val
        if args.rom:
            ET.SubElement(root, "sysromver").text = args.rom
        for plural, singular, zh_val, en_val in (
            ("titles", "title", title, en_title),
            ("authors", "author", author, author),
            ("designers", "designer", author, author),
            ("descriptions", "description", title, en_title),
        ):
            grp = ET.SubElement(root, plural)
            ET.SubElement(grp, singular, locale="zh_CN").text = zh_val
            ET.SubElement(grp, singular, locale="en_US").text = en_val
        ET.SubElement(root, "tool", locale="zh_CN").text = "03"
        ET.SubElement(root, "toolversion").text = "03v4.0.0"
        ET.SubElement(root, "time").text = now_ms
        return ET.tostring(root, encoding="utf-8", xml_declaration=True)

    if fmt == "mtz":
        try:
            ui_num = int(str(args.ui).strip())
        except ValueError:
            ui_num = 15
        adapter_ver = "2.0" if ui_num < 15 else "3.0"
        root = ET.Element("theme")
        for tag, val in (
            ("version", ver),
            ("uiVersion", args.ui),
            ("miuiAdapterVersion", adapter_ver),
            ("author", author),
            ("designer", author),
            ("title", title),
            ("description", title),
        ):
            ET.SubElement(root, tag).text = val
        for plural, singular, zh_val, en_val in (
            ("titles", "title", title, en_title),
            ("authors", "author", author, author),
            ("designers", "designer", author, author),
            ("descriptions", "description", title, en_title),
        ):
            grp = ET.SubElement(root, plural)
            ET.SubElement(grp, singular, locale="zh_CN").text = zh_val
            ET.SubElement(grp, singular, locale="en_US").text = en_val
        return ET.tostring(root, encoding="utf-8", xml_declaration=True)

    if fmt == "hwt":
        root = ET.Element("HwTheme")
        for tag, val in (
            ("title", en_title),
            ("title-cn", title),
            ("author", author),
            ("designer", author),
            ("version", ENGINE_VERSION),
            ("font", "Default"),
            ("font-cn", "默认"),
            ("briefinfo", title),
            ("briefInfo", title),
        ):
            ET.SubElement(root, tag).text = val
        return ET.tostring(root, encoding="utf-8", xml_declaration=True)

    if fmt == "hnt":
        root = ET.Element("HnTheme")
        extra = {
            "extraContentFlag": "0",
            "zh": {"title": title, "briefInfo": title},
            "en": {"title": en_title, "briefInfo": en_title},
        }
        for tag, val in (
            ("title", title),
            ("designer", author),
            ("version", ENGINE_VERSION),
            ("briefInfo", title),
            ("extra", json.dumps(extra, ensure_ascii=False, separators=(",", ":"))),
        ):
            ET.SubElement(root, tag).text = val
        return ET.tostring(root, encoding="utf-8", xml_declaration=True)

    # ColorOS .theme
    uid = uuid.uuid4().hex.upper()
    root = ET.Element("OplusSmartPhoneThemeInfo")
    for tag, val in (
        ("Author", author),
        ("Summary", title),
        ("Description", title),
        ("EditorVersion", args.color_editor),
        ("LastModifyTime", time.strftime("%Y-%m-%d %H:%M:%S")),
        ("IsGlobalTheme", "1" if full_theme else "0"),
        ("UUID", uid),
        ("PackageName", uid),
        ("StandardVersion", "1"),
        ("VersionName", ver),
        ("VersionCode", "1"),
        ("disableLockPictorial", "1"),
        ("enableLauncherApplyEffect", "1"),
    ):
        ET.SubElement(root, tag).text = val
    pkg_info = ET.SubElement(root, "packageInfo")
    mods = _theme_full.COLOR_PACKAGES if full_theme else ("icons", "wallpaper")
    for mod in mods:
        ET.SubElement(pkg_info, "package", name=mod, version="001")
    res_info = ET.SubElement(root, "resolutionInfo")
    ET.SubElement(res_info, "resolution").text = "2400*1080"
    ET.SubElement(res_info, "resolution").text = "1920*1080"
    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def module_id(en_title: str) -> str:
    tokens = [
        t for t in re.split(r"[^a-z0-9]+", en_title.lower())
        if t and not t.isdigit() and t not in ("custom", "icons")
    ]
    base = "_".join(tokens)
    return (f"{base}_icons" if base else "toast_icons")[:64]


def module_version_code(version: str) -> int:
    nums = [int(p) for p in re.split(r"[^0-9]+", version) if p][:3]
    if not nums:
        return 1
    major = min(nums[0], 9999)
    minor = min(nums[1], 99) if len(nums) > 1 else 0
    patch = min(nums[2], 99) if len(nums) > 2 else 0
    code = major * 10000 + minor * 100 + patch
    return code if code > 0 else 1


def module_prop(args) -> bytes:
    clean = lambda s: re.sub(r"[\r\n]+", " ", s).strip()
    en_title = args.ascii_title or ascii_title(args.title, args.version)
    text = (
        f"id={module_id(en_title)}\n"
        f"name={clean(args.title)}\n"
        f"version={clean(args.version)}\n"
        f"versionCode={module_version_code(args.version)}\n"
        f"author={clean(args.author)}\n"
        "description=Toast Icon Pack module (MIUI / HyperOS / OriginOS)\n"
    )
    return text.encode("utf-8")


def dimensions(fmt: str, style):
    cfg = FORMATS[fmt]
    if fmt == "itz" and style is False:
        return cfg["prefix"], 192, 0
    if fmt == "magisk" and style is True:
        return cfg["prefix"], 320, 34
    return cfg["prefix"], cfg["size"], cfg.get("inset", 0)


def render_wallpaper(w: int, h: int, lock: bool, fmt: str = "JPEG") -> bytes:
    if lock:
        c0, c1, c2 = (34, 39, 49), (45, 52, 66), (29, 33, 42)
    else:
        c0, c1, c2 = (252, 248, 242), (244, 236, 224), (235, 224, 208)
    img = Image.new("RGB", (w, h))
    draw = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        if t < 0.52:
            u = t / 0.52
            rgb = tuple(int(c0[i] + (c1[i] - c0[i]) * u) for i in range(3))
        else:
            u = (t - 0.52) / 0.48
            rgb = tuple(int(c1[i] + (c2[i] - c1[i]) * u) for i in range(3))
        draw.line([(0, y), (w, y)], fill=rgb)
    buf = BytesIO()
    if fmt == "PNG":
        img.save(buf, "PNG", compress_level=6)
    else:
        img.save(buf, "JPEG", quality=86)
    return buf.getvalue()


def render_grid(samples: list[bytes], offset: int, cols: int, rows: int, w: int, h: int, fmt: str = "JPEG") -> bytes:
    bg = (250, 245, 238) if offset == 0 else (44, 48, 57)
    page = Image.new("RGB", (w, h), bg)
    cell = min(w // cols, h // rows)
    side = max(1, cell * 72 // 100)
    decoded = []
    for raw in samples:
        with Image.open(BytesIO(raw)) as im:
            decoded.append(im.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS))
    for i in range(cols * rows):
        tile = decoded[(offset + i) % len(decoded)]
        cx = (2 * (i % cols) + 1) * w // (2 * cols)
        cy = (2 * (i // cols) + 1) * h // (2 * rows)
        page.paste(tile, (cx - side // 2, cy - side // 2), tile)
    buf = BytesIO()
    if fmt == "PNG":
        page.save(buf, "PNG", compress_level=6)
    else:
        page.save(buf, "JPEG", quality=90)
    return buf.getvalue()


def _read_icon_raw(apk: ZipFile, key: str) -> bytes:
    base = f"res/drawable-nodpi-v4/{key}"
    try:
        return apk.read(base + ".webp")
    except KeyError:
        return apk.read(base + ".png")


def _render_icon_png_bytes(raw: bytes, key: str, size: int, inset: int) -> bytes:
    with Image.open(BytesIO(raw)) as im:
        if im.format not in ("PNG", "WEBP") or im.width != im.height or im.width > 2048:
            raise ValueError(f"需要方形 PNG 或 WebP {key}")
        side = size - 2 * inset
        icon = im.convert("RGBA").resize((side, side), Image.Resampling.LANCZOS)
        if inset:
            canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            canvas.alpha_composite(icon, (inset, inset))
            icon = canvas
        buf = BytesIO()
        icon.save(buf, "PNG", compress_level=6)
        return buf.getvalue()


def load_icon_png(apk: ZipFile, key: str, size: int, inset: int) -> bytes:
    return _render_icon_png_bytes(_read_icon_raw(apk, key), key, size, inset)


def collect_samples(apk: ZipFile, entries: dict[str, str], size: int, inset: int) -> list[bytes]:
    # Render preview samples without theme inset so ITZ previews never double-shrink icons.
    seen = set()
    samples = []
    for key in entries.values():
        if key in seen:
            continue
        seen.add(key)
        samples.append(load_icon_png(apk, key, size, 0))
        if len(samples) >= 64:
            break
    return samples


def write_icons(apk: ZipFile, entries: dict[str, str], archive: CompliantZip, fmt: str,
                style, max_icons: int, reserve_bytes: int = 0, use_dynamic: bool = False,
                core_keys: set[str] | None = None):
    prefix, size, inset = dimensions(fmt, style)
    rows = []
    seen_lower: set[str] = set()
    rendered: dict[str, bytes] = {}
    color_key_to_file: dict[str, str] = {}
    icon_info = ET.Element("iconinfo") if fmt == "theme" else None
    written = 0
    hit_limit = False
    byte_cap = None if archive.max_bytes is None else max(0, archive.max_bytes - reserve_bytes)
    ordered = sorted(
        entries,
        key=lambda n: (
            0 if is_vendor_system_key(fmt, n, style) else (1 if core_keys and n in core_keys else 2),
            n,
        ),
    )
    workers = min(8, os.cpu_count() or 4)
    batch_size = 256

    def prefetch_keys(start_idx: int, remaining_slots: int):
        batch: list[tuple[str, bytes]] = []
        queued: set[str] = set()
        seen_scan = set(seen_lower)
        slots = remaining_slots
        for cand_name in ordered[start_idx:]:
            if slots <= 0 or len(batch) >= batch_size:
                break
            lower = cand_name.lower()
            if lower in seen_scan:
                continue
            seen_scan.add(lower)
            slots -= 1
            cand_key = entries[cand_name]
            if cand_key in rendered or cand_key in queued:
                continue
            queued.add(cand_key)
            batch.append((cand_key, _read_icon_raw(apk, cand_key)))
        if not batch:
            return
        if len(batch) < 8 or workers <= 1:
            for cand_key, raw in batch:
                rendered[cand_key] = _render_icon_png_bytes(raw, cand_key, size, inset)
            return
        with ThreadPoolExecutor(max_workers=workers) as pool:
            results = pool.map(lambda item: (item[0], _render_icon_png_bytes(item[1], item[0], size, inset)), batch)
            for cand_key, png_bytes in results:
                rendered[cand_key] = png_bytes

    for idx, name in enumerate(ordered):
        key = entries[name]
        if hit_limit or written >= max_icons:
            hit_limit = True
            rows.append((name, "超限省略", key))
            continue
        lower = name.lower()
        if lower in seen_lower:
            rows.append((name, "大小写重名跳过", key))
            continue
        if icon_info is not None and key in color_key_to_file:
            seen_lower.add(lower)
            ET.SubElement(icon_info, "icon", name=color_key_to_file[key], package=name)
            rows.append((name, "已导出", key))
            written += 1
            continue
        if key not in rendered:
            prefetch_keys(idx, max_icons - written)
        seen_lower.add(lower)
        png = rendered[key]
        file_name = f"icon_{len(color_key_to_file) + 1}.png" if fmt == "theme" else f"{name}.png"
        path = prefix + file_name
        projected = archive.estimated_size + len(png) + 128 + 2 * len(path.encode("utf-8"))
        if byte_cap is not None and projected > byte_cap:
            hit_limit = True
            rows.append((name, "超限省略", key))
            continue
        if not archive.put_bytes(path, png, deflate=False):
            hit_limit = True
            rows.append((name, "超限省略", key))
            continue
        if icon_info is not None:
            color_key_to_file[key] = file_name
            ET.SubElement(icon_info, "icon", name=file_name, package=name)
        rows.append((name, "已导出", key))
        written += 1

    if icon_info is not None:
        xml_bytes = ET.tostring(icon_info, encoding="utf-8", xml_declaration=True)
        if not archive.put_bytes("allApps.xml", xml_bytes, deflate=True):
            raise ValueError("ColorOS allApps.xml 写入失败，超出容量上限")
    elif fmt == "mtz" or (fmt == "magisk" and style is not True):
        if not archive.put_bytes("transform_config.xml", _theme_dynamic.miui_transform_config(use_dynamic), deflate=True):
            raise ValueError("transform_config.xml 写入失败，超出容量上限")
    return rows, written


def verify(path: Path, fmt: str, rows, style, max_icons: int, full_theme: bool = False):
    cfg = FORMATS[fmt]
    prefix, size, inset = dimensions(fmt, style)
    expected_entries = [name for name, status, _ in rows if status == "已导出"]
    assert expected_entries and len(expected_entries) <= max_icons
    if cfg["max_bytes"] is not None:
        assert path.stat().st_size <= cfg["max_bytes"], f"{path} 超出体积上限: {path.stat().st_size}"

    def check_headers(zf: ZipFile, label: str):
        seen_lower = set()
        names = set(zf.namelist())
        for info in zf.infolist():
            assert (info.flag_bits & 0x08) == 0, f"{label} 含 Data Descriptor: {info.filename}"
            assert info.create_system == 0, f"{label} 非 DOS 来源: {info.filename}"
            expected_attr = 0x10 if info.is_dir() else 0x20
            assert info.external_attr == expected_attr, f"{label} DOS 属性异常: {info.filename} -> {info.external_attr:#x}"
            if info.is_dir():
                assert info.compress_type == ZIP_STORED and info.file_size == 0
            elif info.file_size > 0:
                assert info.CRC != 0 and info.compress_size > 0
            key = info.filename.lower()
            assert key not in seen_lower, f"{label} 存在大小写重名: {info.filename}"
            seen_lower.add(key)
            if "/" in info.filename.rstrip("/"):
                parts = info.filename.rstrip("/").split("/")[:-1]
                acc = ""
                for part in parts:
                    acc += part + "/"
                    assert acc in names, f"{label} 缺少显式目录项: {acc}"

    with ZipFile(path) as outer:
        assert outer.testzip() is None
        check_headers(outer, path.name)
        if fmt == "magisk":
            for req in (
                "META-INF/com/google/android/updater-script",
                "META-INF/com/google/android/update-binary",
                "module.prop",
                "customize.sh",
                "post-fs-data.sh",
                "service.sh",
                "uninstall.sh",
                "icons",
            ):
                assert req in outer.namelist(), f"缺少 {req}"
            prop_lines = dict(
                line.split("=", 1) for line in outer.read("module.prop").decode("utf-8").splitlines() if "=" in line
            )
            assert re.fullmatch(r"[a-z0-9_]+", prop_lines.get("id", "")), f"module.prop id 异常: {prop_lines.get('id')}"
            assert not re.search(r"\d", prop_lines["id"]), f"module.prop id 不应含版本号: {prop_lines['id']}"
            for key in ("name", "version", "versionCode", "author"):
                assert prop_lines.get(key), f"module.prop 缺少 {key}"
            for script in ("META-INF/com/google/android/update-binary", "customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh"):
                raw = outer.read(script)
                assert not raw.startswith(b"\xef\xbb\xbf"), f"{script} 含 UTF-8 BOM"
                assert b"\r" not in raw, f"{script} 含 CRLF"
                assert b"chattr" not in raw, f"{script} 不应包含 chattr"
            assert b"com.xiaomi.market" in outer.read("service.sh"), "service.sh 缺少应用商店图标缓存清理"
            assert b"/data/user/0" not in outer.read("post-fs-data.sh"), "post-fs-data.sh 不应访问 /data/user/0"
        else:
            meta_name = "themeInfo.xml" if fmt == "theme" else "description.xml"
            root = ET.fromstring(outer.read(meta_name))
            expected_root = {"itz": "theme", "mtz": "theme", "hwt": "HwTheme", "hnt": "HnTheme", "theme": "OplusSmartPhoneThemeInfo"}[fmt]
            assert root.tag == expected_root, f"根节点不符: {root.tag}"
            if fmt == "theme":
                assert EDITOR_VERSION_RE.fullmatch(root.findtext("EditorVersion") or ""), f"ColorOS EditorVersion 异常: {root.findtext('EditorVersion')}"
                declared = {el.attrib.get("name") for el in root.findall("./packageInfo/package")}
                expected_mods = set(_theme_full.COLOR_PACKAGES) if full_theme else {"icons", "wallpaper"}
                assert declared == expected_mods, f"ColorOS packageInfo 异常: {declared} != {expected_mods}"
            if fmt == "hnt":
                assert root.find("screen") is None, "HNT 不应包含 <screen> 标签"
                assert json.loads(root.findtext("extra")).get("extraContentFlag") == "0"
            if fmt in ("hwt", "hnt"):
                assert root.findtext("version") == ENGINE_VERSION
                for req in (
                    "wallpaper/home_wallpaper_0.jpg",
                    "wallpaper/unlock_wallpaper_0.jpg",
                    "unlock/theme.xml",
                    "preview/cover.jpg",
                    "preview/preview_widget_1.jpg",
                    "preview/preview_land_icons_0.jpg",
                    "preview/preview_land_unlock_0.jpg",
                    "preview/preview_land_widget_0.jpg",
                ):
                    assert req in outer.namelist(), f"缺少 {req}"
            if fmt == "mtz":
                for req in (
                    "wallpaper/default_wallpaper.jpg",
                    "wallpaper/default_lock_wallpaper.jpg",
                    "preview/preview_icons_0.jpg",
                    "preview/preview_launcher_0.jpg",
                    "preview/en_US_icons_0.jpg",
                    "preview/en_US_launcher_0.jpg",
                    "preview/preview_lockscreen_0.jpg",
                    "com.miui.home",
                ):
                    assert req in outer.namelist(), f"缺少 {req}"
                with ZipFile(BytesIO(outer.read("com.miui.home"))) as home:
                    assert home.testzip() is None
            if fmt == "itz":
                assert not any(n.startswith("fonts/") for n in outer.namelist()), "ITZ 不应包含 fonts/ 目录"
                for req in ("wallpaper/default_wallpaper.jpg", "wallpaper/default_lock_wallpaper.jpg", "launcher/iconsize.xml", "launcher/xxxhdpi/iconsize.xml", "preview/preview_launcher_0.jpg", "preview/preview_lockscreen_0.jpg", "preview/preview_launcher_1.png", "thumb/thumb_0.png", "thumbnail.png"):
                    assert req in outer.namelist(), f"缺少 {req}"

        nested_bytes = outer.read("icons") if cfg["nested"] else None
        if fmt == "theme":
            with ZipFile(BytesIO(outer.read("wallpaper"))) as wz:
                assert wz.testzip() is None
                check_headers(wz, f"{path.name}:wallpaper")
                for req in ("res/drawable-xxhdpi/oppo_default_wallpaper.jpg", "res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg"):
                    assert req in wz.namelist(), f"ColorOS wallpaper 缺少 {req}"

    with ZipFile(BytesIO(nested_bytes) if nested_bytes is not None else path) as icons:
        assert icons.testzip() is None
        if nested_bytes is not None:
            check_headers(icons, f"{path.name}:icons")
        png_names = [
            n for n in icons.namelist()
            if n.startswith(prefix) and n.endswith(".png") and "/" not in n[len(prefix):]
        ]
        if fmt == "theme":
            assert 1 <= len(png_names) <= len(expected_entries), f"图标数不符: {len(png_names)} / {len(expected_entries)}"
            idx = ET.fromstring(icons.read("allApps.xml"))
            assert idx.tag == "iconinfo"
            assert len(idx) == len(expected_entries), f"allApps.xml 映射数不符: {len(idx)} != {len(expected_entries)}"
            assert {prefix + e.attrib["name"] for e in idx} == set(png_names)
        else:
            assert len(png_names) == len(expected_entries), f"图标数不符: {len(png_names)} != {len(expected_entries)}"
            if fmt == "mtz" or (fmt == "magisk" and style is not True):
                tc = ET.fromstring(icons.read("transform_config.xml"))
                assert tc.tag == "IconTransform", f"transform_config.xml 根节点异常: {tc.tag}"
                has_fancy = any(n.startswith("fancy_icons/") and not n.endswith("/") for n in icons.namelist())
                use_dyn = next((c.attrib.get("value") for c in tc.findall("Config") if c.attrib.get("name") == "UseDynamicIcon"), None)
                if use_dyn is not None:
                    assert use_dyn == ("true" if has_fancy else "false"), f"UseDynamicIcon={use_dyn} 与 fancy_icons 不一致"
            elif fmt == "magisk" and style is True:
                assert "transform_config.xml" not in icons.namelist(), "MAGISK_VIVO 不应包含 transform_config.xml"
        for sample_name in (png_names[0], png_names[-1]):
            with Image.open(BytesIO(icons.read(sample_name))) as im:
                assert im.format == "PNG" and im.size == (size, size) and im.mode == "RGBA"
                if inset:
                    bbox = im.split()[3].getbbox()
                    if bbox:
                        assert min(bbox[0], bbox[1]) >= inset and max(bbox[2], bbox[3]) <= size - inset
    return len(expected_entries)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("output", type=Path, help="输出 .itz / .mtz / .hwt / .hnt / .theme / *magisk.zip")
    for field in ("title", "version", "author"):
        parser.add_argument("--" + field, required=True)
    parser.add_argument("--ascii-title", help="英文/ASCII 标题，默认由 title 自动提取")
    parser.add_argument("--rom", help="指定 ITZ 的 sysromver，默认省略")
    parser.add_argument("--vivo-os", choices=("os6-7", "os4-5"), default="os6-7",
                        help="OriginOS 兼容模式：os6-7（默认严格 0-npTc）或 os4-5（附带 sw360dp 编译态 npTc）")
    parser.add_argument("--ui", default="15", help="指定 MTZ 的 uiVersion，默认 15")
    parser.add_argument("--color-editor", default=DEFAULT_COLOR_EDITOR_VERSION, help="指定 ColorOS EditorVersion（对应 ro.oplus.theme.version），默认 16000")
    parser.add_argument("--max-icons", type=int, help="覆盖厂商默认图标上限")
    parser.add_argument("--dynamic-icons", action="store_true", default=True, help="按 APK 内置动态素材（日历 / 时钟 / 天气）写出动态图标（默认开启）")
    parser.add_argument("--no-dynamic-icons", dest="dynamic_icons", action="store_false", help="关闭动态图标，仅导出静态图标")
    parser.add_argument("--full-theme", action="store_true", help="按 APK 内置主题素材（assets/theme/）导出完整全局主题包")
    pkg_filter = parser.add_mutually_exclusive_group()
    pkg_filter.add_argument("--installed-packages", type=Path, help="仅导出此文件内已安装应用的图标（兼容 pm list packages 格式）")
    pkg_filter.add_argument("--adb-serial", help="通过 adb -s <serial> 读取设备已装应用并仅导出其图标")
    parser.add_argument("--magisk", action="store_true", help="输出 Magisk / KernelSU / APatch 模块（.zip）")
    vivo = parser.add_mutually_exclusive_group()
    vivo.add_argument("--vivo-style", action="store_true", default=None, help="ITZ 或 Magisk 320 px，每边预留 34 px")
    vivo.add_argument("--vivo-compat", dest="vivo_style", action="store_false", help="ITZ 兼容版 192 px，不增加留边")
    args = parser.parse_args()

    target = args.output
    suffix = target.suffix.lstrip(".").lower()
    if args.magisk or target.name.lower().endswith("magisk.zip"):
        if suffix != "zip":
            parser.error("Magisk 模块需使用 .zip 后缀")
        fmt = "magisk"
    else:
        fmt = suffix
    if not EDITOR_VERSION_RE.fullmatch(args.color_editor):
        parser.error("--color-editor 须为 4~6 位数字（如 15000、16000、17000）")
    if args.vivo_style is not None and fmt not in ("itz", "magisk"):
        parser.error("vivo 尺寸选项仅适用 ITZ 或 Magisk 模块")
    if fmt == "magisk" and args.vivo_style is False:
        parser.error("Magisk 模块默认即为 256 px（MIUI / HyperOS），无需 --vivo-compat")
    if fmt not in FORMATS:
        parser.error("仅支持 .itz、.mtz、.hwt、.hnt、.theme 和 *magisk.zip（或 --magisk）")
    cfg = FORMATS[fmt]
    max_icons = args.max_icons if args.max_icons is not None else cfg["max_icons"]
    if max_icons < 1:
        parser.error("--max-icons 必须大于 0")
    target.parent.mkdir(parents=True, exist_ok=True)
    report = target.with_suffix("." + suffix + ".csv")
    if target.exists() or report.exists():
        parser.error("输出文件已存在，请换用新文件名")

    with TemporaryDirectory(dir=target.parent) as folder, ZipFile(args.apk) as apk:
        aliases = load_aliases(apk)
        pkg_keys, pkg_items = parse_mapping(apk.read("assets/appfilter.xml"), aliases)
        entries, skipped_rows = resolve_entries(pkg_keys, pkg_items, cfg["activity"])
        avail = available_drawables(apk, aliases)
        installed = load_installed_packages(args.installed_packages, args.adb_serial)
        entries = supplement_system_slots(fmt, entries, avail, aliases, args.vivo_style, installed_lower=installed)
        entries = expand_vendor_aliases(fmt, entries, args.vivo_style)
        if installed is not None:
            entries = filter_installed_entries(entries, installed)
            expanded = expand_installed_packages(installed)
            skipped_rows = [row for row in skipped_rows if row[0] not in entries and _matches_installed_package(row[0], expanded)]
        else:
            skipped_rows = [row for row in skipped_rows if row[0] not in entries]
        core_ids = load_core_drawable_ids()
        core_keys = {k for k, v in entries.items() if v in core_ids} if core_ids else None
        _, size, inset = dimensions(fmt, args.vivo_style)
        samples = collect_samples(apk, entries, size, inset)
        if not samples:
            raise ValueError("没有可导出的图标")
        result = Path(folder) / target.name
        use_full = bool(args.full_theme and fmt in ("itz", "mtz", "hwt", "hnt", "theme") and _theme_full.has_full_theme(apk))
        full_modules = 0
        with CompliantZip(result, max_bytes=cfg["max_bytes"]) as outer:
            if fmt == "magisk":
                outer.put_bytes("META-INF/com/google/android/updater-script", MAGISK_UPDATER_SCRIPT, deflate=True)
                outer.put_bytes("META-INF/com/google/android/update-binary", MAGISK_UPDATE_BINARY, deflate=True)
                outer.put_bytes("module.prop", module_prop(args), deflate=True)
                outer.put_bytes("customize.sh", MAGISK_CUSTOMIZE, deflate=True)
                outer.put_bytes("post-fs-data.sh", MAGISK_POST_FS_DATA, deflate=True)
                outer.put_bytes("service.sh", MAGISK_SERVICE, deflate=True)
                outer.put_bytes("uninstall.sh", MAGISK_UNINSTALL, deflate=True)
            elif use_full:
                meta = description(fmt, args, full_theme=True)
                outer.put_bytes("themeInfo.xml" if fmt == "theme" else "description.xml", meta, deflate=True)
                dyn_meta = _theme_dynamic.load_meta(apk) if (args.dynamic_icons and _theme_dynamic.needs_huawei_honor_launcher(apk, fmt)) else None
                full_modules = _theme_full.write_full_shell(
                    apk, outer, fmt, samples, Path(folder), CompliantZip,
                    dyn_meta=dyn_meta, legacy_sw360_nptc=(args.vivo_os == "os4-5"),
                )
            else:
                meta = description(fmt, args, full_theme=False)
                if fmt in ("hwt", "hnt"):
                    lock_wall = render_wallpaper(1080, 2160, True)
                    outer.put_bytes("wallpaper/home_wallpaper_0.jpg", render_wallpaper(2160, 2160, False))
                    outer.put_bytes("wallpaper/unlock_wallpaper_0.jpg", lock_wall)
                    outer.put_bytes("unlock/theme.xml", HONOR_UNLOCK if fmt == "hnt" else HUAWEI_UNLOCK, deflate=True)
                    outer.put_bytes("preview/cover.jpg", render_grid(samples, 0, 3, 5, 1080, 1920))
                    outer.put_bytes("preview/icon_small.jpg", render_grid(samples, 0, 3, 2, 510, 340 if fmt == "hwt" else 345))
                    outer.put_bytes("preview/icon_small_1.jpg", render_grid(samples, 0, 2, 2, 640, 640))
                    outer.put_bytes("preview/preview_icons_0.jpg", render_grid(samples, 0, 4, 8, 1080, 2160))
                    outer.put_bytes("preview/preview_icons_1.jpg", render_grid(samples, 32, 4, 8, 1080, 2160))
                    outer.put_bytes("preview/preview_unlock_0.jpg", lock_wall)
                    outer.put_bytes("preview/preview_widget_0.jpg", render_grid(samples, 0, 4, 6, 1080, 2160))
                    outer.put_bytes("preview/preview_widget_1.jpg", render_grid(samples, 24, 4, 6, 1080, 2160))
                    outer.put_bytes("preview/preview_land_icons_0.jpg", render_grid(samples, 0, 6, 4, 2560, 1600))
                    outer.put_bytes("preview/preview_land_unlock_0.jpg", render_wallpaper(2560, 1600, True))
                    outer.put_bytes("preview/preview_land_widget_0.jpg", render_grid(samples, 24, 6, 4, 2560, 1600))
                    outer.put_bytes("description.xml", meta, deflate=True)
                elif fmt == "theme":
                    outer.put_bytes("themeInfo.xml", meta, deflate=True)
                    wall_path = Path(folder) / "wallpaper"
                    with CompliantZip(wall_path) as wz:
                        wz.put_bytes("res/drawable-xxhdpi/oppo_default_wallpaper.jpg", render_wallpaper(1080, 2400, False))
                        wz.put_bytes("res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg", render_wallpaper(1080, 2400, True))
                    outer.put_file("wallpaper", wall_path)
                    outer.put_bytes("picture/res/drawable-xxhdpi/preview_lock.png", render_wallpaper(1080, 2400, True, "PNG"))
                    outer.put_bytes("picture/res/drawable-xxhdpi/preview_menu.png", render_grid(samples, 0, 4, 8, 1080, 2400, "PNG"))
                    outer.put_bytes("picture/res/drawable-xxhdpi/preview_third.png", render_grid(samples, 32, 4, 8, 1080, 2400, "PNG"))
                    outer.put_bytes("picture/res/drawable-xxhdpi/thumbnail.png", render_grid(samples, 0, 3, 4, 540, 720, "PNG"))
                elif fmt == "mtz":
                    lock_wall = render_wallpaper(1080, 2400, True)
                    preview0 = render_grid(samples, 0, 4, 8, 1080, 2400)
                    outer.put_bytes("description.xml", meta, deflate=True)
                    outer.put_bytes("wallpaper/default_wallpaper.jpg", render_wallpaper(1080, 2400, False))
                    outer.put_bytes("wallpaper/default_lock_wallpaper.jpg", lock_wall)
                    outer.put_bytes("preview/preview_icons_0.jpg", preview0)
                    outer.put_bytes("preview/preview_launcher_0.jpg", preview0)
                    outer.put_bytes("preview/en_US_icons_0.jpg", preview0)
                    outer.put_bytes("preview/en_US_launcher_0.jpg", preview0)
                    outer.put_bytes("preview/preview_lockscreen_0.jpg", lock_wall)
                    outer.put_bytes("com.miui.home", EMPTY_ZIP, deflate=False)
                else:
                    lock_wall = render_wallpaper(1080, 2376, True)
                    outer.put_bytes("description.xml", meta, deflate=True)
                    outer.put_bytes("wallpaper/default_wallpaper.jpg", render_wallpaper(1080, 2376, False))
                    outer.put_bytes("wallpaper/default_lock_wallpaper.jpg", lock_wall)
                    outer.put_bytes("launcher/iconsize.xml", VIVO_ICONSIZE, deflate=True)
                    outer.put_bytes("launcher/xxxhdpi/iconsize.xml", VIVO_ICONSIZE_XXXHDPI, deflate=True)
                    outer.put_bytes("preview/preview_launcher_0.jpg", render_grid(samples, 0, 4, 8, 1080, 2376))
                    outer.put_bytes("preview/preview_lockscreen_0.jpg", lock_wall)
                    full_png = render_grid(samples, 0, 4, 8, 1080, 2376, "PNG")
                    outer.put_bytes("preview/preview_launcher_1.png", full_png)
                    outer.put_bytes("thumb/thumb_0.png", full_png)
                    outer.put_bytes("thumbnail.png", render_grid(samples, 0, 3, 4, 540, 720, "PNG"))

            dynamic_groups = 0
            if cfg["nested"]:
                if not use_full and args.dynamic_icons and fmt in ("hwt", "hnt"):
                    _theme_dynamic.write_launcher_module(apk, outer, fmt, Path(folder), CompliantZip)
                remaining = None if cfg["max_bytes"] is None else max(0, cfg["max_bytes"] - outer.estimated_size - 4096)
                reserve = min(2 * MIB, 65536 + len(entries) * 128) if fmt == "theme" else 4096 if fmt == "mtz" else 0
                module = Path(folder) / "icons"
                with CompliantZip(module, max_bytes=remaining) as inner:
                    if args.dynamic_icons:
                        dynamic_groups = _theme_dynamic.write_inner_dynamic(apk, inner, fmt, args.vivo_style)
                    rows, written = write_icons(apk, entries, inner, fmt, args.vivo_style, max_icons, reserve, dynamic_groups > 0, core_keys=core_keys)
                if not written:
                    raise ValueError("没有可导出的图标")
                if not outer.put_file("icons", module):
                    raise ValueError("导出主题包超出厂商容量上限")
            else:
                if args.dynamic_icons and fmt == "itz":
                    dynamic_groups = _theme_dynamic.write_vivo_dynamic(apk, outer, size, inset)
                rows, written = write_icons(apk, entries, outer, fmt, args.vivo_style, max_icons, core_keys=core_keys)
                if not written:
                    raise ValueError("没有可导出的图标")

        all_rows = rows + skipped_rows
        count = verify(result, fmt, all_rows, args.vivo_style, max_icons, full_theme=use_full)
        with report.open("x", encoding="utf-8-sig", newline="") as stream:
            writer = csv.writer(stream)
            writer.writerow(["名称", "处理结果", "图标 ID"])
            writer.writerows(all_rows)
        result.rename(target)
        size_mib = target.stat().st_size / MIB
        omitted = sum(1 for _, st, _ in all_rows if st == "超限省略")
        case_skip = sum(1 for _, st, _ in all_rows if st == "大小写重名跳过")
        dyn_text = f"，动态组 {dynamic_groups}" if dynamic_groups else ""
        full_text = f"，完整模块 {full_modules}" if full_modules else ""
        print(f"{target} ({size_mib:.1f} MiB) 已写入 {count} 枚图标{dyn_text}{full_text}，多图跳过 {len(skipped_rows)}，大小写去重 {case_skip}，超限省略 {omitted}")


if __name__ == "__main__":
    main()
