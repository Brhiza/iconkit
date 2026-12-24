import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'framework'))
import tusi_cli


class TusiCliTest(unittest.TestCase):
    def _make_repo(self):
        td = tempfile.TemporaryDirectory()
        self.addCleanup(td.cleanup)
        root = Path(td.name)
        (root / 'assets').mkdir()
        (root / 'design/evidence').mkdir(parents=True)
        (root / 'assets/catalog.tsv').write_text(
            'icon00000001\t旧应用\t工具\tcom.old.app\t\n', encoding='utf-8'
        )
        (root / 'assets/aliases.tsv').write_text('', encoding='utf-8')
        (root / 'assets/search-aliases.tsv').write_text('', encoding='utf-8')
        (root / 'assets/no-launcher.tsv').write_text('', encoding='utf-8')
        (root / 'assets/appfilter.xml').write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '  <item component="ComponentInfo{com.old.app/com.old.app.Main}" drawable="icon00000001" />\n'
            '</resources>\n',
            encoding='utf-8',
        )
        return root

    def test_adapt_id_validation_and_updates(self):
        root = self._make_repo()
        with self.assertRaises(SystemExit):
            tusi_cli.main(['adapt', '--root', str(root), 'check-id', 'toast_mail_bad123'])
        with self.assertRaises(SystemExit):
            tusi_cli.main(['adapt', '--root', str(root), 'check-id', 'icon00000001'])
        tusi_cli.main(['adapt', '--root', str(root), 'check-id', 'app_demo_reader'])
        tusi_cli.main([
            'adapt', '--root', str(root), 'add',
            '--id', 'app_demo_reader', '--name', '示例阅读', '--category', '阅读',
            '--pkg', 'com.demo.reader', '--activity', 'com.demo.reader.Main',
            '--evidence', '单元测试依据',
        ])
        cat = (root / 'assets/catalog.tsv').read_text(encoding='utf-8')
        self.assertIn('app_demo_reader\t示例阅读\t阅读\tcom.demo.reader\t', cat)
        af = ET.parse(root / 'assets/appfilter.xml').getroot()
        items = {n.get('component'): n.get('drawable') for n in af if n.tag == 'item'}
        self.assertEqual(items['ComponentInfo{com.demo.reader/com.demo.reader.Main}'], 'app_demo_reader')
        ev = (root / 'design/evidence/components-feedback.tsv').read_text(encoding='utf-8')
        self.assertIn('app_demo_reader\tcom.demo.reader\tcom.demo.reader.Main\t单元测试依据', ev)

        tusi_cli.main([
            'adapt', '--root', str(root), 'reuse',
            '--id', 'app_demo_reader', '--pkg', 'com.demo.reader.pro',
            '--activity', 'com.demo.reader.ProMain', '--evidence', '复用测试',
        ])
        tusi_cli.main([
            'adapt', '--root', str(root), 'series',
            '--id', 'app_demo_reader', '--series', 'reader', '--series-name', '阅读漫画',
        ])
        ser = (root / 'assets/series-icons.tsv').read_text(encoding='utf-8')
        self.assertIn('app_demo_reader\treader\t阅读漫画\tseries_app_demo_reader', ser)
        tusi_cli.main(['adapt', '--root', str(root), 'rename', '--id', 'app_demo_reader', '--name', '新阅读'])
        self.assertIn('\t新阅读\t', (root / 'assets/catalog.tsv').read_text(encoding='utf-8'))
        tusi_cli.main(['adapt', '--root', str(root), 'alias', '--id', 'app_demo_reader', '--terms', '电子书 阅读器'])
        self.assertIn('app_demo_reader\t电子书 阅读器', (root / 'assets/search-aliases.tsv').read_text(encoding='utf-8'))
        tusi_cli.main([
            'adapt', '--root', str(root), 'region-series',
            '--pkg', 'com.demo.reader.bj', '--base-id', 'app_demo_reader',
            '--badge', '京', '--label', '北京阅读',
        ])
        self.assertIn(
            'com.demo.reader.bj\tapp_demo_reader\t京\t北京阅读',
            (root / 'assets/region-series.tsv').read_text(encoding='utf-8'),
        )

    def test_adapt_rejects_bad_chars_and_rolls_back(self):
        root = self._make_repo()
        with self.assertRaises(SystemExit):
            tusi_cli.main([
                'adapt', '--root', str(root), 'add',
                '--id', 'app_bad_tab', '--name', '含\t制表符', '--category', '工具',
            ])
        with self.assertRaises(SystemExit):
            tusi_cli.main(['adapt', '--root', str(root), 'rename', '--id', 'icon00000001', '--name', '   '])
        with self.assertRaises(SystemExit):
            tusi_cli.main(['adapt', '--root', str(root), 'alias', '--id', 'missing_id', '--terms', '词'])
        with self.assertRaises(SystemExit):
            tusi_cli.main(['adapt', '--root', str(root), 'add', '--id', 'app_bad_pkg', '--name', '坏包', '--category', '工具', '--pkg', 'badpkg'])

        af_before = (root / 'assets/appfilter.xml').read_bytes()
        cat_before = (root / 'assets/catalog.tsv').read_bytes()
        orig_write = tusi_cli._atomic_write
        calls = {'n': 0}

        def fail_second(path, data):
            calls['n'] += 1
            if calls['n'] == 2:
                raise OSError('disk full simulated')
            orig_write(path, data)

        with patch.object(tusi_cli, '_atomic_write', side_effect=fail_second):
            with self.assertRaises(OSError):
                tusi_cli.main([
                    'adapt', '--root', str(root), 'add',
                    '--id', 'app_rollback_ok', '--name', '回滚测试', '--category', '工具',
                    '--pkg', 'com.demo.rb', '--activity', 'com.demo.rb.Main',
                ])
        self.assertEqual((root / 'assets/appfilter.xml').read_bytes(), af_before)
        self.assertEqual((root / 'assets/catalog.tsv').read_bytes(), cat_before)

    def test_bump_manifest(self):
        with tempfile.TemporaryDirectory() as td:
            mf = Path(td) / 'AndroidManifest.xml'
            mf.write_text('<manifest android:versionCode="5" android:versionName="1.2.3"/>\n', encoding='utf-8')
            new_code = tusi_cli.bump_manifest(mf, '1.3.0')
            self.assertEqual(new_code, 6)
            txt = mf.read_text(encoding='utf-8')
            self.assertIn('android:versionName="1.3.0"', txt)
            self.assertIn('android:versionCode="6"', txt)
            with self.assertRaises(SystemExit):
                tusi_cli.bump_manifest(mf, 'not_a_ver')


if __name__ == '__main__':
    unittest.main()
