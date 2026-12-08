package com.example.liquidlauncher

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.liquidlauncher.ai.LocalSiriBrainRouter
import com.example.liquidlauncher.ai.OGVoiceAssistantEngine
import com.example.liquidlauncher.service.LiquidAccessibilityService
import com.example.liquidlauncher.service.LiquidNotificationService
import com.example.liquidlauncher.service.OverlayWindowService
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.system.PrivilegedSystemController
import com.example.liquidlauncher.ui.AppItem
import com.example.liquidlauncher.ui.PagedHomeLauncher
import com.example.liquidlauncher.ui.components.NotificationCenterOverlay
import com.example.liquidlauncher.ui.components.PowerOffSliderOverlay
import com.example.liquidlauncher.ui.components.SearchOrAskOverlay
import com.example.liquidlauncher.ui.components.SiriAIOverlay
import com.example.liquidlauncher.ui.components.liquidGlass
import com.example.liquidlauncher.ui.physics.IconThemeMode
import com.example.liquidlauncher.ui.physics.LiquidIconProcessor
import com.example.liquidlauncher.utils.WallpaperLightingBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            LiquidOSRootShell()
        }
    }
}

@Composable
fun LiquidOSRootShell() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var iconThemeMode by remember { mutableStateOf(IconThemeMode.STANDARD) }
    var setupComplete by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var siriVisible by remember { mutableStateOf(false) }
    var siriInitialPrompt by remember { mutableStateOf("") }

    val notifCenterOpen by LiquidSystemState.notificationCenterVisible.collectAsState()
    val searchOpen by LiquidSystemState.searchOrAskVisible.collectAsState()
    val powerOffOpen by LiquidSystemState.powerOffOverlayVisible.collectAsState()

    LaunchedEffect(setupComplete, iconThemeMode) {
        if (setupComplete) {
            val serviceIntent = Intent(context, OverlayWindowService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            WallpaperLightingBridge.syncWallpaperLighting(context)
            apps = loadLauncherApps(context, iconThemeMode)

            // Initialize local OG state & TTS without keeping the mic permanently ON
            LocalSiriBrainRouter.refreshInstallationState(context)
            if (LocalSiriBrainRouter.isModelInstalled.value) {
                LocalSiriBrainRouter.initializeEngine(context)
            }
            OGVoiceAssistantEngine.initTts(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            OGVoiceAssistantEngine.stopAll()
        }
    }

    if (!setupComplete) {
        LiquidGlassOnboardingScreen(
            onSetupFinished = { setupComplete = true }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            PagedHomeLauncher(
                allApps = apps,
                onThemeModeChanged = { iconThemeMode = it },
                onInvokeSiriAI = {
                    LiquidSystemState.setNotificationCenterOpen(false)
                    LiquidSystemState.setControlCenterOpen(false)
                    siriInitialPrompt = ""
                    siriVisible = true
                }
            )

            NotificationCenterOverlay(
                isVisible = notifCenterOpen,
                onDismiss = { LiquidSystemState.setNotificationCenterOpen(false) }
            )

            SearchOrAskOverlay(
                isVisible = searchOpen,
                allApps = apps,
                onLaunchApp = { app ->
                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(this)
                    }
                },
                onAskSiri = { query ->
                    siriInitialPrompt = query
                    siriVisible = true
                },
                onDismiss = { LiquidSystemState.setSearchOrAskOpen(false) }
            )

            SiriAIOverlay(
                visible = siriVisible,
                initialPrompt = siriInitialPrompt,
                onDismiss = {
                    OGVoiceAssistantEngine.stopListening()
                    siriVisible = false
                    siriInitialPrompt = ""
                }
            )

            PowerOffSliderOverlay(
                isVisible = powerOffOpen,
                onDismiss = { LiquidSystemState.setPowerOffOverlayOpen(false) }
            )
        }
    }
}

@Composable
private fun LiquidGlassOnboardingScreen(
    onSetupFinished: () -> Unit
) {
    val context = LocalContext.current
    var statusText by remember {
        mutableStateOf("Configure rootless iOS 27 privileges via Shizuku and set as your Default Home Launcher.")
    }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        statusText = "Default Home Launcher updated! Tap 1-Tap Shizuku Auto-Configure to finish."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14213D), Color(0xFF070A10))))
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(RoundedCornerShape(32.dp), tintAlpha = 0.24f)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "iOS 27 • OG Local OS",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = statusText,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp
            )

            // Step 1: Set as Default Home Launcher directly on first open
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val roleManager = context.getSystemService(RoleManager::class.java)
                        if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                            !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
                        ) {
                            homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                            return@OutlinedButton
                        }
                    }
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("1. Set as Default Home Launcher", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            // Step 2: 1-Tap Shizuku Auto-Configure
            Button(
                onClick = {
                    if (!PrivilegedSystemController.isShizukuReady()) {
                        runCatching { Shizuku.requestPermission(100) }
                        statusText = "Approve the Shizuku prompt, then tap Auto-Configure again."
                        return@Button
                    }

                    val pkg = context.packageName
                    val notifComponent =
                        ComponentName(pkg, LiquidNotificationService::class.java.name).flattenToString()
                    val accComponent =
                        ComponentName(pkg, LiquidAccessibilityService::class.java.name).flattenToString()

                    PrivilegedSystemController.runPrivilegedCommand(
                        """
                        appops set $pkg SYSTEM_ALERT_WINDOW allow
                        pm grant $pkg android.permission.WRITE_SETTINGS
                        pm grant $pkg android.permission.RECORD_AUDIO
                        cmd notification allow_listener $notifComponent
                        settings put secure enabled_accessibility_services $accComponent
                        settings put secure accessibility_enabled 1
                        dumpsys deviceidle whitelist +$pkg
                        cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow
                        """.trimIndent()
                    )

                    PrivilegedSystemController.setGlobalImmersiveStatusBar(true)
                    onSetupFinished()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("2. 1-Tap Shizuku Auto-Configure", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private suspend fun loadLauncherApps(
    context: Context,
    themeMode: IconThemeMode
): List<AppItem> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
    }

    infos
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { info ->
            AppItem(
                label = info.loadLabel(pm).toString(),
                packageName = info.activityInfo.packageName,
                icon = LiquidIconProcessor.renderStyledIcon(info.loadIcon(pm), themeMode, sizePx = 128)
            )
        }
        .sortedBy { it.label.lowercase() }
}
