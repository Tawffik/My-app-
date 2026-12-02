package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.time.Instant

enum class RadarState { FRESH, STALE, EXPIRED, EMPTY, TAMPERED }

data class RadarTarget(
    val key: String, val platform: String, val name: String, val url: String,
    val priority: Double, val gate: String,
    val authz: Double, val dupe: Double, val fit: Double, val sizeFactor: Double, val freshnessH: Double,
    val policyUrl: String, val policyStatus: String, val safeHarbor: String, val policyTextChars: Int, val policySha: String,
    val inScope: Int, val outScope: Int, val carveOuts: Int,
    val conflictExamples: List<String>, val topClass: String
) {
    /** A policy page that is too short to be a real policy (e.g. a JS shell). Mirrors the radar's own gate. */
    val policyUnreadable get() = gate == "policy_unreadable" || policyTextChars < MIN_POLICY_CHARS
    companion object { const val MIN_POLICY_CHARS = 200 }
}

data class RadarSnapshot(val generatedAt: String, val sourceLedgerSha: String, val counts: Map<String, Int>, val targets: List<RadarTarget>) {
    companion object { val EMPTY = RadarSnapshot("", "", emptyMap(), emptyList()) }
}

/** Reasons the "Start hunt" button stays disabled. The app never chooses a target and never starts one itself. */
enum class HuntBlock { NONE, SNAPSHOT_NOT_FRESH, NOT_READY_GATE, POLICY_UNREADABLE, CHECKLIST_INCOMPLETE }

object RadarCodec {
    const val STALE_H = 24L
    const val EXPIRED_H = 72L

    fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun parse(text: String): RadarSnapshot {
        val root = JSONObject(text)
        val counts = HashMap<String, Int>()
        root.optJSONObject("counts")?.let { c -> c.keys().forEach { counts[it] = c.optInt(it) } }
        val arr = root.optJSONArray("targets")
        val out = ArrayList<RadarTarget>()
        val seen = HashSet<String>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = o.optString("key"); val name = o.optString("name")
            if (key.isBlank() || name.isBlank() || !seen.add(key)) continue
            val url = o.optString("url").takeIf { BlogsLinksCodec.isSafeUrl(it) } ?: ""
            val pol = o.optString("policy_url").takeIf { BlogsLinksCodec.isSafeUrl(it) } ?: ""
            val ex = ArrayList<String>(); o.optJSONArray("conflict_examples")?.let { a -> for (j in 0 until a.length()) ex.add(a.optString(j)) }
            out.add(RadarTarget(
                key, o.optString("platform"), name, url, o.optDouble("priority", 0.0), o.optString("gate", "no_detail"),
                o.optDouble("authz"), o.optDouble("dupe"), o.optDouble("fit"), o.optDouble("size_factor"), o.optDouble("freshness_h"),
                pol, o.optString("policy_status"), o.optString("safe_harbor"), o.optInt("policy_text_chars"), o.optString("policy_sha"),
                o.optInt("in_scope"), o.optInt("out_scope"), o.optInt("carve_outs"), ex, o.optString("top_class")
            ))
        }
        return RadarSnapshot(root.optString("generated_at"), root.optString("source_ledger_sha256"), counts, out.sortedByDescending { it.priority })
    }

    /** Pinned-hash check. Missing manifest or a mismatch means TAMPERED: the file is never rendered. */
    fun verify(snapshotBytes: ByteArray, manifestText: String?): Boolean {
        val pinned = try { JSONObject(manifestText ?: return false).optString("sha256") } catch (_: Exception) { return false }
        return pinned.length == 64 && pinned.equals(sha256Hex(snapshotBytes), ignoreCase = true)
    }

    fun state(snapshot: RadarSnapshot, tampered: Boolean, nowMs: Long): RadarState {
        if (tampered) return RadarState.TAMPERED
        if (snapshot.targets.isEmpty()) return RadarState.EMPTY
        val gen = try { Instant.parse(snapshot.generatedAt).toEpochMilli() } catch (_: Exception) { return RadarState.EXPIRED }
        val ageH = (nowMs - gen) / 3_600_000L
        return when { nowMs < gen -> RadarState.EXPIRED; ageH < STALE_H -> RadarState.FRESH; ageH < EXPIRED_H -> RadarState.STALE; else -> RadarState.EXPIRED }
    }

    fun huntBlock(t: RadarTarget, state: RadarState, checklistDone: Int): HuntBlock = when {
        state != RadarState.FRESH && state != RadarState.STALE -> HuntBlock.SNAPSHOT_NOT_FRESH
        t.gate != "ready" -> HuntBlock.NOT_READY_GATE
        t.policyUnreadable -> HuntBlock.POLICY_UNREADABLE
        checklistDone < 4 -> HuntBlock.CHECKLIST_INCOMPLETE
        else -> HuntBlock.NONE
    }
}

class RadarRepository(private val context: Context) {
    data class Loaded(val snapshot: RadarSnapshot, val state: RadarState)

    fun load(nowMs: Long = System.currentTimeMillis()): Loaded {
        val dir = File(context.filesDir, "radar")
        val f = File(dir, "radar_snapshot.json"); val m = File(dir, "radar_manifest.json")
        if (!f.exists()) return Loaded(RadarSnapshot.EMPTY, RadarState.EMPTY)
        return try {
            val bytes = f.readBytes()
            if (!RadarCodec.verify(bytes, if (m.exists()) m.readText() else null)) return Loaded(RadarSnapshot.EMPTY, RadarState.TAMPERED)
            val s = RadarCodec.parse(String(bytes, Charsets.UTF_8))
            Loaded(s, RadarCodec.state(s, false, nowMs))
        } catch (_: Exception) { Loaded(RadarSnapshot.EMPTY, RadarState.TAMPERED) }
    }
}
