"""Unit tests for framework/originals_scale.py."""
from io import BytesIO
from pathlib import Path
import sys
import unittest

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
import originals_scale


def _make_png(canvas_w, canvas_h, box_w, box_h):
    im = Image.new('RGBA', (canvas_w, canvas_h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    x0 = (canvas_w - box_w) // 2
    y0 = (canvas_h - box_h) // 2
    d.rectangle((x0, y0, x0 + box_w - 1, y0 + box_h - 1), fill=(220, 80, 50, 255))
    buf = BytesIO()
    im.save(buf, format='PNG')
    return buf.getvalue()


def _bbox_size(png_bytes):
    with Image.open(BytesIO(png_bytes)) as im:
        self_size = im.size
        a = im.convert('RGBA').getchannel('A').point(lambda v: 0 if v <= 12 else v)
        b = a.getbbox()
        return self_size, (b[2] - b[0], b[3] - b[1])


class OriginalsScaleTest(unittest.TestCase):
    def test_light_normalizes_to_236_on_288(self):
        out = originals_scale.normalize_bytes(_make_png(192, 192, 188, 188), 'light')
        size, bbox = _bbox_size(out)
        self.assertEqual(size, (288, 288))
        self.assertEqual(max(bbox), 236)

    def test_toast_normalizes_to_272_on_288(self):
        out = originals_scale.normalize_bytes(_make_png(192, 192, 188, 188), 'toast')
        size, bbox = _bbox_size(out)
        self.assertEqual(size, (288, 288))
        self.assertEqual(max(bbox), 272)

    def test_non_square_aspect_preserved(self):
        out = originals_scale.normalize_bytes(_make_png(144, 144, 61, 109), 'light')
        size, (bw, bh) = _bbox_size(out)
        self.assertEqual(size, (288, 288))
        self.assertEqual(bh, 236)
        self.assertIn(bw, (131, 132, 133))

    def test_tiny_synthetic_passthrough(self):
        raw = _make_png(8, 8, 6, 6)
        self.assertEqual(originals_scale.normalize_bytes(raw, 'light'), raw)


if __name__ == '__main__':
    unittest.main()
