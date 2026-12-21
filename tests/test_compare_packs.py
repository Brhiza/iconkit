import importlib.util
import tempfile
import unittest
from pathlib import Path

PATH=Path(__file__).resolve().parents[1]/'tools/compare_packs.py'
spec=importlib.util.spec_from_file_location('compare_packs',PATH)
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)


class CompareTests(unittest.TestCase):
    def test_self_packages_excluded_but_real_components_retained(self):
        with tempfile.TemporaryDirectory() as temp:
            assets=Path(temp)/'assets';assets.mkdir()
            (assets/'catalog.tsv').write_text('icon\tName\t类别\tcom.alice.toast com.example.app\t\n')
            (assets/'aliases.tsv').write_text('alias\ticon\ts_old\n')
            (assets/'no-launcher.tsv').write_text('')
            (assets/'appfilter.xml').write_text('<resources><item component="ComponentInfo{com.alice.toast/com.alice.toast.MainActivity}" drawable="toast_self"/><item component="ComponentInfo{com.example.app/com.example.app.Home}" drawable="icon"/></resources>')
            catalog,entries,aliases,inactive=module.load(Path(temp), {'com.alice.toast'})
            self.assertEqual(catalog['icon'],frozenset({'com.example.app'}))
            self.assertEqual(entries,{('item','ComponentInfo{com.example.app/com.example.app.Home}'):'icon'})
            self.assertEqual(aliases['alias'],('icon','s_old'))
            _,_,aliases_no_s,_=module.load(Path(temp), {'com.alice.toast'}, include_smartisan=False)
            self.assertEqual(aliases_no_s['alias'],('icon',))

    def test_component_conflict_fails(self):
        with tempfile.TemporaryDirectory() as temp:
            assets=Path(temp)/'assets';assets.mkdir()
            (assets/'catalog.tsv').write_text('icon\tName\t类别\tcom.example.app\t\n')
            (assets/'aliases.tsv').write_text('');(assets/'no-launcher.tsv').write_text('')
            (assets/'appfilter.xml').write_text('<resources><package name="com.example.app" drawable="a"/><package name="com.example.app" drawable="b"/></resources>')
            with self.assertRaisesRegex(ValueError,'映射冲突'):module.load(Path(temp), {'com.alice.toast'})


if __name__=='__main__':unittest.main()
