# Sync & Local Library (2026-12-27)

Branch `muse/cyberos-sync-upload-20261227`, base daily-reading `9404c37`.
Home → **Sync & Library**. No new dependencies, no paid cloud, no token.

## What was implemented

### 1. GitHub / source sync — incremental, cached, offline
- **Per-source cache state** (`data/SourceSync.kt`, `source_sync.json`):
  ETag, Last-Modified, SHA-256 checksum of the last processed body,
  cache version, last attempt/success/change, item count, last error,
  consecutive failures.
- **Conditional requests**: `ResearchFetcher` sends `If-None-Match` /
  `If-Modified-Since` only when the validators were recorded for the exact
  same URL and cache version. A `304`, or a `200` whose SHA-256 matches the
  cached checksum, **skips parsing and merging entirely**.
- **Changed body**: parsed and merged through the existing deduper, so only
  genuinely new items are added; the new checksum/validators replace the old.
- **Failure keeps cache**: offline / HTTP error / empty / oversized (>10 MB)
  body / unparseable feed leaves cached research items untouched and records
  the error per source instead of swallowing it. A non-empty body that
  parses to zero items does **not** update the checksum, so the next sync
  retries instead of caching a broken feed as "seen".
- **Honest success clock**: `ResearchState`/`ResearchSyncWorker` only mark
  sync success when at least one source answered; an all-failed offline run
  no longer resets the stale timer (worker retries).
- **UI**: sync summary (new / changed / unchanged-cached / failed of N),
  per-source cache detail with checksum prefix and error, manual
  "Sync sources now". Background 6h `ResearchSyncWorker` uses the same path.

### 2. Self-update check (GitHub Releases)
- `data/SelfUpdate.kt` queries the public
  `api.github.com/repos/Tawffik/My-app-/releases/latest` (no token),
  compares versions numerically (`v1.2.0` > `1.1.1`), and validates the APK
  asset: name ends `.apk`, download URL must be under this repo's own
  `releases/download/`, size 1 byte–500 MB, and the GitHub `sha256:` asset
  digest must be well-formed when present (malformed digest = asset rejected).
- **No silent install**: the screen shows version/size/SHA-256 prefix and
  opens the release page; the owner confirms the install himself.
- Last check is cached (with ETag) and shown labelled as cached when
  offline; the cached copy is re-validated with the same rules on read.
- `verifyChecksum(bytes, sha256)` is implemented and unit-tested for the
  day an in-app download is added; today the APK is downloaded by the
  browser/GitHub, so the app does not claim to have verified it.

### 3. Local video / course import
- **Picker**: system document picker (`OpenMultipleDocuments`, SAF) for
  `video/*`, `audio/*`, PDF, text/markdown, EPUB. Persisted read permission
  is taken per URI; **files are referenced, never copied or uploaded** —
  metadata + progress only, in app-private `local_library.json`.
- **Metadata**: display name → cleaned title, kind, MIME, size, duration
  (`MediaMetadataRetriever`), optional course name applied at import,
  added/last-played timestamps. Re-importing the same URI refreshes metadata
  and keeps progress instead of duplicating.
- **Validation** (`LocalLibraryLogic.validate`): only `content://` picker
  URIs (no raw `file://` paths, no `http://` URLs); display name must be a
  plain file name (no `/`, `\`, `..`, control chars); extension allowlist
  (mp4/mkv/webm/mov/m4v/3gp/avi, mp3/m4a/aac/ogg/wav/flac/opus,
  pdf/md/txt/epub) must agree with the reported MIME type, so a renamed
  executable is rejected; known sizes are capped per kind
  (video 16 GB, audio 2 GB, document 200 MB), unknown size is allowed;
  library capped at 2,000 entries. Rejections are reported per file.
- **Library + progress/resume**: filters (All/Video/Audio/Docs/In progress),
  in-progress first then untouched then completed; progress bar + percent;
  built-in `VideoView` player (no ExoPlayer dependency) resumes 2 s before
  the saved spot, saves position every 2 s and on close, marks completed at
  ≥95% / last 10 s, "Watch again" restarts; documents open in the owner's
  viewer app. Remove deletes only the library entry, never the file.
- **Backup**: `source_sync.json` and `local_library.json` joined the v3
  backup file set. Library URIs are device-scoped: after restoring on
  another device the entries/progress remain as a record but files must be
  re-picked (permission does not travel).

## Has / needs / missing — vs the bounty workflow

CyberOS is the owner's study + bounty workspace; the estate/hunt system is
separate. This table is about what the **app** has for bounty work, what it
needs next, and what is missing — not a claim that the app hunts.

| Area | Has (evidence in repo) | Needs (next, small) | Missing / gap |
|---|---|---|---|
| Research intake | 36 seeded sources, RSS/Atom/Markdown/link-list, dedupe, categories, Daily Reading queue + resume | Per-source enable/disable UI (store supports toggle, no screen), OPML import | No full-text article cache for offline reading of linked writeups (only metadata/summary cached) |
| Source sync | Incremental ETag/checksum cache, offline-readable items, per-source error state (this change) | Sync-on-open when stale is wired in state but check the call site still fires after IA changes | No delta for curated library assets (bundled JSON updates only with a new APK) |
| Self-update | Release check + version/checksum display + cached offline answer (this change) | Show changelog excerpt from release body | No in-app APK download + checksum verify + install intent (deliberately owner-confirmed via browser today) |
| Local courses | Picker import, metadata, progress/resume, course grouping (this change) | Folder (document-tree) import for a whole course at once; subtitle sidecar files | No playback speed / PiP / background audio (VideoView limits); no transcoding for exotic codecs |
| Bounty workspace | Programs/assets/findings CRUD, checklists, Markdown report, AI review (hypothesis-labelled), finding next-action | Link a finding to a local video timestamp / research item in one tap (research link exists) | No scope import from HackerOne/Bugcrowd APIs, no submission tracking sync with platforms, no payout ledger in-app |
| Radar / system | Hash-checked radar + system snapshots, import, stale/tamper states | Auto-refresh snapshot from GitHub raw with checksum (same pattern as source sync) | Snapshots are manual-import only; no scheduled pull |
| GitHub | Owner-repo triage client (workflows/runs/artifacts, draft PR/issue, never merge) — code only | UI surface for the triage client | Token entry UX for GitHub is not wired to a screen |
| Data safety | Backup v3 export/import with pre-flight validation + rollback; now incl. sync/library metadata | Scheduled auto-backup to a picked folder | Library file permissions do not survive device change (re-pick required) |
| AI | Tutor/BB Copilot modes, council, chat archive, device key vault | Attach research item / finding context automatically in BB Copilot | No offline/local model; AI needs a key + network |

## Tests
- `SourceSyncTest` (13): SHA-256 vector, conditional-header scoping,
  304/unchanged/changed/error/empty/oversize decisions, failure preserves
  checksum, codec round-trip + corrupt/future-version handling, staleness,
  version compare, release parse accept/reject (foreign URL, malformed
  digest, oversize, no APK), checksum verify, tampered cache rejection.
- `LocalLibraryTest` (9): accept video/audio/doc, path-traversal and
  non-content URI rejection, executable/MIME-mismatch rejection, per-kind
  size caps, progress/resume/finished rules, sort order, codec round-trip
  dropping bad entries, formatting/sanitizing.
- `scripts/check_nav_reachability.py`: new overlay reachable.
