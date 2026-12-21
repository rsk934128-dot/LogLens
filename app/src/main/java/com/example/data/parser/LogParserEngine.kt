package com.example.data.parser

import com.example.data.model.AiDiagnosis
import com.example.data.model.ChatMessage
import com.example.data.model.CodeFix
import com.example.data.model.DeviceProperties
import com.example.data.model.LineInsight
import com.example.data.model.LogEntry
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.zip.ZipInputStream

object LogParserEngine {

    // Threadtime: 12-20 08:04:05.118  3210  3310 E HttpClient: java.net.SocketTimeoutException
    private val THREADTIME_REGEX = Regex(
        """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFA])\s+([^:]+?)\s*:\s*(.*)$"""
    )

    // Brief: E/HttpClient( 3210): message
    private val BRIEF_REGEX = Regex(
        """^([VDIWEFA])/([^(\s]+)\s*\(\s*(\d+)\)\s*:\s*(.*)$"""
    )

    // Time: 12-20 08:04:05.118 E/HttpClient( 3210): message
    private val TIME_REGEX = Regex(
        """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEFA])/([^(\s]+)\s*\(\s*(\d+)\)\s*:\s*(.*)$"""
    )

    // System property: [ro.build.version.sdk]: [35] or ro.build.version.sdk=35
    private val PROP_BRACKET_REGEX = Regex("""^\[([^\]]+)\]\s*:\s*\[([^\]]*)\]$""")
    private val PROP_KV_REGEX = Regex("""^([a-zA-Z0-9._-]+)\s*[:=]\s*(.+)$""")

    private val EXCEPTION_REGEX = Regex(
        """([a-zA-Z0-9_.]*(?:Exception|Error|Throwable|ANR|Violation))(?::\s*.*)?"""
    )

    private val STACK_LINE_REGEX = Regex(
        """^\s*(?:at\s+[\w.$<>]+\(.*\)|Caused by:.*|\.{3}\s+\d+\s+more|Suppressed:.*|native:\s+.*|#\d+\s+pc\s+.*)"""
    )

    private val PACKAGE_REGEX = Regex("""(?:Process|ANR in|package)[:\s]+([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)+)""")

