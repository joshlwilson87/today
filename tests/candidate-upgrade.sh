#!/usr/bin/env bash
set -euo pipefail
package=com.today.reminders
approved="$RUNNER_TEMP/approved.apk"
candidate=app/build/outputs/apk/release/today-candidate.apk
tools="$ANDROID_HOME/build-tools/35.0.0"
cert() {
    "$tools/apksigner" verify --print-certs "$1" | awk '/certificate SHA-256 digest/{print $NF}'
}
identity() {
    "$tools/aapt" dump badging "$1" | sed -n "s/^package: name='\([^']*\)' versionCode='\([0-9]*\)'.*/\1 \2/p"
}
approved_cert=$(cert "$approved")
test -n "$approved_cert"
test "$approved_cert" = "$(cert "$candidate")"
read -r old_package old_version < <(identity "$approved")
read -r new_package new_version < <(identity "$candidate")
test "$old_package" = "$package"
test "$new_package" = "$package"
test "$new_version" -gt "$old_version"
echo "Upgrade package $package, versions $old_version to $new_version, certificate SHA-256 $approved_cert"

# Reset the disposable emulator after the clean-install smoke test.
adb uninstall "$package"
adb install "$approved"
adb root
adb wait-for-device
adb shell pm grant "$package" android.permission.POST_NOTIFICATIONS
adb shell am start -W -n "$package/.MainActivity"
adb shell am force-stop "$package"
prefs="/data/data/$package/shared_prefs"
uid=$(adb shell stat -c %u "/data/data/$package" | tr -d '\r')
mkdir -p "$RUNNER_TEMP/today-fixture"
python3 - "$RUNNER_TEMP/today-fixture" <<'PY'
from datetime import date, timedelta
from pathlib import Path
import json, sys, xml.etree.ElementTree as ET
directory = Path(sys.argv[1])
today = date.today()
def write(name, values):
    root = ET.Element("map")
    for key, value in values.items():
        kind = "boolean" if isinstance(value, bool) else "int" if isinstance(value, int) else "string"
        node = ET.SubElement(root, kind, name=key)
        if kind == "string":
            node.text = value
        else:
            node.set("value", str(value).lower())
    ET.ElementTree(root).write(directory / (name + ".xml"), encoding="utf-8", xml_declaration=True)
reminders = [{"id":"upgrade-fixture","title":"Upgrade school reminder","start":str(today - timedelta(days=7)),
              "frequency":"WEEKLY","interval":1,"weekdays":[today.strftime("%A").upper()],
              "calendar":"upgrade-school","advance":0,"duration":1}]
calendars = [{"id":"upgrade-school","terms":[[str(today-timedelta(days=14)),str(today+timedelta(days=14))]],
              "exclusions":[str(today+timedelta(days=1))]}]
board = {"reminders":json.dumps(reminders), "calendars":json.dumps(calendars), "scriptureMode":"off"}
backup = {"version":1,"reminders":reminders,"calendars":calendars,"scriptureMode":"off","translation":"NIV"}
write("today", {**board, "previousBackup":json.dumps(backup)})
write("today_appearance", {"theme":"dark","opacity":85,"lightText":True})
write("today_display", {"notification":True})
PY
adb shell mkdir -p "$prefs"
for name in today today_appearance today_display; do
    adb push "$RUNNER_TEMP/today-fixture/$name.xml" "/data/local/tmp/$name.xml"
    adb shell "cp /data/local/tmp/$name.xml $prefs/$name.xml && chown $uid:$uid $prefs/$name.xml && chmod 660 $prefs/$name.xml"
done
adb shell "chown $uid:$uid $prefs && restorecon -RF $prefs"

assert_reminder() {
    adb shell am start -W -n "$package/.MainActivity"
    for attempt in {1..10}; do
        adb shell uiautomator dump /sdcard/today-upgrade.xml >/dev/null || continue
        if adb shell cat /sdcard/today-upgrade.xml | grep -F 'Upgrade school reminder' >/dev/null; then
            return 0
        fi
    done
    adb logcat -d -s AndroidRuntime
    return 1
}
assert_reminder
adb install -r "$candidate"
assert_reminder
adb shell dumpsys package "$package" | grep -F 'android.permission.POST_NOTIFICATIONS: granted=true' >/dev/null
for name in today today_appearance; do
    adb exec-out cat "$prefs/$name.xml" > "$RUNNER_TEMP/$name.after.xml"
    cmp "$RUNNER_TEMP/today-fixture/$name.xml" "$RUNNER_TEMP/$name.after.xml"
done
if adb shell "cat $prefs/today_display.xml 2>/dev/null || true" | grep -F 'name="notification"'; then
    echo 'Removed noticeboard preference unexpectedly survived the migration' >&2
    exit 1
fi
echo 'Approved APK upgraded in place with recurring school reminder, calendar, backup, widget settings and notification permission preserved.'
