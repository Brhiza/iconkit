"""Unit tests for framework/canvas_check.py."""
import json
from pathlib import Path
import sys
import tempfile
import unittest

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
import canvas_check
from product import Product


def _write_icon(path, box_side, canvas_side=288):
    path.parent.mkdir(parents=True, exist_ok=True)
    im = Image.new('RGBA', (canvas_side, canvas_side), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    m = (canvas_side - box_side) // 2
    d.rectangle((m, m, m + box_side - 1, m + box_side - 1), fill=(40, 120, 220, 255))
    im.save(path, format='PNG')


def _make_pack(root, style='toast'):
    pkg = 'com.alice.toast' if style == 'toast' else f'com.alice.toast.{style}'
    name = '吐司拟物' if style == 'toast' else f'吐司{style.capitalize()}'
    (root / 'pack.json').write_text(
        json.dumps({'style': style, 'updates': f'toast-{style}', 'grade': False, 'smartisan': False}),
        encoding='utf-8',
    )
    (root / 'AndroidManifest.xml').write_text(
        f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" android:versionCode="1" android:versionName="1.0.0">'
        f'<application android:label="{name}图标包">'
        f'<provider android:authorities="{pkg}.updates"/>'
        f'<provider android:authorities="{pkg}.feedback"/>'
        f'<provider android:authorities="{pkg}.icons"/>'
        f'</application></manifest>',
        encoding='utf-8',
    )
    return Product(root)


class CanvasCheckTest(unittest.TestCase):
    def test_valid_toast_passes(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prod = _make_pack(root, 'toast')
            _write_icon(root / 'res/drawable-nodpi/icon_a.png', 272)
            _write_icon(root / 'assets/series/series_icon_a.png', 272)
            res = canvas_check.verify_pack(root, prod)
            self.assertEqual(res['stats']['drawables'][0], 1)
            self.assertEqual(res['stats']['series'][0], 1)

    def test_undersized_series_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prod = _make_pack(root, 'toast')
            _write_icon(root / 'res/drawable-nodpi/icon_a.png', 272)
            _write_icon(root / 'assets/series/series_icon_a.png', 230)
            with self.assertRaisesRegex(ValueError, 'series'):
                canvas_check.verify_pack(root, prod)

    def test_undersized_drawable_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prod = _make_pack(root, 'sugar')
            _write_icon(root / 'res/drawable-nodpi/icon_a.png', 236)
            _write_icon(root / 'res/drawable-nodpi/icon_b.png', 190)
            with self.assertRaisesRegex(ValueError, 'icon_b.png'):
                canvas_check.verify_pack(root, prod)

    def test_small_synthetic_canvas_skipped(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prod = _make_pack(root, 'sugar')
            _write_icon(root / 'res/drawable-nodpi/icon_a.png', 236)
            _write_icon(root / 'res/drawable-nodpi/tiny.png', 10, canvas_side=64)
            res = canvas_check.verify_pack(root, prod)
            self.assertEqual(res['stats']['drawables'][0], 1)

    def test_undersized_custom_original_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pkg = 'com.alice.toast.ios6'
            (root / 'pack.json').write_text(
                json.dumps({'style': 'ios6', 'updates': 'toast-ios6', 'grade': False, 'smartisan': True}),
                encoding='utf-8',
            )
            (root / 'AndroidManifest.xml').write_text(
                f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" android:versionCode="1" android:versionName="1.0.0">'
                f'<application android:label="吐司水晶图标包">'
                f'<provider android:authorities="{pkg}.updates"/>'
                f'<provider android:authorities="{pkg}.feedback"/>'
                f'<provider android:authorities="{pkg}.icons"/>'
                f'</application></manifest>',
                encoding='utf-8',
            )
            (root / 'design').mkdir(parents=True)
            (root / 'design/originals.tsv').write_text('-\ts_test\tTest\t工具\t-\thttps://example.com/' + 'a'*40 + '/t.png\t' + '0'*64 + '\n', encoding='utf-8')
            _write_icon(root / 'res/drawable-nodpi/icon_a.png', 236)
            _write_icon(root / 'assets/smartisan/s_test.png', 114)
            prod = Product(root)
            with self.assertRaisesRegex(ValueError, 'originals'):
                canvas_check.verify_pack(root, prod)


if __name__ == '__main__':
    unittest.main()
