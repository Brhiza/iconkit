"""Unified CLI entrypoint (./tusi) for Tusi Icon Pack framework and adaptation tables."""
import argparse
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT / 'framework') not in sys.path:
    sys.path.insert(0, str(ROOT / 'framework'))

from common import component_package, read_tsv

NEW_ID_RE = re.compile(r'^(?:app|generic)_[a-z0-9]+(?:_[a-z0-9]+)*$')
SERIES_IDS = frozenset({
    'bank', 'drive', 'video', 'music', 'ai', 'browser', 'proxy',
    'mail', 'reader', 'shop', 'note', 'camera', 'store',
})
PACK_TIERS = {
    'release': ('toast', 'sugar', 'voxel'),
    'developing': ('flow', 'light', 'glass', 'fangwu'),
}


def _atomic_write(path: Path, data: bytes):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, prefix='.' + path.name + '.', delete=False) as tf:
        tmp = Path(tf.name)
        tf.write(data)
    tmp.replace(path)


def _format_tsv(rows):
    return ('\n'.join('\t'.join(r) for r in rows) + ('\n' if rows else '')).encode('utf-8')


def _worktrees(repo_root: Path):
    raw = subprocess.check_output(
        ['git', '-C', str(repo_root), 'worktree', 'list', '--porcelain', '-z'],
        text=True,
    )
    packs = {}
    for block in raw.split('\0\0'):
        fields = dict(line.split(' ', 1) for line in block.split('\0') if ' ' in line)
        branch = fields.get('branch', '')
        if branch.startswith('refs/heads/pack/'):
            packs[branch.removeprefix('refs/heads/pack/')] = Path(fields['worktree'])
    return packs


def _resolve_targets(repo_root: Path, tokens):
    packs = _worktrees(repo_root)
    if not tokens or tokens == ['all']:
        return sorted(packs.items())
    selected = []
    seen = set()
    for tok in tokens:
        names = PACK_TIERS.get(tok, (tok,))
        for name in names:
            if name not in packs:
                raise SystemExit(f'未找到图标包工作区：{name}（当前可用：{", ".join(sorted(packs))}）')
            if name not in seen:
                seen.add(name)
                selected.append((name, packs[name]))
    return selected


def _validate_new_id(icon_id: str, assets_dir: Path):
    if not NEW_ID_RE.fullmatch(icon_id):
        raise SystemExit(f'新图标 ID 不符合命名规范（需为 app_<slug> 或 generic_<slug> 小写下划线）：{icon_id}')
    existing = {r[0] for r in read_tsv(assets_dir / 'catalog.tsv')}
    existing.update(r[0] for r in read_tsv(assets_dir / 'aliases.tsv'))
    if icon_id in existing:
        raise SystemExit(f'图标 ID 已存在：{icon_id}')


def _append_evidence(ev_path: Path, icon_id: str, pkg: str, activity: str, evidence: str):
    if not evidence:
        return
    rows = read_tsv(ev_path) if ev_path.is_file() else []
    key = (icon_id, pkg, activity)
    if any((r[0], r[1], r[2]) == key for r in rows if len(r) >= 3):
        return
    rows.append([icon_id, pkg, activity, evidence])
    _atomic_write(ev_path, _format_tsv(rows))


