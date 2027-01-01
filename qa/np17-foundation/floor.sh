#!/usr/bin/env bash
set -euo pipefail
echo '89683d336e07bc1109b536fd8c95871508c8b5eb4f23726c6a8d30131f58a67e  src/main/java/sample/preview/Dispensary.kt' | sha256sum -c -
export JAVA_HOME="$JAVA_HOME_17_X64"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
tmp="$RUNNER_TEMP/floor"
mkdir -p "$tmp"
export ANDROID_AVD_HOME="$tmp/avd"
mkdir -p "$ANDROID_AVD_HOME"
img='system-images;android-35;default;x86_64'
sdkmanager 'platforms;android-37.2' 'build-tools;35.0.0' 'emulator' "$img" >"$tmp/sdk.log" 2>&1 || { echo SDK_UNAVAILABLE; grep -E 'Warning:|Error:' "$tmp/sdk.log" | head -4; exit 1; }
avdmanager create avd --name floor35 --device pixel_2 --package "$img" --path "$ANDROID_AVD_HOME/floor35.avd" --force </dev/null >"$tmp/avd.log" 2>&1 || { echo AVD_UNAVAILABLE; exit 1; }
sed -i -e 's/^hw.lcd.density.*/hw.lcd.density=160/' -e 's/^hw.lcd.width.*/hw.lcd.width=320/' -e 's/^hw.lcd.height.*/hw.lcd.height=640/' "$ANDROID_AVD_HOME/floor35.avd/config.ini"
export ANDROID_I_WANT_MY_TCG=yes
echo "AVD API35 software CPU"
adb start-server >/dev/null 2>&1
export ANDROID_SERIAL=emulator-5554
emulator -avd floor35 -port 5554 -accel off -gpu swiftshader_indirect -skin 320x640 -no-window -no-snapshot -no-boot-anim -noaudio -no-metrics -cores 2 -memory 3000 -camera-back none -camera-front none >"$tmp/emulator.log" 2>&1 &
epid=$!
trap 'timeout 10 adb emu kill >/dev/null 2>&1 || true' EXIT
dist='https://services.gradle.org/distributions/gradle-9.9.4-bin.zip'
curl --max-time 160 -fsSL "$dist" -o "$tmp/gradle.zip"
sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
echo "$sum  $tmp/gradle.zip" | sha256sum -c -
unzip -q "$tmp/gradle.zip" -d "$tmp"
"$tmp/gradle-9.9.4/bin/gradle" --no-daemon --max-workers=2 --console=plain assembleDebug assembleDebugAndroidTest > "$tmp/compile.log" 2>&1 || {
  grep -E '(^MATCH |^e: |^Execution failed|^> |^\* What went|^Plugin |^FAILURE|^ERROR:|^ *Error:|version mismatch)' "$tmp/compile.log" | head -25 || true
  exit 1
}
grep -E '^(MATCH |BUILD SUCCESSFUL)' "$tmp/compile.log"
for i in $(seq 1 148); do
  if ! kill -0 "$epid" 2>/dev/null; then grep -E 'PANIC|ERROR|FATAL' "$tmp/emulator.log" | tail -5; exit 1; fi
  if [[ "$(timeout 6 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 4
done
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 || { echo NO_BOOT; exit 1; }
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 35
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 8
adb shell wm density 160
adb shell wm size 320x640
adb shell wm density
adb shell wm size
for apk in build/outputs/apk/debug/*.apk build/outputs/apk/androidTest/debug/*.apk; do
  sha256sum "$apk"
  adb install -t "$apk"
done
adb shell wm dismiss-keyguard
adb shell input keyevent KEYCODE_WAKEUP
timeout 430 adb shell am instrument -w -r sample.preview.test/androidx.test.runner.AndroidJUnitRunner > "$tmp/status" || { echo 'Instrument unavailable'; exit 1; }
grep -E 'OK \(|INSTRUMENTATION_CODE|FAILURES|AssertionError|Exception|Tests run|^at sample\.preview|^Time:|^Error:|^Caused by:' "$tmp/status" | cut -c1-200 | head -30 || true
grep -q 'OK (2 tests)' "$tmp/status"
