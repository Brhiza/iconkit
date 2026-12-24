"""Index verified Smartisan originals independently from each pack's artwork."""
import hashlib
import re
from xml.etree import ElementTree as ET

if __package__:
    from .common import component_package
else:
    from common import component_package


def rows(path):
    for line in path.read_text(encoding='utf-8').splitlines():
        yield line.split('\t')


def check_sources(design, components):
    def digest(value):
        return re.fullmatch('[a-f0-9]{64}', value)

    tables = set()
    for key,url,sha in rows(design/'smartisan-tables.tsv'):
        if (key in tables or not digest(sha) or not url.startswith('https://')
                or not re.search('/[a-f0-9]{40}/',url)):
            raise ValueError('组件表来源重复或未固定版本 '+key)
        tables.add(key)
    apks = set()
    for pkg,activity,kind,version,url,manifest,apk,cert in rows(design/'smartisan-apks.tsv'):
        if ((pkg,activity) in apks or kind not in ('activity','alias') or not version
                or not url.startswith('https://') or not digest(manifest)
                or ((apk,cert) != ('-','-') and
                    not (digest(apk) and all(map(digest,cert.split(',')))))):
            raise ValueError('APK 入口依据重复或无效 '+pkg+'/'+activity)
        apks.add((pkg,activity))
    used = set()
    for pkg,activity,evidence in components:
        keys = set(evidence.split(','))
        if ('apk' in keys) != ((pkg,activity) in apks):
            raise ValueError('APK 依据与入口不一致 '+pkg+'/'+activity)
        apks.discard((pkg,activity))
        used.update(keys)
    if apks or used-{'apk','iuni','arc','delta','mist','lawn'} != tables:
        raise ValueError('原版启动入口与来源表不一致，请检查缺失或多余的依据')


def library(root, verify=False):
    design = root/'design'
    aliases = {k:b for k,b,_ in rows(root/'assets/aliases.tsv')}
    catalog = {k:ref for k,_,_,_,ref in rows(root/'assets/catalog.tsv')}
    targets = {}
    for node in ET.parse(root/'assets/appfilter.xml').getroot():
        if node.tag in ('package','item'):
            pkg = node.get('name') or component_package(node.get('component'))
            key = node.attrib['drawable']
            targets.setdefault(pkg,{}).setdefault(aliases.get(key,key),set()).add(key)
    variants, preferred, firmware = [], {}, {}
    images, sources = set(), set()
    archive, exact_only = {}, set()
    manual = set()
    labels = {}
    for pkg,status,other,evidence in rows(design/'smartisan-labels.tsv'):
        if pkg in labels or status not in ('record','visual','pending') or not evidence.strip():
            raise ValueError('原版名称依据重复或不完整 '+pkg)
        labels[pkg] = ('' if other=='-' else other,status)

    def bind(key, ref):
        if key in preferred:
            raise ValueError('重复的原版优先规则 '+key)
        preferred[key] = ref

    for pkg,ref,name,category,target,source,meta,date,sha in rows(design/'smartisan-library.tsv'):
        if not (name and category and date and re.fullmatch(r'[\w.]+',pkg)
                and re.fullmatch('s_[0-9a-f]{32}',ref) and re.fullmatch('[0-9a-f]{64}',sha)):
            raise ValueError('原图记录缺少名称、包名或摘要 '+pkg)
        if source in sources:
            raise ValueError('原图来源重复 '+source)
        sources.add(source)
        if meta == 'apk':
            firmware[source] = (pkg,sha)
        elif meta == 'media/icon':
            if not re.fullmatch(r'[\w-]+/(?:system/)?media/icon/'+re.escape(pkg)+r'/[\w.-]+',source):
                raise ValueError('固件图标路径与包名不一致 '+pkg)
        else:
            for kind,url,suffix in [('drawable',source,'png'),('info',meta,'xml')]:
                prefix = 'https://icon.smartisan.com/'+kind+'/'+pkg+'/'
                if not re.fullmatch(re.escape(prefix)+r'[\w.-]+\.'+suffix,url):
                    raise ValueError('官方图标地址与包名不一致 '+pkg)
        if verify:
            data = (root/'assets/smartisan'/(ref+'.png')).read_bytes()
            if (not data.startswith(b'\x89PNG\r\n\x1a\n') or hashlib.sha256(data).hexdigest()!=sha
                    or 's_'+hashlib.md5(data).hexdigest()!=ref):
                raise ValueError('原图摘要不一致 '+pkg)
        images.add(ref)
        # Explicit launcher evidence and the device-only fallback are separate.
        if target in ('*','='):
            if pkg in targets:
                raise ValueError('已有适配，需按入口核对原图 '+pkg)
            if pkg in archive:
                raise ValueError('原版包名存在多个默认版本 '+pkg)
            archive[pkg] = ref
            if target == '*':
                bind(pkg+'/',ref)
            else:
                exact_only.add(pkg)
        elif target == '-':
            manual.add(pkg)
        else:
            if target not in targets.get(pkg,{}):
                raise ValueError('原版规则未命中指定用途 '+pkg+' '+target)
            for key in targets[pkg][target]:
                bind(pkg+'/'+key,ref)
        if name == pkg or name.startswith(pkg+' · '):
            raise ValueError('原版缺少可读名称 '+pkg)
        variant = ('official_'+hashlib.sha256(source.encode()).hexdigest()[:24],name,category,pkg,ref)
        variants.append(variant+labels.get(pkg,()))
    missing = labels.keys() - archive.keys() - manual
    if missing:
        raise ValueError('名称依据缺少对应原图 '+str(sorted(missing)))
    components = list(rows(design/'smartisan-components.tsv'))
    if verify:
        check_sources(design, components)
    for pkg,activity,evidence in components:
        if (pkg not in archive or not evidence.strip()
                or not re.fullmatch(r'[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$-]*)+',activity)):
            raise ValueError('原版启动入口无对应包名、完整类名或依据 '+pkg+' '+activity)
        bind('ComponentInfo{'+pkg+'/'+activity+'}',archive[pkg])
        exact_only.discard(pkg)
    if exact_only:
        raise ValueError('限定精确匹配的原版缺少启动组件 '+str(sorted(exact_only)))
    for key,ref in rows(design/'smartisan-roles.tsv'):
        if catalog.get(key)!='' or ref not in images:
            raise ValueError('通用原图不能覆盖已有专图 '+key)
        bind(key,ref)
    return variants,preferred,firmware


def write_preferences(root, path):
    _,mapping,_ = library(root)
    path.write_text(''.join(k+'\t'+v+'\n' for k,v in sorted(mapping.items())),encoding='utf-8')
