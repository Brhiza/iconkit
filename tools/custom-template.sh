#!/usr/bin/env bash
# Compatibility entry for manual template generation. Normal builds use a private staging folder.
set -euo pipefail
cd "$(dirname "$0")/.."
exec python3 -B framework/templates.py "$@"
