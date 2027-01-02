#!/usr/bin/env python3
"""Google公式 Android SDK リポジトリ XML と Robolectric の対応状況を確認し、
android-sdk.properties を最新安定版（Android 18+ 含む）へ自動更新するスクリプト。

方針:
- 正式安定版のみ（channel-0 かつ beta/rc/alpha/canary/ext/preview を除外）を対象とする。
- メジャー昇格（例: API 37 -> 38）は、新メジャーの Build-Tools 安定版と
  Robolectric の android-all-instrumented 対応が揃ったタイミングで
  COMPILE_SDK / TARGET_SDK / MIN_SDK を一括更新する。
- メジャー昇格条件が揃わない間は、現行メジャーの最新マイナー版・Build-Tools のみ更新する。
"""
import argparse
import os
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

SDK_REPO_URL = "https://dl.google.com/android/repository/repository2-3.xml"
ROBOLECTRIC_SDK_METADATA_URLS = (
    "https://maven-central.storage-download.googleapis.com/maven2/org/robolectric/android-all-instrumented/maven-metadata.xml",
    "https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented/maven-metadata.xml",
)

PLATFORM_RE = re.compile(r"^platforms;android-(\d+)(?:\.(\d+))?$")
BUILD_TOOLS_RE = re.compile(r"^build-tools;(\d+)\.(\d+)\.(\d+)$")
ROBOLECTRIC_ANDROID_RE = re.compile(r"^(\d+)-robolectric-")


def fetch_text(url: str, timeout: int = 20) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": "android-tools-sdk-updater/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read().decode("utf-8", errors="replace")


def parse_sdk_properties(text: str) -> dict[str, str]:
    result: dict[str, str] = {}
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, val = line.split("=", 1)
        result[key.strip()] = val.strip()
    return result


def parse_stable_sdk_repo(xml_text: str) -> tuple[dict[int, set[int]], dict[int, list[tuple[int, int, int]]]]:
    """安定版 platform (major -> {minor}) と安定版 build-tools (major -> [(M,m,p)]) を抽出する。"""
    root = ET.fromstring(xml_text)
    platforms: dict[int, set[int]] = {}
    build_tools: dict[int, list[tuple[int, int, int]]] = {}
    for pkg in root.iter("remotePackage"):
        ch = pkg.find("channelRef")
        if ch is not None and ch.attrib.get("ref", "channel-0") != "channel-0":
            continue
        path = pkg.attrib.get("path", "")
        m_plat = PLATFORM_RE.match(path)
        if m_plat:
            major = int(m_plat.group(1))
            minor = int(m_plat.group(2)) if m_plat.group(2) is not None else 0
            platforms.setdefault(major, set()).add(minor)
            continue
        m_bt = BUILD_TOOLS_RE.match(path)
        if m_bt:
            ver = (int(m_bt.group(1)), int(m_bt.group(2)), int(m_bt.group(3)))
            build_tools.setdefault(ver[0], []).append(ver)
    return platforms, build_tools


def parse_robolectric_supported_apis(xml_text: str) -> set[int]:
    """android-all-instrumented の maven-metadata.xml から Robolectric 対応済みメジャー Android 版（API=Android版+20? ではなくバージョン番号）を抽出。
    注: android-all-instrumented の先頭番号は Android リリース番号（15=API35, 16=API36, 17=API37, 18=API38...）。
    API 35 以降は常に API = Androidリリース番号 + 20 となるため、15->35, 16->36, 17->37, 18->38 へ変換する。
    """
    root = ET.fromstring(xml_text)
    apis: set[int] = set()
    for node in root.findall("./versioning/versions/version"):
        if not node.text:
            continue
        m = ROBOLECTRIC_ANDROID_RE.match(node.text.strip())
        if not m:
            continue
        android_release = int(m.group(1))
        if android_release >= 15:
            apis.add(android_release + 20)
    return apis


def format_platform_package(major: int, minor: int, available_minors: set[int]) -> list[str]:
    pkgs: list[str] = []
    if 0 in available_minors:
        # android-37.0 形式か android-37 形式か判定するため呼び出し側で実パスを使うのが確実
        pkgs.append(f"platforms;android-{major}.0")
    if minor > 0:
        pkgs.append(f"platforms;android-{major}.{minor}")
    return pkgs


def parse_platform_paths(xml_text: str) -> dict[tuple[int, int], str]:
    """(major, minor) -> 実際の remotePackage path（例: platforms;android-37.0 や platforms;android-38.0）。"""
    root = ET.fromstring(xml_text)
    paths: dict[tuple[int, int], str] = {}
    for pkg in root.iter("remotePackage"):
        ch = pkg.find("channelRef")
        if ch is not None and ch.attrib.get("ref", "channel-0") != "channel-0":
            continue
        path = pkg.attrib.get("path", "")
        m = PLATFORM_RE.match(path)
        if not m:
            continue
        major = int(m.group(1))
        minor = int(m.group(2)) if m.group(2) is not None else 0
        # 同じ (major, minor) が複数ある場合は .0 明示を優先
        if (major, minor) not in paths or "." in path:
            paths[(major, minor)] = path
    return paths


