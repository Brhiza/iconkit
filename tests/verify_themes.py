"""Check local theme exports. Example: python3 tests/verify_themes.py [--gray] path/to/*"""
import argparse
import json
import re
import subprocess
import tempfile
from io import BytesIO
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZIP_STORED, ZipFile
from PIL import Image, ImageChops

MIB = 1024 * 1024
ROOTS = {
    '.hnt': 'HnTheme',
    '.hwt': 'HwTheme',
    '.theme': 'OplusSmartPhoneThemeInfo',
    '.itz': 'theme',
    '.mtz': 'theme',
    '.zip': None,
}
MAX_BYTES = {
    '.hnt': 96 * MIB,
    '.hwt': 192 * MIB,
    '.itz': 240 * MIB,
    '.mtz': 240 * MIB,
    '.theme': 240 * MIB,
    '.zip': None,
}
MAX_ICONS = {
    '.itz': 2000,
    '.hnt': 18000,
    '.hwt': 18000,
    '.mtz': 18000,
    '.theme': 18000,
    '.zip': None,
}
REQUIRED_OUTER = {
    '.hwt': {
        'description.xml', 'icons', 'unlock/theme.xml',
        'wallpaper/home_wallpaper_0.jpg', 'wallpaper/unlock_wallpaper_0.jpg',
        'preview/cover.jpg', 'preview/icon_small.jpg', 'preview/icon_small_1.jpg',
        'preview/preview_icons_0.jpg', 'preview/preview_icons_1.jpg',
        'preview/preview_unlock_0.jpg', 'preview/preview_widget_0.jpg',
        'preview/preview_land_icons_0.jpg',
    },
    '.hnt': {
        'description.xml', 'icons', 'unlock/theme.xml',
        'wallpaper/home_wallpaper_0.jpg', 'wallpaper/unlock_wallpaper_0.jpg',
        'preview/cover.jpg', 'preview/icon_small.jpg', 'preview/icon_small_1.jpg',
        'preview/preview_icons_0.jpg', 'preview/preview_icons_1.jpg',
        'preview/preview_unlock_0.jpg', 'preview/preview_widget_0.jpg',
        'preview/preview_land_icons_0.jpg',
    },
    '.theme': {
        'themeInfo.xml', 'icons', 'wallpaper',
        'picture/res/drawable-xxhdpi/preview_lock.png',
        'picture/res/drawable-xxhdpi/preview_menu.png',
        'picture/res/drawable-xxhdpi/preview_third.png',
        'picture/res/drawable-xxhdpi/thumbnail.png',
    },
    '.mtz': {
        'description.xml', 'icons',
        'wallpaper/default_wallpaper.jpg', 'wallpaper/default_lock_wallpaper.jpg',
        'preview/preview_icons_0.jpg', 'preview/preview_launcher_0.jpg',
        'preview/en_US_icons_0.jpg', 'preview/en_US_launcher_0.jpg',
        'preview/preview_lockscreen_0.jpg',
    },
    '.itz': {
        'description.xml', 'launcher/iconsize.xml',
        'wallpaper/default_wallpaper.jpg', 'wallpaper/default_lock_wallpaper.jpg',
        'preview/preview_launcher_0.jpg', 'preview/preview_lockscreen_0.jpg',
        'preview/preview_launcher_1.png', 'thumb/thumb_0.png', 'thumbnail.png',
    },
}


def check_zip_compliance(archive, label):
    names = set(archive.namelist())
    seen_lower = set()
    for info in archive.infolist():
        assert (info.flag_bits & 0x08) == 0, f'{label}: data descriptor set on {info.filename}'
        assert info.create_system == 0, f'{label}: non-DOS origin on {info.filename}'
        expected = 0x10 if info.is_dir() else 0x20
        assert info.external_attr == expected, f'{label}: bad DOS attr {info.external_attr:#x} on {info.filename}'
        if info.is_dir():
            assert info.compress_type == ZIP_STORED and info.file_size == 0, f'{label}: bad dir {info.filename}'
        elif info.file_size > 0:
            assert info.CRC != 0 and info.compress_size > 0, f'{label}: empty local header fields on {info.filename}'
        low = info.filename.lower()
        assert low not in seen_lower, f'{label}: case-insensitive duplicate {info.filename}'
        seen_lower.add(low)
        trimmed = info.filename.rstrip('/')
        if '/' in trimmed:
            acc = ''
            for part in trimmed.split('/')[:-1]:
                acc += part + '/'
                assert acc in names, f'{label}: missing explicit dir {acc} for {info.filename}'


