package com.example.cardemo.data.audio

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import com.example.cardemo.media.TonePlayer
import com.example.cardemo.media.TrackCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Nhật ký audio focus, dùng chung giữa DemoMediaService và UI (cùng process). */
@Singleton
class AudioFocusLog @Inject constructor() {
    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    fun add(message: String) =
        _entries.update { (listOf("${LocalTime.now().format(FORMAT)}  $message") + it).take(MAX_ENTRIES) }

    private companion object {
        const val MAX_ENTRIES = 30
        val FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}

interface AudioRepository {
    val focusLog: StateFlow<List<String>>

    /**
     * Thiết bị output mà user hiện tại thấy. Trên AAOS là các BUS (vd "bus0_media_out")
     * của audio zone gán cho user / ghế đang chạy app.
     */
    fun outputDevices(): List<String>

    /** Phát âm báo dẫn đường để thấy audio focus / ducking. */
    fun playNavigationPrompt()
}

/**
 * Audio zone: mỗi zone là một nhóm loa / tai nghe (zone 0 = loa chính, zone 1 = tai nghe ghế sau…).
 * CarAudioService tự định tuyến: UID → user → occupant zone → audio zone; trong zone: usage → volume group → BUS.
 * App bên thứ ba không chọn loa – chỉ cần đặt AudioAttributes.usage đúng và chạy dưới user của ghế.
 */
class CarAudioRepository @Inject constructor(
    private val audioManager: AudioManager,
    private val log: AudioFocusLog,
    private val catalog: TrackCatalog,
) : AudioRepository {

    override val focusLog: StateFlow<List<String>> = log.entries

    override fun outputDevices(): List<String> =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { d ->
            val type = if (d.type == AudioDeviceInfo.TYPE_BUS) "BUS" else "TYPE_${d.type}"
            "$type · ${d.address.ifEmpty { "-" }}"
        }

    /**
     * Mô phỏng app dẫn đường: GAIN_TRANSIENT_MAY_DUCK + USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
     * -> app nhạc nhận LOSS_TRANSIENT_CAN_DUCK; phát xong abandon -> app nhạc nhận lại GAIN.
     */
    override fun playNavigationPrompt() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()
        if (audioManager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            log.add("[Nav] focus bị từ chối")
            return
        }
        log.add("[Nav] requestAudioFocus(GAIN_TRANSIENT_MAY_DUCK, NAVIGATION_GUIDANCE)")
        lateinit var player: TonePlayer
        player = TonePlayer(attrs) {
            player.stop()
            audioManager.abandonAudioFocusRequest(request)
            log.add("[Nav] xong → abandonAudioFocus")
        }
        player.play(catalog.navPrompt)
    }
}