def compute_target_sdk(
    current: dict[str, str],
    repo_xml: str,
    robolectric_apis: set[int],
) -> tuple[dict[str, str], bool, bool, str]:
    """更新後の設定値・変更有無・メジャー昇格有無・要約文を返す。"""
    cur_compile = int(current["COMPILE_SDK"])
    cur_minor = int(current.get("COMPILE_SDK_MINOR", "0"))
    cur_target = int(current["TARGET_SDK"])
    cur_min = int(current["MIN_SDK"])
    cur_bt = current["BUILD_TOOLS"]
    cur_jdk = current["JDK"]

    platforms, build_tools = parse_stable_sdk_repo(repo_xml)
    exact_paths = parse_platform_paths(repo_xml)

    if not platforms or not build_tools:
        raise ValueError("Google SDK リポジトリから安定版パッケージを抽出できませんでした")

    # 昇格候補メジャー：現行以上かつ安定版 platform・安定版 build-tools・Robolectric すべて対応済みの最大値
    eligible_majors = [
        major
        for major in sorted(platforms.keys())
        if major >= cur_compile
        and major in build_tools
        and (major == cur_compile or major in robolectric_apis)
    ]
    if not eligible_majors:
        return dict(current), False, False, f"現行 API {cur_compile}.{cur_minor} のまま（更新対象なし）"

    chosen_major = max(eligible_majors)
    chosen_minor = max(platforms[chosen_major])
    chosen_bt_tuple = max(build_tools[chosen_major])
    chosen_bt = ".".join(str(x) for x in chosen_bt_tuple)

    # SDK_PACKAGES 組み立て（AGP はマイナー指定時に .0 ベースも必要になる場合があるため両方含める）
    sdk_pkgs = ["platform-tools"]
    if (chosen_major, 0) in exact_paths:
        sdk_pkgs.append(exact_paths[(chosen_major, 0)])
    if chosen_minor > 0 and (chosen_major, chosen_minor) in exact_paths:
        pkg = exact_paths[(chosen_major, chosen_minor)]
        if pkg not in sdk_pkgs:
            sdk_pkgs.append(pkg)
    sdk_pkgs.append(f"build-tools;{chosen_bt}")

    major_upgrade = chosen_major > cur_compile
    updated = {
        "COMPILE_SDK": str(chosen_major),
        "COMPILE_SDK_MINOR": str(chosen_minor),
        "TARGET_SDK": str(chosen_major),
        "MIN_SDK": str(chosen_major),
        "JDK": cur_jdk,
        "BUILD_TOOLS": chosen_bt,
        "SDK_PACKAGES": " ".join(sdk_pkgs),
    }

    changed = any(updated[k] != current.get(k) for k in updated)
    if not changed:
        pending_majors = [m for m in sorted(platforms.keys()) if m > chosen_major]
        if pending_majors:
            note = f"最新安定版 API {chosen_major}.{chosen_minor} / build-tools {chosen_bt} を維持（API {pending_majors[-1]} は Build-Tools または Robolectric 対応待ち）"
        else:
            note = f"最新安定版 API {chosen_major}.{chosen_minor} / build-tools {chosen_bt} で変更なし"
        return updated, False, False, note

    summary = (
        f"API {cur_compile}.{cur_minor} (minSdk {cur_min}, build-tools {cur_bt}) -> "
        f"API {chosen_major}.{chosen_minor} (minSdk {chosen_major}, build-tools {chosen_bt})"
    )
    return updated, True, major_upgrade, summary


def render_sdk_properties(original_text: str, updated: dict[str, str]) -> str:
    """既存のコメント行を保ったままキー値だけを差し替える。"""
    lines = []
    seen = set()
    for raw in original_text.splitlines():
        stripped = raw.strip()
        if stripped and not stripped.startswith("#") and "=" in raw:
            key = raw.split("=", 1)[0].strip()
            if key in updated:
                lines.append(f"{key}={updated[key]}")
                seen.add(key)
                continue
        lines.append(raw)
    for key, val in updated.items():
        if key not in seen:
            lines.append(f"{key}={val}")
    return "\n".join(lines) + "\n"


def fetch_robolectric_apis() -> set[int]:
    last_err: Exception | None = None
    for url in ROBOLECTRIC_SDK_METADATA_URLS:
        try:
            return parse_robolectric_supported_apis(fetch_text(url))
        except Exception as e:  # noqa: BLE001
            last_err = e
    raise RuntimeError(f"Robolectric メタデータの取得に失敗しました: {last_err}")


def main() -> int:
    parser = argparse.ArgumentParser(description="android-sdk.properties の自動更新判定・適用")
    parser.add_argument("--file", default="android-sdk.properties", help="android-sdk.properties のパス")
    parser.add_argument("--write", action="store_true", help="更新がある場合にファイルを書き換える")
    parser.add_argument("--github-output", default="", help="GitHub Actions GITHUB_OUTPUT ファイルパス")
    args = parser.parse_args()

    prop_path = Path(args.file)
    original_text = prop_path.read_text(encoding="utf-8")
    current = parse_sdk_properties(original_text)
    repo_xml = fetch_text(SDK_REPO_URL)
    robo_apis = fetch_robolectric_apis()

    updated, changed, major_upgrade, summary = compute_target_sdk(current, repo_xml, robo_apis)
    if changed and args.write:
        prop_path.write_text(render_sdk_properties(original_text, updated), encoding="utf-8")

    print(f"changed={'true' if changed else 'false'}")
    print(f"major_upgrade={'true' if major_upgrade else 'false'}")
    print(f"summary={summary}")

    if args.github_output:
        with open(args.github_output, "a", encoding="utf-8") as out:
            out.write(f"changed={'true' if changed else 'false'}\n")
            out.write(f"major_upgrade={'true' if major_upgrade else 'false'}\n")
            out.write(f"summary={summary}\n")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:  # noqa: BLE001
        print(f"::error::SDK更新チェックに失敗しました: {exc}", file=sys.stderr)
        sys.exit(1)
