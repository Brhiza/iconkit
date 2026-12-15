"""Import reports fetched by the Gmail connector; never access or modify mail here."""
import csv
import base64
import email
import email.policy
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import re
import zipfile

from collect_feedback import COMPONENT, mappings, reports

BASE = Path.home() / 'Library/Application Support/Toast Icon Pack/feedback'
LIMIT = 32_000_000


def decode_gmail(batch):
    """Decode raw Gmail messages locally, accepting bounded ZIPs without extraction paths."""
    result = []
    images = []
    for message in batch:
        mid, raw = message['id'], message['raw']
        if not isinstance(mid, str) or not re.fullmatch(r'[A-Za-z0-9]{1,128}', mid):
            raise ValueError('邮件 ID 无效')
        payload = base64.urlsafe_b64decode(raw + '=' * (-len(raw) % 4))
        if len(payload) > 20_000_000:
            raise ValueError('邮件过大')
        mail = email.message_from_bytes(payload, policy=email.policy.default)
        found = None
        for part in mail.walk():
            name = part.get_filename() or ''
            if not name.lower().endswith('.zip'):
                continue
            data = part.get_payload(decode=True)
            if not data or len(data) > 15_000_000:
                raise ValueError('ZIP 附件过大或无法读取')
            with zipfile.ZipFile(io.BytesIO(data)) as archive:
                infos = archive.infolist()
                if len(infos) > 1001 or sum(x.file_size for x in infos) > 20_000_000:
                    raise ValueError('ZIP 内容过大')
                if sum(x.filename == 'toast-feedback.json' for x in infos) != 1:
                    raise ValueError('ZIP 缺少唯一的反馈报告')
                found = json.loads(archive.read('toast-feedback.json'))
                if not isinstance(found, dict) or not isinstance(found.get('入口'), list):
                    raise ValueError('ZIP 反馈格式错误')
                for item in found['入口']:
                    if not isinstance(item, dict):
                        continue
                    icon = item.get('原图标')
                    if icon is None:
                        continue
                    if not isinstance(icon, str) or not re.fullmatch(r'icons/[0-9]{4}\.png', icon):
                        raise ValueError('ZIP 图标路径无效')
                    if sum(x.filename == icon for x in infos) != 1:
                        raise ValueError('ZIP 图标缺失或重复')
                    image = archive.read(icon)
                    if len(image) > 1_000_000 or not image.startswith(b'\x89PNG\r\n\x1a\n'):
                        raise ValueError('ZIP 图标格式无效')
                    images.append((mid, icon[6:], image))
            break
        if found is None:
            found = next(reports(mail), None)
        if found is None:
            raise ValueError('邮件中没有可识别的反馈报告，需要人工核对')
        result.append({'id': mid, 'report': found})
    return result, images


def save(path, writer):
    path.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix='.feedback-')
    try:
        with os.fdopen(fd, 'w', encoding='utf-8', newline='') as file:
            writer(file)
        os.replace(tmp, path)
    finally:
        if os.path.exists(tmp):
            os.unlink(tmp)


def main():
    raw = sys.stdin.buffer.read(LIMIT + 1)
    if len(raw) > LIMIT:
        raise ValueError('输入超过 32 MB，请分批导入')
    batch = json.loads(raw)
    if not isinstance(batch, list):
        raise ValueError('输入必须是邮件报告数组')
    images = []
    if len(sys.argv) == 2 and sys.argv[1] == '--gmail-raw':
        batch, images = decode_gmail(batch)
    elif len(sys.argv) != 1:
        raise ValueError('用法：import_forwarded_feedback.py [--gmail-raw]')
    path = BASE / 'reports.json'
    previous = json.loads(path.read_text(encoding='utf-8')) if path.exists() else {}
    if not isinstance(previous, dict):
        raise ValueError('本地报告文件格式错误，请先备份检查')
    added = 0
    for message in batch:
        if not isinstance(message, dict):
            raise ValueError('邮件报告格式错误')
        mid, report = message.get('id'), message.get('report')
        if not isinstance(mid, str) or not mid.isalnum() or len(mid) > 128:
            raise ValueError('邮件 ID 无效')
        if not isinstance(report, dict) or not isinstance(report.get('入口'), list):
            raise ValueError('反馈报告缺少入口数组')
        if len(report['入口']) > 1000:
            raise ValueError('单封报告入口过多')
        if mid not in previous:
            previous[mid] = report
            added += 1
    exact, packages = mappings()
    grouped = {}
    invalid = 0
    for report in previous.values():
        for item in report['入口']:
            if not isinstance(item, dict):
                invalid += 1
                continue
            pkg, cls = item.get('包名'), item.get('启动类')
            if (not isinstance(pkg, str) or not isinstance(cls, str) or len(pkg) > 255
                    or len(cls) > 512 or not COMPONENT.fullmatch(pkg) or not COMPONENT.fullmatch(cls)):
                invalid += 1
                continue
            cls = pkg + cls if cls.startswith('.') else cls
            rec = grouped.setdefault((pkg, cls), {'names': set(), 'versions': set(), 'count': 0})
            for key, target in [('应用', 'names'), ('版本', 'versions')]:
                value = item.get(key)
                if isinstance(value, str) and value:
                    rec[target].add(value[:120])
            rec['count'] += 1
    rows = []
    for (pkg, cls), rec in sorted(grouped.items()):
        icons = packages[pkg]
        status = '已精确匹配' if (pkg, cls) in exact else '可补入口' if len(icons) == 1 else '多图待核对' if icons else '未收录'
        candidates = exact[(pkg, cls)] if (pkg, cls) in exact else ' '.join(sorted(icons))
        rows.append([pkg, cls, ' / '.join(sorted(rec['names'])), ' / '.join(sorted(rec['versions'])), rec['count'], status, candidates])
    for mid, name, image in images:
        target = BASE / 'icons' / mid / name
        target.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
        fd, tmp = tempfile.mkstemp(dir=target.parent, prefix='.icon-')
        try:
            with os.fdopen(fd, 'wb') as f:
                f.write(image)
            os.replace(tmp, target)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
    save(path, lambda f: json.dump(previous, f, ensure_ascii=False))
    def write_csv(file):
        writer = csv.writer(file)
        writer.writerow(['包名', '启动类', '反馈名称', '反馈版本', '反馈次数', '当前状态', '候选图标'])
        writer.writerows(rows)
    save(BASE / 'summary.csv', write_csv)
    print(f'新增 {added} 封，累计 {len(previous)} 封，去重入口 {len(rows)} 条，跳过无效项 {invalid} 条。')


if __name__ == '__main__':
    try:
        main()
    except (ValueError, OSError, KeyError, TypeError, RecursionError, zipfile.BadZipFile) as exc:
        print('导入失败：' + str(exc), file=sys.stderr)
        raise SystemExit(1)
