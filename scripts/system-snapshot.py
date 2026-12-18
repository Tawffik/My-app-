#!/usr/bin/env python3
"""Write the system snapshot the CyberOS app reads.

The app's System board never runs or probes anything itself: it renders one file that the harness
wrote. This is that writer. It takes the harness's own state file, normalises it, measures each
endpoint instead of trusting a claim about it, and writes the snapshot plus the manifest whose
sha256 the app pins.

State file (any path, JSON):

    {
      "mode": "sandbox",
      "stages": [
        {"id": "radar", "state": "running", "last_run": "2026-12-18T02:00:00Z",
         "summary": "625 targets, 52 ready", "count": 625, "unit": "targets"},
        ...
      ],
      "endpoints": [{"name": "ARTEX", "url": "http://127.0.0.1:8787", "note": "local only"}],
      "notes": "free text"
    }

Stage states the app understands: running, idle, stopped, failed, blocked, unknown.
Anything else is written as "unknown" so the app never shows a status nobody measured.

Usage:
    scripts/system-snapshot.py --state state.json --out-dir snapshot/
    scripts/system-snapshot.py --state state.json --out-dir snapshot/ --no-probe

Writes snapshot/system_snapshot.json and snapshot/system_manifest.json.
Exit code 0 when both files are written, 2 when the state file cannot be used.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

KNOWN_STATES = {"running", "idle", "stopped", "failed", "blocked", "unknown"}
PROBE_TIMEOUT_S = 3.0
MAX_ENDPOINTS = 20


def now_iso() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def probe(url: str) -> bool:
    """A GET that only cares whether something answered. Any HTTP status counts as reachable."""
    try:
        req = urllib.request.Request(url, method="GET", headers={"User-Agent": "cyberos-system-snapshot"})
        with urllib.request.urlopen(req, timeout=PROBE_TIMEOUT_S):
            return True
    except urllib.error.HTTPError:
        return True
    except Exception:
        return False


def safe_url(url: str) -> str:
    url = (url or "").strip()
    if not url:
        return ""
    if not (url.startswith("http://") or url.startswith("https://")):
        return ""
    return url


def normalise(state: dict, do_probe: bool) -> dict:
    stages = []
    seen = set()
    for raw in state.get("stages") or []:
        if not isinstance(raw, dict):
            continue
        sid = str(raw.get("id", "")).strip()
        if not sid or sid in seen:
            continue
        seen.add(sid)
        st = str(raw.get("state", "")).strip().lower()
        stage = {
            "id": sid,
            "state": st if st in KNOWN_STATES else "unknown",
            "summary": str(raw.get("summary", "")).strip(),
            "detail": str(raw.get("detail", "")).strip(),
        }
        if raw.get("last_run"):
            stage["last_run"] = str(raw["last_run"]).strip()
        count = raw.get("count")
        if isinstance(count, int) and count >= 0:
            stage["count"] = count
            stage["unit"] = str(raw.get("unit", "")).strip()
        stages.append(stage)

    endpoints = []
    for raw in (state.get("endpoints") or [])[:MAX_ENDPOINTS]:
        if not isinstance(raw, dict):
            continue
        name = str(raw.get("name", "")).strip()
        if not name:
            continue
        url = safe_url(str(raw.get("url", "")))
        endpoints.append({
            "name": name,
            "url": url,
            "reachable": probe(url) if (do_probe and url) else False,
            "note": str(raw.get("note", "")).strip(),
        })

    return {
        "generated_at": now_iso(),
        "mode": str(state.get("mode", "")).strip(),
        "stages": stages,
        "endpoints": endpoints,
        "notes": str(state.get("notes", "")).strip(),
    }


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description="Write the CyberOS system snapshot and its manifest.")
    ap.add_argument("--state", required=True, help="harness state file (JSON)")
    ap.add_argument("--out-dir", required=True, help="directory to write both files into")
    ap.add_argument("--no-probe", action="store_true", help="do not measure endpoints; mark them unreachable")
    args = ap.parse_args(argv)

    try:
        state = json.loads(Path(args.state).read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001 - the reason is what the operator needs
        print(f"cannot read state file: {exc}", file=sys.stderr)
        return 2
    if not isinstance(state, dict):
        print("state file must be a JSON object", file=sys.stderr)
        return 2

    snapshot = normalise(state, do_probe=not args.no_probe)
    if not snapshot["stages"] and not snapshot["endpoints"]:
        print("state file has no stages and no endpoints; refusing to write an empty snapshot", file=sys.stderr)
        return 2

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    body = json.dumps(snapshot, ensure_ascii=False, indent=2, sort_keys=False).encode("utf-8")
    (out_dir / "system_snapshot.json").write_bytes(body)
    manifest = {
        "sha256": hashlib.sha256(body).hexdigest(),
        "imported_at": now_iso(),
        "source": "scripts/system-snapshot.py",
        "bytes": len(body),
    }
    (out_dir / "system_manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")

    running = sum(1 for s in snapshot["stages"] if s["state"] == "running")
    stopped = sum(1 for s in snapshot["stages"] if s["state"] in ("stopped", "failed", "blocked"))
    print(f"{len(snapshot['stages'])} stages ({running} running, {stopped} stopped or failed), "
          f"{len(snapshot['endpoints'])} endpoints -> {out_dir}/system_snapshot.json")
    print(f"sha256 {manifest['sha256']}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
