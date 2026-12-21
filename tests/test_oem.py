import csv
import tempfile
import unittest
from pathlib import Path

import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'framework'))
from oem import audit, rows, write_variants


class OemInventoryTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        assets = self.root/'assets'
        design = self.root/'design'
        assets.mkdir()
        design.mkdir()
        (assets/'catalog.tsv').write_text('files\t文件\t系统\tcom.test.files\ts_base\n')
        (assets/'aliases.tsv').write_text('alt\tfiles\ts_alt\n')
        (assets/'appfilter.xml').write_text(
            '<resources><item component="ComponentInfo{com.test.files/test.Files}" drawable="alt"/>'
            '<package name="com.test.other" drawable="files"/></resources>')
        (design/'smartisan-preferences.tsv').write_text('alt\ts_alt\tpath\tdigest\n')
        self.packages = design/'oem-packages.tsv'
        self.packages.write_text('测试\tcom.test.files\n')

    def test_variant_and_unlisted_package(self):
        dest = self.root/'variants.tsv'
        write_variants(self.root, dest)
        self.assertEqual(rows(dest), [['alt','文件 · 系统版','系统','com.test.files','s_alt']])
        report = self.root/'report.csv'
        audit(self.root, report)
        with report.open(encoding='utf-8-sig') as f:
            _, tracked, candidate = csv.reader(f)
        self.assertEqual(tracked[4:6], ['1','s_alt'])
        self.assertEqual(candidate[:2], ['待核对','com.test.other'])

    def test_duplicate_or_missing_package(self):
        for pkg in ('com.test.files','com.test.unknown'):
            self.packages.write_text('测试\tcom.test.files\n其他\t'+pkg+'\n')
            with self.assertRaises(ValueError):
                audit(self.root)

    def test_without_smartisan(self):
        (self.root/'design/smartisan-preferences.tsv').unlink()
        (self.root/'pack.json').write_text('{"style":"flow","updates":"toast-flow","grade":false}')
        providers=''.join(f'<provider android:authorities="com.alice.toast.flow.{suffix}"/>' for suffix in ['updates','feedback','icons'])
        (self.root/'AndroidManifest.xml').write_text(
            f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.alice.toast.flow" '
            f'android:versionCode="1" android:versionName="0.1.0-dev">'
            f'<application android:label="吐司流光图标包">{providers}</application></manifest>'
        )
        dest = self.root/'variants.tsv'
        write_variants(self.root, dest)
        self.assertEqual(rows(dest), [])
        report = self.root/'report.csv'
        audit(self.root, report)
        with report.open(encoding='utf-8-sig') as f:
            _, tracked, candidate = csv.reader(f)
        self.assertEqual(tracked[4:6], ['1', '未收录'])
        self.assertEqual(candidate[:2], ['待核对', 'com.test.other'])
