#!/bin/bash
# 開発環境（AIのクラウド環境など）でアプリをローカルビルドできるようにする。docs/BUILD.md の「ローカルでのビルド」を1回で行う。
# 使い方: bash scripts/setup-local-build.sh [置き場所（既定 ~/android-env）]
# 終わったら、アプリのリポジトリで:  ~/android-env/g.sh :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
# Gradle の版は各リポジトリの Gradle wrapper、SDKの版は android-sdk.properties に従う。
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
ENV_DIR="${1:-$HOME/android-env}"
packages="$(sed -n 's/^SDK_PACKAGES=//p' "$HERE/android-sdk.properties" | tr -d '\r')"
mkdir -p "$ENV_DIR" && cd "$ENV_DIR"
if [ ! -x sdk/cmdline-tools/latest/bin/sdkmanager ]; then
  curl -sSL -o clt.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  mkdir -p sdk/cmdline-tools && unzip -q clt.zip -d sdk/cmdline-tools && rm clt.zip
  mv sdk/cmdline-tools/cmdline-tools sdk/cmdline-tools/latest
fi
# shellcheck disable=SC2086
{ yes || true; } | sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root="$ENV_DIR/sdk" $packages >/dev/null
# Maven Central が429を返す環境のため、android-tools の maven と Googleのミラーを先に使う（リポジトリには入れない）。
mkdir -p ~/.gradle/init.d
cat > ~/.gradle/init.d/mirror.gradle <<'MIRROR'
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
def toolsRepo = 'https://raw.githubusercontent.com/takahiro-o8/android-tools/maven'
beforeSettings { s ->
  s.pluginManagement.repositories {
    maven { url toolsRepo }
    maven { url mirror }
  }
  s.dependencyResolutionManagement.repositories {
    maven { url toolsRepo }
    maven { url mirror }
  }
}
allprojects {
  buildscript {
    repositories {
      maven { url toolsRepo }
      maven { url mirror }
    }
  }
}
MIRROR
# アプリのリポジトリの中で実行する gradle の入口（SDKの場所・UTF-8・少ないメモリ向けの設定込み。そのリポジトリの gradlew を使う）。
cat > g.sh <<G
#!/bin/bash
export ANDROID_HOME="$ENV_DIR/sdk" LC_ALL=C.UTF-8
echo "sdk.dir=$ENV_DIR/sdk" > local.properties
exec bash ./gradlew --console=plain --max-workers=2 "\$@"
G
chmod +x g.sh
echo "準備できました: $ENV_DIR/g.sh"
