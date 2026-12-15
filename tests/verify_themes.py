"""Check local phone exports. Example: python3 tests/verify_themes.py --gray path/to/*"""
import argparse
from io import BytesIO
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile
from PIL import Image, ImageChops

ROOTS = {'.hnt':'HnTheme', '.hwt':'HwTheme', '.theme':'OplusSmartPhoneThemeInfo',
         '.itz':'theme', '.mtz':'MIUI-Theme', '.zip':None}


def check_honor(archive):
    for entry in archive.infolist():
        assert entry.create_system==0 and entry.external_attr==(16 if entry.is_dir() else 32), entry.filename


def verify(path,gray):
    fmt=path.suffix.lower()
    with ZipFile(path) as archive:
        assert archive.testzip() is None
        if fmt=='.hnt':
            check_honor(archive)
        if ROOTS[fmt]:
            xml='themeInfo.xml' if fmt=='.theme' else 'description.xml'
            assert ET.fromstring(archive.read(xml)).tag==ROOTS[fmt]
        previews=('preview/preview_launcher_1.png','thumb/thumb_0.png','thumbnail.png') if fmt=='.itz' else ()
        if fmt not in ('.zip','.itz'):
            allowed={xml,'icons'}
            if fmt!='.theme':
                allowed.update(('preview/','preview/preview_icons_0.jpg'))
            if fmt in ('.hwt','.hnt'):
                allowed.update(('preview/preview_icons_1.jpg','preview/icon_small.jpg','preview/icon_small_1.jpg'))
            assert set(archive.namelist())==allowed, path
        if previews:
            for name in previews:
                with Image.open(BytesIO(archive.read(name))) as preview:
                    assert preview.format=='PNG' and preview.size==((540,720) if name=='thumbnail.png' else (1080,2376))
                    preview.verify()
        if fmt in ('.hwt','.hnt','.mtz'):
            with Image.open(BytesIO(archive.read('preview/preview_icons_0.jpg'))) as preview:
                assert preview.size==(1080,2160)
                preview.verify()
        module=BytesIO(archive.read('icons')) if fmt not in ('.itz','.zip') else path
    with ZipFile(module) as icons:
        prefix={'.itz':'icons/','.theme':'res/drawable-xxhdpi/','.mtz':'res/drawable-xxhdpi/'}.get(fmt,'')
        names=[name for name in icons.namelist() if name.endswith('.png') and name not in previews]
        assert names and len(names)==len(set(names))
        extra={'.itz':{'description.xml',*previews},'.theme':{'allApps.xml'}}.get(fmt,set())
        assert set(icons.namelist())==set(names)|extra, path
        if fmt=='.theme':
            index=ET.fromstring(icons.read('allApps.xml'))
            assert index.tag=='iconinfo'
            assert sorted(prefix+e.attrib['name'] for e in index)==sorted(names)
            assert len(set(e.attrib['package'] for e in index))==len(names)
        if fmt=='.hnt':
            check_honor(icons)
        side=192
        if fmt=='.itz':
            with Image.open(BytesIO(icons.read(names[0]))) as first:
                side=first.width
                assert side in (192,320)
        for name in names:
            assert name.startswith(prefix) and '/' not in name[len(prefix):]
            with Image.open(BytesIO(icons.read(name))) as png:
                assert png.format=='PNG' and png.size==(side,side) and png.mode=='RGBA'
                r,g,b,a=png.split()
                if gray:
                    assert not ImageChops.difference(r,g).getbbox() and not ImageChops.difference(g,b).getbbox(), name
                margin=34 if side==320 else 10 if fmt=='.hnt' else 0
                if margin and a.getbbox():
                    x,y,x2,y2=a.getbbox()
                    assert min(x,y)>=margin and max(x2,y2)<=side-margin, name
        print(fmt, side, len(names), 'OK')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gray',action='store_true',help='黑白预设且所有来源都勾选')
    parser.add_argument('files',nargs='+',type=Path)
    args=parser.parse_args()
    for path in args.files:
        verify(path,args.gray)
