package com.example.liquidlauncher.ime

import android.content.ClipboardManager
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.liquidlauncher.ui.components.liquidGlass

class LiquidGlassKeyboardService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@LiquidGlassKeyboardService)
            setViewTreeSavedStateRegistryOwner(this@LiquidGlassKeyboardService)
            setContent {
                LiquidGlassKeyboardUI(
                    inputConnectionProvider = { currentInputConnection },
                    onCommitText = { text -> currentInputConnection?.commitText(text, 1) },
                    onBackspace = { currentInputConnection?.deleteSurroundingText(1, 0) },
                    onEnter = {
                        currentInputConnection?.sendKeyEvent(
                            KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)
                        )
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }
}

@Composable
private fun LiquidGlassKeyboardUI(
    inputConnectionProvider: () -> InputConnection?,
    onCommitText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit
) {
    val context = LocalContext.current
    var isShifted by remember { mutableStateOf(true) }
    var isSymbolMode by remember { mutableStateOf(false) }
    var latestClip by remember { mutableStateOf<String?>(null) }

    DisposableEffect(context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val readClip = {
            latestClip = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.takeIf { it.isNotBlank() }
        }
        readClip()
        val listener = ClipboardManager.OnPrimaryClipChangedListener { readClip() }
        clipboard.addPrimaryClipChangedListener(listener)
        onDispose { clipboard.removePrimaryClipChangedListener(listener) }
    }

    val letterRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )

    val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "₹", "_", "&", "-", "+", "(", ")"),
        listOf("*", "\"", "'", ":", ";", "!", "?")
    )

    val activeRows = if (isSymbolMode) symbolRows else letterRows

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE6141923), Color(0xF50B0E14))
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // iOS 27 Quick Paste + Inline Writing Tools Accessory Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            KeyboardWritingToolsChips(inputConnectionProvider = inputConnectionProvider)

            if (latestClip != null) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .liquidGlass(CircleShape, tintAlpha = 0.24f)
                        .clickable {
                            onCommitText(latestClip!!)
                            latestClip = null
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = "Quick Paste",
                        tint = Color(0xFF64D2FF),
                        modifier = Modifier.height(14.dp)
                    )
                    Text(
                        text = latestClip!!,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Row 1 & Row 2
        activeRows.take(2).forEachIndexed { rowIdx, keys ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (rowIdx == 1) 16.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                keys.forEach { rawKey ->
                    val label = if (!isSymbolMode && isShifted) rawKey.uppercase() else rawKey
                    GlassKeyCap(
                        label = label,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onCommitText(label)
                            if (!isSymbolMode && isShifted) isShifted = false
                        }
                    )
                }
            }
        }

        // Row 3 with Shift & Backspace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .weight(1.3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isShifted && !isSymbolMode) Color.White else Color.White.copy(alpha = 0.16f))
                    .clickable { isShifted = !isShifted },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardCapslock,
                    contentDescription = "Shift",
                    tint = if (isShifted && !isSymbolMode) Color.Black else Color.White
                )
            }

            activeRows[2].forEach { rawKey ->
                val label = if (!isSymbolMode && isShifted) rawKey.uppercase() else rawKey
                GlassKeyCap(
                    label = label,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onCommitText(label)
                        if (!isSymbolMode && isShifted) isShifted = false
                    }
                )
            }

            Box(
                modifier = Modifier
                    .height(44.dp)
                    .weight(1.3f)
                    .liquidGlass(RoundedCornerShape(10.dp), tintAlpha = 0.16f)
                    .clickable(onClick = onBackspace),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Backspace",
                    tint = Color.White
                )
            }
        }

        // Bottom Spacebar & Return Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassKeyCap(
                label = if (isSymbolMode) "ABC" else "123",
                modifier = Modifier.weight(1.4f),
                onClick = { isSymbolMode = !isSymbolMode }
            )
            GlassKeyCap(
                label = "space",
                modifier = Modifier.weight(4.5f),
                onClick = { onCommitText(" ") }
            )
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .weight(1.6f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A84FF))
                    .clickable(onClick = onEnter),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, contentDescription = "Return", tint = Color.White)
            }
        }
    }
}

@Composable
private fun GlassKeyCap(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .liquidGlass(RoundedCornerShape(10.dp), tintAlpha = 0.22f, borderWidth = 0.8.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
