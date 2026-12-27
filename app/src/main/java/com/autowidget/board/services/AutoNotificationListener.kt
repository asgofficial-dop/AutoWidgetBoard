package com.autowidget.board.services

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.autowidget.board.data.GoogleMapsNavState
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.MusicState

/**
 * Listens to:
 * 1) Active MediaSessions (Spotify, YT Music, Apple Music, etc.) for real-time album art,
 *    metadata, progress, and Play/Pause/Next/Prev controls.
 * 2) Google Maps active navigation notifications for live turn-by-turn overlay on the Mini-Map.
 */
class AutoNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestMediaController(controllers)
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMusicFromController(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMusicFromController(activeController)
        }

        override fun onSessionDestroyed() {
            refreshActiveMediaSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        LiveDashboardHub.updatePermissions { it.copy(hasNotificationAccess = true) }

        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, AutoNotificationListener::class.java)
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component, mainHandler)
        }

        LiveDashboardHub.onMediaTogglePlayPause = {
            val ctrl = activeController
            val state = ctrl?.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                ctrl.transportControls?.pause()
            } else {
                ctrl?.transportControls?.play()
            }
        }
        LiveDashboardHub.onMediaSkipNext = { activeController?.transportControls?.skipToNext() }
        LiveDashboardHub.onMediaSkipPrevious = { activeController?.transportControls?.skipToPrevious() }

        refreshActiveMediaSessions()
        scanExistingMapsNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        LiveDashboardHub.updatePermissions { it.copy(hasNotificationAccess = false) }
        detachMediaController()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
    }

    override fun onDestroy() {
        detachMediaController()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == GOOGLE_MAPS_PACKAGE) {
            parseGoogleMapsNotification(sbn)
        } else {
            refreshActiveMediaSessions()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == GOOGLE_MAPS_PACKAGE) {
            val stillHasMaps = runCatching {
                activeNotifications?.any { it.packageName == GOOGLE_MAPS_PACKAGE && isLikelyNavigation(it) } == true
            }.getOrDefault(false)
            if (!stillHasMaps) {
                LiveDashboardHub.updateGoogleMapsNav(GoogleMapsNavState(isActive = false))
            }
        } else {
            refreshActiveMediaSessions()
        }
    }

    private fun refreshActiveMediaSessions() {
        val component = ComponentName(this, AutoNotificationListener::class.java)
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(component)
        }.getOrNull()
        bindBestMediaController(controllers)
    }

    private fun bindBestMediaController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            detachMediaController()
            LiveDashboardHub.updateMusic(MusicState())
            return
        }

        // Prefer actively playing session, else first session with metadata
        val best = controllers.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull {
            it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.isNotBlank() == true
        } ?: controllers.first()

        if (best.sessionToken != activeController?.sessionToken) {
            detachMediaController()
            activeController = best
            best.registerCallback(mediaCallback, mainHandler)
        }
        publishMusicFromController(best)
    }

    private fun detachMediaController() {
        runCatching { activeController?.unregisterCallback(mediaCallback) }
        activeController = null
    }

    private fun publishMusicFromController(controller: MediaController?) {
        if (controller == null) {
            LiveDashboardHub.updateMusic(MusicState())
            return
        }
        val meta = controller.metadata
        val pb = controller.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Unknown Track"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val pos = pb?.position ?: 0L
        val playing = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING
        val sourceLabel = resolveAppName(controller.packageName)

        LiveDashboardHub.updateMusic(
            MusicState(
                isPlaying = playing,
                title = title,
                artist = artist.ifBlank { sourceLabel },
                album = album,
                sourceApp = sourceLabel,
                durationMs = duration.coerceAtLeast(0L),
                positionMs = pos.coerceAtLeast(0L),
                positionUpdatedAtMs = System.currentTimeMillis(),
                albumArt = art,
                hasActiveSession = true
            )
        )
    }

    private fun scanExistingMapsNotifications() {
        val mapsNotifications = runCatching {
            activeNotifications?.filter { it.packageName == GOOGLE_MAPS_PACKAGE }
        }.getOrNull().orEmpty()
        mapsNotifications.forEach { parseGoogleMapsNotification(it) }
    }

    private fun isLikelyNavigation(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        val cat = n.category
        return cat == Notification.CATEGORY_NAVIGATION ||
            sbn.isOngoing && (n.extras.getCharSequence(Notification.EXTRA_TITLE)?.isNotBlank() == true)
    }

    private fun parseGoogleMapsNotification(sbn: StatusBarNotification) {
        if (!isLikelyNavigation(sbn)) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        // Heuristic split: Google Maps often posts "300 m - Turn right" or title="Turn right onto..." subText="12 min • 4.2 km"
        val distanceRegex = Regex("""(\d+(?:\.\d+)?\s?(?:m|km|ft|mi))""", RegexOption.IGNORE_CASE)
        val distMatch = distanceRegex.find(title) ?: distanceRegex.find(text)
        val distanceText = distMatch?.value.orEmpty()

        val iconBmp = extractLargeIcon(sbn.notification)

        LiveDashboardHub.updateGoogleMapsNav(
            GoogleMapsNavState(
                isActive = true,
                maneuverTitle = title.ifBlank { bigText.ifBlank { "Navigating" } },
                roadSubtitle = text.ifBlank { bigText },
                etaLine = subText,
                distanceText = distanceText,
                icon = iconBmp,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun extractLargeIcon(notification: Notification): Bitmap? {
        return runCatching {
            val icon = notification.getLargeIcon()
            val drawable = icon?.loadDrawable(this) ?: return null
            drawableToBitmap(drawable, 96)
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, maxSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSize) ?: maxSize
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSize) ?: maxSize
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }

    private fun resolveAppName(packageName: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse { packageName.substringAfterLast('.') }
    }

    companion object {
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

        fun isEnabled(context: Context): Boolean {
            return NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        }
    }
}
