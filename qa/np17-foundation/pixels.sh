#!/usr/bin/env bash
set -euo pipefail
echo '5fb6af0c63ed27d6665ba47085909770ea7f7b75509b51aa54fae46acb4d2c76  src/main/java/sample/preview/Dispensary.kt' | sha256sum -c -
dst=src/main/java/sample/preview/NaxaBinarySegmentedControl.kt
curl --proto '=https' -fsS --max-time 40 'https://raw.githubusercontent.com/kenzimayaka-glitch/NAXA/bcb3290a4af85d9f5859d8295441726092ea5256/sources/NAXA/android/app/src/main/java/cm/naxa/app/NaxaBinarySegmentedControl.kt' -o "$dst"
test "$(git hash-object "$dst")" = 1f7bd77acad3e2f41e596cccda7b8c8badb5cd99
echo 'PUBLIC_SEGMENT 1f7bd77acad3e2f41e596cccda7b8c8badb5cd99'
export JAVA_HOME="$JAVA_HOME_17_X64"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
tmp="$RUNNER_TEMP/probe"
mkdir -p "$tmp"
sdkmanager 'platforms;android-37.2' >"$tmp/sdk.log" 2>&1
dist='https://services.gradle.org/distributions/gradle-9.9.4-bin.zip'
curl --max-time 160 -fsSL "$dist" -o "$tmp/gradle.zip"
sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
echo "$sum  $tmp/gradle.zip" | sha256sum -c -
unzip -q "$tmp/gradle.zip" -d "$tmp"
"$tmp/gradle-9.9.4/bin/gradle" --no-daemon --max-workers=2 --console=plain testDebugUnitTest --tests 'sample.preview.HeaderPixelsTest*' >"$tmp/result" 2>&1 || {
 grep -E '(^e: |^Execution failed|^> |^\* What went|^Plugin |^FAILURE|^ERROR:|version mismatch|^HeaderPixelsTest|Exception:|Error:|HeaderPixelsTest.kt:[0-9]+\)|^ *HALF |^ *PLANE )' "$tmp/result" | cut -c1-210 | tail -80 || true
 exit 1
}
grep -E '(^HeaderPixelsTest|^BUILD |^ *HALF |^ *PLANE )' "$tmp/result"
