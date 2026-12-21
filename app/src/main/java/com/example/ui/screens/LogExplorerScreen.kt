package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DeviceProperties
import com.example.data.model.LogEntry
import com.example.data.model.LogSeverity
import com.example.ui.components.MarkdownExporter
import com.example.ui.components.SeverityBadge
import com.example.ui.components.SeverityOverviewCard
import com.example.ui.components.accentColor
import com.example.ui.components.containerColor
import com.example.ui.state.LogLensUiState
import com.example.ui.theme.CodeBlockBg
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SeverityError
import com.example.ui.theme.TealPrimary

private enum class StackFrameKind {
    APP,
    HEADER,
    SDK
}

private data class DisplayLogItem(
    val representative: LogEntry,
    val hitCount: Int,
    val firstTimestamp: String,
    val lastTimestamp: String
)

private val SDK_PREFIXES = listOf(
    "android.", "androidx.", "java.", "javax.", "kotlin.", "kotlinx.",
    "dalvik.", "com.android.", "sun.", "org.json.", "okhttp3.", "retrofit2.",
    "libcore.", "com.google.android."
)

private val AT_FRAME_REGEX = Regex("""^\s*at\s+([a-zA-Z0-9_.$<>]+)""")
private val NORMALIZE_DIGITS_REGEX = Regex("""\b(?:0x[0-9a-fA-F]+|\d{2,})\b""")

private fun normalizedSignature(entry: LogEntry): String {
    val normMsg = NORMALIZE_DIGITS_REGEX.replace(entry.message, "#")
        .lowercase()
        .take(120)
    return "${entry.severity.name}|${entry.tag.lowercase()}|${entry.exceptionType.orEmpty().lowercase()}|$normMsg"
}

private fun classifyStackFrame(line: String, appPackage: String?): StackFrameKind {
    val trimmed = line.trim()
    if (trimmed.startsWith("Caused by:") ||
        trimmed.startsWith("Reason:") ||
        trimmed.startsWith("Process:") ||
        trimmed.contains("Exception") ||
        trimmed.contains("Error:") ||
        trimmed.contains("FATAL EXCEPTION")
    ) {
        return StackFrameKind.HEADER
    }

    val match = AT_FRAME_REGEX.find(line)
    if (match != null) {
        val symbol = match.groupValues[1]
        if (!appPackage.isNullOrBlank() && symbol.startsWith(appPackage)) {
            return StackFrameKind.APP
        }
        val isSdk = SDK_PREFIXES.any { prefix -> symbol.startsWith(prefix) }
        return if (isSdk) StackFrameKind.SDK else StackFrameKind.APP
    }
    return StackFrameKind.SDK
}

