"""Build-time uniform sizing for Smartisan originals (keeps source PNG hashes intact)."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
from io import BytesIO
import json
import os
from pathlib import Path
import shutil

from PIL import Image

NORM_VERSION = 1
CANVAS_SIZE = 288
ALPHA_CUTOFF = 12
MIN_REAL_SIDE = 16


def target_content_side(style):
    return 272 if style == 'toast' else 236


def _sha256_bytes(data):
    return hashlib.sha256(data).hexdigest()


def normalize_bytes(src_bytes, style):
    """Normalize an original PNG onto a 288x288 transparent canvas matching the pack's scale."""
    with Image.open(BytesIO(src_bytes)) as raw:
        im = raw.convert('RGBA')
    w, h = im.size
    if max(w, h) < MIN_REAL_SIDE:
        return src_bytes
    alpha_mask = im.getchannel('A').point(lambda v: 0 if v <= ALPHA_CUTOFF else v)
    bbox = alpha_mask.getbbox()
    if bbox:
        im = im.crop(bbox)
    bw, bh = im.size
    longest = max(bw, bh)
    if longest <= 0:
        return src_bytes
    target = target_content_side(style)
    scale = target / longest
    nw = max(1, min(CANVAS_SIZE, int(round(bw * scale))))
    nh = max(1, min(CANVAS_SIZE, int(round(bh * scale))))
    if nw != bw or nh != bh:
        im = im.resize((nw, nh), Image.Resampling.LANCZOS)
    canvas = Image.new('RGBA', (CANVAS_SIZE, CANVAS_SIZE), (0, 0, 0, 0))
    canvas.paste(im, ((CANVAS_SIZE - nw) // 2, (CANVAS_SIZE - nh) // 2), im)
    buf = BytesIO()
    canvas.save(buf, format='PNG', compress_level=6)
    return buf.getvalue()


def stage_normalized_originals(src_dir, refs, style, cache_dir, cache_json, dst_dir, use_cache=True):
    """Populate `dst_dir` with uniformly scaled originals, reusing an incremental SHA-256 cache."""
    src_dir = Path(src_dir)
    cache_dir = Path(cache_dir)
    cache_json = Path(cache_json)
    dst_dir = Path(dst_dir)
    dst_dir.mkdir(parents=True, exist_ok=True)
    refs = sorted(refs)
    cached_entries = {}
    if use_cache and cache_json.is_file():
        try:
            payload = json.loads(cache_json.read_text(encoding='utf-8'))
            if payload.get('version') == NORM_VERSION and payload.get('style') == style:
                cached_entries = payload.get('entries', {})
        except (OSError, ValueError):
            cached_entries = {}

    workers = min(os.cpu_count() or 4, 12)

    def _process(ref):
        name = f'{ref}.png'
        src_bytes = (src_dir / name).read_bytes()
        src_sha = _sha256_bytes(src_bytes)
        record = cached_entries.get(name)
        cached_path = cache_dir / name
        out_path = dst_dir / name
        if (
            use_cache
            and record
            and len(record) == 2
            and record[0] == src_sha
            and cached_path.is_file()
        ):
            cached_bytes = cached_path.read_bytes()
            if _sha256_bytes(cached_bytes) == record[1]:
                shutil.copyfile(cached_path, out_path)
                return name, [src_sha, record[1]], False
        norm_bytes = normalize_bytes(src_bytes, style)
        out_path.write_bytes(norm_bytes)
        return name, [src_sha, _sha256_bytes(norm_bytes)], True

    if len(refs) < 32:
        results = [_process(ref) for ref in refs]
    else:
        with ThreadPoolExecutor(workers) as pool:
            results = list(pool.map(_process, refs))

    entries = {name: pair for name, pair, _ in results}
    rebuilt = sum(1 for _, _, did in results if did)
    print(f'归一化原版图标 {rebuilt} 枚，复用 {len(results) - rebuilt} 枚（目标 {target_content_side(style)} / {CANVAS_SIZE}）', flush=True)
    return {'version': NORM_VERSION, 'style': style, 'entries': entries}
