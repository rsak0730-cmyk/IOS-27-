package com.example.liquidlauncher.state

import android.graphics.Bitmap
import android.media.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MediaPlaybackState(
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val packageName: String = ""
)

data class LiveActivityItem(
    val id: String,
    val appName: String,
    val title: String,
    val subtitle: String,
    val progress: Float? = null,
    val chronometerBase: Long? = null,
    val isOngoing: Boolean = false
)

data class SystemNotificationItem(
    val key: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val isHighRiskScam: Boolean = false
)

object LiquidSystemState {

    private val _mediaState = MutableStateFlow(MediaPlaybackState())
    val mediaState: StateFlow<MediaPlaybackState> = _mediaState.asStateFlow()

    private val _liveActivities = MutableStateFlow<List<LiveActivityItem>>(emptyList())
    val liveActivities: StateFlow<List<LiveActivityItem>> = _liveActivities.asStateFlow()

    private val _notifications = MutableStateFlow<List<SystemNotificationItem>>(emptyList())
    val notifications: StateFlow<List<SystemNotificationItem>> = _notifications.asStateFlow()

    private val _controlCenterVisible = MutableStateFlow(false)
    val controlCenterVisible: StateFlow<Boolean> = _controlCenterVisible.asStateFlow()

    private val _notificationCenterVisible = MutableStateFlow(false)
    val notificationCenterVisible: StateFlow<Boolean> = _notificationCenterVisible.asStateFlow()

    private val _searchOrAskVisible = MutableStateFlow(false)
    val searchOrAskVisible: StateFlow<Boolean> = _searchOrAskVisible.asStateFlow()

    private val _powerOffOverlayVisible = MutableStateFlow(false)
    val powerOffOverlayVisible: StateFlow<Boolean> = _powerOffOverlayVisible.asStateFlow()

    private val _islandAlert = MutableStateFlow<LiveActivityItem?>(null)
    val islandAlert: StateFlow<LiveActivityItem?> = _islandAlert.asStateFlow()

    // 0.05f = Ultra-Clear Crystal, 1.0f = Deep Frosted Glass
    private val _glassFrostLevel = MutableStateFlow(0.45f)
    val glassFrostLevel: StateFlow<Float> = _glassFrostLevel.asStateFlow()

    var activeMediaController: MediaController? = null

    fun updateMedia(newState: MediaPlaybackState, controller: MediaController?) {
        activeMediaController = controller
        _mediaState.value = newState
    }

    fun setControlCenterOpen(open: Boolean) {
        _controlCenterVisible.value = open
        if (open) _notificationCenterVisible.value = false
    }

    fun setNotificationCenterOpen(open: Boolean) {
        _notificationCenterVisible.value = open
        if (open) _controlCenterVisible.value = false
    }

    fun setSearchOrAskOpen(open: Boolean) {
        _searchOrAskVisible.value = open
    }

    fun setPowerOffOverlayOpen(open: Boolean) {
        _powerOffOverlayVisible.value = open
    }

    fun setGlassFrostLevel(value: Float) {
        _glassFrostLevel.value = value.coerceIn(0.05f, 1.0f)
    }

    fun pushIslandNotification(item: LiveActivityItem) {
        _islandAlert.value = item
        if (item.isOngoing) {
            _liveActivities.update { current ->
                (current.filterNot { it.id == item.id } + item).take(4)
            }
        }
    }

    fun addOrUpdateNotification(item: SystemNotificationItem) {
        _notifications.update { list ->
            listOf(item) + list.filterNot { it.key == item.key }.take(39)
        }
    }

    fun removeNotification(key: String) {
        _notifications.update { it.filterNot { item -> item.key == key } }
        _liveActivities.update { it.filterNot { item -> item.id == key } }
        if (_islandAlert.value?.id == key) {
            _islandAlert.value = null
        }
    }

    fun clearAllNotifications() {
        _notifications.value = emptyList()
    }

    fun clearTransientAlert() {
        _islandAlert.value = null
    }
}
