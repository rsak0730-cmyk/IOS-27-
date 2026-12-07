package com.example.liquidlauncher.ui

import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.state.LiveActivityItem
import com.example.liquidlauncher.state.MediaPlaybackState
import com.example.liquidlauncher.system.PrivilegedSystemController
import com.example.liquidlauncher.ui.components.liquidGlass
import com.example.liquidlauncher.ui.physics.DepthLockScreenHelper
import com.example.liquidlauncher.ui.physics.rememberGyroscopeTilt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        setContent {
            IOS27LockScreen(
                onUnlockRequested = { unlockDevice() }
            )
        }
    }

    private fun unlockDevice() {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && keyguardManager.isKeyguardLocked) {
            keyguardManager.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        finish()
                    }
                }
            )
        } else {
            finish()
        }
    }
}

@Composable
fun IOS27LockScreen(
    onUnlockRequested: () -> Unit
) {
    val context = LocalContext.current
    val mediaState by LiquidSystemState.mediaState.collectAsState()
    val liveActivities by LiquidSystemState.liveActivities.collectAsState()
    val (tiltX, tiltY) = rememberGyroscopeTilt()

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var torchActive by remember { mutableStateOf(false) }
    var compactTopClock by remember { mutableStateOf(false) }
    var wallpaperBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var foregroundSubject by remember { mutableStateOf<Bitmap?>(null) }

    val dragOffsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching {
                val drawable = WallpaperManager.getInstance(context).drawable
                val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else if (drawable != null) {
                    Bitmap.createBitmap(720, 1600, Bitmap.Config.ARGB_8888).also {
                        val c = Canvas(it)
                        drawable.setBounds(0, 0, 720, 1600)
                        drawable.draw(c)
                    }
                } else null
                wallpaperBitmap = bmp
                if (bmp != null) {
                    foregroundSubject = DepthLockScreenHelper.extractForegroundSubject(bmp)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) }
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("HH:mm")) }

    val fallbackBackdrop = Brush.verticalGradient(
        colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364), Color(0xFF0A0E14))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .background(fallbackBackdrop)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount < 0 || dragOffsetY.value < 0f) {
                            scope.launch {
                                dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtMost(0f))
                            }
                        }
                    },
                    onDragEnd = {
                        if (dragOffsetY.value < -240f) {
                            onUnlockRequested()
                        } else {
                            scope.launch {
                                dragOffsetY.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    }
                )
            }
    ) {
        // Depth Plane 1: Parallax Wallpaper Background
        wallpaperBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                        translationX = -tiltX * 420f
                        translationY = -tiltY * 420f
                    }
            )
        }

        // Depth Plane 2: Movable Liquid Glass Clock
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = if (compactTopClock) 14.dp else 32.dp)
                .graphicsLayer {
                    translationX = tiltX * 140f
                    translationY = tiltY * 140f
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = dateText,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = timeText,
                modifier = Modifier.clickable { compactTopClock = !compactTopClock },
                style = TextStyle(
                    fontSize = if (compactTopClock) 52.sp else 94.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White,
                            Color.White.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.38f)
                        )
                    )
                )
            )
        }

        // Depth Plane 3: ML Kit Segmented Foreground Subject Cutout overlapping clock numerals
        foregroundSubject?.let { subjectBmp ->
            Image(
                bitmap = subjectBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                        translationX = tiltX * 560f
                        translationY = tiltY * 560f
                    }
            )
        }

        // Foreground Interactive Stack (Live Activities, Media Card & Quick Actions)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (compactTopClock) 115.dp else 185.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (mediaState.title.isNotEmpty()) {
                    item(key = "lock_media") {
                        LockScreenMediaCard(mediaState)
                    }
                }
                items(liveActivities, key = { it.id }) { activity ->
                    LockScreenLiveActivityCard(activity)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .then(
                            if (torchActive) Modifier.background(Color.White)
                            else Modifier.liquidGlass(CircleShape, tintAlpha = 0.22f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = {
                        torchActive = !torchActive
                        PrivilegedSystemController.setTorchEnabled(context, torchActive)
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn,
                            contentDescription = "Flashlight",
                            tint = if (torchActive) Color.Black else Color.White
                        )
                    }
                }

                Text(
                    text = "Swipe up to unlock",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .liquidGlass(CircleShape, tintAlpha = 0.22f),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = {
                        val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(camIntent) }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Camera",
                            tint = Color.White
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(134.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun LockScreenMediaCard(media: MediaPlaybackState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(28.dp), tintAlpha = 0.24f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (media.albumArt != null) {
                Image(
                    bitmap = media.albumArt.asImageBitmap(),
                    contentDescription = "Album Art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .liquidGlass(RoundedCornerShape(14.dp), tintAlpha = 0.3f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = media.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    maxLines = 1
                )
                Text(
                    text = media.artist,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                LiquidSystemState.activeMediaController?.transportControls?.skipToPrevious()
            }) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
            }
            IconButton(onClick = {
                val controls = LiquidSystemState.activeMediaController?.transportControls
                if (media.isPlaying) controls?.pause() else controls?.play()
            }) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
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

@Composable
private fun LockScreenLiveActivityCard(item: LiveActivityItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(24.dp), tintAlpha = 0.20f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.appName,
                color = Color(0xFF64D2FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "LIVE",
                color = Color(0xFF30D158),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (item.subtitle.isNotEmpty()) {
            Text(
                text = item.subtitle,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }
        if (item.progress != null) {
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = Color(0xFF30D158),
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }
    }
}
