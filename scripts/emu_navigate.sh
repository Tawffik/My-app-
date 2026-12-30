#!/bin/sh
# Functional smoke on a running emulator: open Home options, assert expected text appears, save screenshots.
# Exit 1 on any missing screen. Needs adb and python3 on the runner.
#
# Labels are the Arabic-default UI strings (LangStore default "ar",
# deep-repair v1.2.0): Brief button is "الملخص", hub options are
# "Target Radar" / "Blogs والروابط" / "المساحات" (Spaces) / "المصادر".
# A fresh install first shows the POST_NOTIFICATIONS permission dialog
# (MainActivity); it must be dismissed or every Home label is hidden
# behind it and Back exits the app (CI run 52730463139).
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
tap_text() { # label-prefix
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
  if tap_text "$1"; then
    sleep 3
    if has_text "$2"; then echo "PASS $1 -> $2"; else echo "FAIL $1: expected text '$2' missing"; FAIL=1; fi
    adb exec-out screencap -p > "shot-$3.png"
    adb shell input keyevent 4; sleep 2
  else
    echo "FAIL $1: option not found on Home"; FAIL=1
    adb exec-out screencap -p > "shot-$3.png"
  fi
}
check_hub() { # hub options live below the fold: swipe once if not visible yet
  if tap_text "$1"; then
    sleep 3
    if has_text "$2"; then echo "PASS $1 -> $2"; else echo "FAIL $1: expected text '$2' missing"; FAIL=1; fi
    adb exec-out screencap -p > "shot-$3.png"
    adb shell input keyevent 4; sleep 2
  else
    adb shell input swipe 500 1500 500 700 300; sleep 1
    check "$1" "$2" "$3"
  fi
}
# Dismiss the notification-permission dialog on fresh install, if present.
if tap_text "Don"; then echo "dismissed notification permission dialog"; sleep 2; fi
# Brief and Bug Bounty were dead screens (overlay branches shadowed by the
# tab branches in CyberOSApp); these two checks are their regression smoke.
check "الملخص" "Daily Brief" brief
check "Bug Bounty" "Findings" bugbounty
check_hub "المساحات" "بحث في المساحات" spaces
check_hub "المصادر" "بحث في المصادر" resources
check_hub "Blogs" "بحث بالعنوان" blogs
check_hub "Target Radar" "Target Radar" radar
exit $FAIL
