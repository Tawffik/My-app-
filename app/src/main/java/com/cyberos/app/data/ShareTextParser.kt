package com.cyberos.app.data

/**
 * Parses text shared into CyberOS from other apps. The receiver is
 * exported, so input is untrusted: https-only links (UrlPolicy), bounded
 * title/URL, and the first *valid* https link wins.
 */
object ShareTextParser {

    private val URL_REGEX = Regex("(https://\\S+)", RegexOption.IGNORE_CASE)

    const val MAX_TITLE = 140
    const val MAX_INPUT = 10_000

    data class ParsedShare(val title: String, val url: String)

    fun parse(sharedText: String, sharedSubject: String? = null): ParsedShare {
        val text = sharedText.take(MAX_INPUT).trim()
        var url = ""
        for (match in URL_REGEX.findAll(text)) {
            val candidate = match.value.trimEnd('.', ',', ')', ']', '"', '\'')
            if (candidate.length <= UrlPolicy.MAX_URL_LENGTH && UrlPolicy.isHttpsUrl(candidate)) {
                url = candidate
                break
            }
        }
        val withoutUrl = if (url.isNotBlank()) text.replace(url, "").trim() else text

        val title = when {
            !sharedSubject.isNullOrBlank() -> sharedSubject.trim().take(MAX_TITLE)
            withoutUrl.isNotBlank() -> withoutUrl.take(MAX_TITLE)
            url.isNotBlank() -> url.take(MAX_TITLE)
            else -> "Untitled"
        }
        return ParsedShare(title, url)
    }
}
