"""Shared macOS/Linux build entry for IconKit products and framework checks."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import fcntl
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
from urllib.parse import urlparse
from xml.etree import ElementTree as ET
from xml.etree.ElementTree import ParseError
from zipfile import ZipFile, ZIP_DEFLATED

from common import link_or_copy, sdk_tools
from product import Product

ROOT = Path(__file__).resolve().parents[1]
DIST = ROOT / 'dist'
SDK, BT, JAR = sdk_tools()
JAVA = ['java', '-Djava.awt.headless=true', 'tools/Grade.java']
SOURCE = Path('src/com/alice/toast')
CORE = Path('framework/src/iconkit')


def run(*args, **options):
    subprocess.run(args, check=True, **options)


def file_sha256(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def checks(work):
    out = work / 'checks'
    out.mkdir()
    run('javac', '--release', '11', '-encoding', 'UTF-8', '-d', out,
        *CORE.glob('*.java'),
        *(Path('tests') / n for n in ('Check.java', 'CheckApk.java', 'CheckThemes.java', 'CheckCore.java')),
        'src/com/alice/toast/RegionSeries.java',
        'src/com/alice/toast/PackWriter.java')
    for name in ['Check', 'CheckThemes', 'iconkit.CheckApk', 'com.alice.toast.CheckCore']:
        run('java', '-ea', '-cp', out, name)
    run(sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'tests', '-p', 'test_*.py')
    run('javac', '--release', '11', '-encoding', 'UTF-8', '-d', out,
        'src/com/alice/toast/UpdatePolicy.java', 'src/com/alice/toast/UpdateFile.java', 'tests/CheckUpdates.java')
    run('java', '-ea', '-cp', out, 'com.alice.toast.CheckUpdates')


def validate(product, release):
    cmd = [sys.executable, 'tools/catalog.py']
    if release and not product.on_demand:
        cmd.append('--require-complete')
    run(*cmd)
    from oem import audit
    audit(ROOT)
    if not product.base:
        check = ['tools/check_pack_sources.py', product.style]
        run(sys.executable, *check, *(['--require-release'] if release else []))
    if release:
        import canvas_check
        canvas_check.verify_pack(ROOT, product)
    if release and '-' in product.version:
        raise ValueError('开发版本不能直接正式签名，请先设置正式版本号')


def stage_graded_dir(sources, prev_dir, cache_path, out_dir, work, use_cache, list_name, label='', absolute=False):
    out_dir.mkdir(parents=True, exist_ok=True)
    grade_ver = file_sha256(ROOT / 'tools/Grade.java')
    previous = {}
    if use_cache and prev_dir.is_dir() and not cache_path.is_symlink() and cache_path.is_file():
        try:
            info = json.loads(cache_path.read_text(encoding='utf-8'))
            if info.get('version') == grade_ver and isinstance(info.get('entries'), dict):
                previous = info['entries']
        except (OSError, ValueError, TypeError):
            previous = {}

    workers = min(os.cpu_count() or 4, 12)

    def inspect(path):
        name = path.name
        src_hash = file_sha256(path)
        record = previous.get(name)
        cached_path = prev_dir / name
        if (isinstance(record, list) and len(record) == 2 and record[0] == src_hash
                and cached_path.is_file() and file_sha256(cached_path) == record[1]):
            link_or_copy(cached_path, out_dir / name)
            return name, src_hash, record[1], False, path
        return name, src_hash, None, True, path

    with ThreadPoolExecutor(workers) as pool:
        results = list(pool.map(inspect, sources))

    todo = [str(path.resolve()) if absolute else name for name, _, _, need, path in results if need]
    if todo:
        list_file = work / list_name
        list_file.write_text('\n'.join(todo) + '\n', encoding='utf-8')
        run(*JAVA, 'build', out_dir, '@' + str(list_file))

    def finish_entry(item):
        name, src_hash, graded_hash, need, _ = item
        if need:
            graded_hash = file_sha256(out_dir / name)
        return name, [src_hash, graded_hash]

    with ThreadPoolExecutor(workers) as pool:
        entries = dict(pool.map(finish_entry, results))
    print(f'增量校色{label} {len(todo)} 枚，复用 {len(results) - len(todo)} 枚', flush=True)
    return {'version': grade_ver, 'entries': entries}


def stage_graded(product, work, use_cache):
    graded = work / 'graded'
    if not product.grade:
        shutil.copytree('res/drawable-nodpi', graded, copy_function=link_or_copy)
        return None
    sources = sorted((ROOT / 'res/drawable-nodpi').glob('*.png'))
    return stage_graded_dir(
        sources, DIST / 'graded', DIST / '.grade-cache.json', graded, work, use_cache, 'grade-list.txt'
    )


def _ensure_generated_toast_self():
    """Fresh checkouts omit gitignored res/drawable-nodpi/toast_self.png; materialize from ic_launcher.png."""
    self_png = ROOT / 'res/drawable-nodpi/toast_self.png'
    launcher_png = ROOT / 'res/mipmap-xxhdpi/ic_launcher.png'
    if not self_png.is_file() and launcher_png.is_file():
        self_png.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(launcher_png, self_png)
        print('已从启动图生成 res/drawable-nodpi/toast_self.png', flush=True)


def stage(product, work, cache, use_cache, release=False, webp_method=None):
    _ensure_generated_toast_self()
    from icon_resources import pack, WEBP_METHOD_RELEASE, WEBP_METHOD_DEBUG
    method = webp_method if webp_method is not None else (WEBP_METHOD_RELEASE if release else WEBP_METHOD_DEBUG)
    from pack_data import materialize, write_staged_assets
    from templates import build_templates
    assets = work / 'assets'
    assets.mkdir()
    shutil.copyfile(Path('assets/NOTICE.txt'), assets / 'NOTICE.txt')
    tuning_path = ROOT / 'assets/glass-icon-tuning.tsv'
    if product.style == 'glass' and tuning_path.is_file():
        shutil.copyfile(tuning_path, assets / 'glass-icon-tuning.tsv')
    brand_colors_path = ROOT / 'assets/brand-colors.tsv'
    if product.style == 'line' and brand_colors_path.is_file():
        shutil.copyfile(brand_colors_path, assets / 'brand-colors.tsv')
    backdrops_dir = ROOT / 'assets/backdrops'
    if product.backdrop and backdrops_dir.is_dir():
        backdrops_out = assets / 'backdrops'
        copied_backdrops = 0
        for item in sorted(backdrops_dir.iterdir()):
            if not item.is_file() or item.is_symlink():
                continue
            if item.suffix.lower() in ('.webp', '.png'):
                backdrops_out.mkdir(exist_ok=True)
                shutil.copyfile(item, backdrops_out / item.name)
                copied_backdrops += 1
        if copied_backdrops:
            print(f'打包图片底板素材 {copied_backdrops} 项', flush=True)
    overlays_dir = ROOT / 'assets/overlays'
    if product.backdrop and overlays_dir.is_dir():
        overlays_out = assets / 'overlays'
        copied_overlays = 0
        for item in sorted(overlays_dir.iterdir()):
            if not item.is_file() or item.is_symlink():
                continue
            if item.suffix.lower() in ('.webp', '.png'):
                overlays_out.mkdir(exist_ok=True)
                shutil.copyfile(item, overlays_out / item.name)
                copied_overlays += 1
        if copied_overlays:
            print(f'打包顶层封层素材 {copied_overlays} 项', flush=True)
    dynamic_dir = ROOT / 'assets/dynamic'
    if dynamic_dir.is_dir():
        dynamic_out = assets / 'dynamic'
        copied_dynamic = 0
        for item in sorted(dynamic_dir.iterdir()):
            if not item.is_file() or item.is_symlink():
                continue
            if item.suffix.lower() in ('.png', '.ttf') or item.name == 'meta.json':
                dynamic_out.mkdir(exist_ok=True)
                shutil.copyfile(item, dynamic_out / item.name)
                copied_dynamic += 1
        if copied_dynamic:
            print(f'打包动态图标素材 {copied_dynamic} 项', flush=True)
    theme_dir = ROOT / 'assets/theme'
    if theme_dir.is_dir():
        theme_out = assets / 'theme'
        copied_theme = 0
        for item in sorted(theme_dir.rglob('*')):
            if not item.is_file() or item.is_symlink():
                continue
            if item.suffix.lower() in ('.json', '.webp', '.png'):
                rel = item.relative_to(theme_dir)
                dst = theme_out / rel
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(item, dst)
                copied_theme += 1
        if copied_theme:
            print(f'打包完整主题素材 {copied_theme} 项', flush=True)
    mat = materialize(ROOT, product, require_complete=(release and not product.on_demand))
    write_staged_assets(mat, assets)
    if mat.is_sparse:
        print(f'稀疏开发模式：打包 {len(mat.available_ids)} / {mat.master_count} 枚图标', flush=True)
    norm_state = None
    if product.smartisan and mat.smartisan_refs:
        sm_src = work / 'smartisan_src'
        if product.has_custom_originals():
            sm_src.mkdir()
            for ref in sorted(mat.smartisan_refs):
                link_or_copy(ROOT / 'assets/smartisan' / f'{ref}.png', sm_src / f'{ref}.png')
        else:
            from originals_scale import stage_normalized_originals
            norm_state = stage_normalized_originals(
                ROOT / 'assets/smartisan',
                mat.smartisan_refs,
                product.style,
                DIST / 'smartisan-norm',
                DIST / '.smartisan-norm-cache.json',
                sm_src,
                use_cache=use_cache,
            )
    res = work / 'res'
    def _ignore_res(directory, names):
        rel = Path(directory).resolve().relative_to((ROOT / 'res').resolve())
        ignored = set()
        if rel == Path('.'):
            ignored.update({'drawable-nodpi'} & set(names))
        elif rel == Path('xml'):
            ignored.update({'appfilter.xml', 'drawable.xml'} & set(names))
        elif rel == Path('values'):
            ignored.update({'alias_icons.xml', 'package_icons.xml'} & set(names))
        return ignored
    shutil.copytree('res', res, ignore=_ignore_res, copy_function=link_or_copy)
    (res / 'xml').mkdir(parents=True, exist_ok=True)
    (res / 'xml/appfilter.xml').write_bytes(mat.appfilter_bytes)
    (res / 'xml/drawable.xml').write_bytes(mat.drawable_xml_bytes)
    (res / 'values').mkdir(parents=True, exist_ok=True)
    (res / 'values/alias_icons.xml').write_bytes(mat.alias_icons_xml_bytes)
    (res / 'values/package_icons.xml').write_bytes(mat.package_icons_xml_bytes)
    if dynamic_dir.is_dir():
        from theme_dynamic import stage_apk_dynamic_resources
        apk_dyn_count = stage_apk_dynamic_resources(dynamic_dir, res)
        if apk_dyn_count:
            print(f'生成 APK 原生动态资源 {apk_dyn_count} 组', flush=True)
    grade_state = stage_graded(product, work, use_cache)
    graded = work / 'graded'
    launcher = res / 'mipmap-xxhdpi/ic_launcher.png'
    if launcher.exists():
        launcher.unlink()
    shutil.copyfile(graded / 'toast_self.png', launcher)
    series_grade_state = None
    try:
        pack(graded, res / 'drawable-nodpi', cache, apk_prefix='res/drawable-nodpi-v4/',
             quality=product.webp_quality, method=method)
        if product.smartisan and mat.smartisan_refs:
            pack(work / 'smartisan_src', assets / 'smartisan', cache,
                 apk_prefix='assets/smartisan/', quality=product.webp_quality, method=method)
        series_src = ROOT / 'assets/series'
        active_series_files = sorted(
            series_src / f'{row[3]}.png' for row in mat.series_rows
            if (series_src / f'{row[3]}.png').is_file()
        )
        if active_series_files:
            if product.grade:
                series_graded = work / 'series_graded'
                series_grade_state = stage_graded_dir(
                    active_series_files, DIST / 'series-graded', DIST / '.series-grade-cache.json',
                    series_graded, work, use_cache, 'series-grade-list.txt', label='系列', absolute=True,
                )
            else:
                series_graded = work / 'series_src_active'
                series_graded.mkdir()
                for p in active_series_files:
                    link_or_copy(p, series_graded / p.name)
            pack(series_graded, assets / 'series', cache, apk_prefix='assets/series/',
                 quality=product.webp_quality, method=method)
    finally:
        cache.close()
    build_templates(product, work / 'templates', assets, res / 'drawable-nodpi', BT, JAR, res_dir=res)
    return grade_state, series_grade_state, norm_state


def stage_manifest(work):
    ns_uri = 'http://schemas.android.com/apk/res/android'
    ET.register_namespace('android', ns_uri)
    tree = ET.parse(ROOT / 'AndroidManifest.xml')
    root = tree.getroot()
    pkg = root.attrib.pop('package', None)
    root.attrib.pop(f'{{{ns_uri}}}versionCode', None)
    root.attrib.pop(f'{{{ns_uri}}}versionName', None)
    for node in list(root.findall('uses-sdk')):
        root.remove(node)
    name_attr = f'{{{ns_uri}}}name'
    removed_perms = {'android.permission.REQUEST_DELETE_PACKAGES', 'android.permission.QUERY_ALL_PACKAGES'}
    for node in list(root.findall('uses-permission')):
        if node.get(name_attr) in removed_perms:
            root.remove(node)
    app = root.find('application')
    cleartext_attr = f'{{{ns_uri}}}usesCleartextTraffic'
    if app is not None and cleartext_attr not in app.attrib:
        app.set(cleartext_attr, 'false')
    nsc_attr = f'{{{ns_uri}}}networkSecurityConfig'
    if app is not None and nsc_attr not in app.attrib:
        app.set(nsc_attr, '@xml/network_security_config')
    # Ensure foldables, theme switches, DPI, and font-scale changes do not tear down active exports.
    cfg_attr = f'{{{ns_uri}}}configChanges'
    theme_attr = f'{{{ns_uri}}}theme'
    required_cfg = ('orientation', 'screenSize', 'screenLayout', 'smallestScreenSize',
                    'keyboardHidden', 'uiMode', 'density', 'fontScale', 'layoutDirection')
    if app is not None:
        for act in app.findall('activity'):
            existing_cfg = [s for s in act.get(cfg_attr, '').split('|') if s]
            merged = list(dict.fromkeys([*existing_cfg, *required_cfg]))
            act.set(cfg_attr, '|'.join(merged))
            if act.get(name_attr) == 'com.alice.toast.UpdateActivity':
                act.set(theme_attr, '@style/UpdateTheme')
    queries = root.find('queries')
    if queries is None:
        queries = ET.SubElement(root, 'queries')
    if pkg:
        custom_pkg = f'{pkg}.custom'
        if not any(n.get(name_attr) == custom_pkg for n in queries.findall('package')):
            ET.SubElement(queries, 'package', {name_attr: custom_pkg})
    assistant_pkg = 'com.alice.toast.assistant'
    if not any(n.get(name_attr) == assistant_pkg for n in queries.findall('package')):
        ET.SubElement(queries, 'package', {name_attr: assistant_pkg})
    vivo_action = 'vivo.intent.component.LAUNCHER'
    if not any(
        a.get(name_attr) == vivo_action
        for intent_node in queries.findall('intent')
        for a in intent_node.findall('action')
    ):
        intent_node = ET.SubElement(queries, 'intent')
        ET.SubElement(intent_node, 'action', {name_attr: vivo_action})
    main_action = 'android.intent.action.MAIN'
    if not any(
        [a.get(name_attr) for a in intent_node.findall('action')] == [main_action]
        and not intent_node.findall('category')
        and not intent_node.findall('data')
        for intent_node in queries.findall('intent')
    ):
        intent_node = ET.SubElement(queries, 'intent')
        ET.SubElement(intent_node, 'action', {name_attr: main_action})
    out = work / 'AndroidManifest.xml'
    tree.write(out, encoding='utf-8', xml_declaration=True)
    return out


def gradle_proxy_args():
    args = []
    for scheme, keys in (('http', ('http_proxy', 'HTTP_PROXY')), ('https', ('https_proxy', 'HTTPS_PROXY'))):
        raw = next((os.environ.get(k) for k in keys if os.environ.get(k)), None)
        if not raw:
            continue
        parsed = urlparse(raw if '://' in raw else f'{scheme}://{raw}')
        if parsed.hostname and parsed.port:
            args.append(f'-D{scheme}.proxyHost={parsed.hostname}')
            args.append(f'-D{scheme}.proxyPort={parsed.port}')
    if args:
        args.append('-Dhttp.nonProxyHosts=localhost|127.0.0.1|*.aliyun.com')
    return args


def sync_stage(work, stage_dir):
    """Incrementally sync staged Gradle inputs into fixed .gradle-stage/ to preserve build cache hits."""
    stage_dir.mkdir(parents=True, exist_ok=True)
    expected = set()
    items = [('AndroidManifest.xml', work / 'AndroidManifest.xml')]
    for sub in ('gen', 'res', 'assets'):
        src_root = work / sub
        if not src_root.is_dir():
            continue
        for src in sorted(src_root.rglob('*')):
            if src.is_file():
                rel = src.relative_to(work)
                items.append((rel.as_posix(), src))

    def _sync_one(pair):
        rel_str, src = pair
        dst = stage_dir / rel_str
        dst.parent.mkdir(parents=True, exist_ok=True)
        if dst.is_file():
            ss, ds = src.stat(), dst.stat()
            if ss.st_ino == ds.st_ino and ss.st_dev == ds.st_dev:
                return rel_str
            if ss.st_size == ds.st_size and src.read_bytes() == dst.read_bytes():
                return rel_str
            dst.unlink()
        link_or_copy(src, dst)
        return rel_str

    for rel_str, _ in items:
        expected.add(rel_str)
    with ThreadPoolExecutor(min(os.cpu_count() or 4, 8)) as pool:
        list(pool.map(_sync_one, items))

    for existing in sorted(stage_dir.rglob('*'), reverse=True):
        rel_str = existing.relative_to(stage_dir).as_posix()
        if existing.is_file() or existing.is_symlink():
            if rel_str not in expected:
                existing.unlink()
        elif existing.is_dir() and not any(existing.iterdir()):
            existing.rmdir()


def compile_app(product, work):
    gen = work / 'gen'
    gen.mkdir(exist_ok=True)
    (gen / 'Product.java').write_text(product.java(), encoding='utf-8')
    stage_manifest(work)
    stage_dir = ROOT / '.gradle-stage'
    sync_stage(work, stage_dir)
    out_dir = ROOT / 'build/outputs/apk/release'
    if out_dir.exists():
        shutil.rmtree(out_dir)
    cmd = [
        str(ROOT / 'gradlew'),
        'assembleRelease',
        f'-PtoastStageDir={stage_dir.resolve()}',
        f'-PtoastAppId={product.package}',
        f'-PtoastVersionCode={product.code}',
        f'-PtoastVersionName={product.version}',
        *gradle_proxy_args(),
    ]
    run(*cmd)
    apks = sorted(out_dir.glob('*-release-unsigned.apk'))
    if not apks:
        raise ValueError(f'Gradle 未生成未签名安装包：{out_dir}')
    run(BT / 'zipalign', '-f', '4', apks[0], work / 'aligned.apk')


def _resolve_webp_method(release):
    from icon_resources import WEBP_METHOD_RELEASE, WEBP_METHOD_DEBUG
    raw = os.environ.get('TOAST_WEBP_METHOD', '').strip()
    if not raw:
        return WEBP_METHOD_RELEASE if release else WEBP_METHOD_DEBUG
    try:
        val = int(raw)
    except ValueError:
        raise ValueError(f'无效的 TOAST_WEBP_METHOD：{raw}（需为 0-6 整数）')
    if not (0 <= val <= 6):
        raise ValueError(f'无效的 TOAST_WEBP_METHOD：{raw}（需为 0-6 整数）')
    return val


def sign(product, work, release):
    output = work / 'signed.apk'
    alias = product.prefix + '-release'
    if release:
        store_env = os.environ.get('TOAST_SIGN_KEYSTORE', '').strip()
        store = Path(store_env) if store_env else (Path.home() / '.android' / alias / (product.prefix + '.p12'))
        if not store.is_file():
            raise ValueError('未找到正式签名密钥，请从备份恢复或配置 TOAST_SIGN_KEYSTORE')
        pass_file = os.environ.get('TOAST_SIGN_PASS_FILE', '').strip()
        if pass_file:
            secret_bytes = (Path(pass_file).read_text(encoding='utf-8').strip('\r\n') + '\n').encode('utf-8')
        elif os.environ.get('TOAST_SIGN_PASSWORD', ''):
            secret_bytes = (os.environ['TOAST_SIGN_PASSWORD'].strip('\r\n') + '\n').encode('utf-8')
        else:
            secret = subprocess.run(
                ['security', 'find-generic-password', '-a', alias, '-s', product.package + '.release', '-w'],
                capture_output=True
            )
            if secret.returncode or not secret.stdout.strip():
                raise ValueError('钥匙串未能提供正式签名密码')
            secret_bytes = secret.stdout
        if not secret_bytes.strip():
            raise ValueError('未能获取正式签名密码（请检查钥匙串或 TOAST_SIGN_PASS_FILE / TOAST_SIGN_PASSWORD）')
        run(BT / 'apksigner', 'sign', '--ks', store, '--ks-key-alias', alias, '--ks-pass', 'stdin',
            '--v4-signing-enabled', 'false', '--out', output, work / 'aligned.apk', input=secret_bytes)
    else:
        run(BT / 'apksigner', 'sign', '--ks', Path.home() / '.android/debug.keystore', '--ks-pass', 'pass:android',
            '--v4-signing-enabled', 'false', '--out', output, work / 'aligned.apk')
    run(BT / 'apksigner', 'verify', output)
    run(BT / 'zipalign', '-c', '4', output)
    return output


def publish_local(product, work, mode, apk, cache, grade_state, series_grade_state=None, norm_state=None):
    target = DIST / product.filename(mode)
    graded = DIST / 'graded'
    moved_graded = False
    if product.grade:
        if graded.exists():
            graded.rename(work / 'old-graded')
        try:
            (work / 'graded').rename(graded)
            moved_graded = True
            run(*JAVA, 'preview')
            run(sys.executable, 'tools/gallery.py')
            run(sys.executable, 'tools/sync_docs.py', '--write')
        except Exception:
            if moved_graded and graded.exists():
                graded.rename(work / 'graded')
            if (work / 'old-graded').exists():
                (work / 'old-graded').rename(graded)
            raise
    else:
        run(sys.executable, 'tools/gallery.py')
        run(sys.executable, 'tools/sync_docs.py', '--write')
    if mode == 'release':
        digest = hashlib.sha256()
        with apk.open('rb') as stream:
            for data in iter(lambda: stream.read(1024 * 1024), b''):
                digest.update(data)
        (work / 'checksum').write_text(digest.hexdigest() + '  ' + target.name + '\n', encoding='utf-8')
    apk.replace(target)
    if series_grade_state is not None and (work / 'series_graded').is_dir():
        s_graded = DIST / 'series-graded'
        if s_graded.exists():
            s_graded.rename(work / 'old-series-graded')
        try:
            (work / 'series_graded').rename(s_graded)
            tmp_sg = work / 'series-grade-cache.json'
            tmp_sg.write_text(json.dumps(series_grade_state, sort_keys=True), encoding='utf-8')
            tmp_sg.replace(DIST / '.series-grade-cache.json')
        except Exception:
            if s_graded.exists():
                s_graded.rename(work / 'series_graded')
            if (work / 'old-series-graded').exists():
                (work / 'old-series-graded').rename(s_graded)
            raise
    if norm_state is not None and (work / 'smartisan_src').is_dir():
        sm_norm = DIST / 'smartisan-norm'
        if sm_norm.exists():
            sm_norm.rename(work / 'old-smartisan-norm')
        try:
            (work / 'smartisan_src').rename(sm_norm)
            tmp_sn = work / 'smartisan-norm-cache.json'
            tmp_sn.write_text(json.dumps(norm_state, sort_keys=True), encoding='utf-8')
            tmp_sn.replace(DIST / '.smartisan-norm-cache.json')
        except Exception:
            if sm_norm.exists():
                sm_norm.rename(work / 'smartisan_src')
            if (work / 'old-smartisan-norm').exists():
                (work / 'old-smartisan-norm').rename(sm_norm)
            raise
    if mode == 'release':
        (work / 'checksum').replace(target.with_suffix('.apk.sha256'))
    cache.publish(target, work / 'index.json')
    if grade_state is not None:
        tmp_grade = work / 'grade-cache.json'
        tmp_grade.write_text(json.dumps(grade_state, sort_keys=True), encoding='utf-8')
        tmp_grade.replace(DIST / '.grade-cache.json')
    print(f'{target}  {target.stat().st_size / 2**20:.1f} MiB')


def build(args, work):
    if args.mode == 'check':
        checks(work)
        return
    if not (ROOT / 'pack.json').is_file():
        raise ValueError('请在产品分支打包，公共分支使用 ./build.sh check')
    from cache import ImageCache
    product = Product(ROOT)
    release = args.mode == 'release'
    if not JAR.is_file() or not (BT / 'aapt2').is_file():
        raise ValueError('缺少 Android SDK 36 或 Build Tools 37.0.0，请核对 ANDROID_HOME / ANDROID_SDK_ROOT')
    start_t = time.monotonic()
    print(f'[1/7] 校验目录与来源（{product.name} {product.version}）', flush=True)
    validate(product, release)
    DIST.mkdir(exist_ok=True)
    use_cache = not args.no_cache
    webp_method = _resolve_webp_method(release)
    cache_file = DIST / ('.images-cache.json' if release else '.images-cache-debug.json')
    cache = ImageCache(cache_file, product.package, use_cache, quality=product.webp_quality, method=webp_method)
    print(f'[2/7] 准备资源与增量校色（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    grade_state, series_grade_state, norm_state = stage(
        product, work, cache, use_cache, release=release, webp_method=webp_method
    )
    print(f'[3/7] Gradle 编译打包（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    compile_app(product, work)
    print(f'[4/7] APK 签名与对齐（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    output = sign(product, work, release)
    print(f'[5/7] 逐图与安装校验（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    verify_cmd = [sys.executable, 'tests/verify.py', output]
    if product.grade:
        verify_cmd.extend(['--graded-dir', work / 'graded'])
    if norm_state is not None and (work / 'smartisan_src').is_dir():
        verify_cmd.extend(['--smartisan-norm-dir', work / 'smartisan_src'])
    run(*verify_cmd)
    print(f'[6/7] 自选包校验（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    run('bash', 'tools/verify_custom.sh', output)
    print(f'[7/7] 归档产物与文档同步（用时 {time.monotonic() - start_t:.1f}s）', flush=True)
    publish_local(product, work, args.mode, output, cache, grade_state, series_grade_state, norm_state)


if __name__ == '__main__':
    os.chdir(ROOT)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['debug', 'release', 'check'], nargs='?', default='debug')
    parser.add_argument('--no-cache', action='store_true', help='强制重新校色与编码全部图标')
    args = parser.parse_args()
    os.environ['ANDROID_HOME'] = str(SDK)
    os.environ.pop('PYTHONOPTIMIZE', None)
    os.environ['PYTHONDONTWRITEBYTECODE'] = '1'
    start = time.monotonic()
    try:
        with (ROOT / 'build.sh').open('rb') as lock:
            try:
                fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            except BlockingIOError:
                raise ValueError('该工作区正在构建，请等待完成后再试')
            with tempfile.TemporaryDirectory(dir=ROOT, prefix='.build.') as tmp:
                build(args, Path(tmp))
        print(f'完成，用时 {time.monotonic() - start:.2f} 秒')
    except (OSError, ParseError, ValueError, TypeError, subprocess.CalledProcessError, ImportError) as e:
        parser.exit(1, f'构建中止，请检查产品配置、依赖与上方错误。{e}\n')
