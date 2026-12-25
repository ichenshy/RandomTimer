#!/bin/bash
set -eu
cd "$(dirname "$0")"
bt=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/34.0.0"}
jarfile=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-29/android.jar"}
mkdir -p build/classes
javac -parameters -encoding UTF-8 --release 8 -classpath "$jarfile" -d build/classes src/*.java
"$bt/d8" --lib "$jarfile" --min-api 29 --output build build/classes/cn/local/weeklytimer/*.class
"$bt/aapt" package -f -M AndroidManifest.xml -S res -I "$jarfile" -F build/base.apk
(cd build && "$bt/aapt" add base.apk classes.dex)
"$bt/zipalign" -f 4 build/base.apk build/aligned.apk
if [ ! -e build/debug.jks ]; then
 keytool -genkeypair -alias timer -keystore build/debug.jks -storepass android -keypass android -dname CN=TimerDebug -keyalg RSA -keysize 2048 -validity 3650
fi
"$bt/apksigner" sign --ks build/debug.jks --ks-pass pass:android --out build/RandomTimer.apk build/aligned.apk
"$bt/apksigner" verify --verbose build/RandomTimer.apk
