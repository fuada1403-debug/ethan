package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ForgeSection
import com.example.model.GitHubRepoInfo
import com.example.model.GitHubWorkflowRun
import com.example.model.WorkspaceFile
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonBorderSubtle
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.StatusOk
import com.example.ui.theme.VoidBlack

private val BuilderPresets = listOf(
    Triple("Telegram Bot", "telegram_bot.py", "Build a complete Python Telegram bot using python-telegram-bot v21 with /start, /help, and echo commands reading BOT_TOKEN from environment."),
    Triple("Python Script", "auto_organizer.py", "Write a clean Python 3 script that organizes files in a folder by extension into subfolders with dry-run support."),
    Triple("HTML Web App", "hud_dashboard.html", "Create a single-file dark crimson futuristic personal HUD dashboard web app with clock, notes, and animated red eye."),
    Triple("GH Action YAML", "build.yml", "Create a GitHub Actions workflow YAML to build an Android Gradle project and upload the debug APK artifact.")
)

@Composable
fun ForgeLabScreen(
    section: ForgeSection,
    files: List<WorkspaceFile>,
    activeFileName: String,
    activeFileContent: String,
    codeOutput: String,
    isGeneratingCode: Boolean,
    githubUser: String,
    githubRepos: List<GitHubRepoInfo>,
    githubWorkflowRuns: List<GitHubWorkflowRun>,
    githubBusy: Boolean,
    githubMessage: String,
    hasGithubToken: Boolean,
    onSelectSection: (ForgeSection) -> Unit,
    onOpenFile: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onGenerateCode: (String, String, String) -> Unit,
    onRefreshGitHub: () -> Unit,
    onCreateRepo: (String, String, Boolean) -> Unit,
    onPushFileToGitHub: (String, String, String, String, String) -> Unit,
    onDispatchWorkflow: (String, String, String) -> Unit,
    onRefreshWorkflowRuns: (String) -> Unit,
    onAutoBuildProject: (String, String, String, String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "DEV FORGE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoseText
                )
                Text(
                    text = "Workspace files, AI builder & GitHub APK CI",
                    style = MaterialTheme.typography.bodySmall,
                    color = RoseMuted
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Open Settings",
                    tint = RoseText
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ForgeSection.entries.forEach { tab ->
                val selected = tab == section
                Surface(
                    color = if (selected) CrimsonDark else ObsidianElevated,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, if (selected) CrimsonNeon else CrimsonBorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("forge_tab_${tab.name.lowercase()}")
                        .clickable { onSelectSection(tab) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.title.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) CrimsonGlow else RoseMuted
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (section) {
            ForgeSection.FILES -> FilesPanel(
                files = files,
                activeFileName = activeFileName,
                activeFileContent = activeFileContent,
                onOpenFile = onOpenFile,
                onSaveFile = onSaveFile,
                onRenameFile = onRenameFile,
                onDeleteFile = onDeleteFile,
                onJumpToGitHub = { onSelectSection(ForgeSection.GITHUB) },
                onShowToast = onShowToast
            )
            ForgeSection.BUILDER -> CodeBuilderPanel(
                codeOutput = codeOutput,
                isGenerating = isGeneratingCode,
                onGenerateCode = onGenerateCode,
                onSaveToWorkspace = { name, code ->
                    onSaveFile(name, code)
                    onSelectSection(ForgeSection.FILES)
                },
                onPushJump = { name, code ->
                    onSaveFile(name, code)
                    onSelectSection(ForgeSection.GITHUB)
                },
                onShowToast = onShowToast
            )
            ForgeSection.GITHUB -> GitHubPanel(
                files = files,
                activeFileName = activeFileName,
                activeFileContent = activeFileContent,
                githubUser = githubUser,
                githubRepos = githubRepos,
                workflowRuns = githubWorkflowRuns,
                busy = githubBusy,
                message = githubMessage,
                hasToken = hasGithubToken,
                onRefresh = onRefreshGitHub,
                onCreateRepo = onCreateRepo,
                onPushFile = onPushFileToGitHub,
                onDispatchWorkflow = onDispatchWorkflow,
                onRefreshWorkflowRuns = onRefreshWorkflowRuns,
                onAutoBuildProject = onAutoBuildProject,
                onOpenSettings = onOpenSettings,
                onOpenFile = onOpenFile
            )
        }
    }
}

@Composable
private fun FilesPanel(
    files: List<WorkspaceFile>,
    activeFileName: String,
    activeFileContent: String,
    onOpenFile: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onJumpToGitHub: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var showNewDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var editorText by remember(activeFileName, activeFileContent) { mutableStateOf(activeFileContent) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(editorText.toByteArray(Charsets.UTF_8))
                }
                onShowToast("Exported $activeFileName")
            }.onFailure {
                onShowToast("Export failed: ${it.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WORKSPACE (${files.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrimsonGlow
                )
                Button(
                    onClick = { showNewDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("new_file_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New File", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (files.isEmpty()) {
            item {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = CrimsonNeon.copy(alpha = 0.7f),
                            modifier = Modifier.size(28.dp)
                        )
                        Text("No workspace files yet", style = MaterialTheme.typography.titleMedium, color = RoseText)
                        Text(
                            "Create a file here, speak a file command to Ahona, or generate code in Builder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseMuted
                        )
                    }
                }
            }
        } else {
            items(files, key = { it.name }) { file ->
                val isSelected = file.name == activeFileName
                Surface(
                    color = if (isSelected) ObsidianSurface else ObsidianElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isSelected) CrimsonNeon else CrimsonBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFile(file.name) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = CrimsonGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.titleMedium, color = RoseText)
                            Text(
                                "${file.sizeBytes} bytes  ·  ${file.contentPreview}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { renameTarget = file.name }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = RoseMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteFile(file.name) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = RoseMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (activeFileName.isNotBlank()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "EDITING: $activeFileName",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrimsonGlow
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = RoseText
                    ),
                    colors = ahonaFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 320.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveFile(activeFileName, editorText) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = { exportLauncher.launch(activeFileName) },
                        border = BorderStroke(1.dp, CrimsonBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = RoseText)
                        Spacer(Modifier.width(4.dp))
                        Text("Export", color = RoseText)
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveFile(activeFileName, editorText)
                            onJumpToGitHub()
                        },
                        border = BorderStroke(1.dp, CrimsonNeon),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = CrimsonGlow)
                        Spacer(Modifier.width(4.dp))
                        Text("Push", color = CrimsonGlow)
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        SimpleInputDialog(
            title = "Create Workspace File",
            label = "Filename (e.g. bot.py, index.html)",
            initial = "script.py",
            onDismiss = { showNewDialog = false },
            onConfirm = { name ->
                onSaveFile(name, "# Created by Ahona\n")
                showNewDialog = false
            }
        )
    }

    renameTarget?.let { oldName ->
        SimpleInputDialog(
            title = "Rename $oldName",
            label = "New filename",
            initial = oldName,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameFile(oldName, newName)
                renameTarget = null
            }
        )
    }
}

