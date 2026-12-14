package com.alium.launcher.data.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class NotificationSummary(
    val packageName: String,
    val count: Int,
    val latestTitle: String? = null,
    val latestText: String? = null
)

@Immutable
data class ActiveMediaInfo(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean
)

class NotificationBadgeRepository(private val context: Context) {

    private val _badgeMap = MutableStateFlow<Map<String, NotificationSummary>>(emptyMap())
    val badgeMap: StateFlow<Map<String, NotificationSummary>> = _badgeMap.asStateFlow()

    private val _activeMedia = MutableStateFlow<ActiveMediaInfo?>(null)
    val activeMedia: StateFlow<ActiveMediaInfo?> = _activeMedia.asStateFlow()

    private val _isPermissionGranted = MutableStateFlow(checkPermissionGranted())
    val isPermissionGranted: StateFlow<Boolean> = _isPermissionGranted.asStateFlow()

    @Volatile
    private var activeMediaController: MediaController? = null

    fun refreshPermissionState() {
        val granted = checkPermissionGranted()
        _isPermissionGranted.value = granted
        if (!granted) {
            _badgeMap.value = emptyMap()
            _activeMedia.value = null
            activeMediaController = null
        }
    }

    fun checkPermissionGranted(): Boolean {
        val listenerComponent = ComponentName(context, AliumNotificationListenerService::class.java)
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val flattened = listenerComponent.flattenToString()
        val shortFlattened = listenerComponent.flattenToShortString()
        return enabledListeners.split(':').any { entry ->
            entry.equals(flattened, ignoreCase = true) ||
                entry.equals(shortFlattened, ignoreCase = true)
        }
    }

    fun createNotificationAccessIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun updateNotifications(summaries: Map<String, NotificationSummary>) {
        _badgeMap.value = summaries
    }

    internal fun updateActiveMedia(media: ActiveMediaInfo?, controller: MediaController?) {
        _activeMedia.value = media
        activeMediaController = controller
    }

    fun togglePlayPause(): Boolean {
        val controller = activeMediaController ?: return false
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
        return true
    }

    fun skipNext(): Boolean {
        val controller = activeMediaController ?: return false
        controller.transportControls.skipToNext()
        return true
    }

    fun skipPrevious(): Boolean {
        val controller = activeMediaController ?: return false
        controller.transportControls.skipToPrevious()
        return true
    }
}
