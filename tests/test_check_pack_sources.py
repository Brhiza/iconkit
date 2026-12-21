import hashlib
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class CheckPackSourcesTest(unittest.TestCase):
    def test_accepts_feedback_and_historical_evidence(self):
        script = Path(__file__).resolve().parents[1] / 'tools/check_pack_sources.py'
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            for sub in ('assets', 'design/evidence', 'res/drawable-nodpi'):
                (root / sub).mkdir(parents=True)
            img = b'\x89PNG\r\n\x1a\nfake'
            digest = hashlib.sha256(img).hexdigest()
            (root / 'res/drawable-nodpi/icon_fb.png').write_bytes(img)
            (root / 'res/drawable-nodpi/icon_hist.png').write_bytes(img)
            (root / 'assets/catalog.tsv').write_text(
                'icon_fb\t甲\t工具\tcom.example.fb\t\n'
                'icon_hist\t乙\t工具\tcom.example.hist\t\n',
                encoding='utf-8',
            )
            (root / 'design/evidence/components-feedback.tsv').write_text(
                'icon_fb\tcom.example.fb\tcom.example.fb.Main\t反馈\n',
                encoding='utf-8',
            )
            (root / 'design/evidence/components-historical.tsv').write_text(
                'icon_hist\tcom.example.hist\tcom.example.hist.Main\t历史\t1.9.3\n',
                encoding='utf-8',
            )
            (root / 'design/demo-sources.tsv').write_text(
                f'icon_fb\tcom.example.fb\tfeedback_icon\t-\t\t1.0\t{digest}\t{digest}\n'
                f'icon_hist\tcom.example.hist\tfeedback_icon\t-\t\t1.0\t{digest}\t{digest}\n',
                encoding='utf-8',
            )
            # Run script with patched ROOT by copying minimal wrapper invocation.
            code = (
                f'import importlib.util, sys\n'
                f'from pathlib import Path\n'
                f'spec = importlib.util.spec_from_file_location("cps", {str(script)!r})\n'
                f'mod = importlib.util.module_from_spec(spec)\n'
                f'spec.loader.exec_module(mod)\n'
                f'mod.ROOT = Path({str(root)!r})\n'
                f'sys.argv = ["cps", "demo", "--require-complete"]\n'
                f'mod.main()\n'
            )
            res = subprocess.run([sys.executable, '-c', code], capture_output=True, text=True)
            self.assertEqual(res.returncode, 0, res.stderr + res.stdout)
            self.assertIn('demo 已核验 2 枚定稿', res.stdout)


if __name__ == '__main__':
    unittest.main()
