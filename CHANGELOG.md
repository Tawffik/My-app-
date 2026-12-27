# Changelog

## Unreleased (branch `muse/cyberos-docs-design-20261227`, 2026-12-27)
- Design tokens: `ui/theme/Tokens.kt` (spacing/radius/reading/contrast),
  semantic warning/info colors, reading-comfort typography (~1.6x body
  leading, zero letter-spacing for Arabic) wired into `CyberTheme`.
  `DesignTokensTest` gates every text pair at WCAG AA (6 tests).
- Docs: Arabic-first index, full architecture/dataflow/screens/stores,
  design system, Arabic user guide, gap analysis vs bounty system /
  Space / sources / library with consumer priorities and the GitHub
  sync + self-update design. Merge-clean vs Daily Reading `9404c37`
  (theme + docs only, no shared files).

## Unreleased (branch `muse/cyberos-sync-upload-20261227`, base daily-reading 9404c37)
- Sync & Library (Home): incremental source sync with ETag/Last-Modified + SHA-256 checksum cache (unchanged feeds skip parsing, failures keep offline cache, per-source error state); GitHub Releases self-update check (version/APK/digest validation, cached offline answer, owner-confirmed install); local video/course library via SAF picker (reference only, no upload/cloud, metadata + type/size/path validation, progress/resume). Docs: `docs/SYNC-AND-LOCAL-LIBRARY.md` incl. has/needs/missing vs bounty workflow. Also fixed a pre-existing compile break in base daily-reading 9404c37: `ResearchState.setReadingTextSize/setReadingLighting` clashed with the property setters (JVM signature) — renamed to `updateReading*` with callers updated.

## Unreleased (branch `feature/blogs-links`, not merged to main)

- Daily Idea Chaining (2026-12-27): synced research/writeups/tips clustered by mechanism × surface and chained 2–3 into ranked, stored, testable hunt hypotheses (consumer cell, falsifier, smallest test, duplicate note) inside Daily Reading; deterministic local engine, auto-refresh daily/on sync, +8 unit tests (`data/IdeaChain.kt`).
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
Newest first. These entries come from this repository's own commit history, collected on 2026-11-29 so the repo can be picked up without the original context. Add new entries at the top as work lands.

## 2026-11-27
- ci: publish CI builds as non-latest prereleases so the signed release stays Latest

## 2026-10-12
- fix(learn): rebuild AI Security topics cleanly so CyberCurriculum compiles
- fix(learn): balance CyberCurriculum.paths parentheses so allPaths compiles
- docs: mention AI & Agent Study Lab learning path
- docs: checklist for AI & Agent Study Lab
- test: cover AI & Agent Study Lab path merge
- feat(learn): add AI & Agent Study Lab path with weekly modules and resources
- feat(learn): expand AI Security with MCP, lab method, and study resources

## 2026-09-09
- Fix writeups UX: show summary, full link, open button; refresh weak curated rows
- Final polish v1.1.0: curated reload, note preview, scope banner, full backup prefs
- Fix FindingEditScreen package order
- Priority features: full backup v3, Start today, finding next-action, note to finding
- UI restructure: clean 5-tab IA + Home hub
- Fix CuratedWriteupLibrary list syntax
- Maintenance: curated writeups merge + Research UX + nav order
- Docs: full share-ready README, features, usage, architecture
- Fix string escapes in CyberOSApp note callbacks
- Notes vault: graph, study mode, unlinked mentions; more curriculum
- Rewrite LearningExtras clean positional TopicData
- Fix LearningExtras topic list syntax
- Notes vault: folders, pins, tags, daily, richer wiki links
- Avoid Info icon; use emoji for resource links
- Fix material icons imports for Learning screens
- TopicScreen: use Icons.Filled.Info (icons-core)
- Fix TopicScreen icon: OpenInNew
- Use allPaths() in quiz, graph, search
- Learning hub: roadmap + access tricks + custom sections
- Expand Research writeups: curated library, aggregators, Tips

## 2026-09-08
- Portfolio polish: docs, AI report review, v1.0.32
- Fix DailyBrief xp type Long

