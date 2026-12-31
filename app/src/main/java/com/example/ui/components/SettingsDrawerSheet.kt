package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AhonaSettings
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonBorderSubtle
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.StatusOk
import com.example.ui.theme.VoidBlack
import java.util.Locale

private val GeminiModelPresets = listOf(
    "gemini-3.5-flash-lite",
    "gemini-4-hydrogen",
    "gemini-3.8-flash"
)

private val LanguageOptions = listOf(
    "auto" to "Auto",
    "en-US" to "English",
    "bn-BD" to "বাংলা",
    "hi-IN" to "हिन्दी",
    "ja-JP" to "日本語"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDrawerSheet(
    settings: AhonaSettings,
    geminiStatus: String,
    geminiVerifying: Boolean,
    githubMessage: String,
    telegramStatus: String,
    isOverlayRunning: Boolean,
    isBanglaVoiceMissing: Boolean,
    ttsStatusMessage: String,
    onSave: (AhonaSettings) -> Unit,
    onSaveAndVerifyGeminiKey: (String) -> Unit,
    onTestGitHub: () -> Unit,
    onTestTelegram: () -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onClearTranscript: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var geminiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var geminiModel by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var githubToken by remember(settings.githubToken) { mutableStateOf(settings.githubToken) }
    var telegramToken by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var telegramChatId by remember(settings.telegramDefaultChatId) { mutableStateOf(settings.telegramDefaultChatId) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGhToken by remember { mutableStateOf(false) }
    var showTgToken by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CrimsonNeon,
        unfocusedBorderColor = CrimsonBorder,
        focusedTextColor = RoseText,
        unfocusedTextColor = RoseText,
        cursorColor = CrimsonNeon,
        focusedLabelColor = CrimsonGlow,
        unfocusedLabelColor = RoseMuted,
        focusedContainerColor = VoidBlack,
        unfocusedContainerColor = VoidBlack
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = RoseText,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "SYSTEM CONFIG",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrimsonGlow
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = RoseMuted
                    )
                }
            }

            // 1. Gemini API Key (Direct REST API — no Firebase required)
            val hasGeminiKey = settings.geminiApiKey.isNotBlank()
            val isKeyVerified = geminiStatus.startsWith("Active", ignoreCase = true)
            Surface(
                color = ObsidianElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (hasGeminiKey) CrimsonBorder else CrimsonNeon)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CrimsonNeon,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GEMINI API KEY",
                                style = MaterialTheme.typography.labelLarge,
                                color = RoseText
                            )
                            Text(
                                text = geminiStatus.ifBlank {
                                    if (hasGeminiKey) "Key saved locally" else "Enter your key to activate AHONA"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    isKeyVerified -> StatusOk
                                    hasGeminiKey -> RoseMuted
                                    else -> CrimsonGlow
                                }
                            )
                        }
                        Icon(
                            imageVector = if (isKeyVerified || hasGeminiKey) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = if (hasGeminiKey) "Saved" else "Required",
                            tint = if (isKeyVerified) StatusOk else if (hasGeminiKey) CrimsonGlow else CrimsonNeon,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("AIzaSy…") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle API key visibility",
                                    tint = RoseMuted
                                )
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input")
                    )

                    OutlinedTextField(
                        value = geminiModel,
                        onValueChange = {
                            geminiModel = it
                            onSave(settings.copy(geminiModel = it))
                        },
                        label = { Text("Gemini Model Name") },
                        placeholder = { Text("gemini-3.5-flash-lite") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_model_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GeminiModelPresets.forEach { preset ->
                            val selected = geminiModel.trim() == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    geminiModel = preset
                                    onSave(settings.copy(geminiModel = preset))
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonDark,
                                    selectedLabelColor = CrimsonGlow,
                                    containerColor = VoidBlack,
                                    labelColor = RoseMuted
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = CrimsonBorder,
                                    selectedBorderColor = CrimsonNeon
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveAndVerifyGeminiKey(geminiKey) },
                            enabled = !geminiVerifying,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonNeon,
                                contentColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("gemini_save_button")
                        ) {
                            if (geminiVerifying) {
                                CircularProgressIndicator(
                                    color = VoidBlack,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Verifying…")
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save & Verify")
                            }
                        }
                        Text(
                            text = "Direct REST mode · no Firebase",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseMuted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. GitHub PAT
            Text(
                text = "GITHUB INTEGRATION",
                style = MaterialTheme.typography.labelLarge,
                color = RoseMuted
            )
            OutlinedTextField(
                value = githubToken,
                onValueChange = {
                    githubToken = it
                    onSave(settings.copy(githubToken = it))
                },
                label = { Text("GitHub Personal Access Token") },
                placeholder = { Text("ghp_…") },
                singleLine = true,
                visualTransformation = if (showGhToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showGhToken = !showGhToken }) {
                        Icon(
                            imageVector = if (showGhToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle token visibility",
                            tint = RoseMuted
                        )
                    }
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_token_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTestGitHub,
                    border = BorderStroke(1.dp, CrimsonNeon),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonGlow),
                    modifier = Modifier.testTag("github_verify_button")
                ) {
                    Text("Verify GitHub")
                }
                if (githubMessage.isNotBlank()) {
                    Text(
                        text = githubMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = CrimsonBorderSubtle)

            // 3. Telegram Bot Token (optional)
            Text(
                text = "TELEGRAM BOT (OPTIONAL)",
                style = MaterialTheme.typography.labelLarge,
                color = RoseMuted
            )
            OutlinedTextField(
                value = telegramToken,
                onValueChange = {
                    telegramToken = it
                    onSave(settings.copy(telegramBotToken = it))
                },
                label = { Text("Telegram Bot Token") },
                placeholder = { Text("123456:ABC-DEF…") },
                singleLine = true,
                visualTransformation = if (showTgToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showTgToken = !showTgToken }) {
                        Icon(
                            imageVector = if (showTgToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle bot token visibility",
                            tint = RoseMuted
                        )
                    }
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("telegram_token_input")
            )
            OutlinedTextField(
                value = telegramChatId,
                onValueChange = {
                    telegramChatId = it
                    onSave(settings.copy(telegramDefaultChatId = it))
                },
                label = { Text("Default Chat ID") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTestTelegram,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseText),
                    modifier = Modifier.testTag("telegram_verify_button")
                ) {
                    Text("Verify Bot")
                }
                if (telegramStatus.isNotBlank()) {
                    Text(
                        text = telegramStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = CrimsonBorderSubtle)

            // 4. Voice & Persona
            Text(
                text = "VOICE & LANGUAGE",
                style = MaterialTheme.typography.labelLarge,
                color = RoseMuted
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LanguageOptions.forEach { (code, label) ->
                    val selected = settings.preferredLanguage == code
                    FilterChip(
                        selected = selected,
                        onClick = { onSave(settings.copy(preferredLanguage = code)) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonDark,
                            selectedLabelColor = CrimsonGlow,
                            containerColor = VoidBlack,
                            labelColor = RoseMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CrimsonBorder,
                            selectedBorderColor = CrimsonNeon
                        )
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Female Voice Pitch", style = MaterialTheme.typography.bodyMedium, color = RoseText)
                    Text(
                        String.format(Locale.US, "%.2fx", settings.voicePitch),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonGlow
                    )
                }
                Slider(
                    value = settings.voicePitch,
                    onValueChange = { onSave(settings.copy(voicePitch = it)) },
                    valueRange = 0.7f..1.6f,
                    colors = SliderDefaults.colors(
                        thumbColor = CrimsonNeon,
                        activeTrackColor = CrimsonNeon,
                        inactiveTrackColor = CrimsonDark
                    )
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speech Rate", style = MaterialTheme.typography.bodyMedium, color = RoseText)
                    Text(
                        String.format(Locale.US, "%.2fx", settings.voiceRate),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonGlow
                    )
                }
                Slider(
                    value = settings.voiceRate,
                    onValueChange = { onSave(settings.copy(voiceRate = it)) },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(
                        thumbColor = CrimsonNeon,
                        activeTrackColor = CrimsonNeon,
                        inactiveTrackColor = CrimsonDark
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Speak Responses (TTS)", style = MaterialTheme.typography.bodyLarge, color = RoseText)
                Switch(
                    checked = settings.speakResponses,
                    onCheckedChange = { onSave(settings.copy(speakResponses = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CrimsonNeon,
                        uncheckedTrackColor = ObsidianElevated
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Wake Word (\"Hey Ahona\")", style = MaterialTheme.typography.bodyLarge, color = RoseText)
                Switch(
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { onSave(settings.copy(wakeWordEnabled = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CrimsonNeon,
                        uncheckedTrackColor = ObsidianElevated
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTestVoice,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_voice_button")
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Voice")
                }
                OutlinedButton(
                    onClick = onToggleOverlay,
                    border = BorderStroke(1.dp, CrimsonNeon),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonGlow),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isOverlayRunning) "Hide Eye" else "Float Eye")
                }
            }

            if (ttsStatusMessage.isNotBlank()) {
                Text(
                    text = ttsStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBanglaVoiceMissing) CrimsonGlow else StatusOk
                )
            }

            OutlinedButton(
                onClick = onOpenTtsSettings,
                border = BorderStroke(1.dp, if (isBanglaVoiceMissing) CrimsonNeon else CrimsonBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isBanglaVoiceMissing) CrimsonGlow else RoseText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_tts_settings_button")
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isBanglaVoiceMissing) stringResource(R.string.btn_tts_settings)
                    else "Android TTS Voice Settings"
                )
            }

            OutlinedButton(
                onClick = onClearTranscript,
                border = BorderStroke(1.dp, CrimsonBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseMuted),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_transcript_button")
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clear Transcript History")
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tokens entered above stay locally in private app storage excluded from Android backups.",
                style = MaterialTheme.typography.bodySmall,
                color = RoseMuted
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}
