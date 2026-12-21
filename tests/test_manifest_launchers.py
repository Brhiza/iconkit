import tempfile
import unittest
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.manifest_launchers import read_launchers


class ManifestTest(unittest.TestCase):
    def test_filters_and_alias(self):
        tree = """  E: manifest (line=1)
    A: package="demo.pkg"
      E: activity-alias (line=2)
        A: (0x01010003)=".Open"
          E: intent-filter (line=3)
              E: action (line=4)
                A: android:name(0x01010003)="android.intent.action.MAIN"
              E: category (line=5)
                A: android:name(0x01010003)="android.intent.category.LAUNCHER"
"""
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp)/'demo.pkg.xml'
            f.write_text(tree)
            self.assertEqual(read_launchers(f),{'demo.pkg.Open':'alias'})
            f.write_text(tree.replace('              E: category','          E: intent-filter (line=5)\n              E: category'))
            self.assertFalse(read_launchers(f))
            nested = tree.replace(
                '              E: category',
                '              E: intent-filter (line=5)\n'
                '                  E: action (line=6)\n'
                '                    A: (0x01010003)="android.intent.action.VIEW"\n'
                '              E: category')
            f.write_text(nested)
            self.assertEqual(read_launchers(f), {'demo.pkg.Open': 'alias'})
            f.write_text(tree.replace('A: (0x','A: android:exported(0x01010010)=false\n        A: (0x'))
            self.assertFalse(read_launchers(f))
            f.write_text(tree.replace('demo.pkg','wrong.pkg'))
            with self.assertRaises(ValueError):
                read_launchers(f)
