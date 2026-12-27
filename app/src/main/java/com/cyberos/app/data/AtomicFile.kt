package com.cyberos.app.data

import java.io.File

/**
 * Atomic file write: write to a sibling temp file, then rename over the
 * target. A crash/power loss mid-write leaves the previous good file
 * intact instead of a truncated one that loaders read as "empty" and
 * then overwrite. Falls back to a direct write only if rename fails
 * across filesystems (same directory, so it should not).
 */
fun File.writeTextAtomic(text: String) {
    val tmp = File(parentFile, "$name.tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(this)) {
        writeText(text)
        tmp.delete()
    }
}
