#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mode="${1:-debug}"
case "$mode" in
    release) suffix=""; store="$HOME/.android/toast-release/toast.p12"
        [[ -f "$store" ]] || { echo "缺少吐司发布密钥，请从备份恢复" >&2; exit 1; } ;;
    debug) suffix="-debug" ;;
    *) echo "用法：./build.sh [debug|release]" >&2; exit 2 ;;
esac
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
bt="$sdk/build-tools/37.0.0"
jar="$sdk/platforms/android-35/android.jar"
work="$(mktemp -d "$PWD/.build.XXXXXX")"
trap 'rm -rf "$work"' EXIT
mkdir -p dist "$work"/{gen,classes,dex}
python3 tools/catalog.py
bash tools/custom-template.sh
version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
cp -R res "$work/res"
java -Djava.awt.headless=true -Djava.util.concurrent.ForkJoinPool.common.parallelism=7 tools/Grade.java build "$work/res/drawable-nodpi"
cp "$work/res/drawable-nodpi/toast_self.png" "$work/res/mipmap-xxhdpi/ic_launcher.png"
"$bt/aapt2" compile --dir "$work/res" --no-crunch -o "$work/res.zip"
"$bt/aapt2" link -I "$jar" -o "$work/app.apk" --manifest AndroidManifest.xml --java "$work/gen" -A assets "$work/res.zip"
javac --release 11 -encoding UTF-8 -classpath "$jar" -d "$work/classes" "$work/gen/com/alice/toast/R.java" framework/src/iconkit/*.java src/com/alice/toast/*.java
"$bt/d8" --release --min-api 26 --lib "$jar" --output "$work/dex" "$work/classes/iconkit/"*.class "$work/classes/com/alice/toast/"*.class
zip -jq "$work/app.apk" "$work/dex/classes.dex"
"$bt/zipalign" -f 4 "$work/app.apk" "$work/aligned.apk"
out="$work/signed.apk"
if [[ "$mode" == release ]]; then
    security find-generic-password -a toast-release -s com.alice.toast.release -w |
        "$bt/apksigner" sign --ks "$store" --ks-key-alias toast-release --ks-pass stdin             --v4-signing-enabled false --out "$out" "$work/aligned.apk"
else
    "$bt/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --v4-signing-enabled false --out "$out" "$work/aligned.apk"
fi
"$bt/apksigner" verify "$out"
"$bt/zipalign" -c 4 "$out"
python3 tests/verify.py "$out"
bash tools/verify-custom.sh "$out"
mkdir -p dist/graded
cp -R "$work/res/drawable-nodpi/" dist/graded/
java -Djava.awt.headless=true tools/Grade.java preview
python3 tools/gallery.py
python3 tools/sync_docs.py --write
name="toast-icon-pack-$version$suffix.apk"
mv "$out" "dist/$name"
if [[ "$mode" == release ]]; then
    (cd dist && shasum -a 256 "$name" > "$name.sha256")
fi
ls -lh "dist/$name"
