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
VERSION_CODE="${VERSION_CODE:-1}"
VERSION_NAME="${VERSION_NAME:-1.0}"
KEYSTORE="${KEYSTORE:-.signing/wheel-keys.jks}"
KEY_ALIAS="${KEY_ALIAS:-wheelkeys}"
if [[ ! "$VERSION_CODE" =~ ^[1-9][0-9]{0,9}$ ]] || (( VERSION_CODE > 2100000000 )); then
  echo 'VERSION_CODE must be an integer from 1 to 2100000000.' >&2
  exit 1
fi
if [[ ! "$VERSION_NAME" =~ ^[0-9][A-Za-z0-9.+_-]*$ ]]; then
  echo 'VERSION_NAME must start with a digit and contain only letters, digits, dots, +, _, or -.' >&2
  exit 1
fi
if [[ "${RELEASE_BUILD:-false}" == true ]]; then
  if [[ ! -f "$KEYSTORE" || -z "${KEYSTORE_PASSWORD:-}" || -z "${KEY_PASSWORD:-}" ]]; then
    echo 'Release builds require an existing keystore and both signing passwords.' >&2
    exit 1
  fi
else
  KEYSTORE_PASSWORD="${KEYSTORE_PASSWORD:-wheelkeys-local}"
  KEY_PASSWORD="${KEY_PASSWORD:-wheelkeys-local}"
fi
export KEYSTORE_PASSWORD KEY_PASSWORD
mkdir -p build/classes build/dex build/resources dist .signing
"$TOOLS/aapt2" compile --dir app/src/main/res -o build/resources/resources.zip
"$TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml --java build/generated --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -o build/resources.apk build/resources/resources.zip
sources=()
while IFS= read -r -d '' file; do sources+=("$file"); done < <(find app/src/main/java build/generated -name '*.java' -print0)
"${JAVA_BIN}javac" --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d build/classes "${sources[@]}"
"${JAVA_BIN}jar" cf build/classes.jar -C build/classes .
"$TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex build/classes.jar
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q -u ../unsigned.apk classes*.dex)
"$TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ ! -f "$KEYSTORE" ]]; then
  "${JAVA_BIN}keytool" -genkeypair -keystore "$KEYSTORE" -storepass:env KEYSTORE_PASSWORD -keypass:env KEY_PASSWORD -alias "$KEY_ALIAS" -dname 'CN=Wheel Keys Local Build' -keyalg RSA -keysize 2048 -validity 10000
fi
"$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD --out dist/WheelKeys.apk build/aligned.apk
"$TOOLS/apksigner" verify --verbose dist/WheelKeys.apk
printf '\nBuilt: %s/dist/WheelKeys.apk\n' "$PWD"
