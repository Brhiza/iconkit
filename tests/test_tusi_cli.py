import sys
import tempfile
import unittest
from pathlib import Path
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


if __name__ == '__main__':
    unittest.main()
