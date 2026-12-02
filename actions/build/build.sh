#!/usr/bin/env bash
# Build one signed production APK, verify identity, retain only last 3 releases.
set -euo pipefail
umask 077
MODULE="${MODULE:-app}"
APP_NAME="${APP_NAME:?}"
KEY_ALIAS="${KEY_ALIAS:?}"
EXPECTED_APP_ID="${EXPECTED_APP_ID:?An expected Android applicationId is required for production releases}"
test -n "${KEYSTORE_PASSWORD:-}" || {
  echo "::error::Production signing password is required"; exit 1;
}
ks="${RUNNER_TEMP}/production-keystore"
trap 'rm -f "$ks" keystore.properties "$RUNNER_TEMP/signing.der"; rm -rf "$RUNNER_TEMP/release-signer-reference"' EXIT
test -n "${KEYSTORE_BASE64:-}" || { echo "::error::Production signing key is missing"; exit 1; }
[[ "${EXPECTED_CERT:-}" =~ ^[0-9a-fA-F]{64}$ ]] || { echo "::error::Pinned signing certificate is missing or invalid"; exit 1; }
printf '%s' "$KEYSTORE_BASE64" | base64 --decode > "$ks"
unset KEYSTORE_BASE64
keytool -list -keystore "$ks" -storepass:env KEYSTORE_PASSWORD -alias "$KEY_ALIAS" >/dev/null
keytool -exportcert -keystore "$ks" -storepass:env KEYSTORE_PASSWORD -alias "$KEY_ALIAS" -file "$RUNNER_TEMP/signing.der" >/dev/null
approved=$(sha256sum "$RUNNER_TEMP/signing.der" | cut -d' ' -f1)
if [ "${approved,,}" != "${EXPECTED_CERT,,}" ]; then
  echo "::error::Certificate differs from approved signing identity"; exit 1
fi
if [ "${SIGNING_MODE:-properties}" = env ]; then
  export AI_USAGE_KEYSTORE_FILE="$ks"
  export ANDROID_KEYSTORE_PASSWORD="$KEYSTORE_PASSWORD"
  export ANDROID_KEY_ALIAS="$KEY_ALIAS"
  export ANDROID_KEY_PASSWORD="${KEY_PASSWORD:-$KEYSTORE_PASSWORD}"
else
  export SIGNING_FILE="$ks"
  python3 - <<'PY'
import os
from pathlib import Path
def esc(s):
    if '\n' in s or '\r' in s: raise ValueError("Newlines not permitted in signing properties")
    return ''.join('\\' + c if c in '\\ =:#!' else c for c in s)
p = {"storeFile": os.environ["SIGNING_FILE"],
     "storePassword": os.environ["KEYSTORE_PASSWORD"],
     "keyAlias": os.environ["KEY_ALIAS"],
     "keyPassword": os.environ.get("KEY_PASSWORD") or os.environ["KEYSTORE_PASSWORD"]}
Path("keystore.properties").write_text(''.join(k+'='+esc(v)+'\n' for k,v in p.items()))
PY
fi
# Version selection uses verified published APK history, never GITHUB_RUN_NUMBER.
version_file="$RUNNER_TEMP/next-apk-version.txt"
python3 .android-tools/scripts/next-release-version.py \
  --repo "$GH_REPO" --expected-package "$EXPECTED_APP_ID" \
  --aapt "$ANDROID_HOME/build-tools/37.0.0/aapt" --module "$MODULE" > "$version_file"
mapfile -t release_version < "$version_file"
test "${#release_version[@]}" -eq 2 || { echo "::error::Invalid version selection output"; exit 1; }
export CI_VERSION_CODE="${release_version[0]}"
export CI_VERSION_NAME="${release_version[1]}"
export AI_USAGE_VERSION_CODE="$CI_VERSION_CODE"
echo "Assembling $APP_NAME $CI_VERSION_NAME ($CI_VERSION_CODE)"
tasks=(":$MODULE:assembleRelease")
if [ "${QUALITY_CHECKS:-true}" = "true" ]; then
  # 公開の前に単体テストとlintを通す（失敗したら公開しない）。
  tasks=(":$MODULE:testDebugUnitTest" ":$MODULE:lintRelease" "${tasks[@]}")
