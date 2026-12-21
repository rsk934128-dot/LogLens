package com.example.data.parser

data class RedactionResult(
    val sanitizedText: String,
    val totalCount: Int,
    val breakdown: Map<String, Int>
)

object LogRedactor {

    private data class Rule(
        val label: String,
        val regex: Regex,
        val transform: (MatchResult) -> String
    )

    private val rules = listOf(
        // Authorization Bearer headers
        Rule(
            label = "Bearer token",
            regex = Regex("""(?i)\b(Bearer)\s+[A-Za-z0-9\-._~+/]+=*"""),
            transform = { m -> "${m.groupValues[1]} [REDACTED_TOKEN]" }
        ),
        // JWT tokens (three base64url segments starting with eyJ)
        Rule(
            label = "JWT",
            regex = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}"""),
            transform = { "[REDACTED_JWT]" }
        ),
        // Common provider API keys (Google AIza, OpenAI sk-, GitHub ghp_, AWS AKIA, Slack xox*)
        Rule(
            label = "API key",
            regex = Regex("""\b(?:AIza[0-9A-Za-z_-]{20,}|sk-[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{20,}|AKIA[0-9A-Z]{16}|xox[baprs]-[A-Za-z0-9-]{16,})"""),
            transform = { "[REDACTED_API_KEY]" }
        ),
        // Key/value secret assignments
        Rule(
            label = "Secret",
            regex = Regex("""(?i)\b(api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|password|passwd|auth[_-]?token|secret)\s*([:=])\s*["']?([^\s"',;}&]{4,})["']?"""),
            transform = { m -> "${m.groupValues[1]}${m.groupValues[2]}[REDACTED_SECRET]" }
        ),
        // Email addresses
        Rule(
            label = "Email",
            regex = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b"""),
            transform = { "[REDACTED_EMAIL]" }
        ),
        // Credit card / long 13-19 digit account sequences (only when grouped or clearly numeric)
        Rule(
            label = "Card/ID",
            regex = Regex("""\b(?:\d{4}[-\s]){3}\d{4}\b"""),
            transform = { "[REDACTED_NUMBER]" }
        )
    )

    fun redact(rawText: String, customPatterns: Collection<String> = emptyList()): RedactionResult {
        if (rawText.isEmpty()) {
            return RedactionResult(rawText, 0, emptyMap())
        }
        var current = rawText
        var total = 0
        val breakdown = linkedMapOf<String, Int>()

        for (rule in rules) {
            var ruleHits = 0
            current = rule.regex.replace(current) { match ->
                ruleHits++
                rule.transform(match)
            }
            if (ruleHits > 0) {
                breakdown[rule.label] = ruleHits
                total += ruleHits
            }
        }

        var customHits = 0
        for (rawPattern in customPatterns) {
            val pattern = rawPattern.trim()
            if (pattern.isEmpty()) continue
            val regex = compileCustomPattern(pattern)
            current = regex.replace(current) {
                customHits++
                "[REDACTED_CUSTOM]"
            }
        }
        if (customHits > 0) {
            breakdown["Custom rule"] = customHits
            total += customHits
        }

        return RedactionResult(
            sanitizedText = current,
            totalCount = total,
            breakdown = breakdown
        )
    }

    fun compileCustomPattern(pattern: String): Regex {
        return runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }
            .getOrElse { Regex(Regex.escape(pattern), RegexOption.IGNORE_CASE) }
    }

    fun isValidRegex(pattern: String): Boolean {
        return runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.isSuccess
    }

    fun previewSummary(result: RedactionResult): String {
        if (result.totalCount == 0) return "No sensitive tokens detected"
        return result.breakdown.entries.joinToString(" • ") { "${it.value} ${it.key}" }
    }
}

