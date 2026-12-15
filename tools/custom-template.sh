#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
bt="$sdk/build-tools/37.0.0"
jar="$sdk/platforms/android-35/android.jar"
work="$(mktemp -d "$PWD/.template.XXXXXX")"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{classes,dex,res/drawable-nodpi,res/xml}
cp -R res/mipmap-xxhdpi "$work/res/"
cp assets/{appfilter,drawable}.xml "$work/res/xml/"
python3 - "$work" <<'PY'
from pathlib import Path
import base64,os,re,sys,xml.etree.ElementTree as ET
tmp=Path(sys.argv[1])
ns="http://schemas.android.com/apk/res/android"
ET.register_namespace("android",ns)
a="{"+ns+"}"
base=ET.parse('AndroidManifest.xml').getroot()
manifest=ET.Element('manifest',dict(base.attrib,package='com.alice.toast.sugar.custom'))
manifest.append(base.find('uses-sdk'))
app=ET.SubElement(manifest,'application',{a+'label':'吐司方糖 · 自选',a+'allowBackup':'false',a+'icon':'@mipmap/ic_launcher',a+'theme':'@android:style/Theme.Material.Light.Dialog.Alert'})
activity=ET.SubElement(app,'activity',{a+'name':'com.alice.toast.custom.PackInfo',a+'exported':'true'})
for f in base.findall('application/activity/intent-filter'):
    if any('THEME' in ch.get(a+'name','') for ch in f):
        activity.append(f)
assert len(activity)>0
ET.ElementTree(manifest).write(tmp/'AndroidManifest.xml',encoding='utf-8')
# Supply only resource names to aapt2. None of these PNG bytes are shipped.
tiny=tmp/'tiny.png'
tiny.write_bytes(base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='))
limit=int(re.search(r'LOCAL_ICON_LIMIT=(\d+)',Path('src/com/alice/toast/PackWriter.java').read_text())[1])
for i in range(limit):
    os.link(tiny,tmp/'res/drawable-nodpi'/f'toast_local_{i}.png')
for directory in ('res/drawable-nodpi','assets/smartisan'):
    for image in Path(directory).glob('*.png'):
        os.link(tiny,tmp/'res/drawable-nodpi'/image.name)
PY
cat >"$work/PackInfo.java" <<'JAVA'
package com.alice.toast.custom;
public final class PackInfo extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView info=new android.widget.TextView(this);
        int pad=Math.round(22*getResources().getDisplayMetrics().density);
        info.setPadding(pad,pad,pad,pad);
        info.setText("请在桌面设置的图标包中选择「吐司方糖 · 自选」。\n\n锤子原版图标版权归锤子科技所有。");
        setContentView(info);
    }
}
JAVA
"$bt/aapt2" compile --dir "$work/res" --no-crunch -o "$work/res.zip"
"$bt/aapt2" link -I "$jar" --manifest "$work/AndroidManifest.xml" -o "$work/skeleton.apk" "$work/res.zip"
javac --release 11 -encoding UTF-8 -classpath "$jar" -d "$work/classes" "$work/PackInfo.java"
"$bt/d8" --min-api 26 --lib "$jar" --output "$work/dex" "$work/classes/com/alice/toast/custom/PackInfo.class"
python3 - "$work" <<'PY'
from pathlib import Path
import sys,zipfile
tmp=Path(sys.argv[1])
with zipfile.ZipFile(tmp/'skeleton.apk') as src, zipfile.ZipFile(tmp/'template.apk','w',compression=zipfile.ZIP_DEFLATED) as dst:
    for n in ['resources.arsc','AndroidManifest.xml','res/mipmap-xxhdpi-v4/ic_launcher.png','res/xml/drawable.xml']:
        dst.writestr(n,src.read(n))
    dst.write(tmp/'dex/classes.dex','classes.dex')
    for name in src.namelist():
        if name.startswith('res/drawable-nodpi-v4/toast_local_'):
            dst.writestr(name,src.read(name))
    expected={'res/drawable-nodpi-v4/'+p.name for p in (tmp/'res/drawable-nodpi').glob('*.png')}
    assert expected <= set(src.namelist())
(tmp/'template.apk').replace('assets/template_base.apk')
PY
