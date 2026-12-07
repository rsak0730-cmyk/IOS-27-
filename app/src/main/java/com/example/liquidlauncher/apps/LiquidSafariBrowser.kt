package com.example.liquidlauncher.apps

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.state.LiveActivityItem
import com.example.liquidlauncher.ui.components.liquidGlass
import kotlinx.coroutines.launch
import java.net.URL
import java.util.concurrent.TimeUnit

class PageChangeNotifyWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val targetUrl = inputData.getString("url") ?: return Result.failure()
        val previousHash = inputData.getInt("hash", 0)

        return try {
            val currentBody = URL(targetUrl).readText()
            val newHash = currentBody.hashCode()
            if (previousHash != 0 && newHash != previousHash) {
                LiquidSystemState.pushIslandNotification(
                    LiveActivityItem(
                        id = "safari_watch_$targetUrl",
                        appName = "Safari Notify Me",
                        title = "Page Updated",
                        subtitle = targetUrl,
                        isOngoing = false
                    )
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiquidSafariScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("https://example.com") }
    var activeUrl by remember { mutableStateOf("https://example.com") }
    var adaptiveDark by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val injectAdaptiveDarkCss = { view: WebView? ->
        if (adaptiveDark) {
            view?.evaluateJavascript(
                """
                (function() {
                    var style = document.getElementById('ios27-dark') || document.createElement('style');
                    style.id = 'ios27-dark';
                    style.innerHTML = 'html { filter: invert(90%) hue-rotate(180deg) !important; background: #0b0d12 !important; } img, video { filter: invert(100%) hue-rotate(180deg) !important; }';
                    document.head.appendChild(style);
                })();
                """.trimIndent(),
                null
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090B10))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            url?.let { urlInput = it }
                            injectAdaptiveDarkCss(view)
                        }
                    }
                    loadUrl(activeUrl)
                    webViewRef = this
                }
            },
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .liquidGlass(CircleShape, tintAlpha = 0.24f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = {
                adaptiveDark = !adaptiveDark
                if (adaptiveDark) injectAdaptiveDarkCss(webViewRef) else webViewRef?.reload()
            }) {
                Icon(
                    Icons.Rounded.DarkMode,
                    contentDescription = "Adaptive Dark Mode",
                    tint = if (adaptiveDark) Color(0xFF64D2FF) else Color.White
                )
            }

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            IconButton(onClick = {
                val formatted = if (urlInput.startsWith("http")) urlInput else "https://$urlInput"
                activeUrl = formatted
                webViewRef?.loadUrl(formatted)
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Go", tint = Color.White)
            }

            IconButton(onClick = {
                scope.launch {
                    val summary = SafariSiriBridge.askSiriAboutCurrentPage(
                        context,
                        webViewRef,
                        "Summarize this webpage."
                    )
                    LiquidSystemState.pushIslandNotification(
                        LiveActivityItem(
                            id = "safari_summary",
                            appName = "Siri Page Summary",
                            title = activeUrl,
                            subtitle = summary
                        )
                    )
                }
            }) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Ask Siri About Page", tint = Color(0xFFBF5AF2))
            }

            IconButton(onClick = {
                val req = PeriodicWorkRequestBuilder<PageChangeNotifyWorker>(30, TimeUnit.MINUTES)
                    .setInputData(workDataOf("url" to activeUrl))
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    "safari_notify_$activeUrl",
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
                LiquidSystemState.pushIslandNotification(
                    LiveActivityItem(
                        id = "watch_armed",
                        appName = "Safari",
                        title = "Notify Me Active",
                        subtitle = "Watching $activeUrl for updates"
                    )
                )
            }) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Notify Me", tint = Color(0xFF30D158))
            }
        }
    }
}
