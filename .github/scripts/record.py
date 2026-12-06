"""Actions が保存した公開URLの記録(records/*.json)を deployed.json にまとめる。

deployed.json はポートフォリオサイト(shotaarakawa.github.io)が毎日読みに来て、一覧に自動追加する。
"""

import json
import sys
from datetime import datetime, timezone
from pathlib import Path

OUT = Path("deployed.json")


def main(records_dir: str) -> None:
    data = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else {}
    now = datetime.now(timezone.utc).isoformat(timespec="seconds")
    for path in sorted(Path(records_dir).glob("*.json")):
        rec = json.loads(path.read_text(encoding="utf-8"))
        if not rec.get("url"):
            continue
        folder = rec["folder"]
        repo = rec.get("repo")
        github = (
            f"https://github.com/{repo}" if repo
            else f"https://github.com/ShotaArakawa/daily-builds/tree/main/{folder}"
        )
        prev = data.get(folder, {})
        data[folder] = {
            "kind": "web",
            "type": rec.get("type"),
            "url": rec["url"],
            "githubUrl": github,
            "portfolio": rec.get("portfolio") or {"slug": rec.get("name", folder)},
            "firstDeployedAt": prev.get("firstDeployedAt", now),
        }
    OUT.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main(sys.argv[1])
