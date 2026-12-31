package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AhonaTab
import com.example.service.AhonaOverlayService
import com.example.ui.components.SettingsDrawerSheet
import com.example.ui.screens.ControlHubScreen
import com.example.ui.screens.ForgeLabScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.VoiceHudScreen
import com.example.ui.theme.AhonaTheme
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.AhonaViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AhonaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        if (intent?.getBooleanExtra(AhonaOverlayService.EXTRA_START_LISTENING, false) == true) {
            viewModel.startListeningFromOverlay()
        }

        setContent {
            AhonaTheme {
                val context = LocalContext.current
                val snackbarHostState = remember { SnackbarHostState() }

                val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
                val forgeSection by viewModel.forgeSection.collectAsStateWithLifecycle()
                val status by viewModel.status.collectAsStateWithLifecycle()
                val statusNote by viewModel.statusNote.collectAsStateWithLifecycle()
                val amplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
                val partialSpeech by viewModel.livePartialSpeech.collectAsStateWithLifecycle()
                val isBanglaVoiceMissing by viewModel.isBanglaVoiceMissing.collectAsStateWithLifecycle()
                val ttsStatusMessage by viewModel.ttsStatusMessage.collectAsStateWithLifecycle()
                val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
                val transcript by viewModel.transcript.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val settingsOpen by viewModel.settingsOpen.collectAsStateWithLifecycle()
                val isOverlayRunning by viewModel.isOverlayRunning.collectAsStateWithLifecycle()
                val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
                val activeScreenPackage by viewModel.activeScreenPackage.collectAsStateWithLifecycle()
                val autoMessageStatus by viewModel.autoMessageStatus.collectAsStateWithLifecycle()
                val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
                val terminalRunning by viewModel.terminalRunning.collectAsStateWithLifecycle()
                val terminalExitCode by viewModel.terminalExitCode.collectAsStateWithLifecycle()
                val terminalMode by viewModel.terminalMode.collectAsStateWithLifecycle()
                val files by viewModel.files.collectAsStateWithLifecycle()
                val activeFileName by viewModel.activeFileName.collectAsStateWithLifecycle()
                val activeFileContent by viewModel.activeFileContent.collectAsStateWithLifecycle()
                val codeOutput by viewModel.codeOutput.collectAsStateWithLifecycle()
                val isGeneratingCode by viewModel.isGeneratingCode.collectAsStateWithLifecycle()
                val githubUser by viewModel.githubUser.collectAsStateWithLifecycle()
                val githubRepos by viewModel.githubRepos.collectAsStateWithLifecycle()
                val githubWorkflowRuns by viewModel.githubWorkflowRuns.collectAsStateWithLifecycle()
                val githubBusy by viewModel.githubBusy.collectAsStateWithLifecycle()
                val githubMessage by viewModel.githubMessage.collectAsStateWithLifecycle()
                val geminiStatus by viewModel.geminiStatus.collectAsStateWithLifecycle()
                val geminiVerifying by viewModel.geminiVerifying.collectAsStateWithLifecycle()
                val telegramStatus by viewModel.telegramStatus.collectAsStateWithLifecycle()
                val macros by viewModel.macros.collectAsStateWithLifecycle()
                val actionLogs by viewModel.actionLogs.collectAsStateWithLifecycle()
                val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

                val micLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.toggleEyeListening()
                    } else {
                        viewModel.showToast("Microphone permission denied. You can still type commands.")
                    }
                }

                val callLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.showToast(
                        if (granted) "Direct voice calling enabled."
                        else "Using Dialer fallback for calls."
                    )
                }

                val notifLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.showToast(
                        if (granted) "Notifications enabled for floating eye."
                        else "Notifications denied."
                    )
                }

                val handleMicTrigger = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        viewModel.toggleEyeListening()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                LaunchedEffect(toastMessage) {
                    toastMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearToast()
                    }
                }

                LaunchedEffect(autoMessageStatus) {
                    if (autoMessageStatus.isNotBlank()) {
                        snackbarHostState.showSnackbar(autoMessageStatus)
                    }
                }

                BackHandler(enabled = settingsOpen || selectedTab != AhonaTab.VOICE) {
                    when {
                        settingsOpen -> viewModel.setSettingsOpen(false)
                        selectedTab != AhonaTab.VOICE -> viewModel.selectTab(AhonaTab.VOICE)
                    }
                }

                Scaffold(
                    containerColor = VoidBlack,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = ObsidianElevated,
                                contentColor = RoseText,
                                actionColor = CrimsonGlow
                            )
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            contentColor = RoseText
                        ) {
                            AhonaTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                val icon = when (tab) {
                                    AhonaTab.VOICE -> if (selected) Icons.Rounded.Mic else Icons.Outlined.Mic
                                    AhonaTab.TERMINAL -> if (selected) Icons.Rounded.Terminal else Icons.Outlined.Terminal
                                    AhonaTab.CONTROL -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
                                    AhonaTab.FORGE -> if (selected) Icons.Rounded.Code else Icons.Outlined.Code
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = tab.title) },
                                    label = {
                                        Text(
                                            text = tab.title.uppercase(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CrimsonNeon,
                                        selectedTextColor = CrimsonGlow,
                                        indicatorColor = CrimsonDark.copy(alpha = 0.7f),
                                        unselectedIconColor = RoseMuted,
                                        unselectedTextColor = RoseMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (selectedTab) {
                            AhonaTab.VOICE -> VoiceHudScreen(
                                status = status,
                                statusNote = statusNote,
                                amplitude = amplitude,
                                partialSpeech = partialSpeech,
                                streamingReply = streamingReply,
                                transcript = transcript,
                                preferredLanguage = settings.preferredLanguage,
                                isOverlayRunning = isOverlayRunning,
                                onEyeClick = handleMicTrigger,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onSubmitCommand = viewModel::submitCommand,
                                onRunFileInTerminal = viewModel::runAttachedFileInTerminal,
                                onOpenSettings = { viewModel.setSettingsOpen(true) },
                                onToggleOverlay = viewModel::toggleFloatingOverlay
                            )
                            AhonaTab.TERMINAL -> TerminalScreen(
                                lines = terminalLines,
                                isRunning = terminalRunning,
                                lastExitCode = terminalExitCode,
                                isTermuxInstalled = viewModel.isTermuxInstalled,
                                selectedMode = terminalMode,
                                onSelectMode = viewModel::selectTerminalMode,
                                onRunCommand = viewModel::runTerminalCommand,
                                onStopProcess = viewModel::stopTerminalProcess,
                                onClearTerminal = viewModel::clearTerminal,
                                onVoiceTrigger = handleMicTrigger,
                                onOpenSettings = { viewModel.setSettingsOpen(true) }
                            )
                            AhonaTab.CONTROL -> ControlHubScreen(
                                isOverlayRunning = isOverlayRunning,
                                isAccessibilityConnected = isAccessibilityConnected,
                                activeScreenPackage = activeScreenPackage,
                                macros = macros,
                                actionLogs = actionLogs,
                                onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                onRequestCallPermission = { callLauncher.launch(Manifest.permission.CALL_PHONE) },
                                onRequestNotificationsPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.showToast("Notifications enabled.")
                                    }
                                },
                                onToggleOverlay = viewModel::toggleFloatingOverlay,
                                onOpenOverlaySettings = {
                                    val r = viewModel.openOverlayPermission()
                                    viewModel.showToast(r.detail)
                                },
                                onOpenAccessibilitySettings = {
                                    val r = viewModel.openAccessibilityPermission()
                                    viewModel.showToast(r.detail)
                                },
                                onLaunchApp = viewModel::launchQuickApp,
                                onTriggerMacro = { macro -> viewModel.triggerGamingMacro(macro) },
                                onAddMacro = viewModel::addGamingMacro,
                                onDeleteMacro = viewModel::deleteGamingMacro,
                                onOpenSettings = { viewModel.setSettingsOpen(true) }
                            )
                            AhonaTab.FORGE -> ForgeLabScreen(
                                section = forgeSection,
                                files = files,
                                activeFileName = activeFileName,
                                activeFileContent = activeFileContent,
                                codeOutput = codeOutput,
                                isGeneratingCode = isGeneratingCode,
                                githubUser = githubUser,
                                githubRepos = githubRepos,
                                githubWorkflowRuns = githubWorkflowRuns,
                                githubBusy = githubBusy,
                                githubMessage = githubMessage,
                                hasGithubToken = settings.githubToken.isNotBlank(),
                                onSelectSection = viewModel::selectForgeSection,
                                onOpenFile = viewModel::openFile,
                                onSaveFile = viewModel::saveWorkspaceFile,
                                onRenameFile = viewModel::renameWorkspaceFile,
                                onDeleteFile = viewModel::deleteWorkspaceFile,
                                onGenerateCode = viewModel::generateCode,
                                onRefreshGitHub = viewModel::verifyGitHubConnection,
                                onCreateRepo = viewModel::createGitHubRepo,
                                onPushFileToGitHub = viewModel::pushFileToGitHub,
                                onDispatchWorkflow = viewModel::dispatchGitHubWorkflow,
                                onRefreshWorkflowRuns = viewModel::refreshWorkflowRuns,
                                onAutoBuildProject = viewModel::autoBuildAndPushGitHubProject,
                                onOpenSettings = { viewModel.setSettingsOpen(true) },
                                onShowToast = viewModel::showToast
                            )
                        }
                    }

                    if (settingsOpen) {
                        SettingsDrawerSheet(
                            settings = settings,
                            geminiStatus = geminiStatus,
                            geminiVerifying = geminiVerifying,
                            githubMessage = githubMessage,
                            telegramStatus = telegramStatus,
                            isOverlayRunning = isOverlayRunning,
                            isBanglaVoiceMissing = isBanglaVoiceMissing,
                            ttsStatusMessage = ttsStatusMessage,
                            onSave = viewModel::updateSettings,
                            onSaveAndVerifyGeminiKey = viewModel::saveAndVerifyGeminiKey,
                            onTestGitHub = viewModel::verifyGitHubConnection,
                            onTestTelegram = viewModel::verifyTelegramBot,
                            onTestVoice = viewModel::testVoice,
                            onOpenTtsSettings = viewModel::openTtsSettings,
                            onToggleOverlay = viewModel::toggleFloatingOverlay,
                            onClearTranscript = viewModel::clearTranscript,
                            onDismiss = { viewModel.setSettingsOpen(false) }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(AhonaOverlayService.EXTRA_START_LISTENING, false)) {
            viewModel.startListeningFromOverlay()
        }
    }
}
