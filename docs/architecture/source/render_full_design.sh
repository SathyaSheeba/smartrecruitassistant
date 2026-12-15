#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
python3 "$ROOT/source/full_design_diagrams.py"
mkdir -p "$ROOT/images"
for html in "$ROOT/source/full-design/"*.html; do
  name="$(basename "$html" .html)"
  "$CHROME" --headless --disable-gpu --hide-scrollbars \
    --window-size=1920,1280 \
    --screenshot="$ROOT/images/${name}.png" \
    "file://${html}"
done
ls -l "$ROOT/images"
