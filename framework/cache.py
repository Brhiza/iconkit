"""Reuse only verified image payloads from the previous APK. No cached code or signing inputs."""
import hashlib
import json
import re
import zlib
from pathlib import Path
from threading import Lock
from zipfile import ZipFile, BadZipFile
import PIL
from PIL import features


def digest(data):
    return hashlib.sha256(data).hexdigest()


class ImageCache:
    def __init__(self, path, package, enabled=True):
        self.path = Path(path)
        self.version = [package,PIL.__version__,features.version('webp'),
                        digest(Path(__file__).with_name('icon_resources.py').read_bytes())]
        self.lock = Lock()
        self.saved = {}
        self.previous = {}
        self.archive = None
        if enabled and not self.path.is_symlink():
            try:
                info = json.loads(self.path.read_text())
                if (info['version'] == self.version and isinstance(info['entries'],dict)
                    and re.fullmatch(r'[\w.-]+\.apk',info['apk'])):
                    apk = self.path.parent/info['apk']
                    if apk.is_symlink() or not apk.is_file():
                        return
                    self.archive = ZipFile(apk)
                    self.previous = info['entries']
            except (OSError,ValueError,KeyError,TypeError,EOFError,zlib.error,BadZipFile):
                pass

    def lookup(self, fingerprint):
        record = self.previous.get(fingerprint)
        if not isinstance(record,list) or len(record)!=2:
            return None
        name,checksum = record
        if not isinstance(name,str) or not re.fullmatch(r'[a-z0-9_]+\.webp',name):
            return None
        try:
            with self.lock:
                entry = self.archive.getinfo('res/drawable-nodpi-v4/'+name)
                if entry.file_size > 8*1024*1024:
                    return None
                data = self.archive.read(entry)
            if digest(data)==checksum:
                return data
        except (EOFError,zlib.error,BadZipFile,KeyError,OSError,RuntimeError,ValueError):
            pass
        return None

    def remember(self, fingerprint, name, data):
        self.saved[fingerprint] = [name,digest(data)]

    def close(self):
        if self.archive:
            self.archive.close()

    def publish(self, apk, temp):
        info = dict(version=self.version, apk=apk.name, entries=self.saved)
        temp.write_text(json.dumps(info,sort_keys=True))
        temp.replace(self.path)
