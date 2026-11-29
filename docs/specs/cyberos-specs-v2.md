# CyberOS specs v2 (real API). Supersedes names in v1. Base: feature/tests-hardening (PR #4) unless noted. Draft PRs only, no merge.

Real API (verified from branch feature/tests-hardening):
- ArticleAnalyzer.analyze(title, body): AnalysisResult(summary, techniques, contentType, topics, confidence). Techniques max 6, topics max 4, confidence capped 0.97. Summary = first 28 body words, or title if body empty.
- HackerOneCollector.parseHacktivity(json): List<BugBountyReport>, sorted by reward desc; highValue(reports, threshold); trending(reports, take) sorted by publishedAt desc.
- ResearchDigest.buildDaily(items: List<Pair<String, AnalysisResult>>): String.
- Models: ContentType, Severity (LOW..CRITICAL, NONE), ReportSource, AnalysisResult, BugBountyReport (id,title,url,source,vulnerabilityType,severity,reward?,programName,excerpt,publishedAt,techniquesUsed).

## Branch 1b: feature/ai-hardening-fixes (decision: DO fix, small and safe)
Turn the 3 documented-gap tests into real behavior tests. Change tests and code together.
1. parseHacktivity: malformed JSON or non-object root returns emptyList (catch JSONException). A bad node inside the array is skipped, others kept. Tests: malformedJson_returnsEmpty, emptyString_returnsEmpty, badNode_skippedOthersKept.
2. Duplicates: dedupe by id, keep the first occurrence (stable). Tests: duplicateIds_keptOnce, differentIds_allKept. Generated ids "h1-<i>" never collide with real ids.
3. ResearchDigest.buildDaily: add optional param maxItems: Int = 20 (default keeps old callers compiling). Keep caller order (do NOT reorder: callers choose order; avoids silent behavior change). Truncate to maxItems and append "...and N more" line. Tests: overMax_truncatedWithMoreLine, underMax_unchanged, empty_sameMessage.
4. Severity ordering: add helper in collector, bySeverityThenReward(reports) CRITICAL>HIGH>MEDIUM>LOW>NONE, then reward desc. Test it. Do not change parseHacktivity's default sort.
Acceptance: all 18 + 3 old tests still pass (updated expectations for the 3 gap tests), +10 new minimum. Report kotlinc/JUnit run counts; say Gradle unverified.

## Branch 2: feature/offline-search
New pure-Kotlin com.cyberos.search.SearchIndex (no Android types). Use real note/library model names from the checkout for the Doc adapter; the index itself takes Doc(id, title, body, tags: List<String>, folder: String).
Rules: lowercase, tokenize on non letter/digit (Arabic letters kept), AND across terms, score = title 3 + tag 2 + body 1 per term hit, ties by title. Filters `tag:x`, `folder:y`. Exact title match for [[wiki link]] text first.
Tests (12): singleTerm_titleAndBody; multiTerm_requiresAll; titleRanksAboveBody; tagFilter; folderFilter; arabicTerm; noMatch_empty; blankQuery_empty; updateDoc_replacesTokens; removeDoc; wikiTitle_exactFirst; perf_5000docs_under50ms (loose bound 500ms to avoid flaky CI).
Phone check: airplane mode, search "idor", results appear.

## Branch 3: feature/bb-report-export
Pure com.cyberos.report.ReportMarkdownBuilder.build(finding): String. Use the app's real finding model (adapt). Sections omitted when blank, never the text "null". Numbered steps. Escape markdown specials in the title. AI-sourced text under "Hypothesis (unverified)" unless user-verified flag. Redact lines matching Authorization: Bearer, api_key=, password= into [REDACTED]. Filename slug(title)-yyyyMMdd.md, max 80 chars, Arabic kept or transliterated safely.
Tests (9): allFields_golden; missingSections_noNull; steps_numbered; titleEscaped; aiUnverified_hypothesisHeading; aiVerified_normalHeading; slug_symbols; slug_longTitle_80; redaction_bearerAndKey.
UI/phone: export + share sheet via FileProvider (no storage permission).

## Branch 4: feature/ai-guardrails
Pure GuardrailFilter.apply(text, userVerified: Boolean): Result(text, needsVerification). Rewrites assertions like "confirmed vulnerability", "is vulnerable", "exploit works" (EN) and Egyptian/MSA equivalents (list lives in one constant) to "Possible: ..." when not userVerified. Hedged text unchanged. Idempotent.
Tests (9): confirmedRewritten; hedgedUnchanged; verifiedAllowsConfirmed; arabicPhrasesCaught; mixedParagraphsOnlyOffendingRewritten; empty_noCrash; caseInsensitive; idempotent; copilotWrapper_alwaysHasBanner.
First step for the lead: locate where Tutor/BB Copilot output is produced and wire the filter at that single point.

## Verification rule for every PR
kotlinc+JUnit counts, plus Gradle result if a runner exists; otherwise label "Gradle unverified". No UI claim without screenshot.
