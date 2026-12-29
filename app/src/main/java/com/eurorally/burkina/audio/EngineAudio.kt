package com.eurorally.burkina.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class EngineAudio {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile var muted: Boolean = false
    @Volatile var engineVolume: Float = 0.7f
    @Volatile var sfxVolume: Float = 0.7f
    @Volatile var targetRpm: Float = 950f
    @Volatile var throttle: Float = 0f
    @Volatile var nitroActive: Boolean = false
    @Volatile var activeEngine: Boolean = false

    @Volatile private var toneFreq: Float = 0f
    @Volatile private var toneAmp: Float = 0f
    @Volatile private var toneSamplesLeft: Int = 0
    @Volatile private var thumpSamplesLeft: Int = 0
    @Volatile private var thumpAmp: Float = 0f

    fun start() {
        if (running.getAndSet(true)) return
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                running.set(false)
                return@Thread
            }

            runCatching { track.play() }
            val buf = ShortArray(512)
            var phase = 0.0
            var subPhase = 0.0
            var tonePhase = 0.0
            var thumpPhase = 0.0
            var smoothFreq = 62.0

            while (running.get()) {
                val isMuted = muted
                val engOn = activeEngine && !isMuted && engineVolume > 0.01f
                val targetHz = 44.0 + (targetRpm.coerceIn(850f, 7600f) / 7600.0) * 145.0
                val eGain = if (engOn) (0.14 + throttle * 0.14) * engineVolume else 0.0
                val nGain = if (engOn && nitroActive) 0.10 * engineVolume else 0.0

                for (i in buf.indices) {
                    smoothFreq += (targetHz - smoothFreq) * 0.0025
                    var sample = 0.0

                    if (engOn) {
                        phase += smoothFreq / sampleRate
                        if (phase >= 1.0) phase -= 1.0
                        subPhase += (smoothFreq * 0.5) / sampleRate
                        if (subPhase >= 1.0) subPhase -= 1.0
                        val saw = phase * 2.0 - 1.0
                        val body = sin(subPhase * 2.0 * PI)
                        val harmonic = sin(phase * 4.0 * PI) * 0.35
                        sample += (saw * 0.35 + body * 0.45 + harmonic) * eGain
                        if (nGain > 0.0) {
                            sample += (Random.nextDouble() * 2.0 - 1.0) * nGain
                        }
                    }

                    if (toneSamplesLeft > 0 && !isMuted && sfxVolume > 0.01f) {
                        tonePhase += toneFreq / sampleRate
                        if (tonePhase >= 1.0) tonePhase -= 1.0
                        val env = (toneSamplesLeft.toFloat() / (sampleRate * 0.12f)).coerceIn(0f, 1f)
                        sample += sin(tonePhase * 2.0 * PI) * toneAmp * env * sfxVolume
                        toneSamplesLeft--
                    }

                    if (thumpSamplesLeft > 0 && !isMuted && sfxVolume > 0.01f) {
                        thumpPhase += 68.0 / sampleRate
                        if (thumpPhase >= 1.0) thumpPhase -= 1.0
                        val env = (thumpSamplesLeft.toFloat() / (sampleRate * 0.18f)).coerceIn(0f, 1f)
                        sample += (sin(thumpPhase * 2.0 * PI) * 0.7 + (Random.nextDouble() * 2.0 - 1.0) * 0.3) * thumpAmp * env * sfxVolume
                        thumpSamplesLeft--
                    }

                    val clamped = sample.coerceIn(-0.95, 0.95)
                    buf[i] = (clamped * 32767.0).toInt().toShort()
                }

                runCatching { track.write(buf, 0, buf.size) }
            }

            runCatching {
                track.stop()
                track.release()
            }
        }, "EuroRallyAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun beep(freq: Float = 520f, durationSec: Float = 0.09f, amp: Float = 0.22f) {
        toneFreq = freq
        toneAmp = amp
        toneSamplesLeft = (sampleRate * durationSec).toInt()
    }

    fun impact(force: Float) {
        thumpAmp = (force / 40f).coerceIn(0.15f, 0.45f)
        thumpSamplesLeft = (sampleRate * 0.16f).toInt()
    }

    fun stop() {
        running.set(false)
        activeEngine = false
        thread?.join(250)
        thread = null
    }
}
