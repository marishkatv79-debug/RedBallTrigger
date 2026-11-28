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
    private var lastTapTime = 0L
    private var tapsRemaining = 0
    private var isRunning = false
    private var isFirstJumpTap = true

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
                    val now = System.currentTimeMillis()
                    if (now - lastTapTime < 350L) {
                        if (!isRunning && isGameOnTop()) startSequence()
                        lastTapTime = 0L
                    } else {
                        lastTapTime = now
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

    private fun startSequence() {
        if (!isGameOnTop()) return
        isRunning = true
        // Unity mobile double-jump glitch: one ground jump, then eight taps in the air.
        tapsRemaining = 9
        isFirstJumpTap = true
        performNextTap()
    }

    private fun performNextTap() {
        if (tapsRemaining <= 0 || !isGameOnTop()) {
            isRunning = false
            return
        }

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.91f
        val y = metrics.heightPixels * 0.78f
        val path = Path().apply {
            moveTo(x, y)
        }
        // A short tap; Android/game frame scheduling may affect the actual timing.
        val stroke = GestureDescription.StrokeDescription(path, 0, 10L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                tapsRemaining--
                if (tapsRemaining <= 0) {
                    isRunning = false
                    return
                }

                // Give the ball time to leave the ground after the first tap.
                // The remaining eight taps are sent rapidly while it is airborne.
                val delay = if (isFirstJumpTap) 50L else 20L
                isFirstJumpTap = false
                handler.postDelayed({ performNextTap() }, delay)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                isRunning = false
            }
        }, handler)

        if (!accepted) isRunning = false
    }

    override fun onInterrupt() {
        isRunning = false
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
