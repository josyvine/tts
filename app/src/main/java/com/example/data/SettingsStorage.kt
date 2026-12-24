package com.example.data

import android.content.Context
import com.example.model.DEFAULT_BASE_URL

class SettingsStorage(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "gemini_tts_studio_prefs",
        Context.MODE_PRIVATE
    )

    fun loadApiKey(): String = prefs.getString(KEY_API_KEY, "") ?: ""

    fun saveApiKey(key: String) {
        prefs.edit().putString(KEY_API_KEY, key).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun loadRememberKey(): Boolean = prefs.getBoolean(KEY_REMEMBER, true)

    fun saveRememberKey(remember: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBER, remember).apply()
    }

    fun loadBaseUrl(): String = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL

    fun saveBaseUrl(url: String) {
        prefs.edit().putString(KEY_BASE_URL, url).apply()
    }

    fun loadSelectedModel(): String = prefs.getString(KEY_MODEL, "gemini-3.8-flash-tts") ?: "gemini-3.8-flash-tts"

    fun saveSelectedModel(modelId: String) {
        prefs.edit().putString(KEY_MODEL, modelId).apply()
    }

    fun loadLanguageCode(): String = prefs.getString(KEY_LANG, "") ?: ""

    fun saveLanguageCode(code: String) {
        prefs.edit().putString(KEY_LANG, code).apply()
    }

    fun loadAudioEncoding(): String = prefs.getString(KEY_ENCODING, "LINEAR16") ?: "LINEAR16"

    fun saveAudioEncoding(encoding: String) {
        prefs.edit().putString(KEY_ENCODING, encoding).apply()
    }

    fun loadTemperature(): Float = prefs.getFloat(KEY_TEMP, 1.0f)

    fun saveTemperature(temp: Float) {
        prefs.edit().putFloat(KEY_TEMP, temp).apply()
    }

    fun loadSendTemperature(): Boolean = prefs.getBoolean(KEY_SEND_TEMP, false)

    fun saveSendTemperature(send: Boolean) {
        prefs.edit().putBoolean(KEY_SEND_TEMP, send).apply()
    }

    private companion object {
        const val KEY_API_KEY = "gemini_tts_api_key"
        const val KEY_REMEMBER = "remember_api_key"
        const val KEY_BASE_URL = "api_base_url"
        const val KEY_MODEL = "selected_model"
        const val KEY_LANG = "language_code"
        const val KEY_ENCODING = "audio_encoding"
        const val KEY_TEMP = "temperature"
        const val KEY_SEND_TEMP = "send_temperature"
    }
}
