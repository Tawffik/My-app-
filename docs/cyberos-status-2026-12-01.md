# CyberOS owner-agent status snapshot — 2026-12-01

Recorded on GitHub so nothing depends on chat messages. Verified directly on GitHub/Cloudflare at ~03:00 EET unless marked otherwise.

## Summary
- No work from 2026-11-29/30 is lost. Everything lives on GitHub branches/PRs/releases, Notion (3 pages), and Drive (signing folder).
- GitHub Actions had been blocked by account billing ("recent account payments have failed or your spending limit needs to be increased"). Recovered ~02:45 EET 2026-12-01; ping run 46211548738 re-ran green.
- First real CI gate for the PR stack passed:
  - Run #63 on feature/tests-hardening (463e73d): Success 5m57s. testDebugUnitTest + assembleDebug green. Prerelease v1.0.63, APK sha256 3ba2d440e6272984e85da6c2e5f77ae33549709826c085533053be37ad92089d (10.3 MB).
  - Run #64 on feature/ai-guardrails (55e15ad): Success 4m11s. Full open stack builds green. Prerelease v1.0.64, APK sha256 eb2d7c050c1f7193ead096984b8285dd6f532b16564e0272486e0a63ba12b9cb (10.3 MB).
  - Both prereleases are private, created by build.yml's own Publish Release step; tags point at main's HEAD (c712893) while the assets were built from the dispatched branches. v1.0.64 covers #2+#4+#5+#6+#7+#8 (not #3's data refresh).
- Nothing merged, deployed, published publicly, or deleted. All merges/deploys await the owner's explicit go.

## Inventory (where everything lives)
### My-app- (private) — 21 branches
- PR branches: feature/blogs-links (#2), feature/library-refresh-2026-11-29 (#3), feature/tests-hardening (#4), feature/ai-hardening-fixes (#5, draft), feature/offline-search (#6, draft), feature/bb-report-export (#7, draft), feature/ai-guardrails (#8, draft). PR #1 closed.
- Non-PR branches: feature/search-ui (37 ahead of main; 2026-11-30 commits: SearchController + SearchScreen Compose UI, 7 JVM tests, compileDebugKotlin passes, not run on device; 2026-11-29: offline SearchIndex + 12 tests, Notion seed cleanup, characterization tests), feature/report-standard and feature/bounty-integration (2026-11-26: MarkdownLite parser, note preview, curated research import), 9 scratch/* branches (older device/emulator test work, 9-18 ahead), phase-d-ai-engine (Sep 2026, stale).
- Releases: signed v1.1.1 (current user-facing build, sha256 fad442febf3e3f4a3ef022bb99399a095565b0d96ae16e2800041c48ff9f6019, 7,172,635 bytes) + automated prereleases up to v1.0.64.

### cyberos-download (private) — 6 branches
- security-hardening = PR #1, config-and-tests-2026-11-29 = PR #2, feat/verified-download = PR #4, security-docs-1-1 = PR #3 (closed), security-docs-1 (0 ahead, redundant).

### Live services (checked 2026-12-01 ~02:45 EET)
- Download page: https://cyberos-download.tawfiksoleman77.workers.dev/ (200, Arabic page).
- APK mirror: https://furniture-os.alwaysdata.net/cyberos-dl/CyberOS-v1.1.1.apk serves bytes (used because anonymous fetches of private GitHub releases 404).

### Notion + Drive
- Notion: "CyberOS App & Download Stack", status page "CyberOS Android app (bug bounty notes app)", Resources Hub.
- Drive: folder "CyberOS release signing (private)" with cyberos-release.jks + two md snapshots.
- The previous owner agent's local sandbox is gone; the identical v1.1.1 APK remains downloadable from GitHub Releases. Nothing lost.

## PR reviews (each diff read in full)
App (suggested merge order):
- #2 blogs-links→main: 60 files, mostly Notion export data + Actions SHA pinning. Clean; secret scan clean.
- #3 library-refresh→blogs-links: data only (3 files). Clean.
- #4 tests-hardening→blogs-links: 4 test files + strip of the "— undefined" artifact in NotionCuratedLibrary.kt. Clean; CI run #63 built it green.
- #5 ai-hardening-fixes, #6 offline-search (SearchIndex), #7 bb-report-export (ReportExport), #8 ai-guardrails: drafts stacked on tests-hardening; all match their bodies, clean, test-covered. Run #64 covers their combined build.
Worker:
- #1 security-hardening→main: security headers on every response, real 404/405/502, smoke test 5/5, wrangler.toml. Clean. NOT deployed (Cloudflare unchanged).
- #2 config-and-tests→main: config/tests/docs only; worker.js byte-identical to main. Clean.
- #4 verified-download→config-and-tests: SHA-256 verification of the APK before serving (both sources), 20 MB cap, 7 tests. Clean. NOT deployed.
Suggested worker merge order: #1 → #2 → #4 (#1 and #4 both touch worker.js).

## APK for on-device testing
- Use v1.0.64 (full stack): https://github.com/Tawffik/My-app-/releases/tag/v1.0.64 — CyberOS-v1.0.apk, sha256 eb2d7c050c1f7193ead096984b8285dd6f532b16564e0272486e0a63ba12b9cb.
- Debug build, signed with the debug key, not the release key. To install on the Redmi: back up from app settings → uninstall v1.1.1 → install → restore (same flow as the v1.1.1 release notes). AI keys need re-entry.
- Download from the Releases page on the phone itself; the repo is private and the owner has access.

## Pending owner decisions
1. Approve merges (order above).
2. Deploy worker changes to Cloudflare (wrangler deploy); PRs #1 and #4 change live behavior only after deploy.
3. On-device test of v1.0.64 on the Redmi (outstanding since Nov 26).
4. The Notion status page claims "public release approved earlier"; no trace of that approval exists in the owner's channels, so it is treated as NOT approved. Any public promotion needs an explicit go.

— Recorded by the CyberOS owner task agent.
