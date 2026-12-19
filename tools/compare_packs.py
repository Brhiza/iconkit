"""比对两套图标包的目录、包名、组件和别名。"""
import argparse
import csv
import sys
import xml.etree.ElementTree as ET
from pathlib import Path




def table(path):
    with path.open(encoding='utf8', newline='') as source:
        return list(csv.reader(source, delimiter='\t'))


def load(root, own):
    assets=root/'assets'
    catalog={}
    for row in table(assets/'catalog.tsv'):
        if len(row)!=5 or row[0] in catalog:
            raise ValueError('目录字段数量错误或 ID 重复')
        catalog[row[0]]=frozenset(row[3].split())-own
    entries={}
    for node in ET.parse(assets/'appfilter.xml').getroot():
        if node.tag == 'item':
            target=node.get('component','')
            if not target.startswith('ComponentInfo{') or '/' not in target:
                raise ValueError('组件格式错误')
            pkg=target[14:].split('/')[0]
        elif node.tag=='package':
            target=node.get('name','');pkg=target
        else:
            continue
        if pkg in own and node.get('drawable')=='toast_self':continue
        if not target or not node.get('drawable'):
            raise ValueError('映射缺少字段')
        k=(node.tag,target)
        if k in entries and entries[k]!=node.get('drawable'):
            raise ValueError('映射冲突：'+target)
        entries[k]=node.get('drawable')
    aliases={row[0]:tuple(row[1:]) for row in table(assets/'aliases.tsv')}
    no_launcher={tuple(row) for row in table(assets/'no-launcher.tsv')}
    return catalog,entries,aliases,no_launcher


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('peer',type=Path,help='另一套图标包的工作区')
    args=parser.parse_args()
    root=Path(__file__).resolve().parents[1]
    own={'com.alice.toast'} | {ET.parse(d/'AndroidManifest.xml').getroot().get('package') for d in (root,args.peer)}
    left=load(root,own);right=load(args.peer,own)
    left += (dict(table(root/'assets/launcher-labels.tsv')),)
    right += (dict(table(args.peer/'assets/launcher-labels.tsv')),)
    for file in ('design/oem-packages.tsv','design/smartisan-preferences.tsv','design/smartisan-firmware.tsv','design/smartisan-library.tsv','design/smartisan-roles.tsv','design/smartisan-components.tsv','design/smartisan-labels.tsv','design/smartisan-apks.tsv','design/smartisan-tables.tsv'):
        if table(root/file)!=table(args.peer/file):
            raise ValueError('产品依据不一致 '+file)
    def originals(path):
        return {key:ref for key,_,_,_,ref in table(path/'assets/catalog.tsv') if ref}
    if originals(root)!=originals(args.peer):
        raise ValueError('产品锤子原图映射不一致')
    total=0
    for name,a,b in zip(('目录与包名','启动组件与包级映射','别名','无入口记录','系统入口名称'),left,right):
        if isinstance(a,set):
            only_left=a-b;only_right=b-a;changed=set()
        else:
            only_left=a.keys()-b.keys();only_right=b.keys()-a.keys()
            changed={k for k in a.keys() & b.keys() if a[k]!=b[k]}
        print(f'{name}：本侧独有 {len(only_left)}，对侧独有 {len(only_right)}，内容不同 {len(changed)}')
        for label,values in [('本侧',only_left),('对侧',only_right),('不同',changed)]:
            for value in sorted(values)[:5]:print(' ',label,value)
        total+=len(only_left)+len(only_right)+len(changed)
    return 1 if total else 0


if __name__=='__main__':
    try:sys.exit(main())
    except (OSError,ValueError,ET.ParseError) as error:
        print('比对失败：',error,file=sys.stderr);sys.exit(2)
