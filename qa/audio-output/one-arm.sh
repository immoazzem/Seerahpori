#!/usr/bin/env bash
set -euo pipefail
arm=$1
case "$arm" in disabled) flag=(-no-audio);; normal) flag=();; *) exit 2;; esac
out="$RUNNER_TEMP/$arm"
mkdir -p "$out"
export ANDROID_AVD_HOME="$out/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd --name reader --device pixel_6 --force \
  --path "$ANDROID_AVD_HOME/reader.avd" --package "system-images;android-35;google_apis;x86_64" <<<no
cfg="$ANDROID_AVD_HOME/reader.avd/config.ini"
test -s "$cfg"
# In neither arm is the microphone enabled or used. Do not modify speaker gain,
# sample rate, clock, media quality or player state to obtain different results.
sed -i -E '/^hw\.audioInput[[:space:]]*=/d' "$cfg"
printf '\nhw.audioInput=no\n' >> "$cfg"
sed "s|$ANDROID_AVD_HOME|<same-avd-dir>|g" "$cfg" > "$out/config.normalized"
if [[ ! -s "$ANDROID_AVD_HOME/reader.ini" ]]; then
  printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-35\n' "$ANDROID_AVD_HOME/reader.avd" > "$ANDROID_AVD_HOME/reader.ini"
fi
emulator -list-avds | grep -x reader
emulator -avd reader -no-window "${flag[@]}" -no-boot-anim -no-snapshot -gpu swiftshader -cores 2 > "$out/emulator.log" 2>&1 &
emu=$!
trap 'adb emu kill >/dev/null 2>&1 || true; wait "$emu" || true' EXIT
for attempt in {1..120}; do
  if ! kill -0 "$emu" 2>/dev/null || [[ "$attempt" == 120 ]]; then
    tail -30 "$out/emulator.log"; exit 2
  fi
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 2
done
echo "ARM=$arm API=$(adb shell getprop ro.build.version.sdk | tr -d '\r') cpu=$(adb shell cat /sys/devices/system/cpu/online | tr -d '\r') fingerprint=$(adb shell getprop ro.build.fingerprint | tr -d '\r')"
pkg=dev.mh.seerahpori
function run_device_test() {
  local cls=$1; shift
  adb shell am instrument -w -r -e class "$pkg.$cls" "$@" "$pkg.test/androidx.test.runner.AndroidJUnitRunner"
}
function upgrade_check() {
  run_device_test UpgradeDeviceTest -e upgradePhase "$1" | tee "$out/upgrade-$1.log"
  grep -q 'INSTRUMENTATION_STATUS_CODE: 0' "$out/upgrade-$1.log"
  grep -Eq 'OK \(1 tests?\)' "$out/upgrade-$1.log"
}
adb install -t baseline/app/build/outputs/apk/debug/app-debug.apk
adb install -t product/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
upgrade_check seed
adb install -r -t "$RUNNER_TEMP/pristine-product.apk"
upgrade_check verify
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
marker=$(python3 product/tools/trace-public-preview-fixture.py PublicRateTraceDeviceTest)
echo "$arm $marker"
test "$marker" = 'Public fixture marker before PublicRateTraceDeviceTest: absent'
python3 -B probe/qa/audio-output/paired_observer.py monitor "$out" "$emu" &
monitor=$!
# The original device assertion may fail. Still retain all evidence and run the
# other predeclared arm. Neither failure is converted into a speed success.
run_device_test PublicRateTraceDeviceTest#observeOfferedRatesOnRealPublicLesson -e publicPreview yes > "$out/device.log"
touch "$out/stopped"
wait "$monitor"
grep -E 'Public SDK rates=|Public classroom rate cycle=|Real-time clock did not meet|OK \(|FAILURES|INSTRUMENTATION_FAILED' "$out/device.log" || true
# Only numeric diagnostics, never media, network requests, account records, or logcat.
sed -n 's/^.*\(RATE_TRACE [0-9]\+ .*\)$/\1/p' "$out/device.log" | gzip -n > "$out/trace.gz"
sha256sum "$out/trace.gz" "$out/host.json"
echo "BEGIN_NUMERIC_EVIDENCE $arm"
gzip -cd "$out/trace.gz"
printf 'HOST_NUMERIC %s ' "$arm"; cat "$out/host.json"; echo
echo "END_NUMERIC_EVIDENCE $arm"
