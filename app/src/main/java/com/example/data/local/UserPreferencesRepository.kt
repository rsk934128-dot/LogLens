package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.logLensDataStore: DataStore<Preferences> by preferencesDataStore(name = "loglens_prefs")

data class UserPreferences(
    val darkTheme: Boolean = true,
    val aiLanguage: AiLanguage = AiLanguage.BENGALI,
    val autoRedactEnabled: Boolean = true,
    val groupDuplicates: Boolean = false,
    val customRedactionPatterns: List<String> = emptyList()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val AI_LANGUAGE = stringPreferencesKey("ai_language")
        val AUTO_REDACT = booleanPreferencesKey("auto_redact_enabled")
        val GROUP_DUPLICATES = booleanPreferencesKey("group_duplicates")
        val CUSTOM_REDACTION_PATTERNS = stringSetPreferencesKey("custom_redaction_patterns")
    }

    val preferences: Flow<UserPreferences> = context.logLensDataStore.data.map { prefs ->
        val langCode = prefs[Keys.AI_LANGUAGE] ?: AiLanguage.BENGALI.code
        val lang = AiLanguage.entries.firstOrNull { it.code == langCode } ?: AiLanguage.BENGALI
        val patterns = prefs[Keys.CUSTOM_REDACTION_PATTERNS].orEmpty()
            .filter { it.isNotBlank() }
            .sorted()
        UserPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            aiLanguage = lang,
            autoRedactEnabled = prefs[Keys.AUTO_REDACT] ?: true,
            groupDuplicates = prefs[Keys.GROUP_DUPLICATES] ?: false,
            customRedactionPatterns = patterns
        )
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.logLensDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setAiLanguage(language: AiLanguage) {
        context.logLensDataStore.edit { it[Keys.AI_LANGUAGE] = language.code }
    }

    suspend fun setAutoRedactEnabled(enabled: Boolean) {
        context.logLensDataStore.edit { it[Keys.AUTO_REDACT] = enabled }
    }

    suspend fun setGroupDuplicates(enabled: Boolean) {
        context.logLensDataStore.edit { it[Keys.GROUP_DUPLICATES] = enabled }
    }

    suspend fun addCustomRedactionPattern(pattern: String) {
        val cleaned = pattern.trim()
        if (cleaned.isEmpty()) return
        context.logLensDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_REDACTION_PATTERNS].orEmpty()
            prefs[Keys.CUSTOM_REDACTION_PATTERNS] = current + cleaned
        }
    }

    suspend fun removeCustomRedactionPattern(pattern: String) {
        context.logLensDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_REDACTION_PATTERNS].orEmpty()
            prefs[Keys.CUSTOM_REDACTION_PATTERNS] = current - pattern
        }
    }
}

