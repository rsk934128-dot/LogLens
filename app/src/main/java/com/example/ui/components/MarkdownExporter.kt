package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.model.AiDiagnosis
import com.example.data.model.ChatMessage
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MarkdownExporter {

    fun generateReport(
        diagnosis: AiDiagnosis,
        summary: ParsedLogSummary,
        sourceName: String,
        checkedQaIndices: Set<Int>,
        developerNotes: String = "",
        chatMessages: List<ChatMessage> = emptyList(),
        generatedUnitTest: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMs))
        return buildString {
            appendLine("# LogLens Diagnostic Report: ${diagnosis.title}")
            appendLine()
            appendLine("> **Generated:** $dateStr | **Source:** $sourceName | **Severity:** `${diagnosis.severityRating}` | **Confidence:** ${diagnosis.confidence} | **Model:** `${diagnosis.modelUsed}`")
            appendLine()
            appendLine("## 1. Executive Summary")
            appendLine(diagnosis.executiveSummary)
            appendLine()

            if (summary.deviceProperties.hasAny) {
                appendLine("## 2. Device Properties")
                val props = summary.deviceProperties
                if (!props.manufacturer.isNullOrBlank() || !props.model.isNullOrBlank()) {
                    appendLine("- **Device:** ${listOfNotNull(props.manufacturer, props.model).joinToString(" ")}")
                }
                if (!props.androidVersion.isNullOrBlank() || !props.sdkInt.isNullOrBlank()) {
                    appendLine("- **OS:** Android ${props.androidVersion ?: "?"} (API ${props.sdkInt ?: "?"})")
                }
                if (!props.ramTotal.isNullOrBlank()) appendLine("- **RAM:** ${props.ramTotal}")
                if (!props.abi.isNullOrBlank()) appendLine("- **ABI:** ${props.abi}")
                if (!props.packageName.isNullOrBlank()) appendLine("- **Package:** `${props.packageName}`")
                appendLine()
            }

            if (summary.severityCounts.isNotEmpty()) {
                appendLine("## 3. Log Severity Breakdown")
                appendLine("| Severity | Count |")
                appendLine("| :--- | :---: |")
                LogSeverity.entries.forEach { sev ->
                    val count = summary.severityCounts[sev] ?: 0
                    if (count > 0) appendLine("| `${sev.label}` | $count |")
                }
                appendLine()
            }

            appendLine("## 4. Root Cause Analysis")
            appendLine(diagnosis.rootCause)
            appendLine()

            if (diagnosis.lineInsights.isNotEmpty()) {
                appendLine("## 5. Line-Level Insights")
                diagnosis.lineInsights.forEach { insight ->
                    val lineLabel = if (insight.lineNumber.isNotBlank()) " (line ${insight.lineNumber})" else ""
                    appendLine("- **`${insight.fileOrClass}`$lineLabel:** ${insight.issue}")
                }
                appendLine()
            }

            if (diagnosis.codeFixes.isNotEmpty()) {
                appendLine("## 6. Actionable Code Fixes")
                diagnosis.codeFixes.forEachIndexed { idx, fix ->
                    appendLine("### Fix ${idx + 1}: ${fix.title}")
                    appendLine(fix.explanation)
                    appendLine()
                    appendLine("```${fix.language.lowercase().ifBlank { "kotlin" }}")
                    appendLine(fix.codeSnippet.trimEnd())
                    appendLine("```")
                    appendLine()
                }
            }

            if (diagnosis.qaChecklist.isNotEmpty()) {
                appendLine("## 7. QA Verification Checklist")
                diagnosis.qaChecklist.forEachIndexed { idx, item ->
                    val mark = if (idx in checkedQaIndices) "x" else " "
                    appendLine("- [$mark] $item")
                }
                appendLine()
            }

            if (diagnosis.preventionTips.isNotEmpty()) {
                appendLine("## 8. Prevention Tips")
                diagnosis.preventionTips.forEach { tip ->
                    appendLine("- $tip")
                }
                appendLine()
            }

            if (developerNotes.isNotBlank()) {
                appendLine("## 9. Developer Notes")
                appendLine(developerNotes.trimEnd())
                appendLine()
            }

            if (chatMessages.isNotEmpty()) {
                appendLine("## 10. Follow-Up AI Q&A")
                chatMessages.forEach { msg ->
                    val speaker = if (msg.isUser) "Developer" else "LogLens AI"
                    appendLine("**$speaker:** ${msg.text.trimEnd()}")
                    appendLine()
                }
            }

            if (!generatedUnitTest.isNullOrBlank()) {
                appendLine("## 11. Regression Unit Test")
                appendLine("```kotlin")
                appendLine(generatedUnitTest.trimEnd())
                appendLine("```")
            }
        }.trimEnd()
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readFromClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()
    }

    fun shareText(context: Context, title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(intent, "Share Diagnostic Report"))
    }
}
