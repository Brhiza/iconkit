"""从公共工作区只读核对各产品的代码和身份配置。"""
import argparse
from pathlib import Path
from xml.etree.ElementTree import ParseError
from product import Product

ROOT = Path(__file__).resolve().parents[1]


def common(root):
    patterns = ('.gitignore', 'LICENSE', 'tusi', 'build.sh', 'build.gradle.kts', 'proguard-rules.pro', 'settings.gradle.kts', 'gradle.properties',
                'gradlew', 'gradle/wrapper/*', '.github/workflows/toast-build.yml', 'framework/README.md',
                'framework/*.py', 'framework/src/**/*.java',
                'src/**/*.java', 'src/**/*.kt',
                'assets/catalog.tsv', 'assets/appfilter.xml', 'assets/aliases.tsv',
                'assets/launcher-labels.tsv', 'assets/no-launcher.tsv', 'assets/search-aliases.tsv',
                'assets/series-icons.tsv', 'assets/region-series.tsv', 'assets/glass-icon-tuning.tsv',
                'design/oem-packages.tsv', 'design/core-apps.tsv', 'design/glass-tuning-curated.tsv', 'design/evidence/*.tsv',
                'tests/retired.sha256', 'tests/Check*.java', 'tests/test_*.py', 'tests/verify.py',
                'res/mipmap-anydpi-v26/ic_launcher.xml', 'res/values/styles.xml', 'res/values-night/styles.xml',
                'res/xml/network_security_config.xml')
    paths = {p.relative_to(root) for pattern in patterns for p in root.glob(pattern)}
    paths.update(Path('tools') / name for name in (
        'Grade.java PackInfo.java manifest_launchers.py catalog.py check_canvas_scale.py check_pack_sources.py '
        'clean_dist.py compare_packs.py gallery.py sync_docs.py tune_glass_icons.py verify_custom.sh'
    ).split())
    return paths


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('products', nargs='+', type=Path)
    args = parser.parse_args()
    files = common(ROOT)
    seen = set()
    errors = []
    for root in args.products:
        try:
            product = Product(root)
            for key in (product.package, product.updates):
                if key in seen:
                    errors.append(f'{root} 重复使用 {key}')
                seen.add(key)
            for path in sorted(files | common(root)):
                if (path not in files or not (root/path).is_file()
                        or (ROOT/path).read_bytes() != (root/path).read_bytes()):
                    errors.append(f'{product.name} 公共文件不一致 {path}')
        except (OSError, ValueError, TypeError, ParseError) as exc:
            errors.append(f'{root} 无法核验 {exc}')
    if errors:
        parser.exit(1, '\n'.join(errors)+'\n')
    print(f'{len(args.products)} 套产品身份独立，{len(files)} 个公共文件一致')


if __name__ == '__main__':
    main()
