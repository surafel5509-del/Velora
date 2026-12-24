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

# -- prove the tests really executed ---------------------------------------
# connectedDebugAndroidTest exits 0 even when it runs no tests at all, so a
# green tick alone would not prove the app was ever launched. Read the
# instrumented-test results and fail unless the launch tests actually ran.
RESULT_XML=$(find app/build/outputs/androidTest-results -name '*.xml' 2>/dev/null | head -1)
if [ -z "$RESULT_XML" ]; then
  note "ERROR: no androidTest result XML was produced -- the app was never launched"
  grep -q "LaunchSmokeTest" "$LOGDIR/04-launch-test.log" || exit 1
else
  note "result XML: $RESULT_XML"
  cp "$RESULT_XML" "$LOGDIR/06-androidTest-result.xml" 2>/dev/null || true
  TESTS=$(sed -n 's/.*tests="\([0-9]*\)".*/\1/p' "$RESULT_XML" | head -1)
  FAILURES=$(sed -n 's/.*failures="\([0-9]*\)".*/\1/p' "$RESULT_XML" | head -1)
  ERRORS=$(sed -n 's/.*errors="\([0-9]*\)".*/\1/p' "$RESULT_XML" | head -1)
  note "instrumented tests run: ${TESTS:-?}, failures: ${FAILURES:-?}, errors: ${ERRORS:-?}"
  if [ "${TESTS:-0}" -lt 3 ]; then
    note "ERROR: expected at least 3 launch tests, saw ${TESTS:-0}"
    [ "$status" -eq 0 ] && status=1
  fi
fi

note "final exit code: $status"
exit $status
