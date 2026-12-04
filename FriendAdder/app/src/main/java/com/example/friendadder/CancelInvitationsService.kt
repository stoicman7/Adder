package com.example.friendadder

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class CancelInvitationsService : AccessibilityService() {
    companion object { const val ACTION_CONTROL = "com.example.friendadder.CONTROL" }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var busy = false
    private var emptyScrolls = 0
    private var lastActionAt = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            running = intent?.getBooleanExtra("running", false) == true
            handler.removeCallbacks(scan)
            if (running) { emptyScrolls = 0; handler.post(scan) }
            else busy = false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_CONTROL)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, filter)
        running = getSharedPreferences("cancel_settings", MODE_PRIVATE).getBoolean("running", false)
        if (running) handler.post(scan)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (running && !busy) {
            handler.removeCallbacks(scan)
            handler.postDelayed(scan, 500)
        }
    }

    private val scan = object : Runnable {
        override fun run() {
            if (!running) return
            val root = rootInActiveWindow
            if (root == null || root.packageName?.toString() != "com.facebook.katana") {
                handler.postDelayed(this, 1500)
                return
            }
            val sentPage = containsAny(root, listOf("Invitations envoyées", "Invitations envoyees", "Sent invitations"))
            if (!sentPage) {
                handler.postDelayed(this, 2000)
                return
            }
            val target = findExactLabel(root)
            if (target != null && System.currentTimeMillis() - lastActionAt >= 1800) {
                busy = true
                if (clickNodeOrClickableParent(target)) {
                    lastActionAt = System.currentTimeMillis()
                    emptyScrolls = 0
                    handler.postDelayed({ busy = false; handler.post(this) }, 1800)
                    return
                }
                busy = false
            }
            if (target == null) {
                if (emptyScrolls >= 5) {
                    running = false
                    getSharedPreferences("cancel_settings", MODE_PRIVATE).edit().putBoolean("running", false).apply()
                    return
                }
                scrollScrollable(root)
                emptyScrolls++
                handler.postDelayed(this, 1300)
                return
            }
            handler.postDelayed(this, 1200)
        }
    }

    private fun containsAny(node: AccessibilityNodeInfo, labels: List<String>): Boolean {
        val value = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
        if (labels.any { value.contains(it, ignoreCase = true) }) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = containsAny(child, labels)
            child.recycle()
            if (found) return true
        }
        return false
    }

    private fun findExactLabel(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val text = node.text?.toString()?.trim()
        val description = node.contentDescription?.toString()?.trim()
        if (text == "Annuler l’invitation" || text == "Annuler l'invitation" ||
            description == "Annuler l’invitation" || description == "Annuler l'invitation") {
            return AccessibilityNodeInfo.obtain(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findExactLabel(child)
            child.recycle()
            if (found != null) return found
        }
        return null
    }

    private fun clickNodeOrClickableParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(node)
        repeat(6) {
            val candidate = current ?: return false
            if (candidate.isClickable && candidate.isEnabled &&
                candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                candidate.recycle()
                return true
            }
            val parent = candidate.parent
            candidate.recycle()
            current = parent
        }
        return false
    }

    private fun scrollScrollable(node: AccessibilityNodeInfo): Boolean {
        if (node.isScrollable && node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val scrolled = scrollScrollable(child)
            child.recycle()
            if (scrolled) return true
        }
        return false
    }

    override fun onInterrupt() {
        running = false
        handler.removeCallbacks(scan)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}