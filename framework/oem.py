"""Audit explicitly listed OEM packages and expose distinct official channel icons."""
import argparse
import csv
from pathlib import Path
from xml.etree import ElementTree as ET

if __package__:
    from .common import COMPONENT_RE, component_package
else:
    from common import COMPONENT_RE, component_package

ROOT = Path(__file__).resolve().parents[1]


def rows(path):
    with path.open(encoding='utf-8', newline='') as f:
        return list(csv.reader(f, delimiter='\t'))


def use_smartisan(root):
    if (root/'pack.json').is_file():
        if __package__:
            from .product import Product
        else:
            from product import Product
        return Product(root).has_originals_data()
    return (root / 'design/smartisan-preferences.tsv').is_file()


def inventory(root):
    assets = root/'assets'
    catalog = {row[0]:row for row in rows(assets/'catalog.tsv')}
    aliases = {k:(base,ref) for k,base,ref in rows(assets/'aliases.tsv')}
    smartisan = use_smartisan(root)
    use_custom = False
    custom_refs = {}
    custom_variants = []
    if (root / 'pack.json').is_file():
        if __package__:
            from .product import Product
        else:
            from product import Product
        use_custom = Product(root).has_custom_originals()
    extra, preferred = [], {}
    if use_custom:
        if __package__:
            from .custom_originals import load_custom_originals
        else:
            from custom_originals import load_custom_originals
        custom_refs, custom_variants, _, _ = load_custom_originals(root)
    elif smartisan and (root / 'design/smartisan-library.tsv').exists():
        if __package__:
            from .official import library
        else:
            from official import library
        extra, preferred, _ = library(root)
    data = {}
    targets = {}
    for node in ET.parse(assets / 'appfilter.xml').getroot():
        if node.tag not in ('item', 'package'):
            continue
        key = node.attrib['drawable']
        component = node.get('component')
        pkg = node.get('name') or component_package(component)
        targets.setdefault(key, set()).add(pkg)
        if use_custom:
            base = aliases[key][0] if key in aliases else key
            ref = custom_refs.get(base, '')
        else:
            base, ref = aliases[key] if key in aliases else (key, catalog[key][-1])
            ref = preferred.get(pkg + '/' + key, preferred.get(key, ref)) if smartisan else ''
        data.setdefault(pkg, {}).setdefault((base, ref), set())
        if component:
            data[pkg][base, ref].add(COMPONENT_RE.fullmatch(component)[2])
    if use_custom:
        return catalog, data, custom_variants
    if not smartisan:
        return catalog, data, []
    system = {k for k,ref,src,sha in rows(root/'design/smartisan-preferences.tsv') if sha}
    variants = []
    for key,(base,ref) in aliases.items():
        _,name,category,_,primary = catalog[base]
        if ref and ref != primary:
            variants.append((key,name+' · 系统版' if key in system else name+' · 其他版本',
                             category,' '.join(sorted(targets[key])),ref))
    return catalog,data,variants+extra


def write_variants(root, path):
    with path.open('w', encoding='utf-8', newline='') as out:
        csv.writer(out, delimiter='\t',lineterminator='\n').writerows(inventory(root)[2])


def audit(root, report=None):
    catalog,data,_ = inventory(root)
    tracked = {}
    details = []
    covered = set()
    unlisted = set()
    for brand,pkg in rows(root/'design/oem-packages.tsv'):
        if not brand or pkg in tracked or pkg not in data:
            raise ValueError(f'厂商清单包名重复或未适配 {pkg}')
        tracked[pkg] = brand
        for (base,ref),activities in sorted(data[pkg].items()):
            if ref:
                covered.add(pkg)
            details.append([brand,pkg,catalog[base][1],base,len(activities),ref or '未收录',
                            '多入口需区分' if len(data[pkg])>1 else ''])
    # Report candidates only. A package prefix never assigns an icon.
    prefixes = {pkg.rsplit('.',1)[0]+'.' for pkg in tracked if pkg.count('.')==2}
    for pkg in data.keys()-tracked.keys():
        if pkg.startswith(tuple(prefixes)):
            unlisted.add(pkg)
    if report:
        with report.open('w',encoding='utf-8-sig',newline='') as out:
            writer=csv.writer(out)
            writer.writerow(['厂商','包名','图标','稳定 ID','精确入口数','锤子原图','备注'])
            writer.writerows(details)
            for pkg in sorted(unlisted):
                writer.writerow(['待核对',pkg,'','','','','仅前缀相同，未纳入统计'])
    if use_smartisan(root):
        print(f'厂商清单 {len(tracked)} 个包名，{len(covered)} 个至少一个用途有锤子原图，{len(unlisted)} 个同前缀候选')
    else:
        print(f'厂商清单 {len(tracked)} 个包名，{len(unlisted)} 个同前缀候选')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--csv',type=Path,help='保存厂商适配与原版覆盖明细')
    args=parser.parse_args()
    audit(ROOT,args.csv)
