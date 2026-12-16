"""Verify sources and refresh the two icon pack XML resources."""
from pathlib import Path
import hashlib
import re
from collections import defaultdict
import xml.etree.ElementTree as ET
import shutil

root = Path(__file__).resolve().parents[1]
assets = root / 'assets'
png = root / 'res/drawable-nodpi'

def table(file):
    return [line.split('\t') for line in (root / file).read_text().splitlines()]

# Use the same transparent artwork for the launcher and both icon packs.
shutil.copyfile(root/'res/mipmap-xxhdpi/ic_launcher.png', png/'toast_self.png')
icons = table('assets/catalog.tsv')
aliases = table('assets/aliases.tsv')
names = {k for k, *_ in icons}
assert len(names) == len(icons)
sources = {k: source for k, name, category, source in table('design/sources.tsv')}
assert names == sources.keys()
official = {p: key for p, key, *_ in table('design/smartisan.tsv')}
assert len(official) == 588
for key in set(official.values()):
    data = (assets / 'smartisan' / (key + '.png')).read_bytes()
    assert key == 's_' + hashlib.md5(data).hexdigest()
assert set(official.values()) == {f.stem for f in (assets / 'smartisan').glob('*.png')}
refs = {k: r for k,n,s,p,r in icons}
for k, base, ref in aliases:
    assert k not in names and base in names
    shutil.copyfile(png / (base+'.png'),png / (k+'.png'))
    refs[k] = ref
assert set(refs) == {f.stem for f in png.glob('*.png')}
assert {key for key in refs.values() if key} == set(official.values())
for k in names:
    data = (png/(k+'.png')).read_bytes()
    assert data.startswith(b'\x89PNG') and 's_'+hashlib.md5(data).hexdigest() not in refs.values(), k
# A different app can share an official icon's package. Exclude only
# reviewed components and still require the original app to be mapped.
excluded = {(f'ComponentInfo{{{pkg}/{activity}}}', key)
            for pkg, activity, key in table('design/smartisan-exclusions.tsv')}
official_mapped = set()
mapped=set()
package_icons = defaultdict(set)
for node in ET.parse(assets/'appfilter.xml').getroot():
    if node.tag not in ('package','item'):continue
    pkg = node.get('name') or node.get('component').split('{')[1].split('/')[0]
    key = node.attrib['drawable']
    assert key in refs and not key.startswith('generic_'), key
    component = (node.get('component'), key)
    if component in excluded:
        assert node.tag == 'item' and pkg in official and not refs[key], component
        excluded.remove(component)
    else:
        assert refs[key] == official.get(pkg,''), (pkg,key)
        if pkg in official:
            official_mapped.add(pkg)
    mapped.add(pkg)
    package_icons[pkg].add(key)
assert not excluded, excluded
assert official.keys() == official_mapped

# Some launchers look up a drawable by the lower-case package with dots
# converted to underscores. Never collapse distinct packages or multi-icon apps.
by_resource = defaultdict(list)
for pkg in mapped:
    resource = pkg.lower().replace('.', '_')
    if re.fullmatch('[a-z][a-z0-9_]*', resource):
        by_resource[resource].append(pkg)
fallbacks = ET.Element('resources')
for resource, packages in sorted(by_resource.items()):
    if len(packages) != 1 or resource in refs:
        continue
    candidates = package_icons[packages[0]]
    if len(candidates) == 1:
        ET.SubElement(fallbacks, 'item', type='drawable', name=resource).text = '@drawable/' + next(iter(candidates))
ET.indent(fallbacks)
ET.ElementTree(fallbacks).write(root/'res/values/package_icons.xml', encoding='utf-8', xml_declaration=True)
print(f'主包已生成 {len(fallbacks)} 个包名资源别名')
catalog = ET.Element('resources')
for k,name,section,packages,ref in icons:
    if not k.startswith('calendar_d'):
        ET.SubElement(catalog,'item',name=name,drawable=k)
ET.indent(catalog)
ET.ElementTree(catalog).write(assets/'drawable.xml',encoding='utf-8',xml_declaration=True)
(root/'res/xml').mkdir(exist_ok=True)
for name in ['appfilter.xml','drawable.xml']:
    shutil.copyfile(assets / name, root/'res/xml'/name)
print(f'校验通过，{len(icons)} 枚自制，{len(mapped)} 个包名，{len(official)} 个官方适配')
# Only package-level matches may require manual selection on component-only launchers.
components={entry.get('component')[14:].split('/')[0] for entry in ET.parse(assets/'appfilter.xml').iter('item')}
labels={pkg: name for _,name,_,pkgs,_ in icons for pkg in pkgs.split()}
# A no-launcher finding applies to a package and version, never to the whole icon.
inactive = table('assets/no-launcher.tsv')
without_launcher = {p for p, name, version, kind in inactive if version and kind and labels.get(p) == name}
assert len(inactive) == len(without_launcher) and without_launcher <= mapped-components
(root/'design/package-only.tsv').write_text(''.join(
    f'{pkg}\t{labels[pkg]}\n' for pkg in sorted(mapped-components-without_launcher)))

# No retired monogram tiles, even if a stale file gets renamed or used for a regional variant.
retired = set((root/'tests/retired.sha256').read_text().splitlines())
illustrations = table('design/illustrations.tsv')
drawn = {k for k, sheet, subject in illustrations if subject.strip()}
assert len(drawn) == len(illustrations) and len(drawn) >= 1394
dates = {'calendar_d'+str(d) for d in range(1,32)}
assert all(sources[k] == '吐司专绘' for k in drawn)
assert all(sources[k] == '日期页' for k in dates)
assert '吐司系列' not in sources.values()
seen = set()
for key in refs:
    digest = hashlib.sha256((png/(key+'.png')).read_bytes()).hexdigest()
    assert digest not in retired, key
    if key in drawn or key in dates:
        assert digest not in seen, key
        seen.add(digest)
