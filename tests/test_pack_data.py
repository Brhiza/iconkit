import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'framework'))
from pack_data import materialize, write_staged_assets
from product import Product


def _write_png(path):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\nfake')


class PackDataTest(unittest.TestCase):
    def _setup_repo(self, smartisan=False):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name)
        assets = root / 'assets'
        design = root / 'design'
        assets.mkdir()
        design.mkdir()
        pkg = 'com.alice.toast.demo'
        provs = ''.join(f'<provider android:authorities="{pkg}.{s}"/>' for s in ('updates', 'feedback', 'icons'))
        (root / 'AndroidManifest.xml').write_text(
            f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" '
            f'android:versionCode="1" android:versionName="0.1.0-dev">'
            f'<application android:label="吐司演示图标包">{provs}</application></manifest>',
            encoding='utf-8',
        )
        (root / 'pack.json').write_text(
            f'{{"style":"demo","updates":"toast-demo","grade":false,"smartisan":{str(smartisan).lower()}}}',
            encoding='utf-8',
        )
        (assets / 'catalog.tsv').write_text(
            'toast_self\t吐司图标包\t个性化\tcom.alice.toast\t\n'
            'app_a\t应用甲\t工具\tcom.example.a\ts_a\n'
            'app_b\t应用乙\t工具\tcom.example.b\ts_b\n',
            encoding='utf-8',
        )
        (assets / 'aliases.tsv').write_text(
            'app_a_alt\tapp_a\ts_a\n'
            'app_b_alt\tapp_b\ts_b\n',
            encoding='utf-8',
        )
        (assets / 'appfilter.xml').write_text(
            '<resources>\n'
            '  <item component="ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}" drawable="toast_self"/>\n'
            '  <item component="ComponentInfo{com.example.a/com.example.a.Main}" drawable="app_a"/>\n'
            '  <package name="com.example.b" drawable="app_b"/>\n'
            '  <calendar component="ComponentInfo{com.example.cal/com.example.cal.Main}" prefix="calendar_d"/>\n'
            '</resources>\n',
            encoding='utf-8',
        )
        (assets / 'no-launcher.tsv').write_text('com.example.b\t应用乙\t1.0\t服务\n', encoding='utf-8')
        (assets / 'launcher-labels.tsv').write_text('app_a\t甲\napp_b\t乙\n', encoding='utf-8')
        (assets / 'search-aliases.tsv').write_text('app_a\tAlpha\napp_b\tBeta\n', encoding='utf-8')
        _write_png(root / 'res/drawable-nodpi/toast_self.png')
        _write_png(root / 'res/drawable-nodpi/app_a.png')
        return root

    def test_sparse_non_smartisan_materialization(self):
        root = self._setup_repo(smartisan=False)
        product = Product(root)
        mat = materialize(root, product)
        self.assertTrue(mat.is_sparse)
        self.assertEqual(mat.master_count, 3)
        self.assertEqual(mat.available_ids, frozenset({'toast_self', 'app_a'}))
        self.assertEqual(mat.alias_map, {'app_a_alt': 'app_a'})
        self.assertTrue(all(r[4] == '' for r in mat.catalog_rows))
        self.assertTrue(all(r[2] == '' for r in mat.alias_rows))
        af = ET.fromstring(mat.appfilter_bytes)
        self.assertEqual(list(af.iter('calendar')), [])
        items = {n.get('component'): n.get('drawable') for n in af.iter('item')}
        self.assertEqual(items['ComponentInfo{com.alice.toast.demo/com.alice.toast.MainActivity}'], 'toast_self')
        self.assertIn('ComponentInfo{com.example.a/com.example.a.Main}', items)
        self.assertEqual(list(af.iter('package'))[0].get('name'), 'com.alice.toast.demo')
        self.assertEqual(mat.no_launcher_rows, [])
        self.assertEqual(mat.smartisan_refs, frozenset())
        staged = root / 'staged'
        staged.mkdir()
        write_staged_assets(mat, staged)
        self.assertTrue((staged / 'catalog.tsv').is_file())
        self.assertFalse((staged / 'official-variants.tsv').exists())
        with self.assertRaises(ValueError):
            materialize(root, product, require_complete=True)

    def test_sibling_toast_packs_stay_distinct(self):
        root = self._setup_repo(smartisan=False)
        assets = root / 'assets'
        (root / 'res/drawable-nodpi/app_a.png').unlink()
        (assets / 'catalog.tsv').write_text(
            'toast_self\t吐司图标包\t个性化\t\t\n'
            'app_toast_skeuomorphic\t吐司拟物图标包\t个性化\tcom.alice.toast\t\n'
            'app_toast_demo\t吐司演示图标包\t个性化\tcom.alice.toast.demo\t\n',
            encoding='utf-8',
        )
        (assets / 'appfilter.xml').write_text(
            '<resources>\n'
            '  <item component="ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}" drawable="app_toast_skeuomorphic"/>\n'
            '  <package name="com.alice.toast" drawable="app_toast_skeuomorphic"/>\n'
            '  <item component="ComponentInfo{com.alice.toast.demo/com.alice.toast.MainActivity}" drawable="app_toast_demo"/>\n'
            '  <package name="com.alice.toast.demo" drawable="app_toast_demo"/>\n'
            '</resources>\n',
            encoding='utf-8',
        )
        _write_png(root / 'res/drawable-nodpi/app_toast_skeuomorphic.png')
        _write_png(root / 'res/drawable-nodpi/app_toast_demo.png')
        mat = materialize(root, Product(root))
        af = ET.fromstring(mat.appfilter_bytes)
        items = {n.get('component'): n.get('drawable') for n in af.iter('item')}
        pkgs = {n.get('name'): n.get('drawable') for n in af.iter('package')}
        self.assertEqual(items['ComponentInfo{com.alice.toast.demo/com.alice.toast.MainActivity}'], 'toast_self')
        self.assertEqual(pkgs['com.alice.toast.demo'], 'toast_self')
        self.assertEqual(items['ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}'], 'app_toast_skeuomorphic')
        self.assertEqual(pkgs['com.alice.toast'], 'app_toast_skeuomorphic')
        cat_map = {r[0]: r[3] for r in mat.catalog_rows}
        cat_names = {r[0]: r[1] for r in mat.catalog_rows}
        self.assertEqual(cat_names['toast_self'], '吐司演示')
        self.assertEqual(cat_map['toast_self'], 'com.alice.toast.demo')
        self.assertEqual(cat_map['app_toast_demo'], '')
        self.assertEqual(cat_map['app_toast_skeuomorphic'], 'com.alice.toast')
        no_suffix_root = self._setup_repo(smartisan=False)
        manifest_path = no_suffix_root / 'AndroidManifest.xml'
        manifest_path.write_text(
            manifest_path.read_text(encoding='utf-8').replace('吐司演示图标包', '吐司演示'),
            encoding='utf-8',
        )
        p_no_suffix = Product(no_suffix_root)
        self.assertEqual(p_no_suffix.name, '吐司演示')
        self.assertEqual(p_no_suffix.custom, '演示 · 自选')

    def test_sparse_smartisan_filters_refs(self):
        root = self._setup_repo(smartisan=True)
        design = root / 'design'
        (design / 'smartisan-tables.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-apks.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-labels.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-library.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-components.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-roles.tsv').write_text('', encoding='utf-8')
        (design / 'smartisan-preferences.tsv').write_text('', encoding='utf-8')
        mat = materialize(root, Product(root))
        self.assertEqual(mat.smartisan_refs, frozenset({'s_a'}))

    def test_custom_originals_tsv_isolates_smartisan_refs(self):
        import hashlib
        from custom_originals import load_custom_originals
        root = self._setup_repo(smartisan=True)
        sm_dir = root / 'assets/smartisan'
        sm_dir.mkdir(parents=True)
        raw_a = b'\x89PNG\r\n\x1a\ncustom_orig_a'
        raw_v = b'\x89PNG\r\n\x1a\ncustom_orig_archive'
        ref_a = 's_' + hashlib.md5(raw_a).hexdigest()
        sha_a = hashlib.sha256(raw_a).hexdigest()
        ref_v = 's_' + hashlib.md5(raw_v).hexdigest()
        sha_v = hashlib.sha256(raw_v).hexdigest()
        (sm_dir / f'{ref_a}.png').write_bytes(raw_a)
        (sm_dir / f'{ref_v}.png').write_bytes(raw_v)
        commit = 'a' * 40
        (root / 'design/originals.tsv').write_text(
            f'app_a\t{ref_a}\t应用甲原版\t工具\tcom.example.a\thttps://github.com/org/repo/blob/{commit}/a.png\t{sha_a}\n'
            f'-\t{ref_v}\t典藏原版\t工具\t-\thttps://github.com/org/repo/blob/{commit}/v.png\t{sha_v}\n',
            encoding='utf-8',
        )
        # Validate strict digest checks
        c_refs, c_vars, c_pref, all_refs = load_custom_originals(root, verify=True)
        self.assertEqual(c_refs, {'app_a': ref_a})
        self.assertEqual(len(c_vars), 1)
        self.assertEqual(all_refs, {ref_a, ref_v})

        product = Product(root)
        self.assertTrue(product.has_custom_originals())
        self.assertTrue(product.has_originals_data())
        mat = materialize(root, product)
        cat_refs = {r[0]: r[4] for r in mat.catalog_rows}
        # Must NOT leak master catalog's Smartisan s_a / s_b refs!
        self.assertEqual(cat_refs['app_a'], ref_a)
        self.assertEqual(cat_refs['toast_self'], '')
        self.assertEqual(mat.alias_rows[0][2], ref_a)
        self.assertEqual(mat.smartisan_refs, frozenset({ref_a, ref_v}))
        self.assertEqual(len(mat.official_variants), 1)
        self.assertEqual(mat.official_preferred, {'app_a': ref_a})

    def test_region_series_materialization_and_validation(self):
        root = self._setup_repo(smartisan=False)
        assets = root / 'assets'
        (assets / 'region-series.tsv').write_text(
            '# 注释行\n'
            'com.example.a\tapp_a\t京\t北京甲\n'
            'com.example.b\tapp_b\t沪\t上海乙\n',
            encoding='utf-8',
        )
        mat = materialize(root, Product(root))
        self.assertEqual(mat.region_series_rows, [['com.example.a', 'app_a', '京', '北京甲']])
        staged = root / 'staged_reg'
        staged.mkdir()
        write_staged_assets(mat, staged)
        self.assertEqual(
            (staged / 'region-series.tsv').read_text(encoding='utf-8'),
            'com.example.a\tapp_a\t京\t北京甲\n',
        )
        # Missing base_icon_id must fail loudly
        (assets / 'region-series.tsv').write_text('com.example.x\tmissing_id\t粤\t未知\n', encoding='utf-8')
        with self.assertRaises(ValueError):
            materialize(root, Product(root))
        # Duplicate package must fail loudly
        (assets / 'region-series.tsv').write_text(
            'com.example.a\tapp_a\t京\t甲\n'
            'com.example.a\tapp_a\t沪\t乙\n',
            encoding='utf-8',
        )
        with self.assertRaises(ValueError):
            materialize(root, Product(root))
