package dev.victorstein.reycast.android

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import dev.victorstein.reycast.MediaListener

/** Follows the session to show: the first one playing, else the first paused one, else none. */
class MediaWatcher(context: Context, private val onChange: (MediaController?) -> Unit) {
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, MediaListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var current: MediaController? = null
    // Every active session is watched, not just the shown one: a track change passes through BUFFERING,
    // and a session that nobody watches can't announce that it is playing again.
    private var watched: List<MediaController> = emptyList()
    private var started = false
    private var denied = false

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { choose(it.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = choose(watched)
        override fun onMetadataChanged(metadata: MediaMetadata?) = choose(watched)
        override fun onSessionDestroyed() = rechoose()
    }

    fun start() {
        if (started) return
        started = true
        listen()
    }

    /** After a start without notification access, tries again; the desktop calls it every minute. */
    fun retryIfDenied() {
        if (started && denied) listen()
    }

    private fun listen() {
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, handler)
            denied = false
            choose(sessions.getActiveSessions(listener))
        } catch (e: SecurityException) {
            // No notification access yet (installed without scripts/install.sh, or revoked): nothing to show.
            denied = true
            onChange(null)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        if (!denied) sessions.removeOnActiveSessionsChangedListener(sessionsChanged)
        denied = false
        watch(emptyList())
        current = null
    }

    private fun rechoose() {
        val active = try {
            sessions.getActiveSessions(listener)
        } catch (e: SecurityException) {
            emptyList()
        }
        choose(active)
    }

    private fun choose(active: List<MediaController>) {
        if (!started) return
        if (active.map { it.sessionToken } != watched.map { it.sessionToken }) watch(active)
        current = watched.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: watched.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        onChange(current)
    }

    private fun watch(active: List<MediaController>) {
        watched.forEach { it.unregisterCallback(callback) }
        active.forEach { it.registerCallback(callback, handler) }
        watched = active
    }
}
