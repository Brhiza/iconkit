"""Usage: python3 tests/verify.py [--graded-dir DIR] main.apk."""
import argparse
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / 'framework'))
from common import component_package, parse_appfilter, read_tsv, sdk_tools
from pack_data import materialize
from product import Product

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--graded-dir', type=Path, help='复用当次构建已生成的校色目录（仍抽样重算核对）')
parser.add_argument('--smartisan-norm-dir', type=Path, help='复用当次构建已生成的归一化原版 PNG 目录（抽样核对）')
parser.add_argument('apks', nargs='+')
cli = parser.parse_args()

assets = root / 'assets'
product = Product(root)
app_id = product.package
mat = materialize(root, product)

master_rows = read_tsv(assets / 'catalog.tsv')
master_alias_rows = read_tsv(assets / 'aliases.tsv')
refs = {r[0]: r[4] for r in mat.catalog_rows}
for k, source, original in mat.alias_rows:
    refs[k] = original
master_refs = {r[0]: r[4] for r in master_rows}
for k, source, original in master_alias_rows:
    master_refs[k] = original

compat = mat.compat_map
alias_map = mat.alias_map
_, bt, _ = sdk_tools()
aapt = bt / 'aapt2'
manifest = ET.parse(root / 'AndroidManifest.xml')


