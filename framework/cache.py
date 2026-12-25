"""Reuse only verified image payloads from the previous APK. No cached code or signing inputs."""
import hashlib
import json
import re
import threading
import zlib
from pathlib import Path
from zipfile import ZipFile, BadZipFile
import PIL
from PIL import features

PNG_SKIP = object()


def digest(data):
    return hashlib.sha256(data).hexdigest()


class ImageCache:
    def __init__(self, path, package, enabled=True, quality=92, method=6):
        self.path = Path(path)
        self.version = [package, PIL.__version__, features.version('webp'),
                        digest(Path(__file__).with_name('icon_resources.py').read_bytes()), int(quality), int(method)]
        self.lock = threading.Lock()
        self.local = threading.local()
        self._archives = []
        self.saved = {}
        self.previous = {}
        self.apk_path = None
        if enabled and not self.path.is_symlink():
            try:
                info = json.loads(self.path.read_text(encoding='utf-8'))
                if (info['version'] == self.version and isinstance(info['entries'], dict)
                        and re.fullmatch(r'[\w.-]+\.apk', info['apk'])):
                    apk = self.path.parent / info['apk']
                    if apk.is_symlink() or not apk.is_file():
                        return
                    # Validate archive opens cleanly once before sharing path to worker threads.
                    with ZipFile(apk):
                        pass
                    self.apk_path = apk
                    self.previous = info['entries']
            except (OSError, ValueError, KeyError, TypeError, EOFError, zlib.error, BadZipFile):
                pass

    def _archive(self):
        archive = getattr(self.local, 'archive', None)
        if archive is None and self.apk_path is not None:
            archive = ZipFile(self.apk_path)
            self.local.archive = archive
            with self.lock:
                self._archives.append(archive)
        return archive

    def _cache_key(self, fingerprint, prefix):
        return f'{prefix}:{fingerprint}'

    def lookup(self, fingerprint, prefix='res/drawable-nodpi-v4/'):
        record = self.previous.get(self._cache_key(fingerprint, prefix))
        if record is None:
            record = self.previous.get(fingerprint)
        if not isinstance(record, list) or len(record) not in (2, 3):
            return None
        if len(record) == 3:
            rec_prefix, name, checksum = record
            if rec_prefix != prefix:
                return None
        else:
            name, checksum = record
        if name == 'PNG' and checksum == '':
            return PNG_SKIP
        if not isinstance(name, str) or not re.fullmatch(r'[a-z0-9_]+\.webp', name):
            return None
        try:
            archive = self._archive()
            if archive is None:
                return None
            entry = archive.getinfo(prefix + name)
            if entry.file_size > 8 * 1024 * 1024:
                return None
            data = archive.read(entry)
            if digest(data) == checksum:
                return data
        except (EOFError, zlib.error, BadZipFile, KeyError, OSError, RuntimeError, ValueError):
            pass
        return None

    def remember(self, fingerprint, name, data, prefix='res/drawable-nodpi-v4/'):
        with self.lock:
            self.saved[self._cache_key(fingerprint, prefix)] = [prefix, name, digest(data)]

    def remember_png(self, fingerprint, prefix='res/drawable-nodpi-v4/'):
        with self.lock:
            self.saved[self._cache_key(fingerprint, prefix)] = ['PNG', '']

    def close(self):
        with self.lock:
            archives = list(self._archives)
            self._archives.clear()
        for archive in archives:
            try:
                archive.close()
            except OSError:
                pass
        self.local = threading.local()

    def publish(self, apk, temp):
        info = dict(version=self.version, apk=apk.name, entries=self.saved)
        temp.write_text(json.dumps(info, sort_keys=True), encoding='utf-8')
        temp.replace(self.path)
