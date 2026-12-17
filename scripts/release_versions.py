#!/usr/bin/env python3
"""Shared production APK history and JST date-based yy.mm.dd[b-z] version policy.

Only verified APK metadata (or the APK itself) supplies history. GitHub run
numbers, release titles, tag spellings and publication timestamps never supply versions.
"""
from datetime import date, datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from typing import NamedTuple

MAX_CODE = 2_100_000_000
JST = timezone(timedelta(hours=9))
NUMBER = r"(?:0|[1-9][0-9]*)"
LEGACY_VERSION = rf"({NUMBER})\.({NUMBER})\.({NUMBER})"
CALVER_RE = re.compile(r"^([0-9]{2})\.([0-9]{2})\.([0-9]{2})([b-z])?$")
PROVEN_RE = re.compile(
    r"(?m)^Verified-APK: package=([A-Za-z0-9_.]+); versionCode=([0-9]+); versionName=([^\r\n;]*)$"
)
PACKAGE_RE = re.compile(r"^package:\s+name='([^']+)'\s+versionCode='([0-9]+)'\s+versionName='([^']*)'")


class ApkVersion(NamedTuple):
    package: str
    code: int
    name: str


def jst_today():
    return datetime.now(JST).date()


def parse_version(name, *, legacy=False):
    """Parse canonical yy.mm.dd[b-z] version, or legacy x.y.z(.bN) when legacy=True.

    Returns a strictly comparable tuple:
    - Date-based (generation 1): (1, yy, mm, dd, rev) where rev=1 for no suffix, 2 for 'b', ..., 26 for 'z'
    - Legacy x.y.z (generation 0): (0, major, minor, patch, 0)
    """
    match = CALVER_RE.fullmatch(name)
    if match:
        yy, mm, dd = int(match.group(1)), int(match.group(2)), int(match.group(3))
        if yy >= 20:
            try:
                date(2000 + yy, mm, dd)
            except ValueError as exc:
                raise ValueError(f"Invalid calendar date in versionName: {name}") from exc
            suffix = match.group(4)
            rev = 1 if suffix is None else (ord(suffix) - ord("a") + 1)
            return (1, yy, mm, dd, rev)
    if legacy:
        legacy_match = re.fullmatch(LEGACY_VERSION + r"(?:\.b[0-9]+)?", name)
        if legacy_match:
            major, minor, patch = (int(part) for part in legacy_match.groups())
            return (0, major, minor, patch, 0)
    raise ValueError(
        f"Expected yy.mm.dd[b-z] version{' (or historical x.y.z)' if legacy else ''}: {name}"
    )


def semantic(name, *, legacy=False):
    """Compatibility alias for parse_version."""
    return parse_version(name, legacy=legacy)


def format_calver(day, rev=1):
    if not 2020 <= day.year <= 2099:
        raise ValueError(f"Year out of supported yy.mm.dd range (2020-2099): {day.year}")
    if not 1 <= rev <= 26:
        raise ValueError("Same-day release suffix limit (z) exceeded")
    suffix = "" if rev == 1 else chr(ord("a") + rev - 1)
    return f"{day.year % 100:02d}.{day.month:02d}.{day.day:02d}{suffix}"


def command(args):
    result = subprocess.run(args, capture_output=True, text=True)
    if result.returncode:
        raise ValueError("Verification command failed: " + " ".join(args[:2]))
    return result.stdout


def validate_identity(repo, package):
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo):
        raise ValueError("Invalid repository identity")
    if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z_][A-Za-z0-9_]*)+", package):
        raise ValueError("Invalid Android applicationId")


def retired_packages():
    """アプリIDを変更したアプリの旧ID（環境変数 RETIRED_APPLICATION_IDS、カンマ・空白区切り）。"""
    ids = [x for x in re.split(r"[,\s]+", os.environ.get("RETIRED_APPLICATION_IDS", "")) if x]
    for package in ids:
        if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z_][A-Za-z0-9_]*)+", package):
            raise ValueError("Invalid retired applicationId")
    return set(ids)


