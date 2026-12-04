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
    GEMINI_2_5_FLASH(
        modelId = "gemini-2.5-flash",
        displayName = "Gemini 2.5 Flash",
        subtitle = "Fast & smart for everyday study (Recommended)"
    ),
    GEMINI_2_5_PRO(
        modelId = "gemini-2.5-pro",
        displayName = "Gemini 2.5 Pro",
        subtitle = "Deep reasoning for complex math & proofs"
    ),
    GEMINI_2_0_FLASH(
        modelId = "gemini-2.0-flash",
        displayName = "Gemini 2.0 Flash",
        subtitle = "Lightweight fallback model"
    )
}

data class GeminiSettings(
    val apiKey: String = "",
    val modelId: String = GeminiModelOption.GEMINI_2_5_FLASH.modelId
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
 * Never written to folio_library.json or synced to repository files.
 */
class SharedPrefsGeminiSettingsStore(context: Context) : GeminiSettingsStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(readFromPrefs())
    override val settingsFlow: StateFlow<GeminiSettings> = _settingsFlow.asStateFlow()

    override fun saveSettings(apiKey: String, modelId: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().ifEmpty { GeminiModelOption.GEMINI_2_5_FLASH.modelId }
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
        return GeminiSettings(
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            modelId = prefs.getString(KEY_MODEL_ID, GeminiModelOption.GEMINI_2_5_FLASH.modelId)
                ?: GeminiModelOption.GEMINI_2_5_FLASH.modelId
        )
    }

    private companion object {
        const val PREFS_NAME = "folio_gemini_prefs"
        const val KEY_API_KEY = "gemini_api_key"
        const val KEY_MODEL_ID = "gemini_model_id"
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
            modelId = modelId.trim().ifEmpty { GeminiModelOption.GEMINI_2_5_FLASH.modelId }
        )
    }

    override fun clearApiKey() {
        _settingsFlow.value = _settingsFlow.value.copy(apiKey = "")
    }
}
