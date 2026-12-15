"""Temporary icon test for the stock iQOO 11S launcher. Never overwrite a user icon."""
import argparse
import hashlib
import io
import re
import shlex
import subprocess
import time
import zipfile
from pathlib import Path

from PIL import Image

DIRECTORY = '/data/bbkcore/download/style/1/icons'
LAUNCHER = 'com.bbk.launcher2/.Launcher'


def load_icons(path, packages):
    icons = {}
    with zipfile.ZipFile(path) as archive:
        for package in packages:
            if not re.fullmatch(r'[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+', package):
                raise ValueError('无效包名')
            name = 'icons/' + package + '.png'
            if archive.namelist().count(name) != 1 or archive.getinfo(name).file_size > 1024*1024:
                raise ValueError(f'{package} 缺图、重复或图片过大')
            data = archive.read(name)
            with Image.open(io.BytesIO(data)) as png:
                if png.format != 'PNG' or png.mode != 'RGBA' or png.size != (192, 192):
                    raise ValueError('仅支持吐司导出的 192 × 192 透明 PNG')
                png.verify()
            icons[package+'.png'] = data
    return icons


def shell(command, data=b'', root=False):
    if root:
        command = 'su -c ' + shlex.quote('set -e; '+command)
    result = subprocess.run(['adb','shell','-T',command], input=data, capture_output=True, timeout=20)
    if result.returncode:
        if b'more than one device' in result.stderr:
            raise RuntimeError('已连接多台设备，请通过 ANDROID_SERIAL 指定测试手机')
        raise RuntimeError('手机操作未完成，请检查 ADB、Root 权限和目标目录')
    return result.stdout.decode().strip()


def refresh():
    shell('am start -S -n '+LAUNCHER+' -a android.intent.action.MAIN -c android.intent.category.HOME')


def test(icons, seconds):
    if (shell('getprop ro.product.model')!='V2304A' or
            shell('getprop ro.vivo.os.build.display.id')!='OriginOS 4' or
            shell('settings get system theme_icons_style')!='1' or
            shell('am get-current-user')!='0' or
            not shell('cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME').endswith(LAUNCHER)):
        raise RuntimeError('仅验证过 iQOO 11S、OriginOS 4、主用户和系统桌面样式 1')
    prefix = f'cd {DIRECTORY}; test "$(pwd -P)" = {DIRECTORY}; '
    owner = shell(prefix+'stat -c "%u:%g" .', root=True)
    if not re.fullmatch(r'[1-9]\d{4}:[1-9]\d{4}', owner) or not shell(
            'pm list packages -U com.bbk.launcher2').endswith('uid:'+owner.split(':')[0]):
        raise RuntimeError('桌面目录归属与当前桌面不匹配')
    for name in icons:
        if shell(prefix+f'if [ -e {name} ] || [ -L {name} ]; then echo exists; fi',root=True):
            raise RuntimeError('已有文件，停止测试并保留 '+name)
    added = {}
    try:
        for name, data in icons.items():
            digest = hashlib.sha256(data).hexdigest()
            # Atomic hard link fails if another process created the destination meanwhile.
            command = prefix + f'''
tmp=$(mktemp .toast-test.XXXXXXXX)
trap 'rm -f "$tmp"' EXIT
cat > "$tmp"
test "$(sha256sum "$tmp" | cut -d" " -f1)" = {digest}
chown {owner} "$tmp"
chmod 644 "$tmp"
chcon u:object_r:vivo_data_file:s0:c512,c768 "$tmp"
ln "$tmp" {name}
'''
            shell(command, data, root=True)
            added[name] = digest
        refresh()
        print(f'已临时放入 {len(added)} 张图，{seconds} 秒后恢复。请保持 ADB 连接。',flush=True)
        time.sleep(seconds)
    finally:
        failed = []
        for name, digest in added.items():
            try:
                shell(prefix+f'''if [ -e {name} ]; then
test ! -L {name}
test "$(sha256sum {name} | cut -d" " -f1)" = {digest}
rm {name}
fi''', root=True)
            except (RuntimeError, subprocess.TimeoutExpired):
                failed.append(name)
        if added:
            refresh()
        if failed:
            raise RuntimeError('无法确认恢复，请检查 '+DIRECTORY+' 下的 '+', '.join(failed))
        print('测试图已移除，原有文件未覆盖。')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('itz',type=Path)
    parser.add_argument('packages',nargs='+')
    parser.add_argument('--seconds', type=int, default=30)
    args = parser.parse_args()
    if not 5 <= args.seconds <= 300:
        parser.error('测试时间为 5 到 300 秒')
    try:
        test(load_icons(args.itz,args.packages),args.seconds)
    except (ValueError,RuntimeError,OSError,zipfile.BadZipFile,subprocess.TimeoutExpired) as exc:
        raise SystemExit(str(exc))
