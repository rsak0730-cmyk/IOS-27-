package com.example.liquidlauncher.ime

import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ui.components.liquidGlass

object InputConnectionWritingTools {

    fun transformCurrentField(
        ic: InputConnection?,
        transform: (String) -> String
    ) {
        if (ic == null) return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)?.text?.toString() ?: return
        if (extracted.isBlank()) return

        val updated = transform(extracted)
        ic.beginBatchEdit()
        ic.setSelection(0, extracted.length)
        ic.commitText(updated, 1)
        ic.endBatchEdit()
    }

    fun quickProofread(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        val capitalized = trimmed.replaceFirstChar { it.uppercase() }
        return if (capitalized.lastOrNull() in listOf('.', '!', '?')) capitalized else "$capitalized."
    }

    fun makeFormal(raw: String): String {
        return quickProofread(raw)
            .replace("u ", "you ", ignoreCase = true)
            .replace("ur ", "your ", ignoreCase = true)
            .replace("pls", "please", ignoreCase = true)
            .replace("thx", "thank you", ignoreCase = true)
    }
}

@Composable
fun KeyboardWritingToolsChips(
    inputConnectionProvider: () -> InputConnection?
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "Proofread" to InputConnectionWritingTools::quickProofread,
            "Formal" to InputConnectionWritingTools::makeFormal
        ).forEach { (label, fn) ->
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .liquidGlass(CircleShape, tintAlpha = 0.22f)
                    .clickable {
                        InputConnectionWritingTools.transformCurrentField(inputConnectionProvider(), fn)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = label,
                    tint = Color(0xFFBF5AF2),
                    modifier = Modifier.size(14.dp)
                )
                Text(text = label, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}
