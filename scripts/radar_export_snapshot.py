#!/usr/bin/env python3
"""Emit the CyberOS app contract: radar_snapshot.json + radar_manifest.json, plus test fixtures.

Shape is fixed by docs/TARGET_RADAR_CYBEROS_SCREEN.md section 1. Fields the sweep does not
have are null rather than guessed.
"""
import hashlib, json, os, sqlite3, sys
from datetime import datetime, timedelta, timezone

OUT = sys.argv[1] if len(sys.argv) > 1 else "out_full"
APP = os.path.join(OUT, "app")
os.makedirs(APP, exist_ok=True)

queue = json.load(open(os.path.join(OUT, "queue.json")))
db = sqlite3.connect(os.path.join(OUT, "radar.db"))
authz = {r[0]: {"policy_url": r[1], "policy_status": r[2], "safe_harbor": r[3]}
         for r in db.execute("select program_key, policy_url, policy_status, safe_harbor from authz")}

now = datetime.now(timezone.utc).replace(microsecond=0)
targets = []
for q in queue:
    a = authz.get(q["key"], {})
    targets.append({
        "key": q["key"], "platform": q["platform"], "name": q["name"], "url": q["url"],
        "priority": q["priority"], "gate": q["gate"],
        "authz": q["authz"], "dupe": q["dupe"], "fit": q["fit"],
        "size_factor": q["size_factor"], "freshness_h": q["freshness_h"],
        "policy_url": a.get("policy_url"), "policy_status": a.get("policy_status") or q.get("policy_state"),
        "safe_harbor": a.get("safe_harbor"), "policy_text_chars": q.get("policy_text_chars"),
        "policy_sha": q.get("policy_sha"),
        "in_scope": q["in_scope"], "out_scope": q["out_scope"], "carve_outs": q["carve_outs"],
        "conflict_examples": q.get("conflict_examples") or [], "top_class": q.get("top_class"), "n_reports": q.get("n_reports"),
    })
targets.sort(key=lambda t: (-t["priority"], t["key"]))

def counts(ts):
    c = {}
    for t in ts: c[t["gate"]] = c.get(t["gate"], 0) + 1
    return c

def write(name, generated_at, ts):
    snap = {"generated_at": generated_at, "source_ledger_sha256": "n/a-fixture" if name != "radar_snapshot.json" else "",
            "counts": counts(ts), "targets": ts}
    body = json.dumps(snap, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode()
    sha = hashlib.sha256(body).hexdigest()
    if name == "radar_snapshot.json":
        snap["source_ledger_sha256"] = sha
        body = json.dumps(snap, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode()
        sha = hashlib.sha256(body).hexdigest()
    open(os.path.join(APP, name), "wb").write(body)
    return sha, len(body)

sha, size = write("radar_snapshot.json", now.isoformat().replace("+00:00", "Z"), targets)
json.dump({"snapshot": "radar_snapshot.json", "sha256": sha, "bytes": size, "generated_at": now.isoformat(),
           "counts": counts(targets)}, open(os.path.join(APP, "radar_manifest.json"), "w"), indent=1)

stale_at = (now - timedelta(hours=30)).isoformat().replace("+00:00", "Z")
write("fixture_stale.json", stale_at, targets)

tampered = json.loads(json.dumps(targets))
tampered[0]["priority"] = round(tampered[0]["priority"] + 1, 2)
write("fixture_tampered.json", now.isoformat().replace("+00:00", "Z"), tampered)
json.dump({"note": "sha in radar_manifest.json does NOT match this file - parser must reject",
           "sha256_actual": hashlib.sha256(open(os.path.join(APP, "fixture_tampered.json"), "rb").read()).hexdigest()},
          open(os.path.join(APP, "fixture_tampered.sha.json"), "w"), indent=1)

write("fixture_empty.json", now.isoformat().replace("+00:00", "Z"), [])
print(json.dumps({"targets": len(targets), "counts": counts(targets), "sha256": sha, "bytes": size}, indent=1))
