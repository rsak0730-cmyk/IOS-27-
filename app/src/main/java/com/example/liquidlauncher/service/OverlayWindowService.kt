package com.example.liquidlauncher.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.ui.components.ControlCenterOverlay
import com.example.liquidlauncher.ui.components.LiquidGlassVolumeHUD
import com.example.liquidlauncher.ui.components.SplitDynamicIslandPill
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OverlayWindowService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private var pillView: ComposeView? = null
    private var controlCenterView: ComposeView? = null
    private var volumeHudView: ComposeView? = null

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var isIslandExpanded by mutableStateOf(false)

    companion object {
        const val CHANNEL_ID = "liquid_overlay_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TOGGLE_CC = "com.example.liquidlauncher.ACTION_TOGGLE_CC"
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundServiceNotification()

        setupDynamicIslandWindow()
        setupControlCenterWindow()
        setupVolumeHudWindow()

        // Sync WindowManager touch flags reactively whenever Control Center opens/closes
        serviceScope.launch {
            LiquidSystemState.controlCenterVisible.collect { show ->
                updateControlCenterWindowFlags(show)
            }
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE_CC) {
            LiquidSystemState.setControlCenterOpen(!LiquidSystemState.controlCenterVisible.value)
        }
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dynamic Island & Control Center",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the iOS 27 Liquid Glass overlay active"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("iOS 27 Liquid Overlay Active")
            .setContentText("Dynamic Island & Control Center running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun setupDynamicIslandWindow() {
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 12
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        pillView = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                SplitDynamicIslandPill(
                    isExpanded = isIslandExpanded,
                    onToggleExpand = { isIslandExpanded = !isIslandExpanded },
                    onSwipeDownForControlCenter = { LiquidSystemState.setControlCenterOpen(true) }
                )
            }
        }

        windowManager.addView(pillView, layoutParams)
    }

    private fun setupControlCenterWindow() {
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        controlCenterView = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                val isVisible by LiquidSystemState.controlCenterVisible.collectAsState()
                ControlCenterOverlay(
                    isVisible = isVisible,
                    onDismiss = { LiquidSystemState.setControlCenterOpen(false) }
                )
            }
        }

        windowManager.addView(controlCenterView, layoutParams)
    }

    private fun setupVolumeHudWindow() {
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        volumeHudView = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                LiquidGlassVolumeHUD()
            }
        }

        windowManager.addView(volumeHudView, layoutParams)
    }

    private fun updateControlCenterWindowFlags(show: Boolean) {
        val view = controlCenterView ?: return
        val params = view.layoutParams as WindowManager.LayoutParams

        if (show) {
            params.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.blurBehindRadius = 90
            }
        } else {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.blurBehindRadius = 0
            }
        }
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun attachLifecycleOwners(view: ComposeView) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)

        pillView?.let { runCatching { windowManager.removeView(it) } }
        controlCenterView?.let { runCatching { windowManager.removeView(it) } }
        volumeHudView?.let { runCatching { windowManager.removeView(it) } }
        store.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
