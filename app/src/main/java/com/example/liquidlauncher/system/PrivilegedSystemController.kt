package com.example.liquidlauncher.system

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.Settings
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader

object PrivilegedSystemController {

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Invokes Shizuku's newProcess via reflection (required on Shizuku API 13+)
     * to run shell commands with UID 2000 privileges without AIDL boilerplate.
     */
    fun runPrivilegedCommand(command: String): String {
        if (!isShizukuReady()) return "Shizuku not authorized"
        return try {
            val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
            }

            val process = newProcessMethod.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as ShizukuRemoteProcess

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            process.waitFor()
            process.destroy()
            output
        } catch (e: Exception) {
            e.cause?.message ?: e.message ?: "Command failed"
        }
    }

    fun setWifiEnabled(enabled: Boolean) {
        val state = if (enabled) "enabled" else "disabled"
        runPrivilegedCommand("cmd wifi set-wifi-enabled $state")
    }

    fun setBluetoothEnabled(enabled: Boolean) {
        val state = if (enabled) "enable" else "disable"
        runPrivilegedCommand("cmd bluetooth_manager $state")
    }

    fun setMobileDataEnabled(enabled: Boolean) {
        val state = if (enabled) "enable" else "disable"
        runPrivilegedCommand("svc data $state")
    }

    fun setGlobalImmersiveStatusBar(hideSystemStatusBar: Boolean) {
        val value = if (hideSystemStatusBar) "immersive.status=*" else "null"
        runPrivilegedCommand("settings put global policy_control $value")
    }

    fun setSystemBrightness(context: Context, fraction: Float) {
        if (!Settings.System.canWrite(context)) {
            runPrivilegedCommand("pm grant ${context.packageName} android.permission.WRITE_SETTINGS")
        }
        if (Settings.System.canWrite(context)) {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val brightnessInt = (fraction.coerceIn(0.01f, 1f) * 255).toInt()
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                brightnessInt
            )
        }
    }

    fun setTorchEnabled(context: Context, enabled: Boolean) {
        runCatching {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            cameraManager.setTorchMode(cameraId, enabled)
        }
    }
}
