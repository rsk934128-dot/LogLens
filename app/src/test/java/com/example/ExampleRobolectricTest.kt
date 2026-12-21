package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChatMessage
import com.example.data.parser.LogParserEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `round trips chat messages json`() {
    val original = listOf(
      ChatMessage(
        id = 1L,
        isUser = true,
        text = "Why did MainActivity throw NullPointerException?",
        timestampMs = 1700000001000L
      ),
      ChatMessage(
        id = 2L,
        isUser = false,
        text = "The intent extra was null after process death.\nCheck `intent.getStringExtra(...)` safely.",
        timestampMs = 1700000005000L
      )
    )

    val json = LogParserEngine.chatMessagesToJson(original)
    val decoded = LogParserEngine.chatMessagesFromJson(json)

    assertEquals(original, decoded)
    assertTrue(LogParserEngine.chatMessagesFromJson("").isEmpty())
    assertTrue(LogParserEngine.chatMessagesFromJson("   ").isEmpty())
  }

  @Test
  fun `markdown export includes notes chat and junit test`() {
    val diagnosis = com.example.data.model.AiDiagnosis(
      title = "NullPointer in Checkout",
      severityRating = "CRITICAL",
      confidence = "High",
      executiveSummary = "Cart was null after process death.",
      rootCause = "Missing SavedStateHandle fallback.",
      lineInsights = emptyList(),
      codeFixes = emptyList(),
      qaChecklist = listOf("Kill process on checkout screen"),
      preventionTips = listOf("Use non-null default state")
    )
    val md = com.example.ui.components.MarkdownExporter.generateReport(
      diagnosis = diagnosis,
      summary = com.example.data.model.ParsedLogSummary(),
      sourceName = "checkout.log",
      checkedQaIndices = setOf(0),
      developerNotes = "Reproduced on Pixel 8 Pro (JIRA-412).",
      chatMessages = listOf(
        ChatMessage(id = 1L, isUser = true, text = "Can this happen on config change?"),
        ChatMessage(id = 2L, isUser = false, text = "No, ViewModel survives rotation.")
      ),
      generatedUnitTest = "@Test fun handlesMissingCart() { /* assert safe */ }"
    )

    assertTrue(md.contains("## 9. Developer Notes"))
    assertTrue(md.contains("JIRA-412"))
    assertTrue(md.contains("## 10. Follow-Up AI Q&A"))
    assertTrue(md.contains("ViewModel survives rotation."))
    assertTrue(md.contains("## 11. Regression Unit Test"))
    assertTrue(md.contains("handlesMissingCart"))
  }
}