def _update_appfilter(af_path: Path, icon_id: str, pkg: str, activity: str):
    tree = ET.parse(af_path)
    root = tree.getroot()
    if activity:
        comp = f'ComponentInfo{{{pkg}/{activity}}}'
        for node in root:
            if node.tag == 'item' and node.get('component') == comp:
                existing = node.get('drawable')
                if existing != icon_id:
                    raise SystemExit(f'启动组件已映射到其他图标：{comp} -> {existing}')
                return
        ET.SubElement(root, 'item', component=comp, drawable=icon_id)
    else:
        for node in root:
            if node.tag == 'package' and node.get('name') == pkg:
                existing = node.get('drawable')
                if existing != icon_id:
                    raise SystemExit(f'包名已映射到其他图标：{pkg} -> {existing}')
                return
        ET.SubElement(root, 'package', name=pkg, drawable=icon_id)
    ET.indent(root)
    _atomic_write(af_path, ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n')


def _cmd_check(args):
    subprocess.run(['bash', str(ROOT / 'build.sh'), 'check'], cwd=ROOT, check=True)


def _cmd_audit(args):
    if args.dirs:
        dirs = [str(Path(d).resolve()) for d in args.dirs]
    else:
        targets = _resolve_targets(ROOT, ['all'])
        if not targets:
            raise SystemExit('未发现任何 pack/* 产品工作区')
        dirs = [str(p) for _, p in targets]
    subprocess.run([sys.executable, str(ROOT / 'framework/audit.py'), *dirs], cwd=ROOT, check=True)


def _cmd_sync(args):
    targets = _resolve_targets(ROOT, args.targets)
    skipped = []
    for style, path in targets:
        dirty = subprocess.check_output(['git', '-C', str(path), 'status', '--short'], text=True).strip()
        if dirty:
            print(f'[跳过] {style}（{path}）存在未提交改动，请先处理后再同步')
            skipped.append(style)
            continue
        print(f'=== 同步 main -> pack/{style} ({path}) ===')
        res = subprocess.run(
            ['git', '-C', str(path), 'merge', '--no-edit', 'main'],
            capture_output=True, text=True,
        )
        if res.returncode != 0:
            raise SystemExit(f'同步 {style} 出现冲突，请手工处理：\n{res.stdout}\n{res.stderr}')
        print(res.stdout.strip() or '已是最新')
    if skipped:
        raise SystemExit(f'以下工作区因未提交改动被跳过：{", ".join(skipped)}')


def _cmd_build(args):
    targets = _resolve_targets(ROOT, [args.style])
    _, path = targets[0]
    cmd = ['bash', str(path / 'build.sh'), args.mode]
    if args.no_cache:
        cmd.append('--no-cache')
    subprocess.run(cmd, cwd=path, check=True)


def _cmd_new_pack(args):
    subprocess.run([sys.executable, str(ROOT / 'framework/new_pack.py'), *args.rest], cwd=ROOT, check=True)


def _cmd_adapt(args):
    assets = Path(args.root).resolve() / 'assets' if args.root else ROOT / 'assets'
    design = Path(args.root).resolve() / 'design' if args.root else ROOT / 'design'
    cat_path = assets / 'catalog.tsv'
    af_path = assets / 'appfilter.xml'
    ev_fb = design / 'evidence/components-feedback.tsv'

    if args.action == 'check-id':
        _validate_new_id(args.id, assets)
        print(f'ID 可用：{args.id}')
        return

    if args.action == 'add':
        _validate_new_id(args.id, assets)
        if not args.name.strip() or not args.category.strip():
            raise SystemExit('名称与分类不能为空')
        if args.pkg and args.pkg != '-':
            _update_appfilter(af_path, args.id, args.pkg, args.activity or '')
        rows = read_tsv(cat_path)
        pkgs = '' if (not args.pkg or args.pkg == '-') else args.pkg
        rows.append([args.id, args.name.strip(), args.category.strip(), pkgs, ''])
        _atomic_write(cat_path, _format_tsv(rows))
        if pkgs and args.activity and args.evidence:
            _append_evidence(ev_fb, args.id, pkgs, args.activity, args.evidence)
        print(f'已新增图标 {args.id}（{args.name}）')
        return

    if args.action == 'reuse':
        rows = read_tsv(cat_path)
        found = False
        for row in rows:
            if row[0] == args.id:
                pkgs = [p for p in row[3].split() if p]
                if args.pkg not in pkgs:
                    pkgs.append(args.pkg)
                    row[3] = ' '.join(pkgs)
                found = True
                break
        if not found:
            raise SystemExit(f'未找到现有图标 ID：{args.id}')
        _update_appfilter(af_path, args.id, args.pkg, args.activity or '')
        _atomic_write(cat_path, _format_tsv(rows))
        if args.activity and args.evidence:
            _append_evidence(ev_fb, args.id, args.pkg, args.activity, args.evidence)
        print(f'已复用 {args.id} 适配 {args.pkg}')
        return

    if args.action == 'rename':
        rows = read_tsv(cat_path)
        for row in rows:
            if row[0] == args.id:
                row[1] = args.name.strip()
                _atomic_write(cat_path, _format_tsv(rows))
                print(f'已重命名 {args.id} -> {row[1]}')
                return
        raise SystemExit(f'未找到图标 ID：{args.id}')

    if args.action == 'alias':
        alias_path = assets / 'search-aliases.tsv'
        rows = read_tsv(alias_path)
        for row in rows:
            if row[0] == args.id:
                terms = row[1].split()
                for t in args.terms.split():
                    if t not in terms:
                        terms.append(t)
                row[1] = ' '.join(terms)
                _atomic_write(alias_path, _format_tsv(rows))
                print(f'已更新搜索别名 {args.id} -> {row[1]}')
                return
        rows.append([args.id, ' '.join(args.terms.split())])
        _atomic_write(alias_path, _format_tsv(rows))
        print(f'已新增搜索别名 {args.id}')
        return

    if args.action == 'series':
        if args.series not in SERIES_IDS:
            raise SystemExit(f'未知系列 ID：{args.series}')
        cat_ids = {r[0] for r in read_tsv(cat_path)}
        if args.id not in cat_ids:
            raise SystemExit(f'图标 ID 不在 catalog.tsv：{args.id}')
        sp = assets / 'series-icons.tsv'
        rows = read_tsv(sp) if sp.is_file() else []
        target = f'series_{args.id}'
        for row in rows:
            if row[0] == args.id:
                row[1], row[2], row[3] = args.series, args.series_name, target
                _atomic_write(sp, _format_tsv(rows))
                print(f'已更新系列映射 {args.id} -> {target}')
                return
        rows.append([args.id, args.series, args.series_name, target])
        _atomic_write(sp, _format_tsv(rows))
        print(f'已新增系列映射 {args.id} -> {target}')
        return

    if args.action == 'no-launcher':
        nl = assets / 'no-launcher.tsv'
        rows = read_tsv(nl)
        for row in rows:
            if row[0] == args.pkg:
                row[1], row[2], row[3] = args.name, args.version, args.kind
                _atomic_write(nl, _format_tsv(rows))
                print(f'已更新无桌面入口记录 {args.pkg}')
                return
        rows.append([args.pkg, args.name, args.version, args.kind])
        _atomic_write(nl, _format_tsv(rows))
        print(f'已新增无桌面入口记录 {args.pkg}')
        return


def build_parser():
    p = argparse.ArgumentParser(prog='tusi', description='吐司图标包统一命令行入口')
    sub = p.add_subparsers(dest='cmd', required=True)

    sub.add_parser('check', help='运行公共框架与 Python/Java 校验').set_defaults(func=_cmd_check)

    pa = sub.add_parser('audit', help='核对各产品工作区公共文件与身份')
    pa.add_argument('dirs', nargs='*', help='可选产品目录（默认自动发现全部 pack/* 工作区）')
    pa.set_defaults(func=_cmd_audit)

    ps = sub.add_parser('sync', help='将 main 公共改动同步到产品分支')
    ps.add_argument('targets', nargs='*', default=['all'], help='all / release / developing / 风格键')
    ps.set_defaults(func=_cmd_sync)

    pb = sub.add_parser('build', help='在对应产品工作区执行构建')
    pb.add_argument('style', help='风格键，如 toast / sugar / glass')
    pb.add_argument('mode', nargs='?', choices=('debug', 'release'), default='debug')
    pb.add_argument('--no-cache', action='store_true')
    pb.set_defaults(func=_cmd_build)

    pn = sub.add_parser('new-pack', help='从 main 创建新的稀疏产品分支')
    pn.add_argument('rest', nargs=argparse.REMAINDER)
    pn.set_defaults(func=_cmd_new_pack)

    pad = sub.add_parser('adapt', help='原子更新公共适配表与新 ID 命名校验')
    pad.add_argument('--root', help='可选指定仓库根目录（默认当前主库，测试用）')
    asub = pad.add_subparsers(dest='action', required=True)

    c_id = asub.add_parser('check-id', help='校验新图标 ID 命名规范')
    c_id.add_argument('id')

    c_add = asub.add_parser('add', help='新增图标记录及映射')
    c_add.add_argument('--id', required=True)
    c_add.add_argument('--name', required=True)
    c_add.add_argument('--category', required=True)
    c_add.add_argument('--pkg', default='-')
    c_add.add_argument('--activity', default='')
    c_add.add_argument('--evidence', default='')

    c_reuse = asub.add_parser('reuse', help='为现有图标追加包名/启动类适配')
    c_reuse.add_argument('--id', required=True)
    c_reuse.add_argument('--pkg', required=True)
    c_reuse.add_argument('--activity', default='')
    c_reuse.add_argument('--evidence', default='')

    c_ren = asub.add_parser('rename', help='重命名现有图标显示名')
    c_ren.add_argument('--id', required=True)
    c_ren.add_argument('--name', required=True)

    c_al = asub.add_parser('alias', help='新增或追加搜索别名')
    c_al.add_argument('--id', required=True)
    c_al.add_argument('--terms', required=True)

    c_ser = asub.add_parser('series', help='新增或更新系列图标映射')
    c_ser.add_argument('--id', required=True)
    c_ser.add_argument('--series', required=True)
    c_ser.add_argument('--series-name', required=True)

    c_nl = asub.add_parser('no-launcher', help='登记无独立桌面入口应用')
    c_nl.add_argument('--pkg', required=True)
    c_nl.add_argument('--name', required=True)
    c_nl.add_argument('--version', required=True)
    c_nl.add_argument('--kind', required=True)

    pad.set_defaults(func=_cmd_adapt)
    return p


def main(argv=None):
    parser = build_parser()
    args = parser.parse_args(argv)
    args.func(args)


if __name__ == '__main__':
    main()
