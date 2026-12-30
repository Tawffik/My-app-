package com.cyberos.app

import com.cyberos.app.data.StoreRegistry
import org.junit.Assert.*
import org.junit.Test

class StoreRegistryTest {
    @Test fun reloadAllRunsEveryStoreAndReportsFailures() {
        val r = StoreRegistry(); val ran = mutableListOf<String>()
        r.register("a") { ran += "a" }
        r.register("bad") { throw IllegalStateException("x") }
        r.register("b") { ran += "b" }
        assertEquals(listOf("bad"), r.reloadAll())
        assertEquals(listOf("a", "b"), ran)
        assertEquals(listOf("a", "bad", "b"), r.names())
    }
    @Test(expected = IllegalArgumentException::class)
    fun duplicateRegistrationRejected() {
        val r = StoreRegistry(); r.register("a") {}; r.register("a") {}
    }
}
