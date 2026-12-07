package com.example.liquidlauncher.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.ui.components.liquidGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SiriChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String
)

object PersonalContextIndexer {

    fun searchLocalContext(context: Context, query: String): String {
        val results = mutableListOf<String>()
        val q = query.lowercase()

        // 1. Search Captured Notifications
        LiquidSystemState.notifications.value
            .filter {
                it.title.lowercase().contains(q) ||
                    it.text.lowercase().contains(q) ||
                    it.appName.lowercase().contains(q)
            }
            .take(3)
            .forEach { results.add("[Notification - ${it.appName}] ${it.title}: ${it.text}") }

        // 2. Search Upcoming Calendar Events
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            val now = System.currentTimeMillis()
            val cursor = context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(
                    CalendarContract.Events.TITLE,
                    CalendarContract.Events.DTSTART,
                    CalendarContract.Events.EVENT_LOCATION
                ),
                "${CalendarContract.Events.DTSTART} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )
            cursor?.use {
                val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                var count = 0
                while (it.moveToNext() && count < 4) {
                    val title = it.getString(0) ?: ""
                    val start = it.getLong(1)
                    val loc = it.getString(2) ?: ""
                    if ("calendar" in q || "event" in q || "schedule" in q || title.lowercase().contains(q)) {
                        results.add("[Calendar] $title at ${fmt.format(Date(start))} ${if (loc.isNotEmpty()) "($loc)" else ""}")
                        count++
                    }
                }
            }
        }

        // 3. Search Contacts
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    results.add("[Contact] ${it.getString(0)}: ${it.getString(1)}")
                }
            }
        }

        return results.joinToString("\n")
    }
}

@Composable
fun PersistentSiriAppScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember {
        mutableStateListOf(
            SiriChatMessage(
                isUser = false,
                text = "I'm OG. I have offline access to your calendar, notifications, contacts, and Shortcuts. Ask anything or describe a workflow to run."
            )
        )
    }
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1624), Color(0xFF070A10))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Text(
            text = "OG Conversations",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .liquidGlass(
                                RoundedCornerShape(24.dp),
                                tintAlpha = if (msg.isUser) 0.30f else 0.16f
                            )
                            .padding(14.dp)
                    ) {
                        Text(text = msg.text, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Ask OG or \"Create shortcut for...\"", color = Color.White.copy(alpha = 0.5f)) },
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF64D2FF),
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
            ),
            trailingIcon = {
                IconButton(onClick = {
                    val userQuery = input.trim()
                    if (userQuery.isEmpty()) return@IconButton
                    messages.add(SiriChatMessage(isUser = true, text = userQuery))
                    input = ""

                    scope.launch {
                        val reply = LocalSiriBrainRouter.askSiriBrain(context, userQuery, "")
                        messages.add(SiriChatMessage(isUser = false, text = reply))
                    }
                }) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color(0xFF64D2FF))
                }
            }
        )
    }
}
