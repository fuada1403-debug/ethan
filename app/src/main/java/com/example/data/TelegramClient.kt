package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TelegramClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyBot(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim()
            require(clean.isNotBlank()) { "Enter a Telegram Bot Token first." }
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$clean/getMe")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    error(json.optString("description", "Telegram HTTP ${resp.code}"))
                }
                val result = json.getJSONObject("result")
                val username = result.optString("username", "bot")
                "@$username"
            }
        }
    }

    suspend fun sendMessage(
        token: String,
        chatId: String,
        text: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim()
            require(clean.isNotBlank()) { "Telegram Bot Token not set in Settings." }
            require(chatId.isNotBlank()) { "Provide a Telegram chat ID." }
            val payload = JSONObject()
                .put("chat_id", chatId.trim())
                .put("text", text)
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$clean/sendMessage")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    error(json.optString("description", "Telegram HTTP ${resp.code}"))
                }
                "Sent via Telegram Bot API."
            }
        }
    }
}
