#!/usr/bin/env bash
set -euo pipefail
adb install app/build/outputs/apk/release/today-candidate.apk
adb shell pm grant com.today.reminders android.permission.POST_NOTIFICATIONS
adb shell am start -W -n com.today.reminders/.MainActivity
for attempt in {1..10}; do
    adb shell uiautomator dump /sdcard/today-smoke.xml >/dev/null || continue
    if adb shell cat /sdcard/today-smoke.xml | grep -F 'Add reminder' >/dev/null; then
        echo 'Signed APK installed and opened the local-only reminder screen.'
        exit 0
    fi
done
adb logcat -d -s AndroidRuntime
exit 1
