package com.alium.launcher.data.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.alium.launcher.AliumApplication

class AliumNotificationListenerService : NotificationListenerService() {

    private val badgeRepository: NotificationBadgeRepository?
        get() = (application as? AliumApplication)?.container?.notificationBadgeRepository

    override fun onListenerConnected() {
        super.onListenerConnected()
        badgeRepository?.refreshPermissionState()
        syncAllNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        badgeRepository?.updateNotifications(emptyMap())
        badgeRepository?.updateActiveMedia(null, null)
        badgeRepository?.refreshPermissionState()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        syncAllNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncAllNotifications()
    }

    private fun syncAllNotifications() {
        val repo = badgeRepository ?: return
        val active = runCatching { activeNotifications }.getOrNull() ?: return

        val grouped = mutableMapOf<String, MutableList<StatusBarNotification>>()
        for (sbn in active) {
            if (sbn.packageName == packageName) continue
            val notification = sbn.notification ?: continue
            val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isGroupSummary) continue
            grouped.getOrPut(sbn.packageName) { mutableListOf() }.add(sbn)
        }

        val summaries = grouped.mapValues { (pkg, list) ->
            val sorted = list.sortedByDescending { it.postTime }
            val latest = sorted.firstOrNull()?.notification
            val totalCount = sorted.sumOf { sbn ->
                val num = sbn.notification?.number ?: 0
                if (num > 0) num else 1
            }.coerceAtLeast(sorted.size)
            val title = latest?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = latest?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            NotificationSummary(
                packageName = pkg,
                count = totalCount,
                latestTitle = title,
                latestText = text
            )
        }

        repo.updateNotifications(summaries)
        syncMediaSession()
    }

    private fun syncMediaSession() {
        val repo = badgeRepository ?: return
        val sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, AliumNotificationListenerService::class.java)
        val controllers = runCatching {
            sessionManager?.getActiveSessions(component)
        }.getOrNull().orEmpty()

        val activeController: MediaController? = controllers.firstOrNull { ctrl ->
            val state = ctrl.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED
        } ?: controllers.firstOrNull()

        if (activeController == null) {
            repo.updateActiveMedia(null, null)
            return
        }

        val metadata = activeController.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: getAppLabel(activeController.packageName)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: getAppLabel(activeController.packageName)

        val isPlaying = activeController.playbackState?.state == PlaybackState.STATE_PLAYING
        repo.updateActiveMedia(
            ActiveMediaInfo(
                packageName = activeController.packageName,
                appLabel = getAppLabel(activeController.packageName),
                title = title,
                artist = artist,
                isPlaying = isPlaying
            ),
            controller = activeController
        )
    }

    private fun getAppLabel(pkg: String): String {
        return runCatching {
            val pm = packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, android.content.pm.PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(pkg)
    }
}
