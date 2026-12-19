"""兼容入口：统一转发至 tools/check_pack_sources.py sugar。"""
from pathlib import Path
import subprocess
import sys

script = Path(__file__).with_name('check_pack_sources.py')
raise SystemExit(subprocess.call([sys.executable, str(script), 'sugar', *sys.argv[1:]]))
