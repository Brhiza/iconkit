"""Product identity comes from pack.json and AndroidManifest.xml, never the Git branch."""
import json
import re
from pathlib import Path
from xml.etree import ElementTree as ET

NS = '{http://schemas.android.com/apk/res/android}'


class Product:
    def __init__(self, root):
        self.root = Path(root).resolve()
        config = json.loads((self.root/'pack.json').read_text(encoding='utf-8'))
        if set(config) != {'style','updates','grade'} or type(config['grade']) is not bool:
            raise ValueError('pack.json 必须指定 style、updates 和布尔值 grade')
        self.style = config['style']
        self.updates = config['updates']
        self.grade = config['grade']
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
        self.custom = ('吐司' if self.base else self.name) + ' · 自选'
        if {p.get(NS+'authorities') for p in app.findall('provider')} != {
                self.package+'.'+suffix for suffix in ('updates','feedback','icons')}:
            raise ValueError('内容提供器与应用包名不一致')

    def filename(self, mode):
        return f'{self.prefix}-icon-pack-{self.version}{"-debug" if mode=="debug" else ""}.apk'

    def java(self):
        fields = {'STYLE':self.style,'NAME':self.name,'CUSTOM':self.custom,'UPDATES':self.updates,'PREFIX':self.prefix}
        constants = [f'    static final String {k}={json.dumps(v,ensure_ascii=False)};' for k,v in fields.items()]
        constants.append('    static final boolean DEVELOPMENT='+str('-dev' in self.version).lower()+';')
        return 'package com.alice.toast;\nfinal class Product {\n'+'\n'.join(constants)+'\n}\n'
