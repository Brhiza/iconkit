"""Read Toast feedback from a 163 IMAP mailbox and aggregate launcher entries locally."""
import argparse
import csv
import email
import email.policy
from email.header import decode_header, make_header
import html
import imaplib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

ROOT = Path(__file__).resolve().parents[1]
ADDRESS = 'tusiicon@163.com'
MAX_BYTES = 2_000_000
COMPONENT = re.compile(r'[A-Za-z0-9_.$]+\Z')


def credential():
    value = os.environ.get('TOAST_FEEDBACK_IMAP_PASSWORD')
    if value:
        return value
    result = subprocess.run(['security', 'find-generic-password', '-s',
                             'com.alice.toast.feedback.imap', '-a', ADDRESS, '-w'],
                            capture_output=True, text=True)
    if result.returncode:
        raise RuntimeError('没有找到 IMAP 授权码，请先在钥匙串中配置。')
    return result.stdout.rstrip('\n')


def parse_report(text):
    text = html.unescape(text)
    decoder = json.JSONDecoder()
    for match in re.finditer(r'\{', text):
        try:
            data, _ = decoder.raw_decode(text[match.start():])
        except (ValueError, RecursionError):
            continue
        if isinstance(data, dict) and isinstance(data.get('入口'), list):
            return data
    return None


def reports(message):
    for part in message.walk():
        if part.is_multipart():
            continue
        kind = part.get_content_type()
        name = part.get_filename() or ''
        if kind not in ('text/plain', 'text/html', 'application/json') and not name.lower().endswith('.json'):
            continue
        payload = part.get_payload(decode=True)
        if not payload or len(payload) > MAX_BYTES:
            continue
        try:
            content = payload.decode(part.get_content_charset() or 'utf-8', errors='replace')
        except LookupError:
            continue
        if kind == 'text/html':
            content = re.sub(r'<[^>]*>', '', content)
        data = parse_report(content)
        if data:
            yield data


def mappings():
    root = ET.parse(ROOT / 'assets/appfilter.xml').getroot()
    exact, packages = {}, defaultdict(set)
    for node in root.iter('item'):
        raw = node.attrib.get('component', '')
        if not raw.startswith('ComponentInfo{') or not raw.endswith('}'):
            continue
        value = raw[14:-1]
        if value.count('/') != 1:
            continue
        pkg, cls = value.split('/')
        cls = pkg + cls if cls.startswith('.') else cls
        icon = node.attrib['drawable']
        exact[(pkg, cls)] = icon
        packages[pkg].add(icon)
    for node in root.iter('package'):
        packages[node.attrib['name']].add(node.attrib['drawable'])
    return exact, packages


def collect(mailbox, limit):
    # The app generates this subject. Server-side filtering limits unrelated mail.
    status, data = mailbox.uid('SEARCH', None, 'ALL')
    if status != 'OK':
        raise RuntimeError('读取邮件列表失败')
    ids = data[0].split()
    if limit:
        ids = ids[-limit:]
    exact, packages = mappings()
    grouped = {}
    inspected = matched = invalid = 0
    for uid in ids:
        status, response = mailbox.uid('FETCH', uid, '(RFC822.SIZE BODY.PEEK[HEADER.FIELDS (SUBJECT)])')
        if status != 'OK':
            raise RuntimeError('读取邮件头失败，请稍后重试')
        blocks = [item[1] for item in response if isinstance(item, tuple)]
        header = email.message_from_bytes(blocks[0], policy=email.policy.default) if blocks else None
        subject = str(make_header(decode_header(str(header.get('Subject', ''))))) if header else ''
        size_match = re.search(rb'RFC822.SIZE (\d+)', response[0][0]) if response and isinstance(response[0], tuple) else None
        if '吐司图标适配反馈' not in subject or not size_match or int(size_match.group(1)) > MAX_BYTES:
            continue
        inspected += 1
        status, response = mailbox.uid('FETCH', uid, '(BODY.PEEK[])')
        if status != 'OK':
            raise RuntimeError('读取反馈邮件失败，请稍后重试')
        raw = next((item[1] for item in response if isinstance(item, tuple)), None)
        if not raw or len(raw) > MAX_BYTES:
            continue
        message = email.message_from_bytes(raw, policy=email.policy.default)
        for report in reports(message):
            matched += 1
            for item in report['入口'][:1000]:
                if not isinstance(item, dict):
                    invalid += 1
                    continue
                pkg, cls = item.get('包名'), item.get('启动类')
                if not isinstance(pkg, str) or not isinstance(cls, str) or len(pkg) > 255 or len(cls) > 512 or not COMPONENT.fullmatch(pkg) or not COMPONENT.fullmatch(cls):
                    invalid += 1
                    continue
                cls = pkg + cls if cls.startswith('.') else cls
                name = item.get('应用')
                name = name[:120] if isinstance(name, str) else ''
                version = item.get('版本')
                version = version[:120] if isinstance(version, str) else ''
                record = grouped.setdefault((pkg, cls), {'names': set(), 'versions': set(), 'count': 0})
                if name:
                    record['names'].add(name)
                if version:
                    record['versions'].add(version)
                record['count'] += 1
    result = []
    for (pkg, cls), info in sorted(grouped.items()):
        icons = packages[pkg]
        status = '已精确匹配' if (pkg, cls) in exact else '可补入口' if len(icons) == 1 else '多图待核对' if icons else '未收录'
        candidates = exact[(pkg, cls)] if (pkg, cls) in exact else ' '.join(sorted(icons))
        result.append([pkg, cls, ' / '.join(sorted(info['names'])),
                       ' / '.join(sorted(info['versions'])), info['count'], status, candidates])
    return result, inspected, matched, invalid


def main():
    parser = argparse.ArgumentParser(description='只读聚合吐司邮箱反馈，不修改邮件。')
    parser.add_argument('--output', type=Path, required=True, help='CSV 保存位置，建议放在项目外')
    parser.add_argument('--recent', type=int, default=0, help='仅检查最近 N 封邮件，0 表示全部')
    args = parser.parse_args()
    if args.recent < 0:
        parser.error('--recent 不能为负数')
    try:
        password = credential()
        with imaplib.IMAP4_SSL('imap.163.com', 993, timeout=30) as mailbox:
            mailbox.login(ADDRESS, password)
            status, _ = mailbox.select('INBOX', readonly=True)
            if status != 'OK':
                raise RuntimeError('无法以只读方式打开收件箱')
            rows, inspected, matched, invalid = collect(mailbox, args.recent)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        temp = args.output.with_name(args.output.name + '.tmp')
        try:
            with temp.open('w', newline='', encoding='utf-8-sig') as file:
                os.chmod(temp, 0o600)
                writer = csv.writer(file)
                writer.writerow(['包名', '启动类', '反馈名称', '反馈版本', '反馈次数', '当前状态', '候选图标'])
                writer.writerows(rows)
            os.replace(temp, args.output)
        finally:
            temp.unlink(missing_ok=True)
        print(f'检查反馈邮件 {inspected} 封，解析报告 {matched} 份，去重入口 {len(rows)} 条，跳过无效项 {invalid} 条。')
    except (OSError, RuntimeError, imaplib.IMAP4.error, UnicodeError) as exc:
        print('收集失败：' + str(exc), file=sys.stderr)
        raise SystemExit(1)


if __name__ == '__main__':
    main()
