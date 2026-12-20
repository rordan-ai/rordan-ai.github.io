#!/bin/bash
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
git clone --no-checkout https://github.com/fundotinc/joyride.git "$work/source"
cd "$work/source"
git checkout --detach 27703b048144f9b1b42c33e188bd7b03239a4fcb
cp -r "$here/app/." app/
cp -r "$here/kernel/." kernel/
bash "$here/model/build.sh" "$work/source/app/src/main/assets/voice"
python3 "$here/prepare_wake_model.py" "$work/source"
./gradlew --console=plain :app:assembleDebug :app:testDebugUnitTest
apk=app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --verbose "$apk"
cp "$apk" "$here/Joyride-Orange-0.6.10.apk"
