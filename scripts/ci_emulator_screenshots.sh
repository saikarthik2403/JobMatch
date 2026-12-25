#!/usr/bin/env bash
set -u

adb shell input keyevent 82 || true
adb shell wm dismiss-keyguard || true
adb shell svc power stayon true || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true

echo "=== Window focus before test ==="
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true

./gradlew connectedDebugAndroidTest --stacktrace
TEST_EXIT=$?

mkdir -p screenshots
adb shell "ls -la /sdcard/Android/data/com.jobmatch.app/files/screenshots /storage/emulated/0/Android/data/com.jobmatch.app/files/screenshots 2>/dev/null || true"
adb pull /sdcard/Android/data/com.jobmatch.app/files/screenshots/. ./screenshots/ 2>/dev/null || true
adb pull /storage/emulated/0/Android/data/com.jobmatch.app/files/screenshots/. ./screenshots/ 2>/dev/null || true

echo "=== Pulled screenshots ==="
ls -la ./screenshots/ || true

if [ "$TEST_EXIT" -ne 0 ]; then
  echo "=== Window focus after failure ==="
  adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
  echo "=== Logcat excerpt ==="
  adb logcat -d -s JobMatchScreenshot JobMatchTree TestRunner AndroidRuntime | tail -n 150 || true
fi

exit "$TEST_EXIT"
