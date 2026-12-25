"""Verify sources and icon-pack tables without writing generated artifacts into the repo."""
import argparse
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
import hashlib
from io import BytesIO
import os
from pathlib import Path
import re
import sys

from PIL import Image

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / 'framework'))
from common import component_package, parse_appfilter, read_tsv, read_tsv_data
from custom_originals import load_custom_originals
from official import library
from pack_data import materialize
from product import Product

assets = root / 'assets'
png = root / 'res/drawable-nodpi'
MIN_SMARTISAN_MAX_ALPHA = 245


def require(cond, message=''):
    if not cond:
        raise ValueError(message or '目录校验失败')


def check_smartisan_opacity(data: bytes, ref: str):
    with Image.open(BytesIO(data)) as im:
        max_alpha = im.convert('RGBA').getchannel('A').getextrema()[1]
    require(
        max_alpha >= MIN_SMARTISAN_MAX_ALPHA,
        f'原版图整体半透明发灰（最高不透明度 {max_alpha} < {MIN_SMARTISAN_MAX_ALPHA}）: {ref}',
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--require-complete', action='store_true', help='要求 res/drawable-nodpi 覆盖全部目录 ID')
    args = parser.parse_args()

    # Keep launcher and in-pack toast_self identical (read-only check; never mutate repo assets).
    launcher_path = root / 'res/mipmap-xxhdpi/ic_launcher.png'
    self_path = png / 'toast_self.png'
    if launcher_path.is_file() and self_path.is_file():
        require(self_path.read_bytes() == launcher_path.read_bytes(), 'res/drawable-nodpi/toast_self.png 与启动图 ic_launcher.png 不一致')

    product = Product(root)
    use_custom_originals = product.has_custom_originals()
    use_smartisan = product.has_originals_data() and not use_custom_originals

    icons = read_tsv(assets / 'catalog.tsv')
    aliases = read_tsv(assets / 'aliases.tsv')
    names = {k for k, *_ in icons}
    require(len(names) == len(icons), 'catalog.tsv 含重复 ID')

    launcher_labels = read_tsv(assets / 'launcher-labels.tsv')
    require(len({row[0] for row in launcher_labels}) == len(launcher_labels), 'launcher-labels.tsv 含重复 ID')
    for key, labels in launcher_labels:
        require(key in names and all(label.strip() for label in labels.split('|')), f'launcher-labels 无效: {key}')

    core_path = root / 'design/core-apps.tsv'
    if core_path.is_file():
        core_seen = set()
        for row in read_tsv(core_path):
            require(len(row) == 4, f'core-apps.tsv 列数无效: {row}')
            cid, tier, track, sources = row
            require(cid in names and cid not in core_seen, f'core-apps.tsv ID 无效或重复: {cid}')
            require(cid != 'toast_self' and not cid.startswith('calendar_d'), f'core-apps.tsv 不应包含自身或日期页: {cid}')
            require(tier in ('T1', 'T2'), f'core-apps.tsv 梯队无效: {cid} ({tier})')
            require(track.strip() and sources.strip(), f'core-apps.tsv 分类或榜单来源为空: {cid}')
            core_seen.add(cid)

    series_path = assets / 'series-icons.tsv'
    if series_path.is_file():
        series_dir = assets / 'series'
        series_seen = set()
        series_targets = set()
        for row in read_tsv(series_path):
            require(len(row) == 4, f'series-icons.tsv 列数无效: {row}')
            sid_icon, series_id, series_name, target_id = row
            require(sid_icon in names and sid_icon not in series_seen, f'series-icons.tsv 图标无效或重复: {sid_icon}')
            require(series_id and series_name, f'series-icons.tsv 系列信息为空: {row}')
            expected_target = f'series_{sid_icon}'
            require(target_id == expected_target, f'series-icons.tsv 目标命名应为 {expected_target}: {target_id}')
            series_seen.add(sid_icon)
            series_targets.add(target_id)
        if series_dir.is_dir():
            actual_series = {p.stem for p in series_dir.glob('*.png')}
            extra_series = sorted(actual_series - series_targets)
            require(not extra_series, f'assets/series 存在未登记 PNG: {extra_series[:5]}')
            for target_id in sorted(actual_series):
                target_png = series_dir / f'{target_id}.png'
                require(target_png.read_bytes()[:4] == b'\x89PNG', f'series PNG 无效: {target_id}')
            if args.require_complete:
                missing_series = sorted(series_targets - actual_series)
                require(not missing_series, f'assets/series 缺少系列图标 PNG: {missing_series[:5]}')

    region_path = assets / 'region-series.tsv'
    if region_path.is_file():
        region_seen = set()
        for row in read_tsv_data(region_path):
            require(len(row) == 4, f'region-series.tsv 列数无效: {row}')
            r_pkg, r_base, r_badge, r_label = (c.strip() for c in row)
            require(bool(r_pkg and r_base and r_badge and r_label), f'region-series.tsv 含空字段: {row}')
            require(r_base in names, f'region-series.tsv 基准图标不在目录中: {r_base}')
            require(r_pkg not in region_seen, f'region-series.tsv 包名重复: {r_pkg}')
            region_seen.add(r_pkg)

    bases = {}
    for k, base, _ in aliases:
        require(k not in names and k not in bases and base in names, f'别名无效或重复: {k} -> {base}')
        bases[k] = base

    official = {}
    alternatives = {}
    all_originals = set()
    custom_all_refs = set()
    custom_refs, custom_variants = {}, []
    if use_custom_originals:
        custom_refs, custom_variants, _, custom_all_refs = load_custom_originals(root, verify=True)
        for target_id in custom_refs:
            require(target_id in names, f'design/originals.tsv target 不在 catalog.tsv 中: {target_id}')
    elif use_smartisan:
        official_rows = read_tsv(root / 'design/smartisan.tsv')
        official = {p: key for p, key, *_ in official_rows}
        require(official and len(official) == len(official_rows), '原包名依据为空或重复')

        firmware = {}
        firmware_rows = read_tsv(root / 'design/smartisan-firmware.tsv')
        for path, pkg, entry, apk, cert, image in firmware_rows:
            model, filename, resource = path.split('/', 2)
            require(re.fullmatch('[a-zA-Z0-9_-]+', model) and re.fullmatch(r'[\w.-]+[.]apk', filename), path)
            require(re.fullmatch(r'res/(?:drawable|mipmap)[-a-z0-9]*/[a-z0-9_]+[.]png', resource), path)
            require(entry.endswith('/' + filename) and pkg and path not in firmware, path)
            require(all(re.fullmatch('[0-9a-f]{64}', value) for value in (apk, cert, image)), path)
            firmware[path] = image

        supplement, _, pinned = library(root, verify=True)
        for path, pkg, *_ in firmware_rows:
            if path in pinned:
                require(pinned[path] == (pkg, firmware[path]), path)
        require(pinned.keys() <= firmware.keys(), '存在未登记的固件来源')
        used_firmware = set(pinned)

        primary = {key: ref for key, _, _, _, ref in icons}
        for key, ref, source, sha in read_tsv(root / 'design/smartisan-preferences.tsv'):
            require(key not in alternatives and key in (names | bases.keys()), key)
            require(re.fullmatch('s_[a-f0-9]{32}', ref), key)
            if sha:
                if source in firmware:
                    require(sha == firmware[source], key)
                    used_firmware.add(source)
                else:
                    require(re.fullmatch(r'res/drawable(?:-xxhdpi-v4)?/[a-z_]+[.]png', source), source)
                actual_sha = hashlib.sha256((assets / 'smartisan' / (ref + '.png')).read_bytes()).hexdigest()
                require(actual_sha == sha, key)
            else:
                require(bases[key] == source and primary[source] == ref and ref in official.values(), key)
            alternatives[key] = ref
        require(used_firmware == firmware.keys(), '存在未使用的固件来源')

        all_originals = set(official.values()) | set(alternatives.values())
        smartisan_files = {f.stem for f in (assets / 'smartisan').glob('*.png')}
        require(all_originals | {row[4] for row in supplement} == smartisan_files, 'assets/smartisan 含多余或缺失原图')

        def verify_smartisan_file(key):
            data = (assets / 'smartisan' / (key + '.png')).read_bytes()
            if key in all_originals:
                require(key == 's_' + hashlib.md5(data).hexdigest(), f'原图 MD5 不匹配: {key}')
            check_smartisan_opacity(data, key)

        with ThreadPoolExecutor(min(os.cpu_count() or 4, 12)) as pool:
            list(pool.map(verify_smartisan_file, sorted(smartisan_files)))

    # Clean up legacy duplicated alias PNGs.
    for k in bases:
        stale = png / (k + '.png')
        if stale.exists() or stale.is_symlink():
            stale.unlink()

    refs = {k: (r if use_smartisan else '') for k, n, s, p, r in icons}
    for k, base, ref in aliases:
        refs[k] = ref if use_smartisan else ''
    if use_smartisan:
        require({key for key in refs.values() if key} == all_originals, '原图引用集合不一致')
        require(all(refs[key] == ref for key, ref in alternatives.items()), '原版扩展映射不一致')

    # Validate master appfilter.xml and smartisan exclusions.
    excluded = {(f'ComponentInfo{{{pkg}/{activity}}}', key)
                for pkg, activity, key in read_tsv(root / 'design/smartisan-exclusions.tsv')} if use_smartisan else set()
    items, packages, _ = parse_appfilter(assets / 'appfilter.xml')
    official_mapped = set()
    mapped = set()
    for is_item, target, key in [(True, c, k) for c, k in items.items()] + [(False, p, k) for p, k in packages.items()]:
        if is_item:
            require('/.' not in target, f'appfilter.xml 存在未归一化短类名: {target}')
        pkg = component_package(target) if is_item else target
        require(key in refs and not key.startswith('generic_'), key)
        if use_smartisan:
            comp = (target if is_item else None, key)
            if comp in excluded:
                require(is_item and pkg in official and not refs[key], str(comp))
                excluded.remove(comp)
            else:
                require(refs[key] == official.get(pkg, alternatives.get(key, '')), f'{pkg} -> {key}')
                if pkg in official:
                    official_mapped.add(pkg)
        mapped.add(pkg)
    if use_smartisan:
        require(not excluded, f'存在未命中的排除项: {excluded}')
        require(official.keys() == official_mapped, '存在未适配的锤子官方包名')

    # Materialize active (full or sparse) subset and verify no-launcher consistency.
    mat = materialize(root, product, require_complete=args.require_complete)
    components = {component_package(c) for c in items}
    labels = {pkg: name for _, name, _, pkgs, _ in icons for pkg in pkgs.split()}
    inactive = read_tsv(assets / 'no-launcher.tsv')
    without_launcher = {p for p, name, version, kind in inactive if version and kind and labels.get(p) == name}
    require(len(inactive) == len(without_launcher) and without_launcher <= mapped - components, 'no-launcher.tsv 与当前映射冲突')

    if mat.is_sparse:
        print(f'稀疏开发模式：已就绪 {len(mat.available_ids)} / {mat.master_count} 枚图标')
    if use_custom_originals:
        print(f'校验通过，{len(mat.catalog_rows)} 枚活跃（目录 {len(icons)}），{len(mapped)} 个包名，自定义原版 {len(custom_all_refs)} 枚（自动映射 {len(custom_refs)}，典藏变体 {len(custom_variants)}）')
    elif use_smartisan:
        print(f'校验通过，{len(mat.catalog_rows)} 枚活跃（目录 {len(icons)}），{len(mapped)} 个包名，{len(official)} 个原包名适配，{len(alternatives)} 个原版扩展映射')
    else:
        print(f'校验通过，{len(mat.catalog_rows)} 枚活跃（目录 {len(icons)}），{len(mapped)} 个包名')

    # Validate legacy toast tables only when present (required for base pack).
    sources_path = root / 'design/sources.tsv'
    art_path = root / 'design/illustrations.tsv'
    sources = None
    drawn = set()
    dates = {'calendar_d' + str(d) for d in range(1, 32)}
    style_sources = root / 'design' / f'{product.style}-sources.tsv'
    if sources_path.is_file() and (product.base or not style_sources.is_file()):
        sources = {k: source for k, name, category, source in read_tsv(sources_path)}
        require(names == sources.keys(), 'design/sources.tsv 与 catalog.tsv ID 不一致')
        require(all(sources[k] == '日期页' for k in dates), '日期页来源标注不一致')
        require('吐司系列' not in sources.values(), '来源表仍含旧标注 吐司系列')
    if product.base or art_path.is_file():
        illustrations = read_tsv(art_path)
        drawn = {k for k, sheet, subject in illustrations if subject.strip()}
        require(len(drawn) == len(illustrations) and len(drawn) >= 1394, 'illustrations.tsv 无效')
        require(drawn <= names, f'illustrations.tsv 含目录外 ID: {sorted(drawn - names)[:5]}')
        if sources is not None:
            require(all(sources[k] == '吐司专绘' for k in drawn), '专绘来源标注不一致')

    # Single-pass parallel scan of all present PNGs (header + MD5 + SHA-256).
    retired = set((root / 'tests/retired.sha256').read_text(encoding='utf-8').splitlines())
    official_values = custom_all_refs if use_custom_originals else set(refs.values())
    present_ids = sorted(mat.available_ids)

    def scan(key):
        fp = png / (key + '.png')
        if not fp.is_file() and key == 'toast_self' and launcher_path.is_file():
            fp = launcher_path
        data = fp.read_bytes()
        if not data.startswith(b'\x89PNG'):
            raise ValueError(f'非 PNG 文件: {key}')
        if (use_smartisan or use_custom_originals) and 's_' + hashlib.md5(data).hexdigest() in official_values:
            raise ValueError(f'吐司图与官方原图 MD5 重复: {key}')
        return key, hashlib.sha256(data).hexdigest()

    workers = min(os.cpu_count() or 4, 12)
    with ThreadPoolExecutor(workers) as pool:
        digests = list(pool.map(scan, present_ids))
    self_sibling_id = 'app_toast_skeuomorphic' if product.style == 'toast' else f'app_toast_{product.style}'
    seen = {}
    for key, digest in digests:
        require(digest not in retired, f'命中已下架旧文字图: {key}')
        if key in drawn or key in dates:
            prev = seen.get(digest)
            if prev is not None and {prev, key} != {'toast_self', self_sibling_id}:
                raise ValueError(f'存在完全重复的专绘/日期图: {key}')
            seen[digest] = key


if __name__ == '__main__':
    main()
