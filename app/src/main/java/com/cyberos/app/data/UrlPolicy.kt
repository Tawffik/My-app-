package com.cyberos.app.data

import java.net.URI

/**
 * Central URL policy (pentest 2026-12-27 #1/#10). Every attacker-influenced
 * link (RSS, shares, radar snapshot, backup import, assets) and every
 * user-configured API base URL goes through here: https only, a real host,
 * no userinfo (userinfo is how https://trusted@evil/ disguises the host).
 * Pure java.net.URI so it is unit-testable on the JVM.
 */
object UrlPolicy {

    const val MAX_URL_LENGTH = 2048

    fun isHttpsUrl(url: String): Boolean {
        val u = url.trim()
        if (u.isEmpty() || u.length > MAX_URL_LENGTH) return false
        if (u.any { it.isWhitespace() || it.isISOControl() }) return false
        val uri = try { URI(u) } catch (_: Exception) { return false }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host ?: return false
        return host.isNotBlank()
    }

    /** Returns the trimmed URL when it passes, else "". */
    fun httpsOrBlank(url: String): String = url.trim().takeIf { isHttpsUrl(it) } ?: ""

    /**
     * Validates an AI-provider base URL: https, host present, and no
     * userinfo/query/fragment (a fragment/query would silently change where
     * "/chat/completions" lands). Returns the normalized base (no trailing
     * slash) or null.
     */
    fun validBaseUrl(raw: String): String? {
        val u = raw.trim()
        if (!isHttpsUrl(u)) return null
        val uri = try { URI(u) } catch (_: Exception) { return null }
        if (uri.rawQuery != null || uri.rawFragment != null) return null
        return u.trimEnd('/')
    }
}
