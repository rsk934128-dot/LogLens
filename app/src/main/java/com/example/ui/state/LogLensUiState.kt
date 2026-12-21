package com.example.ui.state

import android.graphics.Bitmap
import com.example.data.local.DiagnosticReportEntity
import com.example.data.model.AiDiagnosis
import com.example.data.model.AiLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary
import com.example.data.model.ReportStatus
import com.example.data.parser.RedactionResult

object AppRoutes {
    const val INSPECT = "inspect"
    const val LOGS = "logs"
    const val AI_FIX = "ai_fix"
    const val REPORT = "report"
    const val HISTORY = "history"
}

sealed interface AiAnalysisState {
    data object Idle : AiAnalysisState
    data class Loading(val statusMessage: String) : AiAnalysisState
    data class Success(val diagnosis: AiDiagnosis) : AiAnalysisState
    data class Error(val message: String) : AiAnalysisState
}

data class LogLensUiState(
    val darkTheme: Boolean = true,
    val rawLogInput: String = "",
    val sourceName: String = "Direct Paste",
    val screenshotBitmap: Bitmap? = null,
    val screenshotName: String? = null,
    val isImportingFile: Boolean = false,
    val importError: String? = null,
    val parsedSummary: ParsedLogSummary = ParsedLogSummary(),
    val autoRedactEnabled: Boolean = true,
    val customRedactionPatterns: List<String> = emptyList(),
    val redactionResult: RedactionResult = RedactionResult("", 0, emptyMap()),
    val selectedSeverityFilter: LogSeverity? = null,
    val searchQuery: String = "",
    val regexSearchEnabled: Boolean = false,
    val appFramesOnly: Boolean = false,
    val groupDuplicates: Boolean = false,
    val aiLanguage: AiLanguage = AiLanguage.BENGALI,
    val aiState: AiAnalysisState = AiAnalysisState.Idle,
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatStreamingText: String = "",
    val isChatStreaming: Boolean = false,
    val chatError: String? = null,
    val generatedUnitTest: String? = null,
    val isGeneratingTest: Boolean = false,
    val testGenError: String? = null,
    val developerNotes: String = "",
    val activeReportId: Long? = null,
    val activeReportStatus: ReportStatus = ReportStatus.OPEN,
    val checkedQaIndices: Set<Int> = emptySet(),
    val isExportingPdf: Boolean = false,
    val savedReports: List<DiagnosticReportEntity> = emptyList(),
    val historySearchQuery: String = "",
    val selectedStatusFilter: ReportStatus? = null,
    val userMessage: String? = null
)

