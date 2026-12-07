package com.example.liquidlauncher.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.liquidlauncher.state.LiquidSystemState
import com.example.liquidlauncher.state.LiveActivityItem
import com.example.liquidlauncher.state.MediaPlaybackState
import com.example.liquidlauncher.state.SystemNotificationItem
import com.example.liquidlauncher.utils.PrivacyShieldUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LiquidNotificationService : NotificationListenerService() {

    private lateinit var mediaSessionManager: MediaSessionManager
    private var currentController: MediaController? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var alertDismissJob: Job? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindPrimaryMediaController(controllers)
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            syncMediaState(currentController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            syncMediaState(currentController)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val componentName = ComponentName(this, LiquidNotificationService::class.java)

        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsListener, componentName)
            bindPrimaryMediaController(mediaSessionManager.getActiveSessions(componentName))
        } catch (_: SecurityException) {
            // Requires BIND_NOTIFICATION_LISTENER_SERVICE
        }
    }

    private fun bindPrimaryMediaController(controllers: List<MediaController>?) {
        currentController?.unregisterCallback(mediaCallback)
        val primary = controllers?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers?.firstOrNull()

        currentController = primary
        primary?.registerCallback(mediaCallback)
        syncMediaState(primary)
    }

    private fun syncMediaState(controller: MediaController?) {
        if (controller == null) {
            LiquidSystemState.updateMedia(MediaPlaybackState(), null)
            return
        }
        val meta = controller.metadata
        val playback = controller.playbackState

        val state = MediaPlaybackState(
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown Track",
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            albumArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            positionMs = playback?.position ?: 0L,
            packageName = controller.packageName
        )
        LiquidSystemState.updateMedia(state, controller)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if (sbn.packageName == packageName) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val appLabel = sbn.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressVal = extras.getInt(Notification.EXTRA_PROGRESS, 0)

        val isScamRisk = PrivacyShieldUtils.isPotentialImpersonationScam(title, text)

        LiquidSystemState.addOrUpdateNotification(
            SystemNotificationItem(
                key = sbn.key,
                appName = appLabel,
                title = title,
                text = text,
                timestamp = sbn.postTime,
                isHighRiskScam = isScamRisk
            )
        )

        // Screen-Sharing / Recording Privacy Shield: suppress Dynamic Island banner during screen share
        if (PrivacyShieldUtils.isScreenBeingRecordedOrShared(this)) return

        val liveItem = LiveActivityItem(
            id = sbn.key,
            appName = appLabel,
            title = if (isScamRisk) "⚠️ Potential Scam: $title" else title,
            subtitle = text,
            progress = if (progressMax > 0) progressVal.toFloat() / progressMax else null,
            chronometerBase = if (extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) notification.`when` else null,
            isOngoing = isOngoing
        )

        LiquidSystemState.pushIslandNotification(liveItem)

        if (!isOngoing) {
            alertDismissJob?.cancel()
            alertDismissJob = serviceScope.launch {
                delay(4200L)
                LiquidSystemState.clearTransientAlert()
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { LiquidSystemState.removeNotification(it) }
    }

    override fun onDestroy() {
        currentController?.unregisterCallback(mediaCallback)
        mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        super.onDestroy()
    }
}
