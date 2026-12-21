package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticReportDao {
    @Query("SELECT * FROM diagnostic_reports ORDER BY isPinned DESC, createdAt DESC")
    fun observeAllReports(): Flow<List<DiagnosticReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DiagnosticReportEntity): Long

    @Query("UPDATE diagnostic_reports SET checkedQaIndices = :checkedIndices WHERE id = :reportId")
    suspend fun updateCheckedQa(reportId: Long, checkedIndices: String)

    @Query("UPDATE diagnostic_reports SET status = :status WHERE id = :reportId")
    suspend fun updateStatus(reportId: Long, status: String)

    @Query("UPDATE diagnostic_reports SET chatHistoryJson = :chatHistoryJson WHERE id = :reportId")
    suspend fun updateChatHistory(reportId: Long, chatHistoryJson: String)

    @Query("UPDATE diagnostic_reports SET isPinned = :isPinned WHERE id = :reportId")
    suspend fun updatePinned(reportId: Long, isPinned: Boolean)

    @Query("UPDATE diagnostic_reports SET developerNotes = :developerNotes WHERE id = :reportId")
    suspend fun updateDeveloperNotes(reportId: Long, developerNotes: String)

    @Query("UPDATE diagnostic_reports SET generatedUnitTest = :generatedUnitTest WHERE id = :reportId")
    suspend fun updateGeneratedUnitTest(reportId: Long, generatedUnitTest: String)

    @Query("DELETE FROM diagnostic_reports WHERE id = :reportId")
    suspend fun deleteReportById(reportId: Long)
}

