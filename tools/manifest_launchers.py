"""Read actual launcher filters from an aapt2 dump xmltree of AndroidManifest.xml."""
import re


def read_launchers(f):
    text = f.read_text(encoding='utf-8')
    pkg = f.stem
    if not re.search(r'^ +A: package="'+re.escape(pkg)+'"', text, re.M):
        raise ValueError('清单包名与目标不符 '+pkg)
    rows = {}
    # Namespace declarations can change the indentation even within a manifest.
    records = re.split(r'(?=^ *E: (?:activity(?:-alias)?|service|provider|receiver|application) )',
                       text, flags=re.M)
    for record in records:
        match = re.match(r'^ *E: (activity(?:-alias)?) ', record)
        if not match:
            continue
        attrs = re.split(r'^ *E: ', record, maxsplit=2, flags=re.M)[1]
        if '(0x01010010)=false' in attrs:
            continue
        filters = []
        filter_depth = None
        for node in re.finditer(r'^([ ]*)E: (\S+) [^\n]*\n((?:[ ]*A: [^\n]*\n?)*)', record, re.M):
            depth, tag, attributes = len(node[1]), node[2], node[3]
            if filter_depth is not None and depth <= filter_depth:
                filter_depth = None
            if filter_depth is None:
                if tag == 'intent-filter':
                    filter_depth = depth
                    filters.append([])
                    child_depth = None
            else:
                if child_depth is None:
                    child_depth = depth
                if depth == child_depth:
                    filters[-1].append((tag, attributes))
        for children in filters:
            if any(tag == 'data' for tag, _ in children):
                continue

            def has(tag, value):
                return any(child == tag and '(0x01010003)="'+value+'"' in attributes
                           for child, attributes in children)
            if not (has('action','android.intent.action.MAIN') and
                    has('category','android.intent.category.LAUNCHER')):
                continue
            # Obfuscated builds sometimes preserve only android:name's resource ID.
            raw = re.search(r'\(0x01010003\)="([^"]+)"',attrs)
            if not raw:
                raise ValueError('启动类缺少可解析的名称 '+pkg)
            name = raw[1]
            if name.startswith('.'):
                name = pkg+name
            elif '.' not in name:
                name = pkg+'.'+name
            if not re.fullmatch(r'[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$-]*)+',name):
                raise ValueError('启动类名称无效 '+pkg)
            kind = 'alias' if match[1]=='activity-alias' else 'activity'
            rows[name] = kind+(' (optional)' if '(0x0101000e)=false' in attrs else '')
    return rows
