#!/bin/bash
set -eu
cd "$(dirname "$0")"
bt=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/34.0.0"}
jarfile=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-29/android.jar"}
case "$(uname -s)" in
  Darwin) host=darwin-x86_64 ;;
  Linux) host=linux-x86_64 ;;
  *) echo "Use macOS or Linux" >&2; exit 1 ;;
esac
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to your Android NDK installation}"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ndk/toolchains/llvm/prebuilt/$host/bin/aarch64-linux-android29-clang"
cargo build --locked --release --target aarch64-linux-android
mkdir -p build/classes build/lib/arm64-v8a
cp target/aarch64-linux-android/release/librandomtimer.so build/lib/arm64-v8a/

javac -parameters -encoding UTF-8 --release 8 -classpath "$jarfile" -d build/classes src/*.java
"$bt/d8" --lib "$jarfile" --min-api 29 --output build build/classes/cn/local/weeklytimer/*.class
"$bt/aapt" package -f -M AndroidManifest.xml -S res -I "$jarfile" -F build/base.apk
(cd build && "$bt/aapt" add base.apk classes.dex lib/arm64-v8a/librandomtimer.so)
"$bt/zipalign" -f 4 build/base.apk build/aligned.apk
if [ ! -e build/debug.jks ]; then
 keytool -genkeypair -alias timer -keystore build/debug.jks -storepass android -keypass android -dname CN=TimerDebug -keyalg RSA -keysize 2048 -validity 3650
fi
"$bt/apksigner" sign --ks build/debug.jks --ks-pass pass:android --out build/RandomTimer-rust.apk build/aligned.apk
"$bt/apksigner" verify --verbose build/RandomTimer-rust.apk
