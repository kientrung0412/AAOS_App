package com.example.cardemo.data.media

import android.content.ComponentName
import android.content.Context
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.PlaybackStateCompat
import com.example.cardemo.media.DemoMediaService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class MediaItemUi(val id: String, val title: String, val subtitle: String)

data class MediaClientState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "–",
    val artist: String = "",
    val library: List<MediaItemUi> = emptyList(),
)

/** Phía client của MediaSession – giống cách Media Center của AAOS điều khiển app. */
interface MediaClient {
    val state: StateFlow<MediaClientState>
    fun connect()
    fun disconnect()
    fun playPause()
    fun next()
    fun previous()
    fun play(mediaId: String)
}

class MediaBrowserClient @Inject constructor(
    @ApplicationContext private val context: Context,
) : MediaClient {

    private val _state = MutableStateFlow(MediaClientState())
    override val state: StateFlow<MediaClientState> = _state.asStateFlow()

    private var controller: MediaControllerCompat? = null

    private val controllerCallback = object : MediaControllerCompat.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackStateCompat?) = applyPlayback(state)
        override fun onMetadataChanged(metadata: MediaMetadataCompat?) = applyMetadata(metadata)
    }

    private val subscriptionCallback = object : MediaBrowserCompat.SubscriptionCallback() {
        override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowserCompat.MediaItem>) {
            _state.update { s ->
                s.copy(
                    library = children.mapNotNull { item ->
                        val id = item.mediaId ?: return@mapNotNull null
                        MediaItemUi(id, item.description.title?.toString().orEmpty(), item.description.subtitle?.toString().orEmpty())
                    },
                )
            }
        }
    }

    private lateinit var browser: MediaBrowserCompat

    private val connectionCallback = object : MediaBrowserCompat.ConnectionCallback() {
        override fun onConnected() {
            val c = MediaControllerCompat(context, browser.sessionToken)
            c.registerCallback(controllerCallback)
            controller = c
            _state.update { it.copy(connected = true) }
            applyPlayback(c.playbackState)
            applyMetadata(c.metadata)
            browser.subscribe(browser.root, subscriptionCallback)
        }

        override fun onConnectionSuspended() = _state.update { it.copy(connected = false) }
        override fun onConnectionFailed() = _state.update { it.copy(connected = false) }
    }

    init {
        browser = MediaBrowserCompat(context, ComponentName(context, DemoMediaService::class.java), connectionCallback, null)
    }

    private fun applyPlayback(state: PlaybackStateCompat?) =
        _state.update { it.copy(isPlaying = state?.state == PlaybackStateCompat.STATE_PLAYING) }

    private fun applyMetadata(metadata: MediaMetadataCompat?) = _state.update {
        it.copy(
            title = metadata?.getString(MediaMetadataCompat.METADATA_KEY_TITLE) ?: "–",
            artist = metadata?.getString(MediaMetadataCompat.METADATA_KEY_ARTIST).orEmpty(),
        )
    }

    override fun connect() {
        if (!browser.isConnected) runCatching { browser.connect() }
    }

    override fun disconnect() {
        controller?.unregisterCallback(controllerCallback)
        controller = null
        if (browser.isConnected) browser.disconnect()
        _state.update { it.copy(connected = false) }
    }

    override fun playPause() {
        val controls = controller?.transportControls ?: return
        if (_state.value.isPlaying) controls.pause() else controls.play()
    }

    override fun next() {
        controller?.transportControls?.skipToNext()
    }

    override fun previous() {
        controller?.transportControls?.skipToPrevious()
    }

    override fun play(mediaId: String) {
        controller?.transportControls?.playFromMediaId(mediaId, null)
    }
}
