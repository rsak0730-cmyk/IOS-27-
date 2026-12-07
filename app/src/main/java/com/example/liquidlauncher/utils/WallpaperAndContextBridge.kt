package com.example.liquidlauncher.utils

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class SmartActionChip(
    val label: String,
    val type: String,
    val payload: String
)

object WallpaperLightingBridge {
    private val _ambientGlassTint = MutableStateFlow(Color(0xFF64D2FF))
    val ambientGlassTint = _ambientGlassTint.asStateFlow()

    suspend fun syncWallpaperLighting(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val drawable = wm.drawable ?: return@runCatching
            val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, 96, 96, true)
            } else {
                Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    drawable.setBounds(0, 0, 96, 96)
                    drawable.draw(c)
                }
            }
            val palette = Palette.from(bmp).generate()
            val rgb = palette.getVibrantColor(
                palette.getDominantColor(android.graphics.Color.parseColor("#64D2FF"))
            )
            _ambientGlassTint.value = Color(rgb)
        }
    }
}

object SmartActionChipExtractor {
    private val urlRegex = Regex("https?://\\S+")
    private val dateRegex = Regex("\\b(today|tomorrow|mon|tue|wed|thu|fri|sat|sun|\\d{1,2}/\\d{1,2})\\b", RegexOption.IGNORE_CASE)
    private val locationRegex = Regex("\\b(at|near|to)\\s+([A-Z][a-zA-Z0-9\\s]{3,28})")

    fun extractChips(text: String): List<SmartActionChip> {
        val chips = mutableListOf<SmartActionChip>()

        urlRegex.find(text)?.let {
            chips += SmartActionChip("Open Link", "LINK", it.value)
        }
        if (dateRegex.containsMatchIn(text)) {
            chips += SmartActionChip("Add to Calendar", "CALENDAR", text.take(80))
        }
        locationRegex.find(text)?.groupValues?.getOrNull(2)?.let { place ->
            chips += SmartActionChip("Navigate: ${place.trim()}", "MAPS", place.trim())
        }
        return chips.take(2)
    }

    fun executeChip(context: Context, chip: SmartActionChip) {
        val intent = when (chip.type) {
            "LINK" -> Intent(Intent.ACTION_VIEW, Uri.parse(chip.payload))
            "MAPS" -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(chip.payload)}"))
            "CALENDAR" -> Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, chip.payload)
            }
            else -> return
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }
}
