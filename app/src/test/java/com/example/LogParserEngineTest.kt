package com.example

import com.example.data.model.LogSeverity
import com.example.data.parser.LogParserEngine
import com.example.data.parser.SampleLogs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogParserEngineTest {

    @Test
    fun parsesThreadtimeAnrAndDeviceProperties() {
        val sample = SampleLogs.presets.first { it.id == "anr_deadlock" }.rawLog
        val summary = LogParserEngine.parseLogcat(sample)

        assertTrue(summary.entries.isNotEmpty())
        assertTrue((summary.severityCounts[LogSeverity.ANR] ?: 0) >= 1)
        assertEquals("SM-S928B", summary.deviceProperties.model)
        assertEquals("34", summary.deviceProperties.sdkInt)
        assertEquals("com.notesflow.app", summary.deviceProperties.packageName)
    }

    @Test
    fun parsesFatalStackTraceAndStrictMode() {
        val crashLog = SampleLogs.presets.first { it.id == "http_crash" }.rawLog
        val crashSummary = LogParserEngine.parseLogcat(crashLog)
        assertTrue((crashSummary.severityCounts[LogSeverity.FATAL] ?: 0) >= 1)
        assertTrue((crashSummary.severityCounts[LogSeverity.ERROR] ?: 0) >= 1)
        assertNotNull(crashSummary.entries.firstOrNull { it.stackTrace.isNotEmpty() })

        val strictLog = SampleLogs.presets.first { it.id == "strictmode_violation" }.rawLog
        val strictSummary = LogParserEngine.parseLogcat(strictLog)
        assertTrue((strictSummary.severityCounts[LogSeverity.STRICTMODE] ?: 0) >= 1)
    }

    @Test
    fun redactsSecretsAndEmailsSafely() {
        val raw = """
            E AuthClient: Authorization: Bearer superSecretToken12345
            E AuthClient: user email=dev.team@company.org failed login
            D Config: api_key="myTopSecretKeyValue"
            E Api: Key AIzaSyD1234567890abcdefghijklmno
        """.trimIndent()
        val result = com.example.data.parser.LogRedactor.redact(raw)

        assertTrue(result.totalCount >= 4)
        assertTrue(result.sanitizedText.contains("[REDACTED_TOKEN]"))
        assertTrue(result.sanitizedText.contains("[REDACTED_EMAIL]"))
        assertTrue(result.sanitizedText.contains("[REDACTED_SECRET]"))
        assertTrue(result.sanitizedText.contains("[REDACTED_API_KEY]"))
        assertTrue(!result.sanitizedText.contains("superSecretToken12345"))
        assertTrue(!result.sanitizedText.contains("dev.team@company.org"))
        assertTrue(!result.sanitizedText.contains("myTopSecretKeyValue"))
    }

    @Test
    fun redactsCustomPatternsAndFallsBackSafelyOnInvalidRegex() {
        val raw = "E Auth: employee=EMP-49201 host=corp[internal.local failed"
        val result = com.example.data.parser.LogRedactor.redact(
            rawText = raw,
            customPatterns = listOf("""EMP-\d{5}""", "corp[internal.local")
        )

        assertEquals(2, result.totalCount)
        assertEquals(2, result.breakdown["Custom rule"])
        assertTrue(!result.sanitizedText.contains("EMP-49201"))
        assertTrue(!result.sanitizedText.contains("corp[internal.local"))
        assertTrue(result.sanitizedText.contains("[REDACTED_CUSTOM]"))
    }
}

