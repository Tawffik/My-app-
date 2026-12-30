package com.cyberos.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.*
import com.cyberos.app.flashcards.*
import com.cyberos.app.learning.*
import com.cyberos.app.methodology.*
import com.cyberos.app.ui.ai.*
import com.cyberos.app.ui.challenge.ChallengeScreen
import com.cyberos.app.ui.focus.FocusScreen
import com.cyberos.app.ui.home.HomeScreen
import com.cyberos.app.ui.lang.Lang
import com.cyberos.app.ui.lang.Terms
import com.cyberos.app.ui.learning.*
import com.cyberos.app.ui.methodology.*
import com.cyberos.app.ui.nav.Destination
import com.cyberos.app.ui.nav.NavStack
import com.cyberos.app.ui.nav.decodeDestination
import com.cyberos.app.ui.nav.encode
import com.cyberos.app.ui.notes.*
import com.cyberos.app.ui.quiz.QuizScreen
import com.cyberos.app.ui.review.ReviewScreen
import com.cyberos.app.ui.search.SearchScreen
import com.cyberos.app.ui.settings.SettingsScreen
import com.cyberos.app.ui.tasks.*
import com.cyberos.app.ui.research.*
import com.cyberos.app.ui.bugbounty.*
import com.cyberos.app.ui.links.BlogsLinksScreen
import com.cyberos.app.ui.links.ResourcesScreen
import com.cyberos.app.ui.radar.RadarScreen
import com.cyberos.app.ui.system.SystemScreen
import com.cyberos.app.ui.library.SyncLibraryScreen
import com.cyberos.app.ui.spaces.SpacesScreen
import com.cyberos.app.ui.home.HubOption
import com.cyberos.app.ui.home.HubOrder
import com.cyberos.app.ui.brief.DailyBriefScreen
import com.cyberos.app.ui.brief.DailyBriefModel
import com.cyberos.app.ui.brief.StartTodayScreen
import com.cyberos.app.ui.theme.CyberTheme