@Composable
private fun CodeBuilderPanel(
    codeOutput: String,
    isGenerating: Boolean,
    onGenerateCode: (String, String, String) -> Unit,
    onSaveToWorkspace: (String, String) -> Unit,
    onPushJump: (String, String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var fileName by remember { mutableStateOf("telegram_bot.py") }
    var spec by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BuilderPresets.forEach { (label, presetFile, prompt) ->
                    FilterChip(
                        selected = fileName == presetFile,
                        onClick = {
                            fileName = presetFile
                            spec = prompt
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonDark,
                            selectedLabelColor = CrimsonGlow,
                            containerColor = ObsidianElevated,
                            labelColor = RoseText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = fileName == presetFile,
                            borderColor = CrimsonBorderSubtle,
                            selectedBorderColor = CrimsonNeon
                        )
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("Output filename") },
                singleLine = true,
                colors = ahonaFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = spec,
                onValueChange = { spec = it },
                label = { Text("Describe the bot, script, or web app") },
                placeholder = { Text("e.g. Python Telegram bot that replies to /weather and /note") },
                colors = ahonaFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .testTag("code_spec_input")
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val lang = fileName.substringAfterLast(".", "python")
                    onGenerateCode(spec, fileName, lang)
                },
                enabled = !isGenerating,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_code_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = VoidBlack,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Generating…")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Ready-to-Run Code")
                }
            }
        }

        if (codeOutput.isNotBlank()) {
            item {
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(fileName, style = MaterialTheme.typography.labelLarge, color = CrimsonGlow)
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(codeOutput))
                                    onShowToast("Copied to clipboard")
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = RoseMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = CrimsonBorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = codeOutput,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = RoseText
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveToWorkspace(fileName, codeOutput) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDark, contentColor = CrimsonGlow),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save File")
                    }
                    OutlinedButton(
                        onClick = { onPushJump(fileName, codeOutput) },
                        border = BorderStroke(1.dp, CrimsonNeon),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = CrimsonGlow)
                        Spacer(Modifier.width(6.dp))
                        Text("Send to GitHub", color = CrimsonGlow)
                    }
                }
            }
        }
    }
}

