"""Release-time canvas fill-ratio & series parity guard for IconKit packs."""
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import statistics
import sys

from PIL import Image

STYLE_BOUNDS = {
    'toast': {'item': (0.88, 0.965), 'median': (0.92, 0.96)},
}
DEFAULT_BOUNDS = {'item': (0.78, 0.85), 'median': (0.80, 0.835)}
MAX_SERIES_DELTA = 0.03
SMARTISAN_WARN_DELTA = 0.08
SKIP_NAMES = frozenset({'toast_self.png'})
MIN_CHECK_CANVAS = 128


def bounds_for(style):
    return STYLE_BOUNDS.get(style, DEFAULT_BOUNDS)


def _measure_png(path):
    with Image.open(path) as im:
        cw, ch = im.size
        if max(cw, ch) < MIN_CHECK_CANVAS:
            return None
        rgba = im.convert('RGBA')
        alpha = rgba.getchannel('A').point(lambda v: 0 if v <= 12 else v)
        bbox = alpha.getbbox()
        if not bbox:
            return (path.name, 0.0)
        bw = bbox[2] - bbox[0]
        bh = bbox[3] - bbox[1]
        return (path.name, max(bw, bh) / max(cw, ch))


def _scan_dir(folder, *, skip_names=()):
    if not folder.is_dir():
        return []
    skip = set(skip_names)
    paths = [p for p in sorted(folder.glob('*.png')) if p.name not in skip]
    if not paths:
        return []
    workers = min(os.cpu_count() or 4, 12)
    if len(paths) < 32:
        raw = [_measure_png(p) for p in paths]
    else:
        with ThreadPoolExecutor(workers) as pool:
            raw = list(pool.map(_measure_png, paths))
    return [r for r in raw if r is not None]


def verify_pack(root, product=None):
    """Validate drawable/series occupancy ratios and series-to-drawable parity."""
    root = Path(root)
    if product is None:
        from product import Product
        product = Product(root)
    style = product.style
    spec = bounds_for(style)
    lo, hi = spec['item']
    med_lo, med_hi = spec['median']

    stats = {}
    errors = []

    for label, folder, skip_self in (
        ('drawables', root / 'res/drawable-nodpi', True),
        ('series', root / 'assets/series', False),
    ):
        skip_names = set()
        if skip_self:
            skip_names.update(SKIP_NAMES)
            self_png = 'app_toast_skeuomorphic.png' if style == 'toast' else f'app_toast_{style}.png'
            toast_self_path = folder / 'toast_self.png'
            if not toast_self_path.is_file():
                toast_self_path = root / 'res/mipmap-xxhdpi/ic_launcher.png'
            self_path = folder / self_png
            if (toast_self_path.is_file() and self_path.is_file()
                    and toast_self_path.read_bytes() == self_path.read_bytes()):
                skip_names.add(self_png)
        measured = _scan_dir(folder, skip_names=skip_names)
        if not measured:
            continue
        ratios = [r for _, r in measured]
        med = statistics.median(ratios)
        stats[label] = (len(measured), med)
        bad = [(name, round(r, 3)) for name, r in measured if r < lo or r > hi]
        if bad:
            sample = ', '.join(f'{n}={r}' for n, r in bad[:10])
            errors.append(
                f'[{style}] {label} 存在 {len(bad)} 枚图标画布占比越界（标准 {lo:.2f}–{hi:.2f}）：{sample}'
            )
        if med < med_lo or med > med_hi:
            errors.append(
                f'[{style}] {label} 画布占比中位数漂移：{med:.3f}（标准 {med_lo:.3f}–{med_hi:.3f}）'
            )

    if 'drawables' in stats and 'series' in stats:
        d_med = stats['drawables'][1]
        s_med = stats['series'][1]
        delta = abs(s_med - d_med)
        if delta > MAX_SERIES_DELTA:
            errors.append(
                f'[{style}] 系列图与主图画布占比中位数差值过大：series={s_med:.3f} vs drawables={d_med:.3f}（差 {delta:.3f} > {MAX_SERIES_DELTA:.2f}）'
            )

    if errors:
        raise ValueError('\n'.join(errors))

    warnings = []
    if getattr(product, 'has_custom_originals', lambda: False)():
        sm_measured = _scan_dir(root / 'assets/smartisan')
        if sm_measured:
            sm_ratios = [r for _, r in sm_measured]
            sm_med = statistics.median(sm_ratios)
            stats['originals'] = (len(sm_measured), sm_med)
            sm_bad = [(name, round(r, 3)) for name, r in sm_measured if r < lo or r > hi]
            if sm_bad:
                sample = ', '.join(f'{n}={r}' for n, r in sm_bad[:10])
                errors.append(
                    f'[{style}] originals 存在 {len(sm_bad)} 枚原版图标画布占比越界（标准 {lo:.2f}–{hi:.2f}）：{sample}'
                )
            if sm_med < med_lo or sm_med > med_hi:
                errors.append(
                    f'[{style}] originals 画布占比中位数漂移：{sm_med:.3f}（标准 {med_lo:.3f}–{med_hi:.3f}）'
                )
            if errors:
                raise ValueError('\n'.join(errors))
    elif getattr(product, 'smartisan', False) and 'drawables' in stats:
        sm = _scan_dir(root / 'assets/smartisan')
        if sm:
            sm_med = statistics.median([r for _, r in sm])
            d_med = stats['drawables'][1]
            if abs(sm_med - d_med) > SMARTISAN_WARN_DELTA:
                warnings.append(
                    f'ℹ️  [{style}] 提示：源锤子原版中位占比 {sm_med:.3f} 与主图 {d_med:.3f} 差距 {abs(sm_med - d_med):.3f} > {SMARTISAN_WARN_DELTA:.2f}（构建时已自动归一化至目标尺寸）'
                )
                for w in warnings:
                    print(w, file=sys.stderr)

    return {'style': style, 'stats': stats, 'warnings': warnings}
