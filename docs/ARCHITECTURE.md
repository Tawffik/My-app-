# CyberOS — المعمارية (Architecture)

آخر تحديث: 2026-12-27، من قراءة الكود على `main` (`f3b28f3`).
الحجم: 116 ملف Kotlin في `app/src/main` (~15.2k سطر) + 43 ملف unit tests.
Single-module Android app (`:app`)، Kotlin + Jetpack Compose + Material 3،
minSdk 26 / targetSdk 34 / compileSdk 34، versionName 1.2.0 (versionCode 42).
الأرقام دي من `app/build.gradle.kts` وبيحرسها `scripts/check_version_docs.py`.

## الفكرة في سطر

حلقة يومية واحدة: **Learn → Note → Review → Research → Apply → Report**.
كل البيانات على الجهاز (offline-first)، والـ AI اختياري بمفتاح المستخدم،
وكل مخرجات الـ AI فرضيات (hypothesis) مش حقائق مؤكدة.

## طبقات الكود (packages)

| Package | المسؤولية |
|---|---|
| `com.cyberos.app` | `MainActivity` — نقطة الدخول الوحيدة |
| `ui/` | Compose UI بالفيتشر: `home, brief, learning, research, notes, bugbounty, ai, radar, system, tasks, quiz, review, focus, challenge, search, links, methodology, settings, lang, theme` |
| `ui/CyberOSApp.kt` | الـ composition root: بيبني كل الـ stores والـ states ويدير التنقّل (navigation) |
| `data/` | persistence + research pipeline + AI client + bug bounty models + backup + snapshots |
| `learning/` | curriculum (`CyberCurriculum`, `LearningExtras*`)، custom paths، progress/XP، quiz |
| `flashcards/` | card store + SM-2-style scheduling |
| `methodology/` | منهجيات صيد قابلة للتحرير + templates |
| `challenges/` | تحديات عملية |
| `github/` | GitHub API client مقيّد (owner repos، drafts only) + triage |
| `com.cyberos.ai` | تحليل مقالات: `ArticleAnalyzer`, `GuardrailFilter`, `ResearchDigest`, `HackerOneCollector` |
| `com.cyberos.search` | `SearchIndex` — فهرس بحث offline |
| `com.cyberos.report` | `ReportExport` — تصدير تقارير Markdown |

مفيش DI framework ومفيش Room: الـ wiring يدوي في `CyberOSApp` بـ `remember {}`،
والتخزين JSON files + SharedPreferences (انظر جدول الـ stores تحت).
ده اختيار مقصود لحجم التطبيق: dependencies قليلة (OkHttp, coroutines,
WorkManager, androidx.browser, Compose BOM 2024.04.01) وسطح هجوم صغير.

## التنقّل (Navigation) والشاشات (Screens)

مفيش Navigation Component: التنقّل state machine صريحة في `CyberOSApp.kt`.

- **Bottom bar (5 tabs)** — بتظهر بس لما مفيش overlay مفتوح:
  `Home · Learn · Research · Notes · AI`
- **Overlays** — كل شاشة تانية boolean/id state (`briefOpen`, `bbOpen`,
  `researchOpenId`, `editingId`…) وبتتعرض في `when {}` واحدة مرتّبة:
  أول branch صح هي اللي على الشاشة. Tab branches محروسة بـ `!overlayOpen`
  عشان ما تحجبش الـ overlays (كان bug حقيقي؛ بيحرسه `scripts/check_nav_reachability.py`).
- **Back** — `BackHandler` بيقفل الـ overlay الظاهر بس، بنفس ترتيب العرض.
- كل الـ navigation state بـ `rememberSaveable` فبيعدّي rotation/process death.

| الشاشة | بتفتح من | بتقرأ من |
|---|---|---|
| Home | tab 0 | progress, cards due, tasks, findings count, research pulse (72h) |
| Daily Brief / Start Today | Home | cards due, next topic, open findings, recent writeups, AI-security pulse |
| Learn / Topic / Knowledge Graph | tab 1 | curriculum + custom paths + progress |
| Quiz / Challenge / Focus | Home (Practice) | quiz state, progress |
| Review (flashcards) | Home / Brief | card store (SM-2) |
| Research / Research Detail | tab 2 | research items + sources |
| Notes / Note Edit / Notes Graph | tab 3 (+ FAB) | notes vault, wiki-links |
| AI Chat / Council / CardGen | tab 4 | AI state, chat archive, notes (MiniRAG) |
| Bug Bounty / Program / Assets / Finding / Checklists | Home | bb stores |
| Tasks / Projects | Home | task/project stores |
| Methodologies | Home | methodology store |
| Search (global) | Home | notes, tasks, projects, methodologies, topics |
| Blogs & Links / Resources | Home → More | assets JSON (curated library) |
| Target Radar | Home → More | `radar/` snapshot (sha-pinned) |
| System | Home → More | `system/` snapshot (sha-pinned) |
| Settings / AI Settings | Home / AI | lang, backup, vault, AI settings |
| Share Receiver | Android Share sheet | نص/رابط مشترك → note/research |

