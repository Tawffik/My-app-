# CyberOS owner-agent status snapshot - 2026-12-17

Recorded on GitHub so nothing depends on chat messages. Every line below was checked on 2026-12-17 between 19:00 and 22:30 EET, and each one says what checked it. Anything I did not check says so.

## Summary

- **The download page serves a working build.** Not "it is live" - the bytes were fetched and hashed: `CyberOS-v1.1.1.apk`, **6.8 MB, SHA-256 `fad442febf3e3f4a3ef022bb99399a095565b0d96ae16e2800041c48ff9f6019`**, which is the same signed artefact recorded in `cyberos-status-2026-12-01.md` (there: 7,172,635 bytes, same hash). So the file has not drifted in sixteen days and the pinned fingerprint in the worker still describes the file it serves.
- **No new build is possible right now.** `Build CyberOS APK` fails with the job showing **zero steps and no runner assigned**. What that proves is narrow and worth stating exactly: no runner is assigned to any job in any private repository in this account, while public ones get one in the same minutes. What it does not prove is why. See "The build block" below.
- **Nothing was merged, deployed, deleted or published.** 22 branches, every one at the tip the branch audit recorded.

## What builds

Nothing new since v1.1.1. The last green builds in this repository were the 2026-12-01 pair (run #63 on `feature/tests-hardening`, run #64 on `feature/ai-guardrails`), both of which produced signed prereleases. Everything after that has either not been dispatched or died at zero steps.

## What is broken

1. **Private-repository Actions never get a runner.** The evidence, and its limit:

   | repository | visibility | run | runner assigned | steps |
   | --- | --- | --- | --- | --- |
   | My-app- | private | 50033195489 | **none** (`runner_name` empty, 3s) | 0 |
   | bounty-targets | private | 50064322874 | **none** (`runner_name` empty, 3s) | 0 |
   | BugBountyCI | public | 50095356829 | `GitHub Actions 1000008088` | 10 |
   | BugBountyCI | public | 50095356829 | `GitHub Actions 1000008089` | 13 |

   So it is not this repository, not this workflow and not this code: every private repository fails at three seconds with no runner, and public ones are served in the same minutes. It is also not Actions switched off for the repository - `GET /repos/Tawffik/My-app-/actions/permissions` returns `enabled: true, allowed_actions: "all"`.

   **What is not established is why.** The annotation that names the cause lives on the check run, and the credential available here gets `403 Resource not accessible by personal access token` for `commits/38faf04/check-runs` and for `users/Tawffik/settings/billing/actions`. So "spending limit" is the likely explanation and is **not proven**; the proven statement is the table above. Reading the annotation on that run, or the billing page, needs the account holder's eyes or a token with `checks:read`.
2. **Twenty-two unmerged branches**, two fewer than this morning: `phase-d-ai-engine` and `Tawffik-patch-1` were closed because no file in them differed from main, which was the right call and leaves nothing lost. See `docs/BRANCH-DISPOSITIONS-2026-12-17.md`.
3. **A documentation defect, fixed today** in the sibling `cyberos-download` repository: its README told a reader to run `node --test test/`, which on Node 22 dies with `Cannot find module '/…/test'` before running a single case. `npm test` runs the three files the package names and passes 16 of 16. Commit `60a4087`.

## What is left before it is usable as a daily driver

One gate and then an order:

1. **A green build.** That is the only thing that unblocks the rest, and it needs the owner (or a token with `checks:read`) to read the annotation on run 50033195489 and say what it names. Nothing in this repository can substitute for it: there is no JDK, Gradle, Android SDK or signing keystore in the agent environment, so a local build is not a fallback.
2. **Then land, in this order:** `feature/tests-hardening` as one piece (it already carries `GuardrailFilter`, `HackerOneCollector`, `ResearchDigest`, `AiState` and `ReportExport`), or the three small defensive branches `feature/ai-guardrails`, `feature/ai-hardening-fixes`, `feature/bb-report-export` and drop it - not both. Then `feature/search-ui` (which contains `feature/offline-search`; land one, not both), then `feat/radar-screen`, then `scratch/radar-pixels` which screenshots that screen, then one of the three copies of the Arabic RTL tests (`scratch/side-by-side`, `scratch/side-by-side-v2`, `scratch/ux-audit`), then the four dependabot bumps last.

## What was verified, and what was not

Verified today: the served APK's bytes and hash; the absence of an assigned runner on private-repository jobs and its presence on public ones; the home page and the SHA-256 file answering 200; `content-disposition: attachment` on the APK route; the 16 local worker tests; the branch tips and their diffs against main; the CI failures and their zero-step signature.

**Not verified:** the Cloudflare dashboard state of the worker (no account access from here, so "deployed from this repository" cannot be confirmed either way - the worker serves, and that is all this says); the Notion pages; and whether the Android app runs on a device, because no build could be produced to install.
