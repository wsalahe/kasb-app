#!/usr/bin/env bash
# The signed-in flows, driven with adb against the real server: a real session, a real offer tap,
# and a real withdrawal request. Nothing here asserts anything; it taps, waits and captures.
#
# QA_TOKEN comes from the environment and is never echoed. If it is empty the script says so and
# stops, rather than quietly capturing the signed-out screens and calling them proof.
set -u

PKG=us.ci.kasb.app
APK=app/build/outputs/apk/debug/app-debug.apk
TOKEN="${QA_TOKEN:-}"
DEVICE="${QA_DEVICE:-qa-app-device-1}"
mkdir -p captures

if [ -z "$TOKEN" ]; then
  echo "QA_TOKEN is empty: no QA_BEARER_TOKEN secret on this repository, so the signed-in flows cannot run."
  exit 0
fi

start() { # $1 = extra args
  adb shell am force-stop "$PKG"
  # The token is a credential: it is passed once, with tracing off, and never printed.
  set +x
  adb shell am start -W -n "$PKG/.MainActivity" --es seed_token "$TOKEN" --es seed_device "$DEVICE" $1 >/dev/null
}

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
}

tap_text() { # $1 = text to find, taps its centre
  dump_ui
  B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -F "$1" \
    | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
  if [ -z "$B" ]; then echo "not on screen: $1"; return 1; fi
  X1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  adb shell input tap $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))
  sleep 2
}

# 1. Signed in with a real session: the dashboard the server fills in.
start ""
sleep 8
adb exec-out screencap -p > captures/10_signed_in_dashboard.png
dump_ui
grep -o 'text="[^"]*"' /tmp/ui.xml 2>/dev/null | head -20 || true

# 2. Open an offer: the list, then the network's own page, then back to the app.
tap_text "Offers" || true
sleep 3
adb exec-out screencap -p > captures/11_offers_signed_in.png
tap_text "Open" || true
sleep 8
adb exec-out screencap -p > captures/12_offer_page.png
adb shell input keyevent 4
sleep 3
adb exec-out screencap -p > captures/13_back_in_app.png

# 3. A withdrawal request, end to end, at the account's own minimum.
start ""
sleep 8
tap_text "Withdraw" || true
sleep 3
adb exec-out screencap -p > captures/14_withdraw_form.png
# The amount field is the first editable box on the screen.
dump_ui
B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -m1 'class="android.widget.EditText"' \
  | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
if [ -n "$B" ]; then
  X1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$B" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  adb shell input tap $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))
  sleep 1
  adb shell input text "15"
  adb shell input keyevent 4
  sleep 1
fi
adb exec-out screencap -p > captures/15_withdraw_amount.png
tap_text "Request payout" || true
sleep 6
adb exec-out screencap -p > captures/16_withdraw_submitted.png
dump_ui
grep -o 'text="[^"]*"' /tmp/ui.xml 2>/dev/null | head -30 || true

ls -la captures
