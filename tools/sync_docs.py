"""Refresh only the generated README block. Default to a read-only check."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
START = '<!-- toast:begin -->'
END = '<!-- toast:end -->'


def keys(path):
    return {line.split('\t')[0] for line in (ROOT / path).read_text().splitlines() if line}


def summary():
    manifest = ET.parse(ROOT / 'AndroidManifest.xml').getroot()
    ns = '{http://schemas.android.com/apk/res/android}'
    version = manifest.attrib[ns + 'versionName']
    code = manifest.attrib[ns + 'versionCode']
    icons = keys('assets/catalog.tsv')
    dates = sum(k.startswith('calendar_d') for k in icons)
    generic = sum(k.startswith('generic_') for k in icons)
    official = keys('design/smartisan.tsv')
    mapping = ET.parse(ROOT / 'assets/appfilter.xml')
    exact = {e.attrib['component'].split('{')[1].split('/')[0] for e in mapping.iter('item')}
    fallback = {e.attrib['name'] for e in mapping.iter('package')} - exact
    inactive = keys('assets/no-launcher.tsv')
    if not inactive <= fallback:
        raise SystemExit('无独立入口清单与当前映射冲突，请复核包名和版本。')
    if keys('design/package-only.tsv') != fallback - inactive:
        raise SystemExit('待核验清单已过期，请先运行 python3 tools/catalog.py')
    return version, f"""[主包 {version}](dist/toast-icon-pack-{version}.apk) · versionCode {code} · `{manifest.attrib['package']}`

图标库共 {len(icons)-dates:,} 枚，含 {generic:,} 枚通用图标。另有 {dates} 张动态日历日期页。锤子官方资源已核验 {len(official):,} 个包名。

映射覆盖 {len(exact | fallback):,} 个包名，其中 {len(exact):,} 个至少有一个启动组件，[另有 {len(inactive):,} 个在已核验版本中没有独立桌面入口](assets/no-launcher.tsv)，[剩余 {len(fallback - inactive):,} 个待核验](design/package-only.tsv)。"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true', help='更新 README 自动区')
    args = parser.parse_args()
    path = ROOT / 'README.md'
    original = path.read_text()
    if original.count(START) != 1 or original.count(END) != 1 or original.index(START) > original.index(END):
        raise SystemExit('README 自动区标记缺失、重复或顺序错误，请恢复后重试。')
    version, block = summary()
    updated = original.split(START)[0] + START + '\n' + block + '\n' + END + original.split(END)[1]
    if updated != original:
        if not args.write:
            raise SystemExit('README 数据已过期，请运行 python3 tools/sync_docs.py --write')
        path.write_text(updated)
    if f'## {version}' not in (ROOT / 'docs/HANDOFF.md').read_text().splitlines():
        message = f'请在 docs/HANDOFF.md 补充版本记录，标题为 ## {version}'
        if not args.write:
            raise SystemExit(message)
        print(message)
    print(f'README 与 {version} 资源统计一致')


if __name__ == '__main__':
    main()
