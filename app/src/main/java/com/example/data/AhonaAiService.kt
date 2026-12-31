package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.model.AhonaActionType
import com.example.model.AhonaResponse
import com.example.model.ChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

private const val TAG = "AhonaAiService"
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private const val PRIMARY_MODEL = "gemini-2.5-flash"
private const val FALLBACK_MODEL = "gemini-2.5-flash-lite"

const val MISSING_API_KEY_MESSAGE =
    "Please open Settings (⚙️) and enter your Gemini API Key to activate AHONA"

class GeminiApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

class AhonaAiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val assistantSystemPrompt = """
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

    private val codeSystemPrompt = """
        You are AHONA's Developer Forge engine.
        Generate clean, complete, production-ready code strictly for the requested file (Telegram bot, Python script, Kotlin/Android component, HTML/CSS/JS web app, shell script, or workflow YAML).
        Output ONLY the raw source code without markdown code fences or introductory chatter so the user can save or commit it straight to GitHub.
        Include helpful brief inline comments inside the code.
    """.trimIndent()

    suspend fun verifyApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(GeminiApiException(MISSING_API_KEY_MESSAGE))
        }
        try {
            val request = Request.Builder()
                .url("$BASE_URL?pageSize=1")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        GeminiApiException(formatHttpError(resp.code, body))
                    )
                }
                Result.success("Active · Gemini API Key verified")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Result.failure(GeminiApiException("Connection timed out while verifying API key.", e))
        } catch (e: UnknownHostException) {
            Result.failure(GeminiApiException("No internet connection. Check your network.", e))
        } catch (e: IOException) {
            Result.failure(GeminiApiException("Network error: ${e.localizedMessage ?: "Unable to reach Gemini."}", e))
        }
    }

    suspend fun sendCommand(
        apiKey: String,
        userPrompt: String,
        history: List<ChatMessage>,
        preferredLanguage: String,
        screenSnapshot: String? = null,
        attachedImage: Bitmap? = null,
        onPartialReply: (String) -> Unit = {}
    ): AhonaResponse = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            throw GeminiApiException(MISSING_API_KEY_MESSAGE)
        }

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

        val contentsArray = JSONArray()
        history.forEach { message ->
            contentsArray.put(
                JSONObject()
                    .put("role", if (message.isUser) "user" else "model")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", message.text))
                    )
            )
        }

        val userParts = JSONArray()
        if (attachedImage != null) {
            val base64Jpeg = encodeBitmapToBase64(attachedImage)
            userParts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", base64Jpeg)
                )
            )
        }
        userParts.put(JSONObject().put("text", enrichedPrompt))
        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )

        val generationConfig = JSONObject()
            .put("responseMimeType", "application/json")
            .put("responseSchema", buildActionSchema())
            .put("maxOutputTokens", 2048)
            .put("temperature", 0.7)

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", assistantSystemPrompt))
                )
            )
            .put("contents", contentsArray)
            .put("generationConfig", generationConfig)

        val rawText = callWithFallback(cleanKey, payload)
        if (rawText.isBlank()) {
            throw GeminiApiException("Gemini returned an empty response. Please try again.")
        }

        val obj = try {
            JSONObject(rawText)
        } catch (e: JSONException) {
            Log.w(TAG, "Structured JSON parse fallback (${rawText.length} chars): ${rawText.take(200)}", e)
            val cleanedReply = rawText.trim()
            onPartialReply(cleanedReply)
            return@withContext AhonaResponse(
                reply = cleanedReply,
                languageCode = if (preferredLanguage == "auto") "en-US" else preferredLanguage,
                action = AhonaActionType.NONE
            )
        }

        val reply = obj.optString("reply", "I heard you, but had trouble phrasing a response.")
        onPartialReply(reply)
        AhonaResponse(
            reply = reply,
            languageCode = obj.optString("languageCode", "en-US").ifBlank { "en-US" },
            action = AhonaActionType.fromWire(obj.optString("action", "NONE")),
            target = if (obj.isNull("target")) "" else obj.optString("target", ""),
            content = if (obj.isNull("content")) "" else obj.optString("content", ""),
            fileName = if (obj.isNull("fileName")) "" else obj.optString("fileName", "")
        )
    }

    suspend fun generateCodeStream(
        apiKey: String,
        specPrompt: String,
        targetFileName: String,
        languageHint: String,
        onChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            throw GeminiApiException(MISSING_API_KEY_MESSAGE)
        }

        val fullPrompt = """
            Target filename: $targetFileName
            Stack/Language: $languageHint
            Requirements: $specPrompt
        """.trimIndent()

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", codeSystemPrompt))
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", fullPrompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("maxOutputTokens", 4096)
                    .put("temperature", 0.3)
            )

        val raw = callWithFallback(cleanKey, payload)
        val cleaned = stripMarkdownFence(raw)
        onChunk(cleaned)
        cleaned
    }

    private fun callWithFallback(apiKey: String, payload: JSONObject): String {
        val primaryResult = executeGenerateContent(PRIMARY_MODEL, apiKey, payload)
        if (primaryResult.isSuccess) {
            return primaryResult.getOrThrow()
        }
        val firstError = primaryResult.exceptionOrNull()
        val msg = firstError?.message.orEmpty().lowercase()
        val shouldFallback = msg.contains("429") ||
            msg.contains("503") ||
            msg.contains("504") ||
            msg.contains("404") ||
            msg.contains("timed out") ||
            msg.contains("overloaded") ||
            msg.contains("quota") ||
            msg.contains("not found")

        if (!shouldFallback) {
            throw firstError ?: GeminiApiException("Gemini API request failed.")
        }

        Log.w(TAG, "Primary model $PRIMARY_MODEL failed ($msg); retrying with $FALLBACK_MODEL")
        return executeGenerateContent(FALLBACK_MODEL, apiKey, payload).getOrThrow()
    }

    private fun executeGenerateContent(
        model: String,
        apiKey: String,
        payload: JSONObject
    ): Result<String> {
        return try {
            val request = Request.Builder()
                .url("$BASE_URL/$model:generateContent")
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(GeminiApiException(formatHttpError(resp.code, body)))
                }
                val text = extractCandidateText(body)
                if (text.isBlank()) {
                    return Result.failure(GeminiApiException("Gemini returned no text output."))
                }
                Result.success(text)
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(GeminiApiException("Request timed out while waiting for Gemini. Please try again.", e))
        } catch (e: UnknownHostException) {
            Result.failure(GeminiApiException("No internet connection. Please check your network and retry.", e))
        } catch (e: IOException) {
            Result.failure(GeminiApiException("Network error: ${e.localizedMessage ?: "Unable to connect to Gemini."}", e))
        } catch (e: JSONException) {
            Result.failure(GeminiApiException("Malformed response from Gemini REST API.", e))
        }
    }

    private fun extractCandidateText(body: String): String {
        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) {
            val promptFeedback = root.optJSONObject("promptFeedback")
            val blockReason = promptFeedback?.optString("blockReason", "").orEmpty()
            if (blockReason.isNotBlank()) {
                throw GeminiApiException("Response blocked by safety filter ($blockReason).")
            }
            return ""
        }
        val content = candidates.getJSONObject(0).optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val out = StringBuilder()
        for (i in 0 until parts.length()) {
            val text = parts.getJSONObject(i).optString("text", "")
            if (text.isNotEmpty()) out.append(text)
        }
        return out.toString()
    }

    private fun buildActionSchema(): JSONObject {
        val properties = JSONObject()
            .put(
                "reply",
                JSONObject()
                    .put("type", "STRING")
                    .put("description", "Ahona's warm, concise spoken reply in the user's language.")
            )
            .put(
                "languageCode",
                JSONObject()
                    .put("type", "STRING")
                    .put("description", "BCP-47 language tag of the reply, e.g. en-US, bn-BD, hi-IN, ja-JP.")
            )
            .put(
                "action",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", JSONArray(AhonaActionType.entries.map { it.wireName }))
                    .put("description", "Single device or workspace action to execute, or NONE.")
            )
            .put(
                "target",
                JSONObject()
                    .put("type", "STRING")
                    .put("description", "App name, query, phone number, repo, or macro label.")
            )
            .put(
                "content",
                JSONObject()
                    .put("type", "STRING")
                    .put("description", "Message body, script content, or code prompt if applicable.")
            )
            .put(
                "fileName",
                JSONObject()
                    .put("type", "STRING")
                    .put("description", "Suggested workspace file name with extension when creating/generating files.")
            )

        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", properties)
            .put("required", JSONArray(listOf("reply", "languageCode", "action")))
    }

    private fun encodeBitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    private fun stripMarkdownFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val withoutStart = trimmed.substring(firstNewline + 1)
        return if (withoutStart.endsWith("```")) {
            withoutStart.removeSuffix("```").trim()
        } else withoutStart.trim()
    }

    private fun formatHttpError(code: Int, body: String): String {
        val apiMessage = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")
        return when (code) {
            400 -> if (apiMessage.contains("API key", ignoreCase = true) || apiMessage.contains("API_KEY")) {
                "Invalid Gemini API Key (HTTP 400). Check your key in Settings."
            } else {
                "Gemini request error (HTTP 400): ${apiMessage.ifBlank { "Bad request" }}"
            }
            401, 403 -> "Invalid or unauthorized Gemini API Key (HTTP $code). Update it in Settings."
            429 -> "Gemini rate limit or quota reached (HTTP 429). Please wait a moment and try again."
            404 -> "Gemini model unavailable (HTTP 404): ${apiMessage.ifBlank { "Try again shortly." }}"
            in 500..599 -> "Gemini server temporarily busy (HTTP $code). Please retry."
            else -> "Gemini HTTP $code: ${apiMessage.ifBlank { body.take(160).ifBlank { "Unknown error" } }}"
        }
    }
}
