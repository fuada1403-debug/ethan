package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.DeviceActionLog
import com.example.model.GamingMacro
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonBorderSubtle
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseMuted
import com.example.ui.theme.RoseText
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.VoidBlack

private data class QuickAppItem(
    val label: String,
    val query: String,
    val icon: ImageVector
)

private val QuickApps = listOf(
    QuickAppItem("Telegram", "telegram", Icons.AutoMirrored.Rounded.Send),
    QuickAppItem("YouTube", "youtube", Icons.Rounded.PlayArrow),
    QuickAppItem("WhatsApp", "whatsapp", Icons.Rounded.Chat),
    QuickAppItem("Camera", "camera", Icons.Rounded.CameraAlt),
    QuickAppItem("Chrome", "chrome", Icons.Rounded.Language),
    QuickAppItem("Spotify", "spotify", Icons.Rounded.MusicNote),
    QuickAppItem("Dialer", "dialer", Icons.Rounded.Call),
    QuickAppItem("Settings", "settings", Icons.Rounded.Settings)
)

@Composable
fun ControlHubScreen(
    isOverlayRunning: Boolean,
    isAccessibilityConnected: Boolean,
    activeScreenPackage: String,
    macros: List<GamingMacro>,
    actionLogs: List<DeviceActionLog>,
    onRequestMicPermission: () -> Unit,
    onRequestCallPermission: () -> Unit,
    onRequestNotificationsPermission: () -> Unit,
    onToggleOverlay: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onTriggerMacro: (GamingMacro) -> Unit,
    onAddMacro: (String, Float, Float, Long) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val hasCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val hasOverlay = Settings.canDrawOverlays(context)
    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    var showAddMacro by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "DEVICE CONTROL",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoseText
                    )
                    Text(
                        text = "Apps, permissions, overlay & gaming hooks",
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
        }

        // Quick App Launch Deck (2 clean rows of 4)
        item {
            Text(
                text = "QUICK LAUNCH",
                style = MaterialTheme.typography.labelLarge,
                color = CrimsonGlow
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickApps.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { app ->
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CrimsonBorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("launch_${app.query}")
                                    .clickable { onLaunchApp(app.query) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(CrimsonDark.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = app.icon,
                                            contentDescription = app.label,
                                            tint = CrimsonGlow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoseText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // System Permissions Matrix
        item {
            Text(
                text = "SYSTEM ACCESS",
                style = MaterialTheme.typography.labelLarge,
                color = CrimsonGlow
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PermissionRow(
                    icon = Icons.Rounded.Mic,
                    title = "Microphone (STT)",
                    detail = if (hasMic) "Active for voice listening" else "Needed for voice commands",
                    granted = hasMic,
                    buttonLabel = if (hasMic) "Active" else "Allow",
                    onClick = onRequestMicPermission
                )
                PermissionRow(
                    icon = Icons.Rounded.Layers,
                    title = "Floating Red Eye Overlay",
                    detail = when {
                        isOverlayRunning -> "Running over other apps"
                        hasOverlay -> "Ready to summon"
                        else -> "Requires Display over other apps"
                    },
                    granted = hasOverlay,
                    buttonLabel = if (hasOverlay) (if (isOverlayRunning) "Hide" else "Summon") else "Enable",
                    onClick = { if (hasOverlay) onToggleOverlay() else onOpenOverlaySettings() }
                )
                PermissionRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Accessibility Hook",
                    detail = if (isAccessibilityConnected) {
                        "Connected${if (activeScreenPackage.isNotBlank()) " · $activeScreenPackage" else ""}"
                    } else "Optional screen reader & tap macros",
                    granted = isAccessibilityConnected,
                    buttonLabel = if (isAccessibilityConnected) "Open" else "Enable",
                    onClick = onOpenAccessibilitySettings
                )
                PermissionRow(
                    icon = Icons.Rounded.Call,
                    title = "Phone Call Access",
                    detail = if (hasCall) "Direct voice calling enabled" else "Falls back to Dialer safely",
                    granted = hasCall,
                    buttonLabel = if (hasCall) "Active" else "Allow",
                    onClick = onRequestCallPermission
                )
                PermissionRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications",
                    detail = if (hasNotif) "Overlay service status visible" else "Recommended for floating eye",
                    granted = hasNotif,
                    buttonLabel = if (hasNotif) "Active" else "Allow",
                    onClick = onRequestNotificationsPermission
                )
            }
        }

        // Gaming Assistant Mode & Tap Macros
        item {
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
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = CrimsonNeon,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "GAMING MACRO HOOKS",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrimsonGlow
                    )
                }
                OutlinedButton(
                    onClick = { showAddMacro = true },
                    border = BorderStroke(1.dp, CrimsonBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("add_macro_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CrimsonGlow)
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall, color = RoseText)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap coordinates trigger real Android Accessibility gestures when Ahona Automation Hook is enabled.",
                style = MaterialTheme.typography.bodySmall,
                color = RoseMuted
            )
        }

        items(macros, key = { it.id }) { macro ->
            Surface(
                color = ObsidianElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CrimsonBorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = CrimsonNeon,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(macro.label, style = MaterialTheme.typography.titleMedium, color = RoseText)
                        Text(
                            "X: ${(macro.xPercent * 100).toInt()}%  ·  Y: ${(macro.yPercent * 100).toInt()}%  ·  ${macro.intervalMs}ms",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseMuted
                        )
                    }
                    TextButton(onClick = { onTriggerMacro(macro) }) {
                        Text("Fire", color = CrimsonGlow)
                    }
                    IconButton(onClick = { onDeleteMacro(macro.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete macro",
                            tint = RoseMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Execution Logs
        if (actionLogs.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT EXECUTIONS",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrimsonGlow
                )
            }
            items(actionLogs.take(6), key = { it.id }) { log ->
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (log.success) CrimsonBorderSubtle else CrimsonDeep)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (log.success) StatusOk else StatusWarn)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.title, style = MaterialTheme.typography.titleMedium, color = RoseText)
                            Text(log.detail, style = MaterialTheme.typography.bodySmall, color = RoseMuted)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddMacro) {
        AddMacroDialog(
            onDismiss = { showAddMacro = false },
            onConfirm = { label, x, y, interval ->
                onAddMacro(label, x, y, interval)
                showAddMacro = false
            }
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (granted) CrimsonBorderSubtle else CrimsonBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) StatusOk else CrimsonNeon,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = RoseText)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = RoseMuted)
            }
            Spacer(Modifier.width(8.dp))
            if (granted && buttonLabel == "Active") {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = StatusOk,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                OutlinedButton(
                    onClick = onClick,
                    border = BorderStroke(1.dp, if (granted) CrimsonBorder else CrimsonNeon),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(buttonLabel, style = MaterialTheme.typography.labelSmall, color = if (granted) RoseText else CrimsonGlow)
                }
            }
        }
    }
}

