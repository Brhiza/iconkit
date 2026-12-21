"""Usage: python3 tests/verify.py [--graded-dir DIR] main.apk."""
import argparse
from pathlib import Path
import sys
import tempfile
import re
import subprocess
import zipfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / 'framework'))
from common import parse_appfilter, read_tsv, sdk_tools
from product import Product

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--graded-dir', type=Path, help='复用当次构建已生成的校色目录（仍抽样重算核对）')
parser.add_argument('apks', nargs='+')
cli = parser.parse_args()

assets = root / 'assets'
rows = read_tsv(assets / 'catalog.tsv')
refs = {key: original for key, name, section, pkgs, original in rows}
alias_rows = read_tsv(assets / 'aliases.tsv')
for key, source, original in alias_rows:
    refs[key] = original
# Check aapt2's final resource table, including package and alias mappings.
compat = {e.attrib['name']: e.text.split('/')[1] for e in ET.parse(root / 'res/values/package_icons.xml').iter('item')}
alias_xml = root / 'res/values/alias_icons.xml'
alias_map = {e.attrib['name']: e.text.split('/')[1] for e in ET.parse(alias_xml).iter('item')} if alias_xml.is_file() else {}
_, bt, _ = sdk_tools()
aapt = bt / 'aapt2'
manifest = ET.parse(root / 'AndroidManifest.xml')
product = Product(root)
app_id = product.package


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
        assert z.read('res/mipmap-xxhdpi-v4/ic_launcher.png') == z.read('res/drawable-nodpi-v4/toast_self.png')
        for name in ('catalog.tsv', 'aliases.tsv', 'launcher-labels.tsv'):
            if product.smartisan or name == 'launcher-labels.tsv':
                assert z.read('assets/' + name) == (assets / name).read_bytes(), name
        if (assets / 'series-icons.tsv').is_file():
            series_bytes = (assets / 'series-icons.tsv').read_bytes()
            assert z.read('assets/series-icons.tsv') == series_bytes, 'series-icons.tsv'
            for line in series_bytes.decode('utf-8').splitlines():
                if not line or line.startswith('#'):
                    continue
                target_id = line.split('\t')[3]
                assert (f'assets/series/{target_id}.webp' in names) or (f'assets/series/{target_id}.png' in names), f'APK 缺少系列图标 {target_id}'
        if product.smartisan:
            from oem import inventory
            variants = [tuple(row.split('\t')) for row in z.read('assets/official-variants.tsv').decode('utf-8').splitlines()]
            assert variants == inventory(root)[2]
            searchable = {r[4] for r in rows if r[4]} | {r[4] for r in variants}
            from official import library
            assert dict(line.split('\t') for line in z.read('assets/official-preferred.tsv').decode('utf-8').splitlines()) == library(root)[1]
            assert searchable == {p.stem for p in (assets / 'smartisan').glob('*.png')}, '锤子原版存在手选不可见的资源'
            assert '锤子原版图标版权归锤子科技所有' in z.read('assets/NOTICE.txt').decode('utf-8')
            for ref in searchable:
                assert z.read('assets/smartisan/' + ref + '.png') == (assets / 'smartisan' / (ref + '.png')).read_bytes()
        else:
            def strip_last_col(src_path, expected_cols):
                out_lines = []
                for line in src_path.read_text(encoding='utf-8').splitlines():
                    if not line:
                        continue
                    fields = line.split('\t')
                    assert len(fields) == expected_cols, src_path
                    out_lines.append('\t'.join((*fields[:-1], '')))
                return ('\n'.join(out_lines) + ('\n' if out_lines else '')).encode('utf-8')

            assert z.read('assets/catalog.tsv') == strip_last_col(assets / 'catalog.tsv', 5), 'catalog.tsv 未剥离原图列'
            assert z.read('assets/aliases.tsv') == strip_last_col(assets / 'aliases.tsv', 3), 'aliases.tsv 未剥离原图列'
            assert 'assets/official-variants.tsv' not in names
            assert 'assets/official-preferred.tsv' not in names
            assert not any(n.startswith('assets/smartisan/') for n in names), '非锤子产品不应包含 assets/smartisan/'
            assert '可选锤子原版图标版权归锤子科技所有' not in z.read('assets/NOTICE.txt').decode('utf-8')
        assert z.read('assets/no-launcher.tsv') == (assets / 'no-launcher.tsv').read_bytes()
        assert z.read('assets/drawable.xml') == (assets / 'drawable.xml').read_bytes()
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
        assert z.read("assets/appfilter.xml") == (assets / "appfilter.xml").read_bytes() == (root / "res/xml/appfilter.xml").read_bytes()
        doc = ET.fromstring(z.read('assets/appfilter.xml'))
        for node in doc.iter('item'):
            assert node.get('drawable') in refs
        assert b'com.google.android.apps.youtube.music/' in z.read('assets/appfilter.xml')
        print(path, '逐图验证通过', len(refs))
