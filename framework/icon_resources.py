"""Lossless Android drawable packaging. Source images stay outside the APK staging folder."""
import argparse
import hashlib
import os
import threading
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from shutil import copyfile
from zipfile import ZipFile

from PIL import Image, features

try:
    from cache import PNG_SKIP
except ImportError:
    PNG_SKIP = object()

PREFIX = 'res/drawable-nodpi-v4/'


def pixels(image):
    rgba = image if image.mode == 'RGBA' else image.convert('RGBA')
    return rgba.size, rgba.tobytes()


def pack(source, output, cache=None, apk_prefix=PREFIX):
    if not features.check('webp'):
        raise RuntimeError('请安装支持 WebP 的 Pillow')
    output.mkdir()

    def encode(path):
        if path.name != 'toast_self.png':
            raw = path.read_bytes()
            fingerprint = hashlib.sha256(raw).hexdigest()
            name = path.stem + '.webp'
            cached = cache.lookup(fingerprint, apk_prefix) if cache else None
            if cached is PNG_SKIP:
                copyfile(path, output / path.name)
                if cache:
                    cache.remember_png(fingerprint)
                return 0
            hit = cached is not None
            data = cached
            if not hit:
                with Image.open(BytesIO(raw)) as im:
                    rgba = im.convert('RGBA')
                    encoded = BytesIO()
                    rgba.save(encoded, 'WEBP', lossless=True, exact=True, method=4)
                    if encoded.tell() < len(raw):
                        with Image.open(encoded) as result:
                            if pixels(rgba) == pixels(result):
                                data = encoded.getvalue()
            if data is not None:
                (output / name).write_bytes(data)
                if cache:
                    cache.remember(fingerprint, name, data, apk_prefix)
                return 2 if hit else 1
            if cache:
                cache.remember_png(fingerprint)
        copyfile(path, output / path.name)
        return 0

    images = sorted(source.glob('*.png'))
    workers = min(os.cpu_count() or 4, 12)
    with ThreadPoolExecutor(workers) as pool:
        stats = list(pool.map(encode, images))
    count = len(stats) - stats.count(0)
    print(f'无损 WebP {count} 枚，保留 PNG {len(images) - count} 枚，复用 {stats.count(2)} 枚', flush=True)
    return stats.count(2)


def verify(apk, source):
    with ZipFile(apk) as archive:
        paths = [n for n in archive.namelist() if n.startswith(PREFIX) and n.endswith(('.png', '.webp'))]
    expected = {p.stem for p in source.glob('*.png')}
    if not expected or len(paths) != len(expected) or {Path(n).stem for n in paths} != expected:
        raise ValueError('APK 图标目录与源图不符')

    local = threading.local()
    lock = threading.Lock()
    opened = []

    def thread_zip():
        z = getattr(local, 'archive', None)
        if z is None:
            z = ZipFile(apk)
            local.archive = z
            with lock:
                opened.append(z)
        return z

    def check(name):
        path = source / (Path(name).stem + '.png')
        data = thread_zip().read(name)
        with Image.open(path) as original, Image.open(BytesIO(data)) as result:
            if result.format != Path(name).suffix[1:].upper() or pixels(original) != pixels(result):
                raise ValueError(f'尺寸、格式或 RGBA 像素不一致 {name}')

    workers = min(os.cpu_count() or 4, 12)
    try:
        with ThreadPoolExecutor(workers) as pool:
            list(pool.map(check, paths))
    finally:
        for z in opened:
            z.close()
    print(f'APK 逐像素验证通过 {len(paths)} 枚')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation', choices=['pack', 'verify'])
    parser.add_argument('source', type=Path)
    parser.add_argument('target', type=Path)
    args = parser.parse_args()
    (pack if args.operation == 'pack' else verify)(args.source, args.target)
