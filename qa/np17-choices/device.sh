#!/usr/bin/env bash
set -euo pipefail
export JAVA_HOME="$JAVA_HOME_17_X64"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
tmp="$RUNNER_TEMP/choices"
mkdir -p "$tmp"
export ANDROID_AVD_HOME="$tmp/avd"
mkdir -p "$ANDROID_AVD_HOME"
img='system-images;android-35;default;x86_64'
sdkmanager 'platforms;android-36' 'build-tools;35.0.0' 'emulator' "$img" >"$tmp/sdk.log" 2>&1 || { echo SDK_UNAVAILABLE; grep -E 'Warning:|Error:' "$tmp/sdk.log" | head -4; exit 1; }
avdmanager create avd --name band35 --device pixel_2 --package "$img" --path "$ANDROID_AVD_HOME/band35.avd" --force </dev/null >"$tmp/avd.log" 2>&1 || { echo AVD_UNAVAILABLE; exit 1; }
sed -i -e 's/^hw.lcd.density.*/hw.lcd.density=160/' -e 's/^hw.lcd.width.*/hw.lcd.width=320/' -e 's/^hw.lcd.height.*/hw.lcd.height=640/' "$ANDROID_AVD_HOME/band35.avd/config.ini"
export ANDROID_I_WANT_MY_TCG=yes
echo "AVD API35 software CPU"
adb start-server >/dev/null 2>&1
export ANDROID_SERIAL=emulator-5554
emulator -avd band35 -port 5554 -accel off -gpu swiftshader_indirect -skin 320x640 -no-window -no-snapshot -no-boot-anim -noaudio -no-metrics -cores 2 -memory 3000 -camera-back none -camera-front none >"$tmp/emulator.log" 2>&1 &
epid=$!
trap 'timeout 10 adb emu kill >/dev/null 2>&1 || true' EXIT
dist='https://services.gradle.org/distributions/gradle-8.14.3-bin.zip'
curl --max-time 160 -fsSL "$dist" -o "$tmp/gradle.zip"
sum=$(curl --max-time 40 -fsSL "$dist.sha256")
echo "$sum  $tmp/gradle.zip" | sha256sum -c -
unzip -q "$tmp/gradle.zip" -d "$tmp"
"$tmp/gradle-8.14.3/bin/gradle" --no-daemon --max-workers=2 --console=plain checkPresentation assembleDebug assembleDebugAndroidTest > "$tmp/compile.log" 2>&1 || {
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
for pkg in qa.choices qa.choices.test; do
  timeout 170 adb shell cmd package compile -f -m speed-profile "$pkg" || echo 'No profile'
done
adb shell input keyevent 82
adb shell wm dismiss-keyguard
fail=0
for method in "$@";do
 case "$method" in
 statusFr) code=UI2_FR; zoom=1.0 ;;
 periodFr) code=UI3_FR; zoom=1.0 ;;
 statusAr) code=UI2_AR; zoom=2.0 ;;
 *) exit 1 ;;
 esac
 echo "BEGIN $code"
 adb shell settings put system font_scale "$zoom"
 sleep 5
 adb shell input keyevent KEYCODE_WAKEUP
 adb shell wm dismiss-keyguard
 adb shell dumpsys window | grep -E 'mCurrentFocus=|mFocusedApp=' | grep -oE "Application Not Responding|Keyguard|SystemUI|Launcher|ANR|Application Error|Not Responding|StatusBar|systemui" | head -3 || true
 adb logcat -c
 timeout 285 adb shell am instrument -w -r -e class "qa.choices.BandTest#$method" qa.choices.test/androidx.test.runner.AndroidJUnitRunner >"$tmp/result" 2>&1 || fail=1
 adb logcat -d -v raw -s 'BandProof:I' >"$tmp/proof"
 grep -E "^$code [a-zA-Z0-9= ._-]+$" "$tmp/proof" || true
 if grep -qE 'OK \(1 test\)' "$tmp/result" && grep -qx "$code PASS callbacks=2 return=1" "$tmp/proof";then
  echo "OK $code"
 else
  fail=1
  echo "FAIL $code"
  grep -E "^INSTRUMENTATION_(RESULT|STATUS_CODE|CODE):" "$tmp/result" | cut -c1-180 | head -12 || true
  adb shell dumpsys window windows | grep -E "mCurrentFocus|mFocusedApp" | grep -Eo "qa.choices|Application Not Responding|Keyguard|SystemUI|Launcher|ANR" || true
  adb logcat -d -v raw -s ActivityManager:I AndroidRuntime:E TestRunner:E | grep -E 'ANR in qa.choices|Process qa.choices|FATAL EXCEPTION|Exception|Error|Process crashed|at qa.choices' | cut -c1-180 | head -24 || true
  adb logcat -d -v raw -b crash -s AndroidRuntime:E | grep -E '(^FATAL|Exception|Error|at qa.choices.BandTest)' | cut -c1-175 | head -12 || true
  grep -E 'Error|Exception|shortMsg|longMsg|^INSTRUMENTATION_(FAILED|CODE)|^Tests run|at qa.choices.BandTest' "$tmp/result" | cut -c1-170 | head -12 || true
 fi
done
exit "$fail"
