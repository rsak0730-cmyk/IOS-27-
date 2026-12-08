package com.example.liquidlauncher.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.state.LiquidSystemState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object VolumeHudState {
    private val _volumeFraction = MutableStateFlow(0.5f)
    val volumeFraction = _volumeFraction.asStateFlow()

    private val _isVisible = MutableStateFlow(false)
    val isVisible = _isVisible.asStateFlow()

    private var lastTriggerTimestamp = 0L

    fun onHardwareVolumeChanged(context: Context, direction: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        _volumeFraction.value = current.toFloat() / max
        lastTriggerTimestamp = System.currentTimeMillis()
        _isVisible.value = true
    }

    fun hideIfExpired(timeoutMs: Long = 1800L) {
        if (System.currentTimeMillis() - lastTriggerTimestamp >= timeoutMs) {
            _isVisible.value = false
        }
    }
}

@Composable
fun SplitDynamicIslandPill(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSwipeDownForControlCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val media by LiquidSystemState.mediaState.collectAsState()
    val activities by LiquidSystemState.liveActivities.collectAsState()
    val alert by LiquidSystemState.islandAlert.collectAsState()
    val secondaryActivity = activities.firstOrNull()

    val showingAlert = !isExpanded && alert != null
    val hasSplitActivity = !isExpanded && !showingAlert && media.title.isNotEmpty() && secondaryActivity != null

    val infiniteTransition = rememberInfiniteTransition(label = "islandGlow")
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rimShimmer"
    )

    val mainPillWidth by animateDpAsState(
        targetValue = when {
            isExpanded -> 346.dp
            showingAlert -> 310.dp
            hasSplitActivity -> 148.dp
            media.title.isNotEmpty() || secondaryActivity != null -> 182.dp
            else -> 126.dp
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "islandWidth"
    )
    val mainPillHeight by animateDpAsState(
        targetValue = when {
            isExpanded -> 104.dp
            showingAlert -> 54.dp
            else -> 36.dp
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "islandHeight"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val shape = RoundedCornerShape(if (isExpanded) 34.dp else 22.dp)
        Box(
            modifier = Modifier
                .width(mainPillWidth)
                .height(mainPillHeight)
                .shadow(14.dp, shape)
                .clip(shape)
                .background(Color(0xF505070B))
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = shimmerAlpha),
                            Color(0xFF64D2FF).copy(alpha = if (media.isPlaying || showingAlert) shimmerAlpha else 0.15f),
                            Color(0xFFBF5AF2).copy(alpha = if (media.isPlaying || showingAlert) shimmerAlpha * 0.7f else 0.10f)
                        )
                    ),
                    shape = shape
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount > 18f) onSwipeDownForControlCenter()
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleExpand
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                showingAlert -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = alert?.title ?: "",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!alert?.subtitle.isNullOrEmpty()) {
                            Text(
                                text = alert?.subtitle ?: "",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                !isExpanded -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (media.albumArt != null) {
                            Image(
                                bitmap = media.albumArt!!.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color(0xFF64D2FF),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val heights = if (media.isPlaying) {
                                listOf(10.dp, 16.dp, 12.dp, 8.dp)
                            } else {
                                listOf(4.dp, 4.dp, 4.dp, 4.dp)
                            }
                            heights.forEach { barH ->
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(barH)
                                        .clip(CircleShape)
                                        .background(if (media.isPlaying) Color(0xFF30D158) else Color.White.copy(alpha = 0.4f))
                                )
                            }
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (media.albumArt != null) {
                            Image(
                                bitmap = media.albumArt!!.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .liquidGlass(RoundedCornerShape(16.dp), tintAlpha = 0.22f),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = media.title.ifEmpty { secondaryActivity?.title ?: "Dynamic Island" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = media.artist.ifEmpty { secondaryActivity?.subtitle ?: "No active media" },
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = {
                                val controls = LiquidSystemState.activeMediaController?.transportControls
                                if (media.isPlaying) controls?.pause() else controls?.play()
                            }) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = {
                                LiquidSystemState.activeMediaController?.transportControls?.skipToNext()
                            }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        if (hasSplitActivity) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xF505070B))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onToggleExpand),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = secondaryActivity?.title,
                    tint = Color(0xFFFF9F0A),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Bezel-attached organic black-glass Volume HUD synced to physical Volume Up/Down keys.
 */
@Composable
fun LiquidGlassVolumeHUD() {
    val context = LocalContext.current
    val isVisible by VolumeHudState.isVisible.collectAsState()
    val volumeFraction by VolumeHudState.volumeFraction.collectAsState()

    LaunchedEffect(isVisible, volumeFraction) {
        if (isVisible) {
            delay(1850L)
            VolumeHudState.hideIfExpired(1800L)
        }
    }

    val animatedFill by animateFloatAsState(
        targetValue = volumeFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "volumeFill"
    )

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInHorizontally { -it },
        exit = fadeOut() + slideOutHorizontally { -it }
    ) {
        val bezelShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
        Box(
            modifier = Modifier
                .padding(top = 175.dp)
                .width(50.dp)
                .height(174.dp)
                .clip(bezelShape)
                .background(Color(0xF506070A))
                .border(1.dp, Color.White.copy(alpha = 0.22f), bezelShape)
                .padding(horizontal = 7.dp, vertical = 10.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val dir = if (dragAmount < 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                        VolumeHudState.onHardwareVolumeChanged(context, dir)
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(animatedFill)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.95f))
                )
                Icon(
                    imageVector = if (animatedFill <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Volume",
                    tint = if (animatedFill > 0.25f) Color.Black else Color.White,
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .size(18.dp)
                )
            }
        }
    }
}
