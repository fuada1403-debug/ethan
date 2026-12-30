package com.example.data

import android.util.Base64
import com.example.model.GitHubRepoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GitHubClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun requestBuilder(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer ${token.trim()}")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Ahona-Android-Assistant")

    suspend fun getAuthenticatedUser(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val req = requestBuilder("https://api.github.com/user", token).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                val json = JSONObject(body)
                json.optString("login", "unknown")
            }
        }
    }

    suspend fun listRepos(token: String): Result<List<GitHubRepoInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val req = requestBuilder(
                "https://api.github.com/user/repos?sort=updated&per_page=20",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                val arr = JSONArray(body)
                (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    GitHubRepoInfo(
                        name = obj.getString("name"),
                        fullName = obj.getString("full_name"),
                        htmlUrl = obj.optString("html_url", ""),
                        defaultBranch = obj.optString("default_branch", "main"),
                        isPrivate = obj.optBoolean("private", false),
                        description = if (obj.isNull("description")) "" else obj.optString("description", "")
                    )
                }
            }
        }
    }

    suspend fun createRepo(
        token: String,
        name: String,
        description: String,
        isPrivate: Boolean
    ): Result<GitHubRepoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val cleanName = name.trim()
            require(cleanName.isNotBlank()) { "Repository name is required." }
            val payload = JSONObject()
                .put("name", cleanName)
                .put("description", description.trim())
                .put("private", isPrivate)
                .put("auto_init", true)
            val req = requestBuilder("https://api.github.com/user/repos", token)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                val obj = JSONObject(body)
                GitHubRepoInfo(
                    name = obj.getString("name"),
                    fullName = obj.getString("full_name"),
                    htmlUrl = obj.optString("html_url", ""),
                    defaultBranch = obj.optString("default_branch", "main"),
                    isPrivate = obj.optBoolean("private", false),
                    description = if (obj.isNull("description")) "" else obj.optString("description", "")
                )
            }
        }
    }

    suspend fun commitFile(
        token: String,
        ownerAndRepo: String,
        filePath: String,
        content: String,
        commitMessage: String,
        branch: String = "main"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val cleanRepo = ownerAndRepo.trim().trim('/')
            require(cleanRepo.contains("/")) { "Select or specify repo as owner/name." }
            val cleanPath = filePath.trim().trimStart('/')
            require(cleanPath.isNotBlank()) { "File path is required." }

            // Check if file exists to grab sha for updates
            val existingSha = runCatching {
                val getReq = requestBuilder(
                    "https://api.github.com/repos/$cleanRepo/contents/$cleanPath?ref=$branch",
                    token
                ).get().build()
                client.newCall(getReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        JSONObject(resp.body?.string().orEmpty()).optString("sha", "")
                    } else ""
                }
            }.getOrDefault("")

            val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val payload = JSONObject()
                .put("message", commitMessage.ifBlank { "chore: update $cleanPath via Ahona" })
                .put("content", encoded)
                .put("branch", branch)
            if (existingSha.isNotBlank()) {
                payload.put("sha", existingSha)
            }

            val putReq = requestBuilder(
                "https://api.github.com/repos/$cleanRepo/contents/$cleanPath",
                token
            ).put(payload.toString().toRequestBody(jsonMedia)).build()

            client.newCall(putReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                val contentUrl = JSONObject(body)
                    .optJSONObject("content")
                    ?.optString("html_url", "")
                    .orEmpty()
                if (existingSha.isNotBlank()) "Updated $cleanPath ($contentUrl)"
                else "Committed $cleanPath ($contentUrl)"
            }
        }
    }

    suspend fun triggerWorkflow(
        token: String,
        ownerAndRepo: String,
        workflowId: String,
        ref: String = "main"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val cleanRepo = ownerAndRepo.trim().trim('/')
            val wf = workflowId.trim()
            require(cleanRepo.contains("/") && wf.isNotBlank()) { "Provide owner/repo and workflow file name." }
            val payload = JSONObject().put("ref", ref.ifBlank { "main" })
            val req = requestBuilder(
                "https://api.github.com/repos/$cleanRepo/actions/workflows/$wf/dispatches",
                token
            ).post(payload.toString().toRequestBody(jsonMedia)).build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful && resp.code != 204) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                "Workflow '$wf' dispatched on $cleanRepo ($ref)."
            }
        }
    }

    private fun extractErrorMessage(body: String): String =
        runCatching { JSONObject(body).optString("message", body.take(140)) }
            .getOrDefault(body.take(140).ifBlank { "Unknown error" })
}