@Composable
fun LogExplorerScreen(
    uiState: LogLensUiState,
    onFilterSelected: (LogSeverity?) -> Unit,
    onSearchChanged: (String) -> Unit,
    onToggleRegexSearch: () -> Unit,
    onToggleAppFramesOnly: () -> Unit,
    onToggleGroupDuplicates: () -> Unit,
    onDiagnoseEntry: (LogEntry) -> Unit,
    onCopiedMessage: () -> Unit,
    onGoToInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPropsExpanded by rememberSaveable { mutableStateOf(false) }

    val compiledRegex by remember(uiState.searchQuery, uiState.regexSearchEnabled) {
        derivedStateOf {
            val q = uiState.searchQuery.trim()
            if (uiState.regexSearchEnabled && q.isNotEmpty()) {
                runCatching { Regex(q, RegexOption.IGNORE_CASE) }.getOrNull()
            } else {
                null
            }
        }
    }
    val regexInvalid = uiState.regexSearchEnabled && uiState.searchQuery.trim().isNotEmpty() && compiledRegex == null

    val displayItems by remember(
        uiState.parsedSummary.entries,
        uiState.selectedSeverityFilter,
        uiState.searchQuery,
        uiState.regexSearchEnabled,
        compiledRegex,
        uiState.groupDuplicates
    ) {
        derivedStateOf {
            val query = uiState.searchQuery.trim()
            val filtered = uiState.parsedSummary.entries.filter { entry ->
                val matchesSev = uiState.selectedSeverityFilter == null ||
                    entry.severity == uiState.selectedSeverityFilter
                val matchesQuery = when {
                    query.isEmpty() -> true
                    uiState.regexSearchEnabled -> {
                        val rx = compiledRegex ?: return@filter false
                        rx.containsMatchIn(entry.tag) ||
                            rx.containsMatchIn(entry.message) ||
                            (entry.exceptionType?.let { rx.containsMatchIn(it) } == true) ||
                            entry.stackTrace.any { rx.containsMatchIn(it) }
                    }
                    else -> {
                        entry.tag.contains(query, ignoreCase = true) ||
                            entry.message.contains(query, ignoreCase = true) ||
                            (entry.exceptionType?.contains(query, ignoreCase = true) == true) ||
                            entry.stackTrace.any { it.contains(query, ignoreCase = true) }
                    }
                }
                matchesSev && matchesQuery
            }

            if (!uiState.groupDuplicates) {
                filtered.map { entry ->
                    DisplayLogItem(
                        representative = entry,
                        hitCount = 1,
                        firstTimestamp = entry.timestamp,
                        lastTimestamp = entry.timestamp
                    )
                }
            } else {
                val grouped = linkedMapOf<String, MutableList<LogEntry>>()
                filtered.forEach { entry ->
                    grouped.getOrPut(normalizedSignature(entry)) { mutableListOf() }.add(entry)
                }
                grouped.values.map { list ->
                    val rep = list.maxByOrNull { it.stackTrace.size } ?: list.first()
                    DisplayLogItem(
                        representative = rep,
                        hitCount = list.size,
                        firstTimestamp = list.first().timestamp,
                        lastTimestamp = list.last().timestamp
                    )
                }.sortedWith(
                    compareByDescending<DisplayLogItem> { it.representative.severity.priority }
                        .thenByDescending { it.hitCount }
                )
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (uiState.parsedSummary.entries.isEmpty() && !uiState.parsedSummary.deviceProperties.hasAny) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(32.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.logs_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.logs_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onGoToInspect,
                    modifier = Modifier.testTag("empty_logs_inspect_button")
                ) {
                    Text(text = stringResource(R.string.nav_inspect))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "header_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchChanged,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.logs_search_hint),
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
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchChanged("") },
                                        modifier = Modifier.testTag("clear_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            isError = regexInvalid,
                            supportingText = if (regexInvalid) {
                                {
                                    Text(
                                        text = stringResource(R.string.logs_regex_invalid),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            } else null,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("logs_search_field")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = uiState.regexSearchEnabled,
                                    onClick = onToggleRegexSearch,
                                    label = {
                                        Text(
                                            text = ".* ${stringResource(R.string.logs_regex_mode)}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("toggle_regex_search_chip")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = uiState.groupDuplicates,
                                    onClick = onToggleGroupDuplicates,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Layers,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.logs_group_duplicates)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("toggle_group_duplicates_chip")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = uiState.appFramesOnly,
                                    onClick = onToggleAppFramesOnly,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Code,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (uiState.appFramesOnly) {
                                                stringResource(R.string.stack_app_only)
                                            } else {
                                                stringResource(R.string.stack_show_all)
                                            }
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("toggle_app_frames_chip")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = uiState.selectedSeverityFilter == null,
                                    onClick = { onFilterSelected(null) },
                                    label = { Text("ALL (${uiState.parsedSummary.entries.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("filter_chip_ALL")
                                )
                            }
                            items(LogSeverity.entries, key = { it.name }) { sev ->
                                val count = uiState.parsedSummary.severityCounts[sev] ?: 0
                                if (count > 0 || uiState.selectedSeverityFilter == sev) {
                                    FilterChip(
                                        selected = uiState.selectedSeverityFilter == sev,
                                        onClick = {
                                            onFilterSelected(if (uiState.selectedSeverityFilter == sev) null else sev)
                                        },
                                        label = { Text("${sev.label} ($count)") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = sev.containerColor(),
                                            selectedLabelColor = sev.accentColor()
                                        ),
                                        modifier = Modifier.testTag("filter_chip_${sev.name}")
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.parsedSummary.entries.isNotEmpty()) {
                    item(key = "severity_overview") {
                        SeverityOverviewCard(
                            summary = uiState.parsedSummary,
                            activeSeverity = uiState.selectedSeverityFilter,
                            onSelectSeverity = onFilterSelected,
                            onSelectTag = { tag -> onSearchChanged(tag) }
                        )
                    }
                }

                if (uiState.parsedSummary.deviceProperties.hasAny) {
                    item(key = "device_props") {
                        DevicePropertiesCard(
                            props = uiState.parsedSummary.deviceProperties,
                            expanded = showPropsExpanded,
                            onToggle = { showPropsExpanded = !showPropsExpanded }
                        )
                    }
                }

                if (displayItems.isEmpty()) {
                    item(key = "no_match") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.logs_no_match),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(displayItems, key = { it.representative.id }) { item ->
                        LogEntryCard(
                            item = item,
                            appPackage = uiState.parsedSummary.deviceProperties.packageName,
                            appFramesOnly = uiState.appFramesOnly,
                            onCopy = {
                                MarkdownExporter.copyToClipboard(context, "LogEntry", item.representative.fullText)
                                onCopiedMessage()
                            },
                            onDiagnose = { onDiagnoseEntry(item.representative) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun DevicePropertiesCard(
    props: DeviceProperties,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("device_props_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.logs_device_props),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = props.toShortSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val rows = listOfNotNull(
                        props.manufacturer?.let { "Manufacturer" to it },
                        props.model?.let { "Model" to it },
                        props.androidVersion?.let { "Android Version" to it },
                        props.sdkInt?.let { "SDK / API" to it },
                        props.ramTotal?.let { "RAM Total" to it },
                        props.abi?.let { "CPU ABI" to it },
                        props.packageName?.let { "Package" to it },
                        props.fingerprint?.let { "Fingerprint" to it }
                    ) + props.extras.entries.map { it.key to it.value }

                    rows.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.42f)
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.58f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryCard(
    item: DisplayLogItem,
    appPackage: String?,
    appFramesOnly: Boolean,
    onCopy: () -> Unit,
    onDiagnose: () -> Unit
) {
    val entry = item.representative
    var expanded by rememberSaveable(entry.id) {
        mutableStateOf(
            entry.severity == LogSeverity.FATAL ||
                entry.severity == LogSeverity.ANR ||
                entry.stackTrace.isNotEmpty()
        )
    }
    val accent = entry.severity.accentColor()
    val container = entry.severity.containerColor()

    val classifiedFrames = remember(entry.stackTrace, appPackage) {
        entry.stackTrace.map { line -> line to classifyStackFrame(line, appPackage) }
    }
    val visibleFrames = remember(classifiedFrames, appFramesOnly) {
        if (appFramesOnly) {
            classifiedFrames.filter { (_, kind) -> kind != StackFrameKind.SDK }
                .ifEmpty { classifiedFrames }
        } else {
            classifiedFrames
        }
    }
    val hiddenSdkCount = classifiedFrames.size - visibleFrames.size

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SeverityBadge(
                        label = entry.severity.label,
                        accent = accent,
                        container = container
                    )
                    if (item.hitCount > 1) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("duplicate_badge_${entry.id}")
                        ) {
                            Text(
                                text = "×${item.hitCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = entry.tag,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.firstTimestamp.isNotBlank()) {
                        val tsText = if (item.hitCount > 1 && item.firstTimestamp != item.lastTimestamp) {
                            "${item.firstTimestamp.substringAfter(" ").take(8)}→${item.lastTimestamp.substringAfter(" ").take(8)}"
                        } else {
                            item.firstTimestamp.substringAfter(" ")
                        }
                        Text(
                            text = tsText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = entry.message,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (!entry.exceptionType.isNullOrBlank()) {
                    Surface(
                        color = container.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.exceptionType,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = expanded && entry.stackTrace.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(TealPrimary)
                                )
                                Text(
                                    text = stringResource(R.string.stack_legend_app),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealPrimary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF64748B))
                                )
                                Text(
                                    text = if (hiddenSdkCount > 0) {
                                        "$hiddenSdkCount SDK hidden"
                                    } else {
                                        stringResource(R.string.stack_legend_sdk)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CodeBlockBg)
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                visibleFrames.forEach { (line, kind) ->
                                    val rowBg = when (kind) {
                                        StackFrameKind.APP -> Color(0x242DD4BF)
                                        StackFrameKind.HEADER -> Color(0x24FB923C)
                                        StackFrameKind.SDK -> Color.Transparent
                                    }
                                    val indicator = when (kind) {
                                        StackFrameKind.APP -> TealPrimary
                                        StackFrameKind.HEADER -> SeverityError
                                        StackFrameKind.SDK -> Color.Transparent
                                    }
                                    val textColor = when (kind) {
                                        StackFrameKind.APP -> Color(0xFF99F6E4)
                                        StackFrameKind.HEADER -> Color(0xFFFED7AA)
                                        StackFrameKind.SDK -> Color(0xFF64748B)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rowBg)
                                            .padding(start = 6.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(14.dp)
                                                .background(indicator)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = line.trimStart(),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = if (kind == StackFrameKind.APP || kind == StackFrameKind.HEADER) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.testTag("copy_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_entry),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (entry.stackTrace.isNotEmpty() || entry.message.length > 100) {
                            IconButton(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.testTag("expand_entry_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = stringResource(R.string.cd_expand_entry),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onDiagnose,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("diagnose_entry_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_analyze_entry),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}
