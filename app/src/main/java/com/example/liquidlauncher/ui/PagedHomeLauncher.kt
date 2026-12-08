package com.example.liquidlauncher.ui

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import android.view.View
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.ui.components.ControlCenterOverlay
import com.example.liquidlauncher.ui.components.SplitDynamicIslandPill
import com.example.liquidlauncher.ui.components.liquidGlass
import com.example.liquidlauncher.ui.physics.IOS27SquircleShape
import com.example.liquidlauncher.ui.physics.IconThemeMode
import com.example.liquidlauncher.ui.physics.opticalLiquidGlass
import com.example.liquidlauncher.ui.widgets.LiquidGlassWidgetSlot

data class AppItem(
    val label: String,
    val packageName: String,
    val icon: ImageBitmap
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagedHomeLauncher(
    allApps: List<AppItem>,
    onThemeModeChanged: (IconThemeMode) -> Unit,
    onInvokeSiriAI: () -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val configuration = LocalConfiguration.current
    val isControlCenterOpen by LiquidSystemState.controlCenterVisible.collectAsState()

    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && isDeviceCharging(context)) {
        InteractiveStandByScreen()
        return
    }

    var isJiggleMode by remember { mutableStateOf(false) }
    var isIslandExpanded by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(IconThemeMode.STANDARD) }
    val lockedPackages = remember { mutableStateListOf<String>() }
    var folderDialogApps by remember { mutableStateOf<Pair<String, List<AppItem>>?>(null) }

    val dockApps = remember(allApps) { allApps.take(4) }
    val pagedChunks = remember(allApps) { allApps.drop(4).chunked(16) }
    val totalPages = (pagedChunks.size + 1).coerceAtLeast(2)
    val pagerState = rememberPagerState(pageCount = { totalPages })

    val wallpaperBrush = Brush.radialGradient(
        colors = listOf(Color(0xFF1E3A5F), Color(0xFF111B2E), Color(0xFF070A10)),
        radius = 1800f
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperBrush)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 28f) LiquidSystemState.setSearchOrAskOpen(true)
                    if (dragAmount < -45f) onInvokeSiriAI()
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isJiggleMode) {
                    IconButton(onClick = {
                        themeMode = when (themeMode) {
                            IconThemeMode.STANDARD -> IconThemeMode.DARK_GLASS
                            IconThemeMode.DARK_GLASS -> IconThemeMode.TINTED_MONOCHROME
                            IconThemeMode.TINTED_MONOCHROME -> IconThemeMode.STANDARD
                        }
                        onThemeModeChanged(themeMode)
                    }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Cycle Glass Theme", tint = Color.White)
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                SplitDynamicIslandPill(
                    isExpanded = isIslandExpanded,
                    onToggleExpand = { isIslandExpanded = !isIslandExpanded },
                    onSwipeDownForControlCenter = { LiquidSystemState.setControlCenterOpen(true) }
                )

                if (isJiggleMode) {
                    TextButton(onClick = { isJiggleMode = false }) {
                        Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    IconButton(onClick = onInvokeSiriAI) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "OG AI", tint = Color(0xFF64D2FF))
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                if (pageIndex < pagedChunks.size) {
                    val pageApps = pagedChunks[pageIndex]
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (pageIndex == 0) {
                            item(span = { GridItemSpan(4) }, key = "top_widget_slot") {
                                LiquidGlassWidgetSlot()
                            }
                        }

                        itemsIndexed(pageApps, key = { _, app -> app.packageName }) { idx, app ->
                            JiggleAppTile(
                                app = app,
                                index = idx,
                                isJiggleMode = isJiggleMode,
                                isBiometricLocked = lockedPackages.contains(app.packageName),
                                onLongPress = { isJiggleMode = true },
                                onToggleLock = {
                                    if (lockedPackages.contains(app.packageName)) {
                                        lockedPackages.remove(app.packageName)
                                    } else {
                                        lockedPackages.add(app.packageName)
                                    }
                                },
                                onClick = {
                                    launchWithOptionalBiometric(
                                        context = context,
                                        anchorView = hostView,
                                        app = app,
                                        requireAuth = lockedPackages.contains(app.packageName)
                                    )
                                }
                            )
                        }
                    }
                } else {
                    AppLibraryPage(
                        apps = allApps,
                        onOpenFolder = { category, apps -> folderDialogApps = category to apps },
                        onLaunchApp = { app ->
                            launchWithOptionalBiometric(
                                context = context,
                                anchorView = hostView,
                                app = app,
                                requireAuth = lockedPackages.contains(app.packageName)
                            )
                        }
                    )
                }
            }

            // iOS 27 Glass "Search" Pill above Dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .liquidGlass(CircleShape, tintAlpha = 0.24f, borderWidth = 1.dp)
                        .clickable { LiquidSystemState.setSearchOrAskOpen(true) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Search",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Floating iOS 27 Clear Liquid Glass Dock
            if (dockApps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .liquidGlass(RoundedCornerShape(34.dp), tintAlpha = 0.26f)
                        .opticalLiquidGlass(refractionStrength = 0.035f)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dockApps.forEachIndexed { idx, app ->
                        JiggleAppTile(
                            app = app,
                            index = idx,
                            isJiggleMode = isJiggleMode,
                            isBiometricLocked = lockedPackages.contains(app.packageName),
                            showLabel = false,
                            onLongPress = { isJiggleMode = true },
                            onToggleLock = {},
                            onClick = {
                                launchWithOptionalBiometric(
                                    context = context,
                                    anchorView = hostView,
                                    app = app,
                                    requireAuth = lockedPackages.contains(app.packageName)
                                )
                            }
                        )
                    }
                }
            }
        }

        folderDialogApps?.let { (categoryTitle, appsInFolder) ->
            AlertDialog(
                onDismissRequest = { folderDialogApps = null },
                confirmButton = {},
                containerColor = Color(0xE6121722),
                title = { Text(categoryTitle, color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(appsInFolder, key = { it.packageName }) { app ->
                            JiggleAppTile(
                                app = app,
                                index = 0,
                                isJiggleMode = false,
                                isBiometricLocked = lockedPackages.contains(app.packageName),
                                onLongPress = {},
                                onToggleLock = {},
                                onClick = {
                                    folderDialogApps = null
                                    launchWithOptionalBiometric(
                                        context = context,
                                        anchorView = hostView,
                                        app = app,
                                        requireAuth = lockedPackages.contains(app.packageName)
                                    )
                                }
                            )
                        }
                    }
                }
            )
        }

        ControlCenterOverlay(
            isVisible = isControlCenterOpen,
            onDismiss = { LiquidSystemState.setControlCenterOpen(false) }
        )
    }
}

