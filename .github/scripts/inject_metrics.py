"""ビルド結果の HTML に service-metrics の計測スクリプトを差し込む(Pages 用)。

使い方: python3 inject_metrics.py <出力フォルダ> <METRICS_URL>
すべての .html の </head> の直前に <script defer src="<METRICS_URL>/m.js"></script> を入れる。
すでに入っているファイルと </head> が無いファイルはそのままにする。
"""

import re
import sys
from pathlib import Path


def inject(html: str, src: str) -> str | None:
    if "/m.js" in html and src in html:
        return None
    tag = f'<script defer src="{src}"></script>'
    new, n = re.subn(r"</head\s*>", lambda m: tag + m.group(0), html, count=1, flags=re.IGNORECASE)
    return new if n else None


def main() -> None:
    out_dir, base = Path(sys.argv[1]), sys.argv[2].strip().rstrip("/")
    if not base.startswith("https://"):
        print(f"::warning::METRICS_URL が https:// で始まっていないので差し込みません: {base}")
        return
    src = f"{base}/m.js"
    changed = 0
    for path in sorted(out_dir.rglob("*.html")):
        text = path.read_text(encoding="utf-8")
        new = inject(text, src)
        if new is not None:
            path.write_text(new, encoding="utf-8")
            changed += 1
    print(f"計測スクリプトを {changed} 個の HTML に差し込みました({src})")


if __name__ == "__main__":
    main()
