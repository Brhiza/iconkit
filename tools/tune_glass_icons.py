#!/usr/bin/env python3
"""Analyze all active glass icons and generate assets/glass-icon-tuning.tsv.

Layer 1: Hand-curated VIP overrides in design/glass-tuning-curated.tsv (copied verbatim).
Layer 2: Deterministic optical analysis across remaining catalog icons (core-apps first, then sorted).
"""
from __future__ import annotations

import argparse
import colorsys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
_WORKTREE_GLASS_ICONS = ROOT.parent / 'toast-worktrees/glass/res/drawable-nodpi'
DEFAULT_ICONS_DIR = _WORKTREE_GLASS_ICONS if _WORKTREE_GLASS_ICONS.is_dir() else ROOT / 'res/drawable-nodpi'
DEFAULT_CURATED = ROOT / 'design/glass-tuning-curated.tsv'
DEFAULT_CATALOG = ROOT / 'assets/catalog.tsv'
DEFAULT_CORE = ROOT / 'design/core-apps.tsv'
DEFAULT_OUTPUT = ROOT / 'assets/glass-icon-tuning.tsv'


def clamp_int(val: float, lo: int, hi: int) -> int:
    return max(lo, min(hi, int(round(val))))


def load_tsv_rows(path: Path) -> list[list[str]]:
    if not path.is_file():
        return []
    rows = []
    for line in path.read_text(encoding='utf-8').splitlines():
        if not line.strip() or line.lstrip().startswith('#'):
            continue
        rows.append(line.split('\t'))
    return rows


def load_catalog_ids(path: Path) -> dict[str, str]:
    out = {}
    for cols in load_tsv_rows(path):
        if len(cols) >= 2:
            out[cols[0].strip()] = cols[1].strip()
    return out


def load_core_order(path: Path) -> dict[str, int]:
    rank = {}
    for idx, cols in enumerate(load_tsv_rows(path)):
        if cols:
            rank.setdefault(cols[0].strip(), idx)
    return rank


def boost_tint_hex(r: float, g: float, b: float) -> str:
    h, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    s = max(0.65, min(1.0, s * 1.12))
    v = max(0.84, v)
    nr, ng, nb = colorsys.hsv_to_rgb(h, s, v)
    rr, gg, bb = nr * 255.0, ng * 255.0, nb * 255.0
    lum = 0.2126 * rr + 0.7152 * gg + 0.0722 * bb
    if lum < 125.0:
        lift = min(0.32, (125.0 - lum) / 220.0)
        rr = rr + (255.0 - rr) * lift
        gg = gg + (255.0 - gg) * lift
        bb = bb + (255.0 - bb) * lift
    return f'#{clamp_int(rr, 0, 255):02X}{clamp_int(gg, 0, 255):02X}{clamp_int(bb, 0, 255):02X}'


