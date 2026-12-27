package com.cyberos.app.data

/**
 * History redaction (pentest 2026-12-27 #2). Redacting only the current
 * message leaks on the next turn: the stored original is replayed as
 * history. Every message that leaves the device is redacted at send time,
 * and RAG context is capped before it is attached.
 */
object AiHistory {

    const val MAX_CONTEXT_CHARS = 8000

    fun redactHistory(messages: List<AiChatMessage>): List<AiChatMessage> =
        messages.map { AiChatMessage(it.role, Redactor.redact(it.content).text) }

    fun capContext(context: String?): String? = context?.take(MAX_CONTEXT_CHARS)
}
