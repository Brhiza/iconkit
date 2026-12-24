"""Single source of truth for materializing full or sparse icon-pack staging metadata."""
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from common import component_package, read_tsv, read_tsv_data

CALENDAR_PAGES = frozenset(f'calendar_d{d}' for d in range(1, 32))


@dataclass(frozen=True)
class MaterializedPack:
    is_sparse: bool
    master_count: int
    available_ids: frozenset
    active_drawables: frozenset
    catalog_rows: list
    alias_rows: list
    no_launcher_rows: list
    launcher_labels_rows: list
    search_aliases_rows: list
    series_rows: list
    region_series_rows: list
    appfilter_bytes: bytes
    drawable_xml_bytes: bytes
    alias_icons_xml_bytes: bytes
    package_icons_xml_bytes: bytes
    compat_map: dict
    alias_map: dict
    active_package_only: list
    master_package_only: list
    official_variants: list
    official_preferred: dict
    smartisan_refs: frozenset
    emit_official_tables: bool = False


def _format_tsv(rows):
    return ('\n'.join('\t'.join(r) for r in rows) + ('\n' if rows else '')).encode('utf-8')


def _inject_self_catalog(master_catalog, product):
    out = []
    for row in master_catalog:
        if row[0] == 'toast_self':
            out.append([row[0], product.name, row[2], product.package, row[4] if len(row) > 4 else ''])
        else:
            pkgs = [p for p in row[3].split() if p and p != product.package]
            new_row = list(row)
            if len(new_row) >= 4:
                new_row[3] = ' '.join(pkgs)
            out.append(new_row)
    return out


def _build_appfilter_root(src_root, product, active_drawables, calendars_ready):
    root = ET.Element('resources')
    self_comp = f'ComponentInfo{{{product.package}/com.alice.toast.MainActivity}}'
    seen_items = set()
    seen_pkgs = set()
    for node in src_root:
        if node.tag == 'item':
            comp = node.get('component', '')
            drawable = node.get('drawable', '')
            if comp == self_comp:
                continue
            if drawable in active_drawables:
                ET.SubElement(root, 'item', component=comp, drawable=drawable)
                seen_items.add(comp)
        elif node.tag == 'package':
            name = node.get('name', '')
            drawable = node.get('drawable', '')
            if name == product.package:
                continue
            if drawable in active_drawables:
                ET.SubElement(root, 'package', name=name, drawable=drawable)
                seen_pkgs.add(name)
        elif node.tag == 'calendar':
            if calendars_ready:
                ET.SubElement(root, 'calendar', dict(node.attrib))
        else:
            child = ET.Element(node.tag, dict(node.attrib))
            child.text = node.text
            root.append(child)
    ET.SubElement(root, 'item', component=self_comp, drawable='toast_self')
    ET.SubElement(root, 'package', name=product.package, drawable='toast_self')
    ET.indent(root)
    return root


def _parse_nodes(xml_root):
    items, packages = {}, {}
    for node in xml_root:
        if node.tag == 'item':
            items[node.get('component')] = node.get('drawable')
        elif node.tag == 'package':
            packages[node.get('name')] = node.get('drawable')
    return items, packages


