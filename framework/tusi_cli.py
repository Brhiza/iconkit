"""Unified CLI entrypoint (./tusi) for Tusi Icon Pack framework and adaptation tables."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT / 'framework') not in sys.path:
    sys.path.insert(0, str(ROOT / 'framework'))

from common import read_tsv, read_tsv_data

NEW_ID_RE = re.compile(r'^(?:app|generic)_[a-z0-9]+(?:_[a-z0-9]+)*$')
PKG_RE = re.compile(r'^[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+$')
VERSION_RE = re.compile(r'^\d+\.\d+\.\d+(?:[-.][\w.-]+)?$')
NS = '{http://schemas.android.com/apk/res/android}'
SERIES_IDS = frozenset({
    'bank', 'drive', 'video', 'music', 'ai', 'browser', 'proxy',
    'mail', 'reader', 'shop', 'note', 'camera', 'store',
})


def _pack_tier(pack_root: Path) -> str:
    pack_json = pack_root / 'pack.json'
    if pack_json.is_file():
        try:
            cfg = json.loads(pack_json.read_text(encoding='utf-8'))
            tier = cfg.get('tier')
            if tier in ('release', 'developing'):
                return tier
        except (OSError, ValueError):
            pass
    mf_path = pack_root / 'AndroidManifest.xml'
    if mf_path.is_file():
        try:
            ver = ET.parse(mf_path).getroot().get(NS + 'versionName', '')
            if '-dev' in ver:
                return 'developing'
        except (OSError, ET.ParseError):
            pass
    return 'release'


def _clean_field(value: str, label: str, allow_empty=False) -> str:
    text = value.strip()
    if not allow_empty and not text:
        raise SystemExit(f'{label}不能为空')
    if any(ch in text for ch in ('\t', '\r', '\n')):
        raise SystemExit(f'{label}不能包含制表符或换行符')
    return text


def _atomic_write(path: Path, data: bytes):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, prefix='.' + path.name + '.', delete=False) as tf:
        tmp = Path(tf.name)
        tf.write(data)
    tmp.replace(path)


@contextmanager
def _rollback_files(paths):
    with tempfile.TemporaryDirectory() as tmp:
        backups = []
        for idx, path in enumerate(dict.fromkeys(paths)):
            backup = Path(tmp) / str(idx)
            existed = path.is_file()
            if existed:
                shutil.copy2(path, backup)
            backups.append((path, backup, existed))
        try:
            yield
        except Exception:
            for path, backup, existed in backups:
                if existed:
                    shutil.copy2(backup, path)
                else:
                    path.unlink(missing_ok=True)
            raise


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
        if tok in ('release', 'developing'):
            names = [name for name, path in sorted(packs.items()) if _pack_tier(path) == tok]
        else:
            names = [tok]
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


def _prepare_evidence_bytes(ev_path: Path, icon_id: str, pkg: str, activity: str, evidence: str):
    if not evidence:
        return None
    rows = read_tsv(ev_path) if ev_path.is_file() else []
    key = (icon_id, pkg, activity)
    if any((r[0], r[1], r[2]) == key for r in rows if len(r) >= 3):
        return None
    rows.append([icon_id, pkg, activity, evidence])
    return _format_tsv(rows)


def _prepare_appfilter_bytes(af_path: Path, icon_id: str, pkg: str, activity: str):
    tree = ET.parse(af_path)
    root = tree.getroot()
    if activity:
        comp = f'ComponentInfo{{{pkg}/{activity}}}'
        for node in root:
            if node.tag == 'item' and node.get('component') == comp:
                existing = node.get('drawable')
                if existing != icon_id:
                    raise SystemExit(f'启动组件已映射到其他图标：{comp} -> {existing}')
                return ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'
        ET.SubElement(root, 'item', component=comp, drawable=icon_id)
    else:
        for node in root:
            if node.tag == 'package' and node.get('name') == pkg:
                existing = node.get('drawable')
                if existing != icon_id:
                    raise SystemExit(f'包名已映射到其他图标：{pkg} -> {existing}')
                return ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'
        ET.SubElement(root, 'package', name=pkg, drawable=icon_id)
    ET.indent(root)
    return ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'


def _write_transaction(writes):
    filtered = [(path, data) for path, data in writes if data is not None]
    with _rollback_files([path for path, _ in filtered]):
        for path, data in filtered:
            _atomic_write(path, data)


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
    targets = _resolve_targets(ROOT, args.targets)
    jobs = max(1, int(getattr(args, 'jobs', 1) or 1))

    def _run_one(item):
        style, path = item
        print(f'=== 构建 pack/{style} ({args.mode}) ===', flush=True)
        cmd = ['bash', str(path / 'build.sh'), args.mode]
        if args.no_cache:
            cmd.append('--no-cache')
        subprocess.run(cmd, cwd=path, check=True)

    if jobs <= 1 or len(targets) <= 1:
        for item in targets:
            _run_one(item)
    else:
        with ThreadPoolExecutor(max_workers=min(jobs, len(targets))) as pool:
            list(pool.map(_run_one, targets))


def _cmd_status(args):
    import json as _json
    targets = _resolve_targets(ROOT, args.targets)
    master_count = len(read_tsv(ROOT / 'assets/catalog.tsv'))
    core_path = ROOT / 'design/core-apps.tsv'
    t1_ids = [r[0] for r in read_tsv(core_path) if len(r) >= 2 and r[1] == 'T1'] if core_path.is_file() else []
    print(f'{"风格":<8} {"版本":<12} {"模式":<5} {"领先/落后":<9} {"脏":<4} {"定稿/目录":<13} {"常用T1":<9} {"系列":<6} {"README":<6}')
    print('-' * 82)
    for style, path in targets:
        mf = ET.parse(path / 'AndroidManifest.xml').getroot()
        ver = mf.get(NS + 'versionName', '?')
        pack_cfg = _json.loads((path / 'pack.json').read_text(encoding='utf-8')) if (path / 'pack.json').is_file() else {}
        mode_txt = '按需' if pack_cfg.get('release_mode') == 'on_demand' else '全量'
        ab = subprocess.check_output(
            ['git', '-C', str(path), 'rev-list', '--left-right', '--count', 'HEAD...main'],
            text=True,
        ).strip().split()
        ab_txt = f'+{ab[0]}/-{ab[1]}' if len(ab) == 2 else '?'
        dirty = len(subprocess.check_output(['git', '-C', str(path), 'status', '--short'], text=True).splitlines())
        png_dir = path / 'res/drawable-nodpi'
        png_ids = {p.stem for p in png_dir.glob('*.png')} if png_dir.is_dir() else set()
        png_count = len(png_ids)
        src_path = path / 'design' / f'{style}-sources.tsv'
        if pack_cfg.get('release_mode') == 'on_demand' and src_path.is_file():
            done_ids = {r[0] for r in read_tsv(src_path) if r}
        else:
            done_ids = png_ids
        t1_txt = f'{sum(1 for cid in t1_ids if cid in done_ids)}/{len(t1_ids)}' if t1_ids else '-'
        ser_dir = path / 'assets/series'
        ser_count = len(list(ser_dir.glob('*.png'))) if ser_dir.is_dir() else 0
        doc_rc = subprocess.run(
            [sys.executable, 'tools/sync_docs.py'],
            cwd=path, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        ).returncode
        doc_txt = '一致' if doc_rc == 0 else '过期'
        print(f'{style:<8} {ver:<12} {mode_txt:<5} {ab_txt:<9} {dirty:<4} {f"{png_count}/{master_count}":<13} {t1_txt:<9} {ser_count:<6} {doc_txt:<6}')


def _cmd_verify(args):
    targets = _resolve_targets(ROOT, args.targets)
    toast_ws = _worktrees(ROOT).get('toast')
    jobs = max(1, int(getattr(args, 'jobs', 1) or 1))

    def _verify_one(item):
        style, path = item
        print(f'=== 校验 pack/{style} ===', flush=True)
        subprocess.run([sys.executable, 'tools/catalog.py'], cwd=path, check=True)
        subprocess.run([sys.executable, 'framework/oem.py'], cwd=path, check=True)
        if style != 'toast':
            cmd = [sys.executable, 'tools/check_pack_sources.py', style]
            if args.require_complete:
                cmd.append('--require-complete')
            elif args.require_release:
                cmd.append('--require-release')
            subprocess.run(cmd, cwd=path, check=True)
        subprocess.run([sys.executable, 'tools/sync_docs.py'], cwd=path, check=True)
        if toast_ws and path != toast_ws:
            subprocess.run([sys.executable, 'tools/compare_packs.py', str(path)], cwd=toast_ws, check=True)

    if jobs <= 1 or len(targets) <= 1:
        for item in targets:
            _verify_one(item)
    else:
        with ThreadPoolExecutor(max_workers=min(jobs, len(targets))) as pool:
            list(pool.map(_verify_one, targets))
    print(f'校验完成：{len(targets)} 套产品全部通过')


def bump_manifest(manifest_path: Path, version: str, code=None):
    if not VERSION_RE.fullmatch(version):
        raise SystemExit(f'版本号格式无效：{version}')
    text = manifest_path.read_text(encoding='utf-8')
    m_code = re.search(r'android:versionCode="(\d+)"', text)
    if not m_code:
        raise SystemExit(f'清单缺少 android:versionCode：{manifest_path}')
    new_code = int(code) if code is not None else int(m_code.group(1)) + 1
    if not 0 < new_code <= 2100000000:
        raise SystemExit(f'versionCode 超出范围：{new_code}')
    updated, n1 = re.subn(r'android:versionName="[^"]+"', f'android:versionName="{version}"', text, count=1)
    updated, n2 = re.subn(r'android:versionCode="\d+"', f'android:versionCode="{new_code}"', updated, count=1)
    if n1 != 1 or n2 != 1:
        raise SystemExit(f'无法更新清单版本字段：{manifest_path}')
    _atomic_write(manifest_path, updated.encode('utf-8'))
    return new_code


def _cmd_bump(args):
    targets = _resolve_targets(ROOT, args.targets)
    for style, path in targets:
        new_code = bump_manifest(path / 'AndroidManifest.xml', args.version, args.code)
        subprocess.run([sys.executable, 'tools/sync_docs.py', '--write'], cwd=path, check=True)
        print(f'已更新 {style}: versionName={args.version}, versionCode={new_code}')


def _cmd_clean(args):
    targets = _resolve_targets(ROOT, args.targets)
    for style, path in targets:
        print(f'=== 清理 pack/{style} dist/ ===')
        cmd = [sys.executable, 'tools/clean_dist.py']
        if args.apply:
            cmd.append('--apply')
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
        icon_id = _clean_field(args.id, '图标 ID')
        _validate_new_id(icon_id, assets)
        print(f'ID 可用：{icon_id}')
        return

    if args.action == 'add':
        icon_id = _clean_field(args.id, '图标 ID')
        _validate_new_id(icon_id, assets)
        name = _clean_field(args.name, '名称')
        category = _clean_field(args.category, '分类')
        pkg = _clean_field(args.pkg, '包名')
        activity = _clean_field(args.activity, '启动类', allow_empty=True)
        evidence = _clean_field(args.evidence, '依据', allow_empty=True)
        if pkg != '-' and not PKG_RE.fullmatch(pkg):
            raise SystemExit(f'包名格式无效：{pkg}')
        if activity and pkg == '-':
            raise SystemExit('指定启动类时必须提供包名')
        af_bytes = _prepare_appfilter_bytes(af_path, icon_id, pkg, activity) if pkg != '-' else None
        rows = read_tsv(cat_path)
        pkgs = '' if pkg == '-' else pkg
        rows.append([icon_id, name, category, pkgs, ''])
        ev_bytes = _prepare_evidence_bytes(ev_fb, icon_id, pkgs, activity, evidence) if (pkgs and activity) else None
        _write_transaction([(af_path, af_bytes), (cat_path, _format_tsv(rows)), (ev_fb, ev_bytes)])
        print(f'已新增图标 {icon_id}（{name}）')
        return

    if args.action == 'reuse':
        icon_id = _clean_field(args.id, '图标 ID')
        pkg = _clean_field(args.pkg, '包名')
        activity = _clean_field(args.activity, '启动类', allow_empty=True)
        evidence = _clean_field(args.evidence, '依据', allow_empty=True)
        if not PKG_RE.fullmatch(pkg):
            raise SystemExit(f'包名格式无效：{pkg}')
        rows = read_tsv(cat_path)
        found = False
        for row in rows:
            if row[0] == icon_id:
                pkgs = [p for p in row[3].split() if p]
                if pkg not in pkgs:
                    pkgs.append(pkg)
                    row[3] = ' '.join(pkgs)
                found = True
                break
        if not found:
            raise SystemExit(f'未找到现有图标 ID：{icon_id}')
        af_bytes = _prepare_appfilter_bytes(af_path, icon_id, pkg, activity)
        ev_bytes = _prepare_evidence_bytes(ev_fb, icon_id, pkg, activity, evidence) if activity else None
        _write_transaction([(af_path, af_bytes), (cat_path, _format_tsv(rows)), (ev_fb, ev_bytes)])
        print(f'已复用 {icon_id} 适配 {pkg}')
        return

    if args.action == 'rename':
        icon_id = _clean_field(args.id, '图标 ID')
        name = _clean_field(args.name, '名称')
        rows = read_tsv(cat_path)
        for row in rows:
            if row[0] == icon_id:
                row[1] = name
                _atomic_write(cat_path, _format_tsv(rows))
                print(f'已重命名 {icon_id} -> {row[1]}')
                return
        raise SystemExit(f'未找到图标 ID：{icon_id}')

    if args.action == 'alias':
        icon_id = _clean_field(args.id, '图标 ID')
        cat_ids = {r[0] for r in read_tsv(cat_path)}
        if icon_id not in cat_ids:
            raise SystemExit(f'图标 ID 不在 catalog.tsv：{icon_id}')
        raw_terms = _clean_field(args.terms, '搜索别名')
        new_terms = raw_terms.split()
        if not new_terms:
            raise SystemExit('搜索别名不能为空')
        alias_path = assets / 'search-aliases.tsv'
        rows = read_tsv(alias_path)
        for row in rows:
            if row[0] == icon_id:
                terms = row[1].split()
                for t in new_terms:
                    if t not in terms:
                        terms.append(t)
                row[1] = ' '.join(terms)
                _atomic_write(alias_path, _format_tsv(rows))
                print(f'已更新搜索别名 {icon_id} -> {row[1]}')
                return
        rows.append([icon_id, ' '.join(new_terms)])
        _atomic_write(alias_path, _format_tsv(rows))
        print(f'已新增搜索别名 {icon_id}')
        return

    if args.action == 'series':
        icon_id = _clean_field(args.id, '图标 ID')
        series_id = _clean_field(args.series, '系列 ID')
        series_name = _clean_field(args.series_name, '系列名称')
        if series_id not in SERIES_IDS:
            raise SystemExit(f'未知系列 ID：{series_id}')
        cat_ids = {r[0] for r in read_tsv(cat_path)}
        if icon_id not in cat_ids:
            raise SystemExit(f'图标 ID 不在 catalog.tsv：{icon_id}')
        sp = assets / 'series-icons.tsv'
        rows = read_tsv(sp) if sp.is_file() else []
        target = f'series_{icon_id}'
        for row in rows:
            if row[0] == icon_id:
                row[1], row[2], row[3] = series_id, series_name, target
                _atomic_write(sp, _format_tsv(rows))
                print(f'已更新系列映射 {icon_id} -> {target}')
                return
        rows.append([icon_id, series_id, series_name, target])
        _atomic_write(sp, _format_tsv(rows))
        print(f'已新增系列映射 {icon_id} -> {target}')
        return

    if args.action == 'region-series':
        pkg = _clean_field(args.pkg, '包名')
        if not PKG_RE.fullmatch(pkg):
            raise SystemExit(f'包名格式无效：{pkg}')
        base_id = _clean_field(args.base_id, '基准图标 ID')
        badge = _clean_field(args.badge, '地区短字')
        label = _clean_field(args.label, '显示名称')
        cat_ids = {r[0] for r in read_tsv(cat_path)}
        if base_id not in cat_ids:
            raise SystemExit(f'基准图标 ID 不在 catalog.tsv：{base_id}')
        rp = assets / 'region-series.tsv'
        raw_lines = rp.read_text(encoding='utf-8').splitlines() if rp.is_file() else []
        updated_lines = []
        replaced = False
        for line in raw_lines:
            stripped = line.strip()
            if stripped and not stripped.startswith('#'):
                cols = line.split('\t')
                if len(cols) >= 1 and cols[0].strip() == pkg:
                    updated_lines.append('\t'.join([pkg, base_id, badge, label]))
                    replaced = True
                    continue
            updated_lines.append(line)
        if not replaced:
            updated_lines.append('\t'.join([pkg, base_id, badge, label]))
        _atomic_write(rp, ('\n'.join(updated_lines) + '\n').encode('utf-8'))
        print(f'已{"更新" if replaced else "新增"}地区系列映射 {pkg} -> {base_id} ({badge})')
        return

    if args.action == 'no-launcher':
        pkg = _clean_field(args.pkg, '包名')
        if not PKG_RE.fullmatch(pkg):
            raise SystemExit(f'包名格式无效：{pkg}')
        name = _clean_field(args.name, '名称')
        version = _clean_field(args.version, '版本')
        kind = _clean_field(args.kind, '类型')
        nl = assets / 'no-launcher.tsv'
        rows = read_tsv(nl)
        for row in rows:
            if row[0] == pkg:
                row[1], row[2], row[3] = name, version, kind
                _atomic_write(nl, _format_tsv(rows))
                print(f'已更新无桌面入口记录 {pkg}')
                return
        rows.append([pkg, name, version, kind])
        _atomic_write(nl, _format_tsv(rows))
        print(f'已新增无桌面入口记录 {pkg}')
        return


def build_parser():
    p = argparse.ArgumentParser(prog='tusi', description='吐司图标包统一命令行入口')
    sub = p.add_subparsers(dest='cmd', required=True)

    sub.add_parser('check', help='运行公共框架与 Python/Java 校验').set_defaults(func=_cmd_check)

    pa = sub.add_parser('audit', help='核对各产品工作区公共文件与身份')
    pa.add_argument('dirs', nargs='*', help='可选产品目录（默认自动发现全部 pack/* 工作区）')
    pa.set_defaults(func=_cmd_audit)

    pst = sub.add_parser('status', help='一屏总览全部产品工作区状态')
    pst.add_argument('targets', nargs='*', default=['all'])
    pst.set_defaults(func=_cmd_status)

    pv = sub.add_parser('verify', help='跨包运行目录/来源/文档/映射全检')
    pv.add_argument('targets', nargs='*', default=['all'])
    pv.add_argument('--require-complete', action='store_true')
    pv.add_argument('--require-release', action='store_true')
    pv.add_argument('--jobs', type=int, default=1, help='并发校验任务数')
    pv.set_defaults(func=_cmd_verify)

    ps = sub.add_parser('sync', help='将 main 公共改动同步到产品分支')
    ps.add_argument('targets', nargs='*', default=['all'], help='all / release / developing / 风格键')
    ps.set_defaults(func=_cmd_sync)

    pb = sub.add_parser('build', help='在对应产品工作区执行构建（支持多目标）')
    pb.add_argument('targets', nargs='+', help='all / release / developing / 风格键')
    pb.add_argument('--mode', choices=('debug', 'release'), default='debug')
    pb.add_argument('--no-cache', action='store_true')
    pb.add_argument('--jobs', type=int, default=1, help='并发构建任务数')
    pb.set_defaults(func=_cmd_build)

    pbm = sub.add_parser('bump', help='批量递增产品版本并刷新 README 统计')
    pbm.add_argument('targets', nargs='+', help='release / developing / all / 风格键')
    pbm.add_argument('--version', required=True, help='新版本号，如 1.12.0')
    pbm.add_argument('--code', type=int, help='可选指定 versionCode（默认当前 +1）')
    pbm.set_defaults(func=_cmd_bump)

    pcl = sub.add_parser('clean', help='跨产品清理 dist/ 旧产物')
    pcl.add_argument('targets', nargs='*', default=['all'])
    pcl.add_argument('--apply', action='store_true')
    pcl.set_defaults(func=_cmd_clean)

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

    c_reg = asub.add_parser('region-series', help='新增或更新地区系列字铭牌映射')
    c_reg.add_argument('--pkg', required=True)
    c_reg.add_argument('--base-id', required=True)
    c_reg.add_argument('--badge', required=True)
    c_reg.add_argument('--label', required=True)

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
