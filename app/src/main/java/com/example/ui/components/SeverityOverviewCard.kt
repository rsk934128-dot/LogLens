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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeverityOverviewCard(
    summary: ParsedLogSummary,
    activeSeverity: LogSeverity?,
    onSelectSeverity: (LogSeverity?) -> Unit,
    onSelectTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = summary.entries.size.coerceAtLeast(1)
    val orderedCounts = remember(summary.severityCounts) {
        LogSeverity.entries
            .sortedByDescending { it.priority }
            .mapNotNull { sev ->
                val count = summary.severityCounts[sev] ?: 0
                if (count > 0) sev to count else null
            }
    }

    val topTags = remember(summary.entries) {
        summary.entries
            .groupingBy { it.tag }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(6)
    }

    val chartCd = stringResource(R.string.cd_severity_chart)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.logs_overview_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${summary.entries.size} entries",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (orderedCounts.isNotEmpty()) {
                val segmentColors = orderedCounts.map { (sev, _) -> sev.accentColor() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .semantics { contentDescription = chartCd }
                        .testTag("severity_breakdown_chart")
                ) {
                    var startX = 0f
                    val gap = if (orderedCounts.size > 1) 3f else 0f
                    val availableWidth = (size.width - gap * (orderedCounts.size - 1)).coerceAtLeast(1f)
                    orderedCounts.forEachIndexed { idx, (_, count) ->
                        val ratio = count.toFloat() / total.toFloat()
                        val segW = (availableWidth * ratio).coerceAtLeast(6f)
                        drawRoundRect(
                            color = segmentColors[idx],
                            topLeft = Offset(startX, 0f),
                            size = Size(segW.coerceAtMost(size.width - startX), size.height),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        startX += segW + gap
                        if (startX >= size.width) return@forEachIndexed
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    orderedCounts.forEach { (sev, count) ->
                        val pct = ((count * 100f) / total).toInt()
                        val selected = activeSeverity == sev
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) sev.containerColor() else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .clickable { onSelectSeverity(if (selected) null else sev) }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(sev.accentColor())
                            )
                            Text(
                                text = "${sev.label} $count ($pct%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) sev.accentColor() else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (topTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.logs_top_tags_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topTags.forEach { (tag, count) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectTag(tag) }
                                    .testTag("top_tag_chip_$tag")
                            ) {
                                Text(
                                    text = "$tag ($count)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