def manifest(aapt, path):
    text = command([aapt, "dump", "badging", str(path)])
    first = next((line for line in text.splitlines() if line.startswith("package:")), "")
    match = PACKAGE_RE.match(first)
    if match is None:
        raise ValueError("Cannot determine actual APK package/versionCode/versionName")
    return ApkVersion(match.group(1), int(match.group(2)), match.group(3))


def published_apks(repo, package, aapt):
    validate_identity(repo, package)
    releases = json.loads(command(["gh", "api", f"repos/{repo}/releases?per_page=100"]))
    # The retention policy keeps three formal releases. Fail closed at the API
    # page boundary rather than overlooking a version on a subsequent page.
    if not isinstance(releases, list) or len(releases) >= 100:
        raise ValueError("Cannot exhaustively verify existing releases; stop publication")
    retired = retired_packages()
    result = []
    with tempfile.TemporaryDirectory(prefix="published-apks-", dir=os.environ.get("RUNNER_TEMP")) as d:
        for release in releases:
            if release.get("draft") or release.get("prerelease"):
                continue
            assets = [a for a in release.get("assets", []) if a.get("name", "").lower().endswith(".apk")]
            if not assets:
                continue
            metadata = list(PROVEN_RE.finditer(release.get("body") or ""))
            if len(metadata) == 1 and len(assets) == 1:
                m = metadata[0]
                versions = [ApkVersion(m.group(1), int(m.group(2)), m.group(3))]
            else:
                versions = []
                # Never guess from a release title or tag, even during migration.
                for asset in assets:
                    filename = asset["name"]
                    if Path(filename).name != filename or "\\" in filename:
                        raise ValueError("Invalid APK asset filename")
                    directory = Path(d) / str(release["id"]) / str(asset["id"])
                    directory.mkdir(parents=True, exist_ok=True)
                    command(["gh", "release", "download", release["tag_name"], "--repo", repo,
                             "--pattern", filename, "--dir", str(directory)])
                    target = directory / filename
                    if not target.is_file() or target.stat().st_size < 100:
                        raise ValueError("Unable to inspect a published APK")
                    versions.append(manifest(aapt, target))
            for version in versions:
                if version.package in retired and version.package != package:
                    continue  # 旧アプリIDの公開版は別アプリなので履歴に含めない
                if version.package != package:
                    raise ValueError("Published APK has another applicationId: " + version.package)
                if not 1 <= version.code <= MAX_CODE:
                    raise ValueError("Invalid published Android versionCode")
                parse_version(version.name, legacy=True)
                result.append(version)
    return result


def next_version(base_name, base_code, history, *, today=None):
    # Accept both legacy x.y.z and yy.mm.dd[b-z] in version.properties for smooth migration.
    parse_version(base_name, legacy=True)
    if not 1 <= base_code <= MAX_CODE:
        raise ValueError("Invalid base Android versionCode")
    day = today or jst_today()
    today_date_key = (1, day.year % 100, day.month, day.day)
    highest_name = max((parse_version(v.name, legacy=True) for v in history), default=None)
    if highest_name is None or highest_name[0] == 0 or highest_name[:4] < today_date_key:
        rev = 1
    elif highest_name[:4] == today_date_key:
        rev = highest_name[4] + 1
    else:
        raise ValueError(
            f"Release BLOCKED: published version exceeds today's JST date {format_calver(day)}"
        )
    code = max(base_code, max((v.code for v in history), default=0) + 1)
    if code > MAX_CODE:
        raise ValueError("Android versionCode space exhausted")
    return code, format_calver(day, rev)


def verify_candidate(actual, expected, history):
    parse_version(expected.name)
    if not 1 <= expected.code <= MAX_CODE:
        raise ValueError("Invalid expected Android versionCode")
    if actual != expected:
        raise ValueError(f"APK does not match expected identity/version: expected={expected}, got={actual}")
    for old in history:
        if old.package != actual.package:
            raise ValueError("Published APK has another applicationId")
        if actual.code <= old.code:
            raise ValueError(f"Release BLOCKED: versionCode {actual.code} must exceed {old.code}")
        if parse_version(actual.name) <= parse_version(old.name, legacy=True):
            raise ValueError(f"Release BLOCKED: versionName {actual.name} must exceed {old.name}")
