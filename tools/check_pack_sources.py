"""统一核对产品定稿、来源依据及覆盖完整性，正式构建拒绝未完成的目录。"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
from common import read_tsv

DIGEST = re.compile(r'[0-9a-f]{64}')
LOCAL_URL_CHANNELS = {
    'device_apk',
    'private_release_apk',
    'device_inventory_icon',
    'developer_svg',
    'local_build_apk',
    'own_product_icon',
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('style')
    parser.add_argument('--require-complete', action='store_true')
    parser.add_argument('--require-release', action='store_true')
    parser.add_argument('--allow-partial-core', action='store_true')
    args = parser.parse_args()
    if not re.fullmatch('[a-z][a-z0-9_]*', args.style):
        parser.error('风格键无效')

    pack_json = ROOT / 'pack.json'
    release_mode = 'full'
    if pack_json.is_file():
        cfg = json.loads(pack_json.read_text(encoding='utf-8'))
        release_mode = cfg.get('release_mode', 'full')
        if release_mode not in ('full', 'on_demand'):
            raise SystemExit(f'pack.json release_mode 无效：{release_mode}')

    catalog = {}
    for row in read_tsv(ROOT / 'assets/catalog.tsv'):
        if row[0] in catalog:
            raise SystemExit(f'图标目录含重复 ID：{row[0]}')
        catalog[row[0]] = row

    feedback_pairs = set()
    for ev_name in ('components-feedback.tsv', 'components-historical.tsv'):
        ev_path = ROOT / 'design/evidence' / ev_name
        if ev_path.is_file():
            for row in read_tsv(ev_path):
                if len(row) >= 3 and row[2]:
                    feedback_pairs.add((row[0], row[1]))

    legacy_file = ROOT / 'design/legacy-designs.tsv'
    legacy_hashes = dict(read_tsv(legacy_file)) if legacy_file.is_file() else None

    seen = set()
    legacy_count = 0
    artwork = ROOT / 'res/drawable-nodpi'
    launcher_path = ROOT / 'res/mipmap-xxhdpi/ic_launcher.png'
    launcher_bytes = launcher_path.read_bytes() if launcher_path.is_file() else None

    pending_hashes = []
    for row in read_tsv(ROOT / 'design' / f'{args.style}-sources.tsv'):
        if len(row) != 8:
            raise SystemExit('图标来源字段数量不正确')
        ident, package, channel, url, app_id, version, reference_hash, image_hash = row
        if not re.fullmatch('[a-z0-9_]+', ident) or ident not in catalog or ident in seen:
            raise SystemExit(f'图标来源 ID 无效、重复或不在目录：{ident}')
        seen.add(ident)

        if not channel or not all(DIGEST.fullmatch(d) for d in (reference_hash, image_hash)):
            raise SystemExit(f'图标来源缺少渠道或有效 SHA-256 摘要：{ident}')

        if channel == 'original_concept':
            is_date = re.fullmatch(r'calendar_d(?:[1-9]|[12][0-9]|3[01])', ident) is not None
            is_generic = ident.startswith('generic_')
            is_self = ident == 'toast_self'
            if not (package == '-' and url == '-' and (is_self or ((is_generic or is_date) and len(catalog[ident]) > 3 and not catalog[ident][3].strip()))):
                raise SystemExit(f'原创概念来源只能用于无包名的通用物件、日期页或 toast_self：{ident}')
        elif channel == 'legacy_design_unverified':
            if legacy_hashes is not None:
                if package != '-' or url != '-' or app_id or version or legacy_hashes.get(ident) != reference_hash:
                    raise SystemExit(f'历史独立设计缺少已登记依据或混入原标信息：{ident}')
            elif package != '-' or url != '-':
                raise SystemExit(f'历史独立设计记录异常：{ident}')
            legacy_count += 1
        elif channel == 'feedback_icon':
            if (url != '-' or (ident, package) not in feedback_pairs
                    or package not in catalog[ident][3].split()):
                raise SystemExit(f'缺少反馈入口依据或包名不匹配：{ident}')
        elif channel == 'own_product_icon':
            if (url != '-' or not ident.startswith('app_toast_')
                    or not (package == 'com.alice.toast' or package.startswith('com.alice.toast.'))):
                raise SystemExit(f'自有产品图标来源仅限 app_toast_* 及 com.alice.toast*：{ident} ({package})')
        elif url == '-':
            if channel not in LOCAL_URL_CHANNELS:
                raise SystemExit(f'来源渠道不允许空 URL：{ident} ({channel})')
        elif not url.startswith('https://'):
            raise SystemExit(f'来源 URL 非 HTTPS：{ident} ({url})')

        image = artwork / f'{ident}.png'
        if not image.is_file():
            if ident == 'toast_self' and launcher_path.is_file():
                image = launcher_path
            else:
                raise SystemExit(f'缺少图标资源：{ident}')
        pending_hashes.append((ident, image, image_hash))

    def check_image(item):
        ident, image, expected = item
        data = image.read_bytes()
        if hashlib.sha256(data).hexdigest() != expected:
            return f'图标资源与定稿摘要不一致：{ident}'
        if ident == 'toast_self' and launcher_bytes is not None and data != launcher_bytes:
            return '桌面启动图与库内吐司图标不一致'
        return None

    workers = min(os.cpu_count() or 4, 12)
    with ThreadPoolExecutor(workers) as pool:
        for err in pool.map(check_image, pending_hashes):
            if err:
                raise SystemExit(err)

    remaining = len(catalog) - len(seen)
    core_path = ROOT / 'design/core-apps.tsv'
    t1_ids = [r[0] for r in read_tsv(core_path) if len(r) >= 2 and r[1] == 'T1'] if core_path.is_file() else []
    t1_done = sum(1 for cid in t1_ids if cid in seen)
    core_msg = f' · 常用 T1 {t1_done}/{len(t1_ids)}' if t1_ids else ''
    print(f'{args.style} 已核验 {len(seen)} 枚定稿（其中独立设计未核原标 {legacy_count} 枚），待制作 {remaining} 枚{core_msg}')
    if args.require_complete and remaining:
        raise SystemExit('正式构建要求全目录定稿，请先补齐缺图及来源。')
    if args.require_release:
        if release_mode == 'on_demand':
            present_ids = {p.stem for p in artwork.glob('*.png')} if artwork.is_dir() else set()
            unverified = sorted(present_ids - seen)
            if unverified:
                raise SystemExit(f'按需发版禁止包含未核验/占位图标：{", ".join(unverified[:10])}')
            if t1_ids and not args.allow_partial_core:
                missing_t1 = [cid for cid in t1_ids if cid not in seen]
                if missing_t1:
                    raise SystemExit(f'按需发版要求完成全部常用 T1（当前 {t1_done}/{len(t1_ids)}，仍缺 {len(missing_t1)} 枚）：{", ".join(missing_t1[:10])}')
            series_tsv = ROOT / 'assets/series-icons.tsv'
            series_dir = ROOT / 'assets/series'
            if series_tsv.is_file():
                missing_series = []
                for row in read_tsv(series_tsv):
                    if len(row) != 4:
                        continue
                    sid_icon, _, _, target_id = row
                    if sid_icon in present_ids and not (series_dir / f'{target_id}.png').is_file():
                        missing_series.append(target_id)
                if missing_series:
                    raise SystemExit(
                        f'按需发版已适配主图命中系列表但缺少系列图标 PNG（共 {len(missing_series)} 枚）：{", ".join(sorted(missing_series)[:10])}'
                    )
        elif remaining:
            raise SystemExit('正式构建要求全目录定稿，请先补齐缺图及来源。')


if __name__ == '__main__':
    main()
