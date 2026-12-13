#!/usr/bin/env bash
# The pictures, with nothing between the app and the pixels.
#
# This script builds nothing and asserts nothing: it installs the debug APK that is already on
# disk, opens each screen, and captures what the emulator draws. No test framework, no Compose
# assertions, so a failing test can never decide whether these images exist.
set -x

PKG=us.ci.kasb.app
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p captures

shoot() { # $1 = preview screen, $2 = output file
  adb shell am force-stop "$PKG"
  # The marker file is the reliable path: run-as works on a debuggable build, and the app reads it
  # at launch when no intent extra arrived.
  adb shell run-as "$PKG" sh -c "echo $1 > files/preview" >/dev/null 2>&1 || true
  adb shell am start -W -n "$PKG/.MainActivity" --es preview "$1" >/dev/null
  sleep 5
  adb logcat -d -s KasbPreview | tail -3 || true
  adb exec-out screencap -p > "captures/$2.png"
}

shoot dashboard 01_dashboard

# The in-app update, end to end. This probe build reports 10218 and carries the release signature,
# so the download's own check can pass and the installer can replace it with 1.2.20.
adb shell appops set "$PKG" REQUEST_INSTALL_PACKAGES allow >/dev/null 2>&1 || true
adb shell settings put global verifier_verify_adb_installs 0 >/dev/null 2>&1 || true
echo "before:"; adb shell dumpsys package "$PKG" | grep -m2 -E 'versionCode|versionName' || true
adb shell am force-stop "$PKG"
adb shell run-as "$PKG" sh -c "echo dashboard > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview dashboard >/dev/null
sleep 9
adb exec-out screencap -p > captures/30_update_prompt.png

tap_label() { # $1 = exact label
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
  B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -F "text=\"$1\"" \
    | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
  if [ -z "$B" ]; then echo "not on screen: $1"; return 1; fi
  X1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  adb shell input tap $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))
  sleep 2
}

tap_label "Get the update" || true
sleep 2
adb exec-out screencap -p > captures/31a_update_downloading.png
sleep 25
adb exec-out screencap -p > captures/31b_update_ready.png
tap_label "Install update" || true
sleep 6
adb exec-out screencap -p > captures/32_update_installer.png
tap_label "Install" || tap_label "Update" || true
sleep 20
adb exec-out screencap -p > captures/33_update_result.png
echo "after:"; adb shell dumpsys package "$PKG" | grep -m2 -E 'versionCode|versionName' || true
adb logcat -d -s KasbUpdate | tail -40 || true

# The home panel runs past the bottom of the screen: the ad slot sits under the tiles, so take a
# second picture with the panel scrolled up to it. The swipe is measured from the device's own
# screen size rather than guessed, so it works on any emulator profile.
adb shell am force-stop "$PKG"
adb shell run-as "$PKG" sh -c "echo dashboard > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview dashboard >/dev/null
sleep 5
SIZE=$(adb shell wm size | tr -d '\r' | awk -F'[: ]+' '{print $3}')
W=${SIZE%x*}
H=${SIZE#*x}
adb shell input swipe $((W/2)) $((H*8/10)) $((W/2)) $((H*3/10)) 400 >/dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > captures/01b_dashboard_scrolled.png
shoot withdraw 02_withdraw
shoot offers 03_offers
shoot surveys 06_surveys

# The filters disclosure: find it in the view hierarchy and tap its centre. If the dump does not
# name it, fall back to where the row sits under the title on this screen size.
adb shell am force-stop "$PKG"
adb shell run-as "$PKG" sh -c "echo offers > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview offers >/dev/null
sleep 5
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
BOUNDS=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep 'Filters and sorting' \
  | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
if [ -n "$BOUNDS" ]; then
  X1=$(echo "$BOUNDS" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$BOUNDS" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$BOUNDS" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$BOUNDS" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  adb shell input tap $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))
else
  echo "the disclosure was not in the hierarchy dump; tapping where it sits"
  adb shell input tap 540 700
fi
sleep 3
adb exec-out screencap -p > captures/04_offers_filters.png

# One card, close up, so the reward and the cash can be read without squinting at a list.
adb shell am force-stop "$PKG"
adb shell run-as "$PKG" sh -c "echo offers > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview offers >/dev/null
sleep 5
adb shell input swipe 540 1500 540 1100 300 >/dev/null 2>&1 || true
sleep 2
adb exec-out screencap -p > captures/05_offers_card.png

ls -la captures
