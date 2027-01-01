#!/usr/bin/env bash
set -euo pipefail
echo '5fb6af0c63ed27d6665ba47085909770ea7f7b75509b51aa54fae46acb4d2c76  src/main/java/sample/preview/Dispensary.kt' | sha256sum -c -
cp coordinates.gradle.txt build.gradle.kts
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
"$tmp/gradle-9.9.4/bin/gradle" --no-daemon --max-workers=2 --console=plain versions checkReleaseAarMetadata checkReleaseDuplicateClasses >"$tmp/libs.log" 2>&1 || {
 grep -E '(^e: |^Execution failed|^> |^\* What went|^Plugin |^FAILURE|^ERROR:|version mismatch|Could not|not found|Duplicate class|AAR metadata|requires|> Failed)' "$tmp/libs.log" | cut -c1-240 | tail -45 || true
 exit 1
}
grep -E '^(DEP |BUILD SUCCESSFUL|> Task :checkRelease)' "$tmp/libs.log"
