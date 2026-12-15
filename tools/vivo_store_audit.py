"""Compare public vivo H5 app recommendations with the current catalog."""
import argparse
import csv
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
API = 'https://h5-api.appstore.vivo.com.cn/recommend/app'


def main():
    parser = argparse.ArgumentParser(description='对照 vivo 官方 H5 应用推荐与吐司包名')
    parser.add_argument('--pages', type=int, default=3, choices=range(1, 11))
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    catalog = {}
    for line in (ROOT / 'assets/catalog.tsv').read_text().splitlines():
        key, name, category, packages, _ = line.split('\t')
        for package in packages.split():
            catalog.setdefault(package, []).append((key, name))
    rows = []
    seen = set()
    show_ids = []
    for page in range(1, args.pages + 1):
        params = urllib.parse.urlencode({
            'h5_websource': 'h5appstore',
            'pageIndex': page,
            'showIdList': ','.join(show_ids),
        })
        req = urllib.request.Request(API + '?' + params, data=b'', method='POST',
                                     headers={'User-Agent': 'Mozilla/5.0', 'Referer': 'https://h5.appstore.vivo.com.cn/'})
        try:
            with urllib.request.urlopen(req, timeout=15) as response:
                body = response.read(4_000_001)
            if len(body) > 4_000_000:
                raise ValueError('响应过大')
            data = json.loads(body)
            if not data.get('success') or not isinstance(data.get('data', {}).get('apps'), list):
                raise ValueError('接口返回格式变化')
        except (urllib.error.URLError, TimeoutError, ValueError) as exc:
            raise SystemExit(f'第 {page} 页读取失败，未输出不完整报告：{exc}')
        apps = data['data']['apps']
        if not apps:
            break
        for app in apps:
            pkg = app.get('package_name', '')
            if not pkg or pkg in seen:
                continue
            seen.add(pkg)
            app_id = app.get('id')
            if app_id is not None:
                show_ids.append(str(app_id))
            matches = catalog.get(pkg, [])
            rows.append([page, app.get('title_zh') or app.get('mainTitle') or '',
                         pkg, app.get('version_name', ''), app_id or '',
                         '已收录' if matches else '未收录',
                         ' '.join(key for key, _ in matches)])
        if not data['data'].get('hasNext'):
            break
    if not rows:
        raise SystemExit('接口未返回应用，未生成报告')
    with args.output.open('w', encoding='utf-8-sig', newline='') as output:
        writer = csv.writer(output)
        writer.writerow(['页码', '应用', '包名', '商店版本', '应用ID', '目录状态', '图标资源'])
        writer.writerows(rows)
    print(f'已核对 {len(rows)} 款，未收录 {sum(row[5] == "未收录" for row in rows)} 款，报告已保存')


if __name__ == '__main__':
    main()
