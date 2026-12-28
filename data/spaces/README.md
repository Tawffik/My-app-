# Spaces Sync — Muse Spaces data in GitHub, read by CyberOS

Proof 2026-12-28: Research Lab (ai-business-ideas-and-opportunities)
exported via space actions getboard+getlab -> data/spaces/research-lab.json
(29 opportunities, 30 signals, 470 research items, 7 intersections, 8 slices).
CyberOS reader: app/src/main/java/com/cyberos/app/data/SpacesSync.kt
(org.json, no new deps, cache last good copy offline).

Sync loop: scheduled agent run invokes getboard/getlab, rewrites JSON,
push_sync.py pushes to branch spaces-sync-20261228 via gh api.
Deterministic push = zero tokens; export = one small agent run/day.
If Muse is down: last JSON stays in GitHub, CyberOS keeps reading it.

Rollout order (live-data spaces): Study Hub (progress/lessons),
Writeups (ranked items), Library, CVE Track. Same pattern:
actions export -> data/spaces/<slug>.json -> SpacesSync parser per space.
Static spaces: one-time snapshot only, no cron.
Kill: sync fails 2 cycles -> stop, rethink shape.
