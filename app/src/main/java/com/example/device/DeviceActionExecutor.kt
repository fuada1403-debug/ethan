package com.example.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.net.URLEncoder

data class ActionExecutionResult(
    val success: Boolean,
    val title: String,
    val detail: String
)

class DeviceActionExecutor(private val context: Context) {

    private val knownPackages = listOf(
        "telegram" to listOf("org.telegram.messenger", "org.telegram.plus"),
        "টেলিগ্রাম" to listOf("org.telegram.messenger", "org.telegram.plus"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "হোয়াটসঅ্যাপ" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube"),
        "ইউটিউব" to listOf("com.google.android.youtube"),
        "chrome" to listOf("com.android.chrome"),
        "browser" to listOf("com.android.chrome"),
        "instagram" to listOf("com.instagram.android"),
        "spotify" to listOf("com.spotify.music"),
        "discord" to listOf("com.discord"),
        "maps" to listOf("com.google.android.apps.maps"),
        "facebook" to listOf("com.facebook.katana"),
        "twitter" to listOf("com.twitter.android"),
        "github" to listOf("com.github.android")
    )

    fun launchAppByName(rawQuery: String): ActionExecutionResult {
        val query = rawQuery.trim().lowercase()
        if (query.isBlank()) {
            return ActionExecutionResult(false, "Launch App", "No app name specified.")
        }

        // System intent shortcuts
        when {
            "camera" in query || "ক্যামেরা" in query -> return openCamera()
            "settings" in query || "সেটিংস" in query -> return openDeviceSettings()
            "alarm" in query || "clock" in query -> return safeStart(
                Intent(AlarmClock.ACTION_SHOW_ALARMS),
                "Open Clock",
                "Opened clock alarms."
            )
            "dialer" in query || "phone" in query || "কল" in query -> return callNumber("")
            "sms" in query || "message" in query || "মেসেজ" in query -> return composeSms("", "")
        }

        val pm = context.packageManager
        // 1. Check well-known packages
        val candidatePkgs = knownPackages
            .firstOrNull { (key, _) -> query.contains(key) }
            ?.second
            .orEmpty()
        for (pkg in candidatePkgs) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                return safeStart(intent, "Launch ${rawQuery.trim()}", "Launched $pkg")
            }
        }

