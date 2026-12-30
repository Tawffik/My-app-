#!/usr/bin/env python3
"""Refresh CyberOS bundled spaces.json statuses from spaces-sync exports.

Consumer for the Spaces->GitHub JSON sync: reads writeups.json,
research-lab.json and study-hub.json counts, updates matching slug
statuses + generatedAt, validates schema (unique slugs, non-empty
name/group/status; study export schemaVersion/space/counters
cross-checked against its modules/packs payload).
Idempotent; --check exits 1 if stale. No network.
SPACES_SYNC_DIR env overrides the export dir (negative tests).
"""
import json, os, sys, datetime, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSET = ROOT / "app/src/main/assets/spaces.json"
SYNC = pathlib.Path(os.environ.get(
    "SPACES_SYNC_DIR", pathlib.Path.home() / "workspace/spaces-sync/data"))

def load(p):
    with open(p) as f: return json.load(f)

def study_status():
    """Export-derived Study Hub status; counters must agree with payload.

    The export is packs-scoped (provenance/unread in study-hub.json:
    only packs on disk are counted), so the status says so instead of
    claiming a whole-Space total. Raises AssertionError on any schema
    or counter/payload mismatch (tampered or truncated export).
    """
    s = load(SYNC / "study-hub.json")
    assert s.get("schemaVersion") == 1, f"study schemaVersion {s.get('schemaVersion')!r} != 1"
    assert s.get("space") == "study-hub", f"study space {s.get('space')!r} != 'study-hub'"
    c = s.get("counters") or {}
    keys = ("modulesCanonical", "lessonsInPacks", "lessonsReady",
            "lessonsDraftLocked", "ownerProgress", "packsOnDisk",
            "activitiesInPacks", "sourcesInPacks")
    for k in keys:
        assert isinstance(c.get(k), int) and c[k] >= 0, f"study counter {k}={c.get(k)!r}"
    modules, packs = s.get("modules") or [], s.get("packs") or {}
    assert len(modules) == c["modulesCanonical"], "modules len != modulesCanonical"
    assert len(packs) == c["packsOnDisk"], "packs len != packsOnDisk"
    lessons = sum(len(p.get("lessons") or []) for p in packs.values())
    assert lessons == c["lessonsInPacks"], "pack lessons != lessonsInPacks"
    assert c["lessonsReady"] + c["lessonsDraftLocked"] == c["lessonsInPacks"], \
        "ready+draftLocked != lessonsInPacks"
    assert sum(len(p.get("activities") or []) for p in packs.values()) \
        == c["activitiesInPacks"], "pack activities != activitiesInPacks"
    assert sum(len(p.get("sources") or []) for p in packs.values()) \
        == c["sourcesInPacks"], "pack sources != sourcesInPacks"
    exported = s.get("exported_at") or "undated"
    return (f"{c['modulesCanonical']} modules, packs: {c['lessonsInPacks']} lessons "
            f"({c['lessonsReady']} ready, {c['lessonsDraftLocked']} draft-locked), "
            f"progress {c['ownerProgress']}, export {exported}")

def writeups_status():
    """Validated writeups status: count==payload, unique ids, complete =
    hypothesis+falsifier+lessonHuman+lessonSystem all non-empty (the
    spaces lane definition, verified 156/213 on 2026-12-30). Date is the
    export's exported_at, never today (today-dating faked freshness)."""
    w = load(SYNC / "writeups.json")
    items = w.get("items") or []
    assert items, "writeups items empty"
    assert w.get("count") == len(items), \
        f"writeups count {w.get('count')!r} != items {len(items)}"
    ids = [i.get("id") for i in items]
    assert len(set(ids)) == len(ids), "writeups duplicate ids"
    def ne(i, k): return bool(str(i.get(k) or "").strip())
    complete = sum(1 for i in items if all(
        ne(i, k) for k in ("hypothesis", "falsifier",
                           "lessonHuman", "lessonSystem")))
    exported = w.get("exported_at") or "undated"
    return f"{len(items)} items, complete {complete}/{len(items)}, export {exported}"

def desired():
    out = {}
    out["writeups-ideas-tips-and-reports"] = writeups_status()
    r = load(SYNC / "research-lab.json")
    c = r.get("counts") or {}
    if c: out["ai-business-ideas-and-opportunities"] = (
        f"{c.get('research_items','?')} items, signals{c.get('signals','?')}, sales{c.get('sales',0)}")
    out["study-hub"] = study_status()
    return out

def main():
    check = "--check" in sys.argv
    doc = load(ASSET); spaces = doc["spaces"]
    slugs = [s["slug"] for s in spaces]
    assert len(slugs) == len(set(slugs)), "duplicate slugs"
    for s in spaces:
        assert s["name"] and s["group"] and s["status"], f"empty field {s['slug']}"
    want = desired(); stale = []
    for s in spaces:
        if s["slug"] in want and s["status"] != want[s["slug"]]:
            stale.append((s["slug"], s["status"], want[s["slug"]]))
            if not check: s["status"] = want[s["slug"]]
    print(f"spaces={len(spaces)} groups={len({s['group'] for s in spaces})} stale={len(stale)}")
    for slug, old, new in stale: print(f"  {slug}: {old!r} -> {new!r}")
    if check:
        return 1 if stale else 0
    if stale:
        doc["generatedAt"] = str(datetime.date.today())
        ASSET.write_text(json.dumps(doc, indent=1, ensure_ascii=False) + "\n")
        print("updated", ASSET)
    return 0

if __name__ == "__main__":
    sys.exit(main())
