package com.cyberos.app

import com.cyberos.app.data.CuratedWriteupLibrary
import com.cyberos.app.data.NotionCuratedLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Extra seed hygiene on top of NotionCuratedLibraryTest: serialization leftovers and untrimmed fields. */
class NotionLibrarySeedHygieneTest {

    private val all = CuratedWriteupLibrary.WRITEUPS + NotionCuratedLibrary.WRITEUPS + NotionCuratedLibrary.TIPS
    private val junk = Regex("""(^|\s)(null|undefined|nan)(\s|$)""", RegexOption.IGNORE_CASE)

    @Test
    fun noEntryHasNullOrUndefinedTextInVisibleFields() {
        for (e in all) {
            assertFalse("junk in title: ${e.title}", junk.containsMatchIn(e.title))
            assertFalse("junk in summary: ${e.title}", junk.containsMatchIn(e.summary))
        }
    }

    @Test
    fun fieldsAreTrimmedAndTagsAreNotBlankOrDuplicated() {
        for (e in all) {
            assertEquals("title not trimmed: '${e.title}'", e.title.trim(), e.title)
            assertEquals("link not trimmed: '${e.link}'", e.link.trim(), e.link)
            assertTrue("blank tag on ${e.title}", e.tags.none { it.isBlank() })
            assertEquals("duplicate tags on ${e.title}", e.tags.size, e.tags.toSet().size)
        }
    }
}
