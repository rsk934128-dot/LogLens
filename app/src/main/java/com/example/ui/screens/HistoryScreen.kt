package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DiagnosticReportEntity
import com.example.data.model.ReportStatus
import com.example.ui.components.CrashTrendsCard
import com.example.ui.components.ReportComparisonDialog
import com.example.ui.components.SeverityBadge
import com.example.ui.components.accentColor
import com.example.ui.components.containerColor
import com.example.ui.components.severityRatingColor
import com.example.ui.state.LogLensUiState
import com.example.ui.theme.StatusOk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    uiState: LogLensUiState,
    onSearchChanged: (String) -> Unit,
    onStatusFilterSelected: (ReportStatus?) -> Unit,
    onUpdateReportStatus: (Long, ReportStatus) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onOpenReport: (DiagnosticReportEntity) -> Unit,
    onDeleteReport: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<DiagnosticReportEntity?>(null) }
    var compareMode by remember { mutableStateOf(false) }
    var selectedForCompare by remember { mutableStateOf<List<Long>>(emptyList()) }
    var showCompareDialog by remember { mutableStateOf(false) }

    val statusCounts by remember(uiState.savedReports) {
        derivedStateOf {
            uiState.savedReports.groupingBy { ReportStatus.fromStorage(it.status) }.eachCount()
        }
    }

    val filteredReports by remember(uiState.savedReports, uiState.historySearchQuery, uiState.selectedStatusFilter) {
        derivedStateOf {
            val q = uiState.historySearchQuery.trim()
            uiState.savedReports.filter { report ->
                val st = ReportStatus.fromStorage(report.status)
                val matchesStatus = uiState.selectedStatusFilter == null || st == uiState.selectedStatusFilter
                val matchesQuery = q.isEmpty() ||
                    report.title.contains(q, ignoreCase = true) ||
                    report.sourceName.contains(q, ignoreCase = true) ||
                    report.deviceSummary.contains(q, ignoreCase = true) ||
                    report.rawLogSnippet.contains(q, ignoreCase = true)
                matchesStatus && matchesQuery
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (uiState.savedReports.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(32.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_history_1797838500571),
                    contentDescription = stringResource(R.string.cd_empty_history),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Text(
                    text = stringResource(R.string.history_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.history_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "crash_trends") {
                    CrashTrendsCard(
                        reports = uiState.savedReports,
                        activeStatusFilter = uiState.selectedStatusFilter,
                        onSelectStatus = onStatusFilterSelected
                    )
                }

                item(key = "history_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.historySearchQuery,
                            onValueChange = onSearchChanged,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.history_search_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (uiState.historySearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchChanged("") },
                                        modifier = Modifier.testTag("clear_history_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_search_field")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = uiState.selectedStatusFilter == null,
                                        onClick = { onStatusFilterSelected(null) },
                                        label = { Text("ALL (${uiState.savedReports.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("history_filter_ALL")
                                    )
                                }
                                items(ReportStatus.entries, key = { it.name }) { st ->
                                    FilterChip(
                                        selected = uiState.selectedStatusFilter == st,
                                        onClick = {
                                            onStatusFilterSelected(if (uiState.selectedStatusFilter == st) null else st)
                                        },
                                        label = { Text("${st.label} (${statusCounts[st] ?: 0})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = st.containerColor(),
                                            selectedLabelColor = st.accentColor()
                                        ),
                                        modifier = Modifier.testTag("history_filter_${st.name}")
                                    )
                                }
                            }

                            if (uiState.savedReports.size >= 2) {
                                FilledTonalButton(
                                    onClick = {
                                        compareMode = !compareMode
                                        if (!compareMode) selectedForCompare = emptyList()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("toggle_compare_mode_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CompareArrows,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (compareMode) {
                                            stringResource(R.string.compare_cancel)
                                        } else {
                                            stringResource(R.string.compare_toggle)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }

                        if (compareMode) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedForCompare.size < 2) {
                                            "${stringResource(R.string.compare_hint)} (${selectedForCompare.size}/2)"
                                        } else {
                                            "Ready to compare A vs B"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedForCompare.size == 2) {
                                        Button(
                                            onClick = { showCompareDialog = true },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("open_comparison_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.compare_action),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredReports.isEmpty()) {
                    item(key = "history_no_match") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.history_no_match),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(filteredReports, key = { it.id }) { report ->
                        val (accent, container) = severityRatingColor(report.severityRating)
                        val reportStatus = ReportStatus.fromStorage(report.status)
                        val dateStr = remember(report.createdAt) {
                            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(report.createdAt))
                        }
                        val checkedCount = remember(report.checkedQaIndices) {
                            if (report.checkedQaIndices.isBlank()) 0
                            else report.checkedQaIndices.split(',').count { it.isNotBlank() }
                        }
                        val chatCount = remember(report.chatHistoryJson) {
                            com.example.data.parser.LogParserEngine.chatMessagesFromJson(report.chatHistoryJson).size
                        }

                        val compareSlot = selectedForCompare.indexOf(report.id)
                        val borderColor = when {
                            compareSlot == 0 -> MaterialTheme.colorScheme.primary
                            compareSlot == 1 -> MaterialTheme.colorScheme.secondary
                            uiState.activeReportId == report.id -> MaterialTheme.colorScheme.primary
                            report.isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.outline
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = if (compareSlot >= 0 || report.isPinned) 1.5.dp else 1.dp,
                                color = borderColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (compareMode) {
                                        selectedForCompare = when {
                                            report.id in selectedForCompare -> selectedForCompare - report.id
                                            selectedForCompare.size < 2 -> selectedForCompare + report.id
                                            else -> listOf(selectedForCompare[1], report.id)
                                        }
                                    } else {
                                        onOpenReport(report)
                                    }
                                }
                                .testTag("history_report_${report.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (compareSlot >= 0) {
                                            Surface(
                                                color = if (compareSlot == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (compareSlot == 0) "A" else "B",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        SeverityBadge(
                                            label = report.severityRating.uppercase(),
                                            accent = accent,
                                            container = container
                                        )
                                        // Tappable status pill (cycles OPEN -> FIXED -> IGNORED)
                                        Surface(
                                            color = reportStatus.containerColor(),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, reportStatus.accentColor().copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    onUpdateReportStatus(report.id, reportStatus.next())
                                                }
                                                .testTag("cycle_status_${report.id}")
                                        ) {
                                            Text(
                                                text = reportStatus.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = reportStatus.accentColor(),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (checkedCount > 0) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                                    contentDescription = null,
                                                    tint = StatusOk,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "$checkedCount QA",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StatusOk
                                                )
                                            }
                                        }
                                        if (chatCount > 0) {
                                            Text(
                                                text = "$chatCount chat",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        if (report.developerNotes.isNotBlank()) {
                                            Text(
                                                text = stringResource(R.string.notes_saved_badge),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (report.generatedUnitTest.isNotBlank()) {
                                            Text(
                                                text = stringResource(R.string.test_saved_badge),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = StatusOk
                                            )
                                        }
                                    }
                                    Text(
                                        text = report.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = report.sourceName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$dateStr • ${report.deviceSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { onTogglePin(report.id, report.isPinned) },
                                        modifier = Modifier.testTag("pin_report_${report.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (report.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = stringResource(R.string.cd_pin_report),
                                            tint = if (report.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDelete = report },
                                        modifier = Modifier.testTag("delete_report_${report.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_report),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
        }
    }

    pendingDelete?.let { report ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.dialog_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReport(report.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_report_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showCompareDialog && selectedForCompare.size == 2) {
        val reportA = uiState.savedReports.firstOrNull { it.id == selectedForCompare[0] }
        val reportB = uiState.savedReports.firstOrNull { it.id == selectedForCompare[1] }
        if (reportA != null && reportB != null) {
            ReportComparisonDialog(
                reportA = reportA,
                reportB = reportB,
                onDismiss = { showCompareDialog = false }
            )
        } else {
            showCompareDialog = false
        }
    }
}

