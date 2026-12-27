package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class GeminiModelOption(
    val id: String,
    val label: String,
    val hint: String,
) {
    FLASH_3_8("gemini-3.8-flash", "Gemini 3.8 Flash", "Recommended • Fast & smart"),
    FLASH_LITE_3_5("gemini-3.5-flash-lite", "Gemini 3.5 Lite", "Fastest • Low latency"),
    FLASH_2_5("gemini-2.5-flash", "Gemini 2.5 Flash", "Stable • Balanced"),
    PRO_2_5("gemini-2.5-pro", "Gemini 2.5 Pro", "Deep reasoning • Detailed");

    companion object {
        val DEFAULT = FLASH_3_8
        fun fromId(id: String?): GeminiModelOption =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

sealed interface KeyTestStatus {
    data object Idle : KeyTestStatus
    data object Testing : KeyTestStatus
    data class Valid(val message: String) : KeyTestStatus
    data class Invalid(val message: String) : KeyTestStatus
}

class ApiKeyStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun getApiKey(): String = prefs.getString(KEY_GEMINI_API, "").orEmpty().trim()

    fun saveApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getSelectedModel(): GeminiModelOption =
        GeminiModelOption.fromId(prefs.getString(KEY_MODEL_ID, GeminiModelOption.DEFAULT.id))

    fun saveSelectedModel(model: GeminiModelOption) {
        prefs.edit().putString(KEY_MODEL_ID, model.id).apply()
    }

    companion object {
        // Kept in sync with backup_rules.xml and data_extraction_rules.xml exclusions
        private const val PREFS_NAME = "studylens_api_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_MODEL_ID = "gemini_model_id"
    }
}
