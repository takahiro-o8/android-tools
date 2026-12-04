#!/usr/bin/env bash
# android-sdk.properties（全アプリ共通のSDK・JDKの版）を GitHub Actions の出力（key=value）にする。
# 使い方: bash sdk.sh path/to/android-sdk.properties >> "$GITHUB_OUTPUT"
set -euo pipefail
file="${1:?android-sdk.properties のパス}"
value() { sed -n "s/^$1=//p" "$file" | tr -d '\r' | sed 's/[[:space:]]*$//'; }
jdk="$(value JDK)"; tools="$(value BUILD_TOOLS)"; packages="$(value SDK_PACKAGES)"
[[ "$jdk" =~ ^[0-9]+$ ]] || { echo "::error::JDK が不正です" >&2; exit 1; }
[[ "$tools" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "::error::BUILD_TOOLS が不正です" >&2; exit 1; }
[[ "$packages" == *"build-tools;$tools"* ]] || { echo "::error::SDK_PACKAGES に build-tools;$tools がありません" >&2; exit 1; }
echo "jdk=$jdk"
echo "build_tools=$tools"
echo "packages=$packages"
