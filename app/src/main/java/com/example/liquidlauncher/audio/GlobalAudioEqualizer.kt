package com.example.liquidlauncher.audio

import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ui.components.liquidGlass

@Composable
fun LiquidGlassCustomEQSheet() {
    var eqEnabled by remember { mutableStateOf(true) }
    val equalizer = remember {
        runCatching {
            Equalizer(0, 0).apply { enabled = true }
        }.getOrNull()
    }

    val bandCount = equalizer?.numberOfBands?.toInt() ?: 5
    val minMb = equalizer?.bandLevelRange?.get(0)?.toFloat() ?: -1500f
    val maxMb = equalizer?.bandLevelRange?.get(1)?.toFloat() ?: 1500f
    val bandLevels = remember {
        mutableStateListOf<Float>().apply {
            repeat(bandCount) { idx ->
                add(equalizer?.getBandLevel(idx.toShort())?.toFloat() ?: 0f)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { equalizer?.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(28.dp), tintAlpha = 0.22f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Headphone Custom EQ",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Switch(
                checked = eqEnabled,
                onCheckedChange = {
                    eqEnabled = it
                    equalizer?.enabled = it
                }
            )
        }

        if (equalizer == null) {
            Text(
                text = "Global audio session locked by OEM ROM",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        } else {
            bandLevels.forEachIndexed { index, level ->
                val freqHz = (equalizer.getCenterFreq(index.toShort()) / 1000)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (freqHz >= 1000) "${freqHz / 1000}kHz" else "${freqHz}Hz",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth(0.18f)
                    )
                    Slider(
                        value = level,
                        valueRange = minMb..maxMb,
                        onValueChange = { newVal ->
                            bandLevels[index] = newVal
                            equalizer.setBandLevel(index.toShort(), newVal.toInt().toShort())
                        },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color(0xFF64D2FF),
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        )
                    )
                }
            }
        }
    }
}
