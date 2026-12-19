"""Export static package icons from a trusted local APK with PNG or WebP drawables."""
import argparse
import csv
import re
import time
import xml.etree.ElementTree as ET
from collections import defaultdict
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from PIL import Image

FORMATS = {"itz": ("icons/", 192), "mtz": ("res/drawable-xxhdpi/", 192)}
MTZ_PREVIEW = "preview/preview_icons_0.jpg"
VIVO_PREVIEWS = ("preview/preview_launcher_1.png", "thumb/thumb_0.png")


def load_aliases(apk):
    if "assets/aliases.tsv" not in apk.namelist():
        return {}
    aliases = {}
    for line in apk.read("assets/aliases.tsv").decode("utf-8").splitlines():
        parts = line.split("\t")
        if len(parts) >= 2:
            aliases[parts[0]] = parts[1]
    return aliases


def mapping(xml, aliases=None):
    aliases = aliases or {}
    groups = defaultdict(set)
    for entry in ET.fromstring(xml):
        if entry.tag not in ("item", "package"):
            continue
        if entry.tag == "item":
            match = re.fullmatch(r"ComponentInfo\{([\w.]+)/[^/{}]+\}", entry.attrib["component"])
            if not match:
                raise ValueError("启动组件格式错误")
            package = match[1]
        else:
            package = entry.attrib["name"]
        key = entry.attrib["drawable"]
        if not re.fullmatch(r"[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)*", package) or not re.fullmatch(r"[a-z0-9_]+", key):
            raise ValueError(f"包名或图片编号异常 {package} {key}")
        groups[package].add(aliases.get(key, key))
    if not groups:
        raise ValueError("未找到图标映射")
    return groups


