# Changelog

## Unreleased (branch `feature/blogs-links`, not merged to main)
Status: 165 JVM unit tests pass. Nothing has run on a real device or emulator yet (the emulator workflow exists but its first run is unconfirmed).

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
