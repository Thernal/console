package io.thernal.console.agent.ui.bridge

import io.thernal.console.agent.AgentRecord

/**
 * Replaces the values of sensitive keys before anything leaves the app: JSON members (`"accessToken": "…"`), query
 * and form parameters (`token=…`) and header lines (`Authorization: …`). A key matches every name containing it,
 * ignoring case, so `token` also covers `access_token` and `refreshToken`.
 */
internal class AgentRedactor(keys: Set<String>) {
    private val name = "[A-Za-z0-9_\\-]*(?:${keys.joinToString("|") { Regex.escape(it) }})[A-Za-z0-9_\\-]*"
    private val sensitiveKey = Regex("^$name$", RegexOption.IGNORE_CASE)

    /**
     * A sensitive JSON member up to the opening quote of its string value. The value itself is scanned by
     * [closingQuote], not matched by a regex: `(?:[^"\\]|\\.)*` recurses once per character on Kotlin/Native and the
     * JVM, and a long token overflows the stack of a worker thread.
     */
    private val stringMember = Regex("(\"$name\"\\s*:\\s*)\"", OPTIONS)
    private val patterns: List<Pair<Regex, String>> = if (keys.isEmpty()) {
        emptyList()
    } else {
        listOf(
            Regex("(\"$name\"\\s*:\\s*)(?![\\s\"\\[{])[^,}\\]\\s]+", OPTIONS) to "$1\"$MASK\"",
            Regex("(\\b$name=)[^&\\s\"]+", OPTIONS) to "$1$MASK",
            Regex("^(\\s*$name\\s*:[ \\t]*)\\S.*$", OPTIONS) to "$1$MASK",
        )
    }

    fun redact(text: String): String {
        if (patterns.isEmpty()) return text
        return patterns.fold(maskStrings(text)) { current, (regex, replacement) -> regex.replace(current, replacement) }
    }

    fun redact(record: AgentRecord): AgentRecord {
        if (patterns.isEmpty()) return record
        return record.copy(
            summary = redact(record.summary),
            detail = record.detail?.let(::redact),
            fields = record.fields.mapValues { (key, value) -> if (sensitiveKey.matches(key)) MASK else redact(value) },
        )
    }

    private fun maskStrings(text: String): String {
        val masked = StringBuilder()
        var copied = 0
        var member = stringMember.find(text)
        while (member != null) {
            val valueStart = member.range.last + 1
            val valueEnd = closingQuote(text = text, start = valueStart) ?: break
            masked.appendRange(value = text, startIndex = copied, endIndex = valueStart).append(MASK)
            copied = valueEnd
            member = stringMember.find(input = text, startIndex = valueEnd + 1)
        }
        if (copied == 0) return text
        return masked.appendRange(value = text, startIndex = copied, endIndex = text.length).toString()
    }

    /** The index of the quote that closes the JSON string starting at [start], or null when the text ends first. */
    private fun closingQuote(
        text: String,
        start: Int,
    ): Int? {
        var index = start
        while (index < text.length) {
            when (text[index]) {
                '"' -> return index
                '\\' -> index += 2
                else -> index++
            }
        }
        return null
    }

    companion object {
        const val MASK = "[redacted]"

        /** Always redacted, whatever the addons register. */
        val DEFAULT_KEYS = setOf(
            "authorization",
            "cookie",
            "password",
            "secret",
            "token",
            "apikey",
            "api_key",
            "api-key",
        )

        private val OPTIONS = setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    }
}
