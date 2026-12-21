package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.LogSeverity
import com.example.data.model.ReportStatus
import com.example.ui.theme.CodeBlockBg
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SeverityAnr
import com.example.ui.theme.SeverityAnrBg
import com.example.ui.theme.SeverityDebug
import com.example.ui.theme.SeverityDebugBg
import com.example.ui.theme.SeverityError
import com.example.ui.theme.SeverityErrorBg
import com.example.ui.theme.SeverityFatal
import com.example.ui.theme.SeverityFatalBg
import com.example.ui.theme.SeverityInfo
import com.example.ui.theme.SeverityInfoBg
import com.example.ui.theme.SeverityStrictMode
import com.example.ui.theme.SeverityStrictModeBg
import com.example.ui.theme.SeverityVerbose
import com.example.ui.theme.SeverityVerboseBg
import com.example.ui.theme.SeverityWarning
import com.example.ui.theme.SeverityWarningBg
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusOkBg

fun ReportStatus.accentColor(): Color = when (this) {
    ReportStatus.OPEN -> SeverityError
    ReportStatus.FIXED -> StatusOk
    ReportStatus.IGNORED -> SeverityDebug
}

fun ReportStatus.containerColor(): Color = when (this) {
    ReportStatus.OPEN -> SeverityErrorBg
    ReportStatus.FIXED -> StatusOkBg
    ReportStatus.IGNORED -> SeverityDebugBg
}

fun LogSeverity.accentColor(): Color = when (this) {
    LogSeverity.FATAL -> SeverityFatal
    LogSeverity.ANR -> SeverityAnr
    LogSeverity.ERROR -> SeverityError
    LogSeverity.STRICTMODE -> SeverityStrictMode
    LogSeverity.WARNING -> SeverityWarning
    LogSeverity.INFO -> SeverityInfo
    LogSeverity.DEBUG -> SeverityDebug
    LogSeverity.VERBOSE -> SeverityVerbose
}

fun LogSeverity.containerColor(): Color = when (this) {
    LogSeverity.FATAL -> SeverityFatalBg
    LogSeverity.ANR -> SeverityAnrBg
    LogSeverity.ERROR -> SeverityErrorBg
    LogSeverity.STRICTMODE -> SeverityStrictModeBg
    LogSeverity.WARNING -> SeverityWarningBg
    LogSeverity.INFO -> SeverityInfoBg
    LogSeverity.DEBUG -> SeverityDebugBg
    LogSeverity.VERBOSE -> SeverityVerboseBg
}

fun severityRatingColor(rating: String): Pair<Color, Color> = when (rating.uppercase()) {
    "CRITICAL" -> SeverityFatal to SeverityFatalBg
    "HIGH" -> SeverityError to SeverityErrorBg
    "MEDIUM" -> SeverityWarning to SeverityWarningBg
    "LOW" -> StatusOk to StatusOkBg
    else -> SeverityInfo to SeverityInfoBg
}

@Composable
fun SeverityBadge(
    label: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = accent
            )
        }
    }
}

@Composable
fun MetricStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonospaceCodeCard(
    title: String,
    language: String,
    code: String,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        color = CodeBlockBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title.ifBlank { language.uppercase() },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = language.uppercase().ifBlank { "KOTLIN" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        MarkdownExporter.copyToClipboard(context, "LogLens Code Fix", code)
                        onCopied()
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy_code),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = code.trimEnd(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFD6E4F7)
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
