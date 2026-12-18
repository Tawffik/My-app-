package com.cyberos.ai

/**
 * Keeps AI text from claiming a vulnerability is confirmed. Pure Kotlin, no Android types.
 * Unless the owner marked the finding verified, assertive phrases are rewritten to hedged ones and the sentence is
 * prefixed with "Possible: ". Hedged text is left alone. The rewrite is idempotent.
 */
object GuardrailFilter {

    data class Result(val text: String, val needsVerification: Boolean)

    const val PREFIX = "Possible: "
    const val BANNER = "AI suggestion, not verified. Treat every claim as a hypothesis until you reproduce it."

    /** The one list of assertive phrases (English, MSA, Egyptian) and their hedged replacements. */
    internal val ASSERTIONS: List<Pair<Regex, String>> = listOf(
        Regex("confirmed vulnerabilit(y|ies)", RegexOption.IGNORE_CASE) to "possible vulnerabilit$1",
        Regex("vulnerabilit(y|ies) (is|are) confirmed", RegexOption.IGNORE_CASE) to "vulnerabilit$1 may exist",
        Regex("\\bis vulnerable\\b", RegexOption.IGNORE_CASE) to "may be vulnerable",
        Regex("\\bare vulnerable\\b", RegexOption.IGNORE_CASE) to "may be vulnerable",
        Regex("\\bexploit works\\b", RegexOption.IGNORE_CASE) to "exploit might work",
        Regex("\\bexploit (is )?successful\\b", RegexOption.IGNORE_CASE) to "exploit might succeed",
        Regex("ثغرة مؤكدة") to "ثغرة محتملة",
        Regex("الثغرة موجودة") to "الثغرة ربما موجودة",
        Regex("(الاستغلال|الـ ?exploit) (شغال|ناجح|يعمل)", RegexOption.IGNORE_CASE) to "الاستغلال ممكن يشتغل",
        Regex("مؤكد أن") to "محتمل أن"
    )

    private val HEDGES = Regex(
        "\\b(possibl[ey]|might|may|could|potential(ly)?|likely|unverified|appears?|seems?|hypothes[ie]s)\\b|محتمل|ممكن|ربما|يبدو|على الأرجح",
        RegexOption.IGNORE_CASE
    )

    private val SPLIT = Regex("(?<=[.!?؟])\\s+|\\n")

    fun apply(text: String, userVerified: Boolean): Result {
        if (text.isEmpty() || userVerified) return Result(text, false)
        var changed = false
        val out = StringBuilder()
        var last = 0
        // Walk the text sentence by sentence, keeping the original separators.
        for (m in SPLIT.findAll(text)) {
            out.append(rewrite(text.substring(last, m.range.first)) { changed = true })
            out.append(m.value)
            last = m.range.last + 1
        }
        out.append(rewrite(text.substring(last)) { changed = true })
        return Result(out.toString(), changed)
    }

    private fun rewrite(sentence: String, onChange: () -> Unit): String {
        if (sentence.isBlank() || sentence.trimStart().startsWith(PREFIX.trim()) || HEDGES.containsMatchIn(sentence)) return sentence
        var s = sentence
        var hit = false
        for ((re, repl) in ASSERTIONS) {
            if (re.containsMatchIn(s)) { s = re.replace(s, repl); hit = true }
        }
        if (!hit) return sentence
        onChange()
        val lead = sentence.length - sentence.trimStart().length
        return s.substring(0, lead) + PREFIX + s.substring(lead)
    }

    /** Copilot output always carries the banner unless the owner verified it. */
    fun wrapCopilot(text: String, userVerified: Boolean): String {
        val r = apply(text, userVerified)
        return if (userVerified) r.text else BANNER + "\n\n" + r.text
    }
}
