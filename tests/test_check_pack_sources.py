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

    def test_on_demand_release_gates(self):
        import json
        script = Path(__file__).resolve().parents[1] / 'tools/check_pack_sources.py'
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            for sub in ('assets', 'design/evidence', 'res/drawable-nodpi'):
                (root / sub).mkdir(parents=True)
            img = b'\x89PNG\r\n\x1a\nfake'
            digest = hashlib.sha256(img).hexdigest()
            (root / 'pack.json').write_text(
                json.dumps(dict(style='demo', updates='toast-demo', grade=False, release_mode='on_demand')),
                encoding='utf-8',
            )
            (root / 'assets/catalog.tsv').write_text(
                'toast_self\t吐司\t系统\t\t\n'
                'app_core\t核心\t工具\tcom.example.core\t\n'
                'app_tail\t长尾\t工具\tcom.example.tail\t\n',
                encoding='utf-8',
            )
            (root / 'design/core-apps.tsv').write_text(
                'app_core\tT1\t工具\t榜一\n',
                encoding='utf-8',
            )
            (root / 'design/evidence/components-feedback.tsv').write_text(
                'app_core\tcom.example.core\tcom.example.core.Main\t反馈\n',
                encoding='utf-8',
            )
            (root / 'res/drawable-nodpi/toast_self.png').write_bytes(img)
            (root / 'res/drawable-nodpi/app_core.png').write_bytes(img)
            (root / 'design/demo-sources.tsv').write_text(
                f'toast_self\t-\toriginal_concept\t-\t\t\t{digest}\t{digest}\n'
                f'app_core\tcom.example.core\tfeedback_icon\t-\t\t1.0\t{digest}\t{digest}\n',
                encoding='utf-8',
            )

            def run_check(*extra_args):
                args_list = ['cps', 'demo', *extra_args]
                code = (
                    f'import importlib.util, sys\n'
                    f'from pathlib import Path\n'
                    f'spec = importlib.util.spec_from_file_location("cps", {str(script)!r})\n'
                    f'mod = importlib.util.module_from_spec(spec)\n'
                    f'spec.loader.exec_module(mod)\n'
                    f'mod.ROOT = Path({str(root)!r})\n'
                    f'sys.argv = {args_list!r}\n'
                    f'mod.main()\n'
                )
                return subprocess.run([sys.executable, '-c', code], capture_output=True, text=True)

            # 1. T1 完成且所有现存 PNG 已核验 -> 通过，允许长尾未画
            ok = run_check('--require-release')
            self.assertEqual(ok.returncode, 0, ok.stderr + ok.stdout)
            self.assertIn('常用 T1 1/1', ok.stdout)

            # 2. 混入未核验占位 PNG -> 拦截
            (root / 'res/drawable-nodpi/app_tail.png').write_bytes(img)
            bad_unverified = run_check('--require-release')
            self.assertNotEqual(bad_unverified.returncode, 0)
            self.assertIn('app_tail', bad_unverified.stderr + bad_unverified.stdout)
            (root / 'res/drawable-nodpi/app_tail.png').unlink()

            # 3. 缺 T1 -> 拦截
            (root / 'design/core-apps.tsv').write_text(
                'app_core\tT1\t工具\t榜一\n'
                'app_tail\tT1\t工具\t榜一\n',
                encoding='utf-8',
            )
            bad_t1 = run_check('--require-release')
            self.assertNotEqual(bad_t1.returncode, 0)
            self.assertIn('常用 T1', bad_t1.stderr + bad_t1.stdout)

            # 4. 已适配主图命中系列表但缺系列 PNG -> 拦截
            (root / 'design/core-apps.tsv').write_text('app_core\tT1\t工具\t榜一\n', encoding='utf-8')
            (root / 'assets/series-icons.tsv').write_text(
                'app_core\tbank\t银行卡\tseries_app_core\n', encoding='utf-8'
            )
            bad_series = run_check('--require-release')
            self.assertNotEqual(bad_series.returncode, 0)
            self.assertIn('series_app_core', bad_series.stderr + bad_series.stdout)
            (root / 'assets/series').mkdir(parents=True)
            (root / 'assets/series/series_app_core.png').write_bytes(img)
            ok_series = run_check('--require-release')
            self.assertEqual(ok_series.returncode, 0, ok_series.stderr + ok_series.stdout)


if __name__ == '__main__':
    unittest.main()
