package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiDiagnosis
import com.example.data.model.AiLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.CodeFix
import com.example.data.model.LineInsight
import com.example.data.model.ParsedLogSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiDiagnosticSvc"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_PROMPT_LOG_CHARS = 16_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiDiagnosticService {

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short concise diagnostic title (max 8 words)"),
            "severityRating" to Schema.enumeration(
                values = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW"),
                description = "Overall severity rating of the issue"
            ),
            "confidence" to Schema.enumeration(
                values = listOf("High", "Medium", "Low"),
                description = "Confidence level based on available stack trace evidence"
            ),
            "executiveSummary" to Schema.string(description = "1-2 sentence overview of what failed and user impact"),
            "rootCause" to Schema.string(description = "Clear technical root cause analysis explaining why the failure occurred"),
            "lineInsights" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "fileOrClass" to Schema.string(description = "File name or class/method from the trace"),
                        "lineNumber" to Schema.string(description = "Line number or frame identifier if visible"),
                        "issue" to Schema.string(description = "What went wrong at this location")
                    )
                ),
                description = "List of up to 4 pinpointed files/methods/lines from the log"
            ),
            "codeFixes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short title of this fix"),
                        "language" to Schema.string(description = "Programming language, e.g. kotlin or xml"),
                        "explanation" to Schema.string(description = "Why this fix resolves the root cause"),
                        "codeSnippet" to Schema.string(description = "Clean, compilable actionable code fix snippet")
                    )
                ),
                description = "List of 1 to 3 actionable code fixes"
            ),
            "qaChecklist" to Schema.array(
                items = Schema.string(),
                description = "List of 4 to 6 concrete QA verification checklist items to confirm the fix"
            ),
            "preventionTips" to Schema.array(
                items = Schema.string(),
                description = "List of 2 to 4 concise engineering tips to prevent recurrence"
            )
        )
    )

    private val systemInstructionContent = content {
        text(
            "You are LogLens, a senior Android diagnostics and reliability engineer. " +
                "Analyze Logcat outputs, crash stack traces, ANR traces, StrictMode alerts, and system properties accurately. " +
                "Ground every insight strictly in the provided log evidence. Never invent unrelated classes or fake line numbers. " +
                "Keep code snippets idiomatic Kotlin/Jetpack Compose/Android."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = diagnosisSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructionContent
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    suspend fun askFollowUp(
        question: String,
        diagnosis: AiDiagnosis,
        rawLog: String,
        language: AiLanguage,
        history: List<ChatMessage>,
        onDelta: (String) -> Unit
    ): String {
        val langRule = when (language) {
            AiLanguage.BENGALI ->
                "Reply in clear natural Bengali (বাংলা) while keeping technical Android identifiers, API names, and code snippets in English."
            AiLanguage.ENGLISH ->
                "Reply in crisp, concise professional English."
        }
        val contextSeed = """
Active LogLens Diagnosis Context:
Title: ${diagnosis.title} (${diagnosis.severityRating})
Summary: ${diagnosis.executiveSummary}
Root Cause: ${diagnosis.rootCause}
Affected locations: ${diagnosis.lineInsights.joinToString("; ") { "${it.fileOrClass}:${it.lineNumber} - ${it.issue}" }}
Log Excerpt:
${rawLog.take(4000)}

Instruction: $langRule Use fenced ```kotlin code blocks when providing code.
        """.trimIndent()

        val conversationHistory = buildList {
            add(content("user") { text(contextSeed) })
            add(content("model") { text("Understood. I have the full context for '${diagnosis.title}'. Ask your follow-up question.") })
            history.takeLast(12).forEach { msg ->
                add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
            }
        }

        val reply = runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel,
            onPrimaryStart = {},
            onFallbackStart = {}
        ) { model ->
            val chat = model.startChat(history = conversationHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(question).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (reply.isBlank()) {
            throw IllegalStateException("AI model returned an empty reply.")
        }
        return reply
    }

    suspend fun generateRegressionTest(
        diagnosis: AiDiagnosis,
        rawLog: String,
        onDelta: (String) -> Unit
    ): String {
        val fixSummary = diagnosis.codeFixes.joinToString("\n\n") { fix ->
            "// ${fix.title}\n${fix.codeSnippet}"
        }
        val prompt = """
Generate ONE clean, focused, compilable Kotlin JUnit 4 regression unit test class for the diagnosed Android bug below.
Rules:
- Use JUnit 4 (@Test, org.junit.Assert.*) and kotlinx.coroutines.test.runTest if coroutines are involved.
- Keep comments short and crisp.
- Output ONLY raw Kotlin source code without markdown code fences or prose explanation.

Bug Title: ${diagnosis.title}
Root Cause: ${diagnosis.rootCause}
Affected Locations: ${diagnosis.lineInsights.joinToString("; ") { "${it.fileOrClass}:${it.lineNumber}" }}
Proposed Fix:
$fixSummary

Log Excerpt:
${rawLog.take(3000)}
        """.trimIndent()

        val result = runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel,
            onPrimaryStart = {},
            onFallbackStart = {}
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (result.isBlank()) {
            throw IllegalStateException("Model returned an empty unit test.")
        }
        return result.trim()
            .removePrefix("```kotlin")
            .removePrefix("```kt")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    suspend fun analyzeLog(
        rawLog: String,
        summary: ParsedLogSummary,
        language: AiLanguage,
        screenshot: Bitmap? = null,
        onStatusUpdate: (String) -> Unit
    ): AiDiagnosis {
        val truncatedLog = if (rawLog.length > MAX_PROMPT_LOG_CHARS) {
            rawLog.take(MAX_PROMPT_LOG_CHARS) + "\n...[truncated for prompt budget]"
        } else {
            rawLog
        }

        val severityBreakdown = summary.severityCounts.entries
            .sortedByDescending { it.key.priority }
            .joinToString(", ") { "${it.key.label}=${it.value}" }
            .ifBlank { if (screenshot != null) "screenshot vision input" else "unstructured input" }

        val langInstruction = when (language) {
            AiLanguage.BENGALI ->
                "Write executiveSummary, rootCause, issue descriptions, fix explanations, qaChecklist, and preventionTips in clear, natural Bengali (বাংলা) while keeping technical Android identifiers, class names, method names, and code snippets in English. Keep title short (English or Bengali)."
            AiLanguage.ENGLISH ->
                "Write all fields in crisp, concise professional English."
        }

        val screenshotNote = if (screenshot != null) {
            "A crash/error screenshot is attached. Extract all visible error messages, stack traces, dialog text, line numbers, and UI states from the image and combine them with any text log below."
        } else {
            ""
        }

        val promptText = """
Analyze the following Android diagnostic input and return a structured root-cause diagnosis.
$screenshotNote

Language Instruction:
$langInstruction

Parsed Metadata:
- Device: ${summary.deviceProperties.toShortSummary()}
- Package: ${summary.deviceProperties.packageName ?: "Unknown"}
- Severity Breakdown: $severityBreakdown
- Total Lines: ${summary.totalLines}

Log Payload:
${truncatedLog.ifBlank { "(No text log provided; rely on the attached screenshot.)" }}
        """.trimIndent()

        val multimodalContent = content {
            text(promptText)
            if (screenshot != null) {
                image(screenshot)
            }
        }

        var usedModel = PRIMARY_MODEL
        val jsonString = runWithFallback(
            onPrimaryStart = {
                val mode = if (screenshot != null) "with Gemini Vision" else "with $PRIMARY_MODEL"
                onStatusUpdate("Inspecting crash evidence $mode…")
            },
            onFallbackStart = {
                usedModel = FALLBACK_MODEL
                onStatusUpdate("Switching to fast fallback ($FALLBACK_MODEL)…")
            }
        ) { model ->
            val buffer = StringBuilder()
            var emittedStatus = false
            model.generateContentStream(multimodalContent).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    if (!emittedStatus) {
                        emittedStatus = true
                        onStatusUpdate("Synthesizing root cause & Kotlin code fixes…")
                    }
                    buffer.append(text)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty diagnostic response.")
        }

        return parseDiagnosisJson(jsonString, usedModel)
    }

    private fun parseDiagnosisJson(jsonString: String, modelUsed: String): AiDiagnosis {
        val obj = JSONObject(jsonString)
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
        val qaChecklist = (0 until qaArr.length()).mapNotNull { i ->
            qaArr.optString(i).takeIf { it.isNotBlank() }
        }

        val tipsArr = obj.optJSONArray("preventionTips") ?: JSONArray()
        val preventionTips = (0 until tipsArr.length()).mapNotNull { i ->
            tipsArr.optString(i).takeIf { it.isNotBlank() }
        }

        return AiDiagnosis(
            title = obj.optString("title", "Diagnostic Findings"),
            severityRating = obj.optString("severityRating", "HIGH"),
            confidence = obj.optString("confidence", "High"),
            executiveSummary = obj.optString("executiveSummary"),
            rootCause = obj.optString("rootCause"),
            lineInsights = insights,
            codeFixes = fixes,
            qaChecklist = qaChecklist,
            preventionTips = preventionTips,
            modelUsed = modelUsed
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        onPrimaryStart: () -> Unit,
        onFallbackStart: () -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            onPrimaryStart()
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        onFallbackStart()
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
