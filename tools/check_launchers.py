"""Read Android query-activities --components output on stdin. Print only known gaps."""
from collections import defaultdict
from pathlib import Path
import json
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def normalize(value):
    pkg, cls = value.split('/')
    return pkg, pkg + cls if cls.startswith('.') else cls


def feedback_entries(path):
    """Only package/class are input. Never trust reported status or drawable names."""
    try:
        with Path(path).open('rb') as f:
            raw = f.read(4194305)
        if len(raw) > 4194304:
            raise ValueError()
        rows = json.loads(raw)['入口']
        if not isinstance(rows, list) or not rows:
            raise ValueError()
        result = []
        for row in rows:
            pkg, cls = row['包名'], row['启动类']
            if not re.fullmatch(r'[\w.]+', pkg) or not re.fullmatch(r'[\w.$]+', cls):
                raise ValueError()
            result.append(pkg + '/' + cls)
        return result
    except (ValueError, KeyError, OSError, TypeError, RecursionError):
        raise SystemExit('无法读取反馈，请选择完整的吐司反馈 JSON 文件（上限 4 MB）。')


def candidates(lines, source='device-launcher'):
    rules = ET.parse(ROOT / 'assets/appfilter.xml')
    exact = set()
    icons = defaultdict(set)
    for item in rules.iter('item'):
        entry = normalize(item.attrib['component'][14:-1])
        exact.add(entry)
        icons[entry[0]].add(item.attrib['drawable'])
    for item in rules.iter('package'):
        icons[item.attrib['name']].add(item.attrib['drawable'])
    visible = {normalize(line.strip()) for line in lines
               if re.fullmatch(r'[\w.]+/[\w.$]+', line.strip())}
    if not visible:
        raise SystemExit('未读到启动入口，请检查设备连接和 query-activities 输出。')
    found = review = 0
    for pkg, cls in sorted(visible - exact):
        if pkg not in icons:
            continue
        if len(icons[pkg]) != 1:
            review += 1
            continue
        found += 1
        print(next(iter(icons[pkg])), pkg, cls, source, sep='\t')
    print(f'可见入口 {len(visible)}，已有精确映射 {len(visible & exact)}，'
          f'单图候选 {found}，多图需人工核对 {review}，'
          f'未知包入口 {len(visible - exact)-found-review}', file=sys.stderr)


if __name__ == '__main__':
    if len(sys.argv) == 1:
        candidates(sys.stdin)
    elif len(sys.argv) == 3 and sys.argv[1] == '--feedback':
        candidates(feedback_entries(sys.argv[2]), 'feedback-review')
    else:
        raise SystemExit('用法：python3 tools/check_launchers.py [--feedback 反馈文件.json]')
