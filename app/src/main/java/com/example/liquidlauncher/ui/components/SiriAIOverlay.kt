package com.example.liquidlauncher.ui.components

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ai.LocalSiriBrainRouter
import com.example.liquidlauncher.ai.OGVoiceAssistantEngine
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

    val isModelInstalled by LocalSiriBrainRouter.isModelInstalled.collectAsState()
    val downloadProgress by LocalSiriBrainRouter.downloadProgress.collectAsState()
    val modelStatus by LocalSiriBrainRouter.statusMessage.collectAsState()

    val isListening by OGVoiceAssistantEngine.isActiveCommandListening.collectAsState()
    val liveTranscript by OGVoiceAssistantEngine.liveTranscript.collectAsState()
    val voiceAmp by OGVoiceAssistantEngine.voiceAmplitude.collectAsState()

    var prompt by remember { mutableStateOf("") }
    var aiReply by remember { mutableStateOf("Hi, I'm OG. Say \"Hey OG\" or ask me anything.") }

    val modelFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                LocalSiriBrainRouter.importLocalModelFromUri(context, uri)
            }
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            LocalSiriBrainRouter.refreshInstallationState(context)
            OGVoiceAssistantEngine.initTts(context)
        }
    }

    LaunchedEffect(visible, initialPrompt) {
        if (visible && initialPrompt.isNotBlank()) {
            aiReply = "OG is thinking..."
            val screenText = ScreenContextExtractor.captureVisibleScreenText()
            val reply = LocalSiriBrainRouter.askSiriBrain(context, initialPrompt, screenText)
            aiReply = reply
            OGVoiceAssistantEngine.speak(reply)
        }
    }

    // Siri-like continuous rotating iridescent edge glow
    val infiniteTransition = rememberInfiniteTransition(label = "ogSiriEdge")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glowRotation"
    )
    val dynamicStrokeWidth by animateFloatAsState(
        targetValue = if (isListening) (10f + voiceAmp * 18f) else 8f,
        label = "voiceGlowThickness"
    )

    val iridescentColors = listOf(
        Color(0xFF00F5D4),
        Color(0xFF0A84FF),
        Color(0xFFBF5AF2),
        Color(0xFFFF375F),
        Color(0xFFFFD60A),
        Color(0xFF00F5D4)
    )

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    rotate(rotationAngle) {
                        drawRect(
                            brush = Brush.sweepGradient(iridescentColors),
                            alpha = if (isListening) 0.32f else 0.16f
                        )
                    }
                }
                .border(
                    width = dynamicStrokeWidth.dp,
                    brush = Brush.sweepGradient(iridescentColors),
                    shape = RoundedCornerShape(42.dp)
                )
                .background(Color.Black.copy(alpha = 0.42f))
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
                    Column {
                        Text(
                            text = "OG • Local Intelligence",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = if (isListening) "Listening..." else modelStatus,
                            color = Color(0xFF64D2FF),
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = {
                        OGVoiceAssistantEngine.stopSpeaking()
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // In-App Local AI Model Installer (Runs once when opening OG)
                if (!isModelInstalled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(20.dp), tintAlpha = 0.20f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Install OG Neural Core (100% Offline • No API Keys)",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        if (downloadProgress != null) {
                            LinearProgressIndicator(
                                progress = { downloadProgress ?: 0f },
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF30D158)
                            )
                            Text(
                                text = "Installing: ${((downloadProgress ?: 0f) * 100).toInt()}%",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            LocalSiriBrainRouter.downloadAndInstallModel(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Download OG", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { modelFilePicker.launch("*/*") }
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(" Load File", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (isListening && liveTranscript.isNotBlank()) "\"$liveTranscript\"" else aiReply,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 14.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            scope.launch {
                                aiReply = "Reading screen..."
                                val screenText = ScreenContextExtractor.captureVisibleScreenText()
                                val reply = if (screenText.isNotEmpty()) {
                                    LocalSiriBrainRouter.askSiriBrain(
                                        context,
                                        "Summarize what is currently on my screen.",
                                        screenText
                                    )
                                } else {
                                    "No third-party screen text detected."
                                }
                                aiReply = reply
                                OGVoiceAssistantEngine.speak(reply)
                            }
                        },
                        label = { Text("Read Screen", color = Color.White, fontSize = 12.sp) }
                    )
                    AssistChip(
                        onClick = {
                            PrivilegedSystemController.setWifiEnabled(true)
                            PrivilegedSystemController.setBluetoothEnabled(true)
                            aiReply = "Wi-Fi and Bluetooth turned on."
                            OGVoiceAssistantEngine.speak(aiReply)
                        },
                        label = { Text("Connectivity On", color = Color.White, fontSize = 12.sp) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Voice Talk Mic Button
                    IconButton(
                        onClick = {
                            OGVoiceAssistantEngine.startActiveListening(context) { spokenQuery ->
                                scope.launch {
                                    aiReply = "OG is thinking..."
                                    val screenText = ScreenContextExtractor.captureVisibleScreenText()
                                    val reply = LocalSiriBrainRouter.askSiriBrain(context, spokenQuery, screenText)
                                    aiReply = reply
                                    OGVoiceAssistantEngine.speak(reply)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isListening) Color(0xFFFF375F) else Color(0xFF0A84FF))
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Talk to OG", tint = Color.White)
                    }

                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = { Text("Ask OG or say \"Hey OG\"...", color = Color.White.copy(alpha = 0.55f)) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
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
                                    aiReply = "OG is thinking..."
                                    val screenText = ScreenContextExtractor.captureVisibleScreenText()
                                    val reply = LocalSiriBrainRouter.askSiriBrain(context, query, screenText)
                                    aiReply = reply
                                    OGVoiceAssistantEngine.speak(reply)
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color(0xFF64D2FF))
                            }
                        }
                    )
                }
            }
        }
    }
}