fi
if [ -f gradlew ]; then bash ./gradlew "${tasks[@]}" --no-daemon; else gradle "${tasks[@]}" --no-daemon; fi
apk=$(find "$MODULE/build/outputs/apk/release" -name '*.apk' -type f | head -1)
test -n "$apk" && test -s "$apk" || { echo "::error::Release APK not found"; exit 1; }
tools="$ANDROID_HOME/build-tools/37.0.0"
"$tools/apksigner" verify --print-certs "$apk" > "$RUNNER_TEMP/apk-signature.txt"
grep -Fqi "$approved" "$RUNNER_TEMP/apk-signature.txt" || { echo "::error::APK signing certificate mismatch"; exit 1; }
if [ "${PUBLISH:-true}" != "true" ]; then
  # ブランチでの検証ビルド：公開済み版との関係まで確かめ、APKは成果物として残す。
  python3 .android-tools/scripts/verify-release-lineage.py \
    --candidate "$apk" --aapt "$tools/aapt" \
    --expected-package "$EXPECTED_APP_ID" \
    --expected-code "$CI_VERSION_CODE" \
    --expected-name "$CI_VERSION_NAME" \
    --repo "$GH_REPO"
  mkdir -p "$RUNNER_TEMP/branch-apk"
  cp "$apk" "$RUNNER_TEMP/branch-apk/$APP_NAME-$CI_VERSION_NAME-${GITHUB_SHA:0:7}.apk"
  echo "::notice::検証ビルドに成功（公開はしない）。APKはこの実行の成果物にあります。"
  exit 0
fi
# Verify the exact Android package name and CI version against the *actual APK*
# after signing. The lineage tool also compares the numeric versionCode against
# every retained published APK, downloading older assets only when needed.
source_sha="${CI_SOURCE_SHA:-$GITHUB_SHA}"
main_sha=$(git ls-remote origin refs/heads/main | cut -f1)
if [ -z "$main_sha" ]; then
  echo "::error::Cannot verify the latest main commit"; exit 1
fi
if [ "$main_sha" != "$source_sha" ]; then
  # Documentation-only follow-up commits must not prevent an already-built APK
  # from reaching production. Changes to code/workflows still supersede it.
  git fetch --no-tags --depth=1 origin main >/dev/null
  changed=$(git diff --name-only --no-renames "$source_sha" FETCH_HEAD) || {
    echo "::error::Could not compare current main to this build"; exit 1;
  }
  if printf '%s\n' "$changed" | grep -Ev '(^$|\.md$)' >/dev/null; then
    echo "::notice::Newer code/configuration commit exists; skip obsolete APK."
    exit 0
  fi
  echo "::notice::Only Markdown changed on main; publishing the verified APK from $GITHUB_SHA."
fi
set +e
python3 .android-tools/scripts/skip-duplicate-release.py \
  --repo "$GH_REPO" --source-sha "$source_sha" --expected-package "$EXPECTED_APP_ID"
duplicate_status=$?
set -e
if [ "$duplicate_status" -eq 0 ]; then
  echo "::notice::Production release already covers this source; no second APK."
  exit 0
elif [ "$duplicate_status" -ne 2 ]; then
  echo "::error::Cannot check duplicate release; stopping publication."
  exit 1
fi
# Final release gate. Existing formal APKs must have the same applicationId
# and strictly lower actual versionCodes. Legacy release APKs are inspected;
# subsequent releases record verified metadata to minimize redundant downloads.
python3 .android-tools/scripts/verify-release-lineage.py \
  --candidate "$apk" --aapt "$tools/aapt" \
  --expected-package "$EXPECTED_APP_ID" \
  --expected-code "$CI_VERSION_CODE" \
  --expected-name "$CI_VERSION_NAME" \
  --repo "$GH_REPO"
name="$APP_NAME-$CI_VERSION_NAME.apk"
cp "$apk" "$name"
tag="v$CI_VERSION_NAME"
if gh release view "$tag" >/dev/null 2>&1; then echo "::error::Release already exists"; exit 1; fi
# 前回の正式版からの変更（コミットの1行目）をReleaseの本文に載せる。
changes="$(python3 .android-tools/scripts/release-changes.py --repo "$GH_REPO" --source-sha "$source_sha" || true)"
notes="$(printf '%s\n\nSigned production APK from %s\nVerified-APK: package=%s; versionCode=%s; versionName=%s' "${changes:-## 変更内容\n- （取得できませんでした）}" "$source_sha" "$EXPECTED_APP_ID" "$CI_VERSION_CODE" "$CI_VERSION_NAME")"
gh release create "$tag" "$name" --target "$source_sha" --title "$APP_NAME $CI_VERSION_NAME" \
  --notes "$notes" --latest
echo "Published https://github.com/$GH_REPO/releases/tag/$tag"
python3 .android-tools/scripts/retain-apk-versions.py --keep 3 --apply --remove-aux
