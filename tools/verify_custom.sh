#!/usr/bin/env bash
# Usage: bash tools/verify_custom.sh dist/toast-icon-pack-<version>.apk
set -euo pipefail
cd "$(dirname "$0")/.."
source_apk="${1:?请提供吐司主包 APK}"
bt="$(python3 -c "import sys; sys.path.insert(0, 'framework'); from common import sdk_tools; print(sdk_tools()[1])")"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

read -r smartisan sparse pick_a pick_b first_alias < <(python3 - "$tmp/package-only.tsv" <<'PY'
import sys
from pathlib import Path
sys.path.insert(0, 'framework')
from product import Product
from pack_data import materialize

product = Product('.')
mat = materialize('.', product)
Path(sys.argv[1]).write_text('\n'.join(mat.active_package_only) + ('\n' if mat.active_package_only else ''), encoding='utf-8')
ids = sorted(mat.available_ids)
pick_a = 'iconbe3df197' if 'iconbe3df197' in mat.available_ids else ids[0]
pick_b = 'iconc0cc5517' if 'iconc0cc5517' in mat.available_ids else ids[-1]
first_alias = next(iter(sorted(mat.alias_map)), '-')
print(1 if product.smartisan else 0, 1 if mat.is_sparse else 0, pick_a, pick_b, first_alias)
PY
)

export TEST_PASSWORD="$(openssl rand -hex 24)"
keytool -genkeypair -alias test -keyalg RSA -keysize 2048 -keystore "$tmp/test.p12" -storetype PKCS12 \
  -storepass:env TEST_PASSWORD -dname "CN=TransientTest" -validity 1 >/dev/null
