import tempfile
import unittest
from pathlib import Path

import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from framework.official import library


class ManualVariantTest(unittest.TestCase):
    def test_shared_package_keeps_search_label_only(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            assets, design = root/'assets', root/'design'
            assets.mkdir()
            design.mkdir()
            (assets/'appfilter.xml').write_text('<resources/>')
            for name in ('aliases.tsv', 'catalog.tsv'):
                (assets/name).touch()
            for name in ('roles', 'components'):
                (design/f'smartisan-{name}.tsv').touch()
            (design/'smartisan-labels.tsv').write_text('demo.app\trecord\tAlias\tstore\n')
            (design/'smartisan-library.tsv').write_text('\t'.join([
                'demo.app', 's_'+'0'*32, 'Original', 'Archive', '-', 'test.apk', 'apk',
                'test', '0'*64]))
            variants, mapping, _ = library(root)
            self.assertEqual(variants[0][-2:], ('Alias', 'record'))
            self.assertEqual(mapping, {})
            (design/'smartisan-components.tsv').write_text('demo.app\tdemo.app.Open\tarc\n')
            with self.assertRaises(ValueError):
                library(root)
