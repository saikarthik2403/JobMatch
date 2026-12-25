#!/usr/bin/env bash
set -u

adb shell input keyevent 82 || true
adb shell wm dismiss-keyguard || true
adb shell svc power stayon true || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true

./gradlew connectedDebugAndroidTest --stacktrace
TEST_EXIT=$?

mkdir -p screenshots
adb shell "run-as com.jobmatch.app ls -la files/screenshots" || true
adb exec-out "run-as com.jobmatch.app tar -cf - -C files/screenshots ." | tar -xvf - -C ./screenshots || true

echo "=== Pulled screenshots ==="
ls -la ./screenshots/ || true

if [ "$TEST_EXIT" -ne 0 ]; then
  echo "=== Logcat excerpt ==="
  adb logcat -d -s JobMatchScreenshot TestRunner AndroidRuntime | tail -n 120 || true
fi

exit "$TEST_EXIT"