@Composable
fun CyberOSApp() {
    val appCtx = LocalContext.current.applicationContext

    val langStore = remember { LangStore(appCtx).also { Lang.current = it.load() } }
    val container = remember { AppContainer(appCtx) }
    val noteStore = container.noteStore
    val notesState = remember { NotesState(noteStore) }
    val vault = remember { ApiKeyVault(appCtx) }
    val aiSettings = remember { AiSettingsStore(appCtx) }
    val aiClient = remember { AiClient() }
    val aiState = remember { AiState(vault, aiSettings, aiClient) }
    val chatArchiveStore = container.chatArchiveStore
    val chatArchiveState = remember { ChatArchiveState(chatArchiveStore) }
    val councilStore = container.councilStore
    val councilState = remember { CouncilState(vault, aiSettings, aiClient, councilStore) }
    val cardStore = container.cardStore
    val reviewState = remember { ReviewState(cardStore) }
    val methStore = container.methStore
    val methState = remember { MethodologyState(methStore) }
    val progressStore = remember { ProgressStore(appCtx) }
    val progressState = remember { ProgressState(progressStore) }
    val customPathStore = container.customPathStore
    // merge user paths into curriculum
    CyberCurriculum.dynamicPaths = customPathStore.all()
    val taskStore = container.taskStore
    val taskState = remember { TaskState(taskStore) }
    val projectStore = container.projectStore
    val projectState = remember { ProjectState(projectStore) }
    val quizState = remember { QuizState() }
    val researchItemStore = container.researchItemStore
    val researchSourceStore = container.researchSourceStore
    val sourceSyncStore = container.sourceSyncStore
    val localLibraryStore = container.localLibraryStore
    val researchFetcher = remember { ResearchFetcher(researchSourceStore, researchItemStore, sourceSyncStore) }
    val researchState = remember { ResearchState(researchItemStore, researchSourceStore, researchFetcher, appCtx) }
    // One Daily Reading plan shared by Home hero + Daily Brief + Research.
    val dailyPlan = remember(
        researchState.items, researchState.dailyDoneIds, researchState.dailyLastOpenedId
    ) { researchState.dailyPlan(10) }
    // Idea Chains auto-refresh daily / on sync (stored; see IdeaChaining).
    val ideaChains = remember(researchState.items) { researchState.ideaChains() }
    val bbProgramStore = container.bbProgramStore
    val bbFindingStore = container.bbFindingStore
    val bbAssetStore = container.bbAssetStore
    val bugBountyState = remember { BugBountyState(bbProgramStore, bbFindingStore, bbAssetStore) }
    val checklistProgress = remember { ChecklistProgressStore(appCtx) }

    aiState.ragSource = { notesState.notes }

    // AppContainer owns + registers all 15 file-backed stores at creation.
    val storeRegistry = container.registry

    val refreshAll: () -> Unit = {
        // Backup import rewrites files under live stores; reload every
        // cache from disk first or the next persist overwrites the import.
        storeRegistry.reloadAll()
        CyberCurriculum.dynamicPaths = customPathStore.all()
        notesState.reload(); methState.refresh(); progressState.refresh()
        reviewState.start(); taskState.refresh(); projectState.refresh(); chatArchiveState.refresh()
        researchState.reloadFromStore(); bugBountyState.refresh()
    }

    var editingId by rememberSaveable { mutableStateOf(0L) }
    var notesGraphOpen by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var aiMode by rememberSaveable { mutableStateOf(0) }
    var aiSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var openTopicId by rememberSaveable { mutableStateOf("") }
    var methListOpen by rememberSaveable { mutableStateOf(false) }
    var methOpenId by rememberSaveable { mutableStateOf(0L) }
    var graphOpen by rememberSaveable { mutableStateOf(false) }
    var taskEditId by rememberSaveable { mutableStateOf(0L) }
    var projectOpenId by rememberSaveable { mutableStateOf(0L) }
    // NavStack migration, first overlay: Search lives on the stack instead
    // of its own boolean; searchOpen stays as the derived name the display
    // chain, overlayOpen and check_nav_reachability.py already use.
    var navStack by rememberSaveable(
        stateSaver = listSaver(
            save = { stack: NavStack -> stack.items.map { it.encode() } },
            restore = { saved ->
                NavStack(saved.map { decodeDestination(it) }
                    .ifEmpty { listOf(Destination.Home) })
            }
        )
    ) { mutableStateOf(NavStack()) }
    val searchOpen = navStack.current == Destination.Search
    val openSearch: () -> Unit = { navStack = navStack.push(Destination.Search) }
    val closeSearch: () -> Unit = {
        if (navStack.current == Destination.Search) navStack = navStack.pop()
    }
    // Spaces overlay on the same NavStack: list + SpaceDetail(slug).
    val spacesSnapshot = remember { SpacesRepository(appCtx).load() }
    val spacesOpen = navStack.current == Destination.Spaces ||
        navStack.current is Destination.SpaceDetail
    val openSpaces: () -> Unit = { navStack = navStack.push(Destination.Spaces) }
    val closeSpaces: () -> Unit = { if (spacesOpen) navStack = navStack.pop() }
    var focusOpen by rememberSaveable { mutableStateOf(false) }
    var cardGenOpen by rememberSaveable { mutableStateOf(false) }
    var cardGenSource by rememberSaveable { mutableStateOf("") }
    var quizOpen by rememberSaveable { mutableStateOf<String?>(null) }
    var challengeOpen by rememberSaveable { mutableStateOf(false) }
    var researchOpenId by rememberSaveable { mutableStateOf(0L) }
    var bbOpen by rememberSaveable { mutableStateOf(false) }
    var linksOpen by rememberSaveable { mutableStateOf(false) }
    var resourcesOpen by rememberSaveable { mutableStateOf(false) }
    val resources = remember { ResourcesRepository(appCtx).load() }
    var radarOpen by rememberSaveable { mutableStateOf(false) }
    var systemOpen by rememberSaveable { mutableStateOf(false) }
    var libraryOpen by rememberSaveable { mutableStateOf(false) }
    var radarReloadKey by remember { mutableStateOf(0) }
    var systemReloadKey by remember { mutableStateOf(0) }
    val blogsLinks = remember { BlogsLinksRepository(appCtx).load() }
    var bbFindingId by rememberSaveable { mutableStateOf(0L) }
    var bbProgramId by rememberSaveable { mutableStateOf(0L) }
    var bbPrefillTitle by rememberSaveable { mutableStateOf("") }
    var bbPrefillVuln by rememberSaveable { mutableStateOf("") }
    var bbLinkedResearchId by rememberSaveable { mutableStateOf(0L) }
    var bbChecklistOpen by rememberSaveable { mutableStateOf(false) }
    var bbAssetsProgramId by rememberSaveable { mutableStateOf(0L) }
    var briefOpen by rememberSaveable { mutableStateOf(false) }
    var reviewOpen by rememberSaveable { mutableStateOf(false) }
    var tasksOpen by rememberSaveable { mutableStateOf(false) }
    var startTodayOpen by rememberSaveable { mutableStateOf(false) }
    var startTodayStepsCsv by rememberSaveable { mutableStateOf("") }
    var noteTemplateId by rememberSaveable { mutableStateOf("") }

    val overlayOpen = editingId != 0L || notesGraphOpen || openTopicId.isNotEmpty() ||
        methListOpen || methOpenId != 0L || aiSettingsOpen || settingsOpen || graphOpen ||
        taskEditId != 0L || projectOpenId != 0L || searchOpen || focusOpen ||
        cardGenOpen || quizOpen != null || challengeOpen || researchOpenId != 0L || bbOpen || linksOpen || resourcesOpen || radarOpen || systemOpen || libraryOpen || spacesOpen || bbFindingId != 0L || bbProgramId != 0L || bbChecklistOpen || bbAssetsProgramId != 0L || briefOpen || reviewOpen || tasksOpen || startTodayOpen

    // System BACK pops the visible overlay instead of finishing the activity.
    // The order mirrors the display chain below: the first true branch is what
    // is on screen, so one press closes exactly the visible surface.
    BackHandler(enabled = overlayOpen) {
        when {
            editingId != 0L -> { editingId = 0L; noteTemplateId = "" }
            notesGraphOpen -> notesGraphOpen = false
            taskEditId != 0L -> taskEditId = 0L
            openTopicId.isNotEmpty() -> openTopicId = ""
            quizOpen != null -> quizOpen = null
            challengeOpen -> challengeOpen = false
            cardGenOpen -> cardGenOpen = false
            projectOpenId != 0L -> projectOpenId = 0L
            searchOpen -> closeSearch()
            spacesOpen -> closeSpaces()
            focusOpen -> focusOpen = false
            graphOpen -> graphOpen = false
            methOpenId != 0L -> methOpenId = 0L
            methListOpen -> methListOpen = false
            aiSettingsOpen -> aiSettingsOpen = false
            settingsOpen -> settingsOpen = false
            startTodayOpen -> startTodayOpen = false
            resourcesOpen -> resourcesOpen = false
            linksOpen -> linksOpen = false
            radarOpen -> radarOpen = false
            systemOpen -> systemOpen = false
            libraryOpen -> libraryOpen = false
            briefOpen -> briefOpen = false
            reviewOpen -> reviewOpen = false
            tasksOpen -> tasksOpen = false
            researchOpenId != 0L -> researchOpenId = 0L
            bbFindingId != 0L -> {
                bbFindingId = 0L
                bbPrefillTitle = ""
                bbPrefillVuln = ""
                bbLinkedResearchId = 0L
                bbOpen = true
            }
            bbProgramId != 0L -> { bbProgramId = 0L; bbOpen = true }
            bbChecklistOpen -> { bbChecklistOpen = false; bbOpen = true }
            bbAssetsProgramId != 0L -> { bbAssetsProgramId = 0L; bbOpen = true }
            bbOpen -> bbOpen = false
            else -> { }
        }
    }

    LaunchedEffect(Unit) { if (tab !in 0..4) tab = 0 }

    CyberTheme {
      CompositionLocalProvider(
        LocalLayoutDirection provides if (Lang.current == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
      ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                if (!overlayOpen) {
                    // Primary IA: Home · Learn · Research · Notes · AI
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                            label = { Text(Lang.t("Home", "الرئيسية")) }
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                            label = { Text(Lang.t("Learn", "تعلّم")) }
                        )
                        NavigationBarItem(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text(Lang.t(Terms.RESEARCH, Terms.RESEARCH)) }
                        )
                        NavigationBarItem(
                            selected = tab == 3,
                            onClick = { tab = 3 },
                            icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            label = { Text(Lang.t(Terms.NOTES, Terms.NOTES)) }
                        )
                        NavigationBarItem(
                            selected = tab == 4,
                            onClick = { tab = 4 },
                            icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                            label = { Text("AI") }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (!overlayOpen) {
                    when (tab) {
                        3 -> FloatingActionButton(onClick = { editingId = -1L }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                // Tab branches are guarded with !overlayOpen: tab is always
                // 0..4, so an unguarded tab branch would shadow every
                // overlay branch below it (Brief/Review/Tasks/Research
                // detail/Bug Bounty were dead that way). Guarded by
                // scripts/check_nav_reachability.py.
                when {
                    editingId != 0L -> NoteEditScreen(
                        note = when {
                            editingId > 0 -> notesState.get(editingId)
                            noteTemplateId.isNotBlank() -> {
                                val tpl = NoteTemplates.byId(noteTemplateId)
                                if (tpl != null) Note(
                                    id = -1L,
                                    title = tpl.title,
                                    body = tpl.body,
                                    tags = tpl.tags,
                                    createdAt = 0L,
                                    updatedAt = 0L
                                ) else null
                            }
                            else -> null
                        },
                        allNotes = notesState.notes,
                        onOpenNote = { id -> editingId = id },
                        onBack = { editingId = 0L; noteTemplateId = "" },
                        onSave = { t, b, tg, folder, pinned ->
                            notesState.upsert(editingId, t, b, tg, folder, pinned)
                            editingId = 0L
                            noteTemplateId = ""
                        },
                        onAskAi = { t, b ->
                            aiState.pendingQuestion = "حلّل الملاحظة دي أمنيًا وصحّح أي معلومة."
                            aiState.pendingContext = "Title: $t\n\nContent:\n$b"
                            editingId = 0L; aiMode = 0; tab = 4
                        },
                        onGenerateCards = { t, b ->
                            cardGenSource = "Title: $t\n\n$b"; editingId = 0L; cardGenOpen = true
                        },
                        onCreateFinding = { t, b ->
                            bbPrefillTitle = t
                            bbPrefillVuln = "Other"
                            bbLinkedResearchId = 0L
                            editingId = 0L
                            noteTemplateId = ""
                            bbFindingId = -1L
                        },
                        onCreateLinkedNote = { linkTitle ->
                            notesState.upsert(
                                -1L,
                                linkTitle,
                                "## Linked from another note\n\n",
                                listOf("linked"),
                                folder = "Inbox",
                                pinned = false
                            )
                            val created = notesState.notes.firstOrNull {
                                it.title.equals(linkTitle, ignoreCase = true)
                            }
                            if (created != null) editingId = created.id
                        },
                        onDuplicate = {
                            if (editingId > 0) {
                                val nid = notesState.duplicate(editingId)
                                if (nid > 0) editingId = nid
                            }
                        },
                        unlinkedMentions = if (editingId > 0) {
                            val n = notesState.get(editingId)
                            if (n != null) notesState.unlinkedMentions(n.title, n.id) else emptyList()
                        } else emptyList()
                    )
                    notesGraphOpen -> NotesGraphScreen(
                        notes = notesState.notes,
                        onBack = { notesGraphOpen = false },
                        onOpen = { id -> notesGraphOpen = false; editingId = id }
                    )
                    taskEditId != 0L -> TaskEditScreen(
                        task = if (taskEditId > 0) taskState.get(taskEditId) else null,
                        projects = projectState.list,
                        onBack = { taskEditId = 0L },
                        onSave = { t, n, s, p, pid, d -> taskState.upsert(taskEditId, t, n, s, p, pid, d); taskEditId = 0L },
                        onDelete = { id -> taskState.delete(id); taskEditId = 0L }
                    )
                    quizOpen != null -> QuizScreen(state = quizState, progress = progressState, onClose = { quizOpen = null })
                    openTopicId.isNotEmpty() -> TopicScreen(
                        topicId = openTopicId, progress = progressState,
                        onBack = { openTopicId = "" },
                        onAskAi = { q ->
                            aiState.mode = ChatMode.AI_TUTOR
                            aiState.pendingQuestion = q
                            openTopicId = ""
                            aiMode = 0
                            tab = 4
                        },
                        onOpenTopic = { openTopicId = it },
                        onOpenQuiz = { tid -> quizState.startForTopic(tid); quizOpen = tid },
                        onCreateNote = { title, body ->
                            notesState.upsert(-1L, title, body, listOf("study", "learning"))
                            openTopicId = ""
                            tab = 3
                        }
                    )
                    challengeOpen -> ChallengeScreen(
                        vault = vault, settingsStore = aiSettings, client = aiClient,
                        progress = progressState, onBack = { challengeOpen = false }
                    )
                    cardGenOpen -> CardGenScreen(
                        source = cardGenSource, vault = vault, settingsStore = aiSettings,
                        client = aiClient, cardStore = cardStore, progress = progressState,
                        onBack = { cardGenOpen = false }
                    )
                    projectOpenId != 0L -> ProjectDetailScreen(
                        projectState = projectState, taskState = taskState,
                        progress = progressState, id = projectOpenId,
                        onBack = { projectOpenId = 0L },
                        onOpenTask = { id -> taskEditId = id }
                    )
                    searchOpen -> SearchScreen(
                        notes = notesState.notes, tasks = taskState.tasks,
                        projects = projectState.list, meths = methState.list,
                        onOpen = { kind, ref ->
                            closeSearch()
                            when (kind) {
                                "topic" -> openTopicId = ref
                                "note" -> editingId = ref.toLong()
                                "task" -> taskEditId = ref.toLong()
                                "project" -> projectOpenId = ref.toLong()
                                "methodology" -> methOpenId = ref.toLong()
                            }
                        },
                        onBack = { closeSearch() }
                    )
                    focusOpen -> FocusScreen(progress = progressState, onBack = { focusOpen = false })
                    graphOpen -> KnowledgeGraphScreen(
                        onBack = { graphOpen = false },
                        onOpenTopic = { graphOpen = false; openTopicId = it }
                    )
                    methOpenId != 0L -> MethodologyEditScreen(
                        state = methState, id = methOpenId, progress = progressState,
                        onBack = { methOpenId = 0L }
                    )
                    methListOpen -> MethodologyListScreen(
                        state = methState, onBack = { methListOpen = false },
                        onOpen = { id -> methOpenId = id }
                    )
                    aiSettingsOpen -> AiSettingsScreen(state = aiState, onBack = { aiSettingsOpen = false })
                    settingsOpen -> SettingsScreen(
                        langStore = langStore, noteStore = noteStore, cardStore = cardStore,
                        methStore = methStore, progressStore = progressStore,
                        taskStore = taskStore, projectStore = projectStore,
                        onRestored = refreshAll,
                        onOpenAiSettings = { aiSettingsOpen = true },
                        onBack = { settingsOpen = false }
                    )
                    startTodayOpen -> StartTodayScreen(
                        cardsDue = cardStore.countDue(System.currentTimeMillis()),
                        nextTopic = CyberCurriculum.firstIncompleteTopic { progressState.isCompleted(it) },
                        openFindings = bugBountyState.findings.filter {
                            FindingNextAction.needsActionToday(it.status)
                        },
                        recentWriteup = researchState.items.firstOrNull {
                            it.tags.contains("writeup") || it.category == "Bug Bounty"
                        },
                        onBack = { startTodayOpen = false },
                        onReview = { startTodayOpen = false; reviewOpen = true },
                        onOpenTopic = { id -> startTodayOpen = false; openTopicId = id },
                        onOpenNotes = { startTodayOpen = false; tab = 3 },
                        onOpenFinding = { id -> startTodayOpen = false; bbFindingId = id },
                        onOpenResearch = { startTodayOpen = false; tab = 2 },
                        onDone = {
                            progressState.addXp(15L)
                            startTodayStepsCsv = ""
                            startTodayOpen = false
                            tab = 0
                        },
                        stepDone = startTodayStepsCsv.split(",").mapNotNull { it.toIntOrNull() }.toSet(),
                        onMarkStep = { i ->
                            val cur = startTodayStepsCsv.split(",").mapNotNull { it.toIntOrNull() }.toSet()
                            startTodayStepsCsv = (cur + i).joinToString(",")
                        }
                    )
                    resourcesOpen -> ResourcesScreen(snapshot = resources, onBack = { resourcesOpen = false })
                    linksOpen -> BlogsLinksScreen(snapshot = blogsLinks, onBack = { linksOpen = false })
                    radarOpen -> RadarScreen(
                        loaded = remember(radarReloadKey) { RadarRepository(appCtx).load() },
                        onBack = { radarOpen = false },
                        onImported = { radarReloadKey++ }
                    )
                    systemOpen -> SystemScreen(
                        loaded = remember(systemReloadKey) { SystemRepository(appCtx).load() },
                        onBack = { systemOpen = false },
                        onImported = { systemReloadKey++ }
                    )
                    libraryOpen -> SyncLibraryScreen(
                        researchState = researchState,
                        sourceStore = researchSourceStore,
                        syncStore = sourceSyncStore,
                        libraryStore = localLibraryStore,
                        onBack = { libraryOpen = false }
                    )
                    spacesOpen -> SpacesScreen(
                        snapshot = spacesSnapshot,
                        detail = (navStack.current as? Destination.SpaceDetail)?.let { d ->
                            spacesSnapshot.spaces.firstOrNull { it.slug == d.slug }
                        },
                        onOpen = { slug -> navStack = navStack.push(Destination.SpaceDetail(slug)) },
                        onBack = { closeSpaces() }
                    )
                    tab == 0 && !overlayOpen -> HomeScreen(
                        progress = progressState, cardStore = cardStore,
                        tasks = taskState.tasks,
                        onOpenTopic = { openTopicId = it },
                        onGoReview = { reviewOpen = true }, onGoTasks = { tasksOpen = true }, onGoNotes = { tab = 3 },
                        onOpenMethodologies = { methListOpen = true },
                        onOpenSearch = { openSearch() },
                        onOpenFocus = { focusOpen = true },
                        onOpenSettings = { settingsOpen = true },
                        onOpenQuiz = { quizState.startMixed(); quizOpen = "mixed" },
                        onOpenChallenge = { challengeOpen = true },
                        onOpenBugBounty = { bbOpen = true },
                        // Hub order by importance (HubOrder): radar (targets/scope)
                        // -> blogs_links (writeups/tips/tricks) -> resources -> system.
                        hubOptions = HubOrder.sort(
                            listOf(
                                HubOption("radar", Lang.t(Terms.TARGET_RADAR, Terms.TARGET_RADAR), "Authorized targets") { radarOpen = true },
                                HubOption("blogs_links", Lang.t(Terms.BLOGS_AND_LINKS, "Blogs والروابط"), "${blogsLinks.entries.size} saved") { linksOpen = true },
                                HubOption("spaces", Lang.t("Spaces", "المساحات"), "${spacesSnapshot.spaces.size} spaces · snapshot") { openSpaces() },
                                HubOption("sync_library", Lang.t("Sync & Library", "المزامنة والمكتبة"), "${localLibraryStore.all().size} local · offline") { libraryOpen = true } ,
                                HubOption("resources", Lang.t("Resources", "المصادر"), "${resources.entries.size} links") { resourcesOpen = true },
                                HubOption("system", Lang.t(Terms.SYSTEM, Terms.SYSTEM), Lang.t("Stages and wiring", "المراحل والربط")) { systemOpen = true },
                            )
                        ),
                        onOpenBrief = { briefOpen = true },
                        onStartToday = { startTodayOpen = true },
                        onOpenAiTutor = {
                            aiState.mode = ChatMode.AI_TUTOR
                            aiMode = 0
                            tab = 4
                        },
                        onOpenResearch = { tab = 2 },
                        openFindingsCount = bugBountyState.findings.count {
                            it.status !in listOf("Closed", "Resolved", "Duplicate", "N/A", "Submitted", "Triaged")
                        },
                        researchPulse = researchState.items.count {
                            System.currentTimeMillis() - it.publishedAt < 72L * 3600_000L
                        },
                        dailyDone = dailyPlan.doneCount,
                        dailyTotal = dailyPlan.total,
                        dailyResumeTitle = dailyPlan.resume?.item?.title ?: "",
                        onResumeDaily = {
                            dailyPlan.resume?.let { researchOpenId = it.item.id }
                        }
                    )
                    briefOpen -> DailyBriefScreen(
                        model = DailyBriefModel(
                            cardsDue = cardStore.countDue(System.currentTimeMillis()),
                            streak = progressState.streak,
                            xp = progressState.xp,
                            nextTopic = CyberCurriculum.firstIncompleteTopic { progressState.isCompleted(it) },
                            openFindings = bugBountyState.findings.filter {
                                it.status !in listOf("Closed", "Resolved", "Duplicate", "N/A", "Submitted", "Triaged")
                            },
                            // Ranked like Space, not storage order: see DailyReadingRank.
                            dailyReading = dailyPlan,
                            readingTextSize = researchState.readingTextSize,
                            readingLighting = researchState.readingLighting,
                            ideaChains = ideaChains,
                            recentWriteups = DailyReadingRank.rankToday(
                                researchState.items.filter {
                                    it.category == "Bug Bounty" || it.tags.contains("writeup")
                                },
                                limit = 8
                            ).map { it.item },
                            aiSecurityItems = DailyReadingRank.rankToday(
                                researchState.items.filter {
                                    it.category == "AI Security" ||
                                        it.title.contains("LLM", true) ||
                                        it.title.contains("prompt injection", true)
                                },
                                limit = 8
                            ).map { it.item }
                        ),
                        onBack = { briefOpen = false },
                        onReview = { briefOpen = false; reviewOpen = true },
                        onOpenTopic = { briefOpen = false; openTopicId = it },
                        onOpenBugBounty = { briefOpen = false; bbOpen = true },
                        onOpenResearch = { briefOpen = false; tab = 2 },
                        onOpenAiTutor = {
                            briefOpen = false
                            aiState.mode = ChatMode.AI_TUTOR
                            aiMode = 0
                            tab = 4
                        },
                        onOpenNotes = { briefOpen = false; tab = 3 },
                        onStartToday = { briefOpen = false; startTodayOpen = true },
                        onOpenDailyItem = { id -> briefOpen = false; researchOpenId = id },
                        onToggleDailyDone = { id -> researchState.toggleDailyDone(id) },
                        onReadingTextSize = { researchState.updateReadingTextSize(it) },
                        onReadingLighting = { researchState.updateReadingLighting(it) },
                        onOpenFinding = { id -> briefOpen = false; bbFindingId = id }
                    )
                    tab == 1 && !overlayOpen -> LearningScreen(
                        progress = progressState,
                        onOpenTopic = { openTopicId = it },
                        onOpenGraph = { graphOpen = true },
                        customStore = customPathStore,
                        onCustomChanged = { CyberCurriculum.dynamicPaths = customPathStore.all() }
                    )
                    reviewOpen -> Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { reviewOpen = false }) {
                                Text(Lang.t("Back", "رجوع"))
                            }
                            Text(Lang.t("Review", "مراجعة"), style = MaterialTheme.typography.titleMedium)
                        }
                        ReviewScreen(review = reviewState, progress = progressState)
                    }
                    tasksOpen -> Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { tasksOpen = false }) {
                                Text(Lang.t("Back", "رجوع"))
                            }
                            Text(Lang.t("Tasks", "مهام"), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { taskEditId = -1L }) {
                                Text(Lang.t("New", "جديد"))
                            }
                        }
                        TasksScreen(
                            state = taskState, projectState = projectState,
                            progress = progressState,
                            onOpenTask = { id -> taskEditId = id },
                            onOpenProject = { id -> projectOpenId = id }
                        )
                    }
                    tab == 2 && !overlayOpen -> ResearchScreen(
                        state = researchState,
                        onOpenItem = { id -> researchOpenId = id }
                    )
                    tab == 3 && !overlayOpen -> NotesScreen(
                        state = notesState,
                        onOpen = { id -> editingId = id },
                        onOpenTemplate = { tid -> noteTemplateId = tid; editingId = -1L },
                        onOpenGraph = { notesGraphOpen = true }
                    )
                    researchOpenId != 0L -> ResearchDetailScreen(
                        state = researchState, id = researchOpenId,
                        onBack = { researchOpenId = 0L },
                        onOpenItem = { id -> researchOpenId = id },
                        onAddFinding = { title, vuln, rid ->
                            researchOpenId = 0L
                            bbPrefillTitle = title
                            bbPrefillVuln = vuln
                            bbLinkedResearchId = rid
                            bbFindingId = -1L
                        }
                    )
                    bbFindingId != 0L -> FindingEditScreen(
                        state = bugBountyState,
                        findingId = bbFindingId,
                        prefillTitle = bbPrefillTitle,
                        prefillVuln = bbPrefillVuln,
                        linkedResearchId = bbLinkedResearchId,
                        onBack = {
                            bbFindingId = 0L
                            bbPrefillTitle = ""
                            bbPrefillVuln = ""
                            bbLinkedResearchId = 0L
                            bbOpen = true
                        },
                        onAiReview = { title, md ->
                            aiState.mode = ChatMode.BB_COPILOT
                            aiState.pendingQuestion =
                                "Review this bug bounty report draft as a senior triage assistant. " +
                                "Check clarity of steps, whether impact is evidenced or only claimed, " +
                                "missing severity justification, and suggest improvements. " +
                                "Do NOT invent new vulnerabilities. Mark anything unverified as hypothesis.\n\n" +
                                "Title: $title\n\nReport:\n$md"
                            bbFindingId = 0L
                            bbPrefillTitle = ""
                            bbPrefillVuln = ""
                            bbLinkedResearchId = 0L
                            aiMode = 0
                            tab = 4
                        }
                    )
                    bbProgramId != 0L -> ProgramEditScreen(
                        state = bugBountyState,
                        programId = bbProgramId,
                        onBack = { bbProgramId = 0L; bbOpen = true }
                    )
                    bbChecklistOpen -> ChecklistScreen(
                        progressStore = checklistProgress,
                        onBack = { bbChecklistOpen = false; bbOpen = true }
                    )
                    bbAssetsProgramId != 0L -> AssetsScreen(
                        state = bugBountyState,
                        programId = bbAssetsProgramId,
                        onBack = { bbAssetsProgramId = 0L; bbOpen = true }
                    )
                    bbOpen -> BugBountyScreen(
                        state = bugBountyState,
                        onBack = { bbOpen = false },
                        onOpenFinding = { id -> bbOpen = false; bbFindingId = id },
                        onNewFinding = { bbOpen = false; bbFindingId = -1L },
                        onOpenProgram = { id -> bbOpen = false; bbProgramId = id },
                        onNewProgram = { bbOpen = false; bbProgramId = -1L },
                        onOpenChecklists = { bbOpen = false; bbChecklistOpen = true },
                        onOpenAssets = { pid -> bbOpen = false; bbAssetsProgramId = pid }
                    )
                    tab == 4 && !overlayOpen -> Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(selected = aiMode == 0, onClick = { aiMode = 0 }, label = { Text(Lang.t("Chat", "محادثة")) })
                            FilterChip(selected = aiMode == 1, onClick = { aiMode = 1 }, label = { Text(Lang.t("Council", "Council")) })
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (aiMode == 0) {
                                AiChatScreen(state = aiState, archiveState = chatArchiveState, onOpenSettings = { aiSettingsOpen = true })
                            } else {
                                CouncilScreen(state = councilState, progress = progressState, onOpenSettings = { aiSettingsOpen = true })
                            }
                        }
                    }
                    else -> {
                        // Recover from legacy tab indices after IA change
                        LaunchedEffect(tab) { if (tab !in 0..4) tab = 0 }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
      }
    }
}
