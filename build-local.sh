#!/bin/sh
# Build an APK with installed Android SDK 35 / build-tools 35 and ECJ.
set -eu
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
: "${ECJ_JAR:?Set ECJ_JAR to Eclipse compiler jar}"
: "${SCHOOLBELL_KEYSTORE:?Set SCHOOLBELL_KEYSTORE to your existing signing keystore}"
: "${SCHOOLBELL_KEY_ALIAS:?Set SCHOOLBELL_KEY_ALIAS}"
: "${SCHOOLBELL_KEY_PASSWORD:?Set SCHOOLBELL_KEY_PASSWORD}"
: "${SCHOOLBELL_STORE_PASSWORD:?Set SCHOOLBELL_STORE_PASSWORD}"
export SCHOOLBELL_KEY_PASSWORD SCHOOLBELL_STORE_PASSWORD
T="${ANDROID_BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.1}"
PL="$ANDROID_HOME/platforms/android-35/android.jar"
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -n 1)
: "${VERSION:?Missing versionName}"
mkdir -p build/gen build/classes build/dex deliver
rm -rf build/gen build/classes build/dex
mkdir -p build/gen build/classes build/dex
"$T/aapt2" compile --dir app/src/main/res -o build/resources.zip
"$T/aapt2" link -I "$PL" --manifest app/src/main/AndroidManifest.xml --java build/gen --custom-package pro.yunin.schoolbell --min-sdk-version 26 --target-sdk-version 35 -o build/resources.apk build/resources.zip
java -jar "$ECJ_JAR" -8 -proc:none -nowarn -encoding UTF-8 -bootclasspath "$PL:$T/core-lambda-stubs.jar" -d build/classes $(find app/src/main/java build/gen -name '*.java')
"$T/d8" --min-api 26 --lib "$PL" --output build/dex $(find build/classes -name '*.class')
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$T/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$T/apksigner" sign --ks "$SCHOOLBELL_KEYSTORE" --ks-key-alias "$SCHOOLBELL_KEY_ALIAS" --ks-pass env:SCHOOLBELL_STORE_PASSWORD --key-pass env:SCHOOLBELL_KEY_PASSWORD --out "deliver/SchoolBell_Android_v${VERSION}.apk" build/aligned.apk
"$T/apksigner" verify --verbose "deliver/SchoolBell_Android_v${VERSION}.apk"
"$T/zipalign" -c -p 4 "deliver/SchoolBell_Android_v${VERSION}.apk"
