"""deploy.json があるフォルダのうち、今回デプロイ対象になるものを選んで GitHub Actions の出力に書く。

- push: 前回の push から変更があったフォルダだけ
- 手動実行(workflow_dispatch): 入力したフォルダ。空欄なら deploy.json がある全フォルダ
"""

import json
import os
import re
import subprocess
from pathlib import Path

ROOT = Path(".")
ZERO = "0" * 40


def all_targets() -> list[str]:
    return sorted(p.parent.name for p in ROOT.glob("*/deploy.json"))


def external_targets() -> list[dict]:
    path = ROOT / "external-repos.json"
    if not path.exists():
        return []
    items = json.loads(path.read_text(encoding="utf-8"))
    for item in items:
        item["type"] = "pages"
        item["folder"] = "ext-" + item["name"]
    return items


def changed_paths(before: str, sha: str) -> set[str] | None:
    if not before or before == ZERO:
        return None
    try:
        out = subprocess.run(
            ["git", "diff", "--name-only", before, sha],
            check=True, capture_output=True, text=True,
        ).stdout
    except subprocess.CalledProcessError:
        return None
    return set(out.splitlines())


def changed_folders(before: str, sha: str) -> set[str] | None:
    if not before or before == ZERO:
        return None  # 初回 push などは全部対象
    try:
        out = subprocess.run(
            ["git", "diff", "--name-only", before, sha],
            check=True, capture_output=True, text=True,
        ).stdout
    except subprocess.CalledProcessError:
        return None
    return {line.split("/", 1)[0] for line in out.splitlines() if "/" in line}


def cmake_version(folder: str) -> str:
    text = (ROOT / folder / "CMakeLists.txt").read_text(encoding="utf-8")
    m = re.search(r"project\([^)]*VERSION\s+([0-9.]+)", text)
    return m.group(1) if m else "0.1.0"


def main() -> None:
    targets = all_targets()
    externals = external_targets()
    event = os.environ.get("EVENT", "")
    if event == "schedule":
        # 毎日の定期実行: 別リポジトリのツールだけを最新の main で更新する
        targets = []
    elif event == "workflow_dispatch":
        wanted = os.environ.get("INPUT_FOLDER", "").strip()
        if wanted:
            targets = [t for t in targets if t == wanted]
            externals = [e for e in externals if wanted in (e["name"], e["repo"], e["folder"])]
    else:
        paths = changed_paths(os.environ.get("BEFORE", ""), os.environ.get("SHA", ""))
        if paths is not None and "external-repos.json" not in paths:
            externals = []
        changed = changed_folders(os.environ.get("BEFORE", ""), os.environ.get("SHA", ""))
        if changed is not None:
            targets = [t for t in targets if t in changed]

    web, vst = list(externals), []
    for folder in targets:
        cfg = json.loads((ROOT / folder / "deploy.json").read_text(encoding="utf-8"))
        cfg["folder"] = folder
        if cfg.get("type") in ("pages", "workers"):
            web.append(cfg)
        elif cfg.get("type") == "vst":
            cfg["version"] = cmake_version(folder)
            vst.append(cfg)

    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as f:
        f.write(f"web={json.dumps(web, ensure_ascii=False)}\n")
        f.write(f"vst={json.dumps(vst, ensure_ascii=False)}\n")
    print("web:", [c["folder"] for c in web])
    print("vst:", [c["folder"] for c in vst])


if __name__ == "__main__":
    main()
