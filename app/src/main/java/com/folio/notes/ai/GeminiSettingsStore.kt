package com.folio.notes.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GeminiModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String
) {
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        subtitle = "Fastest & free-tier friendly (Recommended)"
    ),
    GEMINI_3_6_FLASH(
        modelId = "gemini-3.6-flash",
        displayName = "Gemini 3.6 Flash",
        subtitle = "Balanced multimodal speed & intelligence"
    ),
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        subtitle = "Strongest Flash for complex math & diagrams"
    ),
    GEMINI_4_HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        subtitle = "Gemini 4 reasoning for study & document analysis"
    )
}

data class GeminiSettings(
    val apiKey: String = "",
    val modelId: String = GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    val modelDisplayName: String
        get() = GeminiModelOption.entries.find { it.modelId == modelId }?.displayName ?: modelId
}

interface GeminiSettingsStore {
    val settingsFlow: StateFlow<GeminiSettings>
    fun saveSettings(apiKey: String, modelId: String)
    fun clearApiKey()
}

/**
 * Stores the user's Gemini API key privately in on-device SharedPreferences.
 * Automatically migrates deprecated v2.x model IDs to Gemini 3.5 Flash-Lite.
 */
class SharedPrefsGeminiSettingsStore(context: Context) : GeminiSettingsStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(readFromPrefs())
    override val settingsFlow: StateFlow<GeminiSettings> = _settingsFlow.asStateFlow()

    override fun saveSettings(apiKey: String, modelId: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().ifEmpty { GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId }
        prefs.edit()
            .putString(KEY_API_KEY, cleanKey)
            .putString(KEY_MODEL_ID, cleanModel)
            .apply()
        _settingsFlow.value = GeminiSettings(apiKey = cleanKey, modelId = cleanModel)
    }

    override fun clearApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
        _settingsFlow.value = _settingsFlow.value.copy(apiKey = "")
    }

    private fun readFromPrefs(): GeminiSettings {
        val rawModel = prefs.getString(KEY_MODEL_ID, GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId)
            ?: GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId
        val migratedModel = if (rawModel in DEPRECATED_MODELS) {
            prefs.edit().putString(KEY_MODEL_ID, GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId).apply()
            GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId
        } else {
            rawModel
        }
        return GeminiSettings(
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            modelId = migratedModel
        )
    }

    private companion object {
        const val PREFS_NAME = "folio_gemini_prefs"
        const val KEY_API_KEY = "gemini_api_key"
        const val KEY_MODEL_ID = "gemini_model_id"
        val DEPRECATED_MODELS = setOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
    }
}

class InMemoryGeminiSettingsStore(
    initial: GeminiSettings = GeminiSettings()
) : GeminiSettingsStore {

    private val _settingsFlow = MutableStateFlow(initial)
    override val settingsFlow: StateFlow<GeminiSettings> = _settingsFlow.asStateFlow()

    override fun saveSettings(apiKey: String, modelId: String) {
        _settingsFlow.value = GeminiSettings(
            apiKey = apiKey.trim(),
            modelId = modelId.trim().ifEmpty { GeminiModelOption.GEMINI_3_5_FLASH_LITE.modelId }
        )
    }

    override fun clearApiKey() {
        _settingsFlow.value = _settingsFlow.value.copy(apiKey = "")
    }
}
