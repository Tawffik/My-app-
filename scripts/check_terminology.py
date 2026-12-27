#!/usr/bin/env python3
"""Terminology + hub-order check (owner rule 2026-12-27).

Technical terms stay English (writeup, tips, tricks, blog, research, radar,
methodology, bug bounty, agentic AI); Arabic is explanation only. This scans
the real UI sources for Arabicized/transliterated technical labels (the list
mirrors Terms.BANNED_ARABICIZED in ui/lang/Terms.kt, which is the source of
truth enforced by TerminologyNavTest) and verifies the CyberOSApp hub
options are built in HubOrder importance order.

Exit 0 = clean, 1 = offenders named on stdout.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UI = ROOT / "app/src/main/java/com/cyberos/app/ui"
TERMS = UI / "lang/Terms.kt"
APP = UI / "CyberOSApp.kt"
HUB_ORDER = UI / "home/HubOrder.kt"


def banned_terms() -> list:
    text = TERMS.read_text(encoding="utf-8")
    block = re.search(r"BANNED_ARABICIZED.*?listOf\((.*?)\n    \)", text, re.S)
    if not block:
        print("FAIL: BANNED_ARABICIZED not found in Terms.kt")
        sys.exit(1)
    # String literals only; comments in the block carry no quotes.
    return re.findall(r'"([^"]+)"', block.group(1))


def main() -> int:
    banned = banned_terms()
    offenders = []
    for path in sorted(UI.rglob("*.kt")):
        if path == TERMS:
            continue
        text = path.read_text(encoding="utf-8")
        for term in banned:
            if term in text:
                offenders.append(f"{path.relative_to(ROOT)}: {term}")
    if offenders:
        print("FAIL Arabicized technical labels in UI strings:")
        print("\n".join(offenders))
        return 1

    order_block = re.search(r"ORDER[^=]*=\s*listOf\(([^)]*)\)",
                            HUB_ORDER.read_text(encoding="utf-8"))
    if not order_block:
        print("FAIL: HubOrder.ORDER not found")
        return 1
    expected = re.findall(r'"([^"]+)"', order_block.group(1))

    app = APP.read_text(encoding="utf-8")
    start = app.find("hubOptions = HubOrder.sort(")
    end = app.find("onOpenBrief", start)
    if start < 0 or end < 0:
        print("FAIL: hubOptions is not built via HubOrder.sort in CyberOSApp")
        return 1
    built = re.findall(r'HubOption\("([^"]+)"', app[start:end])
    if built != expected:
        print(f"FAIL hub order built={built} expected importance order={expected}")
        return 1

    print(f"OK terminology clean ({len(banned)} banned labels absent from UI), "
          f"hub order {' > '.join(expected)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
