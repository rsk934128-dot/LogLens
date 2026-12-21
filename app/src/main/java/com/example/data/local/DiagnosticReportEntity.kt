package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_reports")
data class DiagnosticReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val severityRating: String,
    val sourceName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val rawLogSnippet: String,
    val deviceSummary: String,
    val severityCountsJson: String,
    val diagnosisJson: String,
    val checkedQaIndices: String = "",
    val status: String = "OPEN",
    val chatHistoryJson: String = "",
    val isPinned: Boolean = false,
    val developerNotes: String = "",
    val generatedUnitTest: String = ""
)

