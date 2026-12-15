package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.ToneGenerator
import android.media.AudioManager
import com.example.ui.components.TimerAlertSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight PCM audio synthesizer for subtle, pleasant exam-prep sound cues:
 * - Warm rising chime for correct/successful mock & daily quiz answers
 * - Gentle muted thud for incorrect practice answers
 * - Delicate shimmer for instant hints
 * - Layered countdown warning alerts (Info, Warning, Critical)
 * - Soft high-score completion fanfare
 *
 * Uses Android AudioTrack PCM synthesis (zero extra permissions, safe fallback).
 */
object MockSoundEffects {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 22050

    private data class Note(
        val freqHz: Double,
        val durationMs: Int,
        val volume: Double = 0.22,
        val delayMs: Int = 0
    )

    fun playOptionTap() {
        playSequence(
            notes = listOf(Note(freqHz = 520.0, durationMs = 42, volume = 0.12)),
            fallbackTone = ToneGenerator.TONE_PROP_ACK,
            fallbackMs = 40
        )
    }

    fun playCorrectAnswerChime() {
        // Subtle warm rising major triad (C5 -> E5 -> G5)
        playSequence(
            notes = listOf(
                Note(freqHz = 523.25, durationMs = 90, volume = 0.18, delayMs = 0),
                Note(freqHz = 659.25, durationMs = 110, volume = 0.20, delayMs = 65),
                Note(freqHz = 783.99, durationMs = 170, volume = 0.22, delayMs = 135)
            ),
            fallbackTone = ToneGenerator.TONE_PROP_ACK,
            fallbackMs = 140
        )
    }

    fun playIncorrectSoftCue() {
        // Gentle low-volume descending tone so mistakes feel calm, not jarring
        playSequence(
            notes = listOf(
                Note(freqHz = 310.0, durationMs = 95, volume = 0.14, delayMs = 0),
                Note(freqHz = 246.94, durationMs = 130, volume = 0.13, delayMs = 75)
            ),
            fallbackTone = ToneGenerator.TONE_PROP_NACK,
            fallbackMs = 110
        )
    }

    fun playHintSparkle() {
        // Delicate two-note sparkle (A5 -> D6)
        playSequence(
            notes = listOf(
                Note(freqHz = 880.0, durationMs = 75, volume = 0.14, delayMs = 0),
                Note(freqHz = 1174.66, durationMs = 120, volume = 0.15, delayMs = 55)
            ),
            fallbackTone = ToneGenerator.TONE_PROP_ACK,
            fallbackMs = 90
        )
    }

    fun playCountdownWarning(severity: TimerAlertSeverity) {
        when (severity) {
            TimerAlertSeverity.INFO -> playSequence(
                notes = listOf(
                    Note(freqHz = 587.33, durationMs = 150, volume = 0.18, delayMs = 0)
                ),
                fallbackTone = ToneGenerator.TONE_PROP_ACK,
                fallbackMs = 140
            )
            TimerAlertSeverity.WARNING -> playSequence(
                notes = listOf(
                    Note(freqHz = 659.25, durationMs = 110, volume = 0.22, delayMs = 0),
                    Note(freqHz = 659.25, durationMs = 140, volume = 0.24, delayMs = 145)
                ),
                fallbackTone = ToneGenerator.TONE_PROP_BEEP,
                fallbackMs = 220
            )
            TimerAlertSeverity.CRITICAL -> playSequence(
                notes = listOf(
                    Note(freqHz = 880.0, durationMs = 95, volume = 0.26, delayMs = 0),
                    Note(freqHz = 987.77, durationMs = 95, volume = 0.26, delayMs = 120),
                    Note(freqHz = 880.0, durationMs = 150, volume = 0.28, delayMs = 240)
                ),
                fallbackTone = ToneGenerator.TONE_PROP_BEEP2,
                fallbackMs = 340
            )
        }
    }

    fun playHighScoreFanfare() {
        // Pleasant celebratory arpeggio (C5 -> E5 -> G5 -> C6)
        playSequence(
            notes = listOf(
                Note(freqHz = 523.25, durationMs = 110, volume = 0.20, delayMs = 0),
                Note(freqHz = 659.25, durationMs = 110, volume = 0.22, delayMs = 85),
                Note(freqHz = 783.99, durationMs = 120, volume = 0.23, delayMs = 170),
                Note(freqHz = 1046.50, durationMs = 260, volume = 0.25, delayMs = 260)
            ),
            fallbackTone = ToneGenerator.TONE_PROP_BEEP2,
            fallbackMs = 260
        )
    }

    private fun playSequence(
        notes: List<Note>,
        fallbackTone: Int,
        fallbackMs: Int
    ) {
        scope.launch {
            val synthesizedOk = runCatching {
                val totalMs = notes.maxOfOrNull { it.delayMs + it.durationMs } ?: return@runCatching false
                val totalSamples = ((SAMPLE_RATE * totalMs) / 1000.0).toInt().coerceAtLeast(1)
                val mix = DoubleArray(totalSamples)

                notes.forEach { note ->
                    val startSample = ((SAMPLE_RATE * note.delayMs) / 1000.0).toInt().coerceAtLeast(0)
                    val noteSamples = ((SAMPLE_RATE * note.durationMs) / 1000.0).toInt().coerceAtLeast(1)
                    val attackSamples = (noteSamples * 0.12).toInt().coerceAtLeast(1)
                    val releaseSamples = (noteSamples * 0.45).toInt().coerceAtLeast(1)

                    for (i in 0 until noteSamples) {
                        val idx = startSample + i
                        if (idx >= totalSamples) break
                        val env = when {
                            i < attackSamples -> i.toDouble() / attackSamples.toDouble()
                            i > noteSamples - releaseSamples -> {
                                ((noteSamples - i).toDouble() / releaseSamples.toDouble()).coerceIn(0.0, 1.0)
                            }
                            else -> 1.0
                        }
                        val t = i.toDouble() / SAMPLE_RATE.toDouble()
                        // Fundamental + gentle 2nd harmonic for warm bell-like timber
                        val wave = sin(2.0 * PI * note.freqHz * t) * 0.84 +
                            sin(2.0 * PI * (note.freqHz * 2.0) * t) * 0.16
                        mix[idx] += wave * note.volume * env * env
                    }
                }

                val pcm = ShortArray(totalSamples) { i ->
                    val clamped = mix[i].coerceIn(-0.92, 0.92)
                    (clamped * Short.MAX_VALUE).toInt().toShort()
                }

                val byteCount = pcm.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = maxOf(byteCount, minBuf.coerceAtLeast(1024))

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    delay(totalMs + 90L)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
                true
            }.getOrDefault(false)

            if (!synthesizedOk) {
                runCatching {
                    val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
                    toneGen.startTone(fallbackTone, fallbackMs)
                    delay(fallbackMs + 140L)
                    toneGen.release()
                }
            }
        }
    }
}
