package com.example.data

import android.content.Context
import com.example.model.AhonaSettings
import com.example.model.DEFAULT_GEMINI_MODEL
import com.example.model.GamingMacro
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AhonaSettings {
        val rawModel = prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL)
            ?.trim()
            ?.removePrefix("models/")
            .orEmpty()
        val normalizedModel = if (
            rawModel.isBlank() ||
            rawModel.contains("1.5") ||
            rawModel.contains("2.0") ||
            rawModel.contains("2.5")
        ) DEFAULT_GEMINI_MODEL else rawModel

        return AhonaSettings(
            geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty(),
            geminiModel = normalizedModel,
            githubToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty(),
            telegramBotToken = prefs.getString(KEY_TELEGRAM_TOKEN, "").orEmpty(),
            telegramDefaultChatId = prefs.getString(KEY_TELEGRAM_CHAT_ID, "").orEmpty(),
            preferredLanguage = prefs.getString(KEY_LANGUAGE, "auto") ?: "auto",
            voicePitch = prefs.getFloat(KEY_VOICE_PITCH, 1.18f).coerceIn(0.6f, 1.8f),
            voiceRate = prefs.getFloat(KEY_VOICE_RATE, 0.96f).coerceIn(0.6f, 1.6f),
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, true),
            speakResponses = prefs.getBoolean(KEY_SPEAK_RESPONSES, true),
            gamingOverlayEnabled = prefs.getBoolean(KEY_GAMING_OVERLAY, false)
        )
    }

    fun save(settings: AhonaSettings) {
        val cleanModel = settings.geminiModel
            .trim()
            .removePrefix("models/")
            .ifBlank { DEFAULT_GEMINI_MODEL }
        prefs.edit()
            .putString(KEY_GEMINI_API_KEY, settings.geminiApiKey.trim())
            .putString(KEY_GEMINI_MODEL, cleanModel)
            .putString(KEY_GITHUB_TOKEN, settings.githubToken.trim())
            .putString(KEY_TELEGRAM_TOKEN, settings.telegramBotToken.trim())
            .putString(KEY_TELEGRAM_CHAT_ID, settings.telegramDefaultChatId.trim())
            .putString(KEY_LANGUAGE, settings.preferredLanguage)
            .putFloat(KEY_VOICE_PITCH, settings.voicePitch)
            .putFloat(KEY_VOICE_RATE, settings.voiceRate)
            .putBoolean(KEY_WAKE_WORD, settings.wakeWordEnabled)
            .putBoolean(KEY_SPEAK_RESPONSES, settings.speakResponses)
            .putBoolean(KEY_GAMING_OVERLAY, settings.gamingOverlayEnabled)
            .apply()
    }

    fun loadMacros(): List<GamingMacro> {
        val raw = prefs.getString(KEY_MACROS, null) ?: return defaultMacros()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                GamingMacro(
                    id = obj.getString("id"),
                    label = obj.getString("label"),
                    xPercent = obj.optDouble("x", 0.5).toFloat(),
                    yPercent = obj.optDouble("y", 0.5).toFloat(),
                    intervalMs = obj.optLong("interval", 500L)
                )
            }
        }.getOrElse { defaultMacros() }
    }

    fun saveMacros(macros: List<GamingMacro>) {
        val arr = JSONArray()
        macros.forEach { macro ->
            arr.put(
                JSONObject()
                    .put("id", macro.id)
                    .put("label", macro.label)
                    .put("x", macro.xPercent.toDouble())
                    .put("y", macro.yPercent.toDouble())
                    .put("interval", macro.intervalMs)
            )
        }
        prefs.edit().putString(KEY_MACROS, arr.toString()).apply()
    }

    private fun defaultMacros(): List<GamingMacro> = listOf(
        GamingMacro("fire_primary", "Primary Fire Tap", 0.84f, 0.72f, 220L),
        GamingMacro("jump_dodge", "Jump / Dodge", 0.90f, 0.54f, 450L),
        GamingMacro("skill_ult", "Skill Burst", 0.72f, 0.78f, 900L)
    )

    companion object {
        const val PREFS_NAME = "ahona_secure_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_TELEGRAM_TOKEN = "telegram_token"
        private const val KEY_TELEGRAM_CHAT_ID = "telegram_chat_id"
        private const val KEY_LANGUAGE = "preferred_language"
        private const val KEY_VOICE_PITCH = "voice_pitch"
        private const val KEY_VOICE_RATE = "voice_rate"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_SPEAK_RESPONSES = "speak_responses"
        private const val KEY_GAMING_OVERLAY = "gaming_overlay_enabled"
        private const val KEY_MACROS = "gaming_macros_json"
    }
}