ns = '{http://schemas.android.com/apk/res/android}'
actions={i.get(ns+'name') for i in manifest.iter('action')}
assert {'org.adw.ActivityStarter.THEMES','com.novalauncher.THEME','android.intent.action.GET_CONTENT'} <= actions
assert [n.get(ns+'name') for n in manifest.iter('uses-permission')] == [
    'android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES']
assert any(n.get(ns+'name')=='com.alice.toast.UpdateActivity' and n.get(ns+'exported')=='false'
           for n in manifest.iter('activity'))
assert any(n.get(ns+'name')=='com.alice.toast.UpdateProvider' and n.get(ns+'exported')=='false'
           and n.get(ns+'grantUriPermissions')=='true'
           and n.get(ns+'authorities')==manifest.getroot().get('package')+'.updates'
           for n in manifest.iter('provider'))
assert any(n.get(ns+'name')=='com.alice.toast.Updates' and n.get(ns+'exported')=='false'
           for n in manifest.iter('receiver'))
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(['javac','--release','11','-d',tmp,root/'src/com/alice/toast/UpdatePolicy.java',
                    root/'src/com/alice/toast/UpdateFile.java',root/'tests/CheckUpdates.java'],check=True)
    subprocess.run(['java','-ea','-cp',tmp,'com.alice.toast.CheckUpdates'],check=True)

pages={'calendar_d'+str(i) for i in range(1,32)}
displayed={node.get('drawable') for node in ET.parse(assets/'drawable.xml').iter('item')}
assert displayed == {r[0] for r in rows} - pages
if product.smartisan:
    assert all(r[0] not in pages for r in rows if r[4])
assert any(i.get('prefix')=='calendar_d' for i in doc.iter('calendar'))

# 同一包可同时提供拨号和通讯录入口，不能仅按包名选择图标。
components = {i.get('component'): i.get('drawable') for i in doc.iter('item')}
for pkg in ('com.hihonor.contacts', 'com.huawei.contacts', 'com.android.contacts'):
    for activity, key in [('DialtactsActivity','icon55084832'), ('PeopleActivity','icon051c2cc1')]:
        assert components[f'ComponentInfo{{{pkg}/com.android.contacts.activities.{activity}}}'] == key
for component, key in components.items():
    if component.endswith('.PeopleActivity}'):
        assert key != 'icon55084832', component
assert components['ComponentInfo{com.google.android.GoogleCamera/com.android.camera.CameraLauncher}'] == 'icon0f7ec9a9'
assert manifest.find('queries/intent/category').get(ns+'name')=='android.intent.category.LAUNCHER'
assert components['ComponentInfo{com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity}']=='iconb24fea5f'
for row in (root/'design/components-1.2.0.tsv').read_text(encoding='utf-8').splitlines():
    package,activity,icon,_=row.split('\t')
    assert components[f'ComponentInfo{{{package}/{activity}}}']==icon

# 品牌商店与多渠道游戏允许别名，禁止不同入口相互覆盖。
bases={r[0]:r[1] for r in alias_rows}
packages={i.get('name'):i.get('drawable') for i in doc.iter('package')}
# 逐包检查主包实际指向的图标，渠道别名还原为主图。允许一包多个入口。
assert components['ComponentInfo{com.xiaofeiji.app.disk/com.xiaofeiji.app.disk.MainActivity}']=='toast_feijipan'
assert components['ComponentInfo{com.mfcloudcalculate.networkdisk/com.mfcloudcalculate.networkdisk.activity.LauncherActivity}']=='icon4fa65500'
assert len(components) == len(doc.findall('item')), '启动组件重复'
assert len(packages) == len(doc.findall('package')), '包名默认映射重复'
declared = {(pkg, key) for key, _, _, pkgs, _ in rows for pkg in pkgs.split()}
mapped = {(pkg, bases.get(key, key)) for pkg, key in packages.items()}
mapped.update((component[14:].split('/')[0], bases.get(key, key)) for component, key in components.items())
assert declared == mapped, ('目录与实际映射不一致', sorted(declared ^ mapped)[:10])
no_launcher={r.split('\t')[0] for r in (assets/'no-launcher.tsv').read_text().splitlines()}
pending={r.split('\t')[0] for r in (root/'design/package-only.tsv').read_text().splitlines()}
exact={c[14:].split('/')[0] for c in components}
for pkg in pending | no_launcher:
    assert compat.get(pkg.lower().replace('.', '_')) == bases.get(packages[pkg], packages[pkg]), pkg
