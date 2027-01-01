#!/usr/bin/env bash
set -euo pipefail
echo '5fb6af0c63ed27d6665ba47085909770ea7f7b75509b51aa54fae46acb4d2c76  src/main/java/sample/preview/Dispensary.kt' | sha256sum -c -
export JAVA_HOME="$JAVA_HOME_17_X64"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
tmp="$RUNNER_TEMP/floor"
mkdir -p "$tmp"
export ANDROID_AVD_HOME="$tmp/avd"
mkdir -p "$ANDROID_AVD_HOME"
api="$1"
case "$api" in
  35) img='system-images;android-35;aosp_atd;x86_64' ;;
  26) img='system-images;android-26;default;x86_64' ;;
  *) exit 3 ;;
esac
sdkmanager 'platforms;android-37.2' 'build-tools;35.0.0' 'emulator' "$img" >"$tmp/sdk.log" 2>&1 || { echo SDK_UNAVAILABLE; grep -E 'Warning:|Error:' "$tmp/sdk.log" | head -4; exit 1; }
avdmanager create avd --name floorprobe --device pixel_2 --package "$img" --path "$ANDROID_AVD_HOME/floorprobe.avd" --force </dev/null >"$tmp/avd.log" 2>&1 || { echo AVD_UNAVAILABLE; exit 1; }
sed -i -e 's/^hw.lcd.density.*/hw.lcd.density=160/' -e 's/^hw.lcd.width.*/hw.lcd.width=320/' -e 's/^hw.lcd.height.*/hw.lcd.height=640/' "$ANDROID_AVD_HOME/floorprobe.avd/config.ini"
export ANDROID_I_WANT_MY_TCG=yes
dist='https://services.gradle.org/distributions/gradle-9.9.4-bin.zip'
curl --max-time 160 -fsSL "$dist" -o "$tmp/gradle.zip"
sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
echo "$sum  $tmp/gradle.zip" | sha256sum -c -
unzip -q "$tmp/gradle.zip" -d "$tmp"
"$tmp/gradle-9.9.4/bin/gradle" --no-daemon --max-workers=2 --console=plain assembleDebug assembleDebugAndroidTest > "$tmp/compile.log" 2>&1 || {
  grep -E '(^MATCH |^e: |^Execution failed|^> |^\* What went|^Plugin |^FAILURE|^ERROR:|^ *Error:|version mismatch)' "$tmp/compile.log" | tail -25 || true
  exit 1
}
grep -E '^(MATCH |BUILD SUCCESSFUL)' "$tmp/compile.log"
echo "AVD API $api software CPU"
adb start-server >/dev/null 2>&1
export ANDROID_SERIAL=emulator-5554
emulator -avd floorprobe -port 5554 -accel off -gpu swiftshader_indirect -skin 320x640 -no-window -no-snapshot -no-boot-anim -noaudio -no-metrics -cores 2 -memory 3000 -camera-back none -camera-front none >"$tmp/emulator.log" 2>&1 &
epid=$!
trap 'timeout 10 adb emu kill >/dev/null 2>&1 || true' EXIT
for i in $(seq 1 148); do
  if ! kill -0 "$epid" 2>/dev/null; then grep -E 'PANIC|ERROR|FATAL' "$tmp/emulator.log" | tail -5; exit 1; fi
  if [[ "$(timeout 6 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 4
done
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 || { echo NO_BOOT; exit 1; }
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = "$api"
adb shell svc power stayon true
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell ime list -s | wc -l
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 14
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
adb shell pm list instrumentation sample.preview
adb shell cmd package compile -m speed -f sample.preview
adb shell cmd package compile -m speed -f sample.preview.test
# Confirm package manager and stable foreground on this fresh virtual device.
adb shell pm path sample.preview | grep -q '^package:'
adb shell pm path sample.preview.test | grep -q '^package:'
adb shell input keyevent 82
adb shell wm dismiss-keyguard
# Independent of instrumentation. No payloads, process names, stack frames or screenshots.
adb shell cat /proc/uptime | cut -d' ' -f1 | sed 's/^/UPTIME /'
adb shell cat /proc/meminfo | grep -E '^MemAvailable:' || true
case "$api" in
  26) cases='sample.preview.NativeContinuityTest#longDocumentAndInput'; expected='OK (1 test)' ;;
  35) cases='sample.preview.NativeContinuityTest#motionThenSystemBack'; expected='OK (1 test)' ;;
esac
timeout 660 adb shell am instrument -e disableAnalytics true -e class "$cases" -w -r sample.preview.test/androidx.test.runner.AndroidJUnitRunner > "$tmp/status" || { echo 'Instrument unavailable'; exit 1; }
if ! grep -Fq "$expected" "$tmp/status"; then
  grep -E '^(INSTRUMENTATION_(RESULT|STATUS|FAILED)|[a-zA-Z]+[:.])' "$tmp/status" | cut -c1-180 | tail -38 || true
  adb logcat -b events -d -v brief | awk '/sample[.]preview/ { if(/am_proc_start/)print "TEST_PROCESS_START"; if(/am_crash/) print "TEST_PROCESS_CRASH"; if(/am_anr/)print "TEST_PROCESS_ANR"; if(/am_kill/)print "TEST_PROCESS_KILL"; if(/am_proc_died/)print "TEST_PROCESS_DIED"; if(/am_low_memory/)print "TEST_PROCESS_MEMORY"; if(/am_activity_launch_time/)print "TEST_WINDOW_STARTED" }' | tail -20 || true
  adb logcat -b crash -d -t 100 | grep -E 'AndroidRuntime.*(sample.preview|Exception|Error|androidx.compose)' | cut -c1-180 | tail -15 || true
  adb shell dumpsys activity exit-info sample.preview | grep -E 'reason=|status=' | cut -c1-160 | head -6 || true
fi
grep -E '^INSTRUMENTATION_STATUS: measure=|OK \(|INSTRUMENTATION_CODE|FAILURES|AssertionError|Exception|Tests run|^at sample\.preview|^Time:|^Error:|^Caused by:' "$tmp/status" | cut -c1-200 | head -46 || true
grep -Fq "$expected" "$tmp/status"
