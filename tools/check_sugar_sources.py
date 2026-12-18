"""核验方糖完成图及原版来源，发布前检查覆盖。"""
import argparse
import csv
import hashlib
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--require-complete',action='store_true')
    a=p.parse_args()
    with (ROOT/'assets/catalog.tsv').open(encoding='utf8',newline='') as f:
        catalog={row[0]:row for row in csv.reader(f,delimiter='\t')}
    with (ROOT/'design/sugar-sources.tsv').open(encoding='utf8',newline='') as f:
        sources=list(csv.reader(f,delimiter='\t'))
    evidence = ROOT/'design/components-feedback-20261216.tsv'
    feedback_pairs = set()
    if evidence.exists():
        with evidence.open(encoding='utf8') as stream:
            feedback_pairs = {(r[0], r[1]) for r in csv.reader(stream, delimiter='\t') if len(r) >= 3 and r[2]}
    approved = ROOT/'design/legacy-designs.tsv'
    legacy_hashes = dict(csv.reader(approved.read_text().splitlines(), delimiter='\t')) if approved.exists() else {}
    legacy_count = 0
    seen=set()
    for row in sources:
        if len(row)!=8:
            raise SystemExit('方糖来源记录字段数量不正确')
        ident,package,channel,url,app_id,version,reference_hash,image_hash=row
        if ident in seen or ident not in catalog:
            raise SystemExit('方糖来源 ID 重复或不在目录：'+ident)
        seen.add(ident)
        concept=(channel=='original_concept' and (ident.startswith('generic_') or re.fullmatch(r'calendar_d(?:[1-9]|[12][0-9]|3[01])',ident)) and package=='-' and url=='-'
                 and len(catalog[ident])>3 and not catalog[ident][3].strip())
        if channel=='original_concept' and not concept:
            raise SystemExit('原创概念来源只能用于无包名的通用物件或日期页：'+ident)
        legacy = channel == 'legacy_design_unverified'
        if legacy:
            if (package != '-' or url != '-' or app_id or version or legacy_hashes.get(ident) != reference_hash
                    or not re.fullmatch('[0-9a-f]{64}', reference_hash)):
                raise SystemExit('历史独立设计缺少已登记依据或混入原标信息：'+ident)
            legacy_count += 1
        feedback = channel == 'feedback_icon'
        if feedback and (url != '-' or (ident, package) not in feedback_pairs
                         or package not in catalog[ident][3].split()
                         or not re.fullmatch('[0-9a-f]{64}', reference_hash)):
            raise SystemExit('缺少反馈入口依据或参考摘要：'+ident)
        if (not concept and not legacy and not feedback and (not package or not channel or not url.startswith('https://'))) or len(reference_hash)!=64 or len(image_hash)!=64:
            raise SystemExit('方糖来源记录不完整：'+ident)
        path=ROOT/'res/drawable-nodpi'/f'{ident}.png'
        if ident == 'toast_self':
            path=ROOT/'res/mipmap-xxhdpi/ic_launcher.png'
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest()!=image_hash:
            raise SystemExit('方糖资源与来源记录不一致：'+ident)
    missing=set(catalog)-seen
    print(f'方糖已校验 {len(seen)} 条，其中独立设计未核原标 {legacy_count} 条，未完成 {len(missing)} 条')
    if a.require_complete and missing:
        raise SystemExit('方糖图标尚未覆盖完整目录，不能构建正式版。')


if __name__=='__main__':main()
