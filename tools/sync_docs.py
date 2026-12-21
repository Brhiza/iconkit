"""Refresh only the generated README block. Default to a read-only check."""
import argparse
import sys
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'framework'))
from product import Product
START = '<!-- toast:begin -->'
END = '<!-- toast:end -->'


def keys(path):
    return {line.split('\t')[0] for line in (ROOT / path).read_text(encoding='utf-8').splitlines() if line}


def summary():
    product = Product(ROOT)
    version = product.version
    icons = keys('assets/catalog.tsv')
    dates = sum(k.startswith('calendar_d') for k in icons)
    mapping = ET.parse(ROOT / 'assets/appfilter.xml')
    exact = {e.attrib['component'].split('{')[1].split('/')[0] for e in mapping.iter('item')}
    fallback = {e.attrib['name'] for e in mapping.iter('package')} - exact
    inactive = keys('assets/no-launcher.tsv')
    if not inactive <= fallback:
        raise SystemExit('无独立入口清单与当前映射冲突，请复核包名和版本。')
    if not product.base:
        finished = keys(f'design/{product.style}-sources.tsv')
        if not finished <= icons:
            raise SystemExit('来源表包含目录外图标')
        pending = icons - finished
        if not pending:
            return version, f'{version} · {len(icons)-dates:,} 枚图标 · {len(exact | fallback):,} 个包名'
        finished_dates = sum(k.startswith('calendar_d') for k in finished)
        if product.on_demand:
            alias_map = {}
            for line in (ROOT / 'assets/aliases.tsv').read_text(encoding='utf-8').splitlines():
                if line:
                    parts = line.split('\t')
                    if len(parts) >= 2:
                        alias_map[parts[0]] = parts[1]
            active_drawables = finished | {a for a, base in alias_map.items() if base in finished}
            active_exact = {e.attrib['component'].split('{')[1].split('/')[0] for e in mapping.iter('item') if e.attrib.get('drawable') in active_drawables}
            active_fallback = {e.attrib['name'] for e in mapping.iter('package') if e.attrib.get('drawable') in active_drawables}
            core_path = ROOT / 'design/core-apps.tsv'
            t1_ids = [line.split('\t')[0] for line in core_path.read_text(encoding='utf-8').splitlines() if line and line.split('\t')[1] == 'T1'] if core_path.is_file() else []
            t1_part = f'（常用 T1 {sum(1 for cid in t1_ids if cid in finished)}/{len(t1_ids)}）' if t1_ids else ''
            return version, (f'{version} · 已适配 {len(finished)-finished_dates:,} 枚图标{t1_part}'
                             f' · 覆盖 {len(active_exact | active_fallback):,} 个包名 · 邮件按需适配')
        return version, (f'{version} · {len(finished)-finished_dates:,} / {len(icons)-dates:,} 枚图标'
                         f' · 日期页 {finished_dates} / {dates} · {len(exact | fallback):,} 个目标包名')
    url = f'https://github.com/Brhiza/tusi-icons/releases/tag/toast-v{version}'
    return version, f'[下载 {version}]({url}) · {len(icons)-dates:,} 枚图标 · {len(exact | fallback):,} 个包名'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true', help='更新 README 自动区')
    args = parser.parse_args()
    path = ROOT / 'README.md'
    original = path.read_text(encoding='utf-8')
    if original.count(START) != 1 or original.count(END) != 1 or original.index(START) > original.index(END):
        raise SystemExit('README 自动区标记缺失、重复或顺序错误，请恢复后重试。')
    version, block = summary()
    updated = original.split(START)[0] + START + '\n' + block + '\n' + END + original.split(END)[1]
    if updated != original:
        if not args.write:
            raise SystemExit('README 数据已过期，请运行 python3 tools/sync_docs.py --write')
        path.write_text(updated, encoding='utf-8')
    print(f'README 与 {version} 资源统计一致')


if __name__ == '__main__':
    main()
