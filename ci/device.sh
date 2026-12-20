#!/usr/bin/env bash
set -euo pipefail
pkg=io.github.alsayyidahmadsyaamil.andronage
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_test() {
  adb shell am instrument -w -e class "io.github.alsayyidahmadsyaamil.andronage.DeviceTest#$1" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee result.txt
  cat result.txt >> measurements.txt
  grep -q 'OK (1 test)' result.txt
}
run_test denied
adb shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
adb shell 'mkdir -p /sdcard/Download/AndronageFixture/sub && echo -n abc > /sdcard/Download/AndronageFixture/sub/sample.txt'
run_test granted
run_test benchmark
adb logcat -d -s AndronageTest:I | tee -a measurements.txt
if adb logcat -d -b events | grep -E "am_anr.*$pkg"; then exit 1; fi