## تدفق البيانات (Dataflow)

```
مصادر خارجية                    على الجهاز                          الشاشات
─────────────                    ──────────                          ───────
RSS/Atom feeds ─┐
Markdown lists ─┼─ ResearchFetcher ─ categorize/dedupe ─ research_items.json ─ Research, Brief, Home pulse
Link lists ─────┘        ▲                                        │
ResearchSyncWorker (~6h, WorkManager)                             ├─ Add Finding ─ bb_findings.json
Curated seed (assets) ───┘                                        └─ note/card generation
Notion library snapshot (data/library/*.json) ─ assets ─ Blogs&Links, Resources
Radar/System snapshot (ملف يختاره المستخدم) ─ SnapshotImport ─ sha256 pin ─ Radar, System
AI provider (https, مفتاح المستخدم) ─ AiClient ─ AiState/Council ─ AI tab (hypothesis only)
GitHub API (token من الـ vault) ─ github/GitHubApi ─ drafts/issues بس، مفيش merge
```

قواعد التدفق:

1. **الكتابة محلية أولًا**: أي تعديل بيروح للـ store على الجهاز فورًا؛
   الشبكة للقراءة (feeds) أو لطلب صريح من المستخدم (AI chat, GitHub draft).
2. **المحتوى الخارجي data مش instructions**: الـ feeds والروابط بتتعرض
   وبتتحلّل، عمرها ما بتتنفّذ كأوامر (انظر `RagSanitizer`, `GuardrailFilter`).
3. **Snapshot ما يتعرضش لو الـ hash اتغيّر**: Radar/System بيتحققوا من
   sha256 pin قبل العرض؛ mismatch = TAMPERED ومفيش rendering.
4. **الأسرار ما بتخرجش**: API keys في AndroidKeyStore vault، و`Redactor`
   بينضّف أي نص قبل ما يروح للـ AI أو يتصدّر.

## الـ Stores (persistence)

JSON في `filesDir` (private storage) إلا ما ذُكر. مفيش قاعدة بيانات.

| الملف / prefs | الـ store | المحتوى |
|---|---|---|
| `notes.json` | `NoteStore` | notes vault |
| `research_items.json` | `ResearchItemStore` | عناصر الأبحاث |
| `research_sources.json` | `ResearchSourceStore` | مصادر الـ feeds (seed + merge بالـ URL) |
| `bb_programs.json` / `bb_findings.json` / `bb_assets.json` | `BugBounty*Store` | برامج، findings، assets |
| `bb_checklists` (prefs) | `ChecklistProgressStore` | تقدّم checklists |
| `flashcards.json` | `FlashcardStore` | بطاقات + جدولة SM-2 |
| `methodologies.json` | `MethodologyStore` | منهجيات |
| `progress.json` | `ProgressStore` | XP, streak, topics مكتملة |
| `custom_learning_paths.json` | `CustomPathStore` | مسارات المستخدم |
| `tasks.json` / `projects.json` | `TaskStore` / `ProjectStore` | مهام ومشاريع |
| `chats.json` / `council.json` | `ChatArchiveStore` / `CouncilStore` | أرشيف محادثات AI |
| `radar/radar_snapshot.json` + manifest | `RadarRepository` | أهداف مرصودة (sha-pinned) |
| `system/system_snapshot.json` + manifest | `SystemRepository` | حالة السيستم (sha-pinned) |
| `cyberos_vault` (prefs، مشفّر) | `ApiKeyVault` | API keys — AES-256-GCM، مفتاح في AndroidKeyStore |
| `cyberos_ai` (prefs) | `AiSettingsStore` | base URL + model (مش المفتاح) |
| `cyberos_prefs` (prefs) | `LangStore` | اللغة en/ar |
| `research_sync` (prefs) | `ResearchSyncPrefs` | آخر sync ناجح + عدد المضاف |
| `assets/blogs_links.json`, `assets/resources.json` | repositories | مكتبة curated جاهزة مع التطبيق |

**Backup**: `data/Backup.kt` بيصدّر/يستورد كل الـ JSON stores + checklist
prefs في ملف واحد، مع `validate()` قبل الاستيراد (ملف غلط ما يدمّرش بيانات).
الـ vault مش في الـ backup أبدًا. Android auto-backup مقفول
(`allowBackup=false` + backup/data-extraction rules بتستبعد كل حاجة).

## Research pipeline

1. **Seed/merge**: `ResearchSourceStore.ensureSeeded()` بيزرع ~20 مصدر افتراضي
   (PortSwigger, OWASP, CISA, Medium bug-bounty tags, writeup lists على GitHub,
   Intigriti, YesWeHack, AI-security blogs…) ويدمج أي مصدر curated ناقص بالـ URL
   من غير ما يمسّ تعديلات المستخدم.
2. **Fetch**: `ResearchFetcher` بيجيب RSS/Atom وMarkdown writeup lists وlink lists.
3. **Process**: `ResearchCategorizer` (تصنيف + vuln type) → `ResearchDeduplicator`.
4. **Curated seed**: writeups منتقاة بتظهر حتى قبل أول sync ناجح.
5. **Sync**: `ResearchSyncWorker` (WorkManager، ~كل 6 ساعات) + إشعارات
   (`CyberNotifications`)، وحالة staleness واضحة في الواجهة.
