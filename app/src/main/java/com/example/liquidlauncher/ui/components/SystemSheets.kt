package com.example.liquidlauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.system.PrivilegedSystemController
import com.example.liquidlauncher.ui.AppItem
import com.example.liquidlauncher.utils.SmartActionChipExtractor
import kotlin.math.roundToInt

@Composable
fun NotificationCenterOverlay(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val notifications by LiquidSystemState.notifications.collectAsState()
    val frostLevel by LiquidSystemState.glassFrostLevel.collectAsState()

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInVertically { -it / 4 },
        exit = fadeOut() + slideOutVertically { -it / 4 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 48.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = false) {},
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Notification Center",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { LiquidSystemState.clearAllNotifications() },
                        modifier = Modifier.liquidGlass(CircleShape, tintAlpha = 0.22f)
                    ) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = "Clear All", tint = Color.White)
                    }
                }

                // Global Liquid Glass Transparency Slider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(22.dp), tintAlpha = 0.22f)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Opacity, contentDescription = "Glass Frost", tint = Color.White)
                    Text("Glass", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Slider(
                        value = frostLevel,
                        onValueChange = { LiquidSystemState.setGlassFrostLevel(it) },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        )
                    )
                }

                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .liquidGlass(RoundedCornerShape(28.dp), tintAlpha = 0.20f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No Older Notifications", color = Color.White.copy(alpha = 0.6f))
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(notifications, key = { it.key }) { item ->
                            val smartChips = remember(item.text) {
                                SmartActionChipExtractor.extractChips("${item.title} ${item.text}")
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(RoundedCornerShape(24.dp), tintAlpha = 0.22f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (item.isHighRiskScam) "${item.appName} • ⚠️ Impersonation Risk" else item.appName,
                                    color = if (item.isHighRiskScam) Color(0xFFFF453A) else Color(0xFF64D2FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (item.text.isNotEmpty()) {
                                    Text(
                                        text = item.text,
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp
                                    )
                                }
                                if (smartChips.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        smartChips.forEach { chip ->
                                            AssistChip(
                                                onClick = { SmartActionChipExtractor.executeChip(context, chip) },
                                                label = { Text(chip.label, color = Color.White, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchOrAskOverlay(
    isVisible: Boolean,
    allApps: List<AppItem>,
    onLaunchApp: (AppItem) -> Unit,
    onAskSiri: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matchingApps = remember(query, allApps) {
        if (query.isBlank()) allApps.take(8)
        else allApps.filter { it.label.contains(query, ignoreCase = true) }.take(8)
    }

    AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .liquidGlass(RoundedCornerShape(32.dp), tintAlpha = 0.24f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search or Ask Siri...", color = Color.White.copy(alpha = 0.6f)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White)
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF64D2FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                    )
                )

                if (query.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x330A84FF))
                            .clickable {
                                val submitted = query
                                query = ""
                                onDismiss()
                                onAskSiri(submitted)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF64D2FF))
                        Text("Ask Siri: \"$query\"", color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }

                matchingApps.forEach { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onDismiss()
                                onLaunchApp(app)
                            }
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(app.label, color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PowerOffSliderOverlay(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    var dragX by remember { mutableFloatStateOf(0f) }
    val maxTrackPx = 560f

    AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD905070A))
                .statusBarsPadding()
                .padding(32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(280.dp)
                    .height(68.dp)
                    .liquidGlass(CircleShape, tintAlpha = 0.24f)
                    .padding(6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "slide to power off",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 15.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 28.dp)
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(dragX.roundToInt(), 0) }
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .draggable(
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { delta ->
                                dragX = (dragX + delta).coerceIn(0f, maxTrackPx)
                                if (dragX >= maxTrackPx * 0.92f) {
                                    PrivilegedSystemController.runPrivilegedCommand("reboot -p")
                                }
                            },
                            onDragStopped = {
                                if (dragX < maxTrackPx * 0.92f) dragX = 0f
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Power Off",
                        tint = Color(0xFFFF3B30),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(60.dp)
                    .liquidGlass(CircleShape, tintAlpha = 0.24f)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
            }
        }
    }
}
