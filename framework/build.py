"""Shared macOS/Linux build entry for IconKit products and framework checks."""
import argparse
import fcntl
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
from xml.etree.ElementTree import ParseError
from zipfile import ZipFile, ZIP_DEFLATED

from product import Product

ROOT = Path(__file__).resolve().parents[1]
DIST = ROOT/'dist'
SDK = Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or Path.home()/'Library/Android/sdk').resolve()
BT = SDK/'build-tools/37.0.0'
JAR = SDK/'platforms/android-35/android.jar'
JAVA = ['java','-Djava.awt.headless=true','-Djava.util.concurrent.ForkJoinPool.common.parallelism=7','tools/Grade.java']
SOURCE = Path('src/com/alice/toast')
CORE = Path('framework/src/iconkit')


def run(*args, **options):
    subprocess.run(args,check=True,**options)


def checks(work):
    out = work/'checks'
    out.mkdir()
    run('javac','--release','11','-encoding','UTF-8','-d',out,*CORE.glob('*.java'),*Path('framework').glob('Check*.java'))
    for name in ['Check','CheckThemes']:
        run('java','-ea','-cp',out,name)
    run(sys.executable,'-B','-m','unittest','discover','-s','framework','-p','test_*.py')
    run(sys.executable,'tests/test_compare_packs.py')


def validate(product, release):
    run(sys.executable,'tools/catalog.py')
    from oem import audit
    audit(ROOT)
    if not product.base:
        check = ['tools/check_sugar_sources.py'] if product.style=='sugar' else ['tools/check_pack_sources.py',product.style]
        run(sys.executable,*check,*(['--require-complete'] if release else []))
    if release and '-' in product.version:
        raise ValueError('开发版本不能直接正式签名，请先设置正式版本号')


def stage(product, work, cache):
    from icon_resources import pack
    from templates import build_templates
    assets = work/'assets'
    assets.mkdir()
    for name in ('NOTICE.txt','aliases.tsv','appfilter.xml','catalog.tsv','drawable.xml','launcher-labels.tsv','no-launcher.tsv','search-aliases.tsv'):
        shutil.copyfile(Path('assets')/name,assets/name)
    from official import write_preferences
    write_preferences(ROOT,assets/'official-preferred.tsv')
    from oem import write_variants
    write_variants(ROOT,assets/'official-variants.tsv')
    shutil.copytree('assets/smartisan',assets/'smartisan')
    res = work/'res'
    shutil.copytree('res',res,ignore=shutil.ignore_patterns('drawable-nodpi'))
    graded = work/'graded'
    if product.grade:
        graded.mkdir()
        run(*JAVA,'build',graded)
    else:
        shutil.copytree('res/drawable-nodpi',graded)
    shutil.copyfile(graded/'toast_self.png',res/'mipmap-xxhdpi/ic_launcher.png')
    try:
        pack(graded,res/'drawable-nodpi',cache)
    finally:
        cache.close()
    build_templates(product,work/'templates',assets,res/'drawable-nodpi',BT,JAR)


def compile_app(product,work):
    gen = work/'gen'
    classes = work/'classes'
    dex = work/'dex'
    for folder in (gen,classes,dex):
        folder.mkdir()
    (gen/'Product.java').write_text(product.java(),encoding='utf-8')
    apk = work/'app.apk'
    run(BT/'aapt2','compile','--dir',work/'res','--no-crunch','-o',work/'res.zip')
    run(BT/'aapt2','link','--custom-package','com.alice.toast','-I',JAR,'-o',apk,
        '--manifest','AndroidManifest.xml','--java',gen,'-A',work/'assets',work/'res.zip')
    run('javac','--release','11','-encoding','UTF-8','-classpath',JAR,'-d',classes,
        *gen.rglob('*.java'),*CORE.glob('*.java'),*SOURCE.glob('*.java'))
    run(BT/'d8','--release','--min-api','26','--lib',JAR,'--output',dex,*sorted(classes.rglob('*.class')))
    with ZipFile(apk,'a',compression=ZIP_DEFLATED) as z:
        z.write(dex/'classes.dex','classes.dex')
    run(BT/'zipalign','-f','4',apk,work/'aligned.apk')


