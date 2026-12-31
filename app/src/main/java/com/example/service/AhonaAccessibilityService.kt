package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingMessageTask(
    val appLabel: String,
    val targetPackages: Set<String>,
    val contactName: String,
    val messageText: String,
    val expiresAtMs: Long = System.currentTimeMillis() + 20_000L,
    var searchOpened: Boolean = false,
    var searchTyped: Boolean = false,
    var contactClicked: Boolean = false,
    var messageTyped: Boolean = false,
    var lastActionMs: Long = 0L
)

class AhonaAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingTask: PendingMessageTask? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            val task = pendingTask ?: return
            if (System.currentTimeMillis() > task.expiresAtMs) {
                _autoMessageStatus.value = "${task.appLabel} auto-send timed out. Please confirm manually."
                pendingTask = null
                return
            }
            processPendingTask(task)
            if (pendingTask != null) {
                handler.postDelayed(this, 450L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            _activePackage.value = pkg
        }
        val task = pendingTask ?: return
        if (pkg in task.targetPackages) {
            processPendingTask(task)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        pendingTask = null
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
    }

    fun queueAutoMessage(
        appLabel: String,
        targetPackages: Set<String>,
        contactName: String,
        messageText: String
    ) {
        handler.post {
            handler.removeCallbacks(tickRunnable)
            pendingTask = PendingMessageTask(
                appLabel = appLabel,
                targetPackages = targetPackages,
                contactName = contactName.trim(),
                messageText = messageText.trim()
            )
            _autoMessageStatus.value = "Queued $appLabel auto-send…"
            handler.postDelayed(tickRunnable, 650L)
        }
    }

    fun cancelPendingAutoMessage() {
        handler.post {
            handler.removeCallbacks(tickRunnable)
            pendingTask = null
            _autoMessageStatus.value = ""
        }
    }

    private fun processPendingTask(task: PendingMessageTask) {
        val now = System.currentTimeMillis()
        if (now > task.expiresAtMs) {
            _autoMessageStatus.value = "${task.appLabel} auto-send timed out."
            pendingTask = null
            return
        }
        if (now - task.lastActionMs < 350L) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg !in task.targetPackages) return

        val isWhatsApp = activePkg.startsWith("com.whatsapp")
        val isTelegram = activePkg.startsWith("org.telegram")

        // Step 1: If we need to find a contact by name and haven't clicked them yet
        if (task.contactName.isNotBlank() && !task.contactClicked) {
            val composerNode = findMessageComposer(root, isWhatsApp, isTelegram)
            // Only skip contact search if we are already inside a matching chat or no search UI is needed
            val alreadyInTargetChat = composerNode != null && nodeTreeContainsText(root, task.contactName)
            if (alreadyInTargetChat) {
                task.contactClicked = true
            } else {
                val searchInput = findSearchEditText(root, isWhatsApp, isTelegram)
                if (searchInput == null && !task.searchOpened) {
                    val searchBtn = findSearchButton(root, isWhatsApp, isTelegram)
                    if (searchBtn != null && performClickOnSelfOrParent(searchBtn)) {
                        task.searchOpened = true
                        task.lastActionMs = now
                        _autoMessageStatus.value = "Searching ${task.contactName} on ${task.appLabel}…"
                        return
                    }
                }
                if (searchInput != null && !task.searchTyped) {
                    if (setTextOnNode(searchInput, task.contactName)) {
                        task.searchTyped = true
                        task.lastActionMs = now
                        _autoMessageStatus.value = "Typed contact '${task.contactName}'…"
                        return
                    }
                }
                if (task.searchTyped) {
                    val contactRow = findClickableContactMatch(root, task.contactName)
                    if (contactRow != null && performClickOnSelfOrParent(contactRow)) {
                        task.contactClicked = true
                        task.lastActionMs = now + 200L
                        _autoMessageStatus.value = "Opening chat with ${task.contactName}…"
                        return
                    }
                }
                return
            }
        }

        // Step 2: Locate message EditText and type using ACTION_SET_TEXT
        val composer = findMessageComposer(root, isWhatsApp, isTelegram)
        if (composer != null && !task.messageTyped && task.messageText.isNotBlank()) {
            val existing = composer.text?.toString().orEmpty()
            if (existing.equals(task.messageText, ignoreCase = false)) {
                task.messageTyped = true
            } else if (setTextOnNode(composer, task.messageText)) {
                task.messageTyped = true
                task.lastActionMs = now
                _autoMessageStatus.value = "Typed message into ${task.appLabel}…"
                return
            }
        }

        // Step 3: Tap Send button once message is typed
        if (task.messageTyped || (composer != null && composer.text?.toString()?.isNotBlank() == true && task.messageText.isBlank())) {
            val sendBtn = findSendButton(root, isWhatsApp, isTelegram)
            if (sendBtn != null && sendBtn.isEnabled && performClickOnSelfOrParent(sendBtn)) {
                val targetLabel = task.contactName.ifBlank { task.appLabel }
                _autoMessageStatus.value = "Message sent to $targetLabel!"
                handler.removeCallbacks(tickRunnable)
                pendingTask = null
            }
        }
    }

    private fun findSearchButton(
        root: AccessibilityNodeInfo,
        isWhatsApp: Boolean,
        isTelegram: Boolean
    ): AccessibilityNodeInfo? {
        val ids = buildList {
            if (isWhatsApp) {
                add("com.whatsapp:id/menuitem_search")
                add("com.whatsapp.w4b:id/menuitem_search")
                add("com.whatsapp:id/search_icon")
            }
            if (isTelegram) {
                add("org.telegram.messenger:id/search_icon")
            }
        }
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)
            if (!found.isNullOrEmpty()) return found.first()
        }
        return findNodeRecursive(root) { node ->
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            (desc.contains("search") || desc.contains("খুঁজুন") || desc.contains("অনুসন্ধান") || desc.contains("खोजें")) &&
                (node.isClickable || node.parent?.isClickable == true)
        }
    }

    private fun findSearchEditText(
        root: AccessibilityNodeInfo,
        isWhatsApp: Boolean,
        isTelegram: Boolean
    ): AccessibilityNodeInfo? {
        val ids = buildList {
            if (isWhatsApp) {
                add("com.whatsapp:id/search_src_text")
                add("com.whatsapp:id/search_input")
                add("com.whatsapp.w4b:id/search_src_text")
            }
            if (isTelegram) {
                add("org.telegram.messenger:id/search_src_text")
            }
        }
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)
            if (!found.isNullOrEmpty()) return found.first()
        }
        return findNodeRecursive(root) { node ->
            if (!isEditText(node)) return@findNodeRecursive false
            val hint = node.hintText?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val resId = node.viewIdResourceName?.lowercase().orEmpty()
            hint.contains("search") || desc.contains("search") || resId.contains("search")
        }
    }

    private fun findMessageComposer(
        root: AccessibilityNodeInfo,
        isWhatsApp: Boolean,
        isTelegram: Boolean
    ): AccessibilityNodeInfo? {
        val ids = buildList {
            if (isWhatsApp) {
                add("com.whatsapp:id/entry")
                add("com.whatsapp.w4b:id/entry")
            }
            if (isTelegram) {
                add("org.telegram.messenger:id/chat_text_view")
                add("org.telegram.plus:id/chat_text_view")
            }
        }
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)
            if (!found.isNullOrEmpty()) return found.first()
        }
        return findNodeRecursive(root) { node ->
            if (!isEditText(node)) return@findNodeRecursive false
            val resId = node.viewIdResourceName?.lowercase().orEmpty()
            val hint = node.hintText?.toString()?.lowercase().orEmpty()
            !resId.contains("search") && !hint.contains("search")
        }
    }

    private fun findSendButton(
        root: AccessibilityNodeInfo,
        isWhatsApp: Boolean,
        isTelegram: Boolean
    ): AccessibilityNodeInfo? {
        val ids = buildList {
            if (isWhatsApp) {
                add("com.whatsapp:id/send")
                add("com.whatsapp.w4b:id/send")
            }
            if (isTelegram) {
                add("org.telegram.messenger:id/chat_send_button")
                add("org.telegram.plus:id/chat_send_button")
            }
        }
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)
            if (!found.isNullOrEmpty()) return found.first()
        }
        return findNodeRecursive(root) { node ->
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val matchesSend = desc == "send" ||
                desc.contains("send message") ||
                desc.contains("পাঠান") ||
                desc.contains("भेजें")
            matchesSend && (node.isClickable || node.parent?.isClickable == true)
        }
    }

    private fun findClickableContactMatch(
        root: AccessibilityNodeInfo,
        contactName: String
    ): AccessibilityNodeInfo? {
        val target = contactName.trim().lowercase()
        return findNodeRecursive(root) { node ->
            if (isEditText(node)) return@findNodeRecursive false
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val matches = text.contains(target) && text.length <= target.length + 40
            matches && hasClickableAncestor(node)
        }
    }

    private fun nodeTreeContainsText(root: AccessibilityNodeInfo, needle: String): Boolean {
        val target = needle.trim().lowercase()
        return findNodeRecursive(root) { node ->
            if (isEditText(node)) return@findNodeRecursive false
            val text = node.text?.toString()?.lowercase().orEmpty()
            text.contains(target)
        } != null
    }

    private fun isEditText(node: AccessibilityNodeInfo): Boolean {
        val cls = node.className?.toString().orEmpty()
        return cls.contains("EditText", ignoreCase = true) || node.isEditable
    }

    private fun setTextOnNode(node: AccessibilityNodeInfo, text: String): Boolean {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun hasClickableAncestor(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable) return true
            cur = cur.parent
            depth++
        }
        return false
    }

    private fun performClickOnSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable) {
                return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cur = cur.parent
            depth++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun findNodeRecursive(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val match = findNodeRecursive(node.getChild(i), predicate)
            if (match != null) return match
        }
        return null
    }

    fun captureScreenText(maxChars: Int = 1400): String {
        val root = rootInActiveWindow ?: return ""
        val builder = StringBuilder()
        collectNodeText(root, builder, maxChars)
        return builder.toString().trim()
    }

    private fun collectNodeText(
        node: AccessibilityNodeInfo?,
        out: StringBuilder,
        maxChars: Int
    ) {
        if (node == null || out.length >= maxChars) return
        val text = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        if (!text.isNullOrEmpty()) {
            out.append(text).append('\n')
        } else if (!desc.isNullOrEmpty()) {
            out.append('[').append(desc).append("]\n")
        }
        for (i in 0 until node.childCount) {
            collectNodeText(node.getChild(i), out, maxChars)
            if (out.length >= maxChars) return
        }
    }

    fun performNormalizedTap(xPercent: Float, yPercent: Float, onResult: (Boolean) -> Unit = {}) {
        val dm: DisplayMetrics = resources.displayMetrics
        val x = (xPercent.coerceIn(0.05f, 0.95f) * dm.widthPixels)
        val y = (yPercent.coerceIn(0.05f, 0.95f) * dm.heightPixels)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    onResult(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    onResult(false)
                }
            },
            null
        )
    }

    companion object {
        @Volatile
        private var instance: AhonaAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackage = MutableStateFlow("")
        val activePackage: StateFlow<String> = _activePackage.asStateFlow()

        private val _autoMessageStatus = MutableStateFlow("")
        val autoMessageStatus: StateFlow<String> = _autoMessageStatus.asStateFlow()

        fun getActive(): AhonaAccessibilityService? = instance
    }
}