for pkg in ('com.android.contacts','me.weishu.kernelsu'):
    assert pkg.replace('.', '_') not in compat, '多图入口不能强制合并'
assert not pending & no_launcher and pending | no_launcher == packages.keys() - exact
evidence = sorted((root/'design').glob('components-*.tsv'))
assert {'components-1.3.0.tsv', 'components-1.4.0.tsv', 'components-1.4.1.tsv'} <= {p.name for p in evidence}
for path in evidence:
    if path.name == 'components-1.2.0.tsv':  # 旧格式已在上面核验
        continue
    for row in path.read_text().splitlines():
        icon,package,activity,_=row.split('\t')
        if (icon, package, activity) == ('toast_self', 'com.alice.toast', 'com.alice.toast.MainActivity'):
            package = app_id  # 旧证据中的拟物自图标，在产品分支按自身包名核对。
        if activity:
            actual=components[f'ComponentInfo{{{package}/{activity}}}']
            assert bases.get(actual,actual)==icon, row
        else:
            actual=packages.get(package)
            assert bases.get(actual,actual)==icon or any(
                c.startswith('ComponentInfo{'+package+'/') and bases.get(v,v)==icon for c,v in components.items()),row
search_terms = dict(row.split('\t',1) for row in (root/'assets/search-aliases.tsv').read_text().splitlines() if row)
for release, count in [('1.6.0', 50), ('1.6.1', 25)]:
    foss = [row.split('\t') for row in (root/f'design/components-{release}.tsv').read_text().splitlines()]
    assert len({p for _,p,_,_ in foss}) == len({k for k,_,_,_ in foss}) == count
    for key, pkg, activity, source in foss:
        assert packages[pkg] == components[f'ComponentInfo{{{pkg}/{activity}}}'] == key
        assert {'开源应用',source.split()[0]} <= set(search_terms[key].split())
        if release == '1.6.1':
            assert '开源二期' in search_terms[key] and source.startswith('F-Droid ')
brand_rows = [line.split('\t') for line in (root/'design/components-1.6.2.tsv').read_text().splitlines()]
assert len({p for _,p,_,_ in brand_rows}) == 129
assert len({key for key,_,_,_ in brand_rows if '品牌专绘' in search_terms.get(key,'')}) == 25
calendar_entries = {node.get('component') for node in doc.iter('calendar')}
for key, pkg, activity, evidence in brand_rows:
    target = packages[pkg]
    assert bases.get(target, target) == key and evidence
    if key == 'iconf68411cf':
        assert f'ComponentInfo{{{pkg}/{activity}}}' in calendar_entries
# 核对本批候选的版本结论，不能把 queries 下的 LAUNCHER 当成桌面入口。
reviewed_vivo = {r.split('\t')[1] for r in (root/'design/brands-1.6.2/vivo-review.tsv').read_text().splitlines()}
vivo_ime = 'com.vivo.ai.ime.nex'
assert len(reviewed_vivo) == 14 and reviewed_vivo - {vivo_ime} <= no_launcher
assert components['ComponentInfo{com.vivo.ai.ime.nex/com.vivo.ai.ime.LaunchIconActivity}'] == 'toast_vivo_ime'
for line in (root/'design/manifests-1.6.3.tsv').read_text().splitlines():
    pkg, version, source, digest, status = line.split('\t')
    assert version and source and re.fullmatch('[a-f0-9]{64}',digest)
    if status == '无独立入口':
        assert (pkg in no_launcher) ^ (pkg in exact), pkg
    else:
        assert pkg in exact, pkg