    fun parseLogcat(rawLog: String): ParsedLogSummary {
        val lines = rawLog.lines()
        if (rawLog.isBlank()) {
            return ParsedLogSummary(totalLines = 0)
        }

        val entries = mutableListOf<LogEntry>()
        val props = mutableMapOf<String, String>()
        var detectedPackage: String? = null
        var nextId = 1

        fun appendStackLine(line: String) {
            if (entries.isNotEmpty()) {
                val last = entries.last()
                val exMatch = if (last.exceptionType == null) EXCEPTION_REGEX.find(line) else null
                entries[entries.lastIndex] = last.copy(
                    stackTrace = last.stackTrace + line.trimEnd(),
                    exceptionType = last.exceptionType ?: exMatch?.groupValues?.getOrNull(1)?.substringAfterLast('.')
                )
            }
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            if (line.isBlank()) continue

            // Extract package hints
            if (detectedPackage == null) {
                PACKAGE_REGEX.find(line)?.groupValues?.getOrNull(1)?.let { pkg ->
                    if (pkg.contains('.') && !pkg.startsWith("android.") && !pkg.startsWith("java.")) {
                        detectedPackage = pkg
                    }
                }
            }

            // Extract system properties
            val propBracket = PROP_BRACKET_REGEX.find(line.trim())
            if (propBracket != null) {
                props[propBracket.groupValues[1].trim()] = propBracket.groupValues[2].trim()
                continue
            }

            val trimmed = line.trim()
            if (trimmed.startsWith("ro.") || trimmed.startsWith("MemTotal") ||
                trimmed.startsWith("Device Model") || trimmed.startsWith("RAM") ||
                trimmed.startsWith("Android Version") || trimmed.startsWith("ABI")
            ) {
                val kv = PROP_KV_REGEX.find(trimmed)
                if (kv != null) {
                    props[kv.groupValues[1].trim()] = kv.groupValues[2].trim()
                    continue
                }
            }

            // Check stack trace continuation line before treating as new entry
            if (STACK_LINE_REGEX.containsMatchIn(line) && entries.isNotEmpty()) {
                appendStackLine(line)
                continue
            }

            val threadMatch = THREADTIME_REGEX.find(line)
            if (threadMatch != null) {
                val (ts, pid, tid, sevCode, tag, msg) = threadMatch.destructured
                val severity = classifySeverity(LogSeverity.fromCode(sevCode), tag, msg)
                val exType = extractExceptionName(msg)
                entries.add(
                    LogEntry(
                        id = nextId++,
                        timestamp = ts,
                        pid = pid,
                        tid = tid,
                        severity = severity,
                        tag = tag.trim(),
                        message = msg.trim(),
                        exceptionType = exType
                    )
                )
                continue
            }

            val timeMatch = TIME_REGEX.find(line)
            if (timeMatch != null) {
                val (ts, sevCode, tag, pid, msg) = timeMatch.destructured
                val severity = classifySeverity(LogSeverity.fromCode(sevCode), tag, msg)
                entries.add(
                    LogEntry(
                        id = nextId++,
                        timestamp = ts,
                        pid = pid,
                        tid = "",
                        severity = severity,
                        tag = tag.trim(),
                        message = msg.trim(),
                        exceptionType = extractExceptionName(msg)
                    )
                )
                continue
            }

            val briefMatch = BRIEF_REGEX.find(line)
            if (briefMatch != null) {
                val (sevCode, tag, pid, msg) = briefMatch.destructured
                val severity = classifySeverity(LogSeverity.fromCode(sevCode), tag, msg)
                entries.add(
                    LogEntry(
                        id = nextId++,
                        timestamp = "",
                        pid = pid,
                        tid = "",
                        severity = severity,
                        tag = tag.trim(),
                        message = msg.trim(),
                        exceptionType = extractExceptionName(msg)
                    )
                )
                continue
            }

            // Standalone exception header or unstructured crash text
            val isExceptionLine = trimmed.contains("FATAL EXCEPTION") ||
                trimmed.contains("ANR in") ||
                trimmed.contains("StrictMode policy violation") ||
                EXCEPTION_REGEX.containsMatchIn(trimmed)

            if (isExceptionLine) {
                val severity = classifySeverity(LogSeverity.ERROR, "CrashTrace", trimmed)
                entries.add(
                    LogEntry(
                        id = nextId++,
                        timestamp = "",
                        pid = "",
                        tid = "",
                        severity = severity,
                        tag = inferTag(trimmed),
                        message = trimmed,
                        exceptionType = extractExceptionName(trimmed)
                    )
                )
            } else if (entries.isNotEmpty() && (line.startsWith("  ") || line.startsWith("\t"))) {
                appendStackLine(line)
            }
        }

        // If user pasted free-form text without standard logcat headers, create a single entry so UI stays helpful
        if (entries.isEmpty() && rawLog.isNotBlank() && props.isEmpty()) {
            val firstLine = lines.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            val rest = lines.drop(1).filter { it.isNotBlank() }
            entries.add(
                LogEntry(
                    id = 1,
                    timestamp = "",
                    pid = "",
                    tid = "",
                    severity = classifySeverity(LogSeverity.INFO, "RawInput", rawLog),
                    tag = "RawInput",
                    message = firstLine.take(240),
                    stackTrace = rest.take(80),
                    exceptionType = extractExceptionName(rawLog)
                )
            )
        }

        val severityCounts = entries.groupingBy { it.severity }.eachCount()
        val deviceProperties = buildDeviceProperties(props, detectedPackage)

        return ParsedLogSummary(
            entries = entries,
            deviceProperties = deviceProperties,
            severityCounts = severityCounts,
            totalLines = lines.size
        )
    }

