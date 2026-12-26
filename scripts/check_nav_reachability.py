#!/usr/bin/env python3
"""Regression check: every overlay surface in CyberOSApp must be reachable.

The display chain is a single `when` whose branches are tried in order.
`tab` is always in 0..4, so an unguarded `tab == N` branch shadows every
overlay branch written after it (that is how Brief / Review / Tasks /
Research-detail / Bug Bounty became dead screens: their flags were set,
the bottom bar hid because overlayOpen was true, and Home kept rendering).

Rule enforced here, parsed from the real source (no hardcoded verdict):
  for each overlay branch, either it appears before the first tab branch,
  or every tab branch before it is guarded with `&& !overlayOpen`.
Also: every flag in the `overlayOpen` expression must have a display
branch, and every tab 0..4 must still have a branch.

Exit 0 = all reachable, 1 = dead overlay(s) named on stdout.
"""
import re
import sys
from pathlib import Path

SRC = Path(__file__).resolve().parent.parent / \
    "app/src/main/java/com/cyberos/app/ui/CyberOSApp.kt"


def main() -> int:
    text = SRC.read_text(encoding="utf-8")

    # Flags that make up overlayOpen (the val spanning several lines).
    m = re.search(r"val overlayOpen =(.*?)\n\n", text, re.S)
    if not m:
        print("FAIL: overlayOpen definition not found")
        return 1
    overlay_flags = set(re.findall(r"\b([a-z][A-Za-z]+(?:Open|Id))\b", m.group(1)))

    # Display-chain branches: 20-space indent, `condition ->` at line start.
    # (BackHandler branches sit at 12 spaces; nested whens are deeper.)
    branches = []
    for line in text.splitlines():
        bm = re.match(r"^ {20}(\S.*?)\s->", line)
        if bm:
            branches.append(bm.group(1).strip())
    if not branches:
        print("FAIL: no display branches parsed")
        return 1

    tab_re = re.compile(r"^tab == (\d)( && !overlayOpen)?$")
    tabs_seen = set()
    dead = []
    unguarded_tab_before = False
    branch_flags = set()
    for cond in branches:
        tm = tab_re.match(cond)
        if tm:
            tabs_seen.add(int(tm.group(1)))
            if not tm.group(2):
                unguarded_tab_before = True
            continue
        flag = re.match(r"^([a-z][A-Za-z]+(?:Open|Id))\b", cond)
        if flag:
            branch_flags.add(flag.group(1))
            if unguarded_tab_before:
                dead.append(cond)

    problems = []
    if dead:
        problems.append("dead overlay branches (shadowed by an unguarded "
                        "tab branch): " + ", ".join(dead))
    missing_branch = sorted(overlay_flags - branch_flags)
    if missing_branch:
        problems.append("overlayOpen flags with no display branch: "
                        + ", ".join(missing_branch))
    if tabs_seen != {0, 1, 2, 3, 4}:
        problems.append(f"tab branches missing: {sorted({0,1,2,3,4} - tabs_seen)}")

    print(f"branches={len(branches)} overlay_flags={len(overlay_flags)} "
          f"tabs={sorted(tabs_seen)} dead={len(dead)}")
    if problems:
        for p in problems:
            print("FAIL:", p)
        return 1
    print("OK: every overlay surface is reachable")
    return 0


if __name__ == "__main__":
    sys.exit(main())
