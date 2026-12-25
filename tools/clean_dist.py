"""清理 dist/ 下的旧版 APK、临时实验目录与日志。默认仅预览，加 --apply 实际删除。"""
import argparse
import json
from pathlib import Path
import re
import shutil
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
from product import Product


def entry_size(path: Path) -> int:
    if path.is_symlink() or path.is_file():
        return path.lstat().st_size
    total = 0
    for child in path.rglob('*'):
        if child.is_symlink() or child.is_file():
            total += child.lstat().st_size
    return total


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true', help='实际删除待清理项')
    args = parser.parse_args()

    dist = ROOT / 'dist'
    if not dist.is_dir():
        print('dist/ 不存在，无需清理')
        return
    product = Product(ROOT)
    release_apk = product.filename('release')
    debug_apk = product.filename('debug')
    keep = {
        release_apk,
        release_apk + '.sha256',
        debug_apk,
        'graded',
        'toast-gallery.html',
        'toast-color.png',
        '.images-cache.json',
        '.images-cache-debug.json',
        '.grade-cache.json',
        'series-graded',
        '.series-grade-cache.json',
        'smartisan-norm',
        '.smartisan-norm-cache.json',
    }
    images_cache = dist / '.images-cache.json'
    for cache_name in ('.images-cache.json', '.images-cache-debug.json'):
        cache_path = dist / cache_name
        if cache_path.is_file() and not cache_path.is_symlink():
            try:
                cached_apk = json.loads(cache_path.read_text(encoding='utf-8')).get('apk', '')
                if isinstance(cached_apk, str) and re.fullmatch(r'[\w.-]+\.apk', cached_apk):
                    keep.add(cached_apk)
            except (OSError, ValueError, TypeError):
                pass
    if not images_cache.exists():
        legacy_caches = sorted(dist.glob('.images-*.json'), key=lambda p: p.stat().st_mtime, reverse=True)
        if legacy_caches:
            keep.add(legacy_caches[0].name)

    remove = []
    for item in sorted(dist.iterdir()):
        if item.name in keep:
            continue
        remove.append((item, entry_size(item)))

    if not remove:
        print(f'{product.name} dist/ 已整洁，无待清理项')
        return

    total_bytes = sum(sz for _, sz in remove)
    action = '正在删除' if args.apply else '待删除（预览）'
    print(f'{product.name} {action} {len(remove)} 项，合计 {total_bytes / (1024**3):.2f} GiB：')
    for item, sz in sorted(remove, key=lambda x: -x[1])[:25]:
        print(f'  {sz / (1024**2):8.1f} MiB  {item.name}{"/" if item.is_dir() else ""}')
    if len(remove) > 25:
        print(f'  ... 其余 {len(remove) - 25} 项省略')
    print('保留项：', ', '.join(sorted(k for k in keep if (dist / k).exists())))

    if args.apply:
        for item, _ in remove:
            if item.is_dir() and not item.is_symlink():
                shutil.rmtree(item)
            else:
                item.unlink()
        print(f'已清理 {len(remove)} 项，释放约 {total_bytes / (1024**3):.2f} GiB')


if __name__ == '__main__':
    main()
