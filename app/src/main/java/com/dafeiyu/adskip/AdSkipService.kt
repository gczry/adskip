package com.dafeiyu.adskip

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 开屏跳过服务：前台应用刚启动的若干秒内，寻找“跳过 / Skip”按钮并自动点击。
 */
class AdSkipService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val prefs by lazy { getSharedPreferences("adskip", Context.MODE_PRIVATE) }

    private var currentPkg: String? = null
    private var enterAt = 0L
    private var lastScanAt = 0L
    private var lastClickAt = 0L
    private var clickedThisEntry = false

    private val scanRunnable = object : Runnable {
        override fun run() {
            scan()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        log("服务已启动，等待前台应用切换")
    }

    override fun onDestroy() {
        handler.removeCallbacks(scanRunnable)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg == "android") return
        if (!prefs.getBoolean("enabled", true)) return

        val now = SystemClock.uptimeMillis()
        if (pkg != currentPkg) {
            currentPkg = pkg
            enterAt = now
            clickedThisEntry = false
        }
        if (clickedThisEntry) return

        val windowMs = prefs.getInt("window_sec", 6) * 1000L
        if (now - enterAt > windowMs) return
        if (now - lastScanAt < 120L) return

        lastScanAt = now
        handler.removeCallbacks(scanRunnable)
        handler.postDelayed(scanRunnable, 80L)
    }

    private fun scan() {
        if (clickedThisEntry) return
        if (!prefs.getBoolean("enabled", true)) return
        val pkg = currentPkg ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastClickAt < 800L) return

        val root = rootInActiveWindow ?: return
        val hit = findSkipNode(root, 0) ?: return
        if (clickNode(hit)) {
            lastClickAt = SystemClock.uptimeMillis()
            clickedThisEntry = true
            val label = (hit.text ?: hit.contentDescription ?: hit.viewIdResourceName ?: "跳过").toString()
            log("已跳过 $pkg → $label")
        }
    }

    private fun findSkipNode(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 40) return null
        if (!node.isVisibleToUser) return null
        if (isSkipNode(node)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findSkipNode(child, depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun isSkipNode(node: AccessibilityNodeInfo): Boolean {
        val text = node.text?.toString()?.trim()?.replace(" ", "") ?: ""
        val desc = node.contentDescription?.toString()?.trim()?.replace(" ", "") ?: ""
        if (matchesLabel(text) || matchesLabel(desc)) return true
        if (text.isNotEmpty()) return false

        val id = node.viewIdResourceName?.lowercase(Locale.ROOT) ?: return false
        return ID_SKIP.containsMatchIn(id) && (node.isClickable || hasClickableParent(node))
    }

    private fun matchesLabel(raw: String): Boolean {
        if (raw.isEmpty() || raw.length > 12) return false
        if (TEXT_SKIP.containsMatchIn(raw) || TEXT_SKIP_PREFIX.containsMatchIn(raw)) return true
        return SKIP_LATIN.containsMatchIn(raw.lowercase(Locale.ROOT))
    }

    private fun hasClickableParent(node: AccessibilityNodeInfo): Boolean {
        var p = node.parent
        var guard = 0
        while (p != null && guard < 10) {
            if (p.isClickable) return true
            p = p.parent
            guard++
        }
        return false
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            n = n.parent
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty) return false

        val path = Path().apply { moveTo(rect.exactCenterX(), rect.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 40L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun log(message: String) {
        val line = "${timeFormat.format(Date())}  $message"
        synchronized(logs) {
            logs.addLast(line)
            while (logs.size > 40) logs.removeFirst()
        }
    }

    companion object {
        @Volatile
        var instance: AdSkipService? = null

        private val logs = ArrayDeque<String>()

        private val TEXT_SKIP = Regex("^(跳过|跳過)(广告|廣告|开屏广告)?(\\d+[sS秒]?)?$")
        private val TEXT_SKIP_PREFIX = Regex("^\\d+[sS秒]?(跳过|跳過)$")
        private val SKIP_LATIN = Regex("^skip(ad)?(in)?\\d*s?$")
        private val ID_SKIP = Regex("skip|splash_skip|ad_skip")

        fun recentLogs(): List<String> = synchronized(logs) { logs.toList() }

        fun clearLogs() = synchronized(logs) { logs.clear() }
    }
}