def analyze_icon(png_path: Path) -> tuple[str, int, int, int, int, str] | None:
    im = Image.open(png_path).convert('RGBA').resize((64, 64), Image.Resampling.BILINEAR)
    arr = np.array(im, dtype=np.float32)
    alpha = arr[..., 3]
    vis_mask = alpha >= 96.0
    vis_cnt = int(vis_mask.sum())
    if vis_cnt < 10:
        return None

    fill_ratio = vis_cnt / (64.0 * 64.0)
    ys, xs = np.where(vis_mask)
    bbox_max = max(int(xs.max() - xs.min() + 1), int(ys.max() - ys.min() + 1)) / 64.0

    rgb = arr[vis_mask][:, :3]
    lum = 0.2126 * rgb[:, 0] + 0.7152 * rgb[:, 1] + 0.0722 * rgb[:, 2]
    ch = rgb.max(axis=1) - rgb.min(axis=1)
    white_frac = float(((lum > 200.0) & (ch < 55.0)).mean())
    dark_frac = float((lum < 68.0).mean())
    vivid_frac = float((ch > 80.0).mean())
    neutral_frac = float((ch < 28.0).mean())

    # Edge / fine-detail density (4-neighbor alpha or color discontinuity inside/adjacent to visible pixels)
    full_rgb = arr[..., :3]
    edge_hit = np.zeros((64, 64), dtype=bool)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        na = np.roll(alpha, shift=(dy, dx), axis=(0, 1))
        nrgb = np.roll(full_rgb, shift=(dy, dx), axis=(0, 1))
        a_diff = np.abs(alpha - na) >= 90.0
        c_diff = np.mean(np.abs(full_rgb - nrgb), axis=-1) / 255.0 > 0.16
        edge_hit |= a_diff | (c_diff & (na >= 96.0))
    edge_density = float(edge_hit[vis_mask].mean())

    # 12-hue-sector dominant chroma clustering (mirrors IconBackdrop.extractTintColor)
    chrom_mask = (ch >= 28.0) & ~((lum > 220.0) & (ch < 45.0)) & ~((lum < 32.0) & (ch < 30.0))
    multi_hue = False
    dom_rgb = None
    dom_lum = float(lum.mean())
    if int(chrom_mask.sum()) >= 10:
        crgb = rgb[chrom_mask]
        c_ch = ch[chrom_mask]
        norm = crgb / 255.0
        r, g, b = norm[:, 0], norm[:, 1], norm[:, 2]
        mx = np.maximum(np.maximum(r, g), b)
        mn = np.minimum(np.minimum(r, g), b)
        diff = np.maximum(1e-6, mx - mn)
        hue = np.where(
            mx == r, ((g - b) / diff) % 6.0,
            np.where(mx == g, ((b - r) / diff) + 2.0, ((r - g) / diff) + 4.0),
        )
        bins = (np.floor(hue * 2.0).astype(int)) % 12
        w = (c_ch ** 2) / 64.0 + c_ch
        bw = np.bincount(bins, weights=w, minlength=12)
        peak_bin = int(np.argmax(bw))
        peak_w = float(bw[peak_bin])
        if peak_w > 0.0:
            strong = np.where(bw >= peak_w * 0.30)[0]
            if any(min((int(bi) - peak_bin) % 12, (peak_bin - int(bi)) % 12) >= 3 for bi in strong):
                multi_hue = True
            cluster = {peak_bin}
            for nb in ((peak_bin + 11) % 12, (peak_bin + 1) % 12):
                if bw[nb] >= peak_w * 0.35:
                    cluster.add(nb)
            cm = np.isin(bins, list(cluster))
            cw = w[cm]
            if cw.sum() > 0.0:
                dom_rgb = (crgb[cm] * cw[:, None]).sum(axis=0) / cw.sum()
                dom_lum = float(0.2126 * dom_rgb[0] + 0.7152 * dom_rgb[1] + 0.0722 * dom_rgb[2])

    # Scale delta
    if fill_ratio < 0.185 and bbox_max < 0.90:
        scale_d = 6
    elif fill_ratio < 0.225 and bbox_max < 0.92:
        scale_d = 4
    elif fill_ratio > 0.56:
        scale_d = -4
    elif fill_ratio > 0.51:
        scale_d = -2
    else:
        scale_d = 0

    low_lum_vivid = dom_lum < 95.0 and vivid_frac > 0.25
    is_neutral = neutral_frac > 0.80
    is_high_white = white_frac > 0.22
    is_dark = dark_frac > 0.45

    # Brand tint override
    if is_neutral:
        tint_hex = '#94B8FF'
    elif (multi_hue or is_high_white or is_dark or low_lum_vivid) and dom_rgb is not None:
        if float(dom_rgb.max() - dom_rgb.min()) >= 18.0:
            tint_hex = boost_tint_hex(float(dom_rgb[0]), float(dom_rgb[1]), float(dom_rgb[2]))
        else:
            tint_hex = '#94B8FF'
    else:
        tint_hex = '-'

    # Foreground tint / linework thickness delta
    if edge_density > 0.48:
        fg_d = -6
    elif is_high_white:
        fg_d = 10
    elif multi_hue:
        fg_d = 8
    elif is_dark or is_neutral:
        fg_d = 6
    else:
        fg_d = 0

    # Emboss delta
    if is_high_white or is_dark or is_neutral:
        emboss_d = 8
    elif multi_hue or low_lum_vivid:
        emboss_d = 6
    else:
        emboss_d = 0

    # Wireframe glow delta
    if is_high_white or is_neutral:
        glow_d = 20
    elif is_dark or low_lum_vivid:
        glow_d = 18
    elif multi_hue:
        glow_d = 14
    else:
        glow_d = 0

    if tint_hex == '-' and scale_d == 0 and fg_d == 0 and emboss_d == 0 and glow_d == 0:
        return None

    tags = []
    if is_neutral:
        tags.append('纯中性提亮')
    if is_high_white:
        tags.append('高白分层')
    if is_dark:
        tags.append('暗体提亮')
    elif low_lum_vivid:
        tags.append('深色相补亮')
    if multi_hue:
        tags.append('多色防混均')
    if edge_density > 0.48:
        tags.append('细线防糊')
    if scale_d > 0:
        tags.append('小占比微放')
    elif scale_d < 0:
        tags.append('大占比微收')
    note = '自动精调：' + ' / '.join(tags)
    return (tint_hex, scale_d, fg_d, emboss_d, glow_d, note)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--icons-dir', type=Path, default=DEFAULT_ICONS_DIR)
    parser.add_argument('--curated', type=Path, default=DEFAULT_CURATED)
    parser.add_argument('--catalog', type=Path, default=DEFAULT_CATALOG)
    parser.add_argument('--core', type=Path, default=DEFAULT_CORE)
    parser.add_argument('--output', type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument('--write', action='store_true')
    parser.add_argument('--stats', action='store_true')
    args = parser.parse_args()

    catalog = load_catalog_ids(args.catalog)
    core_rank = load_core_order(args.core)

    curated_rows: list[tuple[str, str, int, int, int, int, str]] = []
    curated_ids: set[str] = set()
    for cols in load_tsv_rows(args.curated):
        if len(cols) != 7:
            raise ValueError(f'curated 行列数无效（需 7 列）: {cols}')
        icon_id, tint, sd, fd, ed, gd, note = [c.strip() for c in cols]
        if icon_id not in catalog:
            raise ValueError(f'curated 存在未收录图标 ID: {icon_id}')
        if icon_id in curated_ids:
            raise ValueError(f'curated 存在重复图标 ID: {icon_id}')
        curated_ids.add(icon_id)
        curated_rows.append((icon_id, tint, int(sd), int(fd), int(ed), int(gd), note))

    core_auto: list[tuple[int, str, str, int, int, int, int, str]] = []
    other_auto: list[tuple[str, str, int, int, int, int, str]] = []
    scanned = 0
    for png in sorted(args.icons_dir.glob('*.png')):
        iid = png.stem
        if iid not in catalog or iid.startswith('calendar_d') or iid in curated_ids:
            continue
        scanned += 1
        res = analyze_icon(png)
        if res is None:
            continue
        tint, sd, fd, ed, gd, note = res
        if iid in core_rank:
            core_auto.append((core_rank[iid], iid, tint, sd, fd, ed, gd, note))
        else:
            other_auto.append((iid, tint, sd, fd, ed, gd, note))

    core_auto.sort(key=lambda r: r[0])
    other_auto.sort(key=lambda r: r[0])

    total = len(curated_rows) + len(core_auto) + len(other_auto)
    print(
        f'扫描={scanned + len(curated_ids)}  人工精选={len(curated_rows)}  '
        f'核心自动={len(core_auto)}  全量自动={len(other_auto)}  总计={total}'
    )

    lines = [
        '# 吐司玻璃内置单枚精调表（由 tools/tune_glass_icons.py 自动生成，请勿直接手改自动区）',
        '# 人工 VIP 精选请维护在 design/glass-tuning-curated.tsv',
        '# 列：icon_id \\t tint_hex \\t scale_delta \\t fg_tint_delta \\t emboss_delta \\t wire_glow_delta \\t note',
        '# --- 1. 人工 VIP 精选 ---',
    ]
    for row in curated_rows:
        lines.append('\t'.join(str(x) for x in row))
    lines.append('# --- 2. T1/T2 核心应用自动精调 ---')
    for _, iid, tint, sd, fd, ed, gd, note in core_auto:
        lines.append('\t'.join(str(x) for x in (iid, tint, sd, fd, ed, gd, note)))
    lines.append('# --- 3. 全量图库自动精调 ---')
    for row in other_auto:
        lines.append('\t'.join(str(x) for x in row))

    content = '\n'.join(lines) + '\n'
    raw_kb = len(content.encode('utf-8')) / 1024.0
    print(f'预计文件大小: {raw_kb:.1f} KiB（{len(lines)} 行）')
    if args.write:
        args.output.write_text(content, encoding='utf-8')
        print(f'已写入: {args.output}')


if __name__ == '__main__':
    main()
