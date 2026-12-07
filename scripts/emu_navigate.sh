#!/bin/sh
# Functional smoke on a running emulator: open Home options, assert expected text appears, save screenshots.
# Exit 1 on any missing screen. Needs adb and python3 on the runner.
set -u
FAIL=0
dump() {
  # uiautomator dump is flaky on API 34 emulators ("null root node"): retry with errors
  # visible, and only accept a pull that yields a non-empty hierarchy file.
  i=1
  while [ "$i" -le 4 ]; do
    rm -f u.xml
    adb shell uiautomator dump /sdcard/u.xml
    adb pull /sdcard/u.xml u.xml >/dev/null
    if [ -s u.xml ] && grep -q 'hierarchy' u.xml; then
      return 0
    fi
    echo "uiautomator dump attempt $i failed; retrying in 3s"
    sleep 3
    i=$((i+1))
  done
  echo "uiautomator dump failed after 4 attempts"
  return 1
}
tap_text() { # label
  dump || return 1
  XY=$(python3 - "$1" <<'PY'
import sys,re
x=open('u.xml',encoding='utf-8',errors='ignore').read()
for m in re.finditer(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x):
    if m.group(1).startswith(sys.argv[1]):
        a,b,c,d=map(int,m.groups()[1:]); print((a+c)//2,(b+d)//2); break
PY
)
  [ -n "$XY" ] && adb shell input tap $XY
  [ -n "$XY" ]
}
has_text() { dump && grep -q "$1" u.xml; }
check() { # option expected shotname
  if tap_text "$1"; then sleep 3; if has_text "$2"; then echo "PASS $1 -> $2"; else echo "FAIL $1: expected text '$2' missing"; FAIL=1; fi; else echo "FAIL $1: option not found on Home"; FAIL=1; fi
  adb exec-out screencap -p > "shot-$3.png"
  adb shell input keyevent 4; sleep 2
}
adb shell input swipe 500 1500 500 700 300; sleep 1
check "Resources" "Search resources" resources
check "Blogs and Links" "Search title" blogs
check "Target Radar" "Radar" radar

# --- radar chain proof (branch-only; not for main) ------------------------------------------
# Drop the agent's real snapshot (Tawffik/radar-data cyberos/) where the app reads it, then open
# Target Radar and scroll to the item that also sits in the board data (board.json queue Q4).
adb shell "run-as com.cyberos.app mkdir -p files/radar"
adb push proof/radar_snapshot.json /data/local/tmp/radar_snapshot.json >/dev/null
adb push proof/radar_manifest.json /data/local/tmp/radar_manifest.json >/dev/null
adb shell "run-as com.cyberos.app cp /data/local/tmp/radar_snapshot.json files/radar/radar_snapshot.json"
adb shell "run-as com.cyberos.app cp /data/local/tmp/radar_manifest.json files/radar/radar_manifest.json"
echo "seeded:"; adb shell "run-as com.cyberos.app ls -l files/radar"
adb shell input swipe 500 1500 500 700 300; sleep 1
if tap_text "Target Radar"; then sleep 4; else echo "FAIL radar: option not on Home"; FAIL=1; fi
adb exec-out screencap -p > shot-radar-proof-open.png
tap_text "All" || echo "WARN radar: All chip not found"
sleep 3
found=0; i=0
while [ $i -lt 30 ]; do
  if has_text "Electroneum"; then found=1; break; fi
  adb shell input swipe 540 1600 540 700 250; sleep 1; i=$((i+1))
done
adb exec-out screencap -p > shot-radar-proof-item.png
dump && cp u.xml ui-radar-proof.xml
grep -o 'text="[^"]*Electroneum[^"]*"' u.xml | head -3
grep -o 'text="[^"]*ready[^"]*"' u.xml | head -2
if [ $found -eq 1 ]; then echo "PASS radar item Electroneum visible after $i swipes"; else echo "FAIL radar item not visible after $i swipes"; FAIL=1; fi
adb shell input keyevent 4

exit $FAIL
