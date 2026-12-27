package com.cyberos.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Self-update check against the public GitHub Releases of Tawffik/My-app-.
 *
 * No token, no paid service, no silent install: the app only *reports* that a
 * newer release exists, shows its version/size/SHA-256 (when GitHub provides
 * the asset digest), and opens the release page so the owner installs it
 * himself. The last successful check is cached, so the answer is still
 * available offline (labelled as cached).
 */
data class ReleaseInfo(
    val tag: String,
    val version: String,
    val name: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val apkSha256: String
)

data class UpdateCheck(
    val release: ReleaseInfo?,
    val updateAvailable: Boolean,
    val fromCache: Boolean,
    val checkedAt: Long,
    val error: String = ""
)

object SelfUpdateLogic {
    const val REPO = "Tawffik/My-app-"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases?per_page=20"
    private const val RELEASE_PAGE_PREFIX = "https://github.com/$REPO/releases/"
    private const val DOWNLOAD_PREFIX = "https://github.com/$REPO/releases/download/"
    const val MAX_APK_BYTES = 500L * 1024 * 1024

    /** "v1.2.3" / "1.2" -> [1,2,3] / [1,2,0]; null when not a plain version. */
    fun parseVersion(raw: String): List<Int>? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (cleaned.isBlank()) return null
        val parts = cleaned.split('.')
        if (parts.size !in 1..4) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        if (nums.any { it < 0 }) return null
        return nums + List(4 - nums.size) { 0 }
    }

    /** Negative/0/positive like Comparable; null when either side is unparseable. */
    fun compareVersions(a: String, b: String): Int? {
        val pa = parseVersion(a) ?: return null
        val pb = parseVersion(b) ?: return null
        for (i in pa.indices) if (pa[i] != pb[i]) return pa[i].compareTo(pb[i])
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean =
        (compareVersions(remote, current) ?: 0) > 0

    fun verifyChecksum(bytes: ByteArray, expectedSha256: String): Boolean =
        SourceSyncLogic.isValidSha256(expectedSha256.lowercase()) &&
            SourceSyncLogic.sha256Hex(bytes) == expectedSha256.lowercase()

    /**
     * Parse a GitHub "latest release" payload. Anything that does not point
     * back at this repo's own release pages / APK asset is rejected whole —
     * a tampered or redirected payload must not become an install prompt.
     */
    fun parseRelease(json: String): ReleaseInfo? = try {
        val root = JSONObject(json)
        if (root.optBoolean("draft", false)) null else {
            val tag = root.optString("tag_name").trim()
            val htmlUrl = root.optString("html_url").trim()
            val version = tag.removePrefix("v").removePrefix("V")
            if (parseVersion(version) == null || !htmlUrl.startsWith(RELEASE_PAGE_PREFIX)) {
                null
            } else {
                val assets = root.optJSONArray("assets")
                var found: ReleaseInfo? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name").trim()
                        val url = a.optString("browser_download_url").trim()
                        val size = a.optLong("size", 0L)
                        if (!name.lowercase().endsWith(".apk")) continue
                        if (!url.startsWith(DOWNLOAD_PREFIX)) continue
                        if (size <= 0L || size > MAX_APK_BYTES) continue
                        // GitHub asset digest looks like "sha256:<64 hex>".
                        val digest = a.optString("digest").trim().lowercase()
                        val sha = when {
                            digest.isBlank() -> ""
                            digest.startsWith("sha256:") &&
                                SourceSyncLogic.isValidSha256(digest.removePrefix("sha256:")) ->
                                digest.removePrefix("sha256:")
                            else -> continue // malformed digest: do not trust this asset
                        }
                        found = ReleaseInfo(
                            tag = tag,
                            version = version,
                            name = root.optString("name").ifBlank { tag },
                            htmlUrl = htmlUrl,
                            publishedAt = root.optString("published_at"),
                            apkName = name,
                            apkUrl = url,
                            apkSizeBytes = size,
                            apkSha256 = sha
                        )
                        break
                    }
                }
                found
            }
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Parse the releases list (newest first from GitHub) and return the
     * highest-version release with a valid APK, INCLUDING pre-releases.
     * /releases/latest excludes pre-releases, and every CyberOS build is
     * published as a pre-release, so latest-only could never see an update.
     */
    fun parseReleaseList(json: String): ReleaseInfo? = try {
        val arr = org.json.JSONArray(json)
        var best: ReleaseInfo? = null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val r = parseRelease(item.toString()) ?: continue
            val cur = best
            if (cur == null || (compareVersions(r.version, cur.version) ?: 0) > 0) best = r
        }
        best
    } catch (_: Exception) {
        // Single-object payload (older cached shape) still parses.
        parseRelease(json)
    }

    fun encodeRelease(r: ReleaseInfo): String = JSONObject().apply {
        put("tag", r.tag); put("version", r.version); put("name", r.name)
        put("htmlUrl", r.htmlUrl); put("publishedAt", r.publishedAt)
        put("apkName", r.apkName); put("apkUrl", r.apkUrl)
        put("apkSizeBytes", r.apkSizeBytes); put("apkSha256", r.apkSha256)
    }.toString()

    fun decodeRelease(text: String): ReleaseInfo? = try {
        val o = JSONObject(text)
        val r = ReleaseInfo(
            o.optString("tag"), o.optString("version"), o.optString("name"),
            o.optString("htmlUrl"), o.optString("publishedAt"), o.optString("apkName"),
            o.optString("apkUrl"), o.optLong("apkSizeBytes"), o.optString("apkSha256")
        )
        // Re-validate the cached copy with the same rules as a fresh payload.
        if (parseVersion(r.version) == null ||
            !r.htmlUrl.startsWith(RELEASE_PAGE_PREFIX) ||
            !r.apkUrl.startsWith(DOWNLOAD_PREFIX) ||
            !r.apkName.lowercase().endsWith(".apk") ||
            r.apkSizeBytes <= 0L || r.apkSizeBytes > MAX_APK_BYTES ||
            (r.apkSha256.isNotBlank() && !SourceSyncLogic.isValidSha256(r.apkSha256))
        ) null else r
    } catch (_: Exception) {
        null
    }
}

