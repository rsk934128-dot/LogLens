package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DiagnosticReportEntity
import com.example.data.model.ReportStatus
import com.example.ui.theme.SeverityError
import com.example.ui.theme.SeverityFatal
import com.example.ui.theme.SeverityWarning
import com.example.ui.theme.StatusOk

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrashTrendsCard(
    reports: List<DiagnosticReportEntity>,
    activeStatusFilter: ReportStatus?,
    onSelectStatus: (ReportStatus?) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = reports.size
    if (total == 0) return

    val statusCounts = remember(reports) {
        reports.groupingBy { ReportStatus.fromStorage(it.status) }.eachCount()
    }
    val openCount = statusCounts[ReportStatus.OPEN] ?: 0
    val fixedCount = statusCounts[ReportStatus.FIXED] ?: 0
    val ignoredCount = statusCounts[ReportStatus.IGNORED] ?: 0
    val pinnedCount = remember(reports) { reports.count { it.isPinned } }

    val severityCounts = remember(reports) {
        reports.groupingBy { it.severityRating.uppercase() }.eachCount()
    }
    val topDevice = remember(reports) {
        reports.map { it.deviceSummary }
            .filter { it.isNotBlank() && !it.startsWith("No device") }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
    }
    val resolutionRate = remember(fixedCount, total) {
        if (total > 0) ((fixedCount * 100f) / total).toInt() else 0
    }

    val openColor = ReportStatus.OPEN.accentColor()
    val fixedColor = ReportStatus.FIXED.accentColor()
    val ignoredColor = ReportStatus.IGNORED.accentColor()
    val chartCd = stringResource(R.string.cd_trends_chart)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("crash_trends_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.trends_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "$resolutionRate% fixed • $total saved",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (resolutionRate >= 50) StatusOk else MaterialTheme.colorScheme.primary
                )
            }

            // Proportional status stacked bar
            val segments = listOf(
                Triple(ReportStatus.OPEN, openCount, openColor),
                Triple(ReportStatus.FIXED, fixedCount, fixedColor),
                Triple(ReportStatus.IGNORED, ignoredCount, ignoredColor)
            ).filter { it.second > 0 }

            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .semantics { contentDescription = chartCd }
            ) {
                drawRect(color = trackColor)
                val gapPx = if (segments.size > 1) 3.dp.toPx() else 0f
                val usableWidth = (size.width - gapPx * (segments.size - 1)).coerceAtLeast(0f)
                var x = 0f
                segments.forEachIndexed { idx, (_, count, color) ->
                    val fraction = count.toFloat() / total.toFloat()
                    val segW = if (idx == segments.lastIndex) {
                        (size.width - x).coerceAtLeast(0f)
                    } else {
                        usableWidth * fraction
                    }
                    if (segW > 0f) {
                        drawRect(
                            color = color,
                            topLeft = Offset(x, 0f),
                            size = Size(segW, size.height)
                        )
                        x += segW + gapPx
                    }
                }
            }

            // Interactive status legend pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple(ReportStatus.OPEN, openCount, openColor),
                    Triple(ReportStatus.FIXED, fixedCount, fixedColor),
                    Triple(ReportStatus.IGNORED, ignoredCount, ignoredColor)
                ).forEach { (st, count, color) ->
                    val selected = activeStatusFilter == st
                    Surface(
                        color = if (selected) st.containerColor() else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) color else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectStatus(if (selected) null else st) }
                            .testTag("trends_status_${st.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = "${st.label} $count",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) color else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (pinnedCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$pinnedCount pinned",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Severity summary + top device line
            val crit = severityCounts["CRITICAL"] ?: 0
            val high = severityCounts["HIGH"] ?: 0
            val med = severityCounts["MEDIUM"] ?: 0
            val low = severityCounts["LOW"] ?: 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (crit > 0) TrendMiniCount("CRIT", crit, SeverityFatal)
                    if (high > 0) TrendMiniCount("HIGH", high, SeverityError)
                    if (med > 0) TrendMiniCount("MED", med, SeverityWarning)
                    if (low > 0) TrendMiniCount("LOW", low, StatusOk)
                }
                if (topDevice != null) {
                    Text(
                        text = "Top: ${topDevice.key} (×${topDevice.value})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendMiniCount(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = "$label $count",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = color
    )
}
