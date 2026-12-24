"""Shared helpers for IconKit build, audit, and validation scripts."""
import os
import re
import shutil
from pathlib import Path
from xml.etree import ElementTree as ET

SDK_PLATFORM = 'android-36'
BUILD_TOOLS = '37.0.0'
COMPONENT_RE = re.compile(r'ComponentInfo\{([^/{}]+)/([^/{}]+)\}')
SHARED_TABLES = (
    'assets/catalog.tsv',
    'assets/appfilter.xml',
    'assets/aliases.tsv',
    'assets/launcher-labels.tsv',
    'assets/no-launcher.tsv',
    'assets/search-aliases.tsv',
    'assets/series-icons.tsv',
    'assets/region-series.tsv',
    'assets/glass-icon-tuning.tsv',
    'design/oem-packages.tsv',
    'design/core-apps.tsv',
    'design/glass-tuning-curated.tsv',
    'design/theme-vendors.json',
    'design/evidence/components-feedback.tsv',
    'design/evidence/components-oem.tsv',
    'design/evidence/components-historical.tsv',
    'design/evidence/manifests.tsv',
    'design/evidence/vivo-review.tsv',
)
SMARTISAN_TABLES = (
    'design/smartisan.tsv',
    'design/smartisan-exclusions.tsv',
    'design/smartisan-preferences.tsv',
    'design/smartisan-firmware.tsv',
    'design/smartisan-library.tsv',
    'design/smartisan-roles.tsv',
    'design/smartisan-components.tsv',
    'design/smartisan-labels.tsv',
    'design/smartisan-apks.tsv',
    'design/smartisan-tables.tsv',
)


def read_tsv(path):
    """Read UTF-8 tab-separated rows without CSV quote interpretation."""
    return [line.split('\t') for line in Path(path).read_text(encoding='utf-8').splitlines()]


def read_tsv_data(path):
    """Read UTF-8 tab-separated rows, skipping blank and #-comment lines."""
    rows = []
    for line in Path(path).read_text(encoding='utf-8').splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith('#'):
            continue
        rows.append(line.split('\t'))
    return rows


def parse_appfilter(source):
    """Parse appfilter.xml into (items, packages, calendars) dicts.

    items: {component: drawable}
    packages: {pkg: drawable}
    calendars: {component: prefix}
    """
    if isinstance(source, Path):
        root = ET.parse(source).getroot()
    else:
        root = ET.fromstring(source)
    items, packages, calendars = {}, {}, {}
    for node in root:
        if node.tag == 'item':
            component = node.get('component', '')
            drawable = node.get('drawable', '')
            if not COMPONENT_RE.fullmatch(component) or not drawable:
                raise ValueError(f'启动组件映射无效：{component} -> {drawable}')
            if component in items:
                raise ValueError(f'启动组件映射冲突/重复：{component}')
            items[component] = drawable
        elif node.tag == 'package':
            name = node.get('name', '')
            drawable = node.get('drawable', '')
            if not name or not drawable:
                raise ValueError(f'包级映射无效：{name} -> {drawable}')
            if name in packages:
                raise ValueError(f'包名默认映射冲突/重复：{name}')
            packages[name] = drawable
        elif node.tag == 'calendar':
            component = node.get('component', '')
            prefix = node.get('prefix', '')
            if not COMPONENT_RE.fullmatch(component) or not prefix:
                raise ValueError(f'动态日历映射无效：{component} -> {prefix}')
            calendars[component] = prefix
    return items, packages, calendars


def component_package(component):
    match = COMPONENT_RE.fullmatch(component)
    if not match:
        raise ValueError(f'启动组件格式错误：{component}')
    return match[1]


def sdk_tools():
    sdk = Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
               or Path.home() / 'Library/Android/sdk').resolve()
    return sdk, sdk / 'build-tools' / BUILD_TOOLS, sdk / 'platforms' / SDK_PLATFORM / 'android.jar'


def write_if_changed(path, content):
    path = Path(path)
    data = content.encode('utf-8') if isinstance(content, str) else content
    if path.is_file() and path.read_bytes() == data:
        return False
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    return True


def link_or_copy(src, dst):
    try:
        os.link(src, dst)
    except OSError:
        shutil.copyfile(src, dst)
