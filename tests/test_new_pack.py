import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'framework'))
from new_pack import create_pack

MAIN_ROOT = Path(__file__).resolve().parents[1]


class NewPackTest(unittest.TestCase):
    def test_create_sparse_pack_end_to_end(self):
        with tempfile.TemporaryDirectory() as tmp:
            base = Path(tmp)
            repo = base / 'main'
            repo.mkdir()
            for rel in (
                'build.sh', 'build.gradle.kts', 'proguard-rules.pro', 'settings.gradle.kts', 'gradle.properties',
                'framework/common.py', 'framework/product.py', 'framework/pack_data.py',
                'framework/official.py', 'framework/custom_originals.py', 'framework/oem.py', 'framework/new_pack.py',
                'tools/catalog.py', 'tools/check_pack_sources.py', 'tools/sync_docs.py',
                'assets/catalog.tsv', 'assets/aliases.tsv', 'assets/appfilter.xml',
                'assets/launcher-labels.tsv', 'assets/no-launcher.tsv', 'assets/search-aliases.tsv',
                'design/oem-packages.tsv', 'tests/retired.sha256',
                'res/mipmap-anydpi-v26/ic_launcher.xml', 'res/values/styles.xml', 'res/xml/network_security_config.xml',
            ):
                dst = repo / rel
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(MAIN_ROOT / rel, dst)
            launcher = base / 'launcher.png'
            launcher.write_bytes(b'\x89PNG\r\n\x1a\nfake-launcher-bytes')
            subprocess.run(['git', '-C', str(repo), 'init', '-b', 'main'], check=True, stdout=subprocess.DEVNULL)
            subprocess.run(['git', '-C', str(repo), 'config', 'user.email', 'test@example.com'], check=True)
            subprocess.run(['git', '-C', str(repo), 'config', 'user.name', 'Test'], check=True)
            subprocess.run(['git', '-C', str(repo), 'add', '-A'], check=True)
            subprocess.run(['git', '-C', str(repo), 'commit', '-m', 'init'], check=True, stdout=subprocess.DEVNULL)

            target = base / 'neon'
            create_pack(repo, 'neon', '吐司霓虹', description='霓虹测试风格。', worktree=target, launcher=launcher)
            self.assertTrue((target / 'pack.json').is_file())
            import json
            self.assertEqual(json.loads((target / 'pack.json').read_text(encoding='utf-8'))['release_mode'], 'on_demand')
            self.assertIs(json.loads((target / 'pack.json').read_text(encoding='utf-8'))['backdrop'], False)
            self.assertTrue((target / 'design/neon-sources.tsv').is_file())
            self.assertFalse((target / 'assets/smartisan').exists())
            self.assertEqual(sorted(p.name for p in (target / 'res/drawable-nodpi').glob('*.png')), ['toast_self.png'])
            manifest = (target / 'AndroidManifest.xml').read_text(encoding='utf-8')
            self.assertIn('android:theme="@style/AppTheme"', manifest)
            self.assertNotIn('android.permission.REQUEST_DELETE_PACKAGES', manifest)
            self.assertNotIn('android.permission.QUERY_ALL_PACKAGES', manifest)
            self.assertIn('android:usesCleartextTraffic="false"', manifest)
            self.assertIn('android:networkSecurityConfig="@xml/network_security_config"', manifest)
            self.assertIn('vivo.intent.component.LAUNCHER', manifest)
            self.assertIn('<intent><action android:name="android.intent.action.MAIN"/></intent>', manifest)
            self.assertIn('com.alice.toast.neon.custom', manifest)
            self.assertIn('com.teslacoilsw.launcher.THEME', manifest)
            self.assertIn('org.adw.launcher.THEMES', manifest)
            self.assertIn('android:windowSoftInputMode="adjustResize|stateHidden"', manifest)
            self.assertEqual(subprocess.check_output(['git', '-C', str(target), 'status', '--short'], text=True).strip(), '')

    def test_register_studio_writes_metadata_and_placeholder(self):
        import hashlib
        import json
        import os
        from new_pack import _register_studio

        with tempfile.TemporaryDirectory() as tmp:
            base = Path(tmp)
            repo = base / 'main'
            repo.mkdir()
            subprocess.run(['git', '-C', str(repo), 'init', '-b', 'main'], check=True, stdout=subprocess.DEVNULL)
            studio_root = base / 'tusi-studio' / 'studio'
            studio_root.mkdir(parents=True)
            styles_file = studio_root / 'styles.json'
            styles_file.write_text('{}\n', encoding='utf-8')
            old = os.environ.get('TUSI_STUDIO')
            os.environ['TUSI_STUDIO'] = str(base / 'tusi-studio')
            try:
                sha = hashlib.sha256(b'fake').hexdigest()
                _register_studio(
                    repo, 'neon', '吐司霓虹', '测试描述',
                    smartisan=False, worktree_path=base / 'neon', placeholder_sha=sha,
                )
            finally:
                if old is None:
                    os.environ.pop('TUSI_STUDIO', None)
                else:
                    os.environ['TUSI_STUDIO'] = old
            cfg = json.loads(styles_file.read_text(encoding='utf-8'))
            self.assertEqual(cfg['neon']['tier'], 'developing')
            self.assertIs(cfg['neon']['smartisan'], False)
            self.assertIs(cfg['neon']['series'], False)
            self.assertEqual(cfg['neon']['worktree'], str(base / 'neon'))
            ph = studio_root / 'packs' / 'neon' / 'placeholders.tsv'
            self.assertEqual(ph.read_text(encoding='utf-8'), f'toast_self\t{sha}\n')
