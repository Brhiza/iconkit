"""CLI entry to verify canvas fill-ratio consistency for the current pack."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
import canvas_check


def main():
    res = canvas_check.verify_pack(ROOT)
    parts = [f'{k}={n}枚(med={m:.3f})' for k, (n, m) in sorted(res['stats'].items())]
    print(f"画布占比校验通过 [{res['style']}]: " + ' · '.join(parts))


if __name__ == '__main__':
    main()
