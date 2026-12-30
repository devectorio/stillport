#!/bin/bash
set -eu
if [ -z "${JAVA_HOME:-}" ] && [ -d /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ]; then
    export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
fi
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/homebrew/share/android-commandlinetools}}
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$sdk/build-tools/36.0.0:$PATH"
jar="$sdk/platforms/android-36/android.jar"
out=$(mktemp -d ./build.XXXXXX)
mkdir "$out/classes"
aapt2 compile --dir res -o "$out/res.zip"
opt=()
if [ "${STILLPORT_DEBUG:-0}" = 1 ]; then opt+=(--debug-mode); fi
aapt2 link ${opt[@]+"${opt[@]}"} -I "$jar" --manifest AndroidManifest.xml -o "$out/base.apk" "$out/res.zip"
javac -encoding UTF-8 --release 11 -classpath "$jar" -d "$out/classes" src/*.java
d8 --min-api 33 --lib "$jar" --output "$out" "$out"/classes/dev/stillport/*.class
(cd "$out" && zip -q base.apk classes.dex)
zipalign -f 4 "$out/base.apk" "$out/aligned.apk"
# Development signatures only. Reuse your own local key for future upgrades.
key=${STILLPORT_DEBUG_KEY:-debug.jks}
[ -f "$key" ] || keytool -genkeypair -alias stillport -keyalg RSA -keysize 2048 -validity 9000 -keystore "$key" -storepass android -keypass android -dname CN=StillportDebug
apksigner sign --ks "$key" --ks-pass pass:android --out Stillport.apk "$out/aligned.apk"
apksigner verify --verbose Stillport.apk
shasum -a 256 Stillport.apk
