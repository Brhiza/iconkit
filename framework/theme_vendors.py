"""Single-source loader for vendor theme format limits, aliases, fallbacks, and required files."""
from __future__ import annotations

import json
from pathlib import Path

MIB = 1024 * 1024
ROOT = Path(__file__).resolve().parents[1]
CONFIG_PATH = ROOT / "design/theme-vendors.json"
DATA = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))

ENGINE_VERSION: str = DATA["engineVersion"]
DEFAULT_COLOR_EDITOR_VERSION: str = DATA["defaultColorEditorVersion"]
FORMATS: dict[str, dict] = DATA["formats"]
VENDORS: dict[str, dict] = DATA["vendors"]
REQUIRED_FILES: dict[str, tuple[str, ...]] = {
    key: tuple(items) for key, items in DATA["requiredFiles"].items()
}


def vendor_key(fmt: str, vivo_style=None) -> str | None:
    if fmt == "mtz" or (fmt == "magisk" and vivo_style is not True):
        return "hyperos"
    if fmt == "hwt":
        return "huawei"
    if fmt == "hnt":
        return "honor"
    if fmt in ("itz", "itz_compat") or (fmt == "magisk" and vivo_style is True) or fmt == "magisk_vivo":
        return "vivo"
    if fmt == "theme":
        return "coloros"
    return None


def vendor_aliases(fmt: str, vivo_style=None) -> tuple[tuple[str, str], ...]:
    key = vendor_key(fmt, vivo_style)
    if key is None:
        return ()
    return tuple((src, alias) for src, alias in VENDORS[key]["aliases"])


def vendor_fallbacks(fmt: str, vivo_style=None) -> tuple[tuple[str, str, bool], ...]:
    key = vendor_key(fmt, vivo_style)
    if key is None:
        return ()
    return tuple(
        (row["target"], row["drawable"], bool(row["always"]))
        for row in VENDORS[key]["fallbacks"]
    )


def vendor_system_prefixes(fmt: str, vivo_style=None) -> tuple[str, ...]:
    key = vendor_key(fmt, vivo_style)
    if key is None:
        return ()
    return tuple(VENDORS[key]["systemPrefixes"])


def vendor_system_exact(fmt: str, vivo_style=None) -> frozenset[str]:
    key = vendor_key(fmt, vivo_style)
    if key is None:
        return frozenset()
    return frozenset(VENDORS[key]["systemExact"])


def is_vendor_system_key(fmt: str, key: str, vivo_style=None) -> bool:
    if not key:
        return False
    return key in vendor_system_exact(fmt, vivo_style) or key.startswith(
        vendor_system_prefixes(fmt, vivo_style)
    )


def format_max_bytes() -> dict[str, int | None]:
    return {
        key: FORMATS[key]["maxBytes"]
        for key in ("itz", "mtz", "hwt", "hnt", "theme", "magisk")
    }
