package com.example.liquidlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.ui.components.liquidGlass
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InteractiveStandByScreen() {
    val media by LiquidSystemState.mediaState.collectAsState()
    var now by remember { mutableStateOf(LocalTime.now()) }
    val pagerState = rememberPagerState(pageCount = { 3 })

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1000L)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp)
    ) { page ->
        when (page) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.14f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = now.format(DateTimeFormatter.ofPattern("HH:mm")),
                            color = Color(0xFFFF453A),
                            fontSize = 108.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.18f)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                            color = Color(0xFFFF453A),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = media.title.ifEmpty { "StandBy Mode Active" },
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            1 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.20f)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("UP NEXT", color = Color(0xFF64D2FF), fontWeight = FontWeight.Bold)
                        Text("No conflicting events", color = Color.White, fontSize = 22.sp)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.20f)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ENVIRONMENT", color = Color(0xFF30D158), fontWeight = FontWeight.Bold)
                        Text("Docked & Charging", color = Color.White, fontSize = 22.sp)
                    }
                }
            }
            2 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlass(RoundedCornerShape(36.dp), tintAlpha = 0.22f)
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (media.isPlaying) "♪ ${media.title} ♪" else "Start Music for Sing Stage",
                            color = Color(0xFF64D2FF),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = media.artist,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }
    }
}