6. **Daily Reading** (branch `muse/cyberos-daily-reading-20261227`، `9404c37`،
   merged 2026-12-27): ranked study queue مع resume/progress
   وخيارات قراءة فوق نفس الـ items.
7. Incremental cache (`SourceSync.kt`): conditional GET + SHA-256 checksum; 304/unchanged skips parsing, failures keep cache + per-source error.

## Sync & local library

- `SelfUpdate.kt`: GitHub Releases check, APK/digest validation, no silent install.
- `LocalLibrary.kt` + `ui/library/SyncLibraryScreen.kt`: SAF local video/course import by reference, validation, progress/resume. Detail: [SYNC-AND-LOCAL-LIBRARY.md](SYNC-AND-LOCAL-LIBRARY.md).

## AI boundary

- المفتاح ملك المستخدم، في الـ vault، وبيتبعت بس للـ base URL اللي هو كاتبه
  ولازم `https://` (`AiClient` بيرفض غير كده).
- الأوضاع (`data/Agents.kt`): Chat, Teacher, Socratic, Researcher,
  AI Security Tutor, BB Copilot, Council (analyst/critic/synth),
  Card Generator, Challenge Evaluator.
- `MiniRag` بيجيب سياق من نوتس المستخدم بس، بعد `RagSanitizer` + `Redactor`.
- كل المخرجات متوسّمة hypothesis؛ مفيش "confirmed vulnerability" من موديل.
- التطبيق كله بيشتغل من غير مفتاح: learning, notes, research, bounty.

## الأمان (Security)

- Cleartext مقفول (`usesCleartextTraffic=false` + network security config
  system trust anchors بس).
- الأسرار: vault مشفّر، مفيش secrets في الريبو/اللوجز، backup بيستبعد الـ vault.
- GitHub client: token من الـ vault بيروح لـ `api.github.com` بس،
  وsigned artifact URLs بتتجاب **من غير** الـ token؛ العمليات drafts/issues
  بس — مفيش merge ولا PUT/DELETE/PATCH (انظر `github/GitHubApi.kt`).
- Snapshots: sha256 pin قبل العرض؛ الـ pin بيثبت إن الملف ما اتغيّرش من
  وقت الاستيراد، مش بيثبت مين كتبه — الفرق مكتوب في الكود والواجهة.
- Share receiver: نص مشترك بيتحلّل (`ShareTextParser`) وبيتحفظ كمحتوى،
  مش بيتنفّذ.
- Release build: minify + shrink resources. تفاصيل أكتر في `../SECURITY.md`.

## البناء والاختبار (Build & test)

```bash
./gradlew testDebugUnitTest   # pure-logic unit tests (JUnit 4)
./gradlew assembleDebug       # بيعتمد على testDebugUnitTest (gate مقصود)
```

- Gradle wrapper 8.6 موجود في الريبو؛ JDK 17 + Android SDK 34.
- `assembleDebug` مربوط بـ `testDebugUnitTest` عمدًا: الـ workflow الوحيد
  اللي بيشغّل التيستات هو اللي بينشر Release، فمن غير الربط ده التيستات
  عمرها ما بتتنفّذ في CI.
- CI: `.github/workflows/build.yml` (manual dispatch: tests + APK + Release)
  و`emulator-smoke.yml` (manual: emulator navigation + monkey).
  الاتنين manual لأن الريبو private والـ runners مش متاحة على كل push —
  السبب موثّق جوه ملفات الـ workflow نفسها.
- التيستات pure logic: parsers, filters, codecs, ranking, contrast/tokens —
  من غير device. أي منطق جديد يتحط في ملف pure ويتغطّى بتيست.

## قرارات معمارية (وليه)

| القرار | البديل المرفوض | السبب |
|---|---|---|
| JSON files بدل Room | Room/SQLite | حجم بيانات صغير، backup/تصدير تافه، صفر migrations |
| State machine يدوية بدل Navigation Component | androidx.navigation | شاشات overlay كتير، والترتيب الصريح قابل للفحص بـ script |
| مفيش DI framework | Hilt/Koin | composition root واحد كفاية، dependencies أقل |
| AI بمفتاح المستخدم | backend وسيط | صفر تكلفة تشغيل، الأسرار ما بتسيبش الجهاز |
| Snapshot import يدوي بـ hash pin | sync تلقائي من GitHub | لسه ما اتبناش — انظر GAP-ANALYSIS (GitHub sync) |
| Dark-only theme | light+dark | قراءة ليلية أساسية؛ light theme في الـ gaps |

## اقرأ بعد كده

- [DESIGN-SYSTEM.md](DESIGN-SYSTEM.md) — tokens والقراءة المريحة
- [GAP-ANALYSIS.md](GAP-ANALYSIS.md) — الناقص والأولويات
- [USER-GUIDE-AR.md](USER-GUIDE-AR.md) — الاستخدام اليومي
