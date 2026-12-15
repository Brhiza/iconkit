"""Compare visible launcher entries with Toast mappings on one selected ADB device."""
import argparse
import csv
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ADB = Path.home() / 'Library/Android/sdk/platform-tools/adb'


def main():
    parser = argparse.ArgumentParser(description='批量核对设备桌面入口与吐司映射')
    parser.add_argument('--serial', required=True, help='adb devices 中的设备序列号')
    parser.add_argument('--output', type=Path, required=True, help='报告输出路径，建议放在项目外')
    args = parser.parse_args()
    proc = subprocess.run(
        [str(ADB), '-s', args.serial, 'shell', 'cmd', 'package', 'query-activities',
         '--brief', '--components', '--user', '0', '-a', 'android.intent.action.MAIN',
         '-c', 'android.intent.category.LAUNCHER'],
        text=True, capture_output=True, timeout=30,
    )
    if proc.returncode:
        raise SystemExit('无法读取设备入口，请检查连接和授权：' + proc.stderr.strip())
    entries = set()
    for line in proc.stdout.splitlines():
        match = re.fullmatch(r'([\w.]+)/([\w.$]+)', line.strip())
        if match:
            pkg, cls = match.groups()
            entries.add((pkg, pkg + cls if cls.startswith('.') else cls))
    if not entries:
        raise SystemExit('未读取到桌面入口，请确认设备和用户空间。')

    root = ET.parse(ROOT / 'assets/appfilter.xml').getroot()
    exact = {}
    icons = defaultdict(set)
    for item in root.iter('item'):
        component = item.attrib['component'][14:-1]
        pkg, cls = component.split('/')
        cls = pkg + cls if cls.startswith('.') else cls
        exact[(pkg, cls)] = item.attrib['drawable']
        icons[pkg].add(item.attrib['drawable'])
    for item in root.iter('package'):
        icons[item.attrib['name']].add(item.attrib['drawable'])

    counts = defaultdict(int)
    with args.output.open('w', encoding='utf-8-sig', newline='') as output:
        writer = csv.writer(output)
        writer.writerow(['包名', '启动类', '匹配状态', '候选图标'])
        for pkg, cls in sorted(entries):
            if (pkg, cls) in exact:
                status, image = '精确匹配', exact[(pkg, cls)]
            elif len(icons[pkg]) == 1:
                status, image = '缺少入口', next(iter(icons[pkg]))
            elif icons[pkg]:
                status, image = '多图待核对', ' '.join(sorted(icons[pkg]))
            else:
                status, image = '未收录', ''
            writer.writerow([pkg, cls, status, image])
            counts[status] += 1
    print('已保存', len(entries), '个入口', '，'.join(f'{k} {v}' for k, v in counts.items()))


if __name__ == '__main__':
    main()
