package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TerminalLine
import com.example.model.TerminalLineKind
import com.example.model.TerminalMode
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonBorderSubtle
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseDim
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.StatusOk
import com.example.ui.theme.VoidBlack

private val ShellPresets = listOf("ls -la", "pwd", "uname -a", "df -h", "cat *.py | head -n 20")
private val TermuxPresets = listOf("python3 --version", "node -v", "php -v", "python3 script.py", "node app.js")

@Composable
fun TerminalScreen(
    lines: List<TerminalLine>,
    isRunning: Boolean,
    lastExitCode: Int?,
    isTermuxInstalled: Boolean,
    selectedMode: TerminalMode,
    onSelectMode: (TerminalMode) -> Unit,
    onRunCommand: (String, TerminalMode) -> Unit,
    onStopProcess: () -> Unit,
    onClearTerminal: () -> Unit,
    onVoiceTrigger: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp)
            .imePadding()
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = CrimsonNeon,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "TERMINAL",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoseText
                    )
                    Text(
                        text = if (isTermuxInstalled) "Shell + Termux linked" else "Android Shell · Termux optional",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isTermuxInstalled) StatusOk else RoseMuted
                    )
                }
            }
            Row {
                IconButton(
                    onClick = onClearTerminal,
                    modifier = Modifier.testTag("terminal_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear terminal",
                        tint = RoseMuted
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = RoseText
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Mode switcher (Android Shell vs Termux Runner)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TerminalMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonDark,
                        selectedLabelColor = CrimsonGlow,
                        containerColor = ObsidianElevated,
                        labelColor = RoseMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = CrimsonBorderSubtle,
                        selectedBorderColor = CrimsonNeon
                    ),
                    modifier = Modifier.testTag("terminal_mode_${mode.name.lowercase()}")
                )
            }
            Spacer(Modifier.weight(1f))
            if (lastExitCode != null) {
                Surface(
                    color = if (lastExitCode == 0) ObsidianElevated else CrimsonDark,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (lastExitCode == 0) StatusOk else CrimsonNeon)
                ) {
                    Text(
                        text = "EXIT $lastExitCode",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lastExitCode == 0) StatusOk else CrimsonGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick chips
        val presets = if (selectedMode == TerminalMode.TERMUX) TermuxPresets else ShellPresets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, CrimsonBorderSubtle),
                    onClick = {
                        commandText = preset
                        onRunCommand(preset, selectedMode)
                    }
                ) {
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = RoseText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Live stdout / stderr console surface
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CrimsonBorder),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(lines, key = { it.id }) { line ->
                    val color = when (line.kind) {
                        TerminalLineKind.COMMAND -> CrimsonGlow
                        TerminalLineKind.STDOUT -> RoseText
                        TerminalLineKind.STDERR -> CrimsonNeon
                        TerminalLineKind.SYSTEM -> Color(0xFFB5A0A4)
                    }
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = color
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Input Dock
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(99.dp),
            border = BorderStroke(1.dp, CrimsonBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedMode == TerminalMode.TERMUX) "tx$" else "$",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = CrimsonNeon,
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (commandText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.hint_terminal_cmd),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = RoseDim
                        )
                    }
                    BasicTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = RoseText
                        ),
                        cursorBrush = SolidColor(CrimsonNeon),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (commandText.isNotBlank()) {
                                    onRunCommand(commandText, selectedMode)
                                    commandText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_command_input")
                    )
                }

                IconButton(
                    onClick = onVoiceTrigger,
                    modifier = Modifier.testTag("terminal_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_voice_mic),
                        tint = RoseMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isRunning) {
                    IconButton(
                        onClick = onStopProcess,
                        modifier = Modifier.testTag("terminal_stop_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CrimsonDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop process",
                                tint = CrimsonNeon,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                onRunCommand(commandText, selectedMode)
                                commandText = ""
                            }
                        },
                        modifier = Modifier.testTag("terminal_run_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CrimsonNeon),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Run command",
                                tint = VoidBlack,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
