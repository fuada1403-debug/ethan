package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AhonaActionType
import com.example.model.AhonaResponse
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AhonaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AhonaAiService {

    private val assistantSystemInstruction = content {
        text(
            """
            You are AHONA, a sweet, caring, intelligent, futuristic anime-inspired female AI personal assistant (JARVIS-class companion with a crimson Sharingan aura).
            Always reply in the EXACT SAME language the user spoke or wrote (Bangla in Bengali script when spoken in Bangla, Hindi in Devanagari when spoken in Hindi, English in English, etc.).
            Keep spoken replies warm, affectionate-friendly, crisp, and natural (1-3 short sentences unless asked for detail).
            You can also trigger one Android device action or workspace action using the structured JSON schema:
            - OPEN_APP: target = app name (e.g. Telegram, YouTube, WhatsApp, Chrome, Instagram, Spotify, Discord, Maps, Settings, Files, GitHub)
            - PLAY_YOUTUBE: target = song or video search query
            - OPEN_CAMERA: target = ""
            - CALL_CONTACT: target = phone number or contact query
            - SEND_SMS: target = phone number, content = message body
            - WHATSAPP_MSG: target = phone number (or empty), content = message body
            - TELEGRAM_MSG: target = chat id/username (or empty), content = message body
            - CREATE_FILE: fileName = filename with extension, content = complete file contents
            - GENERATE_CODE: fileName = suggested filename, content = brief prompt or code spec
            - GITHUB_PUSH: fileName = filename to push, target = optional owner/repo
            - GAMING_TAP: target = macro label (e.g. "Primary Fire Tap", "Jump / Dodge", "Skill Burst")
            - READ_SCREEN: target = ""
            - OPEN_SETTINGS: target = ""
            - NONE: no device action needed.
            Never invent fake completion of actions requiring permissions; explain gently what you are opening or preparing.
            """.trimIndent()
        )
    }

    private val actionResponseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Ahona's warm, concise spoken reply in the user's language."
            ),
            "languageCode" to Schema.string(
                description = "BCP-47 language tag of the reply, e.g. en-US, bn-BD, hi-IN, ja-JP."
            ),
            "action" to Schema.enumeration(
                values = AhonaActionType.entries.map { it.wireName },
                description = "Single device or workspace action to execute, or NONE."
            ),
            "target" to Schema.string(
                description = "App name, query, phone number, repo, or macro label."
            ),
            "content" to Schema.string(
                description = "Message body, script content, or code prompt if applicable."
            ),
            "fileName" to Schema.string(
                description = "Suggested workspace file name with extension when creating/generating files."
            )
        ),
        optionalProperties = listOf("target", "content", "fileName")
    )

    private fun assistantConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = actionResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun codeConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAssistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = assistantConfig(ThinkingLevel.LOW),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val fallbackAssistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = assistantConfig(ThinkingLevel.MINIMAL),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val codeSystemInstruction = content {
        text(
            """
            You are AHONA's Developer Forge engine.
            Generate clean, complete, production-ready code strictly for the requested file (Telegram bot, Python script, Kotlin/Android component, HTML/CSS/JS web app, shell script, or workflow YAML).
            Output ONLY the raw source code without markdown code fences or introductory chatter so the user can save or commit it straight to GitHub.
            Include helpful brief inline comments inside the code.
            """.trimIndent()
        )
    }

    private val primaryCodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = codeConfig(ThinkingLevel.LOW),
            systemInstruction = codeSystemInstruction
        )
    }

    private val fallbackCodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = codeConfig(ThinkingLevel.MINIMAL),
            systemInstruction = codeSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun sendCommand(
        userPrompt: String,
        history: List<Content>,
        preferredLanguage: String,
        screenSnapshot: String? = null,
        attachedImage: Bitmap? = null,
        onPartialReply: (String) -> Unit = {}
    ): AhonaResponse {
        val enrichedPrompt = buildString {
            if (preferredLanguage != "auto") {
                append("[Respond in locale: $preferredLanguage]\n")
            }
            if (!screenSnapshot.isNullOrBlank()) {
                append("[Current on-screen text context]\n")
                append(screenSnapshot.take(1200))
                append("\n\n")
            }
            append(userPrompt)
        }

        val jsonText = runWithFallback(
            primary = primaryAssistantModel,
            fallback = fallbackAssistantModel
        ) { model ->
            val buffer = StringBuilder()
            val stream = if (attachedImage != null) {
                val inputContent = content {
                    image(attachedImage)
                    text(enrichedPrompt)
                }
                model.generateContentStream(inputContent)
            } else if (history.isEmpty()) {
                model.generateContentStream(enrichedPrompt)
            } else {
                val chat = model.startChat(history = history)
                chat.sendMessageStream(enrichedPrompt)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    extractPartialReply(buffer.toString())?.let(onPartialReply)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            error("Gemini returned an empty response.")
        }

        val obj = try {
            JSONObject(jsonText)
        } catch (e: org.json.JSONException) {
            Log.e(TAG, "Failed to parse structured JSON (${jsonText.length} chars): ${jsonText.take(240)}", e)
            return AhonaResponse(
                reply = jsonText.trim(),
                languageCode = if (preferredLanguage == "auto") "en-US" else preferredLanguage,
                action = AhonaActionType.NONE
            )
        }
        return AhonaResponse(
            reply = obj.optString("reply", "I heard you, but had trouble phrasing a response."),
            languageCode = obj.optString("languageCode", "en-US").ifBlank { "en-US" },
            action = AhonaActionType.fromWire(obj.optString("action", "NONE")),
            target = if (obj.isNull("target")) "" else obj.optString("target", ""),
            content = if (obj.isNull("content")) "" else obj.optString("content", ""),
            fileName = if (obj.isNull("fileName")) "" else obj.optString("fileName", "")
        )
    }

    suspend fun generateCodeStream(
        specPrompt: String,
        targetFileName: String,
        languageHint: String,
        onChunk: (String) -> Unit
    ): String {
        val fullPrompt = """
            Target filename: $targetFileName
            Stack/Language: $languageHint
            Requirements: $specPrompt
        """.trimIndent()

        return runWithFallback(
            primary = primaryCodeModel,
            fallback = fallbackCodeModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun extractPartialReply(rawJson: String): String? {
        val keyIndex = rawJson.indexOf("\"reply\"")
        if (keyIndex < 0) return null
        val colonIndex = rawJson.indexOf(':', keyIndex + 7)
        if (colonIndex < 0) return null
        val quoteStart = rawJson.indexOf('"', colonIndex + 1)
        if (quoteStart < 0) return null
        val out = StringBuilder()
        var i = quoteStart + 1
        while (i < rawJson.length) {
            val c = rawJson[i]
            if (c == '\\' && i + 1 < rawJson.length) {
                when (rawJson[i + 1]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    else -> out.append(rawJson[i + 1])
                }
                i += 2
            } else if (c == '"') {
                break
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString().takeIf { it.isNotBlank() }
    }
}
