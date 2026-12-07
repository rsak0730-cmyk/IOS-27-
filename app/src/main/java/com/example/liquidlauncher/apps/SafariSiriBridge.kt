package com.example.liquidlauncher.apps

import android.content.Context
import android.webkit.WebView
import com.example.liquidlauncher.ai.LocalSiriBrainRouter
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONTokener
import kotlin.coroutines.resume

object SafariSiriBridge {

    suspend fun extractFullWebpageText(webView: WebView?): String {
        if (webView == null) return ""
        return suspendCancellableCoroutine { cont ->
            webView.evaluateJavascript("document.body ? document.body.innerText : ''") { rawJson ->
                val unescaped = runCatching {
                    JSONTokener(rawJson).nextValue()?.toString() ?: ""
                }.getOrDefault("")
                if (cont.isActive) cont.resume(unescaped)
            }
        }
    }

    suspend fun askSiriAboutCurrentPage(
        context: Context,
        webView: WebView?,
        question: String
    ): String {
        val pageText = extractFullWebpageText(webView)
        return LocalSiriBrainRouter.askSiriBrain(
            context = context,
            userPrompt = question,
            onscreenText = pageText.take(4000)
        )
    }
}