@Composable
private fun GitHubPanel(
    files: List<WorkspaceFile>,
    activeFileName: String,
    activeFileContent: String,
    githubUser: String,
    githubRepos: List<GitHubRepoInfo>,
    workflowRuns: List<GitHubWorkflowRun>,
    busy: Boolean,
    message: String,
    hasToken: Boolean,
    onRefresh: () -> Unit,
    onCreateRepo: (String, String, Boolean) -> Unit,
    onPushFile: (String, String, String, String, String) -> Unit,
    onDispatchWorkflow: (String, String, String) -> Unit,
    onRefreshWorkflowRuns: (String) -> Unit,
    onAutoBuildProject: (String, String, String, String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedRepo by remember(githubRepos) {
        mutableStateOf(githubRepos.firstOrNull()?.fullName.orEmpty())
    }
    var branch by remember { mutableStateOf("main") }
    var commitMessage by remember { mutableStateOf("feat: commit via Ahona") }
    var workflowFile by remember { mutableStateOf("build.yml") }
    var showCreateRepo by remember { mutableStateOf(false) }

    // Auto-Builder state
    var buildType by remember { mutableStateOf("android_apk") }
    var buildProjectName by remember { mutableStateOf("AhonaMiniApp") }
    var buildSpec by remember { mutableStateOf("A sleek black & red counter or Telegram bot app ready to build via GitHub Actions.") }

    fun openUrl(url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        if (!hasToken) {
            item {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonNeon),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Connect GitHub Token", style = MaterialTheme.typography.titleMedium, color = CrimsonGlow)
                        Text(
                            "Enter your GitHub Personal Access Token (with repo & workflow scope) in Settings to auto-build APKs/bots, push files, and inspect Actions artifacts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseMuted
                        )
                        Button(
                            onClick = onOpenSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack)
                        ) { Text("Open Settings") }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (githubUser.isNotBlank()) "AUTHENTICATED: @$githubUser" else "GITHUB READY",
                            style = MaterialTheme.typography.labelLarge,
                            color = CrimsonGlow
                        )
                        if (message.isNotBlank()) {
                            Text(message, style = MaterialTheme.typography.bodySmall, color = RoseMuted)
                        }
                    }
                    Row {
                        IconButton(onClick = onRefresh, enabled = !busy) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh repos", tint = RoseText)
                        }
                        IconButton(onClick = { showCreateRepo = true }, enabled = !busy) {
                            Icon(Icons.Rounded.Add, contentDescription = "New repo", tint = CrimsonNeon)
                        }
                    }
                }
            }

            if (busy) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = CrimsonNeon, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text("Syncing with api.github.com…", style = MaterialTheme.typography.bodySmall, color = RoseMuted)
                    }
                }
            }

            item {
                Text("TARGET REPOSITORY", style = MaterialTheme.typography.labelLarge, color = RoseMuted)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = selectedRepo,
                    onValueChange = { selectedRepo = it },
                    label = { Text("owner/repo") },
                    singleLine = true,
                    colors = ahonaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (githubRepos.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        githubRepos.take(8).forEach { repo ->
                            FilterChip(
                                selected = selectedRepo == repo.fullName,
                                onClick = {
                                    selectedRepo = repo.fullName
                                    branch = repo.defaultBranch
                                    onRefreshWorkflowRuns(repo.fullName)
                                },
                                label = { Text(repo.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonDark,
                                    selectedLabelColor = CrimsonGlow,
                                    containerColor = ObsidianElevated,
                                    labelColor = RoseText
                                )
                            )
                        }
                    }
                }
            }

            // Auto-Builder APK / Bot Card
            item {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonNeon.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = CrimsonNeon, modifier = Modifier.size(20.dp))
                            Text("AUTO-BUILD APK / BOT", style = MaterialTheme.typography.labelLarge, color = CrimsonGlow)
                        }
                        Text(
                            "Generates project files + .github/workflows/build.yml, pushes them to your repo, and tracks the build artifact link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("android_apk" to "Android APK", "python_bot" to "Python Bot").forEach { (id, label) ->
                                FilterChip(
                                    selected = buildType == id,
                                    onClick = { buildType = id },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonDark,
                                        selectedLabelColor = CrimsonGlow,
                                        containerColor = VoidBlack,
                                        labelColor = RoseMuted
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = buildProjectName,
                            onValueChange = { buildProjectName = it },
                            label = { Text("Project name") },
                            singleLine = true,
                            colors = ahonaFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = buildSpec,
                            onValueChange = { buildSpec = it },
                            label = { Text("What should Ahona build?") },
                            colors = ahonaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                        )
                        Button(
                            onClick = {
                                onAutoBuildProject(selectedRepo, branch, buildProjectName, buildType, buildSpec)
                            },
                            enabled = !busy && selectedRepo.contains("/") && buildProjectName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_autobuild_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate, Push & Build")
                        }
                    }
                }
            }

            // Workflow runs & artifact links
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ACTIONS BUILDS & ARTIFACTS", style = MaterialTheme.typography.labelLarge, color = RoseMuted)
                    IconButton(
                        onClick = { onRefreshWorkflowRuns(selectedRepo) },
                        enabled = !busy && selectedRepo.contains("/")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh build runs", tint = CrimsonGlow)
                    }
                }
                if (workflowRuns.isEmpty()) {
                    Text(
                        text = "Select a repo and tap Refresh to see GitHub Actions build statuses & APK artifacts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseMuted
                    )
                }
            }

            items(workflowRuns, key = { it.id }) { run ->
                val ok = run.conclusion.equals("success", ignoreCase = true)
                val failed = run.conclusion.equals("failure", ignoreCase = true)
                val badgeColor = when {
                    ok -> StatusOk
                    failed -> CrimsonNeon
                    else -> CrimsonGlow
                }
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (ok) StatusOk.copy(alpha = 0.6f) else CrimsonBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(run.name, style = MaterialTheme.typography.titleSmall, color = RoseText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${run.headBranch} · ${run.status}" + if (run.conclusion.isNotBlank()) " (${run.conclusion})" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = badgeColor
                                )
                            }
                            IconButton(onClick = { openUrl(run.htmlUrl) }) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = "Open build run", tint = RoseMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (run.artifacts.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                run.artifacts.forEach { artifact ->
                                    OutlinedButton(
                                        onClick = { openUrl(artifact.downloadUrl) },
                                        border = BorderStroke(1.dp, StatusOk),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = StatusOk, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(artifact.name, style = MaterialTheme.typography.labelSmall, color = StatusOk)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = CrimsonBorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                Text("COMMIT WORKSPACE FILE", style = MaterialTheme.typography.labelLarge, color = RoseMuted)
                Spacer(Modifier.height(6.dp))
                if (files.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        files.forEach { file ->
                            FilterChip(
                                selected = activeFileName == file.name,
                                onClick = { onOpenFile(file.name) },
                                label = { Text(file.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonDark,
                                    selectedLabelColor = CrimsonGlow,
                                    containerColor = ObsidianElevated,
                                    labelColor = RoseText
                                )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = branch,
                        onValueChange = { branch = it },
                        label = { Text("Branch") },
                        singleLine = true,
                        colors = ahonaFieldColors(),
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        label = { Text("Commit message") },
                        singleLine = true,
                        colors = ahonaFieldColors(),
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onPushFile(selectedRepo, activeFileName, activeFileContent, commitMessage, branch)
                    },
                    enabled = !busy && selectedRepo.contains("/") && activeFileName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (activeFileName.isBlank()) "Select a File First" else "Push $activeFileName"
                    )
                }
            }

            item {
                HorizontalDivider(color = CrimsonBorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                Text("TRIGGER WORKFLOW", style = MaterialTheme.typography.labelLarge, color = RoseMuted)
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = workflowFile,
                        onValueChange = { workflowFile = it },
                        label = { Text("Workflow file") },
                        singleLine = true,
                        colors = ahonaFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onDispatchWorkflow(selectedRepo, workflowFile, branch) },
                        enabled = !busy && selectedRepo.contains("/") && workflowFile.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDark, contentColor = CrimsonGlow)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run")
                    }
                }
            }
        }
    }

    if (showCreateRepo) {
        CreateRepoDialog(
            onDismiss = { showCreateRepo = false },
            onConfirm = { name, desc, isPriv ->
                onCreateRepo(name, desc, isPriv)
                showCreateRepo = false
            }
        )
    }
}

@Composable
private fun ahonaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CrimsonNeon,
    unfocusedBorderColor = CrimsonBorder,
    focusedTextColor = RoseText,
    unfocusedTextColor = RoseText,
    cursorColor = CrimsonNeon,
    focusedLabelColor = CrimsonGlow,
    unfocusedLabelColor = RoseMuted,
    focusedContainerColor = ObsidianSurface,
    unfocusedContainerColor = ObsidianSurface
)

@Composable
private fun SimpleInputDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = CrimsonGlow) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                colors = ahonaFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack)
            ) { Text("Confirm") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = RoseMuted) }
        }
    )
}

@Composable
private fun CreateRepoDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("Created by Ahona AI Assistant") }
    var isPrivate by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("New GitHub Repo", style = MaterialTheme.typography.titleLarge, color = CrimsonGlow) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Repository name") },
                    singleLine = true,
                    colors = ahonaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    singleLine = true,
                    colors = ahonaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Private repository", color = RoseText)
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = CrimsonNeon
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, desc, isPrivate) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack)
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = RoseMuted) }
        }
    )
}
