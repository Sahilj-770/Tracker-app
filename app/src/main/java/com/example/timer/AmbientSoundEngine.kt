package com.example.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.local.AmbientSoundType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Battery-efficient, completely offline procedural ambient sound generator using AudioTrack.
 * Generates gentle brown noise, soft rainfall, or warm study room drone without network calls.
 */
class AmbientSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var currentType: AmbientSoundType = AmbientSoundType.OFF

    fun setSound(type: AmbientSoundType) {
        if (currentType == type && (type == AmbientSoundType.OFF || playbackJob?.isActive == true)) return
        stop()
        currentType = type
        if (type == AmbientSoundType.OFF) return

        playbackJob = scope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            val buffer = ShortArray(minBuf / 2)
            var brownState = 0.0
            var phase1 = 0.0
            var phase2 = 0.0
            val rng = Random(42)

            try {
                track.play()
                while (isActive) {
                    when (type) {
                        AmbientSoundType.BROWN_NOISE -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble(-1.0, 1.0)
                                brownState = ((brownState + 0.02 * white) / 1.02).coerceIn(-1.0, 1.0)
                                buffer[i] = (brownState * 11000.0).toInt().toShort()
                            }
                        }
                        AmbientSoundType.RAIN -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble(-1.0, 1.0)
                                brownState = ((brownState + 0.08 * white) / 1.08).coerceIn(-1.0, 1.0)
                                val droplet = if (rng.nextInt(900) == 0) rng.nextDouble(-0.22, 0.22) else 0.0
                                val sample = (brownState * 0.65 + white * 0.08 + droplet).coerceIn(-1.0, 1.0)
                                buffer[i] = (sample * 8500.0).toInt().toShort()
                            }
                        }
                        AmbientSoundType.WARM_HUM -> {
                            val step1 = 2.0 * PI * 110.0 / sampleRate
                            val step2 = 2.0 * PI * 164.81 / sampleRate
                            for (i in buffer.indices) {
                                val white = rng.nextDouble(-1.0, 1.0)
                                brownState = ((brownState + 0.015 * white) / 1.015).coerceIn(-1.0, 1.0)
                                val tone = 0.25 * sin(phase1) + 0.15 * sin(phase2)
                                phase1 += step1
                                phase2 += step2
                                if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                                if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                                val sample = (tone * 0.35 + brownState * 0.55).coerceIn(-1.0, 1.0)
                                buffer[i] = (sample * 8000.0).toInt().toShort()
                            }
                        }
                        AmbientSoundType.OFF -> break
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // Safe exit on audio interruption
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stop() {
        currentType = AmbientSoundType.OFF
        playbackJob?.cancel()
        playbackJob = null
    }
}