def description(fmt, args):
    root = ET.Element("theme" if fmt == "itz" else "MIUI-Theme")
    fields = dict(title=args.title, author=args.author, designer=args.author, description=args.title)
    ET.SubElement(root, "version").text = args.version
    if fmt == "itz":
        stamp = str(time.time_ns() // 1000000)
        for tag, value in dict(id=stamp, time=stamp).items():
            ET.SubElement(root, tag).text = value
        for tag, value in fields.items():
            ET.SubElement(ET.SubElement(root, tag + "s"), tag, locale="zh_CN").text = value
    else:
        ET.SubElement(root, "uiVersion").text = args.ui
        for tag, value in fields.items():
            ET.SubElement(root, tag).text = value
    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def dimensions(fmt, style):
    prefix, size = FORMATS[fmt]
    if fmt == "itz" and style is not False:
        return prefix, 320, 34
    return prefix, size, 0


def write_icons(apk, groups, archive, fmt, style=None):
    prefix, size, inset = dimensions(fmt, style)
    rows = []
    samples = {}
    rendered = {}
    for package, keys in sorted(groups.items()):
        if len(keys) != 1:
            rows.append((package, "多图跳过", " ".join(sorted(keys))))
            continue
        key = next(iter(keys))
        if key not in rendered:
            base = f"res/drawable-nodpi-v4/{key}"
            try:
                raw = apk.read(base + ".webp")
            except KeyError:
                raw = apk.read(base + ".png")
            with Image.open(BytesIO(raw)) as im:
                if im.format not in ("PNG", "WEBP") or im.width != im.height or im.width > 2048:
                    raise ValueError(f"需要方形 PNG 或 WebP {key}")
                side = size - 2 * inset
                rgba = im.convert("RGBA")
                if len(samples) < 32 and key not in samples:
                    preview_buf = BytesIO()
                    rgba.save(preview_buf, "PNG", compress_level=1)
                    samples[key] = preview_buf.getvalue()
                icon = rgba.resize((side, side), Image.Resampling.LANCZOS)
                if inset:
                    canvas = Image.new("RGBA", (size, size))
                    canvas.paste(icon, (inset, inset))
                    icon = canvas
                data = BytesIO()
                icon.save(data, "PNG", compress_level=2)
                rendered[key] = data.getvalue()
        archive.writestr(prefix + package + ".png", rendered[key])
        rows.append((package, "已导出", key))
    return rows, samples


def write_previews(archive, fmt, samples):
    if not samples:
        return
    vivo = fmt == "itz"
    page = Image.new("RGB", (1080, 2376 if vivo else 2160), "#faf5ee")
    card = Image.new("RGB", (540, 720), "#faf5ee") if vivo else None
    row_height = page.height // 8
    for i, raw in enumerate(samples.values()):
        with Image.open(BytesIO(raw)) as icon:
            tile = icon.resize((192, 192), Image.Resampling.LANCZOS)
            page.paste(tile, (39 + i % 4 * 270, 52 + i // 4 * row_height), tile)
            if vivo and i < 12:
                small = icon.resize((128, 128), Image.Resampling.LANCZOS)
                card.paste(small, (26 + i % 3 * 180, 26 + i // 3 * 180), small)
    preview = BytesIO()
    if not vivo:
        page.save(preview, "JPEG", quality=92)
        archive.writestr("preview/", "")
        archive.writestr(MTZ_PREVIEW, preview.getvalue())
        return
    page.save(preview, "PNG")
    full_bytes = preview.getvalue()
    for path in VIVO_PREVIEWS:
        archive.writestr(path, full_bytes)
    thumb = BytesIO()
    card.save(thumb, "PNG")
    archive.writestr("thumbnail.png", thumb.getvalue())


def verify(path, fmt, rows, style=None):
    prefix, size, _ = dimensions(fmt, style)
    expected = {prefix + p + ".png" for p, status, _ in rows if status == "已导出"}
    with ZipFile(path) as outer:
        ET.fromstring(outer.read("description.xml"))
        if fmt == "mtz":
            with Image.open(BytesIO(outer.read(MTZ_PREVIEW))) as preview:
                if preview.format != "JPEG" or preview.size != (1080, 2160):
                    raise ValueError("MTZ 预览格式或尺寸不符")
                preview.verify()
        else:
            for name, want_size in ((VIVO_PREVIEWS[0], (1080, 2376)), (VIVO_PREVIEWS[1], (1080, 2376)), ("thumbnail.png", (540, 720))):
                with Image.open(BytesIO(outer.read(name))) as preview:
                    if preview.format != "PNG" or preview.size != want_size:
                        raise ValueError(f"ITZ 预览格式或尺寸不符：{name}")
                    preview.verify()
        with ZipFile(BytesIO(outer.read("icons")) if fmt == "mtz" else path) as icons:
            names = [n for n in icons.namelist() if n.startswith(prefix)]
            if not expected or len(names) != len(expected) or set(names) != expected:
                raise ValueError("导出包图标目录与映射不符")
            for name in names:
                with Image.open(BytesIO(icons.read(name))) as image:
                    image.load()
                    if image.size != (size, size) or image.mode != "RGBA":
                        raise ValueError(name)
    return len(expected)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("output", type=Path, help="输出 .itz 或 .mtz")
    for field in ("title", "version", "author"):
        parser.add_argument("--" + field, required=True)
    parser.add_argument("--ui", default="12")
    vivo = parser.add_mutually_exclusive_group()
    vivo.add_argument("--vivo-style", action="store_true", default=None, help="ITZ 默认 320 px，每边预留 34 px")
    vivo.add_argument("--vivo-compat", dest="vivo_style", action="store_false", help="ITZ 兼容版 192 px，不增加留边")
    args = parser.parse_args()
    target = args.output
    fmt = target.suffix[1:]
    if args.vivo_style is not None and fmt != "itz":
        parser.error("vivo 尺寸选项仅适用 ITZ")
    if fmt not in FORMATS:
        parser.error("仅支持 .itz 和 .mtz")
    target.parent.mkdir(parents=True, exist_ok=True)
    report = target.with_suffix("." + fmt + ".csv")
    if target.exists() or report.exists():
        parser.error("输出文件已存在，请换用新文件名")
    with TemporaryDirectory(dir=target.parent) as folder, ZipFile(args.apk) as apk:
        groups = mapping(apk.read("assets/appfilter.xml"), load_aliases(apk))
        result = Path(folder) / target.name
        with ZipFile(result, "w") as outer:
            outer.writestr("description.xml", description(fmt, args))
            if fmt == "mtz":
                module = Path(folder) / "icons"
                with ZipFile(module, "w") as inner:
                    rows, samples = write_icons(apk, groups, inner, fmt)
                outer.write(module, "icons")
            else:
                rows, samples = write_icons(apk, groups, outer, fmt, args.vivo_style)
            write_previews(outer, fmt, samples)
        count = verify(result, fmt, rows, args.vivo_style)
        with report.open("x", encoding="utf-8-sig", newline="") as stream:
            writer = csv.writer(stream)
            writer.writerow(["包名", "处理结果", "图标 ID"])
            writer.writerows(rows)
        result.rename(target)
        print(f"{target} 已检查 {count} 个包名，跳过 {len(rows) - count} 个多图包")


if __name__ == "__main__":
    main()
