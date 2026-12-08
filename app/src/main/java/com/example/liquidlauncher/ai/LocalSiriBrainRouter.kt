package com.example.liquidlauncher.ai

import android.content.Context
import android.net.Uri
import com.example.liquidlauncher.automation.LiquidShortcutEngine
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object LocalSiriBrainRouter {

    private const val MODEL_FILENAME = "og_local_model.task"

    // Ungated public LiteRT MediaPipe .task model (~500MB, fast on Galaxy A14 5G, zero API keys/tokens)
    const val DEFAULT_MODEL_URL =
        "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"

    private var llmInstance: LlmInference? = null

    private val _isModelInstalled = MutableStateFlow(false)
    val isModelInstalled = _isModelInstalled.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Float?>(null)
    val downloadProgress = _downloadProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow("OG Local Core Ready")
    val statusMessage = _statusMessage.asStateFlow()

    fun getModelFile(context: Context): File = File(context.filesDir, MODEL_FILENAME)

    fun refreshInstallationState(context: Context) {
        val file = getModelFile(context)
        _isModelInstalled.value = file.exists() && file.length() > 20_000_000L
        if (_isModelInstalled.value && llmInstance == null) {
            _statusMessage.value = "OG Model Installed (100% Offline)"
        }
    }

    suspend fun downloadAndInstallModel(
        context: Context,
        sourceUrl: String = DEFAULT_MODEL_URL
    ): Boolean = withContext(Dispatchers.IO) {
        val targetFile = getModelFile(context)
        val tempFile = File(context.filesDir, "$MODEL_FILENAME.tmp")
        try {
            _downloadProgress.value = 0.01f
            _statusMessage.value = "Connecting to ungated model server..."

            var currentUrl = sourceUrl
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android 15)")
                }
                conn.connect()
                val code = conn.responseCode
                if (code in 301..308 && redirects < 5) {
                    val location = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), location).toString()
                    conn.disconnect()
                    redirects++
                } else {
                    break
                }
            }

            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode} from server")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(1L)
            var downloadedBytes = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(65536)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        _downloadProgress.value =
                            (downloadedBytes.toFloat() / totalBytes).coerceIn(0.01f, 0.99f)
                    }
                }
            }
            conn.disconnect()

            if (targetFile.exists()) targetFile.delete()
            tempFile.renameTo(targetFile)

            _downloadProgress.value = null
            _isModelInstalled.value = true
            _statusMessage.value = "Initializing OG Neural Core..."
            initializeEngine(context)
            true
        } catch (e: Exception) {
            tempFile.delete()
            _downloadProgress.value = null
            _statusMessage.value = "Download failed: ${e.message}"
            false
        }
    }

    suspend fun importLocalModelFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            _downloadProgress.value = 0.5f
            _statusMessage.value = "Importing local model into OG..."
            val targetFile = getModelFile(context)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output, bufferSize = 65536)
                }
            }
            _downloadProgress.value = null
            _isModelInstalled.value = true
            initializeEngine(context)
            true
        } catch (e: Exception) {
            _downloadProgress.value = null
            _statusMessage.value = "Import failed: ${e.message}"
            false
        }
    }

    suspend fun initializeEngine(context: Context) = withContext(Dispatchers.IO) {
        if (llmInstance != null) return@withContext
        val file = getModelFile(context)
        if (!file.exists()) return@withContext

        runCatching {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(512)
                .build()
            llmInstance = LlmInference.createFromOptions(context, options)
            _statusMessage.value = "OG Local AI Online (100% Offline)"
        }.onFailure {
            _statusMessage.value = "OG running in lightweight shortcut mode"
        }
    }

    suspend fun askSiriBrain(
        context: Context,
        userPrompt: String,
        onscreenText: String
    ): String = withContext(Dispatchers.IO) {
        val personalHits = PersonalContextIndexer.searchLocalContext(context, userPrompt)

        if (llmInstance == null && getModelFile(context).exists()) {
            initializeEngine(context)
        }

        val engine = llmInstance
        if (engine != null) {
            val formattedPrompt = buildString {
                append("You are OG, a concise on-device AI assistant inside iOS 27 Liquid OS.\n")
                append("If asked to toggle Wi-Fi, Bluetooth, Data, Brightness, Torch, or open an app, reply ONLY with JSON:\n")
                append("[{\"action\":\"WIFI|BLUETOOTH|DATA|BRIGHTNESS|TORCH|LAUNCH_APP\",\"value\":\"...\"}]\n")
                if (onscreenText.isNotBlank()) append("Screen: ${onscreenText.take(800)}\n")
                if (personalHits.isNotBlank()) append("Records:\n$personalHits\n")
                append("User: $userPrompt\nOG:")
            }

            val response = runCatching { engine.generateResponse(formattedPrompt) }.getOrNull()
            if (!response.isNullOrBlank()) {
                val cleaned = response.trim()
                if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
                    return@withContext LiquidShortcutEngine.executeJsonWorkflow(context, cleaned)
                }
                return@withContext cleaned
            }
        }

        if (personalHits.isNotBlank()) {
            return@withContext "OG found in your records:\n$personalHits"
        }
        val fallbackJson = LiquidShortcutEngine.compileNaturalLanguageToJson(userPrompt)
        return@withContext LiquidShortcutEngine.executeJsonWorkflow(context, fallbackJson)
    }
}
