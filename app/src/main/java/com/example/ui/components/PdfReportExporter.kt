package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.AiDiagnosis
import com.example.data.model.ChatMessage
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary
import com.example.data.model.ReportStatus
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportExporter {

    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN_X * 2).toInt()
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 48f

    fun generateAndGetUri(
        context: Context,
        diagnosis: AiDiagnosis,
        summary: ParsedLogSummary,
        sourceName: String,
        status: ReportStatus,
        checkedQaIndices: Set<Int>,
        developerNotes: String = "",
        chatMessages: List<ChatMessage> = emptyList(),
        generatedUnitTest: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): Uri {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        // Clean up older temp PDFs so cache stays slim
        reportsDir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }

        val slug = diagnosis.title
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "diagnostic" }
        val fileName = "LogLens_${slug}_${timestampMs}.pdf"
        val outFile = File(reportsDir, fileName)

        val document = PdfDocument()
        try {
            val writer = PdfWriter(document, timestampMs)
            writer.drawReport(
                diagnosis = diagnosis,
                summary = summary,
                sourceName = sourceName,
                status = status,
                checkedQaIndices = checkedQaIndices,
                developerNotes = developerNotes,
                chatMessages = chatMessages,
                generatedUnitTest = generatedUnitTest
            )
            writer.finish()

            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }

    fun sharePdf(context: Context, uri: Uri, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF Diagnostic Report"))
    }

    private class PdfWriter(
        private val document: PdfDocument,
        timestampMs: Long
    ) {
        private val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMs))
        private val pages = mutableListOf<PdfDocument.Page>()
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = 0f

        private val bgPaint = Paint().apply { style = Paint.Style.FILL }
        private val strokePaint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 1f }

        private val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2DD4BF")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        private val heroTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val heroMetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 8f
            typeface = Typeface.MONOSPACE
        }
        private val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        private fun startPage(): Canvas {
            currentPage?.let { document.finishPage(it) }
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pages.size + 1).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            pages.add(page)
            val c = page.canvas
            canvas = c
            bgPaint.color = Color.WHITE
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)
            y = 40f
            return c
        }

        private fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > BOTTOM_LIMIT) {
                drawPageFooter()
                startPage()
            }
        }

        private fun drawPageFooter() {
            val c = canvas ?: return
            strokePaint.color = Color.parseColor("#E2E8F0")
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 34f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 34f, strokePaint)
            c.drawText("LogLens Diagnostic Report • $dateStr", MARGIN_X, PAGE_HEIGHT - 20f, footerPaint)
            val pageLabel = "Page ${pages.size}"
            val tw = footerPaint.measureText(pageLabel)
            c.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - tw, PAGE_HEIGHT - 20f, footerPaint)
        }

        private fun staticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(50))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.5f, 1.05f)
                .setIncludePad(false)
                .build()
        }

        fun drawReport(
            diagnosis: AiDiagnosis,
            summary: ParsedLogSummary,
            sourceName: String,
            status: ReportStatus,
            checkedQaIndices: Set<Int>,
            developerNotes: String = "",
            chatMessages: List<ChatMessage> = emptyList(),
            generatedUnitTest: String? = null
        ) {
            val firstCanvas = startPage()
            drawHeroBanner(firstCanvas, diagnosis, sourceName, status)

            drawSectionHeading("1. Executive Summary")
            drawParagraph(diagnosis.executiveSummary)

            if (summary.deviceProperties.hasAny || summary.severityCounts.isNotEmpty()) {
                drawSectionHeading("2. Environment & Severity Overview")
                drawEnvironmentCard(summary)
            }

            drawSectionHeading("3. Root Cause Analysis")
            drawParagraph(diagnosis.rootCause)

            if (diagnosis.lineInsights.isNotEmpty()) {
                drawSectionHeading("4. Line-Level Insights")
                diagnosis.lineInsights.forEach { insight ->
                    val lineLabel = if (insight.lineNumber.isNotBlank()) "  •  Line ${insight.lineNumber}" else ""
                    val headerText = "${insight.fileOrClass}$lineLabel"
                    val issueLayout = staticLayout(insight.issue, bodyPaint, CONTENT_WIDTH - 24)
                    val cardH = 26f + issueLayout.height + 12f
                    ensureSpace(cardH + 8f)
                    val c = canvas ?: return@forEach
                    val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + cardH)
                    bgPaint.color = Color.parseColor("#F8FAFC")
                    c.drawRoundRect(rect, 8f, 8f, bgPaint)
                    strokePaint.color = Color.parseColor("#CBD5E1")
                    c.drawRoundRect(rect, 8f, 8f, strokePaint)
                    bgPaint.color = Color.parseColor("#0F766E")
                    c.drawRect(MARGIN_X, y + 6f, MARGIN_X + 3.5f, y + cardH - 6f, bgPaint)
                    c.drawText(headerText.take(78), MARGIN_X + 12f, y + 18f, subHeadingPaint)
                    c.save()
                    c.translate(MARGIN_X + 12f, y + 25f)
                    issueLayout.draw(c)
                    c.restore()
                    y += cardH + 8f
                }
            }

            if (diagnosis.codeFixes.isNotEmpty()) {
                drawSectionHeading("5. Actionable Code Fixes")
                diagnosis.codeFixes.forEachIndexed { idx, fix ->
                    val explainLayout = staticLayout(fix.explanation, bodyPaint, CONTENT_WIDTH)
                    ensureSpace(explainLayout.height + 40f)
                    canvas?.drawText("Fix ${idx + 1}: ${fix.title}", MARGIN_X, y + 10f, subHeadingPaint)
                    y += 16f
                    canvas?.let { c ->
                        c.save()
                        c.translate(MARGIN_X, y)
                        explainLayout.draw(c)
                        c.restore()
                    }
                    y += explainLayout.height + 6f
                    drawCodeBlock(fix.language.uppercase().ifBlank { "KOTLIN" }, fix.codeSnippet)
                }
            }

            if (diagnosis.qaChecklist.isNotEmpty()) {
                drawSectionHeading("6. QA Verification Checklist")
                diagnosis.qaChecklist.forEachIndexed { idx, item ->
                    val checked = idx in checkedQaIndices
                    val textLayout = staticLayout(item, bodyPaint, CONTENT_WIDTH - 28)
                    val rowH = maxOf(textLayout.height.toFloat(), 14f) + 8f
                    ensureSpace(rowH)
                    val c = canvas ?: return@forEachIndexed
                    val boxRect = RectF(MARGIN_X + 2f, y + 1f, MARGIN_X + 13f, y + 12f)
                    if (checked) {
                        bgPaint.color = Color.parseColor("#16A34A")
                        c.drawRoundRect(boxRect, 2.5f, 2.5f, bgPaint)
                        strokePaint.color = Color.WHITE
                        strokePaint.strokeWidth = 1.6f
                        c.drawLine(boxRect.left + 2.5f, boxRect.centerY(), boxRect.centerX() - 0.5f, boxRect.bottom - 2.5f, strokePaint)
                        c.drawLine(boxRect.centerX() - 0.5f, boxRect.bottom - 2.5f, boxRect.right - 2f, boxRect.top + 3f, strokePaint)
                        strokePaint.strokeWidth = 1f
                    } else {
                        strokePaint.color = Color.parseColor("#64748B")
                        c.drawRoundRect(boxRect, 2.5f, 2.5f, strokePaint)
                    }
                    c.save()
                    c.translate(MARGIN_X + 22f, y)
                    textLayout.draw(c)
                    c.restore()
                    y += rowH
                }
            }

            if (diagnosis.preventionTips.isNotEmpty()) {
                drawSectionHeading("7. Prevention Tips")
                diagnosis.preventionTips.forEach { tip ->
                    val layout = staticLayout("•  $tip", bodyPaint, CONTENT_WIDTH - 6)
                    ensureSpace(layout.height + 6f)
                    canvas?.let { c ->
                        c.save()
                        c.translate(MARGIN_X + 4f, y)
                        layout.draw(c)
                        c.restore()
                    }
                    y += layout.height + 6f
                }
            }

            if (developerNotes.isNotBlank()) {
                drawSectionHeading("8. Developer Notes")
                val noteLayout = staticLayout(developerNotes.trimEnd(), bodyPaint, CONTENT_WIDTH - 24)
                val noteH = noteLayout.height + 20f
                ensureSpace(noteH + 10f)
                val c = canvas
                if (c != null) {
                    val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + noteH)
                    bgPaint.color = Color.parseColor("#FEFCE8")
                    c.drawRoundRect(rect, 8f, 8f, bgPaint)
                    strokePaint.color = Color.parseColor("#FDE047")
                    c.drawRoundRect(rect, 8f, 8f, strokePaint)
                    c.save()
                    c.translate(MARGIN_X + 12f, y + 10f)
                    noteLayout.draw(c)
                    c.restore()
                }
                y += noteH + 10f
            }

            if (chatMessages.isNotEmpty()) {
                drawSectionHeading("9. Follow-Up AI Q&A")
                chatMessages.forEach { msg ->
                    val speaker = if (msg.isUser) "Developer" else "LogLens AI"
                    val msgLayout = staticLayout(msg.text.trimEnd(), bodyPaint, CONTENT_WIDTH - 24)
                    val cardH = 22f + msgLayout.height + 12f
                    ensureSpace(cardH + 8f)
                    val c = canvas ?: return@forEach
                    val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + cardH)
                    bgPaint.color = if (msg.isUser) Color.parseColor("#EFF6FF") else Color.parseColor("#F8FAFC")
                    c.drawRoundRect(rect, 8f, 8f, bgPaint)
                    strokePaint.color = if (msg.isUser) Color.parseColor("#BFDBFE") else Color.parseColor("#CBD5E1")
                    c.drawRoundRect(rect, 8f, 8f, strokePaint)
                    val labelPaint = if (msg.isUser) {
                        TextPaint(subHeadingPaint).apply { color = Color.parseColor("#1D4ED8") }
                    } else {
                        subHeadingPaint
                    }
                    c.drawText(speaker, MARGIN_X + 12f, y + 16f, labelPaint)
                    c.save()
                    c.translate(MARGIN_X + 12f, y + 22f)
                    msgLayout.draw(c)
                    c.restore()
                    y += cardH + 8f
                }
            }

            if (!generatedUnitTest.isNullOrBlank()) {
                drawSectionHeading("10. Regression Unit Test")
                drawCodeBlock("KOTLIN / JUNIT", generatedUnitTest)
            }

            drawPageFooter()
        }

        private fun drawHeroBanner(
            c: Canvas,
            diagnosis: AiDiagnosis,
            sourceName: String,
            status: ReportStatus
        ) {
            val titleLayout = staticLayout(diagnosis.title, heroTitlePaint, CONTENT_WIDTH - 40)
            val bannerH = 68f + titleLayout.height + 16f
            val bannerRect = RectF(0f, 0f, PAGE_WIDTH.toFloat(), bannerH)
            bgPaint.color = Color.parseColor("#0B0F17")
            c.drawRect(bannerRect, bgPaint)

            bgPaint.color = Color.parseColor("#2DD4BF")
            c.drawRect(0f, bannerH - 3.5f, PAGE_WIDTH.toFloat(), bannerH, bgPaint)

            c.drawText("LOGLENS DIAGNOSTIC REPORT", MARGIN_X, 34f, brandPaint)

            // Severity + Status pills on right
            val sevColor = when (diagnosis.severityRating.uppercase()) {
                "CRITICAL" -> "#FF4D6D"
                "HIGH" -> "#FB923C"
                "MEDIUM" -> "#FACC15"
                else -> "#22C55E"
            }
            val pillText = "${diagnosis.severityRating.uppercase()}  •  ${status.label}"
            badgePaint.color = Color.parseColor("#0B0F17")
            val pillW = badgePaint.measureText(pillText) + 18f
            val pillRect = RectF(PAGE_WIDTH - MARGIN_X - pillW, 20f, PAGE_WIDTH - MARGIN_X, 38f)
            bgPaint.color = Color.parseColor(sevColor)
            c.drawRoundRect(pillRect, 6f, 6f, bgPaint)
            c.drawText(pillText, pillRect.left + 9f, pillRect.top + 12f, badgePaint)

            c.save()
            c.translate(MARGIN_X, 46f)
            titleLayout.draw(c)
            c.restore()

            val meta = "Source: $sourceName   |   Confidence: ${diagnosis.confidence}   |   Model: ${diagnosis.modelUsed}"
            c.drawText(meta.take(96), MARGIN_X, bannerH - 14f, heroMetaPaint)
            y = bannerH + 20f
        }

        private fun drawSectionHeading(title: String) {
            ensureSpace(32f)
            val c = canvas ?: return
            y += 6f
            c.drawText(title, MARGIN_X, y + 12f, headingPaint)
            strokePaint.color = Color.parseColor("#CBD5E1")
            c.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, strokePaint)
            y += 28f
        }

        private fun drawParagraph(text: String) {
            if (text.isBlank()) return
            val layout = staticLayout(text, bodyPaint, CONTENT_WIDTH)
            ensureSpace(layout.height + 10f)
            canvas?.let { c ->
                c.save()
                c.translate(MARGIN_X, y)
                layout.draw(c)
                c.restore()
            }
            y += layout.height + 10f
        }

        private fun drawEnvironmentCard(summary: ParsedLogSummary) {
            val props = summary.deviceProperties
            val sevText = LogSeverity.entries
                .mapNotNull { sev ->
                    val count = summary.severityCounts[sev] ?: 0
                    if (count > 0) "${sev.label}: $count" else null
                }
                .joinToString("   |   ")
                .ifBlank { "Unstructured log input" }

            val envText = buildString {
                if (props.hasAny) appendLine("Device: ${props.toShortSummary()}")
                if (!props.packageName.isNullOrBlank()) appendLine("Package: ${props.packageName}")
                if (!props.abi.isNullOrBlank()) appendLine("ABI: ${props.abi}")
                append("Counts: $sevText")
            }
            val layout = staticLayout(envText, bodyPaint, CONTENT_WIDTH - 24)
            val cardH = layout.height + 20f
            ensureSpace(cardH + 10f)
            val c = canvas ?: return
            val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + cardH)
            bgPaint.color = Color.parseColor("#F1F5F9")
            c.drawRoundRect(rect, 8f, 8f, bgPaint)
            strokePaint.color = Color.parseColor("#CBD5E1")
            c.drawRoundRect(rect, 8f, 8f, strokePaint)
            c.save()
            c.translate(MARGIN_X + 12f, y + 10f)
            layout.draw(c)
            c.restore()
            y += cardH + 10f
        }

        private fun drawCodeBlock(language: String, code: String) {
            val safeLines = code.trimEnd().lines().map { line ->
                if (line.length > 98) line.take(95) + "…" else line
            }
            val chunkSize = 26
            safeLines.chunked(chunkSize).forEachIndexed { chunkIdx, chunk ->
                val text = chunk.joinToString("\n")
                val layout = staticLayout(text, monoPaint, CONTENT_WIDTH - 24)
                val headerH = if (chunkIdx == 0) 18f else 0f
                val boxH = headerH + layout.height + 16f
                ensureSpace(boxH + 10f)
                val c = canvas ?: return@forEachIndexed
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH)
                bgPaint.color = Color.parseColor("#0B1220")
                c.drawRoundRect(rect, 8f, 8f, bgPaint)
                if (chunkIdx == 0) {
                    c.drawText(language, MARGIN_X + 12f, y + 13f, brandPaint)
                }
                c.save()
                c.translate(MARGIN_X + 12f, y + headerH + 8f)
                layout.draw(c)
                c.restore()
                y += boxH + 10f
            }
        }

        fun finish() {
            currentPage?.let { document.finishPage(it) }
            currentPage = null
        }
    }
}