    private fun classifySeverity(base: LogSeverity, tag: String, message: String): LogSeverity {
        val combined = "$tag $message"
        return when {
            combined.contains("FATAL EXCEPTION", ignoreCase = true) ||
                combined.contains("SIGSEGV", ignoreCase = true) ||
                combined.contains("SIGABRT", ignoreCase = true) ||
                base == LogSeverity.FATAL -> LogSeverity.FATAL

            combined.contains("ANR in", ignoreCase = true) ||
                combined.contains("Input dispatching timed out", ignoreCase = true) ||
                combined.contains("Application Not Responding", ignoreCase = true) -> LogSeverity.ANR

            combined.contains("StrictMode", ignoreCase = true) ||
                combined.contains("DiskReadViolation", ignoreCase = true) ||
                combined.contains("DiskWriteViolation", ignoreCase = true) ||
                combined.contains("NetworkOnMainThreadException", ignoreCase = true) -> LogSeverity.STRICTMODE

            else -> base
        }
    }

    private fun inferTag(line: String): String = when {
        line.contains("FATAL EXCEPTION", ignoreCase = true) -> "AndroidRuntime"
        line.contains("ANR in", ignoreCase = true) -> "ActivityManager"
        line.contains("StrictMode", ignoreCase = true) -> "StrictMode"
        else -> "StackTrace"
    }

    private fun extractExceptionName(text: String): String? {
        return EXCEPTION_REGEX.find(text)?.groupValues?.getOrNull(1)?.substringAfterLast('.')
    }

    private fun buildDeviceProperties(
        props: Map<String, String>,
        detectedPackage: String?
    ): DeviceProperties {
        val consumedKeys = setOf(
            "ro.product.model", "Device Model",
            "ro.product.manufacturer", "ro.product.brand",
            "ro.build.version.sdk",
            "ro.build.version.release", "Android Version",
            "MemTotal", "RAM",
            "ro.product.cpu.abi", "ABI",
            "ro.build.fingerprint"
        )
        val extras = props.filterKeys { it !in consumedKeys }.toMap().let { map ->
            if (map.size > 12) map.entries.take(12).associate { it.key to it.value } else map
        }
        return DeviceProperties(
            model = props["ro.product.model"] ?: props["Device Model"],
            manufacturer = props["ro.product.manufacturer"] ?: props["ro.product.brand"],
            sdkInt = props["ro.build.version.sdk"],
            androidVersion = props["ro.build.version.release"] ?: props["Android Version"],
            ramTotal = props["MemTotal"] ?: props["RAM"],
            abi = props["ro.product.cpu.abi"] ?: props["ABI"],
            packageName = detectedPackage,
            fingerprint = props["ro.build.fingerprint"],
            extras = extras
        )
    }