cat >"$tmp/Check.java" <<'JAVA'
package com.alice.toast;
import iconkit.PackMapping;
import iconkit.ApkV2Signer;
import java.io.*;
import java.security.*;
import java.util.*;
public class Check {
    public static void main(String[] args) throws Exception {
        File dir=new File(args[1]), unsigned=new File(dir,"test.unsigned");
        boolean smartisan="1".equals(args[2]);
        boolean sparse="1".equals(args[3]);
        String pickA=args[4], pickB=args[5];
        Map<String,String> choices=new LinkedHashMap<>();
        choices.put("com.bbk.calendar/.MainActivity","t/"+pickA);
        choices.put("com.tencent.mm/com.tencent.mm.ui.LauncherUI","t/"+pickB);
        if(smartisan && !sparse) choices.put("net.test.data/.One","s/s_7c5bef4db09e4f29884bbba9eb28469c");
        Set<String> launchers=new LinkedHashSet<>();
        if(!sparse) {
            launchers.add("com.tencent.ima/com.tencent.ima.TestAlias");
            launchers.add("com.android.contacts/com.android.contacts.TestAlias");
            Map<String,String> probes=new LinkedHashMap<>();
            try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(args[0]);
                BufferedReader nl=new BufferedReader(new InputStreamReader(apk.getInputStream(apk.getEntry("assets/no-launcher.tsv")),"UTF-8"))) {
                for(String row;(row=nl.readLine())!=null;) {
                    if(row.isEmpty()) continue;
                    String pkg=row.split("\t")[0];
                    probes.put(pkg+"/"+pkg+".ToastProbe",pkg);
                }
            }
            for(String row:java.nio.file.Files.readAllLines(new File(dir,"package-only.tsv").toPath())) {
                if(row.isEmpty()) continue;
                String pkg=row.split("\t")[0];
                probes.put(pkg+"/"+pkg+".ToastProbe",pkg);
            }
            try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(args[0]);
                InputStream xml=apk.getInputStream(apk.getEntry("assets/appfilter.xml"))) {
                PackMapping mapping=new PackMapping(xml,Collections.emptyMap(),Collections.emptyMap(),probes.keySet());
                if(!mapping.autoMatched().equals(probes.keySet())) throw new AssertionError("仅包名自动匹配不完整");
            }
            Map<String,String> reported=new LinkedHashMap<>();
            Map<String,String> exactMap=new LinkedHashMap<>();
            try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(args[0]);
                InputStream xml=apk.getInputStream(apk.getEntry("assets/appfilter.xml"))) {
                PackMapping baseMap=new PackMapping(xml,Collections.emptyMap(),Collections.emptyMap(),Collections.emptySet());
                for(String row:java.nio.file.Files.readAllLines(new File("design/evidence/components-historical.tsv").toPath())) {
                    String[] fields=row.split("\t");
                    if(fields.length<5 || "1.2.0".equals(fields[4]) || fields[2].isEmpty()) continue;
                    String id=fields[1]+"/"+fields[2];
                    String mapped=baseMap.drawableFor(id);
                    if(fields[0].equals(mapped)) {
                        reported.put(id,fields[0]);
                        if(reported.size()>=20) break;
                    }
                }
            }
            try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(args[0]);
                InputStream xml=apk.getInputStream(apk.getEntry("assets/appfilter.xml"))) {
                PackMapping mapping=new PackMapping(xml,Collections.emptyMap(),Collections.emptyMap(),reported.keySet());
                if(reported.isEmpty() || !mapping.autoMatched().isEmpty()) throw new AssertionError("反馈入口仍依赖包名匹配");
                reported.forEach((id,key)->{
                    if(!key.equals(mapping.drawableFor(id))) throw new AssertionError(id);
                });
            }
            launchers.addAll(reported.keySet());
            launchers.addAll(probes.keySet());
        }
        String localId="00000000-0000-4000-8000-000000000001";
        try(java.util.zip.ZipFile src=new java.util.zip.ZipFile(args[0]);
            InputStream png=src.getInputStream(src.getEntry("res/drawable-nodpi-v4/toast_self.png"))) {
            if(smartisan) {
                Map<String,String> archive=new LinkedHashMap<>();
                try(BufferedReader in=new BufferedReader(new InputStreamReader(
                        src.getInputStream(src.getEntry("assets/official-preferred.tsv")),"UTF-8"))) {
                    for(String line;(line=in.readLine())!=null;) {
                        if(line.isEmpty()) continue;
                        String[] pair=line.split("\t");
                        if(pair[0].endsWith("/")) archive.put(pair[0]+"test.VisibleEntry",pair[1]);
                    }
                }
                PackMapping on=new PackWriter().prepare(src,true,Map.of(),archive.keySet(),null,new HashMap<>());
                PackMapping off=new PackWriter().prepare(src,false,Map.of(),archive.keySet(),null,new HashMap<>());
                Map<String,String> theme=on.themeIcons(archive.keySet(),new HashSet<>());
                for(Map.Entry<String,String> pair:archive.entrySet()) {
                    String id=pair.getKey(),ref=pair.getValue();
                    if(!ref.equals(on.drawableFor(id)) || off.drawableFor(id)!=null
                            || !ref.equals(theme.get(id.substring(0,id.indexOf('/'))))) throw new AssertionError(id);
                }
                System.out.println("锤子补充库单入口模拟与主题映射通过 "+archive.size());
            } else {
                if(src.getEntry("assets/official-preferred.tsv")!=null)
                    throw new AssertionError("非锤子产品不应含 official-preferred.tsv");
                if(src.stream().anyMatch(e->e.getName().startsWith("assets/smartisan/")))
                    throw new AssertionError("非锤子产品不应含 assets/smartisan/");
            }
            java.nio.file.Files.copy(png,new File(dir,localId+".png").toPath());
        }
        choices.put("net.test.local/.Main","u/"+localId);
        new PackWriter().build(args[0],unsigned,true,choices,launchers,msg->{},null,dir);
        // Verify deviceOnly=true + synthetic RegionSeries slot rendering using a real mapped entry from appfilter.xml.
        String realComp = null, realPkg = null, realDrawable = null;
        try(java.util.zip.ZipFile src=new java.util.zip.ZipFile(args[0]);
            InputStream xml=src.getInputStream(src.getEntry("assets/appfilter.xml"))) {
            javax.xml.parsers.DocumentBuilderFactory dbf=javax.xml.parsers.DocumentBuilderFactory.newInstance();
            org.w3c.dom.Document doc=dbf.newDocumentBuilder().parse(xml);
            org.w3c.dom.NodeList nodes=doc.getElementsByTagName("item");
            for(int i=0;i<nodes.getLength();i++) {
                org.w3c.dom.Element el=(org.w3c.dom.Element)nodes.item(i);
                String comp=el.getAttribute("component");
                String draw=el.getAttribute("drawable");
                if(comp==null || draw==null || draw.isEmpty() || "toast_self".equals(draw) || draw.startsWith("calendar_d")) continue;
                if(!comp.startsWith("ComponentInfo{") || !comp.endsWith("}")) continue;
                if(src.getEntry("res/drawable-nodpi-v4/"+draw+".png")==null
                        && src.getEntry("res/drawable-nodpi-v4/"+draw+".webp")==null) continue;
                String flat=comp.substring(14,comp.length()-1);
                int slash=flat.indexOf('/');
                if(slash<=0) continue;
                realComp=flat;
                realPkg=flat.substring(0,slash);
                realDrawable=draw;
                break;
            }
        }
        if(realComp==null) {
            if(sparse) {
                System.out.println("稀疏开发包暂无非占位真实映射，跳过 RegionSeries 实图回调校验");
            } else {
                throw new AssertionError("未找到可用于 RegionSeries 测试的真实映射");
            }
        } else {
            File deviceOnlyOut=new File(dir,"device-only.unsigned");
            Map<String,String> regionOverrides=new LinkedHashMap<>();
            String regionKey=RegionSeries.syntheticId(realDrawable,"京");
            regionOverrides.put(realPkg+"/"+realDrawable,regionKey);
            Set<String> deviceLaunchers=new LinkedHashSet<>();
            deviceLaunchers.add(realComp);
            deviceLaunchers.add("net.test.local/.Main");
            final String expectedBase=realDrawable;
            final boolean[] regionHit=new boolean[1];
            int deviceCount=new PackWriter().build(args[0],deviceOnlyOut,false,regionOverrides,
                    Map.of("net.test.local/.Main","u/"+localId),deviceLaunchers,msg->{},null,dir,null,true,
                    (baseId,baseStream,badge,selKey,transform,out)->{
                        if(expectedBase.equals(baseId) && "京".equals(badge)) regionHit[0]=true;
                        baseStream.transferTo(out);
                    });
            if(deviceCount<2) throw new AssertionError("deviceOnly + region 输出图标数异常: "+deviceCount);
            if(!regionHit[0]) throw new AssertionError("deviceOnly + region 未命中真实 RegionSeries 渲染回调: "+realComp);
            try(java.util.zip.ZipFile dz=new java.util.zip.ZipFile(deviceOnlyOut)) {
                if(dz.getEntry("res/drawable-nodpi-v4/toast_local_0.png")==null
                        || dz.getEntry("res/drawable-nodpi-v4/toast_local_1.png")==null) {
                    throw new AssertionError("deviceOnly + region 缺少槽位图像");
                }
            }
        }
        KeyStore store=KeyStore.getInstance("PKCS12");
        char[] password=System.getenv("TEST_PASSWORD").toCharArray();
        try(InputStream p=new FileInputStream(new File(dir,"test.p12"))) {store.load(p,password);}
        try(OutputStream out=new FileOutputStream(new File(dir,"test.apk"))) {
            ApkV2Signer.sign(unsigned,out,(PrivateKey)store.getKey("test",password),store.getCertificate("test").getEncoded());
        }
    }
}
JAVA
javac --release 11 -encoding UTF-8 -d "$tmp" framework/src/iconkit/*.java src/com/alice/toast/PackWriter.java src/com/alice/toast/RegionSeries.java "$tmp/Check.java"
java -cp "$tmp" com.alice.toast.Check "$source_apk" "$tmp" "$smartisan" "$sparse" "$pick_a" "$pick_b"
unset TEST_PASSWORD
"$bt/apksigner" verify "$tmp/test.apk"
"$bt/zipalign" -c 4 "$tmp/test.apk"
"$bt/aapt2" dump packagename "$tmp/test.apk" >"$tmp/package"
main_id=$("$bt/aapt2" dump packagename "$source_apk")
grep -Fxq "$main_id.custom" "$tmp/package"
"$bt/aapt2" dump xmltree --file res/xml/appfilter.xml "$tmp/test.apk" >"$tmp/tree"
if [ "$smartisan" = "1" ] && [ "$sparse" = "0" ]; then
  grep -q 'net.test.data/net.test.data.One' "$tmp/tree"
fi
"$bt/aapt2" dump resources "$tmp/test.apk" >"$tmp/resources"
grep -q 'drawable/toast_local_0' "$tmp/resources"
python3 - "$source_apk" "$tmp/test.apk" "$main_id" "$smartisan" "$sparse" "$pick_a" "$pick_b" <<'PY'
import sys, xml.etree.ElementTree as ET, zipfile
sys.path.insert(0, 'framework')
from common import COMPONENT_RE, component_package
smartisan = sys.argv[4] == '1'
sparse = sys.argv[5] == '1'
pick_a, pick_b = sys.argv[6], sys.argv[7]
with zipfile.ZipFile(sys.argv[1]) as src, zipfile.ZipFile(sys.argv[2]) as out:
    before, after = (ET.fromstring(z.read('assets/appfilter.xml')) for z in (src, out))
    def norm(c):
        m = COMPONENT_RE.fullmatch(c or '')
        if m:
            pkg, cls = m[1], m[2]
            if cls.startswith('.'):
                return f'ComponentInfo{{{pkg}/{pkg}{cls}}}'
        return c
    def records(root, tag, key='component'):
        return {(norm(e.get(key)) if key == 'component' else e.get(key)): e.get('drawable') for e in root.iter(tag)}
    items = records(after, 'item')
    assert records(after, 'package', 'name')[sys.argv[3]] == 'toast_self'
    assert 'res/mipmap-anydpi-v26/ic_launcher.xml' not in out.namelist()
    assert items['ComponentInfo{' + sys.argv[3] + '/com.alice.toast.MainActivity}'] == 'toast_self'
    assert len(items) == len(after.findall('item'))
    assert records(before, 'package', 'name').keys() == records(after, 'package', 'name').keys()
    assert records(before, 'item').keys() <= items.keys()
    official = {}
    preferred = {}
    if smartisan:
        for file in ('catalog', 'aliases'):
            for row in src.read('assets/' + file + '.tsv').decode().splitlines():
                if not row:
                    continue
                fields = row.split('\t')
                if fields[-1]:
                    official[fields[0]] = fields[-1]
        preferred = dict(row.split('\t') for row in src.read('assets/official-preferred.tsv').decode().splitlines() if row)
        if not sparse:
            entries = [line.split('\t') for line in open('design/smartisan-components.tsv').read().splitlines()]
            archive = {p: r for p, r, _, _, mode, *_ in (line.split('\t') for line in open('design/smartisan-library.tsv')) if mode in ('*', '=')}
            base_items = records(before, 'item')
            for p, activity, _ in entries:
                component = 'ComponentInfo{' + p + '/' + activity + '}'
                assert component not in base_items and items[component] == archive[p], component
            print('锤子补充库精确入口核对通过', len(entries))
    def resolve(pkg, key):
        return preferred.get(pkg + '/' + key, preferred.get(key, official.get(key, key))) if smartisan else key
    pkg_icons = records(before, 'package', 'name')
    if not sparse:
        only = pkg_icons.keys() - {component_package(c) for c in records(before, 'item')}
        inactive = {r.split('\t')[0] for r in src.read('assets/no-launcher.tsv').decode().splitlines() if r}
        assert inactive <= only
        for pkg in only:
            expected = pkg_icons[pkg]
            assert items[f'ComponentInfo{{{pkg}/{pkg}.ToastProbe}}'] == resolve(pkg, expected), pkg
        print('含不同版本的包名模拟匹配通过', len(only))
        assert items['ComponentInfo{com.tencent.ima/com.tencent.ima.TestAlias}'] == 'os_ima'
        assert 'ComponentInfo{com.android.contacts/com.android.contacts.TestAlias}' not in items
    assert items['ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}'] == pick_b
    assert items['ComponentInfo{net.test.local/net.test.local.Main}'] == 'toast_local_0'
    assert out.read('res/drawable-nodpi-v4/toast_local_0.png') == src.read('res/drawable-nodpi-v4/toast_self.png')
    if smartisan:
        if not sparse:
            assert items['ComponentInfo{net.test.data/net.test.data.One}'] == 's_7c5bef4db09e4f29884bbba9eb28469c'
            assert items['ComponentInfo{com.tencent.mobileqq/com.tencent.mobileqq.activity.SplashActivity}'].startswith('s_')
    else:
        assert not any(v.startswith('s_') for v in items.values()), '非锤子自选包不应含 s_* 映射'
        assert not any(n.startswith('res/drawable-nodpi-v4/s_') for n in out.namelist()), '非锤子自选包不应含 s_* 图像'
    custom = 'ComponentInfo{com.bbk.calendar/com.bbk.calendar.MainActivity}'
    assert items[custom] == pick_a
    source_items = records(before, 'item')
    assert records(after, 'calendar').keys() == {
        c for c in records(before, 'calendar') if c != custom and not resolve(component_package(c), source_items.get(c, '')).startswith('s_')}
    for component, key in source_items.items():
        if component in {custom, 'ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}'}:
            continue
        assert items[component] == resolve(component_package(component), key), component
    actual_packages = records(after, 'package', 'name')
    for pkg, key in pkg_icons.items():
        assert actual_packages[pkg] == resolve(pkg, key), pkg
    if smartisan:
        print('自选包逐项核对锤子优先和手选覆盖通过', sum(resolve(component_package(c), k).startswith('s_') for c, k in source_items.items()))
    else:
        print('自选包逐项核对无锤子原版和手选覆盖通过')
    assert out.read('res/mipmap-xxhdpi-v4/ic_launcher.png') == src.read('res/mipmap-xxhdpi-v4/ic_launcher.png'), '自选包启动图与主包不一致'
    assert out.read('res/xml/drawable.xml') == src.read('res/xml/drawable.xml'), '自选包 drawable.xml 与主包不一致'
    out_infos = {info.filename: info for info in out.infolist()}
    checked = 0
    for info in src.infolist():
        name = info.filename
        if name.startswith(('res/drawable-nodpi-v4/', 'assets/smartisan/', 'assets/series/')) and name.endswith(('.png', '.webp')):
            dst_name = 'res/drawable-nodpi-v4/' + name.rsplit('/', 1)[1]
            dst = out_infos[dst_name]
            assert info.file_size == dst.file_size and info.CRC == dst.CRC, dst_name
            if checked % 100 == 0 or name.endswith('/toast_self.png'):
                assert src.read(name) == out.read(dst_name), dst_name
            checked += 1
    print('自选包验证通过，组件数量', len(items), '核对图像', checked, '(稀疏模式)' if sparse else '')
PY
if [ "$first_alias" != "-" ]; then
  grep -q "drawable/$first_alias" "$tmp/resources"
fi
