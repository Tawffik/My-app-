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
# Brief and Bug Bounty were dead screens (overlay branches shadowed by the
# tab branches in CyberOSApp); these two checks are their regression smoke.
check "Brief" "Daily Brief" brief
check "Bug Bounty" "Findings" bugbounty
adb shell input swipe 500 1500 500 700 300; sleep 1
check "Resources" "Search resources" resources
check "Blogs and Links" "Search title" blogs
check "Target Radar" "Radar" radar
exit $FAIL
