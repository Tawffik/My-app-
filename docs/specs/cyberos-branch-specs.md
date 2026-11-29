# CyberOS: branch specs and test cases

Repo: Tawffik/My-app- (private). Base for all branches: feature/blogs-links (PR #2 head). Open draft PRs only. No merge to main, no force push, no secrets, nothing published.
Note: file/class paths below are from the README and PR #1 and were not verified against a checkout. The lead must confirm real paths first and adjust names, not scope.

## Global rules
- JVM tests: JUnit 4.13.2 + org.json 20240303 (already in build.gradle.kts). No new dependencies unless a branch says so and the PR explains why.
- Each branch: one PR, draft, body lists commands run and pass counts. Baseline: 166 JVM tests green before starting; must stay green.
- Proof per PR: `./gradlew testDebugUnitTest` summary, `./gradlew lintDebug` result, and for UI work an emulator screenshot + logcat tail.
- Pure logic goes in plain Kotlin classes (no Android types) so it is JVM-testable.

## Branch 1: feature/tests-hardening (start here)
Goal: lock current behavior of critical logic before adding features.
Tests to add (names are suggestions):
ArticleAnalyzer
1. classify_sqlInjectionText_returnsExpectedContentType
2. classify_emptyString_returnsDefaultNotCrash
3. classify_unicodeAndArabicText_doesNotThrow
4. extractTechniques_deduplicatesRepeatedKeywords
5. extractTechniques_caseInsensitive
6. classify_veryLongInput_100kChars_completesUnder1s
HackerOneCollector
7. normalize_validHacktivityJson_mapsAllFields
8. normalize_missingOptionalFields_usesDefaults
9. normalize_malformedJson_returnsEmptyListNotThrow
10. normalize_unknownSeverity_mapsToSafeDefault
11. normalize_duplicateReportIds_keptOnce
ResearchDigest
12. build_noItems_returnsStableEmptyMessage
13. build_orderedBySeverityThenDate
14. build_truncatesToConfiguredMax
Library import (Notion bundle from PR #3)
15. import_338rows_noneDropped (fixture: trimmed copy of bundle, 10 rows incl. a duplicate-marked one)
16. import_duplicateMarkedRows_skippedOrFlagged (match PR #3 behavior)
17. import_missingDate_handled
18. import_missingCategory_putsInUncategorized (PR #3: 246 of 338 have categories)
19. import_brokenLink_notCrash
Acceptance: +19 tests minimum, 185+ total green, no production code change except testability extractions (list them in PR).

## Branch 2: feature/offline-search
Goal: one search box across Notes and Library, works offline.
Spec
- SearchIndex (pure Kotlin): add(doc), query(text) -> ranked list. Tokenize lowercase, split on non-letter/digit (keep Arabic letters), AND semantics across terms, title match weighs 3x body, tag match 2x.
- Supports `tag:xss` and `folder:recon` filters. Supports [[wiki link]] titles as exact title hits.
- Debounce 250 ms in the UI; empty query shows recent items.
Tests
1. query_singleTerm_matchesTitleAndBody
2. query_multiTerm_requiresAll
3. query_titleMatchRanksAboveBodyMatch
4. query_tagFilter_onlyTagged
5. query_folderFilter_onlyFolder
6. query_arabicTerm_matches
7. query_noMatch_returnsEmpty
8. query_emptyString_returnsEmpty (UI layer shows recents)
9. index_updateDoc_replacesOldTokens
10. index_removeDoc_noLongerReturned
11. query_wikiLinkTitle_exactHitFirst
12. perf_5000docs_queryUnder50ms
UI (emulator): type "idor" -> results show; airplane mode on -> same results; screenshot.

## Branch 3: feature/bb-report-export
Goal: export a finding or bounty report as Markdown file / Android share sheet.
Spec
- ReportMarkdownBuilder (pure): title, program, severity, asset, summary, steps to reproduce (numbered), impact, remediation, references. Missing sections omitted, never "null".
- AI-sourced text is wrapped under a "Hypothesis (unverified)" heading unless user marked it verified.
- Filename: slug(title)-yyyyMMdd.md. Share via FileProvider, no storage permission.
- Nothing is sent anywhere automatically.
Tests
1. build_allFields_producesExpectedMarkdown (golden file)
2. build_missingSections_omittedNoNullText
3. build_stepsRenderedAsNumberedList
4. build_markdownSpecialCharsInTitle_escaped
5. build_aiTextUnverified_underHypothesisHeading
6. build_aiTextVerified_underNormalHeading
7. slug_arabicAndSymbols_safeFilename
8. slug_longTitle_cappedAt80
9. build_noSecretsLeak: input containing "Authorization: Bearer abc" is flagged/redacted (redact tokens matching Bearer/api_key patterns)
UI (emulator): export a finding, share sheet opens, saved file opens; screenshot.

## Branch 4: feature/ai-guardrails-tests
Goal: guarantee AI output never states an unverified vulnerability as confirmed.
Spec
- GuardrailFilter (pure): scans AI response text; if it asserts "confirmed vulnerability", "is vulnerable", "exploit works" etc. without a verified flag, rewrites to "Possible: ..." and sets needsVerification=true.
- Tutor and BB Copilot both call it. Verified flag only set by explicit user action.
Tests
1. filter_confirmedClaim_rewrittenAsPossible
2. filter_hedgedText_unchanged
3. filter_userVerifiedFlag_allowsConfirmed
4. filter_arabicConfirmedPhrases_caught
5. filter_mixedParagraphs_onlyOffendingRewritten
6. filter_emptyText_noCrash
7. filter_caseInsensitive
8. copilot_response_alwaysHasVerificationBanner
9. filter_idempotent (apply twice = once)

## Done definition per PR
- Tests listed present and passing, counts in PR body.
- lintDebug no new errors. Secret scan on diff clean. No keystore/.env/local.properties in diff.
- Draft PR targeting feature/blogs-links (not main), not merged.

## Corrections from the project record (apply before starting)
- Workflow file is .github/workflows/build.yml (not android.yml). No gradle wrapper in repo: CI installs Gradle 8.6 explicitly. Use JDK 17, Android SDK 34, Gradle 8.6.
- Baseline counts differ by source: record says 102 -> 133 tests (30 suites, independent rebuild), later 131 with 4 screenshot tests; PR #2 says 166. Lead must run `gradle testDebugUnitTest` on the actual branch head and record the real number as the baseline.
- isReturnDefaultValues=true masks Android API calls in unit tests. Keep new logic free of Android types so it is tested for real.
- NotionCuratedLibrary comes from Tawfik's private vault: test fixtures must be tiny synthetic rows, never the real bundle.
- Record says the repo is public; GitHub shows it private now. Keep private.

## Verification path (recommendation)
Lead can write code but cannot run it (no SDK/emulator, 1 CPU, 1 GB).
Recommended: Tawfik's Redmi 9C for device checks, plus JVM tests wherever the lead can get a runner.
- Redmi 9C: free, no quota, real hardware. Meets minSdk 26. Needs him to install a debug APK (sideload, "install unknown apps" for one file manager) and run a short manual script per branch. Evidence: his screenshots. No USB debugging needed.
- GitHub Actions KVM emulator: automated and repeatable, but Actions already fail on this private repo (suspected quota), costs minutes, and KVM on private runners is unverified. Treat as optional second step, only with his OK.
Manual script per branch (Redmi): install APK, open Daily Brief, run Start today; branch 2 search with airplane mode on; branch 3 export + share a finding; branch 4 ask Tutor a leading question and confirm the "possible/unverified" banner.
Build of the debug APK still needs a runner with SDK 34 (the earlier local rebuild environment or Actions). Release APK is not built until signing is decided.
