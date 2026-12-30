package com.cyberos.app

import com.cyberos.app.data.SpacesCodec
import com.cyberos.app.data.SpacesSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class SpacesCodecTest {
    @Test fun parsesEntriesAndGroupsInOrder() {
        val snap = SpacesCodec.parse(
            """{"generatedAt":"2026-12-30","source":"test","spaces":[
              {"name":"Writeups","slug":"writeups","group":"Library","status":"238 items"},
              {"name":"Study Hub","slug":"study-hub","group":"Study","status":"11 modules"},
              {"name":"Library","slug":"library","group":"Library","status":"733 skills"}
            ]}"""
        )
        assertEquals("2026-12-30", snap.generatedAt)
        assertEquals(listOf("writeups", "study-hub", "library"), snap.spaces.map { it.slug })
        assertEquals(
            listOf("Library" to 2, "Study" to 1),
            SpacesCodec.grouped(snap.spaces).map { it.first to it.second.size }
        )
    }

    @Test fun dropsBlankAndDuplicateSlugsAndDefaultsGroup() {
        val snap = SpacesCodec.parse(
            """{"spaces":[
              {"name":"A","slug":"a","status":"x"},
              {"name":"A again","slug":"a","group":"G","status":"y"},
              {"name":"","slug":"blank-name","group":"G","status":"z"},
              {"name":"No slug","slug":" ","group":"G","status":"z"}
            ]}"""
        )
        assertEquals(1, snap.spaces.size)
        assertEquals("Other", snap.spaces[0].group)
    }

    @Test fun missingSpacesArrayIsEmptySnapshot() {
        assertEquals(SpacesSnapshot.EMPTY, SpacesCodec.parse("""{"generatedAt":"x"}"""))
    }
}