assert sum('品牌二期' in terms for terms in search_terms.values()) == 25
assert components['ComponentInfo{com.vivo.game/com.vivo.game.gamespace.ui.GameSpaceSplashActivity}']=='icona9504baa'
assert packages['com.papegames.nn4.mi']=='os_nn4'
assert len(set(components[c] for c in components if c.startswith('ComponentInfo{com.sec.android.app.samsungapps/')))==1
assert all(p in displayed for p in refs if p.startswith('toast13_'))

# 原有启动入口、手选备选图与新渠道不能互相覆盖。
assert packages['li.songe.gkd']==components['ComponentInfo{li.songe.gkd/li.songe.gkd.MainActivity}']=='iconc6739f3e'
assert 'icon0a822cdb' in displayed
assert components['ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}']=='iconbe3df197'
assert components['ComponentInfo{com.tencent.mm/com.tencent.mm.WeChatActivity}']=='iconbe3df197'
assert components['ComponentInfo{com.xiaomi.midrop/com.xiaomi.midrop.HomeActivity}']=='toast_shareme'
assert packages['com.baseus.intelligent']=='toast_baseus'
assert components['ComponentInfo{com.baseus.intelligent/com.baseus.intelligent.view.SplashNewActivity}']=='toast_baseus'
for activity in ('PadIconSplashActivity','SplashActivity'):
    assert components[f'ComponentInfo{{my.maya.android/com.ss.android.ugc.aweme.splash.{activity}}}']=='toast_duoshan'
assert 'ComponentInfo{com.xiaomi.midrop/app.lawnchair.LawnchairLauncher}' not in components
for key in ['toast_lsposed','toast_lspatch','toast_hyperceiler','icond5d6f462','icona0e6232f','iconf6576c14']:
    assert key in displayed and any(k==key and section=='玩机工具' for k,_,section,*_ in rows)

search_aliases=dict(r.split('\t') for r in (assets/'search-aliases.tsv').read_text().splitlines())
root_icons={k for k,v in search_aliases.items() if 'Root 管理器' in v}
assert len(root_icons)>=17 and root_icons <= displayed
assert all(c=='玩机工具' for k,_,c,*_ in rows if k in root_icons)
assert 'ReSukiSU' in search_aliases['os_bakasu']
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.ui.MainActivity}']=='toast13_4_15'
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.MainActivityKowsu}']=='toast_root_kowsu'
assert components['ComponentInfo{me.weishu.kernelsu/me.weishu.kernelsu.MainActivityOfficial}']=='toast13_4_15'
assert 'me.weishu.kernelsu' not in packages

# The white plate belongs only to the platform launcher. Themes use the foreground.
adaptive=ET.parse(root/'res/mipmap-anydpi-v26/ic_launcher.xml')
assert adaptive.find('background').get(ns+'drawable')=='@android:color/white'
assert adaptive.find('foreground/inset').get(ns+'drawable')=='@drawable/toast_self'
providers = {}
for provider in manifest.iter('provider'):
    name = provider.get(ns+'name')
    if name.startswith('.'):
        name = app_id + name
    assert provider.get(ns+'exported') == 'false' and provider.get(ns+'grantUriPermissions') == 'true'
    providers[provider.get(ns+'authorities')] = name
assert providers == {app_id+'.'+key: 'com.alice.toast.'+name for key, name in
                     [('icons','MainActivity$IconProvider'),('updates','UpdateProvider'),('feedback','FeedbackProvider')]}
assert components['ComponentInfo{'+app_id+'/com.alice.toast.MainActivity}']=='toast_self'
for attr in ('icon','roundIcon'):
    assert manifest.find('application').get(ns+attr)=='@mipmap/ic_launcher'
assert packages[app_id]==compat[app_id.replace('.','_')]=='toast_self'
assert manifest.find('application').get(ns+'resizeableActivity')=='true', '未启用折叠屏 resizeableActivity'
for act in manifest.iter('activity'):
    cfg=act.get(ns+'configChanges','')
    assert {'orientation','screenSize','screenLayout','smallestScreenSize','keyboardHidden'} <= set(cfg.split('|')), act.get(ns+'name')
if product.style == 'sugar':
    assert components['ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}']=='toast_self'
    assert packages['com.alice.toast']==compat['com_alice_toast']=='toast_self'
assert 'toast_self' in displayed