        // 2. Match against launcher-visible apps (Play-compliant via <queries> MAIN/LAUNCHER)
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val match = resolved.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(query) || info.activityInfo.packageName.lowercase().contains(query)
        }
        if (match != null) {
            val pkg = match.activityInfo.packageName
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                return safeStart(intent, "Launch ${match.loadLabel(pm)}", "Opened $pkg")
            }
        }

        return ActionExecutionResult(
            false,
            "Launch ${rawQuery.trim()}",
            "App '${rawQuery.trim()}' is not installed on this device."
        )
    }

    fun openCamera(): ActionExecutionResult =
        safeStart(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            "Open Camera",
            "Camera launched."
        )

    fun openDeviceSettings(): ActionExecutionResult =
        safeStart(
            Intent(Settings.ACTION_SETTINGS),
            "System Settings",
            "Opened Android Settings."
        )

    fun playYouTube(query: String): ActionExecutionResult {
        val clean = query.trim()
        val encoded = URLEncoder.encode(clean.ifBlank { "lofi anime beats" }, "UTF-8")
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
        appIntent.setPackage("com.google.android.youtube")
        val result = safeStart(appIntent, "YouTube", "Searching YouTube for \"$clean\"")
        if (result.success) return result
        return safeStart(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")),
            "YouTube",
            "Opened YouTube search in browser."
        )
    }

    fun callNumber(rawNumber: String): ActionExecutionResult {
        val cleaned = rawNumber.filter { it.isDigit() || it == '+' }
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (cleaned.isNotBlank() && hasCallPerm) {
            return safeStart(
                Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleaned")),
                "Call $cleaned",
                "Initiated call."
            )
        }
        val uri = if (cleaned.isNotBlank()) Uri.parse("tel:$cleaned") else Uri.parse("tel:")
        return safeStart(
            Intent(Intent.ACTION_DIAL, uri),
            "Dialer",
            if (cleaned.isNotBlank()) "Ready to call $cleaned" else "Opened phone dialer."
        )
    }

    fun composeSms(number: String, body: String): ActionExecutionResult {
        val cleaned = number.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
        }
        return safeStart(intent, "SMS Draft", "Prepared SMS${if (cleaned.isNotBlank()) " to $cleaned" else ""}.")
    }

    fun openWhatsAppMessage(target: String, body: String): ActionExecutionResult {
        val cleanTarget = target.trim()
        val cleanBody = body.trim()
        val digits = cleanTarget.filter { it.isDigit() }
        val looksLikePhone = digits.length >= 6 && cleanTarget.all { it.isDigit() || it in "+- ()" }
        val accessibility = com.example.service.AhonaAccessibilityService.getActive()

        if (accessibility != null && cleanBody.isNotBlank()) {
            accessibility.queueAutoMessage(
                appLabel = "WhatsApp",
                targetPackages = setOf("com.whatsapp", "com.whatsapp.w4b"),
                contactName = if (looksLikePhone) "" else cleanTarget,
                messageText = cleanBody
            )
        }

        if (cleanTarget.isNotBlank() && !looksLikePhone) {
            val launched = launchAppByName("whatsapp")
            if (launched.success) {
                return ActionExecutionResult(
                    true,
                    "WhatsApp Auto-Send",
                    if (accessibility != null) {
                        "Auto-messaging '$cleanTarget' on WhatsApp…"
                    } else {
                        "Opened WhatsApp. Enable Ahona Accessibility Hook to auto-type & send."
                    }
                )
            }
        }

        val encodedText = URLEncoder.encode(cleanBody, "UTF-8")
        val url = if (looksLikePhone) {
            "https://api.whatsapp.com/send?phone=$digits&text=$encodedText"
        } else {
            "https://api.whatsapp.com/send?text=$encodedText"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.whatsapp")
        }
        val firstTry = safeStart(
            intent,
            "WhatsApp",
            if (accessibility != null && cleanBody.isNotBlank()) "Opening WhatsApp to auto-send message…"
            else "Opening WhatsApp chat draft."
        )
        if (firstTry.success) return firstTry
        return safeStart(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            "WhatsApp",
            "Opened WhatsApp link in browser."
        )
    }

    fun openTelegramMessage(body: String, target: String = ""): ActionExecutionResult {
        val cleanTarget = target.trim().removePrefix("@")
        val cleanBody = body.trim()
        val accessibility = com.example.service.AhonaAccessibilityService.getActive()

        if (accessibility != null && cleanBody.isNotBlank()) {
            accessibility.queueAutoMessage(
                appLabel = "Telegram",
                targetPackages = setOf("org.telegram.messenger", "org.telegram.plus"),
                contactName = cleanTarget,
                messageText = cleanBody
            )
        }

        if (cleanTarget.isNotBlank()) {
            val directIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://t.me/$cleanTarget")
            ).apply {
                setPackage("org.telegram.messenger")
            }
            val directTry = safeStart(
                directIntent,
                "Telegram Auto-Send",
                if (accessibility != null) "Auto-messaging @$cleanTarget on Telegram…"
                else "Opened chat with @$cleanTarget."
            )
            if (directTry.success) return directTry
            val launchTry = launchAppByName("telegram")
            if (launchTry.success) {
                return ActionExecutionResult(
                    true,
                    "Telegram Auto-Send",
                    if (accessibility != null) "Searching '$cleanTarget' on Telegram to send…"
                    else "Opened Telegram. Enable Accessibility Hook to auto-type & send."
                )
            }
        }

        val encodedText = URLEncoder.encode(cleanBody, "UTF-8")
        val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse("tg://msg?text=$encodedText"))
        val firstTry = safeStart(tgIntent, "Telegram", "Opened Telegram message composer.")
        if (firstTry.success) return firstTry
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanBody)
            setPackage("org.telegram.messenger")
        }
        val secondTry = safeStart(shareIntent, "Telegram", "Shared draft to Telegram.")
        if (secondTry.success) return secondTry
        return launchAppByName("telegram")
    }

    fun openOverlayPermissionSettings(): ActionExecutionResult =
        safeStart(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ),
            "Overlay Permission",
            "Opened Display over other apps settings."
        )

    fun openAccessibilitySettings(): ActionExecutionResult =
        safeStart(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            "Accessibility Settings",
            "Opened Accessibility Settings to enable Ahona Automation Hook."
        )

    fun openAppDetailsSettings(): ActionExecutionResult =
        safeStart(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ),
            "App Info",
            "Opened Ahona permission details."
        )

    private fun safeStart(intent: Intent, title: String, okDetail: String): ActionExecutionResult =
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ActionExecutionResult(true, title, okDetail)
        }.getOrElse { err ->
            ActionExecutionResult(false, title, err.localizedMessage ?: "No app available to handle action.")
        }
}
