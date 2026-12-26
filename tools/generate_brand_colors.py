#!/usr/bin/env python3
"""Generate shared assets/brand-colors.tsv from glass (fallback: toast) icon PNGs."""

import colorsys
from pathlib import Path
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
WORKTREES = REPO_ROOT.parent / 'toast-worktrees'
GLASS_DIR = WORKTREES / 'glass' / 'res' / 'drawable-nodpi'
TOAST_DIR = WORKTREES / 'toast' / 'res' / 'drawable-nodpi'
LINE_DIR = WORKTREES / 'line' / 'res' / 'drawable-nodpi'
OUT_PATH = REPO_ROOT / 'assets' / 'brand-colors.tsv'

CANONICAL_IDS = (
    'iconbe3df197',  # WeChat green
    'icon9b94ba82',  # Alipay blue
    'icon2613de68',  # Bilibili pink
    'cn_meituan',    # Meituan yellow
    'cn_red',        # Xiaohongshu red
)


def is_excluded(stem: str) -> bool:
    return stem.startswith('calendar_') or stem.startswith('series_')


def extract_brand_color(png_path: Path):
    """Match IconForegroundPipeline.analyzePixels() 12-bin hue histogram on a dense grid."""
    with Image.open(png_path) as im:
        rgba = im.convert('RGBA')
        w, h = rgba.size
        if w <= 0 or h <= 0:
            return None
        # Dense 48x48 sampling avoids missing thin glass strokes while matching 12-bin dominance.
        grid = 48
        pixels = rgba.load()
        bin_weight = [0] * 12
        bin_r = [0] * 12
        bin_g = [0] * 12
        bin_b = [0] * 12

        for row in range(grid):
            y = min(h - 1, int((row + 0.5) * h / grid))
            for col in range(grid):
                x = min(w - 1, int((col + 0.5) * w / grid))
                r, g, b, a = pixels[x, y]
                if a < 96:
                    continue
                lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                mx = max(r, g, b)
                mn = min(r, g, b)
                ch = mx - mn
                if (lum > 220.0 and ch < 45) or (lum < 32.0 and ch < 30) or ch < 28:
                    continue
                hue, _sat, _val = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
                idx = int((hue * 360.0) / 30.0) % 12
                wt = (ch * ch) // 64 + ch
                bin_weight[idx] += wt
                bin_r[idx] += r * wt
                bin_g[idx] += g * wt
                bin_b[idx] += b * wt

    best = -1
    peak = 0
    for i in range(12):
        if bin_weight[i] > peak:
            peak = bin_weight[i]
            best = i
    if best < 0 or peak <= 0:
        return None

    sum_r = bin_r[best]
    sum_g = bin_g[best]
    sum_b = bin_b[best]
    total_w = peak
    floor = peak * 0.35
    for nb in ((best + 11) % 12, (best + 1) % 12):
        if bin_weight[nb] >= floor:
            sum_r += bin_r[nb]
            sum_g += bin_g[nb]
            sum_b += bin_b[nb]
            total_w += bin_weight[nb]

    avg_r = int(sum_r // total_w)
    avg_g = int(sum_g // total_w)
    avg_b = int(sum_b // total_w)
    if max(avg_r, avg_g, avg_b) - min(avg_r, avg_g, avg_b) < 18:
        return None

    # Gently lift very dark/muted hues so neon tubes stay legible against dark plates.
    hue, sat, val = colorsys.rgb_to_hsv(avg_r / 255.0, avg_g / 255.0, avg_b / 255.0)
    if val < 0.62:
        val = max(val, 0.72)
        sat = min(1.0, sat * 1.12)
    elif sat < 0.45:
        sat = min(1.0, sat * 1.15)
    rr, gg, bb = colorsys.hsv_to_rgb(hue, sat, val)
    return f'#{int(round(rr * 255)):02X}{int(round(gg * 255)):02X}{int(round(bb * 255)):02X}'


def main() -> int:
    if not GLASS_DIR.is_dir():
        raise SystemExit(f'Missing glass icons dir: {GLASS_DIR}')

    colors = {}
    glass_files = {p.stem: p for p in sorted(GLASS_DIR.glob('*.png')) if not is_excluded(p.stem)}
    line_ids = {p.stem for p in LINE_DIR.glob('*.png') if not is_excluded(p.stem)} if LINE_DIR.is_dir() else set()
    toast_files = {p.stem: p for p in sorted(TOAST_DIR.glob('*.png')) if not is_excluded(p.stem)} if TOAST_DIR.is_dir() else {}

    # Primary source: glass icons (clean foreground logos without opaque background plates).
    for icon_id, path in sorted(glass_files.items()):
        c = extract_brand_color(path)
        if c:
            colors[icon_id] = c

    # Fallback: toast icons for IDs present in line (or missing/achromatic in glass).
    fallback_count = 0
    for icon_id in sorted(line_ids):
        if icon_id in colors:
            continue
        src = toast_files.get(icon_id)
        if src is None:
            continue
        c = extract_brand_color(src)
        if c:
            colors[icon_id] = c
            fallback_count += 1

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    lines = [f'{k}\t{colors[k]}\n' for k in sorted(colors)]
    OUT_PATH.write_text(''.join(lines), encoding='utf-8')

    line_hits = len(line_ids & colors.keys())
    hit_rate = (line_hits / len(line_ids) * 100.0) if line_ids else 0.0
    print(f'Wrote {len(colors)} entries to {OUT_PATH} (toast fallbacks: {fallback_count})')
    print(f'Line coverage: {line_hits}/{len(line_ids)} ({hit_rate:.1f}%)')
    for cid in CANONICAL_IDS:
        print(f'  canonical {cid}: {colors.get(cid, "MISSING")}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
