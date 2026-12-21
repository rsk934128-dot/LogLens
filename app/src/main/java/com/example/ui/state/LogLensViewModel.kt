package com.example.ui.state

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiDiagnosticService
import com.example.data.local.DiagnosticReportEntity
import com.example.data.local.ReportRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AiDiagnosis
import com.example.data.model.AiLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.DeviceProperties
import com.example.data.model.LogEntry
import com.example.data.model.LogSeverity
import com.example.data.model.ParsedLogSummary
import com.example.data.model.ReportStatus
import com.example.data.model.SampleLogPreset
import com.example.data.parser.LogParserEngine
import com.example.data.parser.LogRedactor
import com.example.data.parser.RedactionResult
import com.example.ui.components.PdfReportExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "LogLensViewModel"
private const val MAX_FILE_READ_CHARS = 180_000
private const val MAX_SCREENSHOT_DIM = 1600

class LogLensViewModel(
    private val repository: ReportRepository,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val aiService: GeminiDiagnosticService = GeminiDiagnosticService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogLensUiState())
    val uiState: StateFlow<LogLensUiState> = _uiState.asStateFlow()
    private var nextChatId = 1L

    init {
        viewModelScope.launch {
            repository.reports.collect { list ->
                _uiState.update { it.copy(savedReports = list) }
            }
        }
        preferencesRepository?.let { repo ->
            viewModelScope.launch {
                repo.preferences.collect { prefs ->
                    _uiState.update { state ->
                        state.copy(
                            darkTheme = prefs.darkTheme,
                            aiLanguage = prefs.aiLanguage,
                            autoRedactEnabled = prefs.autoRedactEnabled,
                            groupDuplicates = prefs.groupDuplicates,
                            customRedactionPatterns = prefs.customRedactionPatterns,
                            redactionResult = if (state.rawLogInput.isNotEmpty()) {
                                LogRedactor.redact(state.rawLogInput, prefs.customRedactionPatterns)
                            } else {
                                state.redactionResult
                            }
                        )
                    }
                }
            }
        }
    }

    fun toggleTheme() {
        val next = !_uiState.value.darkTheme
        _uiState.update { it.copy(darkTheme = next) }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.setDarkTheme(next) }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(userMessage = null, importError = null) }
    }

    fun setAiLanguage(language: AiLanguage) {
        _uiState.update { it.copy(aiLanguage = language) }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.setAiLanguage(language) }
        }
    }

    fun toggleAutoRedact() {
        val next = !_uiState.value.autoRedactEnabled
        _uiState.update { it.copy(autoRedactEnabled = next) }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.setAutoRedactEnabled(next) }
        }
    }

    fun toggleGroupDuplicates() {
        val next = !_uiState.value.groupDuplicates
        _uiState.update { it.copy(groupDuplicates = next) }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.setGroupDuplicates(next) }
        }
    }

    fun toggleRegexSearch() {
        _uiState.update { it.copy(regexSearchEnabled = !it.regexSearchEnabled) }
    }

    fun addCustomRedactionPattern(pattern: String) {
        val cleaned = pattern.trim()
        if (cleaned.isEmpty()) return
        val nextPatterns = (_uiState.value.customRedactionPatterns + cleaned).distinct().sorted()
        _uiState.update { state ->
            state.copy(
                customRedactionPatterns = nextPatterns,
                redactionResult = if (state.rawLogInput.isNotEmpty()) {
                    LogRedactor.redact(state.rawLogInput, nextPatterns)
                } else {
                    state.redactionResult
                },
                userMessage = "Custom rule added"
            )
        }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.addCustomRedactionPattern(cleaned) }
        }
    }

    fun removeCustomRedactionPattern(pattern: String) {
        val nextPatterns = _uiState.value.customRedactionPatterns.filterNot { it == pattern }
        _uiState.update { state ->
            state.copy(
                customRedactionPatterns = nextPatterns,
                redactionResult = if (state.rawLogInput.isNotEmpty()) {
                    LogRedactor.redact(state.rawLogInput, nextPatterns)
                } else {
                    state.redactionResult
                }
            )
        }
        preferencesRepository?.let { repo ->
            viewModelScope.launch { repo.removeCustomRedactionPattern(pattern) }
        }
    }

    fun updateDeveloperNotesInput(notes: String) {
        _uiState.update { it.copy(developerNotes = notes) }
    }

    fun saveDeveloperNotes() {
        val current = _uiState.value
        val reportId = current.activeReportId
        if (reportId != null && reportId > 0L) {
            viewModelScope.launch {
                repository.updateDeveloperNotes(reportId, current.developerNotes)
                _uiState.update { it.copy(userMessage = "Developer notes saved") }
            }
        } else {
            _uiState.update { it.copy(userMessage = "Notes attached — save report to keep them") }
        }
    }

    fun toggleReportPinned(reportId: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            repository.updatePinned(reportId, !currentlyPinned)
            _uiState.update {
                it.copy(userMessage = if (!currentlyPinned) "Report pinned" else "Report unpinned")
            }
        }
    }

    fun toggleAppFramesOnly() {
        _uiState.update { it.copy(appFramesOnly = !it.appFramesOnly) }
    }

    fun setHistorySearchQuery(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun setSelectedStatusFilter(status: ReportStatus?) {
        _uiState.update { it.copy(selectedStatusFilter = status) }
    }

    fun onRawLogChanged(newText: String) {
        val summary = LogParserEngine.parseLogcat(newText)
        val redaction = LogRedactor.redact(newText, _uiState.value.customRedactionPatterns)
        _uiState.update {
            it.copy(
                rawLogInput = newText,
                parsedSummary = summary,
                redactionResult = redaction,
                importError = null
            )
        }
    }

    fun loadSamplePreset(preset: SampleLogPreset) {
        val summary = LogParserEngine.parseLogcat(preset.rawLog)
        val redaction = LogRedactor.redact(preset.rawLog, _uiState.value.customRedactionPatterns)
        _uiState.update {
            it.copy(
                rawLogInput = preset.rawLog,
                sourceName = "Sample: ${preset.title}",
                parsedSummary = summary,
                redactionResult = redaction,
                selectedSeverityFilter = null,
                searchQuery = "",
                importError = null,
                activeReportId = null,
                activeReportStatus = ReportStatus.OPEN,
                checkedQaIndices = emptySet(),
                chatMessages = emptyList(),
                chatStreamingText = "",
                chatError = null,
                generatedUnitTest = null,
                testGenError = null,
                developerNotes = "",
                userMessage = "Loaded ${preset.title} sample"
            )
        }
    }

    fun pasteLogText(text: String?) {
        if (text.isNullOrBlank()) {
            _uiState.update { it.copy(userMessage = "Clipboard is empty") }
            return
        }
        val summary = LogParserEngine.parseLogcat(text)
        val redaction = LogRedactor.redact(text, _uiState.value.customRedactionPatterns)
        _uiState.update {
            it.copy(
                rawLogInput = text,
                sourceName = "Clipboard Paste",
                parsedSummary = summary,
                redactionResult = redaction,
                selectedSeverityFilter = null,
                importError = null,
                activeReportId = null,
                activeReportStatus = ReportStatus.OPEN,
                checkedQaIndices = emptySet(),
                chatMessages = emptyList(),
                chatStreamingText = "",
                chatError = null,
                generatedUnitTest = null,
                testGenError = null,
                developerNotes = "",
                userMessage = "Pasted ${summary.totalLines} lines"
            )
        }
    }

    fun clearLogInput() {
        _uiState.update {
            it.copy(
                rawLogInput = "",
                sourceName = "Direct Paste",
                screenshotBitmap = null,
                screenshotName = null,
                parsedSummary = ParsedLogSummary(),
                redactionResult = RedactionResult("", 0, emptyMap()),
                selectedSeverityFilter = null,
                searchQuery = "",
                importError = null,
                aiState = AiAnalysisState.Idle,
                chatMessages = emptyList(),
                chatStreamingText = "",
                chatError = null,
                generatedUnitTest = null,
                isGeneratingTest = false,
                testGenError = null,
                developerNotes = "",
                activeReportId = null,
                activeReportStatus = ReportStatus.OPEN,
                checkedQaIndices = emptySet()
            )
        }
    }

    fun receiveSharedText(sharedText: String, sourceLabel: String = "Shared Text") {
        if (sharedText.isBlank()) return
        val summary = LogParserEngine.parseLogcat(sharedText)
        val redaction = LogRedactor.redact(sharedText, _uiState.value.customRedactionPatterns)
        _uiState.update {
            it.copy(
                rawLogInput = sharedText,
                sourceName = sourceLabel,
                parsedSummary = summary,
                redactionResult = redaction,
                selectedSeverityFilter = null,
                searchQuery = "",
                importError = null,
                generatedUnitTest = null,
                testGenError = null,
                developerNotes = "",
                activeReportId = null,
                activeReportStatus = ReportStatus.OPEN,
                checkedQaIndices = emptySet(),
                chatMessages = emptyList(),
                chatStreamingText = "",
                chatError = null,
                userMessage = "Received shared log (${summary.entries.size} entries)"
            )
        }
    }

    fun importScreenshotFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingFile = true, importError = null) }
            try {
                val (fileName, bitmap) = withContext(Dispatchers.IO) {
                    val name = queryDisplayName(contentResolver, uri) ?: "crash_screenshot.png"
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    var sampleSize = 1
                    while (maxDim / sampleSize > MAX_SCREENSHOT_DIM * 2) {
                        sampleSize *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val rawBitmap = contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    } ?: throw IllegalStateException("Could not decode the selected screenshot.")

                    val scaled = if (maxOf(rawBitmap.width, rawBitmap.height) > MAX_SCREENSHOT_DIM) {
                        val ratio = MAX_SCREENSHOT_DIM.toFloat() / maxOf(rawBitmap.width, rawBitmap.height).toFloat()
                        val w = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
                        val h = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(rawBitmap, w, h, true)
                    } else {
                        rawBitmap
                    }
                    name to scaled
                }

                _uiState.update {
                    it.copy(
                        isImportingFile = false,
                        screenshotBitmap = bitmap,
                        screenshotName = fileName,
                        userMessage = "Screenshot attached for Gemini Vision"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load screenshot", e)
                _uiState.update {
                    it.copy(
                        isImportingFile = false,
                        importError = e.localizedMessage ?: "Failed to load screenshot image."
                    )
                }
            }
        }
    }

    fun clearScreenshot() {
        _uiState.update { it.copy(screenshotBitmap = null, screenshotName = null) }
    }

    fun setSeverityFilter(severity: LogSeverity?) {
        _uiState.update { it.copy(selectedSeverityFilter = severity) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearChat() {
        val reportId = _uiState.value.activeReportId
        _uiState.update {
            it.copy(chatMessages = emptyList(), chatStreamingText = "", chatError = null)
        }
        if (reportId != null && reportId > 0L) {
            viewModelScope.launch { repository.updateChatHistory(reportId, emptyList()) }
        }
    }

    fun importFileFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingFile = true, importError = null) }
            try {
                val (fileName, content) = withContext(Dispatchers.IO) {
                    val name = queryDisplayName(contentResolver, uri) ?: "imported_log.txt"
                    val isZip = name.lowercase().endsWith(".zip") ||
                        contentResolver.getType(uri)?.contains("zip", ignoreCase = true) == true
                    val text = contentResolver.openInputStream(uri)?.use { stream ->
                        if (isZip) {
                            LogParserEngine.readZipContent(stream, MAX_FILE_READ_CHARS)
                        } else {
                            stream.bufferedReader(Charsets.UTF_8).use { reader ->
                                val buf = CharArray(4096)
                                val sb = StringBuilder()
                                var count: Int
                                while (reader.read(buf).also { count = it } != -1 && sb.length < MAX_FILE_READ_CHARS) {
                                    val remain = MAX_FILE_READ_CHARS - sb.length
                                    sb.append(buf, 0, minOf(count, remain))
                                }
                                sb.toString()
                            }
                        }
                    } ?: throw IllegalStateException("Could not open selected file.")
                    name to text
                }

                if (content.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isImportingFile = false,
                            importError = "The selected file is empty or contains no supported text logs (.txt, .log, .prop)."
                        )
                    }
                    return@launch
                }

                val summary = LogParserEngine.parseLogcat(content)
                val redaction = LogRedactor.redact(content, _uiState.value.customRedactionPatterns)
                _uiState.update {
                    it.copy(
                        isImportingFile = false,
                        rawLogInput = content,
                        sourceName = fileName,
                        parsedSummary = summary,
                        redactionResult = redaction,
                        selectedSeverityFilter = null,
                        searchQuery = "",
                        activeReportId = null,
                        activeReportStatus = ReportStatus.OPEN,
                        checkedQaIndices = emptySet(),
                        chatMessages = emptyList(),
                        chatStreamingText = "",
                        chatError = null,
                        generatedUnitTest = null,
                        testGenError = null,
                        developerNotes = "",
                        userMessage = "Imported $fileName (${summary.entries.size} entries)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import file", e)
                _uiState.update {
                    it.copy(
                        isImportingFile = false,
                        importError = e.localizedMessage ?: "Failed to read the selected file."
                    )
                }
            }
        }
    }

    private fun queryDisplayName(contentResolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    fun analyzeCurrentLog(onNavigateToAiFix: (() -> Unit)? = null) {
        val current = _uiState.value
        val logText = current.rawLogInput.trim()
        val screenshot = current.screenshotBitmap
        if (logText.isEmpty() && screenshot == null) {
            _uiState.update { it.copy(userMessage = "Paste a log or attach a screenshot first") }
            return
        }
        val payloadForAi = if (current.autoRedactEnabled && logText.isNotEmpty()) {
            LogRedactor.redact(logText, current.customRedactionPatterns).sanitizedText
        } else {
            logText
        }
        val effectiveSource = when {
            logText.isEmpty() && screenshot != null -> "Screenshot: ${current.screenshotName ?: "image"}"
            logText.isNotEmpty() && screenshot != null -> "${current.sourceName} + Screenshot"
            else -> current.sourceName
        }

        runDiagnosis(
            logText = payloadForAi,
            summary = current.parsedSummary,
            sourceName = effectiveSource,
            language = current.aiLanguage,
            screenshot = screenshot,
            onNavigateToAiFix = onNavigateToAiFix
        )
    }

    fun analyzeSingleEntry(entry: LogEntry, onNavigateToAiFix: () -> Unit) {
        val current = _uiState.value
        val entryRaw = entry.fullText
        val payloadForAi = if (current.autoRedactEnabled) {
            LogRedactor.redact(entryRaw, current.customRedactionPatterns).sanitizedText
        } else {
            entryRaw
        }
        val singleSummary = ParsedLogSummary(
            entries = listOf(entry),
            deviceProperties = current.parsedSummary.deviceProperties,
            severityCounts = mapOf(entry.severity to 1),
            totalLines = entryRaw.lines().size
        )
        runDiagnosis(
            logText = payloadForAi,
            summary = singleSummary,
            sourceName = "Entry: ${entry.tag}",
            language = current.aiLanguage,
            screenshot = null,
            onNavigateToAiFix = onNavigateToAiFix
        )
    }

    private fun runDiagnosis(
        logText: String,
        summary: ParsedLogSummary,
        sourceName: String,
        language: AiLanguage,
        screenshot: Bitmap?,
        onNavigateToAiFix: (() -> Unit)?
    ) {
        onNavigateToAiFix?.invoke()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiState = AiAnalysisState.Loading("Preparing input for Gemini AI…"),
                    chatMessages = emptyList(),
                    chatStreamingText = "",
                    chatError = null,
                    generatedUnitTest = null,
                    isGeneratingTest = false,
                    testGenError = null
                )
            }
            try {
                val diagnosis = aiService.analyzeLog(
                    rawLog = logText,
                    summary = summary,
                    language = language,
                    screenshot = screenshot,
                    onStatusUpdate = { status ->
                        _uiState.update { it.copy(aiState = AiAnalysisState.Loading(status)) }
                    }
                )
                val savedId = saveDiagnosisInternal(
                    diagnosis = diagnosis,
                    summary = summary,
                    sourceName = sourceName,
                    rawLog = logText.ifBlank { "[Diagnosed from attached screenshot]" },
                    status = ReportStatus.OPEN
                )
                _uiState.update {
                    it.copy(
                        aiState = AiAnalysisState.Success(diagnosis),
                        activeReportId = savedId,
                        activeReportStatus = ReportStatus.OPEN,
                        checkedQaIndices = emptySet(),
                        userMessage = "Diagnosis complete & saved locally"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                _uiState.update {
                    it.copy(aiState = AiAnalysisState.Error("Analysis timed out. Please retry with a shorter log excerpt."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _uiState.update {
                    it.copy(aiState = AiAnalysisState.Error(e.localizedMessage ?: "Gemini AI diagnosis failed."))
                }
            }
        }
    }

    fun sendFollowUpQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        val current = _uiState.value
        val diagnosis = (current.aiState as? AiAnalysisState.Success)?.diagnosis ?: return
        if (current.isChatStreaming) return

        val safeQuestion = if (current.autoRedactEnabled) {
            LogRedactor.redact(question, current.customRedactionPatterns).sanitizedText
        } else {
            question
        }
        val safeLogContext = if (current.autoRedactEnabled) {
            LogRedactor.redact(current.rawLogInput, current.customRedactionPatterns).sanitizedText
        } else {
            current.rawLogInput
        }

        val historyBefore = current.chatMessages
        val userMsg = ChatMessage(id = nextChatId++, isUser = true, text = question)
        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                isChatStreaming = true,
                chatStreamingText = "",
                chatError = null
            )
        }

        viewModelScope.launch {
            try {
                val reply = aiService.askFollowUp(
                    question = safeQuestion,
                    diagnosis = diagnosis,
                    rawLog = safeLogContext,
                    language = current.aiLanguage,
                    history = historyBefore,
                    onDelta = { partial ->
                        _uiState.update { it.copy(chatStreamingText = partial) }
                    }
                )
                val modelMsg = ChatMessage(id = nextChatId++, isUser = false, text = reply)
                val updatedMessages = _uiState.value.chatMessages + modelMsg
                _uiState.update {
                    it.copy(
                        chatMessages = updatedMessages,
                        chatStreamingText = "",
                        isChatStreaming = false
                    )
                }
                val reportId = _uiState.value.activeReportId
                if (reportId != null && reportId > 0L) {
                    repository.updateChatHistory(reportId, updatedMessages)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Follow-up chat timed out", e)
                _uiState.update {
                    it.copy(
                        isChatStreaming = false,
                        chatStreamingText = "",
                        chatError = "Follow-up timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Follow-up chat failed", e)
                _uiState.update {
                    it.copy(
                        isChatStreaming = false,
                        chatStreamingText = "",
                        chatError = e.localizedMessage ?: "Follow-up question failed."
                    )
                }
            }
        }
    }

    fun generateRegressionTest() {
        val current = _uiState.value
        val diagnosis = (current.aiState as? AiAnalysisState.Success)?.diagnosis ?: return
        if (current.isGeneratingTest) return

        val safeLog = if (current.autoRedactEnabled && current.rawLogInput.isNotBlank()) {
            LogRedactor.redact(current.rawLogInput, current.customRedactionPatterns).sanitizedText
        } else {
            current.rawLogInput
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isGeneratingTest = true, testGenError = null, generatedUnitTest = "")
            }
            try {
                val testCode = aiService.generateRegressionTest(
                    diagnosis = diagnosis,
                    rawLog = safeLog,
                    onDelta = { partial ->
                        _uiState.update { it.copy(generatedUnitTest = partial) }
                    }
                )
                _uiState.update {
                    it.copy(
                        isGeneratingTest = false,
                        generatedUnitTest = testCode,
                        userMessage = "JUnit regression test ready & saved"
                    )
                }
                val reportId = _uiState.value.activeReportId
                if (reportId != null && reportId > 0L) {
                    repository.updateGeneratedUnitTest(reportId, testCode)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Regression test generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGeneratingTest = false,
                        testGenError = "Test generation timed out. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regression test generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingTest = false,
                        testGenError = e.localizedMessage ?: "Failed to generate JUnit test."
                    )
                }
            }
        }
    }

    fun exportAndSharePdf(context: Context) {
        val current = _uiState.value
        val diagnosis = (current.aiState as? AiAnalysisState.Success)?.diagnosis ?: return
        if (current.isExportingPdf) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExportingPdf = true) }
            try {
                val uri = withContext(Dispatchers.IO) {
                    PdfReportExporter.generateAndGetUri(
                        context = context,
                        diagnosis = diagnosis,
                        summary = current.parsedSummary,
                        sourceName = current.sourceName,
                        status = current.activeReportStatus,
                        checkedQaIndices = current.checkedQaIndices,
                        developerNotes = current.developerNotes,
                        chatMessages = current.chatMessages,
                        generatedUnitTest = current.generatedUnitTest
                    )
                }
                _uiState.update { it.copy(isExportingPdf = false) }
                PdfReportExporter.sharePdf(context, uri, "LogLens Report: ${diagnosis.title}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to export PDF", e)
                _uiState.update {
                    it.copy(
                        isExportingPdf = false,
                        userMessage = e.localizedMessage ?: "Failed to generate PDF report"
                    )
                }
            }
        }
    }

    private suspend fun saveDiagnosisInternal(
        diagnosis: AiDiagnosis,
        summary: ParsedLogSummary,
        sourceName: String,
        rawLog: String,
        status: ReportStatus
    ): Long {
        return runCatching {
            val entity = DiagnosticReportEntity(
                title = diagnosis.title,
                severityRating = diagnosis.severityRating,
                sourceName = sourceName,
                createdAt = System.currentTimeMillis(),
                rawLogSnippet = rawLog.take(12_000),
                deviceSummary = summary.deviceProperties.toShortSummary(),
                severityCountsJson = LogParserEngine.severityCountsToJson(summary.severityCounts),
                diagnosisJson = LogParserEngine.diagnosisToJson(diagnosis),
                checkedQaIndices = "",
                status = status.name,
                chatHistoryJson = LogParserEngine.chatMessagesToJson(_uiState.value.chatMessages),
                isPinned = false,
                developerNotes = _uiState.value.developerNotes,
                generatedUnitTest = _uiState.value.generatedUnitTest.orEmpty()
            )
            repository.saveReport(entity)
        }.onFailure { err ->
            Log.e(TAG, "Failed to persist report locally", err)
        }.getOrDefault(0L)
    }

    fun saveCurrentDiagnosisToHistory() {
        val current = _uiState.value
        val diagnosis = (current.aiState as? AiAnalysisState.Success)?.diagnosis ?: return
        viewModelScope.launch {
            val id = saveDiagnosisInternal(
                diagnosis = diagnosis,
                summary = current.parsedSummary,
                sourceName = current.sourceName,
                rawLog = current.rawLogInput,
                status = current.activeReportStatus
            )
            _uiState.update {
                it.copy(
                    activeReportId = id.takeIf { v -> v > 0L },
                    userMessage = "Saved to History"
                )
            }
        }
    }

    fun updateActiveReportStatus(status: ReportStatus) {
        val reportId = _uiState.value.activeReportId
        _uiState.update { it.copy(activeReportStatus = status, userMessage = "Marked as ${status.label}") }
        if (reportId != null && reportId > 0L) {
            viewModelScope.launch {
                repository.updateStatus(reportId, status)
            }
        }
    }

    fun updateReportStatus(reportId: Long, status: ReportStatus) {
        viewModelScope.launch {
            repository.updateStatus(reportId, status)
            _uiState.update { state ->
                state.copy(
                    activeReportStatus = if (state.activeReportId == reportId) status else state.activeReportStatus,
                    userMessage = "Marked as ${status.label}"
                )
            }
        }
    }

    fun toggleQaChecklistItem(index: Int) {
        val current = _uiState.value
        val next = current.checkedQaIndices.toMutableSet().apply {
            if (!add(index)) remove(index)
        }.toSet()
        _uiState.update { it.copy(checkedQaIndices = next) }
        val reportId = current.activeReportId
        if (reportId != null && reportId > 0L) {
            viewModelScope.launch {
                repository.updateCheckedQa(reportId, next)
            }
        }
    }

    fun openSavedReport(entity: DiagnosticReportEntity, onOpened: () -> Unit) {
        val diagnosis = LogParserEngine.diagnosisFromJson(entity.diagnosisJson)
        if (diagnosis == null) {
            _uiState.update { it.copy(userMessage = "Could not load saved report") }
            return
        }
        val parsed = LogParserEngine.parseLogcat(entity.rawLogSnippet)
        val restoredCounts = LogParserEngine.severityCountsFromJson(entity.severityCountsJson)
            .ifEmpty { parsed.severityCounts }
        val restoredSummary = parsed.copy(
            severityCounts = restoredCounts,
            deviceProperties = if (parsed.deviceProperties.hasAny) {
                parsed.deviceProperties
            } else {
                DeviceProperties(model = entity.deviceSummary.takeIf { !it.startsWith("No device") })
            }
        )
        val checked = entity.checkedQaIndices
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()

        val restoredChat = LogParserEngine.chatMessagesFromJson(entity.chatHistoryJson)
        val maxChatId = restoredChat.maxOfOrNull { it.id } ?: 0L
        nextChatId = maxOf(nextChatId, maxChatId + 1L)

        _uiState.update {
            it.copy(
                rawLogInput = entity.rawLogSnippet,
                sourceName = entity.sourceName,
                screenshotBitmap = null,
                screenshotName = null,
                parsedSummary = restoredSummary,
                redactionResult = LogRedactor.redact(entity.rawLogSnippet, it.customRedactionPatterns),
                aiState = AiAnalysisState.Success(diagnosis),
                activeReportId = entity.id,
                activeReportStatus = ReportStatus.fromStorage(entity.status),
                checkedQaIndices = checked,
                chatMessages = restoredChat,
                chatStreamingText = "",
                chatError = null,
                generatedUnitTest = entity.generatedUnitTest.takeIf { code -> code.isNotBlank() },
                isGeneratingTest = false,
                testGenError = null,
                developerNotes = entity.developerNotes,
                userMessage = "Opened ${entity.title}"
            )
        }
        onOpened()
    }

    fun deleteReport(reportId: Long) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
            _uiState.update { state ->
                state.copy(
                    activeReportId = if (state.activeReportId == reportId) null else state.activeReportId,
                    userMessage = "Report deleted"
                )
            }
        }
    }

    class Factory(
        private val repository: ReportRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LogLensViewModel(repository, preferencesRepository) as T
        }
    }
}
