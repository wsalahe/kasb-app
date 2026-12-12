#!/usr/bin/env bash
set -eu
mkdir -p screenshots
adb shell input keyevent KEYCODE_HOME
sleep 1
read -r width height < <(adb shell wm size | tr -d '\r' | tail -1 | awk -F ': ' '{print $2}' | tr x ' ')
adb shell input swipe "$((width/2))" "$((height*9/10))" "$((width/2))" "$((height/5))" 500
sleep 1
adb shell uiautomator dump /sdcard/kasb-launcher.xml
adb pull /sdcard/kasb-launcher.xml /tmp/kasb-launcher.xml
read -r x y < <(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
r=ET.parse('/tmp/kasb-launcher.xml')
for e in r.iter('node'):
    if e.get('text')=='Kasb' or e.get('content-desc')=='Kasb':
        x1,y1,x2,y2=map(int,re.findall(r'\d+',e.get('bounds')))
        print((x1+x2)//2,(y1+y2)//2)
        break
else:
    raise SystemExit('Kasb icon not visible in Android launcher app drawer')
PY
)
adb exec-out screencap -p > screenshots/25_launcher_k_drawer.png
# Long press and drag from the drawer to place a shortcut on the Android home screen.
adb shell input swipe "$x" "$y" "$x" "$y" 950
sleep 1
adb exec-out screencap -p > screenshots/26_launcher_k_longpress.png
