package com.example.liquidlauncher.ui.physics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.intellij.lang.annotations.Language

val IOS27SquircleShape: Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.24f
    val c = r * 0.55f

    moveTo(r, 0f)
    lineTo(w - r, 0f)
    cubicTo(w - c, 0f, w, c, w, r)
    lineTo(w, h - r)
    cubicTo(w, h - c, w - c, h, w - r, h)
    lineTo(r, h)
    cubicTo(c, h, 0f, h - c, 0f, h - r)
    lineTo(0f, r)
    cubicTo(0f, c, c, 0f, r, 0f)
    close()
}

@Language("AGSL")
private const val LIQUID_GLASS_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float2 tiltOffset;
    uniform float refractionStrength;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / resolution;
        float2 center = float2(0.5, 0.5);
        float2 distFromCenter = uv - center;
        float edgeFactor = pow(length(distFromCenter) * 1.414, 3.0);

        float2 offsetR = distFromCenter * edgeFactor * (refractionStrength * 1.15) + tiltOffset;
        float2 offsetG = distFromCenter * edgeFactor * refractionStrength + tiltOffset;
        float2 offsetB = distFromCenter * edgeFactor * (refractionStrength * 0.85) + tiltOffset;

        half r = content.eval(clamp(fragCoord - offsetR * resolution, float2(0.0), resolution)).r;
        half g = content.eval(clamp(fragCoord - offsetG * resolution, float2(0.0), resolution)).g;
        half b = content.eval(clamp(fragCoord - offsetB * resolution, float2(0.0), resolution)).b;
        half a = content.eval(fragCoord).a;

        return half4(r, g, b, a);
    }
"""

@Composable
fun rememberGyroscopeTilt(): Pair<Float, Float> {
    val context = LocalContext.current
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                tiltX = (event.values[1] * 0.04f).coerceIn(-0.03f, 0.03f)
                tiltY = (event.values[0] * 0.04f).coerceIn(-0.03f, 0.03f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }
    return tiltX to tiltY
}

fun Modifier.opticalLiquidGlass(
    refractionStrength: Float = 0.045f
): Modifier = composed {
    val (tiltX, tiltY) = rememberGyroscopeTilt()

    val shaderModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(LIQUID_GLASS_AGSL) }
        Modifier.graphicsLayer {
            shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("tiltOffset", tiltX, tiltY)
            shader.setFloatUniform("refractionStrength", refractionStrength)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    } else {
        Modifier
    }

    this
        .then(shaderModifier)
        .drawWithContent {
            drawContent()
            val lightStart = Offset(size.width * (0.2f + tiltX * 8f), 0f)
            val lightEnd = Offset(size.width * (0.8f - tiltX * 8f), size.height)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.40f)
                    ),
                    start = lightStart,
                    end = lightEnd
                ),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
}

enum class IconThemeMode { STANDARD, DARK_GLASS, TINTED_MONOCHROME }

object LiquidIconProcessor {
    fun renderStyledIcon(
        drawable: Drawable,
        mode: IconThemeMode,
        tintColor: Int = android.graphics.Color.CYAN,
        sizePx: Int = 128
    ): ImageBitmap {
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            when (mode) {
                IconThemeMode.STANDARD -> {
                    drawable.setBounds(0, 0, sizePx, sizePx)
                    drawable.draw(canvas)
                }
                IconThemeMode.DARK_GLASS -> {
                    canvas.drawColor(android.graphics.Color.argb(225, 18, 22, 30))
                    val fg = drawable.foreground
                    fg?.setBounds(-sizePx / 6, -sizePx / 6, sizePx + sizePx / 6, sizePx + sizePx / 6)
                    fg?.draw(canvas)
                }
                IconThemeMode.TINTED_MONOCHROME -> {
                    canvas.drawColor(android.graphics.Color.argb(190, 14, 18, 24))
                    val fgBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                    val fgCanvas = Canvas(fgBitmap)
                    val fg = drawable.foreground
                    fg?.setBounds(-sizePx / 6, -sizePx / 6, sizePx + sizePx / 6, sizePx + sizePx / 6)
                    fg?.draw(fgCanvas)

                    val paint = Paint().apply {
                        val desat = ColorMatrix().apply { setSaturation(0f) }
                        colorFilter = ColorMatrixColorFilter(desat)
                        alpha = 240
                    }
                    canvas.drawBitmap(fgBitmap, 0f, 0f, paint)
                    canvas.drawColor(
                        android.graphics.Color.argb(
                            95,
                            android.graphics.Color.red(tintColor),
                            android.graphics.Color.green(tintColor),
                            android.graphics.Color.blue(tintColor)
                        ),
                        android.graphics.PorterDuff.Mode.SRC_ATOP
                    )
                }
            }
        } else {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
        }

        return output.asImageBitmap()
    }
}
