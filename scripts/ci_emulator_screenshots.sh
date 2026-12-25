#!/usr/bin/env bash
set -u

adb shell input keyevent 82 || true
adb shell wm dismiss-keyguard || true
adb shell svc power stayon true || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true

./gradlew installDebug installDebugAndroidTest --stacktrace
INSTALL_EXIT=$?
if [ "$INSTALL_EXIT" -ne 0 ]; then
  echo "Gradle installDebug / installDebugAndroidTest failed with $INSTALL_EXIT"
  exit "$INSTALL_EXIT"
fi

adb logcat -c || true
INSTRUMENT_LOG=$(mktemp)
adb shell am instrument -w -e class com.jobmatch.app.EmulatorScreensCaptureTest \
  com.jobmatch.app.test/androidx.test.runner.AndroidJUnitRunner | tee "$INSTRUMENT_LOG"
INSTRUMENT_EXIT=${PIPESTATUS[0]}

mkdir -p screenshots
adb exec-out "run-as com.jobmatch.app tar -cf - -C files/screenshots ." | tar -xvf - -C ./screenshots || true

echo "=== Pulled screenshots ==="
ls -la ./screenshots/ || true
PNG_COUNT=$(find ./screenshots -maxdepth 1 -name '*.png' | wc -l)
echo "Pulled PNG count: $PNG_COUNT"

if [ "$INSTRUMENT_EXIT" -ne 0 ] || ! grep -q "OK (" "$INSTRUMENT_LOG"; then
  echo "=== Instrumentation test failed; logcat excerpt ==="
  adb logcat -d -s JobMatchScreenshot JobMatchTree TestRunner AndroidRuntime | tail -n 120 || true
  exit 1
fi

if [ "$PNG_COUNT" -lt 10 ]; then
  echo "Expected at least 10 screenshots, got $PNG_COUNT"
  exit 1
fi

exit 0
