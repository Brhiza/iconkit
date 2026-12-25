import json
import struct
import tempfile
import unittest
import zlib
from pathlib import Path
from zipfile import ZipFile
from PIL import Image
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'framework'))
import templates
from cache import ImageCache
from icon_resources import pack, verify, PREFIX
from product import Product


class BuildTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.apk = self.root/'toast-test.apk'
        self.index = self.root/'cache.json'
        self.source = self.root/'png'
        self.source.mkdir()
        for name in ['one','two','toast_self']:
            self.paint(name,(35,70,110,212))

    def paint(self, name, color):
        image = Image.new('RGBA',(128,128),color)
        image.putpixel((0,0),(3,2,1,0))
        image.save(self.source/(name+'.png'))

    def build(self, name, package='test'):
        cache = ImageCache(self.index,package)
        target = self.root/name
        try:
            hits = pack(self.source,target,cache)
        finally:
            cache.close()
        with ZipFile(self.apk,'w') as archive:
            for icon in target.iterdir():
                archive.write(icon,PREFIX+icon.name)
        verify(self.apk,self.source)
        cache.publish(self.apk,self.root/'temp.json')
        self.assertTrue((target/'toast_self.png').is_file())
        return hits

    def test_reuse_change_and_package_isolation(self):
        self.assertEqual(self.build('first'),0)
        self.assertEqual(self.build('second'),2)
        self.paint('two',(44,88,77,99))
        self.assertEqual(self.build('changed'),1)
        self.assertEqual(self.build('different','other'),0)

    def test_broken_cache(self):
        self.build('first')
        self.apk.write_bytes(b'bad')
        self.assertEqual(self.build('repair'),0)
        self.index.write_text('not JSON', encoding='utf-8')
        self.assertEqual(self.build('repair2'),0)
        data = json.loads(self.index.read_text(encoding='utf-8'))
        for record in data['entries'].values():
            record[1] = 'bad'
        self.index.write_text(json.dumps(data), encoding='utf-8')
        self.assertEqual(self.build('repair3'),0)

    def test_negative_png_cache(self):
        grad = Image.frombytes(
            'RGBA',
            (32, 32),
            bytes((x * 8, y * 8, 128, 255)[c] for y in range(32) for x in range(32) for c in range(4)),
        )
        grad.save(self.source / 'grad.png')
        self.assertEqual(self.build('neg1'), 0)
        data = json.loads(self.index.read_text(encoding='utf-8'))
        self.assertIn(['PNG', ''], data['entries'].values())
        self.assertEqual(self.build('neg2'), 2)

    def test_series_prefix_cache(self):
        series_src = self.root / 'series_png'
        series_src.mkdir()
        img = Image.new('RGBA', (128, 128), (20, 120, 200, 220))
        img.putpixel((0, 0), (1, 2, 3, 0))
        img.save(series_src / 'series_demo.png')
        cache1 = ImageCache(self.index, 'test.series')
        out1 = self.root / 'series_out1'
        try:
            hits1 = pack(series_src, out1, cache1, apk_prefix='assets/series/')
        finally:
            cache1.close()
        self.assertEqual(hits1, 0)
        with ZipFile(self.apk, 'w') as zf:
            for icon in out1.iterdir():
                zf.write(icon, 'assets/series/' + icon.name)
        cache1.publish(self.apk, self.root / 'temp_series.json')
        cache2 = ImageCache(self.index, 'test.series')
        out2 = self.root / 'series_out2'
        try:
            hits2 = pack(series_src, out2, cache2, apk_prefix='assets/series/')
        finally:
            cache2.close()
        self.assertEqual(hits2, 1)

    def test_verify_rejects_wrong_pixels(self):
        self.build('initial')
        self.paint('one',(99,12,47,20))
        with self.assertRaises(ValueError):
            verify(self.apk,self.source)

    def test_future_product(self):
        pkg='com.alice.toast.demo'
        providers=''.join(f'<provider android:authorities="{pkg}.{suffix}"/>' for suffix in ['updates','feedback','icons'])
        (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" android:versionCode="2" android:versionName="1.2.3"><application android:label="吐司测试图标包">{providers}</application></manifest>')
        path=self.root/'pack.json'
        path.write_text(json.dumps(dict(style='demo',updates='toast-demo',grade=False)))
        product=Product(self.root)
        self.assertEqual(product.filename('debug'),'toast-demo-icon-pack-1.2.3-debug.apk')
        self.assertEqual(product.custom, '测试 · 自选')
        self.assertIn('STYLE="demo"',product.java())
        self.assertIn('UPDATES="toast-demo"',product.java())
        self.assertFalse(product.smartisan)
        self.assertIn('SMARTISAN=false;',product.java())
        self.assertFalse(product.backdrop)
        self.assertIn('BACKDROP=false;',product.java())
        for style, expected, expected_backdrop in [
            ('toast', True, True),
            ('sugar', False, True),
            ('voxel', False, True),
            ('flow', False, False),
            ('glass', False, True),
            ('fangwu', False, False),
            ('light', True, True),
        ]:
            pkg_s = 'com.alice.toast' if style == 'toast' else 'com.alice.toast.' + style
            prov_s = ''.join(f'<provider android:authorities="{pkg_s}.{suffix}"/>' for suffix in ['updates','feedback','icons'])
            (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg_s}" android:versionCode="1" android:versionName="0.1.0-dev"><application android:label="吐司测试图标包">{prov_s}</application></manifest>')
            path.write_text(json.dumps(dict(style=style,updates='toast-'+style,grade=False)))
            p = Product(self.root)
            self.assertEqual(p.custom, '测试 · 自选')
            self.assertEqual(p.smartisan, expected)
            self.assertIn(f'SMARTISAN={str(expected).lower()};', p.java())
            self.assertEqual(p.backdrop, expected_backdrop)
            self.assertIn(f'BACKDROP={str(expected_backdrop).lower()};', p.java())
        light_pkg = 'com.alice.toast.light'
        light_prov = ''.join(f'<provider android:authorities="{light_pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{light_pkg}" android:versionCode="1" android:versionName="0.1.0-dev"><application android:label="吐司测试图标包">{light_prov}</application></manifest>')
        path.write_text(json.dumps(dict(style='light',updates='toast-light',grade=False,smartisan=False)))
        self.assertFalse(Product(self.root).smartisan)
        path.write_text(json.dumps(dict(style='light',updates='toast-light',grade=False,backdrop=False)))
        self.assertFalse(Product(self.root).backdrop)
        fangwu_pkg = 'com.alice.toast.fangwu'
        fangwu_prov = ''.join(f'<provider android:authorities="{fangwu_pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{fangwu_pkg}" android:versionCode="1" android:versionName="0.1.0-dev"><application android:label="吐司测试图标包">{fangwu_prov}</application></manifest>')
        path.write_text(json.dumps(dict(style='fangwu',updates='toast-fangwu',grade=False,backdrop=True)))
        self.assertTrue(Product(self.root).backdrop)
        path.write_text(json.dumps(dict(style='fangwu',updates='toast-fangwu',grade=False,backdrop='yes')))
        with self.assertRaises(ValueError):
            Product(self.root)
        glass_pkg = 'com.alice.toast.glass'
        glass_prov = ''.join(f'<provider android:authorities="{glass_pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{glass_pkg}" android:versionCode="1" android:versionName="0.1.0-dev"><application android:label="吐司测试图标包">{glass_prov}</application></manifest>')
        path.write_text(json.dumps(dict(style='glass',updates='toast-glass',grade=False,backdrop=False)))
        self.assertFalse(Product(self.root).backdrop)
        flow_pkg = 'com.alice.toast.flow'
        flow_prov = ''.join(f'<provider android:authorities="{flow_pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (self.root/'AndroidManifest.xml').write_text(
            f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{flow_pkg}" '
            f'android:versionCode="1" android:versionName="0.1.0-dev">'
            f'<application android:label="吐司测试图标包">{flow_prov}</application></manifest>'
        )
        path.write_text(json.dumps(dict(style='flow',updates='toast-flow',grade=False,smartisan=True)))
        self.assertTrue(Product(self.root).smartisan)
        path.write_text(json.dumps(dict(style='flow',updates='toast-flow',grade=False,smartisan='yes')))
        with self.assertRaises(ValueError):
            Product(self.root)
        path.write_text(json.dumps(dict(style='flow',updates='toast-flow',grade=False,release_mode='on_demand')))
        p_od = Product(self.root)
        self.assertEqual(p_od.release_mode, 'on_demand')
        self.assertTrue(p_od.on_demand)
        path.write_text(json.dumps(dict(style='flow',updates='toast-flow',grade=False,release_mode='invalid')))
        with self.assertRaises(ValueError):
            Product(self.root)
        (self.root/'AndroidManifest.xml').write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" android:versionCode="2" android:versionName="1.2.3"><application android:label="吐司测试图标包">{providers}</application></manifest>')
        path.write_text(json.dumps(dict(style='toast',updates='toast-demo',grade=True)))
        with self.assertRaises(ValueError):
            Product(self.root)
        toast_pkg = 'com.alice.toast'
        toast_prov = ''.join(f'<provider android:authorities="{toast_pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (self.root/'AndroidManifest.xml').write_text(
            f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{toast_pkg}" '
            f'android:versionCode="1" android:versionName="1.0.0">'
            f'<application android:label="吐司拟物图标包">{toast_prov}</application></manifest>'
        )
        path.write_text(json.dumps(dict(style='toast',updates='toast-skeuomorphic',grade=True,release_mode='on_demand')))
        with self.assertRaises(ValueError):
            Product(self.root)

    def test_template_bundle_format(self):
        bundle = self.root/'custom_base.dat'
        entries = [
            ('resources.arsc', b'PK\x03\x04fake-arsc'),
            ('classes.dex', b'dex\n035\x00payload'),
        ]
        placeholder = b'\x89PNG\r\n\x1a\nplaceholder'
        templates.write_bundle(bundle, entries, 4, placeholder)
        raw = bundle.read_bytes()
        self.assertTrue(raw.startswith(b'TPL1'))
        self.assertNotIn(b'PK\x03\x04', raw)
        self.assertNotIn(b'dex\n', raw)
        payload = zlib.decompress(raw[4:], -15)
        offset = 0
        (count,) = struct.unpack_from('>I', payload, offset)
        offset += 4
        self.assertEqual(count, 2)
        decoded = []
        for _ in range(count):
            (name_len,) = struct.unpack_from('>H', payload, offset)
            offset += 2
            name = payload[offset:offset+name_len].decode('utf-8')
            offset += name_len
            (data_len,) = struct.unpack_from('>I', payload, offset)
            offset += 4
            decoded.append((name, payload[offset:offset+data_len]))
            offset += data_len
        self.assertEqual(decoded, entries)
        p_count, p_len = struct.unpack_from('>II', payload, offset)
        offset += 8
        self.assertEqual((p_count, payload[offset:offset+p_len]), (4, placeholder))
        self.assertEqual(offset + p_len, len(payload))

    def test_stage_manifest_minimizes_permissions_and_queries(self):
        from unittest import mock
        from xml.etree import ElementTree as ET
        import common
        with mock.patch.object(common, 'sdk_tools', return_value=(None, None, None)):
            import importlib
            import build
            importlib.reload(build)
        ns = '{http://schemas.android.com/apk/res/android}'
        manifest_xml = (
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            'package="com.alice.toast.demo" android:versionCode="2" android:versionName="1.2.3">'
            '<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>'
            '<uses-permission android:name="android.permission.INTERNET"/>'
            '<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>'
            '<application android:label="吐司测试图标包"/></manifest>'
        )
        (self.root / 'AndroidManifest.xml').write_text(manifest_xml, encoding='utf-8')
        work = self.root / 'stage'
        work.mkdir()
        with mock.patch.object(build, 'ROOT', self.root):
            staged = build.stage_manifest(work)
            root = ET.parse(staged).getroot()
            self.assertNotIn('package', root.attrib)
            perms = [n.get(f'{ns}name') for n in root.findall('uses-permission')]
            self.assertEqual(perms, ['android.permission.INTERNET', 'android.permission.REQUEST_INSTALL_PACKAGES'])
            self.assertEqual(root.find('application').get(f'{ns}usesCleartextTraffic'), 'false')
            self.assertEqual(root.find('application').get(f'{ns}networkSecurityConfig'), '@xml/network_security_config')
            pkgs = [n.get(f'{ns}name') for n in root.findall('queries/package')]
            self.assertEqual(pkgs.count('com.alice.toast.demo.custom'), 1)
            self.assertEqual(pkgs.count('com.alice.toast.assistant'), 1)
            actions = [
                a.get(f'{ns}name')
                for i in root.findall('queries/intent')
                for a in i.findall('action')
            ]
            self.assertEqual(actions.count('vivo.intent.component.LAUNCHER'), 1)
            bare_main = [
                i for i in root.findall('queries/intent')
                if [a.get(f'{ns}name') for a in i.findall('action')] == ['android.intent.action.MAIN']
                and not i.findall('category')
                and not i.findall('data')
            ]
            self.assertEqual(len(bare_main), 1)
            # Re-running with risky perms present must strip them and not duplicate queries entries.
            (self.root / 'AndroidManifest.xml').write_text(
                manifest_xml.replace(
                    '<application',
                    '<uses-permission android:name="android.permission.REQUEST_DELETE_PACKAGES"/>'
                    '<uses-permission android:name="android.permission.QUERY_ALL_PACKAGES"/>'
                    '<queries><package android:name="com.alice.toast.demo.custom"/>'
                    '<package android:name="com.alice.toast.assistant"/>'
                    '<intent><action android:name="android.intent.action.MAIN"/>'
                    '<category android:name="android.intent.category.LAUNCHER"/></intent>'
                    '<intent><action android:name="vivo.intent.component.LAUNCHER"/></intent>'
                    '<intent><action android:name="android.intent.action.MAIN"/></intent></queries>'
                    '<application',
                ),
                encoding='utf-8',
            )
            staged2 = build.stage_manifest(work)
            root2 = ET.parse(staged2).getroot()
            perms2 = [n.get(f'{ns}name') for n in root2.findall('uses-permission')]
            self.assertEqual(perms2, ['android.permission.INTERNET', 'android.permission.REQUEST_INSTALL_PACKAGES'])
            self.assertEqual(root2.find('application').get(f'{ns}usesCleartextTraffic'), 'false')
            self.assertEqual(root2.find('application').get(f'{ns}networkSecurityConfig'), '@xml/network_security_config')
            self.assertEqual(root2.find('queries/intent/category').get(f'{ns}name'), 'android.intent.category.LAUNCHER')
            pkgs2 = [n.get(f'{ns}name') for n in root2.findall('queries/package')]
            self.assertEqual(pkgs2.count('com.alice.toast.demo.custom'), 1)
            self.assertEqual(pkgs2.count('com.alice.toast.assistant'), 1)
            actions2 = [
                a.get(f'{ns}name')
                for i in root2.findall('queries/intent')
                for a in i.findall('action')
            ]
            self.assertEqual(actions2.count('vivo.intent.component.LAUNCHER'), 1)
            bare_main2 = [
                i for i in root2.findall('queries/intent')
                if [a.get(f'{ns}name') for a in i.findall('action')] == ['android.intent.action.MAIN']
                and not i.findall('category')
                and not i.findall('data')
            ]
            self.assertEqual(len(bare_main2), 1)

    def test_ensure_generated_toast_self_and_catalog_fallback(self):
        from unittest import mock
        import common
        with mock.patch.object(common, 'sdk_tools', return_value=(None, None, None)):
            import importlib
            import build
            importlib.reload(build)
        # Missing toast_self.png should be materialized from ic_launcher.png
        launcher = self.root / 'res/mipmap-xxhdpi/ic_launcher.png'
        nodpi = self.root / 'res/drawable-nodpi'
        launcher.parent.mkdir(parents=True, exist_ok=True)
        nodpi.mkdir(parents=True, exist_ok=True)
        sample_bytes = (self.source / 'toast_self.png').read_bytes()
        launcher.write_bytes(sample_bytes)
        self_png = nodpi / 'toast_self.png'
        self.assertFalse(self_png.exists())
        with mock.patch.object(build, 'ROOT', self.root):
            build._ensure_generated_toast_self()
        self.assertTrue(self_png.is_file())
        self.assertEqual(self_png.read_bytes(), sample_bytes)
        # Existing toast_self.png must not be overwritten
        custom_bytes = b'existing'
        self_png.write_bytes(custom_bytes)
        with mock.patch.object(build, 'ROOT', self.root):
            build._ensure_generated_toast_self()
        self.assertEqual(self_png.read_bytes(), custom_bytes)
        # catalog.py scan fallback when toast_self.png is absent on fresh checkout
        self_png.unlink()
        cat_src = (Path(__file__).resolve().parents[1] / 'tools/catalog.py').read_text(encoding='utf-8')
        self.assertIn("key == 'toast_self' and launcher_path.is_file()", cat_src)

    def test_webp_method_isolation_and_debug_method(self):
        def build_with_method(name, method):
            cache = ImageCache(self.index, 'test.method', method=method)
            target = self.root / name
            try:
                hits = pack(self.source, target, cache, method=method)
            finally:
                cache.close()
            with ZipFile(self.apk, 'w') as archive:
                for icon in target.iterdir():
                    archive.write(icon, PREFIX + icon.name)
            verify(self.apk, self.source)
            cache.publish(self.apk, self.root / 'temp_method.json')
            return hits

        self.assertEqual(build_with_method('m4_first', 4), 0)
        self.assertEqual(build_with_method('m4_second', 4), 2)
        self.assertEqual(build_with_method('m6_miss', 6), 0)

    def test_resolve_webp_method_and_env_signing(self):
        import os
        from unittest import mock
        import common
        with mock.patch.object(common, 'sdk_tools', return_value=(None, Path('/sdk/bt'), None)):
            import importlib
            import build
            importlib.reload(build)

        with mock.patch.dict(os.environ, {}, clear=False):
            os.environ.pop('TOAST_WEBP_METHOD', None)
            self.assertEqual(build._resolve_webp_method(True), 6)
            self.assertEqual(build._resolve_webp_method(False), 4)
        with mock.patch.dict(os.environ, {'TOAST_WEBP_METHOD': '4'}):
            self.assertEqual(build._resolve_webp_method(True), 4)
        for bad in ('9', '-1', 'abc'):
            with mock.patch.dict(os.environ, {'TOAST_WEBP_METHOD': bad}):
                with self.assertRaises(ValueError):
                    build._resolve_webp_method(True)

        ks = self.root / 'demo.p12'
        ks.write_bytes(b'fake-p12')
        pf = self.root / 'demo.pass'
        pf.write_text('secret-from-file\n', encoding='utf-8')
        work = self.root / 'sign_work'
        work.mkdir()
        prod = mock.Mock(prefix='toast-demo', package='com.alice.toast.demo')
        calls = []

        def fake_run(*args, **kwargs):
            calls.append((args, kwargs))

        with mock.patch.object(build, 'BT', Path('/sdk/bt')), \
                mock.patch.object(build, 'run', side_effect=fake_run), \
                mock.patch.object(build.subprocess, 'run', side_effect=AssertionError('must not invoke security')):
            with mock.patch.dict(os.environ, {
                'TOAST_SIGN_KEYSTORE': str(ks),
                'TOAST_SIGN_PASS_FILE': str(pf),
                'TOAST_SIGN_PASSWORD': '',
            }):
                build.sign(prod, work, release=True)
            self.assertEqual(calls[0][0][1], 'sign')
            self.assertIn(ks, calls[0][0])
            self.assertIn('toast-demo-release', calls[0][0])
            self.assertEqual(calls[0][1]['input'], b'secret-from-file\n')

            calls.clear()
            with mock.patch.dict(os.environ, {
                'TOAST_SIGN_KEYSTORE': str(ks),
                'TOAST_SIGN_PASS_FILE': '',
                'TOAST_SIGN_PASSWORD': 'secret-from-env',
            }):
                build.sign(prod, work, release=True)
            self.assertEqual(calls[0][0][1], 'sign')
            self.assertIn(ks, calls[0][0])
            self.assertEqual(calls[0][1]['input'], b'secret-from-env\n')
