package com.cyberos.app

import com.cyberos.app.data.ReleaseInfo
import com.cyberos.app.data.SelfUpdateLogic
import com.cyberos.app.data.SourceSyncLogic
import com.cyberos.app.data.SourceSyncState
import org.junit.Assert.*
import org.junit.Test

class SourceSyncTest {

    private val body = "<rss>hello</rss>".toByteArray()
    private fun state(checksum: String = SourceSyncLogic.sha256Hex(body)) = SourceSyncState(
        sourceId = 6, url = "https://example.com/feed",
        etag = "\"abc\"", lastModified = "Wed, 01 Jan 2025 00:00:00 GMT",
        checksumSha256 = checksum, lastSuccessAt = 1000L
    )

    @Test fun sha256KnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            SourceSyncLogic.sha256Hex("abc")
        )
        assertTrue(SourceSyncLogic.isValidSha256(SourceSyncLogic.sha256Hex(body)))
        assertFalse(SourceSyncLogic.isValidSha256("xyz"))
        assertFalse(SourceSyncLogic.isValidSha256(""))
    }

    @Test fun conditionalHeadersOnlyForSameUrlAndVersion() {
        val h = SourceSyncLogic.conditionalHeaders(state(), "https://example.com/feed")
        assertEquals("\"abc\"", h["If-None-Match"])
        assertTrue(h.containsKey("If-Modified-Since"))
        assertTrue(SourceSyncLogic.conditionalHeaders(state(), "https://example.com/other").isEmpty())
        assertTrue(SourceSyncLogic.conditionalHeaders(null, "https://example.com/feed").isEmpty())
        assertTrue(
            SourceSyncLogic.conditionalHeaders(
                state().copy(cacheVersion = 999), "https://example.com/feed"
            ).isEmpty()
        )
    }

    @Test fun decideNotModifiedAndUnchangedSkipParsing() {
        assertEquals(
            SourceSyncLogic.Decision.NOT_MODIFIED,
            SourceSyncLogic.decide(state(), 304, null)
        )
        assertEquals(
            SourceSyncLogic.Decision.UNCHANGED_CHECKSUM,
            SourceSyncLogic.decide(state(), 200, body)
        )
    }

    @Test fun decideChangedErrorAndEmpty() {
        assertEquals(
            SourceSyncLogic.Decision.CHANGED,
            SourceSyncLogic.decide(state(), 200, "<rss>new</rss>".toByteArray())
        )
        assertEquals(
            SourceSyncLogic.Decision.CHANGED,
            SourceSyncLogic.decide(null, 200, body)
        )
        assertEquals(
            SourceSyncLogic.Decision.ERROR_KEEP_CACHE,
            SourceSyncLogic.decide(state(), 500, "boom".toByteArray())
        )
        assertEquals(
            SourceSyncLogic.Decision.EMPTY_KEEP_CACHE,
            SourceSyncLogic.decide(state(), 200, ByteArray(0))
        )
        assertEquals(
            SourceSyncLogic.Decision.ERROR_KEEP_CACHE,
            SourceSyncLogic.decide(state(), 200, ByteArray((SourceSyncLogic.MAX_BODY_BYTES + 1).toInt()))
        )
    }

    @Test fun failurePreservesChecksumAndCounts() {
        val failed = SourceSyncLogic.afterFailure(state(), 6, "https://example.com/feed", "HTTP 500", 2000L)
        assertEquals(state().checksumSha256, failed.checksumSha256)
        assertEquals(1000L, failed.lastSuccessAt)
        assertEquals(1, failed.consecutiveFailures)
        assertEquals("HTTP 500", failed.lastError)
    }

    @Test fun unchangedRefreshesValidatorsAndClearsError() {
        val dirty = state().copy(lastError = "HTTP 500", consecutiveFailures = 3)
        val ok = SourceSyncLogic.afterUnchanged(dirty, 6, "https://example.com/feed", "\"def\"", "", 3000L)
        assertEquals("\"def\"", ok.etag)
        assertEquals(dirty.lastModified, ok.lastModified)
        assertEquals("", ok.lastError)
        assertEquals(0, ok.consecutiveFailures)
        assertEquals(3000L, ok.lastSuccessAt)
    }

    @Test fun codecRoundTripAndCorruptInput() {
        val states = listOf(state(), state().copy(sourceId = 7, url = "https://example.com/2"))
        val decoded = SourceSyncLogic.decode(SourceSyncLogic.encode(states))
        assertEquals(2, decoded.size)
        assertEquals(states[0].checksumSha256, decoded[0].checksumSha256)
        assertTrue(SourceSyncLogic.decode("not json").isEmpty())
        assertTrue(SourceSyncLogic.decode("""{"version":999,"states":[]}""").isEmpty())
        // Malformed checksum is dropped, never trusted as "unchanged".
        val bad = SourceSyncLogic.decode(
            """{"version":1,"states":[{"sourceId":1,"url":"https://x","checksumSha256":"nope"}]}"""
        )
        assertEquals("", bad[0].checksumSha256)
    }

    @Test fun staleness() {
        assertTrue(SourceSyncLogic.isStale(null, 10_000L, 1_000L))
        assertFalse(SourceSyncLogic.isStale(state().copy(lastSuccessAt = 9_500L), 10_000L, 1_000L))
        assertTrue(SourceSyncLogic.isStale(state().copy(lastSuccessAt = 1_000L), 10_000L, 1_000L))
    }

    // ---- Self-update ----

    @Test fun versionCompare() {
        assertTrue(SelfUpdateLogic.isNewer("v1.2.0", "1.1.1"))
        assertTrue(SelfUpdateLogic.isNewer("1.1.2", "1.1.1"))
        assertFalse(SelfUpdateLogic.isNewer("1.1.1", "1.1.1"))
        assertFalse(SelfUpdateLogic.isNewer("1.0.9", "1.1.1"))
        assertFalse(SelfUpdateLogic.isNewer("garbage", "1.1.1"))
        assertEquals(0, SelfUpdateLogic.compareVersions("v2", "2.0.0"))
        assertNull(SelfUpdateLogic.parseVersion("1.x.0"))
    }

    private fun releaseJson(
        apkUrl: String = "https://github.com/Tawffik/My-app-/releases/download/v1.2.0/CyberOS-v1.2.0.apk",
        digest: String = "sha256:" + "a".repeat(64),
        htmlUrl: String = "https://github.com/Tawffik/My-app-/releases/tag/v1.2.0",
        size: Long = 12_000_000L
    ) = """
        {"tag_name":"v1.2.0","name":"CyberOS 1.2.0","html_url":"$htmlUrl",
         "published_at":"2026-12-27T00:00:00Z","draft":false,
         "assets":[{"name":"notes.txt","browser_download_url":"$apkUrl","size":10},
                   {"name":"CyberOS-v1.2.0.apk","browser_download_url":"$apkUrl",
                    "size":$size,"digest":"$digest"}]}
    """.trimIndent()

    @Test fun parseReleaseValid() {
        val r = SelfUpdateLogic.parseRelease(releaseJson())
        assertNotNull(r)
        assertEquals("1.2.0", r!!.version)
        assertEquals("a".repeat(64), r.apkSha256)
        assertTrue(SelfUpdateLogic.isNewer(r.version, "1.1.1"))
        // Cached copy re-validates.
        assertEquals(r, SelfUpdateLogic.decodeRelease(SelfUpdateLogic.encodeRelease(r)))
    }

    @Test fun parseReleaseRejectsForeignOrMalformed() {
        assertNull(SelfUpdateLogic.parseRelease(releaseJson(apkUrl = "https://evil.example/x.apk")))
        assertNull(SelfUpdateLogic.parseRelease(releaseJson(htmlUrl = "https://evil.example/releases/tag/v9")))
        assertNull(SelfUpdateLogic.parseRelease(releaseJson(digest = "sha256:nothex")))
        assertNull(SelfUpdateLogic.parseRelease(releaseJson(size = 0L)))
        assertNull(SelfUpdateLogic.parseRelease(releaseJson(size = SelfUpdateLogic.MAX_APK_BYTES + 1)))
        assertNull(SelfUpdateLogic.parseRelease("not json"))
        assertNull(SelfUpdateLogic.parseRelease("""{"tag_name":"v9","html_url":"https://github.com/Tawffik/My-app-/releases/tag/v9","assets":[]}"""))
    }

    @Test fun parseReleaseListPicksHighestIncludingPrerelease() {
        // GitHub list is newest-first; every CyberOS build is a pre-release,
        // so /releases/latest would miss it. Highest version must win.
        val older = releaseJson().replace("v1.2.0", "v1.1.2").replace("1.2.0", "1.1.2")
        val newer = releaseJson()
        val r = SelfUpdateLogic.parseReleaseList("[$older,$newer]")
        assertNotNull(r)
        assertEquals("1.2.0", r!!.version)
        assertNull(SelfUpdateLogic.parseReleaseList("[]"))
        assertNull(SelfUpdateLogic.parseReleaseList("not json"))
    }

    @Test fun verifyChecksum() {
        val sha = SourceSyncLogic.sha256Hex("apk-bytes")
        assertTrue(SelfUpdateLogic.verifyChecksum("apk-bytes".toByteArray(), sha))
        assertFalse(SelfUpdateLogic.verifyChecksum("tampered".toByteArray(), sha))
        assertFalse(SelfUpdateLogic.verifyChecksum("apk-bytes".toByteArray(), ""))
    }

    @Test fun decodeReleaseRejectsTamperedCache() {
        val r = ReleaseInfo(
            "v9.9.9", "9.9.9", "x", "https://evil.example/releases/tag/v9",
            "", "x.apk", "https://evil.example/x.apk", 100L, ""
        )
        assertNull(SelfUpdateLogic.decodeRelease(SelfUpdateLogic.encodeRelease(r)))
    }
}
