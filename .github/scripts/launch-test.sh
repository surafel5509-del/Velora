#!/bin/sh
# ---------------------------------------------------------------------------
# Runs inside the emulator step. Deliberately POSIX `sh` only -- the action
# executes this with /usr/bin/sh, so bash-isms such as `set -o pipefail` abort
# the script before it does anything, which is exactly how the first attempt
# produced an empty log and no clue.
#
# Everything is written to build-logs/ as it happens, so a failure always
# leaves evidence behind.
# ---------------------------------------------------------------------------
set -e

LOGDIR="${GITHUB_WORKSPACE:-.}/build-logs"
mkdir -p "$LOGDIR"

note() { echo "$1"; echo "$1" >> "$LOGDIR/00-script-progress.txt"; }

note "launch-test.sh started"
note "pwd: $(pwd)"
note "ANDROID_HOME: ${ANDROID_HOME:-unset}"

# -- what did we actually boot? ---------------------------------------------
{
  echo "== adb devices =="
  adb devices
  echo "== build props =="
  adb shell getprop ro.build.version.release 2>&1 || true
  adb shell getprop ro.build.version.sdk 2>&1 || true
  adb shell getprop ro.product.cpu.abi 2>&1 || true
  echo "== package list sanity =="
  adb shell pm list packages 2>&1 | head -20 || true
} >> "$LOGDIR/00-script-progress.txt" 2>&1 || true
note "emulator is up"

# -- clear logcat so what follows is only ours ------------------------------
adb logcat -c 2>&1 || true

# -- the actual test --------------------------------------------------------
set +e
./gradlew :app:connectedDebugAndroidTest \
  --stacktrace --no-daemon --console=plain > "$LOGDIR/04-launch-test.log" 2>&1
status=$?
set -e

# Echo it so the step output is useful too.
cat "$LOGDIR/04-launch-test.log" || true
note "gradlew finished with exit code $status"

# -- logcat, whatever happened ----------------------------------------------
adb logcat -d -v time > "$LOGDIR/05-logcat.txt" 2>&1 || true
note "logcat captured ($(wc -l < "$LOGDIR/05-logcat.txt" 2>/dev/null || echo 0) lines)"

exit $status
