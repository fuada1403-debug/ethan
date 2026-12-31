package com.example.viewmodel

import android.app.Application
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AhonaAiService
import com.example.data.AhonaDatabase
import com.example.data.GeminiApiException
import com.example.data.GitHubClient
import com.example.data.MISSING_API_KEY_MESSAGE
import com.example.data.SettingsStore
import com.example.data.TelegramClient
import com.example.data.TranscriptEntity
import com.example.data.WorkspaceRepository
import com.example.device.DeviceActionExecutor
import com.example.model.AhonaActionType
import com.example.model.AhonaSettings
import com.example.model.AhonaTab
import com.example.model.AssistantStatus
import com.example.model.AttachedFile
import com.example.model.ChatMessage
import com.example.model.DEFAULT_GEMINI_MODEL
import com.example.model.DeviceActionLog
import com.example.model.ForgeSection
import com.example.model.GamingMacro
import com.example.model.GitHubRepoInfo
import com.example.model.GitHubWorkflowRun
import com.example.model.TerminalLine
import com.example.model.TerminalMode
import com.example.model.TranscriptEntry
import com.example.model.WorkspaceFile
import com.example.service.AhonaAccessibilityService
import com.example.service.AhonaOverlayService
import com.example.terminal.TerminalEngine
import com.example.voice.AhonaVoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AhonaViewModel"

class AhonaViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val workspaceRepo = WorkspaceRepository(application)
    private val aiService = AhonaAiService()
    private val gitHubClient = GitHubClient()
    private val telegramClient = TelegramClient()
    private val deviceExecutor = DeviceActionExecutor(application)
    private val terminalEngine = TerminalEngine(application)
    private val transcriptDao = AhonaDatabase.getInstance(application).transcriptDao()

    private val conversationHistory = mutableListOf<ChatMessage>()

    private val voiceEngine = AhonaVoiceEngine(
        context = application,
        onSpeechResult = { spoken -> handleVoiceInput(spoken) },
        onSpeechError = { err ->
            _status.value = AssistantStatus.ERROR
            _statusNote.value = err
            viewModelScope.launch {
                kotlinx.coroutines.delay(2400L)
                if (_status.value == AssistantStatus.ERROR) {
                    _status.value = AssistantStatus.STANDBY
                }
            }
        },
        onListeningChanged = { listening ->
            if (listening) {
                _status.value = AssistantStatus.LISTENING
                _statusNote.value = "Listening in any language…"
            } else if (_status.value == AssistantStatus.LISTENING) {
                _status.value = AssistantStatus.STANDBY
            }
        },
        onSpeakingChanged = { speaking ->
            if (speaking) {
                _status.value = AssistantStatus.SPEAKING
            } else if (_status.value == AssistantStatus.SPEAKING) {
                _status.value = AssistantStatus.STANDBY
                _statusNote.value = ""
            }
        }
    )

    val voiceAmplitude: StateFlow<Float> = voiceEngine.amplitude
    val livePartialSpeech: StateFlow<String> = voiceEngine.partialText
    val isBanglaVoiceMissing: StateFlow<Boolean> = voiceEngine.isBanglaVoiceMissing
    val ttsStatusMessage: StateFlow<String> = voiceEngine.ttsStatusMessage
    val isOverlayRunning: StateFlow<Boolean> = AhonaOverlayService.isRunning
    val isAccessibilityConnected: StateFlow<Boolean> = AhonaAccessibilityService.isConnected
    val activeScreenPackage: StateFlow<String> = AhonaAccessibilityService.activePackage
    val autoMessageStatus: StateFlow<String> = AhonaAccessibilityService.autoMessageStatus

    val terminalLines: StateFlow<List<TerminalLine>> = terminalEngine.lines
    val terminalRunning: StateFlow<Boolean> = terminalEngine.isRunning
    val terminalExitCode: StateFlow<Int?> = terminalEngine.lastExitCode
    val isTermuxInstalled: Boolean get() = terminalEngine.isTermuxInstalled()

    private val _terminalMode = MutableStateFlow(
        if (terminalEngine.isTermuxInstalled()) TerminalMode.TERMUX else TerminalMode.SHELL
    )
    val terminalMode: StateFlow<TerminalMode> = _terminalMode.asStateFlow()

    private val _selectedTab = MutableStateFlow(AhonaTab.VOICE)
    val selectedTab: StateFlow<AhonaTab> = _selectedTab.asStateFlow()

    private val _forgeSection = MutableStateFlow(ForgeSection.FILES)
    val forgeSection: StateFlow<ForgeSection> = _forgeSection.asStateFlow()

    private val _status = MutableStateFlow(AssistantStatus.STANDBY)
    val status: StateFlow<AssistantStatus> = _status.asStateFlow()

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<AhonaSettings> = _settings.asStateFlow()

    private val _statusNote = MutableStateFlow(
        if (_settings.value.geminiApiKey.isBlank()) MISSING_API_KEY_MESSAGE
        else "Tap the crimson eye or speak to Ahona."
    )
    val statusNote: StateFlow<String> = _statusNote.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _geminiStatus = MutableStateFlow(
        if (_settings.value.geminiApiKey.isBlank()) "No API key saved" else "Key saved locally"
    )
    val geminiStatus: StateFlow<String> = _geminiStatus.asStateFlow()

    private val _geminiVerifying = MutableStateFlow(false)
    val geminiVerifying: StateFlow<Boolean> = _geminiVerifying.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private val _files = MutableStateFlow<List<WorkspaceFile>>(workspaceRepo.listFiles())
    val files: StateFlow<List<WorkspaceFile>> = _files.asStateFlow()

    private val _activeFileName = MutableStateFlow("")
    val activeFileName: StateFlow<String> = _activeFileName.asStateFlow()

    private val _activeFileContent = MutableStateFlow("")
    val activeFileContent: StateFlow<String> = _activeFileContent.asStateFlow()

    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _isGeneratingCode = MutableStateFlow(false)
    val isGeneratingCode: StateFlow<Boolean> = _isGeneratingCode.asStateFlow()

    private val _githubUser = MutableStateFlow("")
    val githubUser: StateFlow<String> = _githubUser.asStateFlow()

    private val _githubRepos = MutableStateFlow<List<GitHubRepoInfo>>(emptyList())
    val githubRepos: StateFlow<List<GitHubRepoInfo>> = _githubRepos.asStateFlow()

    private val _githubWorkflowRuns = MutableStateFlow<List<GitHubWorkflowRun>>(emptyList())
    val githubWorkflowRuns: StateFlow<List<GitHubWorkflowRun>> = _githubWorkflowRuns.asStateFlow()

    private val _githubBusy = MutableStateFlow(false)
    val githubBusy: StateFlow<Boolean> = _githubBusy.asStateFlow()

    private val _githubMessage = MutableStateFlow("")
    val githubMessage: StateFlow<String> = _githubMessage.asStateFlow()

    private val _telegramStatus = MutableStateFlow("")
    val telegramStatus: StateFlow<String> = _telegramStatus.asStateFlow()

    private val _macros = MutableStateFlow(settingsStore.loadMacros())
    val macros: StateFlow<List<GamingMacro>> = _macros.asStateFlow()

    private val _actionLogs = MutableStateFlow<List<DeviceActionLog>>(emptyList())
    val actionLogs: StateFlow<List<DeviceActionLog>> = _actionLogs.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val transcript: StateFlow<List<TranscriptEntry>> = transcriptDao.observeRecent()
        .map { list ->
            list.map {
                TranscriptEntry(
                    id = it.id,
                    isUser = it.isUser,
                    text = it.text,
                    actionTag = it.actionTag,
                    languageCode = it.languageCode,
                    timestampMs = it.timestampMs
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: AhonaTab) {
        _selectedTab.value = tab
    }

    fun selectForgeSection(section: ForgeSection) {
        _forgeSection.value = section
    }

    fun setSettingsOpen(open: Boolean) {
        _settingsOpen.value = open
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun toggleEyeListening() {
        when (_status.value) {
            AssistantStatus.LISTENING -> voiceEngine.stopListening()
            AssistantStatus.SPEAKING -> voiceEngine.stopSpeaking()
            AssistantStatus.THINKING, AssistantStatus.EXECUTING -> Unit
            AssistantStatus.STANDBY, AssistantStatus.ERROR -> {
                voiceEngine.startListening(_settings.value.preferredLanguage)
            }
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun startListeningFromOverlay() {
        _selectedTab.value = AhonaTab.VOICE
        voiceEngine.startListening(_settings.value.preferredLanguage)
    }

    private fun handleVoiceInput(spoken: String) {
        val cleaned = spoken.trim()
        if (cleaned.isBlank()) return
        // Strip optional wake word prefix if spoken ("Hey Ahona open Telegram")
        val wakeStripped = cleaned
            .replace(Regex("^(hey|hi|ok|ওহে|হেই)\\s+(ahona|অহনা)[,.\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { cleaned }
        submitCommand(wakeStripped, attachedFile = null)
    }

    fun submitCommand(rawText: String, attachedFile: AttachedFile?) {
        val prompt = rawText.trim()
        if (prompt.isBlank() && attachedFile == null) return
        if (_status.value == AssistantStatus.THINKING || _status.value == AssistantStatus.EXECUTING) {
            return
        }
        val displayPrompt = when {
            prompt.isNotBlank() -> prompt
            attachedFile?.isImage == true -> "Inspect this image for me."
            attachedFile != null -> "Analyze attached file: ${attachedFile.name}"
            else -> ""
        }
        val apiKey = _settings.value.geminiApiKey.trim()
        val tag = when {
            attachedFile?.isImage == true -> "VISION"
            attachedFile != null -> "FILE"
            else -> ""
        }

        if (apiKey.isBlank()) {
            _status.value = AssistantStatus.STANDBY
            _statusNote.value = MISSING_API_KEY_MESSAGE
            _toastMessage.value = MISSING_API_KEY_MESSAGE
            viewModelScope.launch {
                appendTranscript(isUser = true, text = displayPrompt, actionTag = tag)
                appendTranscript(isUser = false, text = MISSING_API_KEY_MESSAGE, actionTag = "SETUP")
            }
            return
        }

        viewModelScope.launch {
            _status.value = AssistantStatus.THINKING
            _statusNote.value = "Channeling Gemini neural link…"
            _streamingReply.value = ""
            appendTranscript(isUser = true, text = displayPrompt, actionTag = tag)

            try {
                val screenText = AhonaAccessibilityService.getActive()?.captureScreenText(1200)
                val response = aiService.sendCommand(
                    apiKey = apiKey,
                    modelName = _settings.value.geminiModel,
                    userPrompt = displayPrompt,
                    history = conversationHistory.toList().takeLast(12),
                    preferredLanguage = _settings.value.preferredLanguage,
                    screenSnapshot = screenText,
                    attachedFile = attachedFile,
                    onPartialReply = { partial ->
                        _streamingReply.value = partial
                    }
                )

                conversationHistory.add(ChatMessage(isUser = true, text = displayPrompt))
                conversationHistory.add(ChatMessage(isUser = false, text = response.reply))

                val actionSummary = if (response.action != AhonaActionType.NONE) {
                    _status.value = AssistantStatus.EXECUTING
                    _statusNote.value = "Executing ${response.action.wireName}…"
                    executeStructuredAction(
                        action = response.action,
                        target = response.target,
                        content = response.content,
                        fileName = response.fileName
                    )
                } else ""

                _streamingReply.value = ""
                appendTranscript(
                    isUser = false,
                    text = response.reply,
                    actionTag = actionSummary,
                    languageCode = response.languageCode
                )

                if (_settings.value.speakResponses) {
                    voiceEngine.speak(
                        text = response.reply,
                        languageCode = response.languageCode,
                        pitch = _settings.value.voicePitch,
                        rate = _settings.value.voiceRate
                    )
                } else {
                    _status.value = AssistantStatus.STANDBY
                    _statusNote.value = actionSummary.ifBlank { "Ready." }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini command timed out", e)
                _streamingReply.value = ""
                _status.value = AssistantStatus.ERROR
                _statusNote.value = "Neural link timed out. Please try again."
                appendTranscript(false, "Request timed out. Please try again.", "TIMEOUT")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiException) {
                val detail = e.message ?: "Gemini API error."
                Log.e(TAG, "Gemini API error: $detail", e)
                _streamingReply.value = ""
                _status.value = AssistantStatus.ERROR
                _statusNote.value = detail
                appendTranscript(false, detail, "API ERROR")
            } catch (e: Exception) {
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: e.message?.takeIf { it.isNotBlank() }
                    ?: "AI request failed."
                val label = e::class.simpleName ?: "Exception"
                Log.e(TAG, "Gemini command failed [$label]: $detail", e)
                _streamingReply.value = ""
                _status.value = AssistantStatus.ERROR
                _statusNote.value = detail
                appendTranscript(false, "Error ($label): $detail", "ERROR")
            }
        }
    }

    private suspend fun executeStructuredAction(
        action: AhonaActionType,
        target: String,
        content: String,
        fileName: String
    ): String {
        val log = when (action) {
            AhonaActionType.OPEN_APP -> {
                val res = deviceExecutor.launchAppByName(target)
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.PLAY_YOUTUBE -> {
                val res = deviceExecutor.playYouTube(target)
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.OPEN_CAMERA -> {
                val res = deviceExecutor.openCamera()
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.CALL_CONTACT -> {
                val res = deviceExecutor.callNumber(target)
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.SEND_SMS -> {
                val res = deviceExecutor.composeSms(target, content)
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.WHATSAPP_MSG -> {
                val res = deviceExecutor.openWhatsAppMessage(target, content)
                DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
            }
            AhonaActionType.TELEGRAM_MSG -> {
                val botToken = _settings.value.telegramBotToken
                val chatId = target.ifBlank { _settings.value.telegramDefaultChatId }
                val looksNumericChatId = chatId.matches(Regex("-?\\d{5,}"))
                if (botToken.isNotBlank() && looksNumericChatId && content.isNotBlank()) {
                    val sent = telegramClient.sendMessage(botToken, chatId, content)
                    DeviceActionLog(
                        title = "Telegram Bot",
                        detail = sent.getOrElse { it.localizedMessage ?: "Failed" },
                        success = sent.isSuccess
                    )
                } else {
                    val res = deviceExecutor.openTelegramMessage(content, target)
                    DeviceActionLog(title = res.title, detail = res.detail, success = res.success)
                }
            }
            AhonaActionType.CREATE_FILE -> {
                val name = fileName.ifBlank { target.ifBlank { "ahona_note.txt" } }
                val res = workspaceRepo.writeFile(name, content)
                refreshFiles()
                if (res.isSuccess) {
                    _activeFileName.value = res.getOrThrow().name
                    _activeFileContent.value = content
                }
                DeviceActionLog(
                    title = "Create File",
                    detail = res.fold(
                        onSuccess = { "Saved ${it.name} (${it.sizeBytes} B)" },
                        onFailure = { it.localizedMessage ?: "Write failed" }
                    ),
                    success = res.isSuccess
                )
            }
            AhonaActionType.GENERATE_CODE -> {
                val safeName = fileName.ifBlank { "generated_script.py" }
                _selectedTab.value = AhonaTab.FORGE
                _forgeSection.value = ForgeSection.BUILDER
                generateCode(spec = content.ifBlank { target }, fileName = safeName, language = safeName.substringAfterLast(".", "python"))
                DeviceActionLog(title = "Code Builder", detail = "Generating $safeName", success = true)
            }
            AhonaActionType.RUN_TERMINAL -> {
                val mode = if (target.equals("termux", ignoreCase = true)) TerminalMode.TERMUX else TerminalMode.SHELL
                _selectedTab.value = AhonaTab.TERMINAL
                _terminalMode.value = mode
                val cmd = content.ifBlank { target }
                if (cmd.isNotBlank()) {
                    runTerminalCommand(cmd, mode)
                }
                DeviceActionLog(title = "Terminal (${mode.label})", detail = cmd.ifBlank { "Opened terminal" }, success = true)
            }
            AhonaActionType.GITHUB_PUSH -> {
                _selectedTab.value = AhonaTab.FORGE
                _forgeSection.value = ForgeSection.GITHUB
                DeviceActionLog(title = "GitHub Push", detail = "Opened GitHub panel for ${fileName.ifBlank { target }}", success = true)
            }
            AhonaActionType.BUILD_APK_GITHUB -> {
                _selectedTab.value = AhonaTab.FORGE
                _forgeSection.value = ForgeSection.GITHUB
                val firstRepo = _githubRepos.value.firstOrNull()
                if (firstRepo != null && _settings.value.githubToken.isNotBlank()) {
                    autoBuildAndPushGitHubProject(
                        repoFullName = firstRepo.fullName,
                        branch = firstRepo.defaultBranch,
                        projectName = fileName.ifBlank { "AhonaBuild" },
                        projectType = target.ifBlank { "android_apk" },
                        spec = content.ifBlank { "Generated via Ahona voice command" }
                    )
                }
                DeviceActionLog(
                    title = "GitHub Auto-Build",
                    detail = if (firstRepo != null) "Building ${fileName.ifBlank { "project" }} on ${firstRepo.fullName}"
                    else "Opened GitHub Auto-Builder. Select or connect a repo first.",
                    success = firstRepo != null
                )
            }
            AhonaActionType.GAMING_TAP -> {
                val macro = _macros.value.firstOrNull {
                    it.label.contains(target, ignoreCase = true)
                } ?: _macros.value.firstOrNull()
                if (macro != null) {
                    triggerGamingMacro(macro)
                } else {
                    DeviceActionLog(title = "Gaming Macro", detail = "No macro configured.", success = false)
                }
            }
            AhonaActionType.READ_SCREEN -> {
                val svc = AhonaAccessibilityService.getActive()
                val ok = svc != null
                DeviceActionLog(
                    title = "Read Screen",
                    detail = if (ok) "Captured active screen context." else "Enable Accessibility Hook in Control tab.",
                    success = ok
                )
            }
            AhonaActionType.OPEN_SETTINGS -> {
                _settingsOpen.value = true
                DeviceActionLog(title = "Settings", detail = "Opened Ahona Settings drawer.", success = true)
            }
            AhonaActionType.NONE -> return ""
        }
        recordActionLog(log)
        return log.title
    }

    fun launchQuickApp(appName: String) {
        val res = deviceExecutor.launchAppByName(appName)
        recordActionLog(DeviceActionLog(title = res.title, detail = res.detail, success = res.success))
        _toastMessage.value = res.detail
    }

    fun triggerGamingMacro(macro: GamingMacro): DeviceActionLog {
        val svc = AhonaAccessibilityService.getActive()
        val log = if (svc == null) {
            DeviceActionLog(
                title = macro.label,
                detail = "Enable Ahona Automation Hook in Accessibility Settings first.",
                success = false
            )
        } else {
            svc.performNormalizedTap(macro.xPercent, macro.yPercent)
            DeviceActionLog(
                title = macro.label,
                detail = "Dispatched tap at (${(macro.xPercent * 100).toInt()}%, ${(macro.yPercent * 100).toInt()}%).",
                success = true
            )
        }
        recordActionLog(log)
        _toastMessage.value = log.detail
        return log
    }

    fun addGamingMacro(label: String, xPercent: Float, yPercent: Float, intervalMs: Long) {
        val clean = label.trim().ifBlank { "Tap Point" }
        val updated = _macros.value + GamingMacro(
            id = "macro_${System.nanoTime()}",
            label = clean,
            xPercent = xPercent.coerceIn(0.05f, 0.95f),
            yPercent = yPercent.coerceIn(0.05f, 0.95f),
            intervalMs = intervalMs.coerceIn(100L, 5000L)
        )
        _macros.value = updated
        settingsStore.saveMacros(updated)
    }

    fun deleteGamingMacro(id: String) {
        val updated = _macros.value.filterNot { it.id == id }
        _macros.value = updated
        settingsStore.saveMacros(updated)
    }

    fun openOverlayPermission() = deviceExecutor.openOverlayPermissionSettings()
    fun openAccessibilityPermission() = deviceExecutor.openAccessibilitySettings()
    fun openAppDetails() = deviceExecutor.openAppDetailsSettings()

    fun toggleFloatingOverlay() {
        val app = getApplication<Application>()
        if (AhonaOverlayService.isRunning.value) {
            AhonaOverlayService.stop(app)
            _toastMessage.value = "Floating eye dismissed."
        } else if (Settings.canDrawOverlays(app)) {
            AhonaOverlayService.start(app)
            _toastMessage.value = "Floating crimson eye summoned."
        } else {
            val res = deviceExecutor.openOverlayPermissionSettings()
            _toastMessage.value = "Grant 'Display over other apps' first. ${res.detail}"
        }
    }

    fun refreshFiles() {
        _files.value = workspaceRepo.listFiles()
    }

    fun openFile(fileName: String) {
        workspaceRepo.readFile(fileName)
            .onSuccess { text ->
                _activeFileName.value = fileName
                _activeFileContent.value = text
            }
            .onFailure {
                _toastMessage.value = it.localizedMessage ?: "Unable to read file."
            }
    }

    fun saveWorkspaceFile(fileName: String, content: String) {
        workspaceRepo.writeFile(fileName, content)
            .onSuccess { saved ->
                refreshFiles()
                _activeFileName.value = saved.name
                _activeFileContent.value = content
                _toastMessage.value = "Saved ${saved.name}"
            }
            .onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not save file."
            }
    }

    fun renameWorkspaceFile(oldName: String, newName: String) {
        workspaceRepo.renameFile(oldName, newName)
            .onSuccess { renamed ->
                refreshFiles()
                _activeFileName.value = renamed.name
                _toastMessage.value = "Renamed to ${renamed.name}"
            }
            .onFailure {
                _toastMessage.value = it.localizedMessage ?: "Rename failed."
            }
    }

    fun deleteWorkspaceFile(fileName: String) {
        if (workspaceRepo.deleteFile(fileName)) {
            if (_activeFileName.value == fileName) {
                _activeFileName.value = ""
                _activeFileContent.value = ""
            }
            refreshFiles()
            _toastMessage.value = "Deleted $fileName"
        }
    }

    fun generateCode(spec: String, fileName: String, language: String) {
        if (spec.isBlank()) {
            _toastMessage.value = "Describe the script or bot to build."
            return
        }
        val apiKey = _settings.value.geminiApiKey.trim()
        if (apiKey.isBlank()) {
            _toastMessage.value = MISSING_API_KEY_MESSAGE
            _statusNote.value = MISSING_API_KEY_MESSAGE
            return
        }
        viewModelScope.launch {
            _isGeneratingCode.value = true
            _codeOutput.value = ""
            _status.value = AssistantStatus.THINKING
            try {
                val result = aiService.generateCodeStream(
                    apiKey = apiKey,
                    modelName = _settings.value.geminiModel,
                    specPrompt = spec,
                    targetFileName = fileName.ifBlank { "script.py" },
                    languageHint = language,
                    onChunk = { accumulated -> _codeOutput.value = accumulated }
                )
                _codeOutput.value = result
                _status.value = AssistantStatus.STANDBY
                _toastMessage.value = "Generated $fileName"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Code generation timed out", e)
                _status.value = AssistantStatus.ERROR
                _toastMessage.value = "Code generation timed out. Try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code generation failed", e)
                _status.value = AssistantStatus.ERROR
                _toastMessage.value = e.localizedMessage ?: "Code generation failed."
            } finally {
                _isGeneratingCode.value = false
            }
        }
    }

    fun updateSettings(newSettings: AhonaSettings) {
        val cleanModel = newSettings.geminiModel
            .trim()
            .removePrefix("models/")
            .ifBlank { com.example.model.DEFAULT_GEMINI_MODEL }
        val trimmed = newSettings.copy(
            geminiApiKey = newSettings.geminiApiKey.trim(),
            geminiModel = cleanModel
        )
        _settings.value = trimmed
        settingsStore.save(trimmed)
        if (trimmed.geminiApiKey.isBlank()) {
            _geminiStatus.value = "No API key saved"
            if (_status.value == AssistantStatus.STANDBY) {
                _statusNote.value = MISSING_API_KEY_MESSAGE
            }
        } else if (_statusNote.value == MISSING_API_KEY_MESSAGE) {
            _statusNote.value = "Tap the crimson eye or speak to Ahona."
        }
    }

    fun saveAndVerifyGeminiKey(rawKey: String) {
        val clean = rawKey.trim()
        val updated = _settings.value.copy(geminiApiKey = clean)
        updateSettings(updated)
        if (clean.isBlank()) {
            _geminiStatus.value = "API key cleared"
            _toastMessage.value = MISSING_API_KEY_MESSAGE
            return
        }
        viewModelScope.launch {
            _geminiVerifying.value = true
            _geminiStatus.value = "Verifying key…"
            aiService.verifyApiKey(clean)
                .onSuccess {
                    _geminiStatus.value = "Active · ${_settings.value.geminiModel}"
                    _statusNote.value = "Tap the crimson eye or speak to Ahona."
                    _status.value = AssistantStatus.STANDBY
                    _toastMessage.value = "AHONA activated with ${_settings.value.geminiModel}!"
                }
                .onFailure { err ->
                    _geminiStatus.value = err.localizedMessage ?: "Verification failed"
                    _toastMessage.value = _geminiStatus.value
                }
            _geminiVerifying.value = false
        }
    }

    fun testVoice() {
        val lang = _settings.value.preferredLanguage
        val line = when (lang) {
            "bn-BD" -> "হ্যালো! আমি অহনা, তোমার পার্সোনাল এআই কম্প্যানিয়ন। আমি সবসময় তোমার পাশে আছি!"
            "hi-IN" -> "नमस्ते! मैं अहोना हूँ, तुम्हारी पर्सनल एआई असिस्टेंट। बताओ, आज क्या करना है?"
            "ja-JP" -> "こんにちは！私はアホナ、あなたのパーソナルAIアシスタントだよ！"
            else -> "Hi! I'm Ahona, your personal AI companion. Just tap my eye whenever you need me!"
        }
        voiceEngine.speak(
            text = line,
            languageCode = if (lang == "auto") "en-US" else lang,
            pitch = _settings.value.voicePitch,
            rate = _settings.value.voiceRate
        )
    }

    fun verifyGitHubConnection() {
        val token = _settings.value.githubToken
        viewModelScope.launch {
            _githubBusy.value = true
            _githubMessage.value = "Connecting to GitHub…"
            gitHubClient.getAuthenticatedUser(token)
                .onSuccess { login ->
                    _githubUser.value = login
                    _githubMessage.value = "Connected as @$login"
                    refreshGitHubRepos()
                }
                .onFailure {
                    _githubMessage.value = it.localizedMessage ?: "GitHub auth failed."
                }
            _githubBusy.value = false
        }
    }

    fun refreshGitHubRepos() {
        val token = _settings.value.githubToken
        viewModelScope.launch {
            _githubBusy.value = true
            gitHubClient.listRepos(token)
                .onSuccess { repos ->
                    _githubRepos.value = repos
                    _githubMessage.value = "Loaded ${repos.size} repositories."
                }
                .onFailure {
                    _githubMessage.value = it.localizedMessage ?: "Could not load repositories."
                }
            _githubBusy.value = false
        }
    }

    fun createGitHubRepo(name: String, description: String, isPrivate: Boolean) {
        val token = _settings.value.githubToken
        viewModelScope.launch {
            _githubBusy.value = true
            _githubMessage.value = "Creating repository…"
            gitHubClient.createRepo(token, name, description, isPrivate)
                .onSuccess { repo ->
                    _githubMessage.value = "Created ${repo.fullName}"
                    _githubRepos.value = listOf(repo) + _githubRepos.value
                }
                .onFailure {
                    _githubMessage.value = it.localizedMessage ?: "Create repo failed."
                }
            _githubBusy.value = false
        }
    }

    fun pushFileToGitHub(repoFullName: String, filePath: String, content: String, commitMsg: String, branch: String) {
        val token = _settings.value.githubToken
        viewModelScope.launch {
            _githubBusy.value = true
            _githubMessage.value = "Pushing $filePath…"
            gitHubClient.commitFile(token, repoFullName, filePath, content, commitMsg, branch)
                .onSuccess { msg ->
                    _githubMessage.value = msg
                    _toastMessage.value = "Pushed to $repoFullName"
                }
                .onFailure {
                    _githubMessage.value = it.localizedMessage ?: "Push failed."
                }
            _githubBusy.value = false
        }
    }

    fun openTtsSettings() {
        val opened = voiceEngine.openTtsSettings()
        if (!opened) {
            _toastMessage.value = "Could not open Android TTS Settings automatically."
        }
    }

    fun selectTerminalMode(mode: TerminalMode) {
        _terminalMode.value = mode
    }

    fun runTerminalCommand(command: String, mode: TerminalMode = _terminalMode.value) {
        if (command.isBlank()) return
        if (mode == TerminalMode.TERMUX) {
            terminalEngine.runViaTermux(command)
        } else {
            viewModelScope.launch {
                terminalEngine.runShellCommand(command)
            }
        }
    }

    fun stopTerminalProcess() {
        terminalEngine.stopActive()
    }

    fun clearTerminal() {
        terminalEngine.clear()
    }

    fun runAttachedFileInTerminal(file: AttachedFile) {
        val (mode, cmd) = terminalEngine.buildRunCommandForFile(file.name, file.workspacePath)
        _terminalMode.value = mode
        _selectedTab.value = AhonaTab.TERMINAL
        runTerminalCommand(cmd, mode)
    }

    fun refreshWorkflowRuns(repoFullName: String) {
        val token = _settings.value.githubToken
        if (token.isBlank() || !repoFullName.contains("/")) return
        viewModelScope.launch {
            _githubBusy.value = true
            gitHubClient.listWorkflowRuns(token, repoFullName)
                .onSuccess { runs ->
                    _githubWorkflowRuns.value = runs
                    _githubMessage.value = "Loaded ${runs.size} Actions run(s)."
                }
                .onFailure {
                    _githubMessage.value = it.localizedMessage ?: "Failed to load workflow runs."
                }
            _githubBusy.value = false
        }
    }

    fun autoBuildAndPushGitHubProject(
        repoFullName: String,
        branch: String,
        projectName: String,
        projectType: String,
        spec: String
    ) {
        val token = _settings.value.githubToken
        val apiKey = _settings.value.geminiApiKey.trim()
        if (token.isBlank()) {
            _toastMessage.value = "Add a GitHub Personal Access Token in Settings first."
            return
        }
        if (!repoFullName.contains("/")) {
            _toastMessage.value = "Select or enter a target GitHub repo (owner/repo)."
            return
        }

        viewModelScope.launch {
            _githubBusy.value = true
            try {
                val bundle = linkedMapOf<String, String>()
                if (apiKey.isNotBlank()) {
                    _githubMessage.value = "Generating $projectName files with Gemini…"
                    runCatching {
                        aiService.generateProjectBundle(
                            apiKey = apiKey,
                            modelName = _settings.value.geminiModel,
                            projectName = projectName,
                            projectType = projectType,
                            specPrompt = spec
                        )
                    }.onSuccess { generated ->
                        bundle.putAll(generated)
                    }
                }

                // Always guarantee .github/workflows/build.yml plus a minimal starter file if Gemini failed/key missing
                val cleanType = projectType.lowercase()
                if (cleanType.contains("python") || cleanType.contains("bot")) {
                    if (bundle.isEmpty()) {
                        bundle["bot.py"] = """
                            import os
                            print("Starting $projectName bot…")
                            # Generated by AHONA
                        """.trimIndent() + "\n"
                        bundle["requirements.txt"] = "python-telegram-bot>=21.0\n"
                    }
                    bundle[".github/workflows/build.yml"] = gitHubClient.defaultPythonBotWorkflowYaml(projectName)
                } else {
                    if (bundle.isEmpty()) {
                        bundle["README.md"] = "# $projectName\n\n$spec\n\nAuto-configured with `.github/workflows/build.yml` by AHONA.\n"
                    }
                    bundle[".github/workflows/build.yml"] = gitHubClient.defaultAndroidApkWorkflowYaml(projectName)
                }

                val pushRes = gitHubClient.commitFiles(
                    token = token,
                    ownerAndRepo = repoFullName,
                    files = bundle,
                    commitMessagePrefix = "feat($projectName)",
                    branch = branch.ifBlank { "main" },
                    onProgress = { progress -> _githubMessage.value = progress }
                )

                pushRes.onSuccess { count ->
                    _githubMessage.value = "Pushed $count files + build.yml! Refreshing Actions status…"
                    _toastMessage.value = "Triggered GitHub build for $projectName!"
                    kotlinx.coroutines.delay(1800L)
                    gitHubClient.listWorkflowRuns(token, repoFullName).onSuccess { runs ->
                        _githubWorkflowRuns.value = runs
                    }
                }.onFailure { err ->
                    _githubMessage.value = err.localizedMessage ?: "Auto-build push failed."
                }
            } finally {
                _githubBusy.value = false
            }
        }
    }

    fun dispatchGitHubWorkflow(repoFullName: String, workflowFile: String, ref: String) {
        val token = _settings.value.githubToken
        viewModelScope.launch {
            _githubBusy.value = true
            _githubMessage.value = "Dispatching workflow…"
            gitHubClient.triggerWorkflow(token, repoFullName, workflowFile, ref)
                .onSuccess { msg ->
                    _githubMessage.value = msg
                    kotlinx.coroutines.delay(1500L)
                    gitHubClient.listWorkflowRuns(token, repoFullName).onSuccess { runs ->
                        _githubWorkflowRuns.value = runs
                    }
                }
                .onFailure { _githubMessage.value = it.localizedMessage ?: "Workflow dispatch failed." }
            _githubBusy.value = false
        }
    }

    fun verifyTelegramBot() {
        val token = _settings.value.telegramBotToken
        viewModelScope.launch {
            _telegramStatus.value = "Checking bot…"
            telegramClient.verifyBot(token)
                .onSuccess { handle -> _telegramStatus.value = "Verified: $handle" }
                .onFailure { _telegramStatus.value = it.localizedMessage ?: "Verification failed." }
        }
    }

    fun clearTranscript() {
        conversationHistory.clear()
        viewModelScope.launch {
            transcriptDao.clearAll()
            _toastMessage.value = "Transcript cleared."
        }
    }

    private suspend fun appendTranscript(
        isUser: Boolean,
        text: String,
        actionTag: String = "",
        languageCode: String = "en-US"
    ) {
        transcriptDao.insert(
            TranscriptEntity(
                isUser = isUser,
                text = text,
                actionTag = actionTag,
                languageCode = languageCode,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    private fun recordActionLog(log: DeviceActionLog) {
        _actionLogs.update { (listOf(log) + it).take(15) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