def materialize(root, product, require_complete=False):
    root = Path(root)
    assets = root / 'assets'
    master_catalog = read_tsv(assets / 'catalog.tsv')
    master_names = {r[0] for r in master_catalog}
    if len(master_names) != len(master_catalog):
        raise ValueError('catalog.tsv 含重复 ID')

    png_dir = root / 'res/drawable-nodpi'
    available = set(p.stem for p in png_dir.glob('*.png')) if png_dir.is_dir() else set()
    if 'toast_self' not in available:
        if (root / 'res/mipmap-xxhdpi/ic_launcher.png').is_file():
            available.add('toast_self')
        else:
            raise ValueError('res/drawable-nodpi 缺少 toast_self.png')
    available = frozenset(available)
    extra = sorted(available - master_names)
    if extra:
        raise ValueError(f'res/drawable-nodpi 含目录外图标：{extra[:5]}')

    is_sparse = available != master_names
    if (product.base or require_complete) and is_sparse:
        missing = len(master_names - available)
        raise ValueError(f'正式构建/主包要求全目录定稿，当前缺少 {missing} 枚图标')

    use_custom_originals = product.has_custom_originals()
    use_originals = product.has_originals_data()
    custom_catalog_refs, custom_variants, custom_preferred = {}, [], {}
    if use_custom_originals:
        from custom_originals import load_custom_originals
        custom_catalog_refs, custom_variants, custom_preferred, _ = load_custom_originals(root)
    injected_catalog = _inject_self_catalog(master_catalog, product)
    catalog_rows = []
    for row in injected_catalog:
        if row[0] in available:
            if use_custom_originals:
                ref = custom_catalog_refs.get(row[0], '')
            elif use_originals and len(row) > 4:
                ref = row[4]
            else:
                ref = ''
            catalog_rows.append([row[0], row[1], row[2], row[3], ref])

    master_aliases = read_tsv(assets / 'aliases.tsv')
    alias_rows = []
    alias_map = {}
    for row in master_aliases:
        alias_id, base = row[0], row[1]
        if base in available:
            if use_custom_originals:
                ref = custom_catalog_refs.get(base, '')
            elif use_originals and len(row) > 2:
                ref = row[2]
            else:
                ref = ''
            alias_rows.append([alias_id, base, ref])
            alias_map[alias_id] = base

    active_drawables = available | frozenset(alias_map)
    calendars_ready = CALENDAR_PAGES <= available

    src_af_root = ET.parse(assets / 'appfilter.xml').getroot()
    af_root = _build_appfilter_root(src_af_root, product, active_drawables, calendars_ready)
    appfilter_bytes = ET.tostring(af_root, encoding='utf-8', xml_declaration=True)

    active_items, active_packages = _parse_nodes(af_root)
    master_items, master_packages = _parse_nodes(src_af_root)

    active_mapped = set()
    active_exact = set()
    package_icons = defaultdict(set)
    for comp, key in active_items.items():
        pkg = component_package(comp)
        active_mapped.add(pkg)
        active_exact.add(pkg)
        package_icons[pkg].add(key)
    for pkg, key in active_packages.items():
        active_mapped.add(pkg)
        package_icons[pkg].add(key)

    master_mapped = set()
    master_exact = set()
    for comp in master_items:
        pkg = component_package(comp)
        master_mapped.add(pkg)
        master_exact.add(pkg)
    for pkg in master_packages:
        master_mapped.add(pkg)

    inactive_all = read_tsv(assets / 'no-launcher.tsv')
    inactive_pkgs = {r[0] for r in inactive_all}
    no_launcher_rows = [r for r in inactive_all if r[0] in (active_mapped - active_exact)]

    labels_all = {pkg: name for _, name, _, pkgs, *_ in injected_catalog for pkg in pkgs.split()}
    active_package_only = [
        f'{pkg}\t{labels_all[pkg]}' for pkg in sorted(active_mapped - active_exact - inactive_pkgs)
        if pkg in labels_all
    ]
    master_package_only = [
        f'{pkg}\t{labels_all[pkg]}' for pkg in sorted(master_mapped - master_exact - inactive_pkgs)
        if pkg in labels_all
    ]

    launcher_labels_rows = [r for r in read_tsv(assets / 'launcher-labels.tsv') if r[0] in available]
    search_aliases_rows = [r for r in read_tsv(assets / 'search-aliases.tsv') if r[0] in available]

    series_rows = []
    series_path = assets / 'series-icons.tsv'
    series_dir = assets / 'series'
    if series_path.is_file():
        series_seen = set()
        series_targets = set()
        for row in read_tsv(series_path):
            if len(row) != 4:
                raise ValueError(f'series-icons.tsv 列数无效: {row}')
            sid_icon, series_id, series_name, target_id = row
            if sid_icon not in master_names or sid_icon in series_seen:
                raise ValueError(f'series-icons.tsv 图标无效或重复: {sid_icon}')
            if not series_id or not series_name or target_id != f'series_{sid_icon}':
                raise ValueError(f'series-icons.tsv 系列定义无效: {row}')
            series_seen.add(sid_icon)
            series_targets.add(target_id)
            if sid_icon in available and (series_dir / f'{target_id}.png').is_file():
                series_rows.append(row)
        if series_dir.is_dir():
            actual_series = {p.stem for p in series_dir.glob('*.png')}
            extra_series = sorted(actual_series - series_targets)
            if extra_series:
                raise ValueError(f'assets/series 存在未登记 PNG：{extra_series[:5]}')
            if (product.base or require_complete) and actual_series != series_targets:
                missing_series = sorted(series_targets - actual_series)
                raise ValueError(f'正式构建/主包缺少系列图标 PNG：{missing_series[:5]}')

    region_series_rows = []
    region_path = assets / 'region-series.tsv'
    if region_path.is_file():
        region_seen = set()
        for row in read_tsv_data(region_path):
            if len(row) != 4:
                raise ValueError(f'region-series.tsv 列数无效: {row}')
            r_pkg, r_base, r_badge, r_label = (c.strip() for c in row)
            if not r_pkg or not r_base or not r_badge or not r_label:
                raise ValueError(f'region-series.tsv 含空字段: {row}')
            if r_base not in master_names:
                raise ValueError(f'region-series.tsv 基准图标不存在: {r_base}')
            if r_pkg in region_seen:
                raise ValueError(f'region-series.tsv 包名重复: {r_pkg}')
            region_seen.add(r_pkg)
            if r_base in available:
                region_series_rows.append([r_pkg, r_base, r_badge, r_label])

    # Generate drawable.xml (exclude dynamic calendar pages)
    drawable_xml = ET.Element('resources')
    for row in catalog_rows:
        if not row[0].startswith('calendar_d'):
            ET.SubElement(drawable_xml, 'item', name=row[1], drawable=row[0])
    ET.indent(drawable_xml)
    drawable_xml_bytes = ET.tostring(drawable_xml, encoding='utf-8', xml_declaration=True)

    # Generate alias_icons.xml (single-hop resource aliases)
    alias_xml = ET.Element('resources')
    for alias_id, base in sorted(alias_map.items()):
        ET.SubElement(alias_xml, 'item', type='drawable', name=alias_id).text = '@drawable/' + base
    ET.indent(alias_xml)
    alias_icons_xml_bytes = ET.tostring(alias_xml, encoding='utf-8', xml_declaration=True)

    # Generate package_icons.xml (unambiguous single-icon packages)
    by_resource = defaultdict(list)
    for pkg in active_mapped:
        res_name = pkg.lower().replace('.', '_')
        if re.fullmatch('[a-z][a-z0-9_]*', res_name):
            by_resource[res_name].append(pkg)
    compat_map = {}
    pkg_xml = ET.Element('resources')
    for res_name, pkgs in sorted(by_resource.items()):
        if len(pkgs) != 1 or res_name in active_drawables:
            continue
        candidates = package_icons[pkgs[0]]
        if len(candidates) == 1:
            target = next(iter(candidates))
            resolved = alias_map.get(target, target)
            compat_map[res_name] = resolved
            ET.SubElement(pkg_xml, 'item', type='drawable', name=res_name).text = '@drawable/' + resolved
    ET.indent(pkg_xml)
    package_icons_xml_bytes = ET.tostring(pkg_xml, encoding='utf-8', xml_declaration=True)

    # Smartisan or per-pack custom originals subset
    official_variants = []
    official_preferred = {}
    smartisan_refs = frozenset()
    if use_custom_originals:
        official_variants = [tuple(v) for v in custom_variants]
        for k, ref in custom_preferred.items():
            if k in active_drawables:
                official_preferred[k] = ref
        refs = {r[4] for r in catalog_rows if r[4]}
        refs.update(r[2] for r in alias_rows if r[2])
        refs.update(v[4] for v in official_variants)
        refs.update(official_preferred.values())
        smartisan_refs = frozenset(refs)
    elif use_originals:
        from official import library as official_library
        from oem import inventory as oem_inventory
        _, _, all_variants = oem_inventory(root)
        _, all_preferred, _ = official_library(root)

        active_alias_keys = set(alias_map)
        # Keep archive/manual variants (not tied to an inactive toast drawable) plus variants of active aliases/drawables.
        archive_pkgs = {
            r[0] for r in read_tsv(root / 'design/smartisan-library.tsv')
            if r[4] in ('*', '=', '-')
        } if (root / 'design/smartisan-library.tsv').is_file() else set()
        preferred_by_pkg_ref = {
            (k.split('/', 1)[0], ref)
            for k, ref in all_preferred.items()
            if '/' in k and not k.startswith('ComponentInfo{') and not k.endswith('/')
            and k.split('/', 1)[1] in active_drawables
        }
        for v in all_variants:
            vid, _, _, vpkgs, vref, *_ = v
            if vid in active_alias_keys or vid in active_drawables or (vid.startswith('official_') and any(p in archive_pkgs for p in vpkgs.split())):
                official_variants.append(tuple(v))
            elif vid.startswith('official_'):
                # Supplement variant replacing an existing catalog target: keep only if that target is active.
                if any((p, vref) in preferred_by_pkg_ref for p in vpkgs.split()):
                    official_variants.append(tuple(v))
        # Deduplicate while preserving order
        dedup_variants = []
        seen_v = set()
        for v in official_variants:
            if v[0] not in seen_v:
                seen_v.add(v[0])
                dedup_variants.append(v)
        official_variants = dedup_variants

        for k, ref in all_preferred.items():
            if k.startswith('ComponentInfo{') or k.endswith('/'):
                official_preferred[k] = ref
            elif '/' in k:
                _, target = k.split('/', 1)
                if target in active_drawables:
                    official_preferred[k] = ref
            elif k in active_drawables:
                official_preferred[k] = ref

        refs = {r[4] for r in catalog_rows if r[4]}
        refs.update(r[2] for r in alias_rows if r[2])
        refs.update(v[4] for v in official_variants)
        refs.update(official_preferred.values())
        smartisan_refs = frozenset(refs)

    return MaterializedPack(
        is_sparse=is_sparse,
        master_count=len(master_names),
        available_ids=available,
        active_drawables=active_drawables,
        catalog_rows=catalog_rows,
        alias_rows=alias_rows,
        no_launcher_rows=no_launcher_rows,
        launcher_labels_rows=launcher_labels_rows,
        search_aliases_rows=search_aliases_rows,
        series_rows=series_rows,
        region_series_rows=region_series_rows,
        appfilter_bytes=appfilter_bytes,
        drawable_xml_bytes=drawable_xml_bytes,
        alias_icons_xml_bytes=alias_icons_xml_bytes,
        package_icons_xml_bytes=package_icons_xml_bytes,
        compat_map=compat_map,
        alias_map=alias_map,
        active_package_only=active_package_only,
        master_package_only=master_package_only,
        official_variants=official_variants,
        official_preferred=official_preferred,
        smartisan_refs=smartisan_refs,
        emit_official_tables=bool(product.smartisan),
    )


