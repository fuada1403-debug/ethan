package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantStatus
import com.example.model.AttachedFile
import com.example.model.TranscriptEntry
import com.example.ui.components.SharinganEyeCanvas
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonBorderSubtle
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.RoseDim
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.VoidBlack
import java.io.File

private val QuickPrompts = listOf(
    "Telegram খোলো",
    "YouTube-এ গান চালাও",
    "WhatsApp-এ মেসেজ পাঠাও",
    "Build a Python Telegram bot APK",
    "Open Terminal and run ls -la"
)

private val TextExtensions = setOf(
    "py", "kt", "kts", "java", "js", "mjs", "ts", "tsx", "jsx",
    "html", "htm", "css", "scss", "json", "xml", "yml", "yaml",
    "toml", "md", "txt", "sh", "php", "sql", "csv", "ini", "cfg",
    "properties", "gradle", "env", "c", "cpp", "h", "rs", "go"
)

@Composable
fun VoiceHudScreen(
    status: AssistantStatus,
    statusNote: String,
    amplitude: Float,
    partialSpeech: String,
    streamingReply: String,
    transcript: List<TranscriptEntry>,
    preferredLanguage: String,
    isOverlayRunning: Boolean,
    onEyeClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSubmitCommand: (String, AttachedFile?) -> Unit,
    onRunFileInTerminal: (AttachedFile) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var attachedFile by remember { mutableStateOf<AttachedFile?>(null) }
    val listState = rememberLazyListState()

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachedFile = readAttachedFile(context, uri)
        }
    }

    LaunchedEffect(transcript.size, streamingReply) {
        if (transcript.isNotEmpty()) {
            listState.animateScrollToItem(transcript.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        CrimsonDark.copy(alpha = 0.28f),
                        VoidBlack,
                        VoidBlack
                    ),
                    radius = 900f
                )
            )
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (status) {
                                    AssistantStatus.ERROR -> CrimsonDeep
                                    AssistantStatus.STANDBY -> CrimsonNeon.copy(alpha = 0.7f)
                                    else -> CrimsonNeon
                                }
                            )
                    )
                    Text(
                        text = "AHONA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoseText
                    )
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, CrimsonBorderSubtle)
                    ) {
                        Text(
                            text = preferredLanguage.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleOverlay,
                        modifier = Modifier.testTag("overlay_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = stringResource(R.string.cd_overlay),
                            tint = if (isOverlayRunning) CrimsonNeon else RoseMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = RoseText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Centerpiece Itachi-style Sharingan Eye
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SharinganEyeCanvas(
                        status = status,
                        amplitude = amplitude,
                        onClick = onEyeClick,
                        size = 248.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = when (status) {
                                AssistantStatus.STANDBY -> RoseMuted
                                AssistantStatus.ERROR -> CrimsonGlow
                                else -> CrimsonNeon
                            }
                        )
                        if (status == AssistantStatus.SPEAKING) {
                            IconButton(
                                onClick = onStopSpeaking,
                                modifier = Modifier.testTag("stop_speaking_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_speaking),
                                    tint = CrimsonGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val liveBanner = when {
                        partialSpeech.isNotBlank() -> partialSpeech
                        statusNote.isNotBlank() -> statusNote
                        else -> ""
                    }
                    if (liveBanner.isNotBlank()) {
                        Text(
                            text = liveBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Minimalist Dark Glassmorphism HUD at the Bottom
            Surface(
                color = ObsidianGlass,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, CrimsonBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Scrolling transcript window
                    if (transcript.isEmpty() && streamingReply.isBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = CrimsonNeon.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Say \"Hey Ahona\" or tap the eye. Works in Bangla, English, Hindi & more.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoseMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp, max = 148.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(transcript, key = { it.id }) { entry ->
                                TranscriptRow(entry = entry)
                            }
                            if (streamingReply.isNotBlank()) {
                                item(key = "streaming_reply") {
                                    TranscriptRow(
                                        entry = TranscriptEntry(
                                            isUser = false,
                                            text = streamingReply,
                                            actionTag = "STREAMING"
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Quick command chips
                    val isBusy = status == AssistantStatus.THINKING || status == AssistantStatus.EXECUTING
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(QuickPrompts) { prompt ->
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(1.dp, CrimsonBorderSubtle),
                                modifier = Modifier.clickable(enabled = !isBusy) {
                                    onSubmitCommand(prompt, null)
                                }
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isBusy) RoseDim else RoseText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Attached file / image preview chip
                    AnimatedVisibility(visible = attachedFile != null) {
                        attachedFile?.let { file ->
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CrimsonBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    if (file.bitmap != null) {
                                        Image(
                                            bitmap = file.bitmap.asImageBitmap(),
                                            contentDescription = file.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = CrimsonNeon,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = RoseText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatFileSize(file.sizeBytes) +
                                                if (file.isImage) " · Vision"
                                                else if (file.textContent != null) " · Code/Text"
                                                else " · Binary",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = RoseMuted
                                        )
                                    }
                                    if (file.isRunnableScript) {
                                        Surface(
                                            color = CrimsonDark,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, CrimsonNeon),
                                            modifier = Modifier
                                                .testTag("run_attached_file_button")
                                                .clickable {
                                                    onRunFileInTerminal(file)
                                                    attachedFile = null
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Run in Terminal",
                                                    tint = CrimsonGlow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Text(
                                                    text = "Run",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CrimsonGlow
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { attachedFile = null }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_file),
                                            tint = RoseMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Command Input Dock
                    Surface(
                        color = VoidBlack,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, CrimsonBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.testTag("attach_file_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = stringResource(R.string.cd_attach_file),
                                    tint = if (attachedFile != null) CrimsonNeon else RoseMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.hint_command),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RoseDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = RoseText),
                                    cursorBrush = SolidColor(CrimsonNeon),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (!isBusy && (inputText.isNotBlank() || attachedFile != null)) {
                                                onSubmitCommand(inputText, attachedFile)
                                                inputText = ""
                                                attachedFile = null
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("command_input")
                                )
                            }

                            IconButton(
                                onClick = onEyeClick,
                                modifier = Modifier.testTag("mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_voice_mic),
                                    tint = if (status == AssistantStatus.LISTENING) CrimsonNeon else RoseMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                enabled = !isBusy,
                                onClick = {
                                    if (inputText.isNotBlank() || attachedFile != null) {
                                        onSubmitCommand(inputText, attachedFile)
                                        inputText = ""
                                        attachedFile = null
                                    }
                                },
                                modifier = Modifier.testTag("send_command_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isBusy) CrimsonDark else CrimsonNeon),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.cd_send_command),
                                        tint = VoidBlack,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readAttachedFile(context: Context, uri: Uri): AttachedFile? {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri) ?: "application/octet-stream"
    var displayName = "attached_file"
    var sizeBytes = 0L

    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.let { displayName = it }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }

    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "uploaded_file" }
    val ext = safeName.substringAfterLast(".", "").lowercase()

    // Image branch -> scaled Bitmap for Gemini vision
    if (mimeType.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp")) {
        val bmp = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                val maxDim = 1024
                val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                } else raw
            }
        }.getOrNull()
        if (bmp != null) {
            return AttachedFile(name = safeName, mimeType = mimeType, sizeBytes = sizeBytes, bitmap = bmp)
        }
    }

    val workDir = File(context.filesDir, "ahona_workspace").apply { if (!exists()) mkdirs() }
    val targetFile = File(workDir, safeName)
    val isText = mimeType.startsWith("text/") || ext in TextExtensions || mimeType.contains("json") || mimeType.contains("xml")

    return runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val maxCacheBytes = 512_000
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (total < maxCacheBytes) {
                val read = input.read(buffer, 0, minOf(buffer.size, maxCacheBytes - total))
                if (read <= 0) break
                out.write(buffer, 0, read)
                total += read
            }
            val bytes = out.toByteArray()
            if (sizeBytes <= 0L) sizeBytes = bytes.size.toLong()
            targetFile.writeBytes(bytes)
            val textContent = if (isText) {
                bytes.toString(Charsets.UTF_8).take(40_000)
            } else null
            AttachedFile(
                name = safeName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                textContent = textContent,
                workspacePath = targetFile.absolutePath
            )
        }
    }.getOrNull()
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}

@Composable
private fun TranscriptRow(entry: TranscriptEntry) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (entry.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (entry.isUser) CrimsonDark.copy(alpha = 0.65f) else ObsidianElevated,
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (entry.isUser) 14.dp else 4.dp,
                bottomEnd = if (entry.isUser) 4.dp else 14.dp
            ),
            border = BorderStroke(1.dp, if (entry.isUser) CrimsonNeon.copy(alpha = 0.45f) else CrimsonBorderSubtle),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (entry.isUser) "YOU" else "AHONA",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isUser) RoseMuted else CrimsonGlow
                    )
                    if (entry.actionTag.isNotBlank()) {
                        Surface(
                            color = VoidBlack,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, CrimsonBorder)
                        ) {
                            Text(
                                text = entry.actionTag.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonNeon,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoseText
                )
            }
        }
    }
}
