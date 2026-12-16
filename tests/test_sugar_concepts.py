import hashlib
import importlib.util
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

PATH = Path(__file__).resolve().parents[1] / 'tools/check_sugar_sources.py'
spec = importlib.util.spec_from_file_location('check_sugar_sources', PATH)
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)


class ConceptSourceTest(unittest.TestCase):
    def test_concepts_only_cover_generic_items_without_packages(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ('assets', 'design', 'res/drawable-nodpi'):
                (root / name).mkdir(parents=True)
            png = root / 'res/drawable-nodpi/generic_gear.png'
            png.write_bytes(b'test image')
            image_hash = hashlib.sha256(png.read_bytes()).hexdigest()
            (root / 'assets/catalog.tsv').write_text('generic_gear\t齿轮\t系统\t\t\n')
            sources = root / 'design/sugar-sources.tsv'
            sources.write_text(f'generic_gear\t-\toriginal_concept\t-\t\t\t{"a" * 64}\t{image_hash}\n')
            with patch.object(checker, 'ROOT', root), patch.object(sys, 'argv', ['check']):
                checker.main()
                (root / 'assets/catalog.tsv').write_text('generic_gear\t齿轮\t系统\tcom.example.app\t\n')
                with self.assertRaises(SystemExit):
                    checker.main()

    def test_legacy_design_requires_registered_digest_without_claiming_a_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for folder in ['assets','design','res/drawable-nodpi']:
                (root/folder).mkdir(parents=True)
            data=b'fixture'
            (root/'res/drawable-nodpi/legacy.png').write_bytes(data)
            (root/'assets/catalog.tsv').write_text('legacy\t旧应用\t工具\tcom.example.app\t\n')
            sha=hashlib.sha256(data).hexdigest()
            approved=root/'design/legacy-designs.tsv'
            sources=root/'design/sugar-sources.tsv'
            with patch.object(checker,'ROOT',root), patch.object(sys,'argv',['check','--require-complete']):
                for digest,pkg,valid in [('a'*64,'-',True),('b'*64,'-',False),('a'*64,'com.example.app',False)]:
                    approved.write_text(f'legacy\t{digest}\n')
                    sources.write_text(f'legacy\t{pkg}\tlegacy_design_unverified\t-\t\t\t{"a"*64}\t{sha}\n')
                    if valid:
                        checker.main()
                    else:
                        with self.assertRaises(SystemExit):
                            checker.main()

    def test_date_pages_are_restricted_to_day_1_through_31(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ('assets', 'design', 'res/drawable-nodpi'):
                (root / name).mkdir(parents=True)
            image = b'date image'
            image_hash = hashlib.sha256(image).hexdigest()
            with patch.object(checker, 'ROOT', root), patch.object(sys, 'argv', ['check']):
                for ident, valid in [('calendar_d1', True), ('calendar_d31', True), ('calendar_d32', False)]:
                    (root / 'assets/catalog.tsv').write_text(f'{ident}\t日历\t系统\t\t\n')
                    (root / 'res/drawable-nodpi' / f'{ident}.png').write_bytes(image)
                    (root / 'design/sugar-sources.tsv').write_text(f'{ident}\t-\toriginal_concept\t-\t\t\t{"a" * 64}\t{image_hash}\n')
                    if valid:
                        checker.main()
                    else:
                        with self.assertRaises(SystemExit):
                            checker.main()


if __name__ == '__main__':
    unittest.main()
