"""核对产品定稿及覆盖，正式构建拒绝未完成的目录。"""
import argparse
import csv
import hashlib
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
DIGEST = re.compile(r"[0-9a-f]{64}")


def rows(path):
    with path.open(encoding="utf-8", newline="") as file:
        return list(csv.reader(file, delimiter="\t"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("style")
    parser.add_argument("--require-complete", action="store_true")
    args = parser.parse_args()
    if not re.fullmatch("[a-z][a-z0-9_]*", args.style):
        parser.error("风格键无效")

    ids = [row[0] for row in rows(ROOT / "assets/catalog.tsv")]
    catalog = set(ids)
    if len(catalog) != len(ids):
        raise SystemExit("图标目录含重复 ID")
    seen = set()
    artwork = ROOT / "res/drawable-nodpi"
    for row in rows(ROOT / "design" / f"{args.style}-sources.tsv"):
        if len(row) != 8:
            raise SystemExit("图标来源字段数量不正确")
        icon, _, origin, url, _, _, reference, image_hash = row
        if not re.fullmatch("[a-z0-9_]+", icon) or icon not in catalog or icon in seen:
            raise SystemExit(f"图标来源 ID 无效、重复或不在目录：{icon}")
        if not origin or not (url == "-" or url.startswith("https://")) or not all(
            DIGEST.fullmatch(digest) for digest in (reference, image_hash)
        ):
            raise SystemExit(f"图标来源不完整：{icon}")
        image = artwork / f"{icon}.png"
        if not image.is_file() or hashlib.sha256(image.read_bytes()).hexdigest() != image_hash:
            raise SystemExit(f"图标资源与定稿摘要不一致：{icon}")
        if icon == "toast_self" and image.read_bytes() != (ROOT / "res/mipmap-xxhdpi/ic_launcher.png").read_bytes():
            raise SystemExit("桌面启动图与库内吐司图标不一致")
        seen.add(icon)

    remaining = len(catalog - seen)
    print(f"{args.style} 已核验 {len(seen)} 枚定稿，待制作 {remaining} 枚")
    if args.require_complete and remaining:
        raise SystemExit("正式构建要求全目录定稿，请先补齐缺图及来源。")


if __name__ == "__main__":
    main()
