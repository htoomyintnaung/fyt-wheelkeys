#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
BUILD_TOOLS="${BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM="${ANDROID_PLATFORM:-android-35}"
TOOLS="$SDK/build-tools/$BUILD_TOOLS"
ANDROID_JAR="$SDK/platforms/$PLATFORM/android.jar"
if [[ -z "${JAVA_HOME:-}" && -d /Library/Java/JavaVirtualMachines/microsoft-11.jdk/Contents/Home ]]; then
  export JAVA_HOME=/Library/Java/JavaVirtualMachines/microsoft-11.jdk/Contents/Home
fi
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
mkdir -p build/classes build/dex build/resources dist .signing
"$TOOLS/aapt2" compile --dir app/src/main/res -o build/resources/resources.zip
"$TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml --java build/generated --version-code 1 --version-name 1.0 -o build/resources.apk build/resources/resources.zip
sources=()
while IFS= read -r -d '' file; do sources+=("$file"); done < <(find app/src/main/java build/generated -name '*.java' -print0)
"${JAVA_BIN}javac" --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d build/classes "${sources[@]}"
"${JAVA_BIN}jar" cf build/classes.jar -C build/classes .
"$TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex build/classes.jar
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q -u ../unsigned.apk classes*.dex)
"$TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ ! -f .signing/wheel-keys.jks ]]; then
  "${JAVA_BIN}keytool" -genkeypair -keystore .signing/wheel-keys.jks -storepass wheelkeys-local -keypass wheelkeys-local -alias wheelkeys -dname 'CN=Wheel Keys Local Build' -keyalg RSA -keysize 2048 -validity 10000
fi
"$TOOLS/apksigner" sign --ks .signing/wheel-keys.jks --ks-key-alias wheelkeys --ks-pass pass:wheelkeys-local --key-pass pass:wheelkeys-local --out dist/WheelKeys.apk build/aligned.apk
"$TOOLS/apksigner" verify --verbose dist/WheelKeys.apk
printf '\nBuilt: %s/dist/WheelKeys.apk\n' "$PWD"
