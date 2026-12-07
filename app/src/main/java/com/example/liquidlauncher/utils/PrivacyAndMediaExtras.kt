package com.example.liquidlauncher.utils

import android.content.Context
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.Display
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.liquidlauncher.ui.components.liquidGlass

object PrivacyShieldUtils {

    fun isScreenBeingRecordedOrShared(context: Context): Boolean {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.displays.any { display ->
            display.displayId != Display.DEFAULT_DISPLAY &&
                (display.flags and Display.FLAG_PRESENTATION != 0 ||
                    display.name.contains("MediaProjection", ignoreCase = true) ||
                    display.name.contains("ScreenRecorder", ignoreCase = true))
        }
    }

    fun isPotentialImpersonationScam(sender: String, body: String): Boolean {
        val text = body.lowercase()
        val urgentTriggers = listOf("account suspended", "kyc expired", "click immediately", "upi block", "verify pan")
        val hasUrgentKeyword = urgentTriggers.any { it in text }
        val isUnsavedNumber = sender.all { it.isDigit() || it == '+' || it == ' ' }
        return isUnsavedNumber && hasUrgentKeyword
    }

    fun extractVideoFrame(context: Context, videoUri: Uri, timeUs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, videoUri)
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}

@Composable
fun IndependentAlarmVolumeSlider() {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxAlarm = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1) }
    var alarmFraction by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_ALARM).toFloat() / maxAlarm)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(20.dp), tintAlpha = 0.14f)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = "Alarm Volume",
            tint = Color(0xFFFF9F0A),
            modifier = Modifier.size(20.dp)
        )
        Slider(
            value = alarmFraction,
            onValueChange = { newVal ->
                alarmFraction = newVal
                val targetVol = (newVal * maxAlarm).toInt().coerceIn(0, maxAlarm)
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)
            },
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFFFF9F0A),
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}
