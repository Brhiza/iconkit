"""Generic per-pack custom originals table (`design/originals.tsv`) support.

Allows non-Smartisan products with `smartisan: true` (e.g. `ios6`) to ship their
own verified archive of classic original icons in `assets/smartisan/s_<md5>.png`
without modifying the shared master catalog or Smartisan-specific tables.

Format (7-column headerless TSV):
    target\tref\tname\tcategory\tpackages\tsource_url\tsha256

- `target`: active icon ID in `assets/catalog.tsv` (binds as default original
  when user enables "prefer originals"), or `-` (archive-only item visible in
  the originals tab for manual picking).
- `ref`: `s_<32-hex-md5>` matching `assets/smartisan/<ref>.png`.
- `packages`: `-` or space-separated package names (emitted empty when `-`).
- `source_url`: pinned `https://` URL containing a 40-hex commit hash.
- `sha256`: 64-hex SHA-256 digest of the normalized PNG file.
"""
import hashlib
from pathlib import Path
import re

REF_RE = re.compile(r'^s_[a-f0-9]{32}$')
SHA256_RE = re.compile(r'^[a-f0-9]{64}$')
COMMIT_RE = re.compile(r'/[a-f0-9]{40}/')


def _read_rows(path: Path):
    for line_no, raw in enumerate(path.read_text(encoding='utf-8').splitlines(), start=1):
        line = raw.strip()
        if not line or line.startswith('#'):
            continue
        yield line_no, raw.split('\t')


def load_custom_originals(root: Path, verify: bool = False):
    """Return `(catalog_refs, variants, preferred, all_refs)` from `design/originals.tsv`."""
    root = Path(root)
    table = root / 'design/originals.tsv'
    if not table.is_file():
        return {}, [], {}, set()

    assets_sm = root / 'assets/smartisan'
    catalog_refs = {}
    variants = []
    preferred = {}
    all_refs = set()
    seen_sources = set()
    seen_variant_ids = set()

    for line_no, cols in _read_rows(table):
        if len(cols) != 7:
            raise ValueError(f'design/originals.tsv 第 {line_no} 行列数无效（需 7 列）：{len(cols)}')
        target, ref, name, category, packages, source_url, sha256 = (c.strip() for c in cols)
        if not (target and name and category and packages and source_url):
            raise ValueError(f'design/originals.tsv 第 {line_no} 行存在空字段')
        if not REF_RE.fullmatch(ref):
            raise ValueError(f'design/originals.tsv 第 {line_no} 行 ref 无效：{ref}')
        if not SHA256_RE.fullmatch(sha256):
            raise ValueError(f'design/originals.tsv 第 {line_no} 行 sha256 无效：{sha256}')
        if not source_url.startswith('https://') or not COMMIT_RE.search(source_url):
            raise ValueError(f'design/originals.tsv 第 {line_no} 行来源 URL 必须为 https:// 且固定 40 位提交哈希：{source_url}')
        if source_url in seen_sources:
            raise ValueError(f'design/originals.tsv 第 {line_no} 行来源 URL 重复：{source_url}')
        seen_sources.add(source_url)

        if verify:
            png_path = assets_sm / f'{ref}.png'
            if not png_path.is_file():
                raise ValueError(f'assets/smartisan 缺少原图：{ref}.png（{name}）')
            data = png_path.read_bytes()
            if not data.startswith(b'\x89PNG\r\n\x1a\n'):
                raise ValueError(f'原图非有效 PNG：{ref}.png')
            if 's_' + hashlib.md5(data).hexdigest() != ref:
                raise ValueError(f'原图 MD5 与 ref 不匹配：{ref}.png')
            if hashlib.sha256(data).hexdigest() != sha256:
                raise ValueError(f'原图 SHA-256 与清单不匹配：{ref}.png')

        all_refs.add(ref)
        pkg_field = '' if packages == '-' else packages
        if target != '-' and target not in catalog_refs:
            catalog_refs[target] = ref
            preferred[target] = ref
        else:
            vid = 'official_' + hashlib.sha256(source_url.encode('utf-8')).hexdigest()[:24]
            if vid in seen_variant_ids:
                raise ValueError(f'design/originals.tsv 生成重复变体 ID：{vid}')
            seen_variant_ids.add(vid)
            variants.append((vid, name, category, pkg_field, ref))

    if verify:
        actual = {p.stem for p in assets_sm.glob('*.png')} if assets_sm.is_dir() else set()
        if actual != all_refs:
            extra = sorted(actual - all_refs)
            missing = sorted(all_refs - actual)
            raise ValueError(f'assets/smartisan 与 design/originals.tsv 不一致（多余 {extra[:5]}，缺失 {missing[:5]}）')

    return catalog_refs, variants, preferred, all_refs
