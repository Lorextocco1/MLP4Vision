package com.example.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight offline PCM synthesizer for magical harp/bell chimes on the title screen.
 * Safe against missing audio hardware (no crashes on headless/test environments).
 */
class MagicChimePlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playPortalChime() {
        // Ascending sparkling major-9th arpeggio: C5, E5, G5, B5, D6, G6
        val frequencies = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66, 1567.98)
        playArpeggio(
            frequencies = frequencies,
            noteStepSec = 0.065,
            noteDecaySec = 0.55,
            masterGain = 0.22
        )
    }

    fun playSparkleTap() {
        // Delicate high magic ping: E6 + B6 shimmer
        val frequencies = doubleArrayOf(1318.51, 1975.53)
        playArpeggio(
            frequencies = frequencies,
            noteStepSec = 0.035,
            noteDecaySec = 0.25,
            masterGain = 0.14
        )
    }

    private fun playArpeggio(
        frequencies: DoubleArray,
        noteStepSec: Double,
        noteDecaySec: Double,
        masterGain: Double
    ) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val sampleRate = 22050
                val totalDurationSec = (frequencies.size - 1) * noteStepSec + noteDecaySec + 0.05
                val totalSamples = (totalDurationSec * sampleRate).toInt().coerceAtLeast(1)
                val pcm = ShortArray(totalSamples)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    var sampleSum = 0.0
                    for (n in frequencies.indices) {
                        val noteStart = n * noteStepSec
                        val localT = t - noteStart
                        if (localT >= 0.0) {
                            val freq = frequencies[n]
                            val attack = (localT / 0.008).coerceIn(0.0, 1.0)
                            val env = attack * exp(-localT * (4.5 / noteDecaySec))
                            // Fundamental + soft 2nd harmonic for bell-like sparkle
                            val tone = sin(2.0 * PI * freq * localT) * 0.8 +
                                sin(2.0 * PI * freq * 2.0 * localT) * 0.2
                            sampleSum += tone * env
                        }
                    }
                    val normalized = (sampleSum * masterGain).coerceIn(-0.95, 0.95)
                    pcm[i] = (normalized * Short.MAX_VALUE).toInt().toShort()
                }

                val bufferBytes = pcm.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()

                val waitMs = (totalDurationSec * 1000).toLong() + 80L
                kotlinx.coroutines.delay(waitMs)
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/emulator configurations
            } finally {
                try {
                    track?.stop()
                } catch (_: Throwable) {
                }
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
