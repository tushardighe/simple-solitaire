package app.simplesolitaire.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The two sounds of the game, made in code so there are no sound files: a soft click for every
 * accepted tap, and a short gentle chime for finishing. A sound that cannot play is skipped.
 */
class Sounds {

    private val click by lazy { track(clickSamples()) }
    private val chime by lazy { track(chimeSamples()) }

    fun click() = play(click)

    fun chime() = play(chime)

    fun release() {
        for (track in listOf(click, chime)) {
            try {
                track?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun play(track: AudioTrack?) {
        if (track == null) return
        try {
            // A static track stays "playing" at its end; rewind it before each use.
            track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: Exception) {
            Log.w(TAG, "Sound skipped: $e")
        }
    }

    private fun track(samples: ShortArray): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also { it.write(samples, 0, samples.size) }
    } catch (e: Exception) {
        Log.w(TAG, "Sound unavailable: $e")
        null
    }

    private companion object {
        const val TAG = "Sounds"
        const val RATE = 44_100

        /** A soft, low "tock", 45 ms long. */
        fun clickSamples(): ShortArray = render(0.045) { t ->
            0.35 * sin(2 * PI * 520 * t) * exp(-t * 90) * min(1.0, t * 800)
        }

        /** Three rising bell-like notes that ring out over about a second and a half. */
        fun chimeSamples(): ShortArray {
            val notes = listOf(523.25 to 0.0, 659.25 to 0.16, 783.99 to 0.32)
            return render(1.6) { t ->
                notes.sumOf { (pitch, start) ->
                    val at = t - start
                    if (at < 0) 0.0
                    else 0.2 * (sin(2 * PI * pitch * at) + 0.25 * sin(4 * PI * pitch * at)) * exp(-at * 3.5) * min(1.0, at * 200)
                } * min(1.0, (1.6 - t) * 10)
            }
        }

        fun render(seconds: Double, wave: (Double) -> Double): ShortArray =
            ShortArray((seconds * RATE).toInt()) { i ->
                (wave(i.toDouble() / RATE).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
    }
}
