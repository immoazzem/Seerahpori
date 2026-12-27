#!/usr/bin/env bash
# Same standard host, same binaries, same two-core profile, same private timed speaker.
# The one launch difference is whether Android's documented -no-audio is present.
set -euo pipefail
export LC_ALL=C
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
export ANDROID_USER_HOME="$HOME/.android"
if ! command -v pulseaudio >/dev/null || ! command -v pactl >/dev/null; then
  sudo apt-get -qq update
  sudo env DEBIAN_FRONTEND=noninteractive apt-get -qq install -y --no-install-recommends pulseaudio pulseaudio-utils
fi
if [[ ! -w /dev/kvm ]]; then
  sudo chgrp "$(id -gn)" /dev/kvm
  sudo chmod g+rw /dev/kvm
fi
adb start-server
export XDG_RUNTIME_DIR="$RUNNER_TEMP/public-rate-pulse"
install -d -m 700 "$XDG_RUNTIME_DIR" "$XDG_RUNTIME_DIR/pulse"
socket="$XDG_RUNTIME_DIR/pulse/native"
env -u PULSE_SERVER pulseaudio -n --daemonize=no --use-pid-file=no --exit-idle-time=-1 \
  --load="module-native-protocol-unix socket=$socket" \
  --load="module-null-sink sink_name=qa_rate_bus format=s16le rate=48000 channels=2" \
  --log-target=stderr > "$RUNNER_TEMP/rate-pulse.log" 2>&1 &
pulse=$!
trap 'kill "$pulse" 2>/dev/null || true' EXIT
export PULSE_SERVER="unix:$socket" PULSE_SINK=qa_rate_bus
export QEMU_AUDIO_IN_DRV=none
for _ in {1..60}; do
  if pactl info >/dev/null 2>&1; then break; fi
  kill -0 "$pulse" || { tail -20 "$RUNNER_TEMP/rate-pulse.log"; exit 1; }
  sleep 0.25
done
test "$(pactl get-default-sink)" = qa_rate_bus
pactl get-sink-mute qa_rate_bus | grep -Fx 'Mute: no'
pactl --version
emulator -version > "$RUNNER_TEMP/rate-emulator-version" 2>&1
sed -n '1,3p' "$RUNNER_TEMP/rate-emulator-version"
echo "Logical CPUs available $(nproc); scheduler HZ $(getconf CLK_TCK)"
lscpu | grep -E '^CPU\(s\):|^Model name:' || true
sha256sum "$RUNNER_TEMP/pristine-product.apk" baseline/app/build/outputs/apk/debug/app-debug.apk \
  product/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
python3 -B -m unittest discover -s probe/tools -p test_public_rate_clock_report.py -v
for arm in disabled normal; do
  bash probe/qa/audio-output/one-arm.sh "$arm"
done
diff -u "$RUNNER_TEMP/disabled/config.normalized" "$RUNNER_TEMP/normal/config.normalized"
python3 -B probe/qa/audio-output/paired_observer.py judge "$RUNNER_TEMP"
