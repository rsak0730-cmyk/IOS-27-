package com.example.liquidlauncher.ai

import android.content.Context
import com.example.liquidlauncher.automation.LiquidShortcutEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object LocalSiriBrainRouter {

    private val endpoints = listOf(
        "http://127.0.0.1:8080/v1/chat/completions" to "local-og-core",
        "https://api.groq.com/openai/v1/chat/completions" to "llama-3.3-70b-versatile"
    )
    private val apiKeys = listOf("YOUR_GROQ_API_KEY_1", "YOUR_GROQ_API_KEY_2")
    private var keyIndex = 0

    suspend fun askSiriBrain(
        context: Context,
        userPrompt: String,
        onscreenText: String
    ): String = withContext(Dispatchers.IO) {
        val personalHits = PersonalContextIndexer.searchLocalContext(context, userPrompt)

        val systemInstruction = """
            You are Siri Intelligence running inside an iOS 27 Liquid Glass OS on Android.
            If the user asks to change device settings or open apps, respond ONLY with a JSON array of actions:
            [{"action":"WIFI|BLUETOOTH|DATA|BRIGHTNESS|TORCH|LAUNCH_APP","value":"..."}]
            Otherwise, answer concisely using the provided screen and personal context.
        """.trimIndent()

        val fullPrompt = buildString {
            append("User Request: $userPrompt\n")
            if (onscreenText.isNotBlank()) append("Visible Screen Text: ${onscreenText.take(1500)}\n")
            if (personalHits.isNotBlank()) append("Personal Records:\n$personalHits\n")
        }

        val rawResponse = queryWithFailover(systemInstruction, fullPrompt)

        if (rawResponse != null) {
            val trimmed = rawResponse.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                return@withContext LiquidShortcutEngine.executeJsonWorkflow(context, trimmed)
            }
            return@withContext rawResponse
        }

        // Offline local fallback when no local server or API key is reachable
        if (personalHits.isNotBlank()) {
            return@withContext "Found in your personal records:\n$personalHits"
        }
        val fallbackJson = LiquidShortcutEngine.compileNaturalLanguageToJson(userPrompt)
        return@withContext LiquidShortcutEngine.executeJsonWorkflow(context, fallbackJson)
    }

    private fun queryWithFailover(systemPrompt: String, userContent: String): String? {
        for ((endpointUrl, modelName) in endpoints) {
            try {
                val url = URL(endpointUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 3500
                    readTimeout = 10000
                    setRequestProperty("Content-Type", "application/json")
                    if (!endpointUrl.contains("127.0.0.1")) {
                        val key = apiKeys[keyIndex % apiKeys.size]
                        keyIndex++
                        if (key.startsWith("YOUR_")) return@apply
                        setRequestProperty("Authorization", "Bearer $key")
                    }
                    doOutput = true
                }

                if (!endpointUrl.contains("127.0.0.1") && conn.getRequestProperty("Authorization") == null) {
                    continue
                }

                val payload = JSONObject().apply {
                    put("model", modelName)
                    put("temperature", 0.3)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userContent))
                    })
                }

                conn.outputStream.use { it.write(payload.toString().toByteArray()) }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val json = JSONObject(body)
                    return json.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                }
            } catch (_: Exception) {
                // Fail over to next endpoint
            }
        }
        return null
    }
}
