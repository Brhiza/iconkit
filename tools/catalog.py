"""Verify sources and refresh the generated icon pack XML resources."""
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
import hashlib
import os
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / 'framework'))
from common import component_package, parse_appfilter, read_tsv, write_if_changed
from official import library
from product import Product

assets = root / 'assets'
png = root / 'res/drawable-nodpi'


def require(cond, message=''):
    if not cond:
        raise ValueError(message or '目录校验失败')


def main():
    # Use the same transparent artwork for the launcher and icon pack.
    launcher = (root / 'res/mipmap-xxhdpi/ic_launcher.png').read_bytes()
    write_if_changed(png / 'toast_self.png', launcher)

    icons = read_tsv(assets / 'catalog.tsv')
    aliases = read_tsv(assets / 'aliases.tsv')
    names = {k for k, *_ in icons}
    require(len(names) == len(icons), 'catalog.tsv 含重复 ID')

    launcher_labels = read_tsv(assets / 'launcher-labels.tsv')
    require(len({row[0] for row in launcher_labels}) == len(launcher_labels), 'launcher-labels.tsv 含重复 ID')
    for key, labels in launcher_labels:
        require(key in names and all(label.strip() for label in labels.split('|')), f'launcher-labels 无效: {key}')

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
            target_png = series_dir / f'{target_id}.png'
            require(target_png.is_file() and target_png.read_bytes()[:4] == b'\x89PNG', f'series PNG 缺失或无效: {target_id}')
            series_seen.add(sid_icon)
            series_targets.add(target_id)
        if series_dir.is_dir():
            actual_series = {p.stem for p in series_dir.glob('*.png')}
            require(actual_series == series_targets, f'assets/series 存在孤立或缺失 PNG: 多余 {sorted(actual_series - series_targets)[:5]} 缺失 {sorted(series_targets - actual_series)[:5]}')
    use_smartisan = Product(root).smartisan if (root / 'pack.json').is_file() else True
    sources = {k: source for k, name, category, source in read_tsv(root / 'design/sources.tsv')}
    require(names == sources.keys(), 'design/sources.tsv 与 catalog.tsv ID 不一致')

    bases = {}
    for k, base, _ in aliases:
        require(k not in names and k not in bases and base in names, f'别名无效或重复: {k} -> {base}')
        bases[k] = base

    official = {}
    alternatives = {}
    all_originals = set()
    if use_smartisan:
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

        # Each reviewed alternative targets a drawable, never a whole package.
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
        for key in all_originals:
            data = (assets / 'smartisan' / (key + '.png')).read_bytes()
            require(key == 's_' + hashlib.md5(data).hexdigest(), f'原图 MD5 不匹配: {key}')
        smartisan_files = {f.stem for f in (assets / 'smartisan').glob('*.png')}
        require(all_originals | {row[4] for row in supplement} == smartisan_files, 'assets/smartisan 含多余或缺失原图')

    # Clean up legacy duplicated alias PNGs; Android resolves aliases via res/values/alias_icons.xml.
    for k in bases:
        stale = png / (k + '.png')
        if stale.exists() or stale.is_symlink():
            stale.unlink()

    refs = {k: (r if use_smartisan else '') for k, n, s, p, r in icons}
    for k, base, ref in aliases:
        refs[k] = ref if use_smartisan else ''
    actual_pngs = {f.stem for f in png.glob('*.png')}
    require(actual_pngs == names, f'res/drawable-nodpi 与 catalog.tsv 不一致: 多余 {sorted(actual_pngs - names)[:5]} 缺失 {sorted(names - actual_pngs)[:5]}')
    if use_smartisan:
        require({key for key in refs.values() if key} == all_originals, '原图引用集合不一致')
        require(all(refs[key] == ref for key, ref in alternatives.items()), '原版扩展映射不一致')

    # Check appfilter.xml and smartisan exclusions.
    excluded = {(f'ComponentInfo{{{pkg}/{activity}}}', key)
                for pkg, activity, key in read_tsv(root / 'design/smartisan-exclusions.tsv')} if use_smartisan else set()
    items, packages, _ = parse_appfilter(assets / 'appfilter.xml')
    official_mapped = set()
    mapped = set()
    package_icons = defaultdict(set)
    for is_item, target, key in [(True, c, k) for c, k in items.items()] + [(False, p, k) for p, k in packages.items()]:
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
        package_icons[pkg].add(key)
    if use_smartisan:
        require(not excluded, f'存在未命中的排除项: {excluded}')
        require(official.keys() == official_mapped, '存在未适配的锤子官方包名')

    # Generate res/values/alias_icons.xml (single-hop resource aliases instead of duplicate PNG/WebP).
    alias_xml = ET.Element('resources')
    for k, base, _ in sorted(aliases):
        ET.SubElement(alias_xml, 'item', type='drawable', name=k).text = '@drawable/' + base
    ET.indent(alias_xml)
    write_if_changed(root / 'res/values/alias_icons.xml',
                     ET.tostring(alias_xml, encoding='utf-8', xml_declaration=True))

    # Generate res/values/package_icons.xml pointing directly to base drawables.
    by_resource = defaultdict(list)
    for pkg in mapped:
        resource = pkg.lower().replace('.', '_')
        if re.fullmatch('[a-z][a-z0-9_]*', resource):
            by_resource[resource].append(pkg)
    fallbacks = ET.Element('resources')
    for resource, pkgs in sorted(by_resource.items()):
        if len(pkgs) != 1 or resource in refs:
            continue
        candidates = package_icons[pkgs[0]]
        if len(candidates) == 1:
            target = next(iter(candidates))
            ET.SubElement(fallbacks, 'item', type='drawable', name=resource).text = '@drawable/' + bases.get(target, target)
    ET.indent(fallbacks)
    write_if_changed(root / 'res/values/package_icons.xml',
                     ET.tostring(fallbacks, encoding='utf-8', xml_declaration=True))
    print(f'主包已生成 {len(alias_xml)} 个别名引用、{len(fallbacks)} 个包名资源别名')

    catalog_xml = ET.Element('resources')
    for k, name, section, pkgs, ref in icons:
        if not k.startswith('calendar_d'):
            ET.SubElement(catalog_xml, 'item', name=name, drawable=k)
    ET.indent(catalog_xml)
    drawable_bytes = ET.tostring(catalog_xml, encoding='utf-8', xml_declaration=True)
    write_if_changed(assets / 'drawable.xml', drawable_bytes)
    (root / 'res/xml').mkdir(exist_ok=True)
    write_if_changed(root / 'res/xml/appfilter.xml', (assets / 'appfilter.xml').read_bytes())
    write_if_changed(root / 'res/xml/drawable.xml', drawable_bytes)
    if use_smartisan:
        print(f'校验通过，{len(icons)} 枚自制，{len(mapped)} 个包名，{len(official)} 个原包名适配，{len(alternatives)} 个原版扩展映射')
    else:
        print(f'校验通过，{len(icons)} 枚自制，{len(mapped)} 个包名')

    # Refresh package-only.tsv.
    components = {component_package(c) for c in items}
    labels = {pkg: name for _, name, _, pkgs, _ in icons for pkg in pkgs.split()}
    inactive = read_tsv(assets / 'no-launcher.tsv')
    without_launcher = {p for p, name, version, kind in inactive if version and kind and labels.get(p) == name}
    require(len(inactive) == len(without_launcher) and without_launcher <= mapped - components, 'no-launcher.tsv 与当前映射冲突')
    write_if_changed(root / 'design/package-only.tsv',
                     ''.join(f'{pkg}\t{labels[pkg]}\n' for pkg in sorted(mapped - components - without_launcher)))

    # Validate illustrations.tsv early (before full APK build/sign).
    retired = set((root / 'tests/retired.sha256').read_text(encoding='utf-8').splitlines())
    illustrations = read_tsv(root / 'design/illustrations.tsv')
    drawn = {k for k, sheet, subject in illustrations if subject.strip()}
    require(len(drawn) == len(illustrations) and len(drawn) >= 1394, 'illustrations.tsv 无效')
    require(drawn <= names, f'illustrations.tsv 含目录外 ID: {sorted(drawn - names)[:5]}')
    dates = {'calendar_d' + str(d) for d in range(1, 32)}
    require(all(sources[k] == '吐司专绘' for k in drawn), '专绘来源标注不一致')
    require(all(sources[k] == '日期页' for k in dates), '日期页来源标注不一致')
    require('吐司系列' not in sources.values(), '来源表仍含旧标注 吐司系列')

    # Single-pass parallel scan of all base PNGs (header + MD5 + SHA-256).
    official_values = set(refs.values())
    def scan(key):
        data = (png / (key + '.png')).read_bytes()
        if not data.startswith(b'\x89PNG'):
            raise ValueError(f'非 PNG 文件: {key}')
        if use_smartisan and 's_' + hashlib.md5(data).hexdigest() in official_values:
            raise ValueError(f'吐司图与官方原图 MD5 重复: {key}')
        return key, hashlib.sha256(data).hexdigest()

    workers = min(os.cpu_count() or 4, 12)
    with ThreadPoolExecutor(workers) as pool:
        digests = list(pool.map(scan, sorted(names)))
    seen = set()
    for key, digest in digests:
        require(digest not in retired, f'命中已下架旧文字图: {key}')
        if key in drawn or key in dates:
            require(digest not in seen, f'存在完全重复的专绘/日期图: {key}')
            seen.add(digest)


if __name__ == '__main__':
    main()
