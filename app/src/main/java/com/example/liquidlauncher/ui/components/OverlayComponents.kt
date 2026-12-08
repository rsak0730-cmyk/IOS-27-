package com.example.liquidlauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.audio.LiquidGlassCustomEQSheet
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.system.ControlCenterVpnSwitcher
import com.example.liquidlauncher.system.PrivilegedSystemController
import com.example.liquidlauncher.utils.IndependentAlarmVolumeSlider
import com.example.liquidlauncher.utils.WallpaperLightingBridge

/**
 * True iOS 27 Clear Liquid Glass surface:
 * Crisp white/iridescent outer specular rim + translucent clear-glass body + glossy top sheen.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tintAlpha: Float = 0.22f,
    borderWidth: Dp = 1.4.dp
): Modifier = composed {
    val frostLevel by LiquidSystemState.glassFrostLevel.collectAsState()
    val ambientColor by WallpaperLightingBridge.ambientGlassTint.collectAsState()
    val baseAlpha = (tintAlpha * (0.55f + frostLevel * 0.65f)).coerceIn(0.10f, 0.58f)

    val clearLiquidFill = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (baseAlpha + 0.22f).coerceAtMost(0.62f)),
            ambientColor.copy(alpha = baseAlpha * 0.42f),
            Color(0xFF0A0F1A).copy(alpha = (baseAlpha + 0.12f).coerceAtMost(0.55f))
        )
    )
    val refractiveRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.92f),
            Color(0xFF64D2FF).copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.72f)
        )
    )
    this
        .shadow(elevation = 10.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.35f))
        .clip(shape)
        .background(clearLiquidFill)
        .border(width = borderWidth, brush = refractiveRim, shape = shape)
}

@Composable
fun ControlCenterOverlay(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var wifiEnabled by remember { mutableStateOf(true) }
    var btEnabled by remember { mutableStateOf(true) }
    var dataEnabled by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0.72f) }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInVertically { -it / 6 },
        exit = fadeOut() + slideOutVertically { -it / 6 }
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
                .padding(horizontal = 18.dp, vertical = 48.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .verticalScroll(rememberScrollState())
                    .liquidGlass(RoundedCornerShape(38.dp), tintAlpha = 0.26f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Control Center",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                // Circular Liquid Glass Control Center Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassCircleToggle(
                        icon = Icons.Rounded.Wifi,
                        label = "Wi-Fi",
                        active = wifiEnabled,
                        activeColor = Color(0xFF0A84FF),
                        onClick = {
                            wifiEnabled = !wifiEnabled
                            PrivilegedSystemController.setWifiEnabled(wifiEnabled)
                        }
                    )
                    GlassCircleToggle(
                        icon = Icons.Rounded.Bluetooth,
                        label = "Bluetooth",
                        active = btEnabled,
                        activeColor = Color(0xFF0A84FF),
                        onClick = {
                            btEnabled = !btEnabled
                            PrivilegedSystemController.setBluetoothEnabled(btEnabled)
                        }
                    )
                    GlassCircleToggle(
                        icon = Icons.Rounded.CellTower,
                        label = "Data",
                        active = dataEnabled,
                        activeColor = Color(0xFF30D158),
                        onClick = {
                            dataEnabled = !dataEnabled
                            PrivilegedSystemController.setMobileDataEnabled(dataEnabled)
                        }
                    )
                    GlassCircleToggle(
                        icon = Icons.Rounded.FlashlightOn,
                        label = "Torch",
                        active = torchEnabled,
                        activeColor = Color(0xFFFFD60A),
                        onClick = {
                            torchEnabled = !torchEnabled
                            PrivilegedSystemController.setTorchEnabled(context, torchEnabled)
                        }
                    )
                }

                // Hardware Brightness Slider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(CircleShape, tintAlpha = 0.18f)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrightnessHigh,
                        contentDescription = "Brightness",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Slider(
                        value = brightness,
                        onValueChange = {
                            brightness = it
                            PrivilegedSystemController.setSystemBrightness(context, it)
                        },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        )
                    )
                }

                IndependentAlarmVolumeSlider()
                ControlCenterVpnSwitcher()
                LiquidGlassCustomEQSheet()
            }
        }
    }
}

@Composable
private fun GlassCircleToggle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .then(
                    if (active) {
                        Modifier
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(activeColor, activeColor.copy(alpha = 0.72f))
                                )
                            )
                            .border(1.4.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                    } else {
                        Modifier.liquidGlass(CircleShape, tintAlpha = 0.20f)
                    }
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active && activeColor == Color(0xFFFFD60A)) Color.Black else Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
