package com.example.cardemo.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    /** Nốt MIDI, mỗi nốt dài NOTE_MS. */
    val notes: IntArray,
) {
    val durationMs: Long get() = notes.size * TonePlayer.NOTE_MS
}

/** 30 "bài hát" sinh bằng thuật toán -> không cần file nhạc, đủ dài để demo LIMIT_CONTENT. */
@Singleton
class TrackCatalog @Inject constructor() {
    private val pentatonic = intArrayOf(60, 62, 64, 67, 69, 72, 74, 76)
    private val artists = listOf("Synth Highway", "Night Drive", "Tone Garage")

    val tracks: List<Track> = (1..30).map { i ->
        val rnd = java.util.Random(i.toLong())
        Track(
            id = "track_$i",
            title = "Giai điệu số $i",
            artist = artists[i % artists.size],
            notes = IntArray(48) { pentatonic[rnd.nextInt(pentatonic.size)] },
        )
    }

    /** Âm báo dẫn đường ngắn. */
    val navPrompt = Track("nav", "Rẽ phải sau 200 m", "Navigation", intArrayOf(79, 84, 79, 84))
}

/**
 * Phát giai điệu sóng sin bằng AudioTrack.
 * AudioAttributes.usage quyết định trên AAOS âm thanh đi ra BUS nào
 * (car_audio_configuration.xml: usage -> volume group -> bus của từng audio zone).
 */
class TonePlayer(
    private val attributes: AudioAttributes,
    private val onCompletion: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var playing = false
    @Volatile private var volume = 1f
    @Volatile var currentNote = 0
        private set
    private var audioTrack: AudioTrack? = null
    private var worker: Thread? = null

    val positionMs: Long get() = currentNote * NOTE_MS
    val isPlaying: Boolean get() = playing

    fun play(track: Track, fromNote: Int = 0) {
        stop()
        val minBuffer = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val at = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuffer * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        audioTrack = at
        at.setVolume(volume)
        at.play()
        playing = true
        currentNote = fromNote

        worker = thread(name = "TonePlayer") {
            val samplesPerNote = (SAMPLE_RATE * NOTE_MS / 1000).toInt()
            val buffer = ShortArray(samplesPerNote)
            while (playing && currentNote < track.notes.size) {
                val freq = 440.0 * 2.0.pow((track.notes[currentNote] - 69) / 12.0)
                for (i in buffer.indices) {
                    val envelope = 1.0 - i.toDouble() / buffer.size // nốt tắt dần
                    buffer[i] = (sin(2 * PI * freq * i / SAMPLE_RATE) * envelope * 0.3 * Short.MAX_VALUE).toInt().toShort()
                }
                at.write(buffer, 0, buffer.size)
                if (playing) currentNote++
            }
            if (playing) {
                playing = false
                mainHandler.post { onCompletion() }
            }
        }
    }

    fun setDucked(ducked: Boolean) {
        volume = if (ducked) 0.2f else 1f
        audioTrack?.setVolume(volume)
    }

    fun stop() {
        playing = false
        worker?.join(500)
        worker = null
        audioTrack?.run {
            runCatching { pause(); flush(); release() }
        }
        audioTrack = null
    }

    companion object {
        const val SAMPLE_RATE = 22_050
        const val NOTE_MS = 300L
    }
}
