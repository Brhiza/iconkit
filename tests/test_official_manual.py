from io import BytesIO
import tempfile
import unittest
from pathlib import Path

from PIL import Image

import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from framework.official import library
from tools.catalog import check_smartisan_opacity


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


class SmartisanOpacityTest(unittest.TestCase):
    @staticmethod
    def _png_with_alpha(alpha: int) -> bytes:
        buf = BytesIO()
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        im.putpixel((8, 8), (120, 200, 80, alpha))
        im.save(buf, format='PNG')
        return buf.getvalue()

    def test_accepts_opaque_and_1lsb_rounding(self):
        check_smartisan_opacity(self._png_with_alpha(255), 's_opaque')
        check_smartisan_opacity(self._png_with_alpha(254), 's_rounding')

    def test_rejects_translucent_icons(self):
        for alpha in (173, 153):
            with self.assertRaisesRegex(ValueError, '半透明'):
                check_smartisan_opacity(self._png_with_alpha(alpha), f's_alpha_{alpha}')
