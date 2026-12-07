package com.example.liquidlauncher.automation

import android.content.Context
import android.content.Intent
import com.example.liquidlauncher.system.PrivilegedSystemController
import kotlinx.coroutines.delay
import org.json.JSONArray

data class ShortcutActionStep(
    val action: String,
    val value: String
)

object LiquidShortcutEngine {

    suspend fun executeJsonWorkflow(context: Context, jsonSteps: String): String {
        return try {
            val array = JSONArray(jsonSteps)
            val log = StringBuilder()

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val step = ShortcutActionStep(
                    action = obj.getString("action").uppercase(),
                    value = obj.getString("value")
                )
                runStep(context, step)
                log.append("• ${step.action} -> ${step.value}\n")
            }
            "Shortcut completed:\n$log"
        } catch (e: Exception) {
            "Workflow error: ${e.message}"
        }
    }

    fun compileNaturalLanguageToJson(description: String): String {
        val d = description.lowercase()
        val steps = mutableListOf<String>()

        if ("study" in d || "focus" in d || "sleep" in d) {
            steps += """{"action":"WIFI","value":"false"}"""
            steps += """{"action":"BLUETOOTH","value":"false"}"""
            steps += """{"action":"BRIGHTNESS","value":"0.15"}"""
        }
        if ("gaming" in d || "game" in d) {
            steps += """{"action":"BRIGHTNESS","value":"0.90"}"""
            steps += """{"action":"BLUETOOTH","value":"true"}"""
        }
        if ("music" in d || "spotify" in d) {
            steps += """{"action":"BLUETOOTH","value":"true"}"""
            steps += """{"action":"LAUNCH_APP","value":"com.spotify.music"}"""
        }
        if ("youtube" in d) {
            steps += """{"action":"WIFI","value":"true"}"""
            steps += """{"action":"LAUNCH_APP","value":"com.google.android.youtube"}"""
        }
        if (steps.isEmpty()) {
            steps += """{"action":"BRIGHTNESS","value":"0.50"}"""
        }
        return "[${steps.joinToString(",")}]"
    }

    private suspend fun runStep(context: Context, step: ShortcutActionStep) {
        when (step.action) {
            "WIFI" -> PrivilegedSystemController.setWifiEnabled(step.value.toBoolean())
            "BLUETOOTH" -> PrivilegedSystemController.setBluetoothEnabled(step.value.toBoolean())
            "DATA" -> PrivilegedSystemController.setMobileDataEnabled(step.value.toBoolean())
            "TORCH" -> PrivilegedSystemController.setTorchEnabled(context, step.value.toBoolean())
            "BRIGHTNESS" -> PrivilegedSystemController.setSystemBrightness(context, step.value.toFloatOrNull() ?: 0.5f)
            "DELAY_MS" -> delay(step.value.toLongOrNull() ?: 500L)
            "LAUNCH_APP" -> {
                context.packageManager.getLaunchIntentForPackage(step.value)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(this)
                }
            }
        }
    }
}
