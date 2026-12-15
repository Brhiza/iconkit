"""核验方糖完成图及原版来源，发布前检查覆盖。"""
import argparse
import csv
import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--require-complete',action='store_true')
    a=p.parse_args()
    with (ROOT/'assets/catalog.tsv').open(encoding='utf8',newline='') as f:
        catalog={row[0] for row in csv.reader(f,delimiter='\t')}
    with (ROOT/'design/sugar-sources.tsv').open(encoding='utf8',newline='') as f:
        sources=list(csv.reader(f,delimiter='\t'))
    seen=set()
    for row in sources:
        if len(row)!=8:
            raise SystemExit('方糖来源记录字段数量不正确')
        ident,package,channel,url,app_id,version,reference_hash,image_hash=row
        if ident in seen or ident not in catalog:
            raise SystemExit('方糖来源 ID 重复或不在目录：'+ident)
        seen.add(ident)
        if not package or channel not in ('vivo','google_play','apkpure') or not url.startswith('https://') or len(reference_hash)!=64 or len(image_hash)!=64:
            raise SystemExit('方糖来源记录不完整：'+ident)
        path=ROOT/'res/drawable-nodpi'/f'{ident}.png'
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest()!=image_hash:
            raise SystemExit('方糖资源与来源记录不一致：'+ident)
    missing=catalog-seen
    print(f'方糖已核验 {len(seen)} 条，未完成 {len(missing)} 条')
    if a.require_complete and missing:
        raise SystemExit('方糖图标尚未覆盖完整目录，不能构建正式版。')


if __name__=='__main__':main()