    fun readZipContent(inputStream: InputStream, maxChars: Int = 180_000): String {
        val builder = StringBuilder()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && builder.length < maxChars) {
                val lower = entry.name.lowercase()
                val isSupportedText = !entry.isDirectory &&
                    (lower.endsWith(".log") || lower.endsWith(".txt") || lower.endsWith(".prop") ||
                        lower.endsWith(".trace") || lower.endsWith(".anr"))
                if (isSupportedText) {
                    builder.appendLine("===== FILE: ${entry.name} =====")
                    val buffer = ByteArray(4096)
                    var read: Int
                    while (zis.read(buffer).also { read = it } != -1 && builder.length < maxChars) {
                        val remaining = maxChars - builder.length
                        val chunk = String(buffer, 0, read, Charsets.UTF_8)
                        builder.append(chunk.take(remaining))
                    }
                    builder.appendLine()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return builder.toString()
    }

    fun severityCountsToJson(counts: Map<LogSeverity, Int>): String {
        val obj = JSONObject()
        counts.forEach { (sev, count) -> obj.put(sev.name, count) }
        return obj.toString()
    }

    fun severityCountsFromJson(json: String): Map<LogSeverity, Int> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = mutableMapOf<LogSeverity, Int>()
            LogSeverity.entries.forEach { sev ->
                if (obj.has(sev.name)) {
                    result[sev] = obj.optInt(sev.name, 0)
                }
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    fun diagnosisToJson(diagnosis: AiDiagnosis): String {
        val obj = JSONObject()
        obj.put("title", diagnosis.title)
        obj.put("severityRating", diagnosis.severityRating)
        obj.put("confidence", diagnosis.confidence)
        obj.put("executiveSummary", diagnosis.executiveSummary)
        obj.put("rootCause", diagnosis.rootCause)
        obj.put("modelUsed", diagnosis.modelUsed)

        val insightsArr = JSONArray()
        diagnosis.lineInsights.forEach { item ->
            insightsArr.put(
                JSONObject()
                    .put("fileOrClass", item.fileOrClass)
                    .put("lineNumber", item.lineNumber)
                    .put("issue", item.issue)
            )
        }
        obj.put("lineInsights", insightsArr)

        val fixesArr = JSONArray()
        diagnosis.codeFixes.forEach { fix ->
            fixesArr.put(
                JSONObject()
                    .put("title", fix.title)
                    .put("language", fix.language)
                    .put("explanation", fix.explanation)
                    .put("codeSnippet", fix.codeSnippet)
            )
        }
        obj.put("codeFixes", fixesArr)

        obj.put("qaChecklist", JSONArray(diagnosis.qaChecklist))
        obj.put("preventionTips", JSONArray(diagnosis.preventionTips))
        return obj.toString()
    }

    fun diagnosisFromJson(json: String): AiDiagnosis? {
        if (json.isBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val insightsArr = obj.optJSONArray("lineInsights") ?: JSONArray()
            val insights = (0 until insightsArr.length()).map { i ->
                val item = insightsArr.getJSONObject(i)
                LineInsight(
                    fileOrClass = item.optString("fileOrClass"),
                    lineNumber = item.optString("lineNumber"),
                    issue = item.optString("issue")
                )
            }

            val fixesArr = obj.optJSONArray("codeFixes") ?: JSONArray()
            val fixes = (0 until fixesArr.length()).map { i ->
                val item = fixesArr.getJSONObject(i)
                CodeFix(
                    title = item.optString("title"),
                    language = item.optString("language", "kotlin"),
                    explanation = item.optString("explanation"),
                    codeSnippet = item.optString("codeSnippet")
                )
            }

            val qaArr = obj.optJSONArray("qaChecklist") ?: JSONArray()
            val qaList = (0 until qaArr.length()).map { qaArr.optString(it) }

            val tipsArr = obj.optJSONArray("preventionTips") ?: JSONArray()
            val tipsList = (0 until tipsArr.length()).map { tipsArr.optString(it) }

            AiDiagnosis(
                title = obj.optString("title", "Diagnostic Report"),
                severityRating = obj.optString("severityRating", "HIGH"),
                confidence = obj.optString("confidence", "High"),
                executiveSummary = obj.optString("executiveSummary"),
                rootCause = obj.optString("rootCause"),
                lineInsights = insights,
                codeFixes = fixes,
                qaChecklist = qaList,
                preventionTips = tipsList,
                modelUsed = obj.optString("modelUsed", "gemini-4-hydrogen")
            )
        }.getOrNull()
    }

    fun chatMessagesToJson(messages: List<ChatMessage>): String {
        if (messages.isEmpty()) return ""
        val arr = JSONArray()
        messages.forEach { msg ->
            arr.put(
                JSONObject()
                    .put("id", msg.id)
                    .put("isUser", msg.isUser)
                    .put("text", msg.text)
                    .put("timestampMs", msg.timestampMs)
            )
        }
        return arr.toString()
    }

    fun chatMessagesFromJson(json: String): List<ChatMessage> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ChatMessage(
                    id = obj.optLong("id", (i + 1).toLong()),
                    isUser = obj.optBoolean("isUser", false),
                    text = obj.optString("text"),
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }
}
