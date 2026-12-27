package com.cyberos.app

import com.cyberos.app.data.ImportValidation
import com.cyberos.app.data.LocalLibraryLogic
import com.cyberos.app.data.LocalMediaItem
import com.cyberos.app.data.LocalMediaKind
import org.junit.Assert.*
import org.junit.Test

class LocalLibraryTest {

    private val uri = "content://com.android.externalstorage.documents/document/primary%3ACourse%2F01.mp4"

    @Test fun acceptsVideoAudioDocument() {
        val v = LocalLibraryLogic.validate(uri, "01_Intro-to-IDOR.mp4", "video/mp4", 500_000_000L)
        assertTrue(v is ImportValidation.Ok)
        assertEquals(LocalMediaKind.VIDEO, (v as ImportValidation.Ok).kind)
        assertEquals("01 Intro to IDOR", v.title)
        assertTrue(LocalLibraryLogic.validate(uri, "lesson.mp3", "audio/mpeg", 10_000_000L) is ImportValidation.Ok)
        assertTrue(LocalLibraryLogic.validate(uri, "notes.pdf", "application/pdf", 1_000_000L) is ImportValidation.Ok)
        assertTrue(LocalLibraryLogic.validate(uri, "lab.md", "text/markdown", 10_000L) is ImportValidation.Ok)
        // Unknown size from provider is allowed.
        assertTrue(LocalLibraryLogic.validate(uri, "big.mkv", "video/x-matroska", -1L) is ImportValidation.Ok)
    }

    @Test fun rejectsPathTraversalAndNonContentUri() {
        assertTrue(LocalLibraryLogic.validate(uri, "../secret.mp4", "video/mp4", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate(uri, "a/b.mp4", "video/mp4", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate("file:///sdcard/x.mp4", "x.mp4", "video/mp4", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate("https://example.com/x.mp4", "x.mp4", "video/mp4", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate(uri, "", "video/mp4", 1L) is ImportValidation.Rejected)
    }

    @Test fun rejectsExecutableAndMimeMismatch() {
        assertTrue(LocalLibraryLogic.validate(uri, "payload.apk", "application/vnd.android.package-archive", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate(uri, "run.sh", "text/x-shellscript", 1L) is ImportValidation.Rejected)
        // Renamed executable claiming to be a video via extension but not MIME.
        assertTrue(LocalLibraryLogic.validate(uri, "movie.mp4", "application/x-msdownload", 1L) is ImportValidation.Rejected)
        assertTrue(LocalLibraryLogic.validate(uri, "archive.zip", "application/zip", 1L) is ImportValidation.Rejected)
    }

    @Test fun rejectsOversizePerKind() {
        assertTrue(
            LocalLibraryLogic.validate(uri, "huge.mp4", "video/mp4", LocalLibraryLogic.MAX_VIDEO_BYTES + 1)
                is ImportValidation.Rejected
        )
        assertTrue(
            LocalLibraryLogic.validate(uri, "huge.pdf", "application/pdf", LocalLibraryLogic.MAX_DOCUMENT_BYTES + 1)
                is ImportValidation.Rejected
        )
    }

    private fun item(
        positionMs: Long = 0L, durationMs: Long = 600_000L,
        completed: Boolean = false, lastPlayedAt: Long = 0L, addedAt: Long = 0L, id: Long = 1L
    ) = LocalMediaItem(
        id = id, uri = uri, displayName = "01.mp4", title = "01",
        kind = LocalMediaKind.VIDEO, mimeType = "video/mp4", sizeBytes = 100L,
        durationMs = durationMs, addedAt = addedAt, lastPlayedAt = lastPlayedAt,
        positionMs = positionMs, completed = completed
    )

    @Test fun progressAndResume() {
        assertEquals(0, LocalLibraryLogic.progressPercent(item()))
        assertEquals(50, LocalLibraryLogic.progressPercent(item(positionMs = 300_000L)))
        assertEquals(100, LocalLibraryLogic.progressPercent(item(completed = true)))
        assertEquals(0L, LocalLibraryLogic.resumePositionMs(item(positionMs = 3_000L)))
        assertEquals(298_000L, LocalLibraryLogic.resumePositionMs(item(positionMs = 300_000L)))
        // Finished (within last 10s / past 95%) restarts from the beginning.
        assertEquals(0L, LocalLibraryLogic.resumePositionMs(item(positionMs = 595_000L)))
        assertEquals(0L, LocalLibraryLogic.resumePositionMs(item(positionMs = 300_000L, completed = true)))
    }

    @Test fun withProgressMarksFinishedAndClamps() {
        val mid = LocalLibraryLogic.withProgress(item(), 300_000L, 600_000L, 1234L)
        assertFalse(mid.completed)
        assertEquals(1234L, mid.lastPlayedAt)
        val end = LocalLibraryLogic.withProgress(item(), 999_999L, 600_000L, 1234L)
        assertEquals(600_000L, end.positionMs)
        assertTrue(end.completed)
    }

    @Test fun sortInProgressFirstCompletedLast() {
        val done = item(id = 1, completed = true, lastPlayedAt = 900L)
        val fresh = item(id = 2, addedAt = 800L)
        val watching = item(id = 3, positionMs = 10_000L, lastPlayedAt = 100L)
        val sorted = LocalLibraryLogic.sortLibrary(listOf(done, fresh, watching))
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
    }

    @Test fun codecRoundTripDropsBadEntries() {
        val items = listOf(item(positionMs = 42_000L).copy(courseName = "IDOR Course"))
        val decoded = LocalLibraryLogic.decode(LocalLibraryLogic.encode(items))
        assertEquals(1, decoded.size)
        assertEquals(42_000L, decoded[0].positionMs)
        assertEquals("IDOR Course", decoded[0].courseName)
        assertTrue(LocalLibraryLogic.decode("garbage").isEmpty())
        assertTrue(
            LocalLibraryLogic.decode(
                """{"version":1,"items":[{"id":1,"uri":"file:///etc/passwd","kind":"VIDEO"}]}"""
            ).isEmpty()
        )
    }

    @Test fun formattingAndSanitizing() {
        assertEquals("unknown size", LocalLibraryLogic.formatSize(-1L))
        assertEquals("1.0 MB", LocalLibraryLogic.formatSize(1024L * 1024))
        assertEquals("1:02:03", LocalLibraryLogic.formatDuration(3_723_000L))
        assertEquals("2:03", LocalLibraryLogic.formatDuration(123_000L))
        assertEquals("Web Hacking 101", LocalLibraryLogic.sanitizeCourseName("Web/Hacking\\101"))
    }
}
