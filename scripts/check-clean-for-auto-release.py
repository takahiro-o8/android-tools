#!/usr/bin/env python3
"""Dependabot の依存更新マージ後に自動で正式公開してよい状態かを判定する。

判定基準:
- 最新正式 Release（draft/prerelease でなく .apk を含み、本文に
  'Signed production APK from <40hex>' があるもの）のコミット SHA を取得する。
- その SHA と現在の main HEAD（--base-sha、Dependabot PR マージ前）を比較し、
  Markdown（*.md）と .release-request 以外の差分が 0 件なら CLEAN（終了コード 0）。
- 作業途中の未公開コード変更がある、または正式 Release がまだ無い場合は DIRTY（終了コード 2）。
- API 失敗や引数不正は安全側でエラー（終了コード 1、自動公開しない）。
"""
import argparse
import json
import re
import subprocess
import sys

SOURCE_RE = re.compile(r"(?m)^Signed production APK from ([0-9a-fA-F]{40})$")
HEX40_RE = re.compile(r"^[0-9a-fA-F]{40}$")


def gh_api(endpoint: str) -> object:
    out = subprocess.run(
        ["gh", "api", endpoint],
        check=True,
        capture_output=True,
        text=True,
    ).stdout
    return json.loads(out)


def find_latest_release_sha(releases: list[dict]) -> tuple[str | None, str | None]:
    formal = [
        r
        for r in releases
        if not r.get("draft")
        and not r.get("prerelease")
        and any(a.get("name", "").lower().endswith(".apk") for a in r.get("assets", []))
    ]
    formal.sort(key=lambda r: r.get("published_at") or r.get("created_at") or "", reverse=True)
    for release in formal:
        match = SOURCE_RE.search(release.get("body") or "")
        if match:
            return match.group(1).lower(), str(release.get("tag_name") or "")
    return None, None


def is_ignored_path(path: str) -> bool:
    if not path:
        return True
    if path.endswith(".md"):
        return True
    if path == ".release-request":
        return True
    if path.startswith(("dist/", "validation/")):
        return True
    return False


def evaluate_cleanliness(
    previous_sha: str | None,
    base_sha: str,
    changed_files: list[str] | None,
    tag_name: str | None = None,
) -> tuple[bool, str]:
    if not previous_sha:
        return False, "正式公開済みの履歴が無いため自動公開をスキップします"
    if previous_sha.lower() == base_sha.lower():
        return True, f"main は最新正式版 {tag_name or previous_sha[:7]} と一致しておりクリーンです"
    if changed_files is None:
        return False, "前回正式版との差分を取得できないため安全側で自動公開をスキップします"
    significant = [p for p in changed_files if not is_ignored_path(p)]
    if not significant:
        return True, f"最新正式版 {tag_name or previous_sha[:7]} からの変更はドキュメント等のみのためクリーンです"
    preview = ", ".join(significant[:5])
    if len(significant) > 5:
        preview += f" ほか{len(significant) - 5}件"
    return False, f"未公開の変更（{preview}）が main にあるため誤公開防止のため自動公開をスキップします"


def main() -> int:
    parser = argparse.ArgumentParser(description="Dependabot 自動正式公開前のクリーン状態判定")
    parser.add_argument("--repo", required=True, help="owner/repo")
    parser.add_argument("--base-sha", required=True, help="マージ前の main HEAD の40桁SHA")
    args = parser.parse_args()

    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", args.repo):
        raise ValueError("Invalid repository")
    if not HEX40_RE.fullmatch(args.base_sha):
        raise ValueError("Invalid base commit SHA")

    releases = gh_api(f"repos/{args.repo}/releases?per_page=30")
    assert isinstance(releases, list)
    previous_sha, tag_name = find_latest_release_sha(releases)

    changed_files: list[str] | None = None
    if previous_sha and previous_sha != args.base_sha.lower():
        compare = gh_api(f"repos/{args.repo}/compare/{previous_sha}...{args.base_sha}")
        assert isinstance(compare, dict)
        if compare.get("status") in ("ahead", "identical"):
            changed_files = [f.get("filename", "") for f in compare.get("files", [])]

    clean, reason = evaluate_cleanliness(previous_sha, args.base_sha, changed_files, tag_name)
    print(f"STATE={'CLEAN' if clean else 'DIRTY'}")
    print(f"REASON={reason}")
    return 0 if clean else 2


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:  # noqa: BLE001
        print(f"::error::自動公開前のクリーン判定に失敗しました: {exc}", file=sys.stderr)
        sys.exit(1)
