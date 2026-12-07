package com.example.liquidlauncher.ui.components

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ai.LocalSiriBrainRouter
import com.example.liquidlauncher.service.LiquidAccessibilityService
import com.example.liquidlauncher.system.PrivilegedSystemController
import kotlinx.coroutines.launch

object ScreenContextExtractor {
    fun captureVisibleScreenText(service: AccessibilityService? = LiquidAccessibilityService.activeInstance): String {
        val root = service?.rootInActiveWindow ?: return ""
        val builder = StringBuilder()
        traverseNodes(root, builder)
        return builder.toString().trim()
    }

    private fun traverseNodes(node: AccessibilityNodeInfo?, out: StringBuilder) {
        if (node == null) return
        node.text?.let { if (it.isNotBlank()) out.append(it).append(" | ") }
        node.contentDescription?.let { if (it.isNotBlank()) out.append(it).append(" | ") }
        for (i in 0 until node.childCount) {
            traverseNodes(node.getChild(i), out)
        }
    }
}

@Composable
fun SiriAIOverlay(
    visible: Boolean,
    initialPrompt: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var aiReply by remember { mutableStateOf("How can I help with what's on your screen?") }

    LaunchedEffect(visible, initialPrompt) {
        if (visible && initialPrompt.isNotBlank()) {
            aiReply = "Thinking..."
            val screenText = ScreenContextExtractor.captureVisibleScreenText()
            aiReply = LocalSiriBrainRouter.askSiriBrain(context, initialPrompt, screenText)
        }
    }

    val iridescentBrush = Brush.sweepGradient(
        colors = listOf(
            Color(0xFF00F5D4),
            Color(0xFF00BBF9),
            Color(0xFF9B5DE5),
            Color(0xFFF15BB5),
            Color(0xFFFEE440),
            Color(0xFF00F5D4)
        )
    )

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(width = 6.dp, brush = iridescentBrush, shape = RoundedCornerShape(42.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .navigationBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(RoundedCornerShape(32.dp), tintAlpha = 0.28f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Siri Intelligence",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Text(
                    text = aiReply,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            scope.launch {
                                aiReply = "Reading screen..."
                                val screenText = ScreenContextExtractor.captureVisibleScreenText()
                                aiReply = if (screenText.isNotEmpty()) {
                                    LocalSiriBrainRouter.askSiriBrain(
                                        context,
                                        "Summarize what is currently on my screen.",
                                        screenText
                                    )
                                } else {
                                    "No active third-party window text detected."
                                }
                            }
                        },
                        label = { Text("Summarize Screen", color = Color.White, fontSize = 12.sp) }
                    )
                    AssistChip(
                        onClick = {
                            PrivilegedSystemController.setWifiEnabled(true)
                            PrivilegedSystemController.setBluetoothEnabled(true)
                            aiReply = "Enabled Wi-Fi and Bluetooth."
                        },
                        label = { Text("Connectivity On", color = Color.White, fontSize = 12.sp) }
                    )
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text("Ask Siri or describe a shortcut...", color = Color.White.copy(alpha = 0.55f)) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF64D2FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                    ),
                    trailingIcon = {
                        IconButton(onClick = {
                            val query = prompt.trim()
                            if (query.isEmpty()) return@IconButton
                            prompt = ""
                            scope.launch {
                                aiReply = "Thinking..."
                                val screenText = ScreenContextExtractor.captureVisibleScreenText()
                                aiReply = LocalSiriBrainRouter.askSiriBrain(context, query, screenText)
                            }
                        }) {
                            Icon(Icons.Rounded.Send, contentDescription = "Send", tint = Color(0xFF64D2FF))
                        }
                    }
                )
            }
        }
    }
}
