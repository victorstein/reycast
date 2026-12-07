#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
./gw assembleDebug
serial=${ANDROID_SERIAL:-$(adb devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')}
[ -n "$serial" ] || { echo "tablet not connected over adb" >&2; exit 1; }
# Shared secret for the link server; the Mac's open-link reads the same file.
token_file=${XDG_CONFIG_HOME:-$HOME/.config}/reycast/link-token
if [ ! -s "$token_file" ]; then
  mkdir -p "$(dirname "$token_file")"
  (umask 077; openssl rand -hex 24 > "$token_file")
fi
adb -s "$serial" shell mkdir -p /sdcard/Android/data/dev.victorstein.reycast/files
adb -s "$serial" push "$token_file" /sdcard/Android/data/dev.victorstein.reycast/files/link-token
# Personal dashboard settings (weather city, skipped calendars) stay on this machine, out of the repo.
settings_file=${XDG_CONFIG_HOME:-$HOME/.config}/reycast/desktop.properties
if [ -f "$settings_file" ]; then
  adb -s "$serial" push "$settings_file" /sdcard/Android/data/dev.victorstein.reycast/files/desktop.properties
fi
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
# The desktop bar shows Bluetooth state; without this grant it always reads "off".
adb -s "$serial" shell pm grant dev.victorstein.reycast android.permission.BLUETOOTH_CONNECT
# The dashboard's Today card lists the day's calendar events.
adb -s "$serial" shell pm grant dev.victorstein.reycast android.permission.READ_CALENDAR
# Lets the Cmd+Tab switcher read which apps still have a task (dumpsys), so closed apps drop out.
adb -s "$serial" shell pm grant dev.victorstein.reycast android.permission.DUMP
adb -s "$serial" shell pm grant dev.victorstein.reycast android.permission.PACKAGE_USAGE_STATS
adb -s "$serial" shell cmd package set-home-activity dev.victorstein.reycast/.DesktopActivity
# Notification access, which the dashboard's Now playing card needs to read media sessions.
adb -s "$serial" shell cmd notification allow_listener dev.victorstein.reycast/dev.victorstein.reycast.MediaListener
# The panel is an overlay window; this grants "Display over other apps" without a settings screen.
adb -s "$serial" shell appops set dev.victorstein.reycast SYSTEM_ALERT_WINDOW allow
# Accessibility overlays are exempt from DeX hiding app overlays. Append to the list; other services must stay enabled.
service=dev.victorstein.reycast/dev.victorstein.reycast.ReyCastAccessibilityService
enabled=$(adb -s "$serial" shell settings get secure enabled_accessibility_services | tr -d '\r')
case ":$enabled:" in
  *":$service:"*) ;;
  *) if [ -z "$enabled" ] || [ "$enabled" = null ]; then enabled=$service; else enabled=$enabled:$service; fi
     adb -s "$serial" shell settings put secure enabled_accessibility_services "$enabled" ;;
esac
adb -s "$serial" shell settings put secure accessibility_enabled 1
adb -s "$serial" shell settings get secure enabled_accessibility_services
