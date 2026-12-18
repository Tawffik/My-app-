# Branch dispositions, 2026-12-18

Every unmerged branch in `Tawffik/My-app-`, what is in it, and what happened to it. Decided against
`main` at 9fc9e96 (before the tests-hardening merge in the same day's commit). "Landed" means its
content is on main now; "superseded" means main already does the same job another way, and the
branch carries nothing main needs.

| Branch | What it adds | Decision | Why |
| --- | --- | --- | --- |
| `feature/tests-hardening` | `GuardrailFilter`, `SearchIndex`, `ReportExport`, HackerOne collector and ResearchDigest hardening, with their tests | **Landed** | It is the superset of `feature/ai-guardrails`, `feature/ai-hardening-fixes`, `feature/offline-search` and `feature/bb-report-export`. Its `ReportExport.kt` conflicted with the one already on main, which is a superset (it also writes HTML and plain text); main's file was kept and the branch's test was kept, so the helper is covered either way. |
| `feature/ai-guardrails` | `GuardrailFilter.kt` + `AiState` change + test | Superseded | Identical content inside `feature/tests-hardening`. |
| `feature/ai-hardening-fixes` | `HackerOneCollector`, `ResearchDigest` and their tests | Superseded | Same changes inside `feature/tests-hardening`. |
| `feature/offline-search` | `SearchIndex.kt` + test | Superseded | Same file inside `feature/tests-hardening`. |
| `feature/bb-report-export` | `ReportExport.kt` + test | Superseded | Main's `ReportExport` is a superset (Markdown, HTML, plain text); the test came in with tests-hardening. |
| `feature/search-ui` | A second search stack in `com.cyberos.search` (`SearchScreen`, `SearchController`, `SearchIndex`) plus specs | Superseded | Main already has a wired search screen in `com.cyberos.app.ui.search` with `GlobalSearch`; landing a second one would give the app two searches. The specs under `docs/specs/` are the only unique content, and they describe a screen that main already implements differently. |
| `feat/radar-screen` | A second radar stack (`RadarModels`, `RadarRepository`, `RadarScreen` in different files) plus a branch workflow | Superseded | Main has had the radar screen since 29 November (`RadarSnapshot.kt` with its own repository and sha pin, `RadarScreen.kt`, wired as a Home tile). The branch is an earlier parallel attempt. |

Nothing was deleted: a superseded branch stays where it is as a record, and deleting it would gain
nothing while losing the comparison.

Left alone deliberately: the `scratch/*` and `dependabot/*` branches. The scratch branches carry
screenshot and experiment commits, the dependabot ones are dependency bumps that need a green build
first.
