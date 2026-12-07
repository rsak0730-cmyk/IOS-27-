package com.example.liquidlauncher.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.media.AudioManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.ui.LockScreenActivity
import com.example.liquidlauncher.ui.components.VolumeHudState

class LiquidAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var topRightControlZone: View? = null
    private var topLeftNotificationZone: View? = null

    companion object {
        var activeInstance: LiquidAccessibilityService? = null
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                }
                context.startActivity(lockIntent)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        mountTopBezelGestureZones()
    }

    private fun mountTopBezelGestureZones() {
        val density = resources.displayMetrics.density
        val stripHeightPx = (24 * density).toInt()
        val stripWidthPx = (resources.displayMetrics.widthPixels * 0.36f).toInt()

        // 1. Top-Right Zone -> Control Center
        val rightParams = createTopStripParams(stripWidthPx, stripHeightPx, Gravity.TOP or Gravity.END)
        var rightStartY = 0f
        topRightControlZone = View(this).apply {
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        rightStartY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (event.rawY - rightStartY > 36f) {
                            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                            LiquidSystemState.setControlCenterOpen(true)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        windowManager.addView(topRightControlZone, rightParams)

        // 2. Top-Left Zone -> Notification Center
        val leftParams = createTopStripParams(stripWidthPx, stripHeightPx, Gravity.TOP or Gravity.START)
        var leftStartY = 0f
        topLeftNotificationZone = View(this).apply {
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        leftStartY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (event.rawY - leftStartY > 36f) {
                            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                            LiquidSystemState.setNotificationCenterOpen(true)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        windowManager.addView(topLeftNotificationZone, leftParams)
    }

    private fun createTopStripParams(width: Int, height: Int, stripGravity: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = stripGravity
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.isLongPress) {
                        LiquidSystemState.setPowerOffOverlayOpen(true)
                    } else {
                        VolumeHudState.onHardwareVolumeChanged(this, AudioManager.ADJUST_RAISE)
                    }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    VolumeHudState.onHardwareVolumeChanged(this, AudioManager.ADJUST_LOWER)
                    return true
                }
            }
        }
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            val cls = event.className?.toString() ?: return

            if (pkg == "com.android.systemui" &&
                (cls.contains("NotificationShade", ignoreCase = true) ||
                    cls.contains("StatusBar", ignoreCase = true))
            ) {
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                LiquidSystemState.setControlCenterOpen(true)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        activeInstance = null
        runCatching { unregisterReceiver(screenOffReceiver) }
        topRightControlZone?.let { runCatching { windowManager.removeView(it) } }
        topLeftNotificationZone?.let { runCatching { windowManager.removeView(it) } }
        super.onDestroy()
    }
}
