package com.example.model

import android.graphics.Bitmap

enum class AssistantStatus(val label: String) {
    STANDBY("STANDBY"),
    LISTENING("LISTENING…"),
    THINKING("THINKING…"),
    EXECUTING("EXECUTING…"),
    SPEAKING("SPEAKING…"),
    ERROR("ERROR")
}

enum class AhonaTab(val title: String) {
    VOICE("Voice"),
    TERMINAL("Terminal"),
    CONTROL("Control"),
    FORGE("Forge")
}

enum class ForgeSection(val title: String) {
    FILES("Files"),
    BUILDER("Builder"),
    GITHUB("GitHub")
}

enum class AhonaActionType(val wireName: String) {
    NONE("NONE"),
    OPEN_APP("OPEN_APP"),
    CALL_CONTACT("CALL_CONTACT"),
    SEND_SMS("SEND_SMS"),
    WHATSAPP_MSG("WHATSAPP_MSG"),
    TELEGRAM_MSG("TELEGRAM_MSG"),
    PLAY_YOUTUBE("PLAY_YOUTUBE"),
    OPEN_CAMERA("OPEN_CAMERA"),
    CREATE_FILE("CREATE_FILE"),
    GENERATE_CODE("GENERATE_CODE"),
    RUN_TERMINAL("RUN_TERMINAL"),
    GITHUB_PUSH("GITHUB_PUSH"),
    BUILD_APK_GITHUB("BUILD_APK_GITHUB"),
    GAMING_TAP("GAMING_TAP"),
    READ_SCREEN("READ_SCREEN"),
    OPEN_SETTINGS("OPEN_SETTINGS");

    companion object {
        fun fromWire(value: String?): AhonaActionType =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) } ?: NONE
    }
}

data class AhonaResponse(
    val reply: String,
    val languageCode: String = "en-US",
    val action: AhonaActionType = AhonaActionType.NONE,
    val target: String = "",
    val content: String = "",
    val fileName: String = ""
)

data class AttachedFile(
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val textContent: String? = null,
    val bitmap: Bitmap? = null,
    val workspacePath: String? = null
) {
    val isImage: Boolean get() = bitmap != null
    val isRunnableScript: Boolean
        get() = name.substringAfterLast(".", "").lowercase() in setOf("py", "js", "mjs", "sh", "php")
}

enum class TerminalMode(val label: String) {
    SHELL("Android Shell"),
    TERMUX("Termux Runner")
}

enum class TerminalLineKind {
    COMMAND,
    STDOUT,
    STDERR,
    SYSTEM
}

data class TerminalLine(
    val id: Long = System.nanoTime(),
    val text: String,
    val kind: TerminalLineKind = TerminalLineKind.STDOUT,
    val timestampMs: Long = System.currentTimeMillis()
)

data class TranscriptEntry(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val actionTag: String = "",
    val languageCode: String = "en-US",
    val timestampMs: Long = System.currentTimeMillis()
)

data class WorkspaceFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val contentPreview: String
)

data class GamingMacro(
    val id: String,
    val label: String,
    val xPercent: Float,
    val yPercent: Float,
    val intervalMs: Long
)

data class ChatMessage(
    val isUser: Boolean,
    val text: String
)

const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"

data class AhonaSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val githubToken: String = "",
    val telegramBotToken: String = "",
    val telegramDefaultChatId: String = "",
    val preferredLanguage: String = "auto",
    val voicePitch: Float = 1.25f,
    val voiceRate: Float = 1.0f,
    val wakeWordEnabled: Boolean = true,
    val speakResponses: Boolean = true,
    val gamingOverlayEnabled: Boolean = false
)

data class GitHubRepoInfo(
    val name: String,
    val fullName: String,
    val htmlUrl: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val description: String
)

data class GitHubArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val downloadUrl: String,
    val expired: Boolean
)

data class GitHubWorkflowRun(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String,
    val htmlUrl: String,
    val headBranch: String,
    val createdAt: String,
    val artifacts: List<GitHubArtifact> = emptyList()
)

data class DeviceActionLog(
    val id: Long = System.nanoTime(),
    val title: String,
    val detail: String,
    val success: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface AiCallState {
    data object Idle : AiCallState
    data object Loading : AiCallState
    data class Streaming(val text: String) : AiCallState
    data class Success(val text: String) : AiCallState
    data class Error(val message: String) : AiCallState
}
