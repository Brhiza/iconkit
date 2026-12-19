"""Build both custom-pack resource tables with one offline activity and one dex."""
import base64
import os
import re
import shutil
import struct
import subprocess
import zlib
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile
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
    compressor = zlib.compressobj(level=6, wbits=-15)
    compressed = compressor.compress(b''.join(chunks)) + compressor.flush()
    Path(path).write_bytes(BUNDLE_MAGIC + compressed)


def build_templates(product, work, assets, packed, tools, jar):
    work.mkdir()
    base = product.manifest
    manifest = ET.Element('manifest',dict(base.attrib,package=product.package+'.custom'))
    manifest.append(base.find('uses-sdk'))
    app = ET.SubElement(manifest,'application',{NS+'label':product.custom, NS+'allowBackup':'false',
        NS+'icon':'@mipmap/ic_launcher', NS+'theme':'@android:style/Theme.Material.Light.Dialog.Alert'})
    activity = ET.SubElement(app,'activity',{NS+'name':'com.alice.toast.custom.PackInfo',NS+'exported':'true'})
    for intent in base.findall('application/activity/intent-filter'):
        if any('THEME' in child.get(NS+'name','') for child in intent):
            activity.append(intent)
    if not len(activity):
        raise ValueError('缺少桌面主题入口')
    ET.register_namespace('android',NS[1:-1])
    ET.ElementTree(manifest).write(work/'AndroidManifest.xml',encoding='utf-8')
    source = product.root/'tools/PackInfo.java'
    subprocess.run(['javac','--release','11','-encoding','UTF-8','-classpath',jar,'-d',work,source],check=True)
    subprocess.run([tools/'d8','--min-api','26','--lib',jar,'--output',work,
                    work/'com/alice/toast/custom/PackInfo.class'],check=True)
    res = work/'res'
    shutil.copytree(product.root/'res/mipmap-xxhdpi',res/'mipmap-xxhdpi')
    (res/'xml').mkdir()
    for name in ('drawable.xml','appfilter.xml'):
        shutil.copyfile(assets/name,res/'xml'/name)
    tiny = work/'tiny.png'
    tiny.write_bytes(TINY)
    writer = product.root/'src/com/alice/toast/PackWriter.java'
    limit = int(re.search(r'LOCAL_ICON_LIMIT=(\d+)',writer.read_text())[1])
    images = res/'drawable-nodpi'
    images.mkdir()
    for i in range(limit):
        os.link(tiny,images/f'toast_local_{i}.png')
    for icon in (assets/'smartisan').glob('*.png'):
        os.link(tiny,images/icon.name)
    for icon in packed.iterdir():
        os.link(tiny,images/(icon.stem+'.png'))

    for kind in ['base','webp']:
        if kind=='webp':
            for icon in packed.glob('*.webp'):
                (images/(icon.stem+'.png')).rename(images/icon.name)
        compiled = work/(kind+'.zip')
        skeleton = work/(kind+'.apk')
        subprocess.run([tools/'aapt2','compile','--dir',res,'--no-crunch','-o',compiled],check=True)
        subprocess.run([tools/'aapt2','link','-I',jar,'--manifest',work/'AndroidManifest.xml',
                        '-o',skeleton,compiled],check=True)
        with ZipFile(skeleton) as src:
            if not {PREFIX+p.name for p in images.iterdir()} <= set(src.namelist()):
                raise ValueError('自选模板缺少资源')
            entries = [(name, src.read(name)) for name in
                       ('resources.arsc','AndroidManifest.xml','res/mipmap-xxhdpi-v4/ic_launcher.png','res/xml/drawable.xml')]
            entries.append(('classes.dex', (work/'classes.dex').read_bytes()))
            placeholder = src.read(PREFIX+'toast_local_0.png')
            for i in range(1, limit):
                if src.read(f'{PREFIX}toast_local_{i}.png') != placeholder:
                    raise ValueError('自选占位图编译结果不一致')
            write_bundle(assets/f'custom_{kind}.dat', entries, limit, placeholder)


if __name__ == '__main__':
    import sys
    import tempfile
    from product import Product
    root = Path(__file__).resolve().parents[1]
    sdk = Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or Path.home()/'Library/Android/sdk')
    with tempfile.TemporaryDirectory(dir=root,prefix='.template.') as tmp:
        folder = Path(tmp)
        assets = folder/'assets'
        assets.mkdir()
        for item in ['smartisan','appfilter.xml','drawable.xml']:
            (assets/item).symlink_to(root/'assets'/item)
        build_templates(Product(root),folder/'templates',assets,
                        Path(sys.argv[1]) if len(sys.argv)>1 else root/'res/drawable-nodpi',
                        sdk/'build-tools/37.0.0',sdk/'platforms/android-35/android.jar')
        name = 'custom_webp.dat' if len(sys.argv)>1 else 'custom_base.dat'
        (assets/name).replace(root/'assets'/name)