def verify_image(raw, expected_fmt, expected_size):
    with Image.open(BytesIO(raw)) as im:
        assert im.format == expected_fmt and im.size == expected_size, (im.format, im.size, expected_fmt, expected_size)
        im.verify()


def verify(path, gray):
    fmt = path.suffix.lower()
    assert fmt in ROOTS, f'unsupported suffix: {fmt}'
    size_bytes = path.stat().st_size
    if MAX_BYTES[fmt] is not None:
        assert size_bytes <= MAX_BYTES[fmt], f'{path} exceeds {MAX_BYTES[fmt]} bytes ({size_bytes})'

    with ZipFile(path) as archive:
        assert archive.testzip() is None
        check_zip_compliance(archive, path.name)
        names_set = set(archive.namelist())
        is_magisk = fmt == '.zip' and 'module.prop' in names_set
        if is_magisk:
            required_magisk = {
                'META-INF/com/google/android/updater-script',
                'META-INF/com/google/android/update-binary',
                'module.prop', 'customize.sh', 'post-fs-data.sh', 'uninstall.sh', 'icons',
            }
            missing = required_magisk - names_set
            assert not missing, f'{path} missing magisk entries: {sorted(missing)}'
            prop = dict(
                line.split('=', 1)
                for line in archive.read('module.prop').decode('utf-8').splitlines()
                if '=' in line
            )
            assert re.fullmatch(r'[a-z0-9_]+', prop.get('id', '')), f'bad module id: {prop.get("id")}'
            assert not re.search(r'\d', prop['id']), f'module id must not contain digits: {prop["id"]}'
            for key in ('name', 'version', 'versionCode', 'author'):
                assert prop.get(key), f'module.prop missing {key}'
            for script in ('META-INF/com/google/android/update-binary', 'customize.sh', 'post-fs-data.sh', 'uninstall.sh'):
                raw = archive.read(script)
                assert not raw.startswith(b'\xef\xbb\xbf'), f'{script} has UTF-8 BOM'
                assert b'\r' not in raw, f'{script} has CRLF'
                assert b'chattr' not in raw, f'{script} must not contain chattr'
                with tempfile.NamedTemporaryFile(suffix='.sh') as tmp:
                    tmp.write(raw)
                    tmp.flush()
                    assert subprocess.run(['sh', '-n', tmp.name]).returncode == 0, f'sh -n failed: {script}'
            assert b'com.xiaomi.market' in archive.read('post-fs-data.sh'), 'post-fs-data.sh missing market icon cache cleanup'
        if fmt in REQUIRED_OUTER:
            missing = REQUIRED_OUTER[fmt] - names_set
            assert not missing, f'{path} missing shell entries: {sorted(missing)}'
        if ROOTS[fmt]:
            xml_name = 'themeInfo.xml' if fmt == '.theme' else 'description.xml'
            root = ET.fromstring(archive.read(xml_name))
            assert root.tag == ROOTS[fmt], (fmt, root.tag)
            if fmt in ('.hwt', '.hnt'):
                assert root.findtext('version') == '12.0.0', root.findtext('version')
            if fmt == '.hnt':
                extra = json.loads(root.findtext('extra'))
                assert extra.get('extraContentFlag') == '0' and 'zh' in extra and 'en' in extra
            if fmt == '.theme':
                assert re.fullmatch(r'[0-9]{4,6}', root.findtext('EditorVersion') or ''), root.findtext('EditorVersion')
                assert root.find("./packageInfo/package[@name='icons']") is not None
                assert root.find("./packageInfo/package[@name='wallpaper']") is not None
                assert root.find("./packageInfo/package[@name='picture']") is not None
                assert root.findtext('PackageName')
            if fmt == '.mtz':
                assert root.findtext('uiVersion') and root.findtext('miuiAdapterVersion')
            if fmt == '.itz':
                assert root.findtext('id') and root.findtext('id3') and root.findtext('uid')
                assert 'sysromver' not in {e.tag for e in root}

        if fmt in ('.hwt', '.hnt'):
            verify_image(archive.read('wallpaper/home_wallpaper_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('wallpaper/unlock_wallpaper_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/cover.jpg'), 'JPEG', (1080, 1920))
            verify_image(archive.read('preview/preview_icons_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/preview_land_icons_0.jpg'), 'JPEG', (2560, 1600))
        elif fmt == '.theme':
            with ZipFile(BytesIO(archive.read('wallpaper'))) as wz:
                assert wz.testzip() is None
                check_zip_compliance(wz, f'{path.name}:wallpaper')
                verify_image(wz.read('res/drawable-xxhdpi/oppo_default_wallpaper.jpg'), 'JPEG', (1080, 2400))
                verify_image(wz.read('res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg'), 'JPEG', (1080, 2400))
            verify_image(archive.read('picture/res/drawable-xxhdpi/preview_menu.png'), 'PNG', (1080, 2160))
            verify_image(archive.read('picture/res/drawable-xxhdpi/thumbnail.png'), 'PNG', (540, 720))
        elif fmt == '.mtz':
            verify_image(archive.read('wallpaper/default_wallpaper.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/preview_icons_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/preview_launcher_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/en_US_icons_0.jpg'), 'JPEG', (1080, 2160))
            verify_image(archive.read('preview/en_US_launcher_0.jpg'), 'JPEG', (1080, 2160))
        elif fmt == '.itz':
            verify_image(archive.read('wallpaper/default_wallpaper.jpg'), 'JPEG', (1080, 2376))
            verify_image(archive.read('preview/preview_launcher_0.jpg'), 'JPEG', (1080, 2376))
            verify_image(archive.read('preview/preview_launcher_1.png'), 'PNG', (1080, 2376))
            verify_image(archive.read('thumb/thumb_0.png'), 'PNG', (1080, 2376))
            verify_image(archive.read('thumbnail.png'), 'PNG', (540, 720))

        module = BytesIO(archive.read('icons')) if (is_magisk or fmt not in ('.itz', '.zip')) else path

    with ZipFile(module) as icons:
        assert icons.testzip() is None
        if is_magisk or fmt not in ('.itz', '.zip'):
            check_zip_compliance(icons, f'{path.name}:icons')
        prefix = {
            '.itz': 'icons/',
            '.theme': 'res/drawable-xxhdpi/',
            '.mtz': 'res/drawable-xxhdpi/',
        }.get(fmt, 'res/drawable-xxhdpi/' if is_magisk else '')
        names = [
            name for name in icons.namelist()
            if name.startswith(prefix) and name.endswith('.png') and '/' not in name[len(prefix):]
        ]
        assert names and len(names) == len(set(names))
        if MAX_ICONS[fmt] is not None:
            assert len(names) <= MAX_ICONS[fmt], f'{path} icon count {len(names)} > {MAX_ICONS[fmt]}'
        if fmt == '.theme':
            index = ET.fromstring(icons.read('allApps.xml'))
            assert index.tag == 'iconinfo'
            assert sorted(prefix + e.attrib['name'] for e in index) == sorted(names)
            assert len(set(e.attrib['package'] for e in index)) == len(names)
        elif fmt == '.mtz' or is_magisk:
            tc = ET.fromstring(icons.read('transform_config.xml'))
            assert tc.tag == 'IconTransform', tc.tag
        side = 192
        if fmt == '.itz' or is_magisk:
            with Image.open(BytesIO(icons.read(names[0]))) as first:
                side = first.width
                assert side in (192, 320)
        sample_names = names if (gray or len(names) <= 20) else (names[:10] + names[-10:])
        for name in sample_names:
            with Image.open(BytesIO(icons.read(name))) as png:
                assert png.format == 'PNG' and png.size == (side, side) and png.mode == 'RGBA', name
                r, g, b, a = png.split()
                if gray:
                    assert not ImageChops.difference(r, g).getbbox() and not ImageChops.difference(g, b).getbbox(), name
                margin = 34 if side == 320 else 10 if fmt == '.hnt' else 0
                if margin and a.getbbox():
                    x, y, x2, y2 = a.getbbox()
                    assert min(x, y) >= margin and max(x2, y2) <= side - margin, name
        label = 'magisk.zip' if is_magisk else fmt
        print(f'{label} {side}px {len(names)} icons {size_bytes/MIB:.1f} MiB OK')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gray', action='store_true', help='黑白预设且所有来源都勾选')
    parser.add_argument('files', nargs='+', type=Path)
    args = parser.parse_args()
    for path in args.files:
        verify(path, args.gray)
