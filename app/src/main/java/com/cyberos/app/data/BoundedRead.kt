package com.cyberos.app.data

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Bounded stream reads (pentest 2026-12-27 #5/#6/#10/#11). Remote feeds,
 * backup files and API responses are untrusted-sized; an unbounded
 * readText()/string()/readBytes() is an OOM from a hostile payload.
 * Returns null when the cap is exceeded instead of a truncated value, so
 * callers reject rather than parse a silently-cut document.
 */
object BoundedRead {

    fun bytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun text(input: InputStream, maxBytes: Int): String? =
        bytes(input, maxBytes)?.toString(Charsets.UTF_8)
}
