package com.example.data.model

enum class LogSeverity(val code: String, val label: String, val priority: Int) {
    FATAL("F", "FATAL", 6),
    ANR("ANR", "ANR", 5),
    ERROR("E", "ERROR", 4),
    STRICTMODE("SM", "STRICT", 3),
    WARNING("W", "WARN", 2),
    INFO("I", "INFO", 1),
    DEBUG("D", "DEBUG", 0),
    VERBOSE("V", "VERB", -1);

    companion object {
        fun fromCode(code: String): LogSeverity = when (code.uppercase()) {
            "F", "A" -> FATAL
            "E" -> ERROR
            "W" -> WARNING
            "I" -> INFO
            "D" -> DEBUG
            "V" -> VERBOSE
            else -> INFO
        }
    }
}

enum class AiLanguage(val code: String, val displayLabel: String) {
    BENGALI("bn", "বাংলা"),
    ENGLISH("en", "English")
}

data class LogEntry(
    val id: Int,
    val timestamp: String,
    val pid: String,
    val tid: String,
    val severity: LogSeverity,
    val tag: String,
    val message: String,
    val stackTrace: List<String> = emptyList(),
    val exceptionType: String? = null
) {
    val fullText: String
        get() = buildString {
            if (timestamp.isNotBlank()) append("$timestamp ")
            if (pid.isNotBlank() && tid.isNotBlank()) append("$pid $tid ")
            append("${severity.code} $tag: $message")
            stackTrace.forEach { line ->
                append('\n')
                append(line)
            }
        }
}

data class DeviceProperties(
    val model: String? = null,
    val manufacturer: String? = null,
    val sdkInt: String? = null,
    val androidVersion: String? = null,
    val ramTotal: String? = null,
    val abi: String? = null,
    val packageName: String? = null,
    val fingerprint: String? = null,
    val extras: Map<String, String> = emptyMap()
) {
    val hasAny: Boolean
        get() = listOf(model, manufacturer, sdkInt, androidVersion, ramTotal, abi, packageName, fingerprint)
            .any { !it.isNullOrBlank() } || extras.isNotEmpty()

    fun toShortSummary(): String {
        val parts = mutableListOf<String>()
        val device = listOfNotNull(manufacturer, model).joinToString(" ").trim()
        if (device.isNotBlank()) parts.add(device)
        if (!androidVersion.isNullOrBlank() || !sdkInt.isNullOrBlank()) {
            val ver = buildString {
                if (!androidVersion.isNullOrBlank()) append("Android $androidVersion")
                if (!sdkInt.isNullOrBlank()) {
                    if (isNotEmpty()) append(" ")
                    append("(API $sdkInt)")
                }
            }
            parts.add(ver)
        }
        if (!ramTotal.isNullOrBlank()) parts.add("RAM $ramTotal")
        return parts.joinToString(" • ").ifBlank { "No device props detected" }
    }
}

data class ParsedLogSummary(
    val entries: List<LogEntry> = emptyList(),
    val deviceProperties: DeviceProperties = DeviceProperties(),
    val severityCounts: Map<LogSeverity, Int> = emptyMap(),
    val totalLines: Int = 0
) {
    val criticalCount: Int
        get() = (severityCounts[LogSeverity.FATAL] ?: 0) +
            (severityCounts[LogSeverity.ANR] ?: 0) +
            (severityCounts[LogSeverity.ERROR] ?: 0)

    val warningAndPolicyCount: Int
        get() = (severityCounts[LogSeverity.WARNING] ?: 0) +
            (severityCounts[LogSeverity.STRICTMODE] ?: 0)
}

data class LineInsight(
    val fileOrClass: String,
    val lineNumber: String,
    val issue: String
)

data class CodeFix(
    val title: String,
    val language: String,
    val explanation: String,
    val codeSnippet: String
)

data class AiDiagnosis(
    val title: String,
    val severityRating: String,
    val confidence: String,
    val executiveSummary: String,
    val rootCause: String,
    val lineInsights: List<LineInsight>,
    val codeFixes: List<CodeFix>,
    val qaChecklist: List<String>,
    val preventionTips: List<String>,
    val modelUsed: String = "gemini-4-hydrogen"
)

data class SampleLogPreset(
    val id: String,
    val title: String,
    val badge: String,
    val description: String,
    val rawLog: String
)

enum class ReportStatus(val label: String) {
    OPEN("OPEN"),
    FIXED("FIXED"),
    IGNORED("IGNORED");

    fun next(): ReportStatus = when (this) {
        OPEN -> FIXED
        FIXED -> IGNORED
        IGNORED -> OPEN
    }

    companion object {
        fun fromStorage(raw: String?): ReportStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)
