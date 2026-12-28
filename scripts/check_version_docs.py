#!/usr/bin/env python3
"""Version-docs freshness gate.

docs/ARCHITECTURE.md states the current build facts (min/target/compile SDK,
versionName, versionCode). Those drifted once already (ARCH said
1.1.1/41 while app/build.gradle.kts said 1.2.0/42), so this check parses
the gradle file -- the source of truth -- and fails if the architecture
doc does not state the same values. Historical mentions elsewhere
(README served APK, dated status docs) are deliberately out of scope:
they describe a released artefact, not the current source build.

Usage: python3 scripts/check_version_docs.py [--root DIR]
Exit 0 = doc matches gradle, 1 = drift named on stdout.
"""
import argparse
import re
import sys
from pathlib import Path

FIELDS = [
    ("minSdk", r"minSdk\s*=\s*(\d+)", r"minSdk (\d+)"),
    ("targetSdk", r"targetSdk\s*=\s*(\d+)", r"targetSdk (\d+)"),
    ("compileSdk", r"compileSdk\s*=\s*(\d+)", r"compileSdk (\d+)"),
    ("versionName", r'versionName\s*=\s*"([^"]+)"', r"versionName ([0-9][0-9A-Za-z.\-]*)"),
    ("versionCode", r"versionCode\s*=\s*(\d+)", r"versionCode (\d+)"),
]


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(Path(__file__).resolve().parent.parent))
    root = Path(ap.parse_args().root)
    gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
    arch = (root / "docs/ARCHITECTURE.md").read_text(encoding="utf-8")
    drift = []
    for name, gradle_re, doc_re in FIELDS:
        g = re.search(gradle_re, gradle)
        d = re.search(doc_re, arch)
        if not g:
            drift.append(f"{name}: not found in app/build.gradle.kts")
        elif not d:
            drift.append(f"{name}: gradle={g.group(1)} but not stated in docs/ARCHITECTURE.md")
        elif g.group(1) != d.group(1):
            drift.append(f"{name}: gradle={g.group(1)} docs/ARCHITECTURE.md={d.group(1)}")
        else:
            print(f"OK {name}={g.group(1)}")
    if drift:
        for line in drift:
            print(f"FAIL {line}")
        return 1
    print("PASS version docs match app/build.gradle.kts")
    return 0


if __name__ == "__main__":
    sys.exit(main())
