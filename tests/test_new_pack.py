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
                'build.sh', 'build.gradle.kts', 'settings.gradle.kts', 'gradle.properties',
                'framework/common.py', 'framework/product.py', 'framework/pack_data.py',
                'framework/official.py', 'framework/oem.py', 'framework/new_pack.py',
                'tools/catalog.py', 'tools/check_pack_sources.py', 'tools/sync_docs.py',
                'assets/catalog.tsv', 'assets/aliases.tsv', 'assets/appfilter.xml',
                'assets/launcher-labels.tsv', 'assets/no-launcher.tsv', 'assets/search-aliases.tsv',
                'design/oem-packages.tsv', 'tests/retired.sha256',
                'res/mipmap-anydpi-v26/ic_launcher.xml', 'res/values/styles.xml',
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
            self.assertTrue((target / 'design/neon-sources.tsv').is_file())
            self.assertFalse((target / 'assets/smartisan').exists())
            self.assertEqual(sorted(p.name for p in (target / 'res/drawable-nodpi').glob('*.png')), ['toast_self.png'])
            manifest = (target / 'AndroidManifest.xml').read_text(encoding='utf-8')
            self.assertIn('android:theme="@style/AppTheme"', manifest)
            self.assertIn('com.teslacoilsw.launcher.THEME', manifest)
            self.assertIn('org.adw.launcher.THEMES', manifest)
            self.assertIn('android:windowSoftInputMode="adjustResize|stateHidden"', manifest)
            self.assertEqual(subprocess.check_output(['git', '-C', str(target), 'status', '--short'], text=True).strip(), '')