/**
 * Universal 3D Molded Liquid Glass Squircle Icon Casing (attaches cleanly to ANY Android app icon).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JiggleAppTile(
    app: AppItem,
    index: Int,
    isJiggleMode: Boolean,
    isBiometricLocked: Boolean,
    showLabel: Boolean = true,
    onLongPress: () -> Unit,
    onToggleLock: () -> Unit,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jiggle")
    val angle by infiniteTransition.animateFloat(
        initialValue = if (index % 2 == 0) -2.2f else 2.2f,
        targetValue = if (index % 2 == 0) 2.2f else -2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 135),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wobbleAngle"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer {
                rotationZ = if (isJiggleMode) angle else 0f
            }
            .combinedClickable(
                onClick = if (isJiggleMode) onToggleLock else onClick,
                onLongClick = onLongPress
            )
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .shadow(12.dp, IOS27SquircleShape, ambientColor = Color.Black.copy(alpha = 0.45f))
                .clip(IOS27SquircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.28f)
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.95f),
                            Color.White.copy(alpha = 0.25f),
                            Color.White.copy(alpha = 0.78f)
                        )
                    ),
                    shape = IOS27SquircleShape
                )
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(IOS27SquircleShape)
            )
            // Top-edge glossy glass reflection overlay attached over every icon
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(IOS27SquircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.30f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f)
                            )
                        )
                    )
            )
            if (isBiometricLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xE60A84FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = app.label,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLibraryPage(
    apps: List<AppItem>,
    onOpenFolder: (String, List<AppItem>) -> Unit,
    onLaunchApp: (AppItem) -> Unit
) {
    val categories = remember(apps) {
        mapOf(
            "Social & Comms" to apps.filter {
                it.packageName.contains("whatsapp") || it.packageName.contains("gram") ||
                    it.packageName.contains("discord") || it.packageName.contains("insta") ||
                    it.packageName.contains("mail") || it.packageName.contains("messag")
            },
            "Media & Entertainment" to apps.filter {
                it.packageName.contains("youtube") || it.packageName.contains("spotify") ||
                    it.packageName.contains("music") || it.packageName.contains("netflix") ||
                    it.packageName.contains("video")
            },
            "Productivity & Tools" to apps.filter {
                it.packageName.contains("docs") || it.packageName.contains("drive") ||
                    it.packageName.contains("calendar") || it.packageName.contains("calc") ||
                    it.packageName.contains("clock") || it.packageName.contains("settings")
            },
            "All Applications" to apps
        ).filterValues { it.isNotEmpty() }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        categories.forEach { (title, categoryApps) ->
            item(key = title) {
                Column(
                    modifier = Modifier
                        .liquidGlass(RoundedCornerShape(28.dp), tintAlpha = 0.22f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categoryApps.take(3).forEach { app ->
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(IOS27SquircleShape)
                                    .combinedClickable(onClick = { onLaunchApp(app) })
                            )
                        }
                        if (categoryApps.size > 3) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(IOS27SquircleShape)
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .combinedClickable(onClick = { onOpenFolder(title, categoryApps) }),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+${categoryApps.size - 3}", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun launchWithOptionalBiometric(
    context: Context,
    anchorView: View,
    app: AppItem,
    requireAuth: Boolean
) {
    val launchBlock = {
        context.packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opts = ActivityOptions.makeScaleUpAnimation(
                anchorView,
                anchorView.width / 2,
                anchorView.height / 2,
                120,
                120
            ).toBundle()
            context.startActivity(this, opts)
        }
    }

    if (requireAuth && context is FragmentActivity) {
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            context,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    launchBlock()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ${app.label}")
            .setSubtitle("Authenticate to open locked app")
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info)
    } else {
        launchBlock()
    }
}

private fun isDeviceCharging(context: Context): Boolean {
    val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
}