def verify_graded_dir(graded_dir):
    all_pngs = sorted(p.name for p in (root / 'res/drawable-nodpi').glob('*.png'))
    if not all_pngs:
        raise ValueError('源图目录为空')
    step = max(1, len(all_pngs) // 31)
    sample = sorted({'toast_self.png', *all_pngs[::step][:31]})
    with tempfile.TemporaryDirectory() as tmp:
        lst = Path(tmp) / 'sample.txt'
        lst.write_text('\n'.join(sample) + '\n', encoding='utf-8')
        subprocess.run(['java', '-Djava.awt.headless=true', 'tools/Grade.java', 'build', tmp, '@' + str(lst)],
                       cwd=root, check=True)
        for name in sample:
            if (Path(tmp) / name).read_bytes() != (graded_dir / name).read_bytes():
                raise ValueError(f'校色缓存抽样不一致：{name}')


def _tsv_bytes(rows):
    return ('\n'.join('\t'.join(r) for r in rows) + ('\n' if rows else '')).encode('utf-8')


for path in cli.apks:
    assert subprocess.check_output([aapt, 'dump', 'packagename', path], text=True).strip() == app_id
    table = subprocess.check_output([aapt, 'dump', 'resources', path], text=True)
    compiled = dict(re.findall(r'resource 0x[0-9a-f]+ drawable/(\w+)\s+\(\) @drawable/(\w+)', table))
    assert all(compiled.get(key) == value for key, value in compat.items()), '主包包名别名未正确编译'
    assert all(compiled.get(key) == value for key, value in alias_map.items()), '主包图标别名未正确编译'

    with zipfile.ZipFile(path) as z:
        names = set(z.namelist())
        assert len(names) == len(z.namelist())
        assert 'res/xml/appfilter.xml' in names
        assert 'res/mipmap-anydpi-v26/ic_launcher.xml' in names
        assert 'res/raw/reward_qr.png' in names, 'APK 缺少内置赞赏码 res/raw/reward_qr.png'
        assert z.read('res/mipmap-xxhdpi-v4/ic_launcher.png') == z.read('res/drawable-nodpi-v4/toast_self.png')
        assert z.read('assets/catalog.tsv') == _tsv_bytes(mat.catalog_rows), 'catalog.tsv'
        assert z.read('assets/aliases.tsv') == _tsv_bytes(mat.alias_rows), 'aliases.tsv'
        assert z.read('assets/launcher-labels.tsv') == _tsv_bytes(mat.launcher_labels_rows), 'launcher-labels.tsv'
        assert z.read('assets/search-aliases.tsv') == _tsv_bytes(mat.search_aliases_rows), 'search-aliases.tsv'
        if mat.series_rows:
            assert z.read('assets/series-icons.tsv') == _tsv_bytes(mat.series_rows), 'series-icons.tsv'
            expected_series = {row[3] for row in mat.series_rows}
            for target_id in expected_series:
                assert (f'assets/series/{target_id}.webp' in names) or (f'assets/series/{target_id}.png' in names), f'APK 缺少系列图标 {target_id}'
            if not product.grade and (assets / 'series').is_dir():
                subprocess.run([sys.executable, '-c',
                    'import sys; sys.path.insert(0, "framework"); from icon_resources import verify; '
                    'verify(sys.argv[1], __import__("pathlib").Path(sys.argv[2]), apk_prefix="assets/series/", expected_stems=set(sys.argv[3].split()))',
                    str(Path(path).resolve()), str((assets / 'series').resolve()), ' '.join(sorted(expected_series))],
                    cwd=root, check=True)
        if mat.region_series_rows:
            assert 'assets/region-series.tsv' in names, 'APK 缺少 assets/region-series.tsv'
            assert z.read('assets/region-series.tsv') == _tsv_bytes(mat.region_series_rows), 'region-series.tsv 不一致'
        if product.smartisan and product.has_originals_data():
            variants = [tuple(row.split('\t')) for row in z.read('assets/official-variants.tsv').decode('utf-8').splitlines() if row]
            assert variants == mat.official_variants, 'official-variants.tsv 不一致'
            searchable = {r[4] for r in mat.catalog_rows if r[4]} | {r[2] for r in mat.alias_rows if r[2]} | {r[4] for r in variants}
            actual_pref = dict(line.split('\t') for line in z.read('assets/official-preferred.tsv').decode('utf-8').splitlines() if line)
            assert actual_pref == mat.official_preferred, 'official-preferred.tsv 不一致'
            assert searchable == mat.smartisan_refs, '原版存在手选不可见的资源'
            apk_sm = {
                Path(n).stem for n in names
                if n.startswith('assets/smartisan/') and '/' not in n[len('assets/smartisan/'):] and n.endswith(('.png', '.webp'))
            }
            assert apk_sm == mat.smartisan_refs, 'APK assets/smartisan/ 与预期集合不一致'
            assert product.originals_copyright in z.read('assets/NOTICE.txt').decode('utf-8')
            if product.has_custom_originals():
                import icon_resources
                icon_resources.verify(Path(path).resolve(), assets / 'smartisan',
                                      apk_prefix='assets/smartisan/', expected_stems=mat.smartisan_refs)
            elif cli.smartisan_norm_dir is not None:
                import icon_resources
                import originals_scale
                sorted_refs = sorted(mat.smartisan_refs)
                step = max(1, len(sorted_refs) // 31)
                for ref in sorted_refs[::step][:32]:
                    expected = originals_scale.normalize_bytes((assets / 'smartisan' / (ref + '.png')).read_bytes(), product.style)
                    actual = (cli.smartisan_norm_dir / (ref + '.png')).read_bytes()
                    assert actual == expected, f'归一化原版缓存抽样不一致：{ref}'
                icon_resources.verify(Path(path).resolve(), cli.smartisan_norm_dir.resolve(),
                                      apk_prefix='assets/smartisan/', expected_stems=mat.smartisan_refs)
            else:
                from concurrent.futures import ThreadPoolExecutor
                import icon_resources
                import originals_scale

                with tempfile.TemporaryDirectory() as norm_tmp:
                    norm_dir = Path(norm_tmp)
                    def _write_norm(ref):
                        expected = originals_scale.normalize_bytes(
                            (assets / 'smartisan' / (ref + '.png')).read_bytes(), product.style
                        )
                        (norm_dir / (ref + '.png')).write_bytes(expected)
                    with ThreadPoolExecutor(max_workers=8) as pool:
                        list(pool.map(_write_norm, sorted(mat.smartisan_refs)))
                    icon_resources.verify(Path(path).resolve(), norm_dir,
                                          apk_prefix='assets/smartisan/', expected_stems=mat.smartisan_refs)
        elif product.smartisan:
            assert 'assets/official-variants.tsv' in names
            assert 'assets/official-preferred.tsv' in names
            assert z.read('assets/official-variants.tsv') == b''
            assert z.read('assets/official-preferred.tsv') == b''
            assert not any(n.startswith('assets/smartisan/') for n in names), '空原版槽位不应包含预置原图'
            assert product.originals_copyright in z.read('assets/NOTICE.txt').decode('utf-8')
        else:
            assert 'assets/official-variants.tsv' not in names
            assert 'assets/official-preferred.tsv' not in names
            assert not any(n.startswith('assets/smartisan/') for n in names), '非原版产品不应包含 assets/smartisan/'
            assert '可选锤子原版图标版权归锤子科技所有' not in z.read('assets/NOTICE.txt').decode('utf-8')
        assert z.read('assets/no-launcher.tsv') == _tsv_bytes(mat.no_launcher_rows)
        assert z.read('assets/drawable.xml') == mat.drawable_xml_bytes
        assert {'assets/custom_base.dat', 'assets/custom_webp.dat'} <= names
        for tpl in ('assets/custom_base.dat', 'assets/custom_webp.dat'):
            raw = z.read(tpl)
            assert raw.startswith(b'TPL1'), tpl
            assert b'PK\x03\x04' not in raw and b'dex\n' not in raw, tpl
        assert 'classes.dex' in names
        assert not any(n.endswith(('.apk', '.pk8', '.jks', '.keystore')) for n in names)
        if not product.grade:
            subprocess.run([sys.executable, 'framework/icon_resources.py', 'verify', Path(path).resolve(),
                            root / 'res/drawable-nodpi'], cwd=root, check=True)
        elif cli.graded_dir is not None:
            verify_graded_dir(cli.graded_dir)
            subprocess.run([sys.executable, 'framework/icon_resources.py', 'verify', Path(path).resolve(),
                            cli.graded_dir.resolve()], cwd=root, check=True)
        else:
            with tempfile.TemporaryDirectory() as expected:
                subprocess.run(['java', '-Djava.awt.headless=true', 'tools/Grade.java', 'build', expected],
                               cwd=root, check=True)
                subprocess.run([sys.executable, 'framework/icon_resources.py', 'verify', Path(path).resolve(),
                                expected], cwd=root, check=True)
        assert z.read('assets/appfilter.xml') == mat.appfilter_bytes == z.read('res/xml/appfilter.xml') or (
            z.read('assets/appfilter.xml') == mat.appfilter_bytes
        )
        doc = ET.fromstring(z.read('assets/appfilter.xml'))
        for node in doc.iter('item'):
            assert node.get('drawable') in refs
        if not mat.is_sparse:
            assert b'com.google.android.apps.youtube.music/' in z.read('assets/appfilter.xml')
        apk_components = {i.get('component'): i.get('drawable') for i in doc.iter('item')}
        apk_packages = {i.get('name'): i.get('drawable') for i in doc.iter('package')}
        assert apk_components[f'ComponentInfo{{{app_id}/com.alice.toast.MainActivity}}'] == 'toast_self'
        assert apk_packages[app_id] == compat[app_id.replace('.', '_')] == 'toast_self'
        displayed = {node.get('drawable') for node in ET.fromstring(z.read('assets/drawable.xml')).iter('item')}
        pages = {'calendar_d' + str(i) for i in range(1, 32)}
        assert displayed == {r[0] for r in mat.catalog_rows} - pages
        if product.smartisan:
            assert all(r[0] not in pages for r in mat.catalog_rows if r[4])
        if pages <= mat.available_ids:
            assert any(i.get('prefix') == 'calendar_d' for i in doc.iter('calendar'))
        else:
            assert not list(doc.iter('calendar')), '稀疏包在日期页未齐时不应声明悬空 calendar'
        assert 'toast_self' in displayed
        print(path, '逐图验证通过', len(refs), '(稀疏模式)' if mat.is_sparse else '')

ns = '{http://schemas.android.com/apk/res/android}'
actions = {i.get(ns + 'name') for i in manifest.iter('action')}
assert {'org.adw.ActivityStarter.THEMES', 'com.novalauncher.THEME', 'android.intent.action.GET_CONTENT'} <= actions
assert [n.get(ns + 'name') for n in manifest.iter('uses-permission')] == [
    'android.permission.INTERNET', 'android.permission.REQUEST_INSTALL_PACKAGES']
assert any(n.get(ns + 'name') == 'com.alice.toast.UpdateActivity' and n.get(ns + 'exported') == 'false'
           for n in manifest.iter('activity'))
assert any(n.get(ns + 'name') == 'com.alice.toast.UpdateProvider' and n.get(ns + 'exported') == 'false'
           and n.get(ns + 'grantUriPermissions') == 'true'
           and n.get(ns + 'authorities') == manifest.getroot().get('package') + '.updates'
           for n in manifest.iter('provider'))
assert any(n.get(ns + 'name') == 'com.alice.toast.Updates' and n.get(ns + 'exported') == 'false'
           for n in manifest.iter('receiver'))
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(['javac', '--release', '11', '-d', tmp, root / 'src/com/alice/toast/UpdatePolicy.java',
                    root / 'src/com/alice/toast/UpdateFile.java', root / 'tests/CheckUpdates.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'com.alice.toast.CheckUpdates'], check=True)

# Validate master adaptation tables and historical component evidence regardless of sparse artwork.
master_doc = ET.parse(assets / 'appfilter.xml').getroot()
master_displayed = {r[0] for r in master_rows} - {'calendar_d' + str(i) for i in range(1, 32)}
components = {i.get('component'): i.get('drawable') for i in master_doc.iter('item')}
for pkg in ('com.hihonor.contacts', 'com.huawei.contacts', 'com.android.contacts'):
    for activity, key in [('DialtactsActivity', 'icon55084832'), ('PeopleActivity', 'icon051c2cc1')]:
        assert components[f'ComponentInfo{{{pkg}/com.android.contacts.activities.{activity}}}'] == key
for component, key in components.items():
    if component.endswith('.PeopleActivity}'):
        assert key != 'icon55084832', component
assert components['ComponentInfo{com.google.android.GoogleCamera/com.android.camera.CameraLauncher}'] == 'icon0f7ec9a9'
assert manifest.find('queries/intent/category').get(ns + 'name') == 'android.intent.category.LAUNCHER'
assert components['ComponentInfo{com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity}'] == 'iconb24fea5f'
hist_rows = [row.split('\t') for row in (root / 'design/evidence/components-historical.tsv').read_text(encoding='utf-8').splitlines() if row]
hist_by_tag = {}
for row in hist_rows:
    icon, package, activity, note, tag = row
    hist_by_tag.setdefault(tag, []).append((icon, package, activity, note))
for icon, package, activity, _ in hist_by_tag['1.2.0']:
    assert components[f'ComponentInfo{{{package}/{activity}}}'] == icon

bases = {r[0]: r[1] for r in master_alias_rows}
packages = {i.get('name'): i.get('drawable') for i in master_doc.iter('package')}
assert components['ComponentInfo{com.xiaofeiji.app.disk/com.xiaofeiji.app.disk.MainActivity}'] == 'toast_feijipan'
assert components['ComponentInfo{com.mfcloudcalculate.networkdisk/com.mfcloudcalculate.networkdisk.activity.LauncherActivity}'] == 'icon4fa65500'
assert len(components) == len(master_doc.findall('item')), '启动组件重复'
assert len(packages) == len(master_doc.findall('package')), '包名默认映射重复'
declared = {(pkg, key) for key, _, _, pkgs, _ in master_rows for pkg in pkgs.split()}
mapped = {(pkg, bases.get(key, key)) for pkg, key in packages.items()}
mapped.update((component_package(component), bases.get(key, key)) for component, key in components.items())
assert declared == mapped, ('主目录与实际映射不一致', sorted(declared ^ mapped)[:10])
no_launcher = {r.split('\t')[0] for r in (assets / 'no-launcher.tsv').read_text(encoding='utf-8').splitlines() if r}
pending = {r.split('\t')[0] for r in mat.master_package_only if r}
exact = {component_package(c) for c in components}
assert not pending & no_launcher and pending | no_launcher == packages.keys() - exact
assert {'1.3.0', '1.4.0', '1.4.1'} <= hist_by_tag.keys()
evidence_rows = [(i, p, a, n) for r in hist_rows for i, p, a, n, tag in [r] if tag != '1.2.0']
for ev_name in ('components-oem.tsv', 'components-feedback.tsv'):
    for line in (root / 'design/evidence' / ev_name).read_text(encoding='utf-8').splitlines():
        if line:
            parts = line.split('\t')
            evidence_rows.append((parts[0], parts[1], parts[2], parts[3]))
for icon, package, activity, note in evidence_rows:
    if (icon, package, activity) == ('toast_self', 'com.alice.toast', 'com.alice.toast.MainActivity'):
        if f'ComponentInfo{{{package}/{activity}}}' not in components:
            package = app_id
    if activity:
        actual = components[f'ComponentInfo{{{package}/{activity}}}']
        assert bases.get(actual, actual) == icon, (icon, package, activity, note)
    else:
        actual = packages.get(package)
        assert bases.get(actual, actual) == icon or any(
            c.startswith('ComponentInfo{' + package + '/') and bases.get(v, v) == icon for c, v in components.items()), (icon, package, activity, note)
search_terms = dict(row.split('\t', 1) for row in (root / 'assets/search-aliases.tsv').read_text(encoding='utf-8').splitlines() if row)
for release, count in [('1.6.0', 50), ('1.6.1', 25)]:
    foss = hist_by_tag[release]
    assert len({p for _, p, _, _ in foss}) == len({k for k, _, _, _ in foss}) == count
    for key, pkg, activity, source in foss:
        assert packages[pkg] == components[f'ComponentInfo{{{pkg}/{activity}}}'] == key
        assert {'开源应用', source.split()[0]} <= set(search_terms[key].split())
        if release == '1.6.1':
            assert '开源二期' in search_terms[key] and source.startswith('F-Droid ')
brand_rows = hist_by_tag['1.6.2']
assert len({p for _, p, _, _ in brand_rows}) == 129
assert len({key for key, _, _, _ in brand_rows if '品牌专绘' in search_terms.get(key, '')}) == 25
calendar_entries = {node.get('component') for node in master_doc.iter('calendar')}
for key, pkg, activity, evidence_txt in brand_rows:
    target = packages[pkg]
    assert bases.get(target, target) == key and evidence_txt
    if key == 'iconf68411cf':
        assert f'ComponentInfo{{{pkg}/{activity}}}' in calendar_entries
reviewed_vivo = {r.split('\t')[1] for r in (root / 'design/evidence/vivo-review.tsv').read_text(encoding='utf-8').splitlines() if r}
vivo_ime = 'com.vivo.ai.ime.nex'
assert len(reviewed_vivo) == 14 and reviewed_vivo - {vivo_ime} <= no_launcher
assert components['ComponentInfo{com.vivo.ai.ime.nex/com.vivo.ai.ime.LaunchIconActivity}'] == 'toast_vivo_ime'
for line in (root / 'design/evidence/manifests.tsv').read_text(encoding='utf-8').splitlines():
    pkg, version, source, digest, status = line.split('\t')
    assert version and source and re.fullmatch('[a-f0-9]{64}', digest)
    if status == '无独立入口':
        assert (pkg in no_launcher) ^ (pkg in exact), pkg
    else:
        assert pkg in exact, pkg
assert sum('品牌二期' in terms for terms in search_terms.values()) == 25
assert components['ComponentInfo{com.vivo.game/com.vivo.game.gamespace.ui.GameSpaceSplashActivity}'] == 'icona9504baa'
assert packages['com.papegames.nn4.mi'] == 'os_nn4'
assert len(set(components[c] for c in components if c.startswith('ComponentInfo{com.sec.android.app.samsungapps/'))) == 1
assert all(p in master_displayed for p in master_refs if p.startswith('toast13_'))

assert packages['li.songe.gkd'] == components['ComponentInfo{li.songe.gkd/li.songe.gkd.MainActivity}'] == 'iconc6739f3e'
assert 'icon0a822cdb' in master_displayed
assert components['ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}'] == 'iconbe3df197'
assert components['ComponentInfo{com.tencent.mm/com.tencent.mm.WeChatActivity}'] == 'iconbe3df197'
assert components['ComponentInfo{com.xiaomi.midrop/com.xiaomi.midrop.HomeActivity}'] == 'toast_shareme'
assert packages['com.baseus.intelligent'] == 'toast_baseus'
assert components['ComponentInfo{com.baseus.intelligent/com.baseus.intelligent.view.SplashNewActivity}'] == 'toast_baseus'
for activity in ('PadIconSplashActivity', 'SplashActivity'):
    assert components[f'ComponentInfo{{my.maya.android/com.ss.android.ugc.aweme.splash.{activity}}}'] == 'toast_duoshan'
assert 'ComponentInfo{com.xiaomi.midrop/app.lawnchair.LawnchairLauncher}' not in components
for key in ['toast_lsposed', 'toast_lspatch', 'toast_hyperceiler', 'icond5d6f462', 'icona0e6232f', 'iconf6576c14']:
    assert key in master_displayed and any(k == key and section == '玩机工具' for k, _, section, *_ in master_rows)

search_aliases = dict(r.split('\t') for r in (assets / 'search-aliases.tsv').read_text(encoding='utf-8').splitlines() if r)
root_icons = {k for k, v in search_aliases.items() if 'Root 管理器' in v}
assert len(root_icons) >= 17 and root_icons <= master_displayed
assert all(c == '玩机工具' for k, _, c, *_ in master_rows if k in root_icons)
assert 'ReSukiSU' in search_aliases['os_bakasu']
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.ui.MainActivity}'] == 'toast13_4_15'
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.MainActivityKowsu}'] == 'toast_root_kowsu'
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.MainActivityOfficial}'] == 'toast13_4_15'
assert 'me.weishu.kernelsu' not in packages

adaptive = ET.parse(root / 'res/mipmap-anydpi-v26/ic_launcher.xml')
assert adaptive.find('background').get(ns + 'drawable') == '@android:color/white'
assert adaptive.find('foreground/inset').get(ns + 'drawable') == '@drawable/toast_self'
providers = {}
for provider in manifest.iter('provider'):
    name = provider.get(ns + 'name')
    if name.startswith('.'):
        name = app_id + name
    assert provider.get(ns + 'exported') == 'false' and provider.get(ns + 'grantUriPermissions') == 'true'
    providers[provider.get(ns + 'authorities')] = name
assert providers == {app_id + '.' + key: 'com.alice.toast.' + name for key, name in
                     [('icons', 'MainActivity$IconProvider'), ('updates', 'UpdateProvider'), ('feedback', 'FeedbackProvider')]}
for attr in ('icon', 'roundIcon'):
    assert manifest.find('application').get(ns + attr) == '@mipmap/ic_launcher'
assert manifest.find('application').get(ns + 'resizeableActivity') == 'true', '未启用折叠屏 resizeableActivity'
for act in manifest.iter('activity'):
    cfg = act.get(ns + 'configChanges', '')
    assert {'orientation', 'screenSize', 'screenLayout', 'smallestScreenSize', 'keyboardHidden'} <= set(cfg.split('|')), act.get(ns + 'name')
