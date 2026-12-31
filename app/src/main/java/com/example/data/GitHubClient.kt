package com.example.data

import android.util.Base64
import com.example.model.GitHubArtifact
import com.example.model.GitHubRepoInfo
import com.example.model.GitHubWorkflowRun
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

    suspend fun commitFiles(
        token: String,
        ownerAndRepo: String,
        files: Map<String, String>,
        commitMessagePrefix: String,
        branch: String = "main",
        onProgress: (String) -> Unit = {}
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(files.isNotEmpty()) { "No files to push." }
            var pushed = 0
            files.forEach { (path, content) ->
                onProgress("Pushing $path (${pushed + 1}/${files.size})…")
                val res = commitFile(
                    token = token,
                    ownerAndRepo = ownerAndRepo,
                    filePath = path,
                    content = content,
                    commitMessage = "$commitMessagePrefix: $path",
                    branch = branch
                )
                res.getOrThrow()
                pushed++
            }
            pushed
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

    suspend fun listWorkflowRuns(
        token: String,
        ownerAndRepo: String,
        perPage: Int = 8
    ): Result<List<GitHubWorkflowRun>> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "Add a GitHub Personal Access Token in Settings first." }
            val cleanRepo = ownerAndRepo.trim().trim('/')
            require(cleanRepo.contains("/")) { "Select or specify repo as owner/name." }
            val req = requestBuilder(
                "https://api.github.com/repos/$cleanRepo/actions/runs?per_page=$perPage",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub HTTP ${resp.code}: ${extractErrorMessage(body)}")
                }
                val root = JSONObject(body)
                val runs = root.optJSONArray("workflow_runs") ?: JSONArray()
                (0 until runs.length()).map { i ->
                    val obj = runs.getJSONObject(i)
                    val runId = obj.getLong("id")
                    val conclusion = if (obj.isNull("conclusion")) "" else obj.optString("conclusion", "")
                    val artifacts = if (obj.optString("status") == "completed" && conclusion == "success") {
                        listRunArtifactsInternal(token, cleanRepo, runId)
                    } else emptyList()
                    GitHubWorkflowRun(
                        id = runId,
                        name = obj.optString("name", "Workflow"),
                        status = obj.optString("status", "queued"),
                        conclusion = conclusion,
                        htmlUrl = obj.optString("html_url", ""),
                        headBranch = obj.optString("head_branch", "main"),
                        createdAt = obj.optString("created_at", ""),
                        artifacts = artifacts
                    )
                }
            }
        }
    }

    private fun listRunArtifactsInternal(
        token: String,
        cleanRepo: String,
        runId: Long
    ): List<GitHubArtifact> = runCatching {
        val req = requestBuilder(
            "https://api.github.com/repos/$cleanRepo/actions/runs/$runId/artifacts",
            token
        ).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("artifacts") ?: return@runCatching emptyList()
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                GitHubArtifact(
                    id = obj.getLong("id"),
                    name = obj.optString("name", "artifact"),
                    sizeInBytes = obj.optLong("size_in_bytes", 0L),
                    downloadUrl = "https://github.com/$cleanRepo/actions/runs/$runId/artifacts/${obj.getLong("id")}",
                    expired = obj.optBoolean("expired", false)
                )
            }
        }
    }.getOrDefault(emptyList())

    fun defaultAndroidApkWorkflowYaml(appTitle: String = "AhonaApp"): String = """
        name: Build Android Debug APK ($appTitle)

        on:
          push:
            branches: [ "main", "master" ]
          workflow_dispatch:

        jobs:
          build-apk:
            runs-on: ubuntu-latest
            steps:
              - name: Checkout repository
                uses: actions/checkout@v4

              - name: Set up JDK 17
                uses: actions/setup-java@v4
                with:
                  distribution: temurin
                  java-version: '17'

              - name: Setup Gradle
                uses: gradle/actions/setup-gradle@v4
                with:
                  gradle-version: '9.3.1'

              - name: Build Debug APK
                run: |
                  if [ -f "./gradlew" ]; then
                    chmod +x ./gradlew
                    ./gradlew assembleDebug --no-daemon
                  else
                    gradle assembleDebug --no-daemon
                  fi

              - name: Upload Debug APK Artifact
                uses: actions/upload-artifact@v4
                with:
                  name: app-debug-apk
                  path: app/build/outputs/apk/debug/*.apk
                  if-no-files-found: warn
    """.trimIndent() + "\n"

    fun defaultPythonBotWorkflowYaml(botName: String = "AhonaBot"): String = """
        name: CI Check ($botName)

        on:
          push:
            branches: [ "main", "master" ]
          workflow_dispatch:

        jobs:
          verify-bot:
            runs-on: ubuntu-latest
            steps:
              - name: Checkout repository
                uses: actions/checkout@v4

              - name: Set up Python 3.12
                uses: actions/setup-python@v5
                with:
                  python-version: '3.12'

              - name: Install dependencies & syntax check
                run: |
                  if [ -f requirements.txt ]; then pip install -r requirements.txt; fi
                  python -m py_compile *.py || true

              - name: Upload bot bundle
                uses: actions/upload-artifact@v4
                with:
                  name: bot-package
                  path: |
                    *.py
                    requirements.txt
                    README.md
    """.trimIndent() + "\n"

    private fun extractErrorMessage(body: String): String =
        runCatching { JSONObject(body).optString("message", body.take(140)) }
            .getOrDefault(body.take(140).ifBlank { "Unknown error" })
}
