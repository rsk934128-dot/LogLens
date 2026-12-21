package com.example.data.local

import com.example.data.model.ChatMessage
import com.example.data.model.ReportStatus
import com.example.data.parser.LogParserEngine
import kotlinx.coroutines.flow.Flow

class ReportRepository(private val dao: DiagnosticReportDao) {
    val reports: Flow<List<DiagnosticReportEntity>> = dao.observeAllReports()

    suspend fun saveReport(report: DiagnosticReportEntity): Long = dao.insertReport(report)

    suspend fun updateCheckedQa(reportId: Long, indices: Set<Int>) {
        val serialized = indices.sorted().joinToString(",")
        dao.updateCheckedQa(reportId, serialized)
    }

    suspend fun updateStatus(reportId: Long, status: ReportStatus) {
        dao.updateStatus(reportId, status.name)
    }

    suspend fun updateChatHistory(reportId: Long, messages: List<ChatMessage>) {
        dao.updateChatHistory(reportId, LogParserEngine.chatMessagesToJson(messages))
    }

    suspend fun updatePinned(reportId: Long, isPinned: Boolean) {
        dao.updatePinned(reportId, isPinned)
    }

    suspend fun updateDeveloperNotes(reportId: Long, notes: String) {
        dao.updateDeveloperNotes(reportId, notes)
    }

    suspend fun updateGeneratedUnitTest(reportId: Long, testCode: String) {
        dao.updateGeneratedUnitTest(reportId, testCode)
    }

    suspend fun deleteReport(reportId: Long) = dao.deleteReportById(reportId)
}

