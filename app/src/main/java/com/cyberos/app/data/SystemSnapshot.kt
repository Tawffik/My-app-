package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.time.Instant

/** Where the file came from, not how healthy the pipeline is: a fresh file can still say every stage is stopped. */
enum class SystemFileState { FRESH, STALE, EXPIRED, EMPTY, TAMPERED }

/**
 * One stage of the pipeline (radar, scope, recon, hunt, report...). The app only renders what the
 * snapshot says about it; it never runs, starts or stops a stage and never invents a status.
 */
data class SystemStage(
    val id: String,
    val state: String,
    val lastRun: String,
    val summary: String,
    val detail: String,
    val count: Int,
    val unit: String
) {
    val isProblem get() = state == "failed" || state == "blocked" || state == "stopped"
    val isLive get() = state == "running"
}

/** An address the harness uses, with the reachability the harness itself measured. */
data class SystemEndpoint(val name: String, val url: String, val reachable: Boolean, val note: String)

data class SystemSnapshot(
    val generatedAt: String,
    val mode: String,
    val stages: List<SystemStage>,
    val endpoints: List<SystemEndpoint>,
    val notes: String
) {
    val running get() = stages.count { it.isLive }
    val stopped get() = stages.count { it.isProblem }
    companion object { val EMPTY = SystemSnapshot("", "", emptyList(), emptyList(), "") }
}

object SystemCodec {
    const val STALE_H = 24L
    const val EXPIRED_H = 72L
    const val MAX_BYTES = 2 * 1024 * 1024
    val KNOWN_STATES = setOf("running", "idle", "stopped", "failed", "blocked", "unknown")

    fun sha256Hex(bytes: ByteArray): String = RadarCodec.sha256Hex(bytes)

    fun parse(text: String): SystemSnapshot {
        val root = JSONObject(text)
        val stages = ArrayList<SystemStage>()
        val seen = HashSet<String>()
        root.optJSONArray("stages")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isBlank() || !seen.add(id)) continue
                val raw = o.optString("state").trim().lowercase()
                stages.add(
                    SystemStage(
                        id = id,
                        state = if (raw in KNOWN_STATES) raw else "unknown",
                        lastRun = o.optString("last_run").trim(),
                        summary = o.optString("summary").trim(),
                        detail = o.optString("detail").trim(),
                        count = o.optInt("count", -1),
                        unit = o.optString("unit").trim()
                    )
                )
            }
        }
        val endpoints = ArrayList<SystemEndpoint>()
        root.optJSONArray("endpoints")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                val url = o.optString("url").trim()
                endpoints.add(
                    SystemEndpoint(
                        name = name,
                        url = if (BlogsLinksCodec.isSafeUrl(url)) url else "",
                        reachable = o.optBoolean("reachable", false),
                        note = o.optString("note").trim()
                    )
                )
            }
        }
        return SystemSnapshot(
            generatedAt = root.optString("generated_at").trim(),
            mode = root.optString("mode").trim(),
            stages = stages,
            endpoints = endpoints,
            notes = root.optString("notes").trim()
        )
    }

    /** Pinned-hash check, same rule as the radar snapshot: a file that fails it is never rendered. */
    fun verify(snapshotBytes: ByteArray, manifestText: String?): Boolean {
        val pinned = try { JSONObject(manifestText ?: return false).optString("sha256") } catch (_: Exception) { return false }
        return pinned.length == 64 && pinned.equals(sha256Hex(snapshotBytes), ignoreCase = true)
    }

    fun state(snapshot: SystemSnapshot, tampered: Boolean, nowMs: Long): SystemFileState {
        if (tampered) return SystemFileState.TAMPERED
        if (snapshot.stages.isEmpty() && snapshot.endpoints.isEmpty()) return SystemFileState.EMPTY
        val gen = try { Instant.parse(snapshot.generatedAt).toEpochMilli() } catch (_: Exception) { return SystemFileState.EXPIRED }
        val ageH = (nowMs - gen) / 3_600_000L
        return when {
            nowMs < gen -> SystemFileState.EXPIRED
            ageH < STALE_H -> SystemFileState.FRESH
            ageH < EXPIRED_H -> SystemFileState.STALE
            else -> SystemFileState.EXPIRED
        }
    }
}

class SystemRepository(private val context: Context) {
    data class Loaded(val snapshot: SystemSnapshot, val state: SystemFileState)

    fun folder() = File(context.filesDir, "system")
    fun snapshotFile() = File(folder(), "system_snapshot.json")
    fun manifestFile() = File(folder(), "system_manifest.json")

    fun load(nowMs: Long = System.currentTimeMillis()): Loaded {
        val f = snapshotFile()
        if (!f.exists()) return Loaded(SystemSnapshot.EMPTY, SystemFileState.EMPTY)
        return try {
            val bytes = f.readBytes()
            val manifest = manifestFile().takeIf { it.exists() }?.readText()
            if (!SystemCodec.verify(bytes, manifest)) return Loaded(SystemSnapshot.EMPTY, SystemFileState.TAMPERED)
            val s = SystemCodec.parse(String(bytes, Charsets.UTF_8))
            Loaded(s, SystemCodec.state(s, false, nowMs))
        } catch (_: Exception) {
            Loaded(SystemSnapshot.EMPTY, SystemFileState.TAMPERED)
        }
    }
}
