#!/usr/bin/env bash
# 開発用: core の並べ方で譜面のプレビュー PNG を作る(Android SDK 不要。Noto Sans CJK JP フォントが必要)
# 例: scripts/render-preview.sh song.txt out.png [移調] [カポ] [幅dp]
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -encoding UTF-8 --release 11 -d "$OUT" app/src/main/java/com/shotaarakawa/stagesheet/core/*.java scripts/RenderPreview.java
java -Djava.awt.headless=true -cp "$OUT" RenderPreview "$@"
