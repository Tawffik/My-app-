# Changelog

## Unreleased (branch `feature/blogs-links`, not merged to main)
Status: 171 JVM unit tests pass. Nothing has run on a real device or emulator yet (the emulator workflow exists but its first run is unconfirmed).

- Emulator smoke now navigates Resources, Blogs and Links and Target Radar and asserts text (`scripts/emu_navigate.sh`); first emulator run passed (monkey 300 events, 0 crashes) after fixing a workflow bug.
- Docs: FEATURES.md lists the new Home options.
- Notion export merge (2026-11-29): Blogs and Links 312 -> 339 (28 new URLs, merged by normalized URL, one empty-URL row dropped; blog/link kind inferred from host/path, an assumption); Resources 158 -> 170 (12 new; 6 dead/unreachable skipped; entries without an exact HTTP code show 2xx). Unit tests (166) caught one dropped row, fixed.
- Resources hub: 25 links in 6 sections, each with source, HTTP status and check date (`assets/resources.json`, `data/Resources.kt`, `ui/links/ResourcesScreen.kt`).
- Blogs and Links ranked by Notion tier, own posts, recency and summary, with a visible "Why" line (`BlogsLinksRank`).
- Emulator smoke workflow `.github/workflows/emulator-smoke.yml` (debug APK, Android 34 emulator, monkey 300 events, fails on FATAL EXCEPTION or ANR).
- Target Radar screen with sha-pinned fixtures; fixed a crash in the empty and tampered states.
- GitHub client and triage: owner repos only, drafts only, never merge/PUT/DELETE/PATCH.
- Blogs and Links: 312 entries read from the Notion Writeups Library (read-only copy).

## How to build and test
`gradle --offline :app:testDebugUnitTest -x lint` (JDK 17, Android SDK 34). Results: `app/build/test-results/testDebugUnitTest/`.
Render checks (Paparazzi) live on branch `scratch/radar-pixels`.

## Next
GitHub Actions/Findings UI, token entry via the on-device vault, Projects dashboard, app-wide lint pass, first device run.

## Decisions
- No Notion or GitHub credential in code. Token only from the on-device vault.
- The app never selects or starts a target; Radar is a queue of authorized targets only.
- Blog vs link split is derived from the URL host (an assumption, not Notion data).
- Ranking weights are a judgment call, not measured.

## 2026-11-29 SECURITY.md
- Added SECURITY.md with rules and checklist status.

## 2026-11-29 Actions pinning
- Workflows pinned to commit SHAs (tag kept as comment). Dependabot for actions and gradle. build.yml keeps contents: write (release upload); review whether that can be narrowed to the release job.

## 2026-11-29 library snapshot
- Added data/library/notion_writeups_export.json (337 deduped writeups, vuln types + tip_category, published dates where known, read flags), notion_resources_export.json (164 resources, 9 sections, live link status) and LIBRARY_SNAPSHOT.md (taxonomy: 18 tip categories, 4 new: AI/LLM, Cloud, Business Logic, Supply Chain).
- Verified against the app asset: 0 URLs missing (2 URL-less rows in the export skipped).
- Preventive .gitignore: signing files (jks, keystore, signing.properties), apk/aab, IDE and build output.
- 2026-11-29: data/library/STATUS.md and data/library/CHANGELOG.md from the Notion library bundle (exports and snapshot were already identical).
- 2026-11-29: refreshed data/library/notion_writeups_export.json (13 broken writeup slugs fixed, 12 dates filled; from the Notion agent).
