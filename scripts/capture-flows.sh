#!/usr/bin/env bash
# The signed-in flows, driven with adb against the real server: the real login screen, a real offer
# tap, and a real withdrawal request. Nothing here asserts anything; it taps, waits and captures.
#
# QA_EMAIL and QA_PASSWORD come from the environment at run time. The password is a throwaway QA
# login that is deleted after these runs; it is never written into this file and never printed.
set -u

PKG=us.ci.kasb.app
EMAIL="${QA_EMAIL:-}"
PASSWORD="${QA_PASSWORD:-}"
mkdir -p captures

if [ -z "$PASSWORD" ] || [ -z "$EMAIL" ]; then
  echo "QA_EMAIL or QA_PASSWORD is empty: no login was supplied for this run, so the signed-in flows cannot run."
  exit 0
fi

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
}

centre() { # $1 = bounds string, echoes "x y"
  X1=$(echo "$1" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1/')
  Y1=$(echo "$1" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\2/')
  X2=$(echo "$1" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\3/')
  Y2=$(echo "$1" | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\4/')
  echo "$(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))"
}

tap_text() { # $1 = exact label to tap, $2 = optional fallback substring
  dump_ui
  # An exact label first: "Sign in" as a button, not the sentence above it that also says it.
  B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -F "text=\"$1\"" \
    | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
  if [ -z "$B" ] && [ -n "${2:-}" ]; then
    B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep -F "$2" \
      | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1)
  fi
  if [ -z "$B" ]; then echo "not on screen: $1"; return 1; fi
  XY=$(centre "$B")
  adb shell input tap $XY
  sleep 2
}

back_to_app() {
  for i in 1 2 3 4 5; do
    FOCUS=$(adb shell dumpsys window 2>/dev/null | grep -m1 -E "mCurrentFocus" || true)
    case "$FOCUS" in
      *"$PKG"*) echo "the app is in front again"; return 0;;
    esac
    echo "back ($i): still not the app"
    adb shell input keyevent 4
    sleep 2
  done
  echo "could not get back to the app"
  return 1
}

tap_field() { # $1 = 1-based index of the editable field
  dump_ui
  B=$(tr '>' '\n' < /tmp/ui.xml 2>/dev/null | grep 'class="android.widget.EditText"' \
    | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | sed -n "${1}p")
  if [ -z "$B" ]; then echo "no field $1 on screen"; return 1; fi
  XY=$(centre "$B")
  adb shell input tap $XY
  sleep 1
}

# The emulator needs a working network for any of this to mean anything.
for i in $(seq 1 20); do
  if adb shell ping -c 1 -W 2 kasb.us.ci >/dev/null 2>&1; then echo "network is up"; break; fi
  echo "waiting for the emulator's network ($i)"; sleep 5
done
adb shell ping -c 1 -W 2 kasb.us.ci >/dev/null 2>&1 || echo "NO NETWORK: the flows below will show the app's offline screens"

# 1. The real login, through the real login screen.
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 6
adb exec-out screencap -p > captures/10_start.png
tap_text "Skip" "Get started" || true
sleep 3
adb exec-out screencap -p > captures/11_login_screen.png
tap_field 1 && adb shell input text "$EMAIL"
tap_field 2 && adb shell input text "$PASSWORD"
adb shell input keyevent 111
sleep 1
adb exec-out screencap -p > captures/12_login_filled.png
tap_text "Sign in" "Log in" || true
sleep 8
adb exec-out screencap -p > captures/13_after_sign_in.png
dump_ui
grep -o 'text="[^"]*"' /tmp/ui.xml 2>/dev/null | head -25 || true

# The Games tile: the site's games page, loaded inside the app on a session the server mints for
# this tap. No browser is involved, so this is the page as the app shows it.
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 8
adb exec-out screencap -p > captures/20_dashboard_signed_in.png
tap_text "Games" || true
sleep 12
adb exec-out screencap -p > captures/21_games_in_app.png
# Back to the dashboard, so the offer step below starts where it expects to.
adb shell input keyevent 4
sleep 3
adb exec-out screencap -p > captures/22_back_on_dashboard.png

# Chrome's first-run screen would hide the network's own page, so ask Chrome to skip it.
adb shell 'echo "chrome --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line' >/dev/null 2>&1 || true
adb shell am set-debug-app --persistent com.android.chrome >/dev/null 2>&1 || true

# 2. Open an offer: the list, then whatever the network page does, then back in the app.
tap_text "Offers" || true
sleep 3
adb exec-out screencap -p > captures/14_offers_signed_in.png
tap_text "Open" || true
sleep 8
adb exec-out screencap -p > captures/15_offer_page.png
# Back until the app itself is in front. One press is not enough when the browser is showing a
# prompt of its own: that press dismisses the prompt, not the browser.
back_to_app
sleep 2
adb exec-out screencap -p > captures/16_back_in_app.png

# 3. A withdrawal request, end to end, at the account's own minimum. A pending request is the
#    proof; nothing is approved or completed here.
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 8
tap_text "Withdraw" || true
sleep 3
adb exec-out screencap -p > captures/17_withdraw_form.png
tap_field 1 && adb shell input text "15"
adb shell input keyevent 111
sleep 1
adb exec-out screencap -p > captures/18_withdraw_amount.png
# The request button sits below the fold on this screen: scroll it into view first.
adb shell input swipe 160 520 160 200 300
sleep 2
adb exec-out screencap -p > captures/18b_withdraw_scrolled.png
tap_text "Request payout" "Request" || true
sleep 8
adb exec-out screencap -p > captures/19_withdraw_submitted.png
dump_ui
grep -o 'text="[^"]*"' /tmp/ui.xml 2>/dev/null | head -30 || true

ls -la captures
