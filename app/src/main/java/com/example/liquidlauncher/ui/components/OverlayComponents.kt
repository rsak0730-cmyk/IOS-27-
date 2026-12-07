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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.FlashlightOn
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
import androidx.compose.material.icons.rounded.Wifi

fun Modifier.liquidGlass(
    shape: Shape,
    tintAlpha: Float = 0.18f,
    borderWidth: Dp = 1.dp
): Modifier = composed {
    val frostLevel by LiquidSystemState.glassFrostLevel.collectAsState()
    val ambientColor by WallpaperLightingBridge.ambientGlassTint.collectAsState()
    val scaledAlpha = (tintAlpha * (0.45f + frostLevel)).coerceIn(0.06f, 0.55f)

    val glassFill = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = scaledAlpha + 0.10f),
            ambientColor.copy(alpha = scaledAlpha * 0.35f),
            Color.White.copy(alpha = scaledAlpha)
        )
    )
    val specularBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.68f),
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.38f)
        )
    )
    this
        .clip(shape)
        .background(glassFill)
        .border(width = borderWidth, brush = specularBorder, shape = shape)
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
                .background(Color.Black.copy(alpha = 0.48f))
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
                    .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.24f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Control Center",
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                // Connectivity & Hardware Toggles (Shizuku UID 2000)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassToggleTile(
                        icon = Icons.Rounded.Wifi,
                        label = "Wi-Fi",
                        active = wifiEnabled,
                        activeColor = Color(0xFF0A84FF),
                        onClick = {
                            wifiEnabled = !wifiEnabled
                            PrivilegedSystemController.setWifiEnabled(wifiEnabled)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassToggleTile(
                        icon = Icons.Rounded.Bluetooth,
                        label = "Bluetooth",
                        active = btEnabled,
                        activeColor = Color(0xFF0A84FF),
                        onClick = {
                            btEnabled = !btEnabled
                            PrivilegedSystemController.setBluetoothEnabled(btEnabled)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassToggleTile(
                        icon = Icons.Rounded.CellTower,
                        label = "Data",
                        active = dataEnabled,
                        activeColor = Color(0xFF30D158),
                        onClick = {
                            dataEnabled = !dataEnabled
                            PrivilegedSystemController.setMobileDataEnabled(dataEnabled)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassToggleTile(
                        icon = Icons.Rounded.FlashlightOn,
                        label = "Torch",
                        active = torchEnabled,
                        activeColor = Color(0xFFFFD60A),
                        onClick = {
                            torchEnabled = !torchEnabled
                            PrivilegedSystemController.setTorchEnabled(context, torchEnabled)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Hardware Brightness Slider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(20.dp), tintAlpha = 0.14f)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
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
                            activeTrackColor = Color.White.copy(alpha = 0.9f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        )
                    )
                }

                // Independent Alarm/Timer Volume Slider
                IndependentAlarmVolumeSlider()

                // iOS 27.3 VPN Profile Switcher
                ControlCenterVpnSwitcher()

                // iOS 27.3 Custom Headphone Frequency Equalizer
                LiquidGlassCustomEQSheet()
            }
        }
    }
}

@Composable
private fun GlassToggleTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .height(78.dp)
            .then(
                if (active) {
                    Modifier
                        .clip(shape)
                        .background(activeColor.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), shape)
                } else {
                    Modifier.liquidGlass(shape, tintAlpha = 0.14f)
                }
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active && activeColor == Color(0xFFFFD60A)) Color.Black else Color.White,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = if (active && activeColor == Color(0xFFFFD60A)) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
