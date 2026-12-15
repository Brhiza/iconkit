import base64
from email.message import EmailMessage
import io
from pathlib import Path
import sys
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
from import_forwarded_feedback import decode_gmail


class FeedbackImportTest(unittest.TestCase):
    def message(self, icon_path='icons/0001.png'):
        import json
        report = {'入口': [{'应用': '示例', '包名': 'example.test',
                           '启动类': 'example.test.Main', '原图标': icon_path}]}
        data = io.BytesIO()
        with zipfile.ZipFile(data, 'w') as zipfile_out:
            zipfile_out.writestr('toast-feedback.json', json.dumps(report))
            zipfile_out.writestr(icon_path, b'\x89PNG\r\n\x1a\nfixture')
        msg = EmailMessage()
        msg.set_content('反馈附件')
        msg.add_attachment(data.getvalue(), maintype='application', subtype='zip', filename='toast-feedback.zip')
        return [{'id': 'abc123', 'raw': base64.urlsafe_b64encode(msg.as_bytes()).decode()}]

    def test_zip_report_and_icon(self):
        reports, images = decode_gmail(self.message())
        self.assertEqual(reports[0]['report']['入口'][0]['包名'], 'example.test')
        self.assertEqual(images[0][:2], ('abc123', '0001.png'))

    def test_rejects_untrusted_paths(self):
        with self.assertRaises(ValueError):
            decode_gmail(self.message('../outside.png'))


if __name__ == '__main__':
    unittest.main()
