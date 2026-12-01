#!/usr/bin/env python3
"""前回の正式Releaseから今回のソースまでのコミット（1行目）を、Release本文用の箇条書きにする。"""
import argparse
import json
import re
import subprocess
import sys

SOURCE_RE = re.compile(r"(?m)^Signed production APK from ([0-9a-fA-F]{40})$")
LIMIT = 40


def gh(*args):
    return subprocess.run(["gh", "api", *args], check=True, capture_output=True, text=True).stdout


def previous_source(repo):
    releases = json.loads(gh(f"repos/{repo}/releases?per_page=30"))
    formal = [r for r in releases if not r.get("draft") and not r.get("prerelease")]
    formal.sort(key=lambda r: r.get("published_at") or r.get("created_at") or "", reverse=True)
    for release in formal:
        match = SOURCE_RE.search(release.get("body") or "")
        if match:
            return match.group(1).lower()
    return None


def subjects(repo, base, head):
    data = json.loads(gh(f"repos/{repo}/compare/{base}...{head}"))
    result = []
    for commit in data.get("commits", []):
        line = (commit["commit"]["message"].splitlines() or [""])[0]
        line = re.sub(r"\s*\[skip ci\]\s*", " ", line).strip()
        if line:
            result.append(line)
    return result


def render(lines):
    if not lines:
        return "## 変更内容\n- 前回の正式版からの変更はありません"
    shown = lines[-LIMIT:]
    body = ["## 変更内容"] + [f"- {line}" for line in reversed(shown)]
    if len(lines) > LIMIT:
        body.append(f"- ほか{len(lines) - LIMIT}件")
    return "\n".join(body)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--source-sha", required=True)
    args = parser.parse_args()
    base = previous_source(args.repo)
    if not base:
        print("## 変更内容\n- 最初の正式版")
        return 0
    print(render(subjects(args.repo, base, args.source_sha)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
