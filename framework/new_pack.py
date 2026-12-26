"""Scaffold a clean, sparse product icon-pack branch & worktree without duplicating placeholders."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

from product import BACKDROP_DEFAULT_STYLES, SMARTISAN_DEFAULT_STYLES

ROOT = Path(__file__).resolve().parents[1]
STYLE_RE = re.compile(r'[a-z][a-z0-9_]*')


def _manifest_xml(package, name):
    return (
        '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
        f'package="{package}" android:versionCode="1" android:versionName="0.1.0-dev">\n'
        '    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>\n'
        '    <uses-permission android:name="android.permission.INTERNET"/>\n'
        '    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>\n'
        '    <queries>\n'
        f'        <package android:name="{package}.custom"/>\n'
        '        <package android:name="com.alice.toast.assistant"/>\n'
        '        <intent>\n'
        '            <action android:name="android.intent.action.MAIN"/>\n'
        '            <category android:name="android.intent.category.LAUNCHER"/>\n'
        '        </intent>\n'
        '        <intent><action android:name="vivo.intent.component.LAUNCHER"/></intent>\n'
        '        <intent><action android:name="android.intent.action.MAIN"/></intent>\n'
        '        <intent><action android:name="org.adw.ActivityStarter.THEMES"/></intent>\n'
        '        <intent><action android:name="com.novalauncher.THEME"/></intent>\n'
        '        <intent><action android:name="com.teslacoilsw.launcher.THEME"/></intent>\n'
        '        <intent><action android:name="com.anddoes.launcher.THEME"/></intent>\n'
        '        <intent><action android:name="com.gau.go.launcherex.theme"/></intent>\n'
        '    </queries>\n'
        '    <application android:label="' + name + '" android:icon="@mipmap/ic_launcher" '
        'android:roundIcon="@mipmap/ic_launcher" android:theme="@style/AppTheme" android:allowBackup="false" '
        'android:usesCleartextTraffic="false" android:networkSecurityConfig="@xml/network_security_config" '
        'android:resizeableActivity="true">\n'
        '        <activity android:name="com.alice.toast.UpdateActivity" android:exported="false" android:theme="@style/UpdateTheme"\n'
        '            android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode|density|fontScale|layoutDirection"/>\n'
        f'        <provider android:name="com.alice.toast.UpdateProvider" android:authorities="{package}.updates"\n'
        '            android:exported="false" android:grantUriPermissions="true"/>\n'
        '        <receiver android:name="com.alice.toast.Updates" android:exported="false"/>\n'
        '        <activity android:name="com.alice.toast.MainActivity" android:exported="true" '
        'android:windowSoftInputMode="adjustResize|stateHidden" '
        'android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode|density|fontScale|layoutDirection">\n'
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.MAIN"/>\n'
        '                <category android:name="android.intent.category.LAUNCHER"/>\n'
        '            </intent-filter>\n'
        '            <intent-filter>\n'
        '                <action android:name="org.adw.ActivityStarter.THEMES"/>\n'
        '                <action android:name="org.adw.launcher.THEMES"/>\n'
        '                <action android:name="com.gau.go.launcherex.theme"/>\n'
        '                <action android:name="com.novalauncher.THEME"/>\n'
        '                <action android:name="com.anddoes.launcher.THEME"/>\n'
        '                <action android:name="com.teslacoilsw.launcher.THEME"/>\n'
        '                <category android:name="android.intent.category.DEFAULT"/>\n'
        '            </intent-filter>\n'
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.MAIN"/>\n'
        '                <category android:name="com.anddoes.launcher.THEME"/>\n'
        '                <category android:name="com.novalauncher.THEME"/>\n'
        '                <category android:name="com.teslacoilsw.launcher.THEME"/>\n'
        '                <category android:name="com.teslacoilsw.launcher.category.THEME"/>\n'
        '            </intent-filter>\n'
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.GET_CONTENT"/>\n'
        '                <action android:name="android.intent.action.PICK"/>\n'
        '                <category android:name="android.intent.category.DEFAULT"/>\n'
        '                <category android:name="android.intent.category.OPENABLE"/>\n'
        '                <data android:mimeType="image/*"/>\n'
        '            </intent-filter>\n'
        '            <intent-filter>\n'
        '                <action android:name="org.adw.launcher.icons.ACTION_PICK_ICON"/>\n'
        '                <action android:name="com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON"/>\n'
        '                <category android:name="android.intent.category.DEFAULT"/>\n'
        '            </intent-filter>\n'
        '        </activity>\n'
        f'        <provider android:name="com.alice.toast.MainActivity$IconProvider" android:authorities="{package}.icons" '
        'android:exported="false" android:grantUriPermissions="true"/>\n'
        f'        <provider android:name="com.alice.toast.FeedbackProvider" android:authorities="{package}.feedback" '
        'android:exported="false" android:grantUriPermissions="true"/>\n'
        '    </application>\n'
        '</manifest>\n'
    )


def _readme_md(style, name, description, smartisan, backdrop=False, release_mode='on_demand', originals_label='锤子原版', originals_copyright='锤子原版图标版权归锤子科技所有'):
    priority = f'`手选 > 启用系列 > {originals_label} > 吐司默认`' if smartisan else '`手选 > 启用系列 > 吐司默认`'
    custom_name = name.removeprefix('吐司') + ' · 自选'
    replace_src = f'本套图标、{originals_label}或自选导入图' if smartisan else '本套图标或自选导入图'
    copyright_tail = f'，{originals_copyright}' if smartisan else ''
    appearance_desc = (
        '支持设置统一「图标底板」（曜石暗 / 浅混搭 / 液态玻璃 / 清透原彩等预设，可调圆角、超椭圆连续曲率、玻璃光学、配色、明度反差、柔光落影、前景材质、图标大小、边距与适用来源）、全局图标微调与系列图标'
        if backdrop
        else '支持全局图标微调（大小、亮度、冷暖、饱和度、对比度）与系列图标'
    )
    mode_desc = (
        f'采用常用表先行 + 邮件按需适配模式：完成常用 T1 核心定稿及来源核验即可正式发布，其余应用随用户邮件反馈持续补齐。[图标来源](design/{style}-sources.tsv)'
        if release_mode == 'on_demand'
        else f'采用稀疏开发起步：仅收录本套已完成定稿，开发包按已就绪子集构建，正式发布要求全目录定稿。[图标来源](design/{style}-sources.tsv)'
    )
    return (
        f'# {name}图标包\n\n'
        f'Android 8.0 及以上，图标与导出可离线使用，无需 Root。桌面需支持第三方图标包。{description}\n\n'
        '<!-- toast:begin -->\n'
        '0.1.0-dev · 0 / 0 枚图标 · 日期页 0 / 0 · 0 个目标包名\n'
        '<!-- toast:end -->\n\n'
        f'{mode_desc}\n\n'
        '## 使用\n\n'
        f'1. 安装后，在桌面设置中选择「{name}」。\n'
        f'2. 默认先看「本机应用」适配状态，可替换图标（{replace_src}）、单枚微调、重绘反馈与适配反馈，也可一键切到「全部图库」。\n'
        f'3. 顶部{appearance_desc}，底部常驻一键导出个性版 APK（「{custom_name}」）、五大厂商主题壳、Magisk 模块与透明 PNG 包。\n\n'
        f'匹配优先级为 {priority}。\n\n'
        '## 构建\n\n'
        f'检出 `pack/{style}`，准备 JDK 17、Python 3.9+、支持 WebP 的 Pillow 11+、Android SDK 36（内置 Gradle 8.14.3 wrapper）和调试密钥，运行 `./build.sh debug`。\n\n'
        f'[公共框架](framework/README.md) · [橘子 UI](https://github.com/Brhiza/orange-ui) · [图标来源](design/{style}-sources.tsv) · [第三方声明](assets/NOTICE.txt)\n\n'
        f'自有代码采用 [MIT](LICENSE) 许可。图标、商标和第三方素材除外{copyright_tail}。\n'
    )


def _notice_txt(name, smartisan, originals_label='锤子原版', originals_copyright='可选锤子原版图标版权归锤子科技所有。', empty_originals=False):
    lines = [
        f'{name}图标包',
        '吐司默认图标由本项目制作。各应用的名称、商标及相关标志归各自权利人所有。',
    ]
    if smartisan:
        if empty_originals:
            lines.append(f'{originals_copyright}')
        else:
            lines.extend([
                f'{originals_copyright} 历史图标经 icon.smartisan.com 元数据核验。',
                '本项目与锤子科技无隶属或合作关系，版权声明不代表获得再分发授权。',
            ])
    lines.append('All trademarks belong to their respective owners.')
    return '\n'.join(lines) + '\n'


def _default_launcher(repo_root):
    raw = subprocess.check_output(
        ['git', '-C', str(repo_root), 'worktree', 'list', '--porcelain', '-z'],
        text=True,
    )
    for block in raw.split('\0\0'):
        fields = dict(line.split(' ', 1) for line in block.split('\0') if ' ' in line)
        if fields.get('branch') in ('refs/heads/pack/toast', 'refs/heads/pack/light'):
            candidate = Path(fields['worktree']) / 'res/mipmap-xxhdpi/ic_launcher.png'
            if candidate.is_file():
                return candidate
    return None


def _default_smartisan_source(repo_root):
    raw = subprocess.check_output(
        ['git', '-C', str(repo_root), 'worktree', 'list', '--porcelain', '-z'],
        text=True,
    )
    for block in raw.split('\0\0'):
        fields = dict(line.split(' ', 1) for line in block.split('\0') if ' ' in line)
        if fields.get('branch') in ('refs/heads/pack/toast', 'refs/heads/pack/light'):
            candidate = Path(fields['worktree'])
            if (candidate / 'assets/smartisan').is_dir() and (candidate / 'design/smartisan.tsv').is_file():
                return candidate
    return None


def _register_studio(
    repo_root,
    style,
    name,
    description,
    sample=None,
    guide=None,
    smartisan=False,
    worktree_path=None,
    placeholder_sha=None,
):
    styles_path = Path(os.environ.get('TUSI_STUDIO', repo_root.parent / 'tusi-studio')) / 'studio/styles.json'
    if not styles_path.is_file():
        styles_path = None
    if styles_path is not None:
        studio_root = styles_path.parent
        cfg = json.loads(styles_path.read_text(encoding='utf-8'))
        if style in cfg:
            raise ValueError(f'styles.json 已存在风格键：{style}')
        entry = {'name': name}
        if sample:
            entry['sample'] = sample
        if guide:
            entry['guide'] = guide
        entry['prompt'] = description or f'{name}风格基础提示词（请在正式送绘前补充完整材质、光向与禁用项）'
        entry['tier'] = 'developing'
        entry['smartisan'] = bool(smartisan)
        entry['series'] = False
        entry['branch'] = f'pack/{style}'
        if worktree_path is not None:
            entry['worktree'] = str(worktree_path)
        entry['sync_launcher'] = True
        cfg[style] = entry
        styles_path.write_text(json.dumps(cfg, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
        pack_dir = studio_root / 'packs' / style
        for sub in ('runs', 'final', 'snapshots'):
            (pack_dir / sub).mkdir(parents=True, exist_ok=True)
        for fname in ('approved.tsv', 'requests.tsv'):
            fpath = pack_dir / fname
            if not fpath.exists():
                fpath.write_text('', encoding='utf-8')
        redo_path = pack_dir / 'redo.tsv'
        if not redo_path.exists():
            redo_path.write_text('id\tname\treason\treview\n', encoding='utf-8')
        if placeholder_sha:
            placeholders_path = pack_dir / 'placeholders.tsv'
            if not placeholders_path.exists():
                placeholders_path.write_text(f'toast_self\t{placeholder_sha}\n', encoding='utf-8')
        return styles_path
    raise ValueError('未找到 tusi-studio/studio/styles.json，无法登记')


def create_pack(
    repo_root,
    style,
    name,
    description='',
    grade=False,
    smartisan=None,
    backdrop=None,
    release_mode='on_demand',
    worktree=None,
    launcher=None,
    sample=None,
    guide=None,
    register_studio=False,
    commit=True,
    dry_run=False,
    smartisan_source=None,
    originals_label=None,
    originals_copyright=None,
    empty_originals=False,
):
    repo_root = Path(repo_root).resolve()
    if not STYLE_RE.fullmatch(style) or style == 'toast':
        raise ValueError('style 须为小写英文/数字/下划线且不能是 toast')
    if not name.startswith('吐司') or len(name) <= 2 or not name.isalnum():
        raise ValueError('产品名称须以「吐司」开头且不含标点/空格')
    use_smartisan = (style in SMARTISAN_DEFAULT_STYLES) if smartisan is None else bool(smartisan)
    use_backdrop = (style in BACKDROP_DEFAULT_STYLES) if backdrop is None else bool(backdrop)
    eff_label = (originals_label or '锤子原版').strip()
    eff_copyright = (originals_copyright or '锤子原版图标版权归锤子科技所有').strip()
    package = f'com.alice.toast.{style}'
    branch = f'pack/{style}'
    if worktree:
        target = Path(worktree).resolve()
    elif (repo_root.parent / 'toast-worktrees').is_dir():
        target = repo_root.parent / 'toast-worktrees' / style
    else:
        target = repo_root.parent / style

    if subprocess.run(['git', '-C', str(repo_root), 'rev-parse', '--verify', branch],
                      stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0:
        raise ValueError(f'分支已存在：{branch}')
    if target.exists():
        raise ValueError(f'目标目录已存在：{target}')

    launcher_path = Path(launcher).resolve() if launcher else _default_launcher(repo_root)
    if not launcher_path or not launcher_path.is_file():
        raise ValueError('缺少启动图标 PNG，请通过 --launcher 指定')

    sm_src = None
    if use_smartisan and not empty_originals:
        sm_src = Path(smartisan_source).resolve() if smartisan_source else _default_smartisan_source(repo_root)
        if not sm_src or not (sm_src / 'assets/smartisan').is_dir():
            raise ValueError('开启锤子原版但未找到可用 smartisan 源目录')

    if dry_run:
        print(f'[干跑] 将从 main 创建分支 {branch} 到 {target}')
        print(f'[干跑] pack.json: style={style}, updates=toast-{style}, grade={grade}, smartisan={use_smartisan}, backdrop={use_backdrop}, originals_label={eff_label}, empty_originals={empty_originals}')
        print(f'[干跑] 启动图: {launcher_path}')
        if use_smartisan and not empty_originals:
            print(f'[干跑] 将复制锤子原版资源自: {sm_src}')
        return target

    subprocess.run(['git', '-C', str(repo_root), 'worktree', 'add', '-b', branch, str(target), 'main'], check=True)
    try:
        pack_cfg = {
            'style': style,
            'updates': f'toast-{style}',
            'grade': bool(grade),
            'smartisan': use_smartisan,
            'backdrop': use_backdrop,
            'release_mode': release_mode,
        }
        if originals_label:
            pack_cfg['originals_label'] = eff_label
        if originals_copyright:
            pack_cfg['originals_copyright'] = eff_copyright
        (target / 'pack.json').write_text(json.dumps(pack_cfg, ensure_ascii=False) + '\n', encoding='utf-8')
        (target / 'AndroidManifest.xml').write_text(_manifest_xml(package, name), encoding='utf-8')
        (target / 'README.md').write_text(
            _readme_md(style, name, description or f'{name}独立图标包。', use_smartisan, backdrop=use_backdrop, release_mode=release_mode, originals_label=eff_label, originals_copyright=eff_copyright),
            encoding='utf-8',
        )
        (target / 'assets/NOTICE.txt').write_text(
            _notice_txt(name, use_smartisan, originals_label=eff_label, originals_copyright=eff_copyright, empty_originals=empty_originals),
            encoding='utf-8',
        )
        (target / 'design' / f'{style}-sources.tsv').write_text('', encoding='utf-8')
        (target / 'res/mipmap-xxhdpi').mkdir(parents=True, exist_ok=True)
        (target / 'res/drawable-nodpi').mkdir(parents=True, exist_ok=True)
        shutil.copyfile(launcher_path, target / 'res/mipmap-xxhdpi/ic_launcher.png')
        shutil.copyfile(launcher_path, target / 'res/drawable-nodpi/toast_self.png')
        if use_smartisan:
            if empty_originals:
                (target / 'assets/smartisan').mkdir(parents=True, exist_ok=True)
                for fname in (
                    'smartisan.tsv',
                    'smartisan-preferences.tsv',
                    'smartisan-exclusions.tsv',
                    'smartisan-roles.tsv',
                    'smartisan-library.tsv',
                    'smartisan-labels.tsv',
                    'smartisan-components.tsv',
                    'smartisan-apks.tsv',
                    'smartisan-tables.tsv',
                    'smartisan-firmware.tsv',
                ):
                    (target / 'design' / fname).write_text('', encoding='utf-8')
            else:
                shutil.copytree(sm_src / 'assets/smartisan', target / 'assets/smartisan')
                for p in (sm_src / 'design').glob('smartisan*.tsv'):
                    shutil.copy2(p, target / 'design' / p.name)
        for cmd in (
            [sys.executable, 'tools/catalog.py'],
            [sys.executable, 'framework/oem.py'],
            [sys.executable, 'tools/check_pack_sources.py', style],
            [sys.executable, 'tools/sync_docs.py', '--write'],
        ):
            subprocess.run(cmd, cwd=target, check=True)
        if register_studio:
            placeholder_sha = hashlib.sha256((target / 'res/drawable-nodpi/toast_self.png').read_bytes()).hexdigest()
            _register_studio(
                repo_root,
                style,
                name,
                description,
                sample=sample,
                guide=guide,
                smartisan=use_smartisan,
                worktree_path=target,
                placeholder_sha=placeholder_sha,
            )
        if commit:
            subprocess.run(['git', '-C', str(target), 'add', '-A'], check=True)
            subprocess.run(['git', '-C', str(target), 'commit', '-m', f'初始化{name}稀疏产品分支'], check=True)
    except Exception:
        subprocess.run(['git', '-C', str(repo_root), 'worktree', 'remove', '--force', str(target)], stderr=subprocess.DEVNULL)
        subprocess.run(['git', '-C', str(repo_root), 'branch', '-D', branch], stderr=subprocess.DEVNULL)
        raise
    print(f'已创建新图标包 {name}（{branch}）：{target}')
    return target


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('style', help='唯一小写风格键，如 neon')
    parser.add_argument('--name', required=True, help='完整产品名称，如 吐司霓虹')
    parser.add_argument('--description', default='', help='README 与工作室简要风格说明')
    parser.add_argument('--grade', action='store_true', help='启用去黄提亮校色')
    parser.add_argument('--smartisan', action=argparse.BooleanOptionalAction, default=None,
                        help='是否启用原版图标槽位（默认仅 toast/light 为 true）')
    parser.add_argument('--originals-label', default=None, help='原版页签与标签名称（默认 锤子原版）')
    parser.add_argument('--originals-copyright', default=None, help='原版版权声明文案')
    parser.add_argument('--empty-originals', action='store_true', help='创建空原版槽位（不复制锤子原版 PNG）')
    parser.add_argument('--backdrop', action=argparse.BooleanOptionalAction, default=None,
                        help='是否启用图标底板功能（默认仅 glass 为 true）')
    parser.add_argument('--release-mode', choices=('on_demand', 'full'), default='on_demand',
                        help='发版模式：on_demand（常用表先行+邮件按需，默认）或 full（全目录）')
    parser.add_argument('--worktree', type=Path, help='新工作区目录，默认优先 ../toast-worktrees/<style>')
    parser.add_argument('--launcher', type=Path, help='启动图标 PNG（默认复用现有工作区）')
    parser.add_argument('--sample', help='可选工作室样板相对路径（配合 --register-studio）')
    parser.add_argument('--guide', help='可选工作室规范书相对路径（配合 --register-studio）')
    parser.add_argument('--register-studio', action='store_true', help='同步登记本机 tusi-studio/studio/styles.json')
    parser.add_argument('--no-commit', action='store_true', help='仅生成文件不创建初始提交')
    parser.add_argument('--dry-run', action='store_true', help='仅预览将执行的操作')
    args = parser.parse_args()
    create_pack(
        ROOT,
        args.style,
        args.name,
        description=args.description,
        grade=args.grade,
        smartisan=args.smartisan,
        backdrop=args.backdrop,
        release_mode=args.release_mode,
        worktree=args.worktree,
        launcher=args.launcher,
        sample=args.sample,
        guide=args.guide,
        register_studio=args.register_studio,
        commit=not args.no_commit,
        dry_run=args.dry_run,
        originals_label=args.originals_label,
        originals_copyright=args.originals_copyright,
        empty_originals=args.empty_originals,
    )


if __name__ == '__main__':
    main()
