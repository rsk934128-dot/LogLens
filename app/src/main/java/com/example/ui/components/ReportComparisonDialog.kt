package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.DiagnosticReportEntity
import com.example.data.model.LogSeverity
import com.example.data.model.ReportStatus
import com.example.data.parser.LogParserEngine
import com.example.ui.theme.SeverityError
import com.example.ui.theme.StatusOk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportComparisonDialog(
    reportA: DiagnosticReportEntity,
    reportB: DiagnosticReportEntity,
    onDismiss: () -> Unit
) {
    val diagA = remember(reportA.diagnosisJson) { LogParserEngine.diagnosisFromJson(reportA.diagnosisJson) }
    val diagB = remember(reportB.diagnosisJson) { LogParserEngine.diagnosisFromJson(reportB.diagnosisJson) }
    val countsA = remember(reportA.severityCountsJson) { LogParserEngine.severityCountsFromJson(reportA.severityCountsJson) }
    val countsB = remember(reportB.severityCountsJson) { LogParserEngine.severityCountsFromJson(reportB.severityCountsJson) }
    val chatCountA = remember(reportA.chatHistoryJson) { LogParserEngine.chatMessagesFromJson(reportA.chatHistoryJson).size }
    val chatCountB = remember(reportB.chatHistoryJson) { LogParserEngine.chatMessagesFromJson(reportB.chatHistoryJson).size }
    val qaDoneA = remember(reportA.checkedQaIndices) { reportA.checkedQaIndices.split(',').count { it.isNotBlank() } }
    val qaDoneB = remember(reportB.checkedQaIndices) { reportB.checkedQaIndices.split(',').count { it.isNotBlank() } }
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .widthIn(max = 720.dp)
                .heightIn(max = 760.dp)
                .testTag("comparison_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.compare_dialog_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_comparison_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.privacy_dialog_close)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Side-by-side titles & badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompareHeaderCard(
                            slot = "A",
                            badgeColor = MaterialTheme.colorScheme.primary,
                            report = reportA,
                            dateText = dateFmt.format(Date(reportA.createdAt)),
                            modifier = Modifier.weight(1f)
                        )
                        CompareHeaderCard(
                            slot = "B",
                            badgeColor = MaterialTheme.colorScheme.secondary,
                            report = reportB,
                            dateText = dateFmt.format(Date(reportB.createdAt)),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Metadata & Artifacts comparison table
                    CompareSectionCard(title = stringResource(R.string.compare_metadata_title)) {
                        CompareTextRow(
                            label = "Source",
                            valA = reportA.sourceName,
                            valB = reportB.sourceName
                        )
                        CompareTextRow(
                            label = "Device",
                            valA = reportA.deviceSummary,
                            valB = reportB.deviceSummary
                        )
                        CompareTextRow(
                            label = "QA Checks",
                            valA = "$qaDoneA / ${diagA?.qaChecklist?.size ?: 0}",
                            valB = "$qaDoneB / ${diagB?.qaChecklist?.size ?: 0}"
                        )
                        CompareTextRow(
                            label = "AI Chat",
                            valA = "$chatCountA msgs",
                            valB = "$chatCountB msgs"
                        )
                        CompareTextRow(
                            label = "JUnit Test",
                            valA = if (reportA.generatedUnitTest.isNotBlank()) "Saved" else "—",
                            valB = if (reportB.generatedUnitTest.isNotBlank()) "Saved" else "—"
                        )
                    }

                    // Severity Deltas (B relative to A)
                    CompareSectionCard(title = stringResource(R.string.compare_severity_deltas)) {
                        val relevant = listOf(
                            LogSeverity.FATAL,
                            LogSeverity.ANR,
                            LogSeverity.ERROR,
                            LogSeverity.STRICTMODE,
                            LogSeverity.WARNING
                        ).filter { (countsA[it] ?: 0) > 0 || (countsB[it] ?: 0) > 0 }

                        if (relevant.isEmpty()) {
                            Text(
                                text = "No structured severity counts recorded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Level", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f))
                                Text("A", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                                Text("B", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                                Text("Delta (B-A)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            relevant.forEach { sev ->
                                val a = countsA[sev] ?: 0
                                val b = countsB[sev] ?: 0
                                val diff = b - a
                                val deltaText = when {
                                    diff > 0 -> "+$diff"
                                    diff < 0 -> "$diff"
                                    else -> "="
                                }
                                val deltaColor = when {
                                    diff > 0 -> SeverityError
                                    diff < 0 -> StatusOk
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sev.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = sev.accentColor(),
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    Text(
                                        text = "$a",
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                    Text(
                                        text = "$b",
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = deltaColor,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                            }
                        }
                    }

                    // Root Cause Comparison
                    CompareSectionCard(title = stringResource(R.string.compare_root_cause_title)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompareProseBlock("A", MaterialTheme.colorScheme.primary, diagA?.rootCause.orEmpty())
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            CompareProseBlock("B", MaterialTheme.colorScheme.secondary, diagB?.rootCause.orEmpty())
                        }
                    }

                    if (reportA.developerNotes.isNotBlank() || reportB.developerNotes.isNotBlank()) {
                        CompareSectionCard(title = stringResource(R.string.notes_title)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CompareProseBlock("A", MaterialTheme.colorScheme.primary, reportA.developerNotes.ifBlank { "No notes." })
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CompareProseBlock("B", MaterialTheme.colorScheme.secondary, reportB.developerNotes.ifBlank { "No notes." })
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.privacy_dialog_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareHeaderCard(
    slot: String,
    badgeColor: Color,
    report: DiagnosticReportEntity,
    dateText: String,
    modifier: Modifier = Modifier
) {
    val (accent, container) = severityRatingColor(report.severityRating)
    val status = ReportStatus.fromStorage(report.status)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = badgeColor,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = slot,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0B0F17),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                SeverityBadge(label = report.severityRating.uppercase(), accent = accent, container = container)
            }
            Text(
                text = report.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${status.label} • $dateText",
                style = MaterialTheme.typography.labelSmall,
                color = status.accentColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompareSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun CompareTextRow(label: String, valA: String, valB: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.75f)
        )
        Text(
            text = valA,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valB,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompareProseBlock(slot: String, color: Color, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "Report $slot",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = text.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