class SelfUpdateChecker(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("self_update", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun cached(currentVersion: String): UpdateCheck? {
        val raw = prefs.getString(KEY_RELEASE, null) ?: return null
        val release = SelfUpdateLogic.decodeRelease(raw) ?: return null
        return UpdateCheck(
            release = release,
            updateAvailable = SelfUpdateLogic.isNewer(release.version, currentVersion),
            fromCache = true,
            checkedAt = prefs.getLong(KEY_CHECKED_AT, 0L)
        )
    }

    suspend fun check(currentVersion: String): UpdateCheck = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val builder = Request.Builder()
                .url(SelfUpdateLogic.LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "CyberOS-self-update")
            prefs.getString(KEY_ETAG, null)?.takeIf { it.isNotBlank() }
                ?.let { builder.header("If-None-Match", it) }
            http.newCall(builder.build()).execute().use { resp ->
                when {
                    resp.code == 304 -> cached(currentVersion)?.copy(checkedAt = now)
                        ?: UpdateCheck(null, false, true, now, "No cached release yet")
                    resp.isSuccessful -> {
                        val body = resp.body?.string().orEmpty()
                        val release = SelfUpdateLogic.parseReleaseList(body)
                        if (release == null) {
                            cached(currentVersion)?.copy(error = "Latest release has no valid APK asset")
                                ?: UpdateCheck(null, false, false, now, "Latest release has no valid APK asset")
                        } else {
                            prefs.edit()
                                .putString(KEY_RELEASE, SelfUpdateLogic.encodeRelease(release))
                                .putString(KEY_ETAG, resp.header("ETag") ?: "")
                                .putLong(KEY_CHECKED_AT, now)
                                .apply()
                            UpdateCheck(
                                release,
                                SelfUpdateLogic.isNewer(release.version, currentVersion),
                                fromCache = false,
                                checkedAt = now
                            )
                        }
                    }
                    else -> cached(currentVersion)?.copy(error = "GitHub HTTP ${resp.code} (showing cached)")
                        ?: UpdateCheck(null, false, false, now, "GitHub HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            // Offline: the cached answer (if any) is still useful, labelled as such.
            cached(currentVersion)?.copy(error = "Offline — showing last cached check")
                ?: UpdateCheck(null, false, false, now, "Offline and no cached check yet")
        }
    }

    private companion object {
        const val KEY_RELEASE = "release_json"
        const val KEY_ETAG = "etag"
        const val KEY_CHECKED_AT = "checked_at"
    }
}
