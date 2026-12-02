#!/bin/bash
# 開発環境（AIのクラウド環境など）でアプリをローカルビルドできるようにする。docs/BUILD.md の「ローカルでのビルド」を1回で行う。
# 使い方: bash scripts/setup-local-build.sh [置き場所（既定 ~/android-env）]
# 終わったら、アプリのリポジトリで:  ~/android-env/g.sh :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
set -euo pipefail
ENV_DIR="${1:-$HOME/android-env}"
GRADLE_VERSION=9.9.1
mkdir -p "$ENV_DIR" && cd "$ENV_DIR"
if [ ! -x "gradle-$GRADLE_VERSION/bin/gradle" ]; then
  curl -sSL -o gradle.zip "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  unzip -q gradle.zip && rm gradle.zip
fi
if [ ! -d sdk/platforms/android-37.2 ]; then
  curl -sSL -o clt.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  mkdir -p sdk/cmdline-tools && unzip -q clt.zip -d sdk/cmdline-tools && rm clt.zip
  mv sdk/cmdline-tools/cmdline-tools sdk/cmdline-tools/latest
  { yes || true; } | sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root="$ENV_DIR/sdk" "platforms;android-37.2" "build-tools;37.0.0" "platform-tools" >/dev/null
fi
# Maven Central が429を返す環境のため、Googleのミラーを先に使う（リポジトリには入れない）。
mkdir -p ~/.gradle/init.d
cat > ~/.gradle/init.d/mirror.gradle <<'MIRROR'
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
beforeSettings { s ->
  s.pluginManagement.repositories { maven { url mirror } }
  s.dependencyResolutionManagement.repositories { maven { url mirror } }
}
allprojects { buildscript { repositories { maven { url mirror } } } }
MIRROR
# アプリのリポジトリの中で実行する gradle の入口（SDKの場所・UTF-8・少ないメモリ向けの設定込み）。
cat > g.sh <<G
#!/bin/bash
export ANDROID_HOME="$ENV_DIR/sdk" LC_ALL=C.UTF-8
echo "sdk.dir=$ENV_DIR/sdk" > local.properties
exec "$ENV_DIR/gradle-$GRADLE_VERSION/bin/gradle" --console=plain --max-workers=2 "\$@"
G
chmod +x g.sh
echo "準備できました: $ENV_DIR/g.sh"
