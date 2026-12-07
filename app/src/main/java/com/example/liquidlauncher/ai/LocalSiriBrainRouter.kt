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

    // Direct cardless Hugging Face mirror of compact INT4 MediaPipe Gemma-2B (fits comfortably in 4GB/6GB RAM)
    const val DEFAULT_MODEL_URL =
        "https://huggingface.co/litert-community/Gemma2-2B-IT/resolve/main/gemma2-2b-it-gpu-int4.bin"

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
        _isModelInstalled.value = file.exists() && file.length() > 50_000_000L
    }

    /**
     * Downloads and installs the quantized local OG model directly into app storage.
     */
    suspend fun downloadAndInstallModel(
        context: Context,
        sourceUrl: String = DEFAULT_MODEL_URL
    ): Boolean = withContext(Dispatchers.IO) {
        val targetFile = getModelFile(context)
        val tempFile = File(context.filesDir, "$MODEL_FILENAME.tmp")
        try {
            _downloadProgress.value = 0.01f
            _statusMessage.value = "Connecting to model mirror..."

            val conn = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
            }
            conn.connect()

            val totalBytes = conn.contentLengthLong.coerceAtLeast(1L)
            var downloadedBytes = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(65536)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        _downloadProgress.value = (downloadedBytes.toFloat() / totalBytes).coerceIn(0.01f, 0.99f)
                    }
                }
            }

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

    /**
     * Imports a local .task or .bin LLM file already saved on your phone's internal storage.
     */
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
            _statusMessage.value = "OG running in lightweight fallback mode"
        }
    }

    /**
     * Runs 100% on-device inference as "OG" with zero API keys.
     */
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
                append("<start_of_turn>user\n")
                append("You are OG, a fast, helpful on-device AI assistant running inside iOS 27 Liquid OS.\n")
                append("If the user asks to control device settings (Wi-Fi, Bluetooth, Data, Brightness, Torch) or open an app, reply ONLY with JSON:\n")
                append("[{\"action\":\"WIFI|BLUETOOTH|DATA|BRIGHTNESS|TORCH|LAUNCH_APP\",\"value\":\"...\"}]\n")
                append("Otherwise answer clearly and concisely in 1-3 sentences.\n\n")
                if (onscreenText.isNotBlank()) append("Screen text: ${onscreenText.take(900)}\n")
                if (personalHits.isNotBlank()) append("Personal data:\n$personalHits\n")
                append("User: $userPrompt<end_of_turn>\n<start_of_turn>model\n")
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

        // Instant offline fallback if user skips downloading the 1.5GB neural weights
        if (personalHits.isNotBlank()) {
            return@withContext "OG found in your records:\n$personalHits"
        }
        val fallbackJson = LiquidShortcutEngine.compileNaturalLanguageToJson(userPrompt)
        return@withContext LiquidShortcutEngine.executeJsonWorkflow(context, fallbackJson)
    }
}
