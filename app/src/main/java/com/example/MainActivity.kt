package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Troubleshoot
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.LogLensDatabase
import com.example.data.local.ReportRepository
import com.example.data.local.UserPreferencesRepository
import com.example.ui.screens.AiFixScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InspectScreen
import com.example.ui.screens.LogExplorerScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.state.AiAnalysisState
import com.example.ui.state.AppRoutes
import com.example.ui.state.LogLensViewModel
import com.example.ui.theme.LogLensTheme

class MainActivity : ComponentActivity() {
    private var pendingIntentHandler: ((Intent) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val repository = ReportRepository(LogLensDatabase.getInstance(applicationContext).diagnosticReportDao())
        val preferencesRepository = UserPreferencesRepository(applicationContext)

        setContent {
            val viewModel: LogLensViewModel = viewModel(
                factory = LogLensViewModel.Factory(repository, preferencesRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(viewModel) {
                pendingIntentHandler = { incoming -> handleShareIntent(incoming, viewModel) }
                handleShareIntent(intent, viewModel)
            }

            LaunchedEffect(uiState.darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (uiState.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (uiState.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            LogLensTheme(darkTheme = uiState.darkTheme) {
                LogLensApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentHandler?.invoke(intent)
    }

    private fun handleShareIntent(incoming: Intent?, viewModel: LogLensViewModel) {
        if (incoming?.action != Intent.ACTION_SEND) return
        val mime = incoming.type.orEmpty()
        when {
            mime.startsWith("image/") -> {
                val imageUri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                if (imageUri != null) {
                    viewModel.importScreenshotFromUri(contentResolver, imageUri)
                }
            }
            mime.startsWith("text/") -> {
                val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    viewModel.receiveSharedText(sharedText, "Shared via Android")
                } else {
                    val fileUri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                    if (fileUri != null) {
                        viewModel.importFileFromUri(contentResolver, fileUri)
                    }
                }
            }
        }
        // Clear action so configuration changes don't re-import the same share payload
        incoming.action = Intent.ACTION_MAIN
    }
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    NavDestination(
        route = AppRoutes.INSPECT,
        labelRes = R.string.nav_inspect,
        titleRes = R.string.app_name,
        selectedIcon = Icons.Rounded.Troubleshoot,
        unselectedIcon = Icons.Outlined.Troubleshoot
    ),
    NavDestination(
        route = AppRoutes.LOGS,
        labelRes = R.string.nav_logs,
        titleRes = R.string.logs_title,
        selectedIcon = Icons.Rounded.ListAlt,
        unselectedIcon = Icons.Outlined.ListAlt
    ),
    NavDestination(
        route = AppRoutes.AI_FIX,
        labelRes = R.string.nav_ai_fix,
        titleRes = R.string.ai_title,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    ),
    NavDestination(
        route = AppRoutes.REPORT,
        labelRes = R.string.nav_report,
        titleRes = R.string.report_title,
        selectedIcon = Icons.Rounded.Description,
        unselectedIcon = Icons.Outlined.Description
    ),
    NavDestination(
        route = AppRoutes.HISTORY,
        labelRes = R.string.nav_history,
        titleRes = R.string.history_title,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogLensApp(viewModel: LogLensViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.INSPECT
    val snackbarHostState = remember { SnackbarHostState() }

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(uiState.userMessage) {
        val msg = uiState.userMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val activeDestination = topDestinations.find { it.route == currentRoute } ?: topDestinations.first()
    val criticalCount = uiState.parsedSummary.criticalCount
    val hasDiagnosis = uiState.aiState is AiAnalysisState.Success
    val copiedMsg = stringResource(R.string.copied_to_clipboard)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (currentRoute == AppRoutes.INSPECT) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Troubleshoot,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(activeDestination.titleRes),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.toggleTheme() },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    NavIconWithBadge(
                                        dest = dest,
                                        selected = selected,
                                        criticalCount = criticalCount,
                                        hasDiagnosis = hasDiagnosis
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.width(4.dp))
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    NavIconWithBadge(
                                        dest = dest,
                                        selected = selected,
                                        criticalCount = criticalCount,
                                        hasDiagnosis = hasDiagnosis
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.INSPECT,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(AppRoutes.INSPECT) {
                            InspectScreen(
                                uiState = uiState,
                                onLogChanged = viewModel::onRawLogChanged,
                                onPasteClicked = viewModel::pasteLogText,
                                onFileSelected = { uri ->
                                    viewModel.importFileFromUri(context.contentResolver, uri)
                                },
                                onScreenshotSelected = { uri ->
                                    viewModel.importScreenshotFromUri(context.contentResolver, uri)
                                },
                                onRemoveScreenshot = viewModel::clearScreenshot,
                                onClearClicked = viewModel::clearLogInput,
                                onSampleSelected = viewModel::loadSamplePreset,
                                onLanguageSelected = viewModel::setAiLanguage,
                                onToggleAutoRedact = viewModel::toggleAutoRedact,
                                onAddCustomRule = viewModel::addCustomRedactionPattern,
                                onRemoveCustomRule = viewModel::removeCustomRedactionPattern,
                                onAnalyzeClicked = {
                                    viewModel.analyzeCurrentLog {
                                        navigateTo(AppRoutes.AI_FIX)
                                    }
                                },
                                onInspectLogsClicked = { navigateTo(AppRoutes.LOGS) }
                            )
                        }

                        composable(AppRoutes.LOGS) {
                            LogExplorerScreen(
                                uiState = uiState,
                                onFilterSelected = viewModel::setSeverityFilter,
                                onSearchChanged = viewModel::setSearchQuery,
                                onToggleRegexSearch = viewModel::toggleRegexSearch,
                                onToggleAppFramesOnly = viewModel::toggleAppFramesOnly,
                                onToggleGroupDuplicates = viewModel::toggleGroupDuplicates,
                                onDiagnoseEntry = { entry ->
                                    viewModel.analyzeSingleEntry(entry) {
                                        navigateTo(AppRoutes.AI_FIX)
                                    }
                                },
                                onCopiedMessage = {
                                    android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                                },
                                onGoToInspect = { navigateTo(AppRoutes.INSPECT) }
                            )
                        }

                        composable(AppRoutes.AI_FIX) {
                            AiFixScreen(
                                uiState = uiState,
                                onRetryAnalyze = {
                                    viewModel.analyzeCurrentLog()
                                },
                                onSendFollowUp = viewModel::sendFollowUpQuestion,
                                onClearChat = viewModel::clearChat,
                                onGenerateTest = viewModel::generateRegressionTest,
                                onOpenReport = { navigateTo(AppRoutes.REPORT) },
                                onGoToInspect = { navigateTo(AppRoutes.INSPECT) },
                                onCodeCopied = {
                                    android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        composable(AppRoutes.REPORT) {
                            ReportScreen(
                                uiState = uiState,
                                onToggleQaItem = viewModel::toggleQaChecklistItem,
                                onStatusSelected = viewModel::updateActiveReportStatus,
                                onDeveloperNotesChanged = viewModel::updateDeveloperNotesInput,
                                onSaveDeveloperNotes = viewModel::saveDeveloperNotes,
                                onExportPdf = { viewModel.exportAndSharePdf(context) },
                                onSaveToHistory = viewModel::saveCurrentDiagnosisToHistory,
                                onCopiedMarkdown = {
                                    android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                                },
                                onGoToInspect = { navigateTo(AppRoutes.INSPECT) }
                            )
                        }

                        composable(AppRoutes.HISTORY) {
                            HistoryScreen(
                                uiState = uiState,
                                onSearchChanged = viewModel::setHistorySearchQuery,
                                onStatusFilterSelected = viewModel::setSelectedStatusFilter,
                                onUpdateReportStatus = viewModel::updateReportStatus,
                                onTogglePin = viewModel::toggleReportPinned,
                                onOpenReport = { entity ->
                                    viewModel.openSavedReport(entity) {
                                        navigateTo(AppRoutes.AI_FIX)
                                    }
                                },
                                onDeleteReport = viewModel::deleteReport
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIconWithBadge(
    dest: NavDestination,
    selected: Boolean,
    criticalCount: Int,
    hasDiagnosis: Boolean
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    when {
        dest.route == AppRoutes.LOGS && criticalCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ) {
                        Text(if (criticalCount > 99) "99+" else "$criticalCount")
                    }
                }
            ) {
                Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
            }
        }
        dest.route == AppRoutes.AI_FIX && hasDiagnosis -> {
            BadgedBox(
                badge = {
                    Badge(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                }
            ) {
                Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
            }
        }
        else -> {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    }
}
