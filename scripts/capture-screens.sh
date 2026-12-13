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

# The learn hub is the site's own page inside the app now, so this capture is the real thing: the
# page loads on its public URL, with no session and nothing minted.
learn_shot() { # $1 = preview marker, $2 = output file
  adb shell am force-stop "$PKG"
  adb shell run-as "$PKG" sh -c "echo $1 > files/preview" >/dev/null 2>&1 || true
  adb shell am start -W -n "$PKG/.MainActivity" --es preview "$1" >/dev/null
  sleep 14
  adb exec-out screencap -p > "captures/$2.png"
}
learn_shot gift 42_gift

# How long a section takes to show something: cold (first open after install) and warm (the same
# section again, on the WebView kept alive). The app logs KasbPerf around each step.
perf_tap() { # $1 = label to tap, $2 = note
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
  B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -F "text=\"$1\"" \
    | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
  if [ -z "$B" ]; then echo "perf: not on screen: $1"; return 1; fi
  X1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  echo "=== perf $2"
  adb logcat -c
  adb shell input tap $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))
  sleep 12
  adb logcat -d -s KasbPerf KasbEmbed | tail -8 || true
  adb shell screencap -p /sdcard/perf.png >/dev/null 2>&1 || true
  adb pull /sdcard/perf.png "/tmp/perf_${2// /_}.png" >/dev/null 2>&1 || true
  adb shell input keyevent 4
  sleep 3
}
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell run-as "$PKG" sh -c "echo dashboard > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview dashboard >/dev/null
sleep 6
perf_tap "Games" "games cold"
perf_tap "Games" "games warm"
perf_tap "Surveys" "surveys cold"
perf_tap "Surveys" "surveys warm"
# Learn loads without a session, so its paint can be timed where the two lists cannot.
adb shell run-as "$PKG" sh -c "echo dashboard > files/preview" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" --es preview dashboard >/dev/null
sleep 5
# The Learn button sits under the tiles, so it has to be scrolled into view before it can be found.
SIZE=$(adb shell wm size | tr -d '\r' | awk -F'[: ]+' '{print $3}')
W=${SIZE%x*}; H=${SIZE#*x}
adb shell input swipe $((W/2)) $((H*8/10)) $((W/2)) $((H*3/10)) 400 >/dev/null 2>&1 || true
sleep 2
perf_tap "Learn" "learn cold"
adb shell input swipe $((W/2)) $((H*8/10)) $((W/2)) $((H*3/10)) 400 >/dev/null 2>&1 || true
sleep 2
perf_tap "Learn" "learn warm"

# The invite link: the app takes the token from the intent and keeps it, with nothing to type.
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c
echo "am says:"
adb shell am start -W -a android.intent.action.VIEW -d "kasb://ref?t=probetoken123" -p "$PKG" 2>&1 | tail -4 || true
sleep 6
adb logcat -d -s KasbRef | tail -4 || true
echo "token after the link:"
echo "prefs read:"
adb shell run-as "$PKG" ls -l shared_prefs 2>&1 | tr -d '\r' | tail -3
# The pattern is matched here, not on the device: a pattern sent through adb shell gets split
# by the device shell, which turned the earlier probe into a redirection error.
adb shell run-as "$PKG" cat shared_prefs/kasb.xml 2>/dev/null | tr -d '\r' > /tmp/kasb_prefs.xml
echo "prefs file bytes: $(wc -c < /tmp/kasb_prefs.xml)"
TOKEN=$(grep -o 'name="referral_token">[^<]*' /tmp/kasb_prefs.xml | sed 's/.*>//')
echo "token after the link: ${TOKEN:-none stored}"
echo "second case, the https form:"
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c
adb shell am start -W -a android.intent.action.VIEW -d "https://kasb.us.ci/ref/probetoken456" -p "$PKG" 2>&1 | tail -4 || true
sleep 6
adb logcat -d -s KasbRef | tail -4 || true
# The pattern is matched here, not on the device: a pattern sent through adb shell gets
# split by the device shell. And the size is printed, so an empty read cannot pass as
# "nothing stored".
adb shell run-as "$PKG" cat shared_prefs/kasb.xml 2>/dev/null | tr -d '\r' > /tmp/kasb_prefs2.xml
echo "prefs file bytes (https case): $(wc -c < /tmp/kasb_prefs2.xml)"
TOKEN3=$(grep -o 'name="referral_token">[^<]*' /tmp/kasb_prefs2.xml | sed 's/.*>//')
echo "token after the https link: ${TOKEN3:-none stored}"
adb shell am force-stop "$PKG"
sleep 2
adb shell run-as "$PKG" cat shared_prefs/kasb.xml 2>/dev/null | tr -d '\r' > /tmp/kasb_prefs3.xml
echo "prefs file bytes (after force-stop): $(wc -c < /tmp/kasb_prefs3.xml)"
TOKEN2=$(grep -o 'name="referral_token">[^<]*' /tmp/kasb_prefs3.xml | sed 's/.*>//')
echo "token after a force-stop: ${TOKEN2:-none stored}"
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
learn_shot learnar 40_learn_ar
learn_shot termsar 44_terms_ar
learn_shot privacyar 45_privacy_ar
learn_shot learn 41_learn_en
adb logcat -c
adb shell am force-stop "$PKG"
sleep 2
adb shell am start -W -n "$PKG/.MainActivity" --es preview learn >/dev/null
sleep 14
adb logcat -d -s KasbPerf KasbEmbed | tail -8 || true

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

# Google sign-in comes back as an App Link. Two things are worth proving on a device without a
# Google account: Android hands the link to the app rather than the browser, and the code reaches
# the exchange and comes back with the site's own answer. A made-up code is enough for both; the
# site answers code_invalid, which is the point.
echo "=== google callback"
adb logcat -c
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
GCODE=$(openssl rand -hex 24)
echo "code length: ${#GCODE}"
echo "app link verification state:"
adb shell pm get-app-links "$PKG" 2>/dev/null | head -6 | tr -d '\r' || true
# -p on purpose: a debug-signed build can never pass App Links verification (its certificate is
# made fresh on every runner, so it is not in assetlinks.json). This proves the filter matches the
# path and the code is parsed; verified routing is only provable with the release build.
adb shell am start -W -a android.intent.action.VIEW -d "https://kasb.us.ci/app/google?code=$GCODE" -p "$PKG" >/tmp/am_google.txt 2>&1 || true
tail -5 /tmp/am_google.txt || true
sleep 8
echo "what is on screen:"
adb shell dumpsys activity activities 2>/dev/null | grep -m1 -iE "ResumedActivity|topResumedActivity" | tr -d '\r' || true
echo "what the app made of the link:"
adb logcat -d -s KasbGoogle | tail -5 || true

# The Google entry point: the login screen has to hand the browser a start URL that carries a
# PKCE challenge, and the verifier has to be waiting for the callback. No account needed for that.
echo "=== google start"
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" --es preview login >/dev/null 2>&1 || true
sleep 5
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui.xml /tmp/ui_google.xml >/dev/null 2>&1 || true
GB=$(tr '>' '\n' < /tmp/ui_google.xml 2>/dev/null | grep -F 'Continue with Google' \
  | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
if [ -n "$GB" ]; then
  GX=$(echo "$GB" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  GY=$(echo "$GB" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  GX2=$(echo "$GB" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  GY2=$(echo "$GB" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  adb shell input tap $(( (GX + GX2) / 2 )) $(( (GY + GY2) / 2 ))
  sleep 8
  echo "what the app asked for:"
  adb logcat -d -s KasbGoogle | tail -4 || true
  echo "what is on screen:"
  adb shell dumpsys activity activities 2>/dev/null | grep -m1 -iE "ResumedActivity|topResumedActivity" | tr -d '\r' || true
  adb shell screencap -p /sdcard/gstart.png >/dev/null 2>&1 || true
  adb pull /sdcard/gstart.png /tmp/42_google_start.png >/dev/null 2>&1 || true
  adb shell input keyevent 4
else
  echo "google button not on screen"
fi
