package com.cyberos.app.ui.library

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cyberos.app.data.*
import com.cyberos.app.ui.lang.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sync & Library: incremental source sync status, GitHub self-update check,
 * and the local video/course library (picker import, metadata, resume).
 * Everything here is offline-first and free: feeds are cached on device,
 * course files stay where the owner put them (SAF reference only).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncLibraryScreen(
    researchState: ResearchState,
    sourceStore: ResearchSourceStore,
    syncStore: SourceSyncStore,
    libraryStore: LocalLibraryStore,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reloadKey by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var courseName by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var playingId by remember { mutableStateOf(0L) }

    val currentVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Exception) {
            "?"
        }
    }
    val updateChecker = remember { SelfUpdateChecker(context) }
    var updateCheck by remember { mutableStateOf(updateChecker.cached(currentVersion)) }

    val sources = remember(reloadKey) { sourceStore.enabled() }
    val syncStates = remember(reloadKey) { syncStore.all().associateBy { it.sourceId } }
    val library = remember(reloadKey) { libraryStore.all() }
    val visibleLibrary = when (filter) {
        "Video" -> library.filter { it.kind == LocalMediaKind.VIDEO }
        "Audio" -> library.filter { it.kind == LocalMediaKind.AUDIO }
        "Docs" -> library.filter { it.kind == LocalMediaKind.DOCUMENT }
        "In progress" -> library.filter { !it.completed && it.positionMs > 0 }
        else -> library
    }
    val playing = library.firstOrNull { it.id == playingId }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                var added = 0
                val rejected = mutableListOf<String>()
                for (uri in uris) {
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                        // Some providers do not grant persistable permission;
                        // the entry is still added and may need a re-pick later.
                    }
                    val meta = LocalMediaImporter.readMeta(context, uri)
                    when (val v = LocalLibraryLogic.validate(
                        uri.toString(), meta.displayName, meta.mimeType, meta.sizeBytes
                    )) {
                        is ImportValidation.Rejected -> rejected.add("${meta.displayName}: ${v.reason}")
                        is ImportValidation.Ok -> {
                            val stored = libraryStore.addOrUpdate(
                                LocalMediaItem(
                                    id = 0L,
                                    uri = uri.toString(),
                                    displayName = meta.displayName,
                                    title = v.title,
                                    kind = v.kind,
                                    mimeType = meta.mimeType,
                                    sizeBytes = meta.sizeBytes,
                                    durationMs = meta.durationMs,
                                    courseName = LocalLibraryLogic.sanitizeCourseName(courseName),
                                    addedAt = System.currentTimeMillis()
                                )
                            )
                            if (stored != null) added++ else rejected.add("${meta.displayName}: library full")
                        }
                    }
                }
                added to rejected
            }
            status = buildString {
                append(Lang.t("Imported ${result.first} file(s).", "تم استيراد ${result.first} ملف."))
                if (result.second.isNotEmpty()) {
                    append("\n").append(result.second.joinToString("\n"))
                }
            }
            reloadKey++
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(Lang.t("Sync & Library", "المزامنة والمكتبة")) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            status?.let { msg ->
                item(key = "status") {
                    Card(Modifier.fillMaxWidth()) {
                        Text(msg, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ---- Player (video/audio with resume) ----
            if (playing != null) {
                item(key = "player") {
                    Column {
                        Text(playing.title, style = MaterialTheme.typography.titleMedium)
                        if (playing.positionMs > 0 && !playing.completed) {
                            Text(
                                Lang.t(
                                    "Resuming at ${LocalLibraryLogic.formatDuration(playing.positionMs)}",
                                    "استئناف من ${LocalLibraryLogic.formatDuration(playing.positionMs)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LocalPlayer(
                            item = playing,
                            onProgress = { pos, dur ->
                                libraryStore.updateProgress(playing.id, pos, dur)
                            },
                            onFinished = {
                                libraryStore.setCompleted(playing.id, true)
                                reloadKey++
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { playingId = 0L; reloadKey++ }) {
                                Text(Lang.t("Close player", "إغلاق المشغّل"))
                            }
                            OutlinedButton(onClick = {
                                libraryStore.setCompleted(playing.id, true)
                                playingId = 0L
                                reloadKey++
                            }) { Text(Lang.t("Mark done", "تم")) }
                        }
                    }
                }
            }

            // ---- Source sync ----
            item(key = "sync") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            Lang.t("Source sync (incremental, offline cache)", "مزامنة المصادر (تزايدية، كاش أوفلاين)"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        val cached = syncStates.values.count { it.checksumSha256.isNotBlank() }
                        val failed = syncStates.values.count { it.lastError.isNotBlank() }
                        val lastOk = syncStates.values.maxOfOrNull { it.lastSuccessAt } ?: 0L
                        Text(
                            "${sources.size} sources · $cached cached · $failed with errors" +
                                if (lastOk > 0) " · last ok ${formatDate(lastOk)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            Lang.t(
                                "Unchanged feeds are skipped by ETag/checksum; failures keep cached items readable offline.",
                                "المصادر غير المتغيرة تُتخطى بالـETag/التشيك سوم؛ والفشل لا يمسح الكاش."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        researchState.lastSyncReport?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it.summary(), style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (!syncing) {
                                    syncing = true
                                    scope.launch {
                                        researchState.fetchLatest()
                                        syncing = false
                                        reloadKey++
                                    }
                                }
                            },
                            enabled = !syncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (syncing) Lang.t("Syncing…", "جارٍ المزامنة…")
                                else Lang.t("Sync sources now", "زامن المصادر الآن")
                            )
                        }
                    }
                }
            }

            // ---- Self-update ----
            item(key = "update") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            Lang.t("App update (GitHub Releases)", "تحديث التطبيق (GitHub Releases)"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            Lang.t("Installed: v$currentVersion", "المثبّت: v$currentVersion"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        updateCheck?.let { check ->
                            val r = check.release
                            if (r != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (check.updateAvailable)
                                        Lang.t("Update available: v${r.version}", "يوجد تحديث: v${r.version}")
                                    else Lang.t("Up to date (latest v${r.version})", "محدّث (الأحدث v${r.version})"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    "${r.apkName} · ${LocalLibraryLogic.formatSize(r.apkSizeBytes)}" +
                                        if (r.apkSha256.isNotBlank()) "\nSHA-256 ${r.apkSha256.take(16)}…" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (check.fromCache) {
                                    Text(
                                        Lang.t(
                                            "Cached check ${formatDate(check.checkedAt)} (offline-safe)",
                                            "فحص محفوظ ${formatDate(check.checkedAt)}"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (check.updateAvailable) {
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(r.htmlUrl))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            } catch (_: Exception) {
                                                status = r.htmlUrl
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(Lang.t("Open release to install", "افتح الإصدار للتثبيت")) }
                                }
                            }
                            if (check.error.isNotBlank()) {
                                Text(
                                    check.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                if (!checkingUpdate) {
                                    checkingUpdate = true
                                    scope.launch {
                                        updateCheck = updateChecker.check(currentVersion)
                                        checkingUpdate = false
                                    }
                                }
                            },
                            enabled = !checkingUpdate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (checkingUpdate) Lang.t("Checking…", "جارٍ الفحص…")
                                else Lang.t("Check for update", "افحص التحديث")
                            )
                        }
                        Text(
                            Lang.t(
                                "No silent install: you confirm on the GitHub release page.",
                                "لا تثبيت صامت: التأكيد منك في صفحة الإصدار."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ---- Local library import ----
            item(key = "import") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            Lang.t("Local video / course library", "مكتبة الفيديو والكورسات المحلية"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            Lang.t(
                                "Files stay on this device (picker reference only, no upload, no cloud). Progress and resume are saved locally.",
                                "الملفات تبقى على الجهاز (مرجع من المنتقي فقط، بلا رفع ولا سحابة). التقدم والاستئناف محليان."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it },
                            singleLine = true,
                            label = { Text(Lang.t("Course name (optional)", "اسم الكورس (اختياري)")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                picker.launch(
                                    arrayOf(
                                        "video/*", "audio/*", "application/pdf",
                                        "text/plain", "text/markdown", "application/epub+zip"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(Lang.t("Import videos / course files", "استورد فيديو / ملفات كورس")) }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("All", "Video", "Audio", "Docs", "In progress").forEach { f ->
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text(f) }
                                )
                            }
                        }
                    }
                }
            }

            if (visibleLibrary.isEmpty()) {
                item(key = "empty-library") {
                    Text(
                        Lang.t(
                            "No local files yet. Import a course video to track progress and resume where you stopped.",
                            "لا ملفات محلية بعد. استورد فيديو كورس لتتبع التقدم والاستئناف."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(visibleLibrary, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        val meta = buildList {
                            add(item.kind.name.lowercase())
                            if (item.courseName.isNotBlank()) add(item.courseName)
                            add(LocalLibraryLogic.formatSize(item.sizeBytes))
                            if (item.durationMs > 0) add(LocalLibraryLogic.formatDuration(item.durationMs))
                            if (item.completed) add(Lang.t("done", "منتهي"))
                        }.joinToString(" · ")
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val pct = LocalLibraryLogic.progressPercent(item)
                        if (pct > 0 || item.completed) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.fillMaxWidth().height(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxSize()
                                ) {}
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxHeight()
                                        .fillMaxWidth(pct / 100f)
                                ) {}
                            }
                            Text(
                                "$pct%" + if (item.positionMs > 0 && !item.completed)
                                    " · ${LocalLibraryLogic.formatDuration(item.positionMs)}" else "",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (item.kind == LocalMediaKind.DOCUMENT) {
                                    openDocument(context, item) { status = it }
                                } else {
                                    playingId = item.id
                                }
                            }) {
                                Text(
                                    when {
                                        item.kind == LocalMediaKind.DOCUMENT -> Lang.t("Open", "افتح")
                                        item.completed -> Lang.t("Watch again", "شاهد مجددًا")
                                        item.positionMs > 0 -> Lang.t("Resume", "استئناف")
                                        else -> Lang.t("Play", "تشغيل")
                                    }
                                )
                            }
                            OutlinedButton(onClick = {
                                libraryStore.setCompleted(item.id, !item.completed)
                                reloadKey++
                            }) {
                                Text(
                                    if (item.completed) Lang.t("Reopen", "إعادة فتح")
                                    else Lang.t("Done", "تم")
                                )
                            }
                            OutlinedButton(onClick = {
                                if (playingId == item.id) playingId = 0L
                                libraryStore.remove(item.id)
                                status = Lang.t(
                                    "Removed from library (file itself untouched).",
                                    "حُذف من المكتبة (الملف نفسه لم يُمس)."
                                )
                                reloadKey++
                            }) { Text(Lang.t("Remove", "إزالة")) }
                        }
                    }
                }
            }

            // ---- Per-source cache detail ----
            item(key = "sources-header") {
                Text(
                    Lang.t("Source cache detail", "تفاصيل كاش المصادر"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(sources, key = { "src-${it.id}" }) { source ->
                val st = syncStates[source.id]
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(source.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            when {
                                st == null -> Lang.t("Never synced", "لم تُزامن بعد")
                                st.lastError.isNotBlank() ->
                                    Lang.t("Error: ${st.lastError}", "خطأ: ${st.lastError}") +
                                        " · ${st.consecutiveFailures}×"
                                st.checksumSha256.isNotBlank() ->
                                    "cached · sha256 ${st.checksumSha256.take(12)}… · ${st.lastItemCount} items"
                                else -> Lang.t("Synced, no checksum yet", "تمت المزامنة بلا تشيك سوم بعد")
                            } + if (st != null && st.lastSuccessAt > 0) " · ${formatDate(st.lastSuccessAt)}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (st?.lastError?.isNotBlank() == true)
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalPlayer(
    item: LocalMediaItem,
    onProgress: (Long, Long) -> Unit,
    onFinished: () -> Unit
) {
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }

    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setVideoURI(Uri.parse(item.uri))
                setOnPreparedListener { mp ->
                    val resume = LocalLibraryLogic.resumePositionMs(item)
                    if (resume > 0) seekTo(resume.toInt())
                    onProgress(resume, mp.duration.toLong())
                    start()
                }
                setOnCompletionListener {
                    onProgress(duration.toLong(), duration.toLong())
                    onFinished()
                }
                videoView = this
            }
        },
        modifier = Modifier.fillMaxWidth().height(240.dp)
    )

    // Persist position while playing so a kill/close never loses the spot.
    LaunchedEffect(item.id) {
        while (true) {
            delay(2_000L)
            videoView?.let { vv ->
                if (vv.duration > 0) onProgress(vv.currentPosition.toLong(), vv.duration.toLong())
            }
        }
    }
    DisposableEffect(item.id) {
        onDispose {
            videoView?.let { vv ->
                if (vv.duration > 0) {
                    onProgress(vv.currentPosition.toLong(), vv.duration.toLong())
                }
                vv.stopPlayback()
            }
        }
    }
}

private fun openDocument(
    context: android.content.Context,
    item: LocalMediaItem,
    onError: (String) -> Unit
) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.uri), item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError(
            Lang.t(
                "No app can open ${item.displayName}, or permission expired — re-import it.",
                "لا تطبيق يفتح ${item.displayName} أو انتهى الإذن — أعد الاستيراد."
            )
        )
    }
}

private fun formatDate(ms: Long): String =
    if (ms <= 0L) "—" else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))
