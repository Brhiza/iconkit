"""比对两套图标包的目录、包名、组件和别名。"""
import argparse
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
from common import component_package, parse_appfilter, read_tsv
from product import Product


def load(root, own, include_smartisan=True):
    assets = root / 'assets'
    catalog = {}
    for row in read_tsv(assets / 'catalog.tsv'):
        if len(row) != 5 or row[0] in catalog:
            raise ValueError('目录字段数量错误或 ID 重复')
        catalog[row[0]] = frozenset(row[3].split()) - own
    items, packages, _ = parse_appfilter(assets / 'appfilter.xml')
    entries = {}
    for target, drawable in items.items():
        pkg = component_package(target)
        if pkg in own and drawable == 'toast_self':
            continue
        entries[('item', target)] = drawable
    for target, drawable in packages.items():
        if target in own and drawable == 'toast_self':
            continue
        entries[('package', target)] = drawable
    aliases = {row[0]: (tuple(row[1:]) if include_smartisan else (row[1],))
               for row in read_tsv(assets / 'aliases.tsv')}
    no_launcher = {tuple(row) for row in read_tsv(assets / 'no-launcher.tsv')}
    return catalog, entries, aliases, no_launcher


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('peer', type=Path, help='另一套图标包的工作区')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    own = {'com.alice.toast'} | {ET.parse(d / 'AndroidManifest.xml').getroot().get('package') for d in (root, args.peer)}
    def _uses_smartisan_data(d):
        p = Product(d)
        return p.has_originals_data() and not p.has_custom_originals()

    both_smartisan = (
        _uses_smartisan_data(root) and _uses_smartisan_data(args.peer)
        if (root / 'pack.json').is_file() and (args.peer / 'pack.json').is_file()
        else True
    )
    left = load(root, own, include_smartisan=both_smartisan)
    right = load(args.peer, own, include_smartisan=both_smartisan)
    left += (dict(read_tsv(root / 'assets/launcher-labels.tsv')),)
    right += (dict(read_tsv(args.peer / 'assets/launcher-labels.tsv')),)
    shared_tables = [
        'design/oem-packages.tsv',
        'assets/search-aliases.tsv',
        'design/evidence/components-feedback.tsv',
        'design/evidence/components-oem.tsv',
        'design/evidence/components-historical.tsv',
        'design/evidence/manifests.tsv',
        'design/evidence/vivo-review.tsv',
    ]
    if both_smartisan:
        for file in (
            'design/smartisan.tsv',
            'design/smartisan-exclusions.tsv',
            'design/smartisan-preferences.tsv',
            'design/smartisan-firmware.tsv',
            'design/smartisan-library.tsv',
            'design/smartisan-roles.tsv',
            'design/smartisan-components.tsv',
            'design/smartisan-labels.tsv',
            'design/smartisan-apks.tsv',
            'design/smartisan-tables.tsv',
        ):
            if (root / file).is_file() or (args.peer / file).is_file():
                shared_tables.append(file)
    for file in shared_tables:
        if not (root / file).is_file() or not (args.peer / file).is_file() or read_tsv(root / file) != read_tsv(args.peer / file):
            raise ValueError('产品依据不一致 ' + file)
    left_series = (root / 'assets/series-icons.tsv').exists()
    right_series = (args.peer / 'assets/series-icons.tsv').exists()
    if left_series != right_series or (left_series and read_tsv(root / 'assets/series-icons.tsv') != read_tsv(args.peer / 'assets/series-icons.tsv')):
        raise ValueError('产品依据不一致 assets/series-icons.tsv')

    if both_smartisan:
        def originals(path):
            return {key: ref for key, _, _, _, ref in read_tsv(path / 'assets/catalog.tsv') if ref}

        if originals(root) != originals(args.peer):
            raise ValueError('产品锤子原图映射不一致')
    total = 0
    for name, a, b in zip(('目录与包名', '启动组件与包级映射', '别名', '无入口记录', '系统入口名称'), left, right):
        if isinstance(a, set):
            only_left = a - b
            only_right = b - a
            changed = set()
        else:
            only_left = a.keys() - b.keys()
            only_right = b.keys() - a.keys()
            changed = {k for k in a.keys() & b.keys() if a[k] != b[k]}
        print(f'{name}：本侧独有 {len(only_left)}，对侧独有 {len(only_right)}，内容不同 {len(changed)}')
        for label, values in [('本侧', only_left), ('对侧', only_right), ('不同', changed)]:
            for value in sorted(values)[:5]:
                print(' ', label, value)
        total += len(only_left) + len(only_right) + len(changed)
    return 1 if total else 0


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (OSError, ValueError, ET.ParseError) as error:
        print('比对失败：', error, file=sys.stderr)
        sys.exit(2)
