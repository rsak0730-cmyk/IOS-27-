package com.example.liquidlauncher.apps

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ui.components.liquidGlass
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class LiquidWalletPass(
    val issuer: String,
    val memberId: String,
    val rawBarcodeValue: String
)

object VisualIntelligenceAnalyzer {

    suspend fun analyzeCapturedFrame(bitmap: Bitmap): Pair<String, LiquidWalletPass?> {
        val image = InputImage.fromBitmap(bitmap, 0)

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val ocrText = runCatching { recognizer.process(image).await().text }.getOrDefault("")

        val scanner = BarcodeScanning.getClient()
        val barcodes = runCatching { scanner.process(image).await() }.getOrDefault(emptyList())
        val firstCode = barcodes.firstOrNull()?.rawValue

        val pass = if (firstCode != null) {
            LiquidWalletPass(
                issuer = ocrText.lines().firstOrNull { it.isNotBlank() } ?: "Scanned Pass",
                memberId = firstCode.take(16),
                rawBarcodeValue = firstCode
            )
        } else null

        return ocrText to pass
    }

    fun exportTextToCalendarEvent(context: Context, title: String, description: String) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.take(60))
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun exportTextToContact(context: Context, name: String, phoneOrEmail: String) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, name)
            if ("@" in phoneOrEmail) {
                putExtra(ContactsContract.Intents.Insert.EMAIL, phoneOrEmail)
            } else {
                putExtra(ContactsContract.Intents.Insert.PHONE, phoneOrEmail)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
fun VisualIntelligenceResultCard(
    capturedBitmap: Bitmap
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var extractedText by remember { mutableStateOf("Tap Scan to run Siri Visual Intelligence") }
    var detectedPass by remember { mutableStateOf<LiquidWalletPass?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(28.dp), tintAlpha = 0.24f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Visual Intelligence", color = Color(0xFF64D2FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(extractedText.take(220), color = Color.White, fontSize = 13.sp)

        detectedPass?.let { pass ->
            Text(
                text = "Wallet Pass Detected: ${pass.issuer} (${pass.memberId})",
                color = Color(0xFF30D158),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    val (text, pass) = VisualIntelligenceAnalyzer.analyzeCapturedFrame(capturedBitmap)
                    extractedText = text.ifBlank { "No text detected." }
                    detectedPass = pass
                }
            }) {
                Text("Scan Frame")
            }
            Button(onClick = {
                VisualIntelligenceAnalyzer.exportTextToCalendarEvent(
                    context,
                    extractedText.lines().firstOrNull() ?: "Scanned Event",
                    extractedText
                )
            }) {
                Text("Add to Calendar")
            }
        }
    }
}
