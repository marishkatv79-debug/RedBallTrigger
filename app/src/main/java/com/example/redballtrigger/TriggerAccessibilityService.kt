package com.example.redballtrigger

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button

class TriggerAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var triggerView: View? = null
    private var isRunning = false
    private var pendingSequences = 0
    private var foregroundPackage: String? = null

    private val gamePackage = "com.FDGEntertainment.redball4.gp"

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        foregroundPackage = rootInActiveWindow?.packageName?.toString()
        createTrigger()
        updateTriggerVisibility()
    }

    private fun createTrigger() {
        if (triggerView != null) return

        val button = Button(this).apply {
            text = "RB"
            textSize = 13f
            alpha = 0.88f
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_UP && isGameOnTop()) {
                    pendingSequences = (pendingSequences + 1).coerceAtMost(3)
                    runNextSequenceIfNeeded()
                }
                true
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 18
            y = 180
        }

        try {
            windowManager?.addView(button, params)
            triggerView = button
        } catch (_: Exception) {
            triggerView = null
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        // Track app/window changes. The service config listens to all apps so
        // it can receive the launcher event when Red Ball 4 is closed.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            event.packageName?.toString()?.let { packageName ->
                foregroundPackage = packageName
                if (packageName != gamePackage) {
                    pendingSequences = 0
                    handler.removeCallbacksAndMessages(null)
                }
                updateTriggerVisibility()
            }
        }
    }

    private fun isGameOnTop(): Boolean {
        val activePackage = foregroundPackage
            ?: rootInActiveWindow?.packageName?.toString()
        return activePackage == gamePackage
    }

    private fun updateTriggerVisibility() {
        triggerView?.visibility =
            if (isGameOnTop()) View.VISIBLE else View.GONE
    }

    private fun runNextSequenceIfNeeded() {
        if (isRunning) return

        if (!isGameOnTop()) {
            pendingSequences = 0
            return
        }

        if (pendingSequences <= 0) return
        pendingSequences--
        isRunning = true

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.91f
        val y = metrics.heightPixels * 0.78f

        val tapStartTimes = longArrayOf(
            0L, 100L, 160L, 220L, 280L, 340L, 400L, 460L, 520L
        )

        val builder = GestureDescription.Builder()
        for (startTime in tapStartTimes) {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, startTime, 20L)
            builder.addStroke(stroke)
        }

        val accepted = dispatchGesture(
            builder.build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    isRunning = false
                    if (pendingSequences > 0 && isGameOnTop()) {
                        handler.postDelayed({ runNextSequenceIfNeeded() }, 80L)
                    } else if (!isGameOnTop()) {
                        pendingSequences = 0
                    }
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    isRunning = false
                    pendingSequences = 0
                }
            },
            handler
        )

        if (!accepted) {
            isRunning = false
            pendingSequences = 0
        }
    }

    override fun onInterrupt() {
        isRunning = false
        pendingSequences = 0
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        triggerView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        triggerView = null
        super.onDestroy()
    }
}
