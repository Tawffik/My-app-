# Branch dispositions, 2026-12-17

Measure: `git cherry origin/main origin/<branch>` counts commits whose patch is not already on main.
Second measure: `git diff --name-only origin/main...origin/<branch>`; a branch whose diff is empty
leaves nothing to land however many commits it carries.

24 branches. 2 carry no change at all. 21 carry real unlanded work. 4 are dependabot bumps.

## The reason nothing here was landed today

This is an Android app (Kotlin, Gradle). Landing a branch here means the app still compiles and its
unit tests still pass, and neither can be shown: this machine has Java 11, no Gradle and no Android
SDK, and the repository's own CI cannot run either - see below. Merging Kotlin that nobody compiled
would be exactly the plausible-but-wrong action this sweep exists to prevent.

## CI cannot prove anything in this repository

`Build CyberOS APK` failed at main tip 12f98263 on 2026-12-11, and again on a fresh dispatch today
(run 50015596669, 2026-12-17T08:59). Both jobs failed with **zero steps** in about two seconds: the
job never started a step, so this is not a compile error being reported.

The same account runs the public repository BugBountyCI green in the same minute (run 50014434327,
08:52, jobs with 7, 10 and 13 steps). Every private repository checked fails the same way:

| repository | visibility | run | jobs | steps |
|---|---|---|---|---|
| BugBountyCI | public | 50014434327 | 3 | 7, 10, 13 |
| My-app- | private | 50015596669 | 1 | 0 |
| bounty-targets | private | 49980164427 | 1 | 0 |
| zero-track-harness | private | 50015521081 | 1 | 0 |

Public runs; private do not. That is the signature of private-repository Actions minutes being
exhausted or a spending limit of zero, not of broken code. Until it is fixed, no private repository
in this estate can prove a change through CI, and every red in one has to be read as unproven rather
than failed.

## Rows

