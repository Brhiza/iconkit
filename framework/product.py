"""Product identity comes from pack.json and AndroidManifest.xml, never the Git branch."""
import json
import re
from pathlib import Path
from xml.etree import ElementTree as ET

NS = '{http://schemas.android.com/apk/res/android}'
SMARTISAN_DEFAULT_STYLES = frozenset({'toast', 'light'})
BACKDROP_DEFAULT_STYLES = frozenset({'glass', 'toast', 'sugar', 'voxel', 'light', 'line', 'sticker', 'mac84'})
DEFAULT_ORIGINALS_LABEL = '锤子原版'
DEFAULT_ORIGINALS_COPYRIGHT = '锤子原版图标版权归锤子科技所有'
RELEASE_MODES = frozenset({'full', 'on_demand'})
TIERS = frozenset({'release', 'developing'})
ORIGINALS_MODES = frozenset({'none', 'smartisan', 'custom'})


class Product:
    def __init__(self, root):
        self.root = Path(root).resolve()
        config = json.loads((self.root/'pack.json').read_text(encoding='utf-8'))
        required = {'style', 'updates', 'grade'}
        optional = {
            'smartisan', 'backdrop', 'release_mode', 'originals_label', 'originals_copyright',
            'tier', 'webp_quality', 'originals_mode',
        }
        keys = set(config)
        if not required <= keys or not keys <= (required | optional) or type(config['grade']) is not bool:
            raise ValueError('pack.json 必须指定 style、updates 和布尔值 grade（可选 smartisan、backdrop、release_mode、originals_label、originals_copyright、tier、webp_quality、originals_mode）')
        if 'smartisan' in config and type(config['smartisan']) is not bool:
            raise ValueError('pack.json 中 smartisan 必须为布尔值')
        if 'backdrop' in config and type(config['backdrop']) is not bool:
            raise ValueError('pack.json 中 backdrop 必须为布尔值')
        for str_key in ('originals_label', 'originals_copyright'):
            if str_key in config and (type(config[str_key]) is not str or not config[str_key].strip()):
                raise ValueError(f'pack.json 中 {str_key} 必须为非空字符串')
        release_mode = config.get('release_mode', 'full')
        if release_mode not in RELEASE_MODES:
            raise ValueError('pack.json 中 release_mode 仅允许 full 或 on_demand')
        tier = config.get('tier')
        if tier is not None and tier not in TIERS:
            raise ValueError('pack.json 中 tier 仅允许 release 或 developing')
        webp_quality = config.get('webp_quality', 92)
        if type(webp_quality) is not int or not (60 <= webp_quality <= 100):
            raise ValueError('pack.json 中 webp_quality 必须为 60..100 的整数')
        originals_mode = config.get('originals_mode')
        if originals_mode is not None and originals_mode not in ORIGINALS_MODES:
            raise ValueError('pack.json 中 originals_mode 仅允许 none、smartisan 或 custom')
        self.style = config['style']
        self.updates = config['updates']
        self.grade = config['grade']
        self.webp_quality = webp_quality
        self.smartisan = (
            originals_mode != 'none'
            if originals_mode is not None
            else config.get('smartisan', self.style in SMARTISAN_DEFAULT_STYLES)
        )
        self.backdrop = config.get('backdrop', self.style in BACKDROP_DEFAULT_STYLES)
        self.originals_label = config.get('originals_label', DEFAULT_ORIGINALS_LABEL).strip()
        self.originals_copyright = config.get('originals_copyright', DEFAULT_ORIGINALS_COPYRIGHT).strip()
        self.release_mode = release_mode
        self.on_demand = release_mode == 'on_demand'
        self._explicit_tier = tier
        self._explicit_originals_mode = originals_mode
        if self.style == 'toast' and self.on_demand:
            raise ValueError('基础主包 toast 不能设置为 on_demand 模式')
        if not re.fullmatch('[a-z][a-z0-9_]*', self.style) or not re.fullmatch('[a-z0-9][a-z0-9-]*', self.updates):
            raise ValueError('风格键或更新标识无效')
        self.base = self.style == 'toast'
        self.prefix = 'toast' if self.base else 'toast-' + self.style
        self.manifest = ET.parse(self.root/'AndroidManifest.xml').getroot()
        self.package = self.manifest.get('package')
        self.version = self.manifest.get(NS+'versionName','')
        self.code = int(self.manifest.get(NS+'versionCode','0'))
        if self.package != 'com.alice.toast' + ('' if self.base else '.'+self.style):
            raise ValueError('应用包名与风格不一致，请核对签名和清单')
        if not re.fullmatch(r'\d+\.\d+\.\d+(?:[-.][\w.-]+)?', self.version) or not 0 < self.code <= 2100000000:
            raise ValueError('版本名或版本码无效')
        app = self.manifest.find('application')
        if app is None:
            raise ValueError('清单缺少 application')
        self.name = app.get(NS+'label','').removesuffix('图标包')
        if not self.name.startswith('吐司') or len(self.name) <= 2 or not self.name.isalnum():
            raise ValueError('请在清单填写完整产品名称')
        self.custom = self.name.removeprefix('吐司') + ' · 自选'
        if {p.get(NS+'authorities') for p in app.findall('provider')} != {
                self.package+'.'+suffix for suffix in ('updates','feedback','icons')}:
            raise ValueError('内容提供器与应用包名不一致')
        self.tier = self._explicit_tier if self._explicit_tier is not None else ('developing' if '-dev' in self.version else 'release')
        if self._explicit_originals_mode is not None:
            self.originals_mode = self._explicit_originals_mode
        elif not self.smartisan:
            self.originals_mode = 'none'
        elif self.style not in SMARTISAN_DEFAULT_STYLES and self._has_custom_originals_table():
            self.originals_mode = 'custom'
        else:
            self.originals_mode = 'smartisan'

    def _has_custom_originals_table(self):
        table = self.root / 'design/originals.tsv'
        if not table.is_file():
            return False
        return any(
            line.strip() and not line.strip().startswith('#')
            for line in table.read_text(encoding='utf-8').splitlines()
        )

    def has_custom_originals(self):
        return self.originals_mode == 'custom'

    def has_originals_data(self):
        if self.originals_mode == 'none':
            return False
        if self.originals_mode == 'custom':
            return self._has_custom_originals_table()
        if self.style in SMARTISAN_DEFAULT_STYLES:
            return True
        sm_table = self.root / 'design/smartisan.tsv'
        if not sm_table.is_file():
            return True
        return bool(sm_table.read_text(encoding='utf-8').strip())

    def filename(self, mode):
        return f'{self.prefix}-icon-pack-{self.version}{"-debug" if mode=="debug" else ""}.apk'

    def java(self):
        fields = {
            'STYLE': self.style,
            'NAME': self.name,
            'CUSTOM': self.custom,
            'UPDATES': self.updates,
            'PREFIX': self.prefix,
            'ORIGINALS_LABEL': self.originals_label,
            'ORIGINALS_COPYRIGHT': self.originals_copyright,
        }
        constants = [f'    static final String {k}={json.dumps(v,ensure_ascii=False)};' for k,v in fields.items()]
        constants.append('    static final boolean DEVELOPMENT='+str('-dev' in self.version).lower()+';')
        constants.append('    static final boolean SMARTISAN='+str(self.smartisan).lower()+';')
        constants.append('    static final boolean BACKDROP='+str(self.backdrop).lower()+';')
        return 'package com.alice.toast;\nfinal class Product {\n'+'\n'.join(constants)+'\n}\n'