def sign(product, work, release):
    output = work/'signed.apk'
    alias = product.prefix+'-release'
    if release:
        store = Path.home()/'.android'/alias/(product.prefix+'.p12')
        if not store.is_file():
            raise ValueError('未找到本机正式密钥，请从备份恢复')
        with subprocess.Popen(['security','find-generic-password','-a',alias,'-s',product.package+'.release','-w'],
                              stdout=subprocess.PIPE) as secret:
            run(BT/'apksigner','sign','--ks',store,'--ks-key-alias',alias,'--ks-pass','stdin',
                '--v4-signing-enabled','false','--out',output,work/'aligned.apk',stdin=secret.stdout)
            if secret.wait():
                raise ValueError('钥匙串未能提供正式签名密码')
    else:
        run(BT/'apksigner','sign','--ks',Path.home()/'.android/debug.keystore','--ks-pass','pass:android',
            '--v4-signing-enabled','false','--out',output,work/'aligned.apk')
    run(BT/'apksigner','verify',output)
    run(BT/'zipalign','-c','4',output)
    return output


def publish_local(product,work,mode,apk,cache):
    target = DIST/product.filename(mode)
    graded = DIST/'graded'
    if graded.exists():
        graded.rename(work/'old-graded')
    try:
        (work/'graded').rename(graded)
        if product.grade:
            run(*JAVA,'preview')
        run(sys.executable,'tools/gallery.py')
        run(sys.executable,'tools/sync_docs.py','--write')
    except Exception:
        if graded.exists():
            graded.rename(work/'graded')
        if (work/'old-graded').exists():
            (work/'old-graded').rename(graded)
        raise
    if mode=='release':
        digest = hashlib.sha256()
        with apk.open('rb') as stream:
            for data in iter(lambda:stream.read(1024*1024),b''):
                digest.update(data)
        (work/'checksum').write_text(digest.hexdigest()+'  '+target.name+'\n')
    apk.replace(target)
    if mode=='release':
        (work/'checksum').replace(target.with_suffix('.apk.sha256'))
    cache.publish(target,work/'index.json')
    print(f'{target}  {target.stat().st_size/2**20:.1f} MiB')


def build(args,work):
    if args.mode=='check':
        checks(work)
        return
    if not (ROOT/'pack.json').is_file():
        raise ValueError('请在产品分支打包，公共分支使用 ./build.sh check')
    from cache import ImageCache
    product = Product(ROOT)
    release = args.mode=='release'
    if not JAR.is_file() or not (BT/'aapt2').is_file():
        raise ValueError('缺少 Android SDK 35 或 Build Tools 37.0.0，请核对 ANDROID_HOME')
    validate(product,release)
    DIST.mkdir(exist_ok=True)
    cache = ImageCache(DIST/('.images-'+args.mode+'.json'),product.package,not args.no_cache)
    stage(product,work,cache)
    compile_app(product,work)
    output = sign(product,work,release)
    run(sys.executable,'tests/verify.py',output)
    run('bash','tools/verify-custom.sh',output)
    publish_local(product,work,args.mode,output,cache)


if __name__=='__main__':
    os.chdir(ROOT)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode',choices=['debug','release','check'],nargs='?',default='debug')
    parser.add_argument('--no-cache',action='store_true',help='强制重新编码全部图标')
    args = parser.parse_args()
    os.environ['ANDROID_HOME'] = str(SDK)
    os.environ.pop('PYTHONOPTIMIZE',None)
    os.environ['PYTHONDONTWRITEBYTECODE'] = '1'
    start = time.monotonic()
    try:
        with (ROOT/'build.sh').open('rb') as lock:
            try:
                fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
            except BlockingIOError:
                raise ValueError('该工作区正在构建，请等待完成后再试')
            with tempfile.TemporaryDirectory(dir=ROOT,prefix='.build.') as tmp:
                build(args,Path(tmp))
        print(f'完成，用时 {time.monotonic()-start:.2f} 秒')
    except (OSError,ParseError,ValueError,TypeError,subprocess.CalledProcessError,ImportError) as e:
        parser.exit(1,f'构建中止，请检查产品配置、依赖与上方错误。{e}\n')