@Composable
private fun AddMacroDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Float, Float, Long) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var x by remember { mutableFloatStateOf(0.5f) }
    var y by remember { mutableFloatStateOf(0.7f) }
    var interval by remember { mutableFloatStateOf(350f) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CrimsonNeon,
        unfocusedBorderColor = CrimsonBorder,
        focusedTextColor = RoseText,
        unfocusedTextColor = RoseText,
        cursorColor = CrimsonNeon
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("New Tap Macro", style = MaterialTheme.typography.titleLarge, color = CrimsonGlow) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Macro Label") },
                    placeholder = { Text("Combo Trigger") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Horizontal X: ${(x * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = RoseText)
                Slider(
                    value = x,
                    onValueChange = { x = it },
                    valueRange = 0.05f..0.95f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonNeon, activeTrackColor = CrimsonNeon)
                )
                Text("Vertical Y: ${(y * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = RoseText)
                Slider(
                    value = y,
                    onValueChange = { y = it },
                    valueRange = 0.05f..0.95f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonNeon, activeTrackColor = CrimsonNeon)
                )
                Text("Delay: ${interval.toInt()} ms", style = MaterialTheme.typography.bodySmall, color = RoseText)
                Slider(
                    value = interval,
                    onValueChange = { interval = it },
                    valueRange = 100f..2000f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonNeon, activeTrackColor = CrimsonNeon)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(label, x, y, interval.toLong()) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonNeon, contentColor = VoidBlack)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = RoseMuted) }
        }
    )
}
