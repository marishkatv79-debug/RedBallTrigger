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
    private var pendingTaps = 0

    private val gamePackage = "com.FDGEntertainment.redball4.gp"

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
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
                if (event.action == MotionEvent.ACTION_UP) {
                    if (isGameOnTop()) {
                        // One RB press queues two quick taps for the double-jump input.
                        pendingTaps = (pendingTaps + 2).coerceAtMost(20)
                        runNextTapIfNeeded()
                    }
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
        updateTriggerVisibility()
    }

    private fun isGameOnTop(): Boolean {
        return rootInActiveWindow?.packageName?.toString() == gamePackage
    }

    private fun updateTriggerVisibility() {
        triggerView?.visibility =
            if (isGameOnTop()) View.VISIBLE else View.GONE
    }

    private fun runNextTapIfNeeded() {
        if (isRunning || pendingTaps <= 0) return
        if (!isGameOnTop()) {
            pendingTaps = 0
            return
        }

        pendingTaps--
        isRunning = true

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.91f
        val y = metrics.heightPixels * 0.78f
        val path = Path().apply {
            moveTo(x, y)
        }
        // One short tap per queued input. The second tap follows the first; no repeating loop is scheduled.
        val stroke = GestureDescription.StrokeDescription(path, 0, 10L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                isRunning = false
                runNextTapIfNeeded()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                isRunning = false
                pendingTaps = 0
            }
        }, handler)

        if (!accepted) {
            isRunning = false
            pendingTaps = 0
        }
    }

    override fun onInterrupt() {
        isRunning = false
        pendingTaps = 0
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