| branch | tip | unlanded | decision | why |
|---|---|---|---|---|
| `phase-d-ai-engine` | ae84375d44 | 41 | close | no file differs from main, so its 41 unlanded commit(s) leave no change to land |
| `Tawffik-patch-1` | f370a2eba1 | 12 | close | no file differs from main, so its 12 unlanded commit(s) leave no change to land |
| `feat/radar-screen` | fc04eef44a | 9 | hold | 5 file(s) absent from main: .github/workflows/radar-branch-check.yml, app/src/main/java/com/cyberos/app/data/RadarModels.kt |
| `scratch/release-signing` | ccf0669d19 | 9 | hold | 11 file(s) absent from main: app/src/test/java/com/cyberos/app/BackupEdgeCaseTest.kt, app/src/test/java/com/cyberos/app/CoreFlowInteractionTest.kt |
| `scratch/functional-tests` | 3e9e9d5848 | 8 | hold | 11 file(s) absent from main: app/src/test/java/com/cyberos/app/BackupEdgeCaseTest.kt, app/src/test/java/com/cyberos/app/CoreFlowInteractionTest.kt |
| `feature/tests-hardening` | 1af76d8f48 | 6 | hold | 6 file(s) absent from main: app/src/main/java/com/cyberos/ai/GuardrailFilter.kt, app/src/main/java/com/cyberos/report/ReportExport.kt |
| `scratch/side-by-side-v2` | 3d9c81e91b | 5 | hold | 6 file(s) absent from main: app/src/test/java/com/cyberos/app/FullScreenArabicPaparazziTest.kt, app/src/test/java/com/cyberos/app/UxFixArabicPaparazziTest.kt |
| `feature/search-ui` | 6043aa6f7d | 4 | hold | 8 file(s) absent from main: app/src/main/java/com/cyberos/search/SearchController.kt, app/src/main/java/com/cyberos/search/SearchIndex.kt |
| `radar-proof` | 29035c4777 | 4 | hold | 2 file(s) absent from main: proof/radar_manifest.json, proof/radar_snapshot.json |
| `scratch/ux-audit` | 5502983cf7 | 4 | hold | 6 file(s) absent from main: app/src/test/java/com/cyberos/app/FullScreenArabicPaparazziTest.kt, app/src/test/java/com/cyberos/app/UxFixArabicPaparazziTest.kt |
| `scratch/interaction` | d3d3b9d5fa | 3 | hold | 2 file(s) absent from main: app/src/test/java/com/cyberos/app/CoreFlowInteractionTest.kt, app/src/test/java/com/cyberos/app/RuntimeInteractionTest.kt |
| `feature/ai-guardrails` | 55e15ad573 | 2 | hold | 2 file(s) absent from main: app/src/main/java/com/cyberos/ai/GuardrailFilter.kt, app/src/test/java/com/cyberos/ai/GuardrailFilterTest.kt |
| `feature/ai-hardening-fixes` | 52d682e70b | 2 | hold | 2 of 4 files touched on main since 2026-11-29 |
| `scratch/pixel-verification` | 939ad7896a | 2 | hold | 3 file(s) absent from main: app/src/test/java/com/cyberos/app/MarkdownPreviewPaparazziTest.kt, app/src/test/snapshots/images/com.cyberos.app_MarkdownPreviewPaparazziTest_markdownPreview_renders_arabic_rtl_mixed_content.png |
| `dependabot/github_actions/actions/upload-artifact-7.0.2` | cf22f9f1e5 | 1 | hold | 0 of 2 files touched on main since 2026-12-03 |
| `dependabot/gradle/com.squareup.okhttp3-okhttp-5.5.1` | 73e1e7e8cf | 1 | hold | 0 of 1 files touched on main since 2026-12-03 |
| `dependabot/gradle/org.jetbrains.kotlinx-kotlinx-coroutines-android-1.11.0` | 4581f0fed6 | 1 | hold | 0 of 1 files touched on main since 2026-12-03 |
| `dependabot/gradle/org.json-json-20260814` | 876195a2f9 | 1 | hold | 0 of 1 files touched on main since 2026-12-03 |
| `feature/bb-report-export` | 247a12e18d | 1 | hold | 2 file(s) absent from main: app/src/main/java/com/cyberos/report/ReportExport.kt, app/src/test/java/com/cyberos/report/ReportExportTest.kt |
| `feature/offline-search` | 62c35ee8ef | 1 | hold | 2 file(s) absent from main: app/src/main/java/com/cyberos/search/SearchIndex.kt, app/src/test/java/com/cyberos/search/SearchIndexTest.kt |
| `scratch/pixel-batch1` | 6311fc9046 | 1 | hold | 7 file(s) absent from main: app/src/test/java/com/cyberos/app/Batch1SurfacesPaparazziTest.kt, app/src/test/java/com/cyberos/app/MarkdownPreviewPaparazziTest.kt |
| `scratch/radar-pixels` | 755411a7cd | 1 | hold | 7 file(s) absent from main: app/src/test/java/com/cyberos/app/RadarPaparazziTest.kt, app/src/test/snapshots/images/com.cyberos.app_RadarPaparazziTest_blogs_links.png |
| `scratch/side-by-side` | c67fa1db1d | 1 | hold | 0 of 2 files touched on main since 2026-11-26 |

## What unblocks the held rows

1. Restore private-repository Actions (minutes or a spending limit), then re-dispatch `Build CyberOS APK`
   and fix whatever it actually reports. A green build is the gate for every row above.
2. Once the build is green, land in this order: `feat/radar-screen`, `feature/tests-hardening`,
   `feature/search-ui`, `feature/ai-guardrails`, `feature/ai-hardening-fixes`, `feature/offline-search`,
   `feature/bb-report-export`, then the `scratch/*` branches, which are test-only and lowest risk.
3. The four dependabot branches are single bumps and go last, after the build is green.
