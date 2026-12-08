package com.example.cardemo.media

import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import androidx.media.MediaBrowserServiceCompat
import com.example.cardemo.data.audio.AudioFocusLog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * MediaBrowserService: hệ thống (Media Center của AAOS, Android Auto, Assistant) bind vào đây để
 *  1) duyệt thư viện qua onGetRoot/onLoadChildren
 *  2) điều khiển phát qua MediaSession (play/pause/next… từ màn hình, nút vô lăng, giọng nói)
 * UI của AAOS media center là do hệ thống vẽ -> app media KHÔNG cần tự viết activity.
 */
@AndroidEntryPoint
class DemoMediaService : MediaBrowserServiceCompat() {

    @Inject lateinit var focusLog: AudioFocusLog
    @Inject lateinit var catalog: TrackCatalog
    @Inject lateinit var callerValidator: MediaCallerValidator

    private lateinit var session: MediaSessionCompat
    private lateinit var player: TonePlayer
    private lateinit var audioManager: AudioManager

    private var index = 0
    private var resumeOnFocusGain = false
    private var hasFocus = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusLog.add("Focus: GAIN → khôi phục âm lượng")
                hasFocus = true
                player.setDucked(false)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    startPlayback(fromNote = player.currentNote)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Mất hẳn (app nhạc khác bắt đầu phát) -> dừng, không tự phát lại
                focusLog.add("Focus: LOSS → dừng hẳn")
                resumeOnFocusGain = false
                pause(abandonFocus = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Cuộc gọi, trợ lý ảo… -> tạm dừng, phát lại khi GAIN
                focusLog.add("Focus: LOSS_TRANSIENT → tạm dừng")
                resumeOnFocusGain = player.isPlaying
                pause(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Chỉ dẫn đường -> giảm âm lượng (trên AAOS, CarAudioService thường tự duck ở HAL)
                focusLog.add("Focus: LOSS_TRANSIENT_CAN_DUCK → giảm âm lượng")
                player.setDucked(true)
            }
        }
    }

    private val focusRequest: AudioFocusRequestCompat by lazy {
        AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributesCompat.Builder()
                    .setUsage(AudioAttributesCompat.USAGE_MEDIA)
                    .setContentType(AudioAttributesCompat.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
    }

    override fun onCreate() {
        super.onCreate() // Hilt inject field tại đây
        audioManager = getSystemService(AudioManager::class.java)
        player = TonePlayer(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        ) { skip(+1) }

        session = MediaSessionCompat(this, "CarDemoMedia").apply {
            setCallback(sessionCallback)
            isActive = true
        }
        sessionToken = session.sessionToken
        updateMetadata()
        updateState(PlaybackStateCompat.STATE_PAUSED)
    }

    override fun onDestroy() {
        player.stop()
        abandonFocus()
        session.release()
        super.onDestroy()
    }

    // ---------- Browse ----------

    /** null = từ chối kết nối (client không tin cậy). */
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? =
        if (callerValidator.isTrusted(clientPackageName, clientUid)) BrowserRoot(ROOT_ID, null) else null

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        if (parentId != ROOT_ID) {
            result.sendResult(mutableListOf())
            return
        }
        result.sendResult(
            catalog.tracks.map { t ->
                MediaBrowserCompat.MediaItem(
                    MediaDescriptionCompat.Builder().setMediaId(t.id).setTitle(t.title).setSubtitle(t.artist).build(),
                    MediaBrowserCompat.MediaItem.FLAG_PLAYABLE,
                )
            }.toMutableList(),
        )
    }

    // ---------- Session callback (lệnh từ UI hệ thống / nút vô lăng / app) ----------

    private val sessionCallback = object : MediaSessionCompat.Callback() {
        override fun onPlay() = startPlayback(fromNote = player.currentNote)
        override fun onPause() = pause(abandonFocus = false)
        override fun onStop() {
            pause(abandonFocus = true)
            updateState(PlaybackStateCompat.STATE_STOPPED)
        }
        override fun onSkipToNext() = skip(+1)
        override fun onSkipToPrevious() = skip(-1)
        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            val i = catalog.tracks.indexOfFirst { it.id == mediaId }
            if (i >= 0) {
                index = i
                updateMetadata()
                startPlayback(fromNote = 0)
            }
        }
    }

    private fun startPlayback(fromNote: Int) {
        if (!hasFocus) {
            val result = AudioManagerCompat.requestAudioFocus(audioManager, focusRequest)
            if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                focusLog.add("requestAudioFocus bị từ chối (đang có cuộc gọi?)")
                return
            }
            hasFocus = true
            focusLog.add("requestAudioFocus(GAIN, USAGE_MEDIA) → GRANTED")
        }
        session.isActive = true
        val track = catalog.tracks[index]
        player.play(track, fromNote.coerceIn(0, track.notes.size - 1))
        updateState(PlaybackStateCompat.STATE_PLAYING)
    }

    private fun pause(abandonFocus: Boolean) {
        player.stop()
        if (abandonFocus) abandonFocus()
        updateState(PlaybackStateCompat.STATE_PAUSED)
    }

    private fun skip(delta: Int) {
        index = (index + delta).mod(catalog.tracks.size)
        updateMetadata()
        startPlayback(fromNote = 0)
    }

    private fun abandonFocus() {
        if (hasFocus) {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, focusRequest)
            hasFocus = false
            focusLog.add("abandonAudioFocus")
        }
    }

    private fun updateMetadata() {
        val t = catalog.tracks[index]
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, t.id)
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, t.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, t.artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, t.durationMs)
                .build(),
        )
    }

    private fun updateState(state: Int) {
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID,
                )
                .setState(state, player.positionMs, if (state == PlaybackStateCompat.STATE_PLAYING) 1f else 0f)
                .build(),
        )
    }

    companion object {
        const val ROOT_ID = "root"
    }
}
