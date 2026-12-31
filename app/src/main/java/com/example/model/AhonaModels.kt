package com.example.model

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
    GITHUB_PUSH("GITHUB_PUSH"),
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
    val voicePitch: Float = 1.18f,
    val voiceRate: Float = 0.96f,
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
