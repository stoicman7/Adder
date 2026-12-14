package com.example.cancelinvitations

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class CancelInvitationAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: CancelInvitationAccessibilityService? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false
    private var clickCount = 0
    private var consecutiveEmptyScrolls = 0
    private val maxEmptyScrolls = 6

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var btnStartStop: Button? = null
    private var tvCount: TextView? = null

    private val loopRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            performStep()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Driven by loopRunnable when user taps Start on the floating overlay.
    }

    override fun onInterrupt() {
        stopAutomation("Service interrupted")
    }

    override fun onDestroy() {
        stopAutomation(null)
        removeOverlay()
        instance = null
        super.onDestroy()
    }

    fun toggleOverlay() {
        if (overlayView == null) {
            showOverlay()
        } else {
            stopAutomation(null)
            removeOverlay()
        }
    }

    private fun showOverlay() {
        if (overlayView != null) return
        val wm = windowManager ?: return

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_controls, null)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 220
        }

        btnStartStop = view.findViewById(R.id.btnOverlayStartStop)
        tvCount = view.findViewById(R.id.tvOverlayCount)
        val btnClose = view.findViewById<Button>(R.id.btnOverlayClose)
        val dragHandle = view.findViewById<View>(R.id.tvDragHandle)

        btnStartStop?.setOnClickListener {
            if (isRunning) {
                stopAutomation("Paused")
            } else {
                startAutomation()
            }
        }

        btnClose.setOnClickListener {
            stopAutomation(null)
            removeOverlay()
        }

        dragHandle.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        wm.updateViewLayout(view, params)
                        return true
                    }
                }
                return false
            }
        })

        wm.addView(view, params)
        overlayView = view
        updateOverlayUi()
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        btnStartStop = null
        tvCount = null
    }

    private fun startAutomation() {
        isRunning = true
        clickCount = 0
        consecutiveEmptyScrolls = 0
        updateOverlayUi()
        handler.removeCallbacks(loopRunnable)
        handler.post(loopRunnable)
    }

    private fun stopAutomation(message: String?) {
        isRunning = false
        handler.removeCallbacks(loopRunnable)
        updateOverlayUi()
        if (!message.isNullOrBlank()) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateOverlayUi() {
        btnStartStop?.text = if (isRunning) "Pause" else "Start"
        tvCount?.text = clickCount.toString()
    }

    private fun performStep() {
        if (!isRunning) return

        val maxClicks = Prefs.getMaxClicks(this)
        if (maxClicks in 1..clickCount) {
            stopAutomation("Reached max clicks ($maxClicks)")
            return
        }

        val root = rootInActiveWindow
        if (root == null) {
            scheduleNext(Prefs.getClickDelayMs(this))
            return
        }

        val targetNormalized = normalizeText(Prefs.getTargetText(this))
        val targetNode = findMatchingNode(root, targetNormalized)

        if (targetNode != null) {
            consecutiveEmptyScrolls = 0
            val clicked = clickNodeOrParent(targetNode)
            if (clicked) {
                clickCount++
                updateOverlayUi()
                scheduleNext(Prefs.getClickDelayMs(this))
            } else {
                tapNodeBounds(targetNode) {
                    clickCount++
                    updateOverlayUi()
                    scheduleNext(Prefs.getClickDelayMs(this))
                }
            }
        } else {
            consecutiveEmptyScrolls++
            if (consecutiveEmptyScrolls > maxEmptyScrolls) {
                stopAutomation("Done: no more matching buttons found")
                return
            }
            scrollDown(root) {
                scheduleNext(Prefs.getClickDelayMs(this) + 400L)
            }
        }
    }

    private fun scheduleNext(delayMs: Long) {
        if (isRunning) {
            handler.postDelayed(loopRunnable, delayMs)
        }
    }

    private fun normalizeText(raw: CharSequence?): String {
        if (raw == null) return ""
        return raw.toString()
            .replace("’", "'")
            .replace("‘", "'")
            .trim()
            .lowercase()
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo?, targetNormalized: String): AccessibilityNodeInfo? {
        if (node == null) return null

        val nodeText = normalizeText(node.text)
        val nodeDesc = normalizeText(node.contentDescription)

        if (nodeText == targetNormalized || nodeDesc == targetNormalized) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val screenHeight = resources.displayMetrics.heightPixels
            if (rect.top >= 0 && rect.bottom <= screenHeight && rect.width() > 0 && rect.height() > 0) {
                return node
            }
        }

        for (i in 0 until node.childCount) {
            val match = findMatchingNode(node.getChild(i), targetNormalized)
            if (match != null) return match
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth <= 4) {
            if (current.isClickable && current.isEnabled) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
            depth++
        }
        return false
    }

    private fun tapNodeBounds(node: AccessibilityNodeInfo, onDone: () -> Unit) {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val x = rect.exactCenterX()
        val y = rect.exactCenterY()

        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                onDone()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                scheduleNext(Prefs.getClickDelayMs(this@CancelInvitationAccessibilityService))
            }
        }, null)

        if (!dispatched) {
            scheduleNext(Prefs.getClickDelayMs(this))
        }
    }

    private fun scrollDown(root: AccessibilityNodeInfo, onDone: () -> Unit) {
        val scrollable = findScrollableNode(root)
        if (scrollable != null && scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
            onDone()
            return
        }

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val startY = metrics.heightPixels * 0.75f
        val endY = metrics.heightPixels * 0.25f

        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 400L))
            .build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                onDone()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                onDone()
            }
        }, null)

        if (!dispatched) {
            onDone()
        }
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }
}
