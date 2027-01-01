#!/bin/bash
set -euo pipefail
umask 077
: "${SKYDROID_STORE:?Set an absolute path to the private release keystore}"
: "${SKYDROID_PASSWORD:?Set keystore password securely}"
: "${JOY_CERT_SHA256:?Provide trusted release certificate fingerprint}"
[[ "$JOY_CERT_SHA256" =~ ^[0-9A-Fa-f]{64}$ ]]
[[ "$SKYDROID_STORE" = /* && -r "$SKYDROID_STORE" ]]
here="$(cd "$(dirname "$0")" && pwd)"
test -s "$here/app/src/main/res/raw/joy_tutorial.mp4" || { echo 'Missing approved tutorial video' >&2; exit 1; }
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
git clone --no-checkout https://github.com/fundotinc/joyride.git "$work/source"
cd "$work/source"
git checkout --detach 27703b048144f9b1b42c33e188bd7b03239a4fcb
cp -r "$here/app/." app/
cp -r "$here/kernel/." kernel/
bash "$here/model/build.sh" "$work/source/app/src/main/assets/voice"
python3 "$here/prepare_wake_model.py" "$work/source"
mkdir -p app/src/main/res/raw
echo '<resources xmlns:tools="http://schemas.android.com/tools" tools:keep="@raw/joy_tutorial,@raw/joy_tutorial_en" />' > app/src/main/res/raw/joy_keep.xml
./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleRelease
apk=app/build/outputs/apk/release/app-release.apk
tools="$ANDROID_HOME/build-tools/37.0.0"
"$tools/apksigner" verify --verbose --print-certs "$apk" > "$work/cert"
grep -qi "certificate SHA-256 digest: ${JOY_CERT_SHA256}$" "$work/cert"
"$tools/aapt2" dump badging "$apk" > "$work/manifest"
grep -Fq "name='inc.fun.joyride.guarded.orange' versionCode='47' versionName='0.6.11'" "$work/manifest"
if grep -q 'application-debuggable' "$work/manifest"; then exit 1; fi
"$tools/aapt2" dump resources "$apk" > "$work/resources"
grep -q 'raw/joy_tutorial_en' "$work/resources"
unzip -tq "$apk"
cp "$apk" "$here/Joyride-Orange-0.6.11-release.apk"
sha256sum "$here/Joyride-Orange-0.6.11-release.apk"
