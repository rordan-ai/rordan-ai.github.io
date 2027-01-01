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
echo '<resources xmlns:tools="http://schemas.android.com/tools" tools:keep="@raw/joy_tutorial,@raw/joy_tutorial_en" />' > app/src/main/res/raw/joy_keep.xml
./gradlew --console=plain :app:testDebugUnitTest :app:assembleRelease
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
results=[ET.parse(p).getroot() for p in Path('app/build/test-results/testDebugUnitTest').glob('TEST-*.xml')]
assert results, 'Missing unit test report'
for suite in results:
    print("QA suite", suite.get("name"), suite.get("tests"), suite.get("failures"), suite.get("errors"))
print("QA totals",*[sum(int(s.get(k,"0")) for s in results) for k in ("tests","failures","errors","skipped")])
for k in ("VoiceIntentTest","WakeGuardTest","ReadingRegressionTest","ReadingContextTest"):
    assert any(s.get("name","").endswith(k) for s in results)
PY
tools="$ANDROID_HOME/build-tools/37.0.0"
apk=app/build/outputs/apk/release/app-release-unsigned.apk
"$tools/aapt2" dump badging "$apk" > "$work/manifest"
grep -Fq "name='inc.fun.joyride.guarded.orange' versionCode='52' versionName='0.6.16'" "$work/manifest"
if grep -q 'application-debuggable' "$work/manifest"; then exit 1; fi
"$tools/aapt2" dump resources "$apk" > "$work/resources"
grep -q 'raw/joy_tutorial_en' "$work/resources"
"$tools/zipalign" -f -P 16 4 "$apk" "$here/joy-unsigned.apk"
"$tools/zipalign" -c -P 16 4 "$here/joy-unsigned.apk"
unzip -tq "$here/joy-unsigned.apk"
sha256sum "$here/joy-unsigned.apk"