def write_staged_assets(mat, assets_dir):
    assets_dir = Path(assets_dir)
    (assets_dir / 'catalog.tsv').write_bytes(_format_tsv(mat.catalog_rows))
    (assets_dir / 'aliases.tsv').write_bytes(_format_tsv(mat.alias_rows))
    (assets_dir / 'appfilter.xml').write_bytes(mat.appfilter_bytes)
    (assets_dir / 'drawable.xml').write_bytes(mat.drawable_xml_bytes)
    (assets_dir / 'launcher-labels.tsv').write_bytes(_format_tsv(mat.launcher_labels_rows))
    (assets_dir / 'no-launcher.tsv').write_bytes(_format_tsv(mat.no_launcher_rows))
    (assets_dir / 'search-aliases.tsv').write_bytes(_format_tsv(mat.search_aliases_rows))
    if mat.series_rows:
        (assets_dir / 'series-icons.tsv').write_bytes(_format_tsv(mat.series_rows))
    if mat.region_series_rows:
        (assets_dir / 'region-series.tsv').write_bytes(_format_tsv(mat.region_series_rows))
    if mat.emit_official_tables or mat.official_variants or mat.official_preferred or mat.smartisan_refs:
        (assets_dir / 'official-variants.tsv').write_bytes(_format_tsv(mat.official_variants))
        (assets_dir / 'official-preferred.tsv').write_bytes(
            ''.join(f'{k}\t{v}\n' for k, v in sorted(mat.official_preferred.items())).encode('utf-8')
        )
