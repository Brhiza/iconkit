"""Build both custom-pack resource tables with one offline activity and one dex."""
import base64
from concurrent.futures import ThreadPoolExecutor
import json
import re
import shutil
import struct
import subprocess
import zlib
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile
from common import link_or_copy, sdk_tools
from product import NS

TINY = base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=')
PREFIX = 'res/drawable-nodpi-v4/'
BUNDLE_MAGIC = b'TPL1'


def write_bundle(path, entries, placeholder_count, placeholder):
    chunks = [struct.pack('>I', len(entries))]
    for name, data in entries:
        encoded = name.encode('utf-8')
        chunks.append(struct.pack('>H', len(encoded)))
        chunks.append(encoded)
        chunks.append(struct.pack('>I', len(data)))
        chunks.append(data)
    chunks.append(struct.pack('>II', placeholder_count, len(placeholder)))
    chunks.append(placeholder)
    compressor = zlib.compressobj(level=9, wbits=-15)
    compressed = compressor.compress(b''.join(chunks)) + compressor.flush()
    Path(path).write_bytes(BUNDLE_MAGIC + compressed)


def _prepare_dir(target):
    (target / 'drawable-nodpi').mkdir(parents=True, exist_ok=True)
    return target / 'drawable-nodpi'


def build_templates(product, work, assets, packed, tools, jar, res_dir=None):
    work.mkdir()
    base = product.manifest
    manifest = ET.Element('manifest', dict(base.attrib, package=product.package + '.custom'))
    manifest.append(base.find('uses-sdk'))
    app = ET.SubElement(manifest, 'application', {
        NS + 'label': product.custom,
        NS + 'allowBackup': 'false',
        NS + 'usesCleartextTraffic': 'false',
        NS + 'resizeableActivity': 'true',
        NS + 'icon': '@mipmap/ic_launcher',
        NS + 'theme': '@android:style/Theme.Material.Light.Dialog.Alert',
    })
    activity = ET.SubElement(app, 'activity', {
        NS + 'name': 'com.alice.toast.custom.PackInfo',
        NS + 'exported': 'true',
    })
    for intent in base.findall('application/activity/intent-filter'):
        if any('THEME' in child.get(NS + 'name', '') for child in intent):
            activity.append(intent)
    if not len(activity):
        raise ValueError('缺少桌面主题入口')
    ET.register_namespace('android', NS[1:-1])
    ET.ElementTree(manifest).write(work / 'AndroidManifest.xml', encoding='utf-8')

    source = product.root / 'tools/PackInfo.java'
    config = work / 'PackInfoConfig.java'
    copyright_text = product.originals_copyright if product.smartisan else ''
    config.write_text(
        'package com.alice.toast.custom;\n'
        'final class PackInfoConfig {\n'
        f'    static final boolean SMARTISAN = {str(product.smartisan).lower()};\n'
        f'    static final String ORIGINALS_COPYRIGHT = {json.dumps(copyright_text, ensure_ascii=False)};\n'
        '}\n',
        encoding='utf-8',
    )
    subprocess.run(['javac', '--release', '11', '-encoding', 'UTF-8', '-classpath', jar, '-d', work, source, config], check=True)
    classes = sorted((work / 'com/alice/toast/custom').glob('*.class'))
    subprocess.run([tools / 'd8', '--release', '--min-api', '26', '--lib', jar, '--output', work, *classes], check=True)

    tiny = work / 'tiny.png'
    tiny.write_bytes(TINY)
    writer = product.root / 'src/com/alice/toast/PackWriter.java'
    limit_match = re.search(r'LOCAL_ICON_LIMIT\s*=\s*(\d+)', writer.read_text(encoding='utf-8'))
    if not limit_match:
        raise ValueError('无法从 PackWriter.java 读取 LOCAL_ICON_LIMIT')
    limit = int(limit_match[1])

    # Shared resources compiled ONCE (placeholders, smartisan, launcher stub, xml, alias_icons).
    res_common = work / 'res_common'
    common_drawables = _prepare_dir(res_common)
    (res_common / 'mipmap-xxhdpi').mkdir(parents=True)
    link_or_copy(tiny, res_common / 'mipmap-xxhdpi/ic_launcher.png')
    (res_common / 'xml').mkdir(parents=True)
    for name in ('drawable.xml', 'appfilter.xml'):
        shutil.copyfile(assets / name, res_common / 'xml' / name)
    src_res = Path(res_dir) if res_dir is not None else product.root / 'res'
    alias_xml = src_res / 'values/alias_icons.xml'
    if alias_xml.is_file():
        (res_common / 'values').mkdir(parents=True)
        shutil.copyfile(alias_xml, res_common / 'values/alias_icons.xml')
    # Register native ColorOS / OnePlus dynamic icon resource IDs in resources.arsc without bundling PNG bytes inside custom_*.dat.
    src_raw = src_res / 'raw'
    if src_raw.is_dir():
        for xml_name in ('calendar.xml', 'clock.xml', 'weather.xml'):
            xml_file = src_raw / xml_name
            if xml_file.is_file():
                (res_common / 'raw').mkdir(parents=True, exist_ok=True)
                shutil.copyfile(xml_file, res_common / 'raw' / xml_name)
    src_xxhdpi = src_res / 'drawable-xxhdpi'
    if src_xxhdpi.is_dir():
        dyn_pngs = sorted(p for p in src_xxhdpi.iterdir() if p.is_file() and p.name.startswith('ic_dynamic_') and p.suffix == '.png')
        if dyn_pngs:
            (res_common / 'drawable-xxhdpi').mkdir(parents=True, exist_ok=True)
            for p in dyn_pngs:
                link_or_copy(p, res_common / 'drawable-xxhdpi' / p.name)
    for i in range(limit):
        link_or_copy(tiny, common_drawables / f'toast_local_{i}.png')

    # Split packed, series, and smartisan icons into invariant PNGs (compiled once) and WebP-eligible icons (compiled per table).
    res_base = work / 'res_base'
    res_webp = work / 'res_webp'
    base_drawables = _prepare_dir(res_base)
    webp_drawables = _prepare_dir(res_webp)
    expected_base = {p.name for p in common_drawables.iterdir()}
    expected_webp = set(expected_base)
    has_webp_diff = False
    icon_sources = list(packed.iterdir())
    series_dir = assets / 'series'
    if series_dir.is_dir():
        icon_sources.extend(p for p in series_dir.iterdir() if p.suffix in ('.png', '.webp'))
    smartisan_dir = assets / 'smartisan'
    if product.smartisan and smartisan_dir.is_dir():
        icon_sources.extend(p for p in smartisan_dir.iterdir() if p.suffix in ('.png', '.webp'))
    for icon in icon_sources:
        if icon.suffix == '.webp':
            has_webp_diff = True
            link_or_copy(tiny, base_drawables / (icon.stem + '.png'))
            link_or_copy(tiny, webp_drawables / icon.name)
            expected_base.add(icon.stem + '.png')
            expected_webp.add(icon.name)
        else:
            link_or_copy(tiny, common_drawables / icon.name)
            expected_base.add(icon.name)
            expected_webp.add(icon.name)

    common_zip = work / 'common.zip'
    subprocess.run([tools / 'aapt2', 'compile', '--dir', res_common, '--no-crunch', '-o', common_zip], check=True)
    dex_bytes = (work / 'classes.dex').read_bytes()

    def _build_variant(spec):
        kind, diff_dir, expected = spec
        link_inputs = [common_zip]
        if has_webp_diff:
            diff_zip = work / (kind + '.zip')
            subprocess.run([tools / 'aapt2', 'compile', '--dir', diff_dir, '--no-crunch', '-o', diff_zip], check=True)
            link_inputs.append(diff_zip)
        skeleton = work / (kind + '.apk')
        subprocess.run([tools / 'aapt2', 'link', '-I', jar, '--manifest', work / 'AndroidManifest.xml',
                        '-o', skeleton, *link_inputs], check=True)
        with ZipFile(skeleton) as src:
            names = set(src.namelist())
            if not {PREFIX + n for n in expected} <= names:
                raise ValueError('自选模板缺少资源')
            # ic_launcher.png and res/xml/drawable.xml are copied directly from the main APK at export time.
            entries = [
                ('resources.arsc', src.read('resources.arsc')),
                ('AndroidManifest.xml', src.read('AndroidManifest.xml')),
                ('classes.dex', dex_bytes),
            ]
            placeholder = src.read(PREFIX + 'toast_local_0.png')
            for i in range(1, limit):
                if src.read(f'{PREFIX}toast_local_{i}.png') != placeholder:
                    raise ValueError('自选占位图编译结果不一致')
            write_bundle(assets / f'custom_{kind}.dat', entries, limit, placeholder)

    with ThreadPoolExecutor(max_workers=2) as pool:
        list(pool.map(_build_variant, (
            ('base', res_base, expected_base),
            ('webp', res_webp, expected_webp),
        )))


if __name__ == '__main__':
    import sys
    import tempfile
    from pack_data import materialize, write_staged_assets
    from product import Product
    root = Path(__file__).resolve().parents[1]
    product = Product(root)
    _, bt, jar = sdk_tools()
    with tempfile.TemporaryDirectory(dir=root, prefix='.template.') as tmp:
        folder = Path(tmp)
        assets = folder / 'assets'
        assets.mkdir()
        res = folder / 'res'
        (res / 'values').mkdir(parents=True)
        mat = materialize(root, product)
        write_staged_assets(mat, assets)
        (res / 'values/alias_icons.xml').write_bytes(mat.alias_icons_xml_bytes)
        if product.smartisan and (root / 'assets/smartisan').is_dir():
            (assets / 'smartisan').symlink_to(root / 'assets/smartisan')
        build_templates(product, folder / 'templates', assets,
                        Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'res/drawable-nodpi',
                        bt, jar, res_dir=res)
        name = 'custom_webp.dat' if len(sys.argv) > 1 else 'custom_base.dat'
        (assets / name).replace(root / 'assets' / name)
