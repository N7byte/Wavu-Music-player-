package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.example.domain.model.SpectrumSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Zero-permission real-time PCM audio sink tap for Media3 ExoPlayer.
 * Computes 18 smooth spectrum bands and beat pulse directly from decoded PCM audio.
 */
@UnstableApi
class PcmSpectrumSink : TeeAudioProcessor.AudioBufferSink {

    private var sampleRateHz = 44100
    private var channelCount = 2
    private var encoding = C.ENCODING_PCM_16BIT

    private val smoothedBands = FloatArray(18) { 0.1f }
    private var smoothedPulse = 0f

    private val _spectrum = MutableStateFlow(SpectrumSnapshot())
    val spectrum: StateFlow<SpectrumSnapshot> = _spectrum.asStateFlow()

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
        this.channelCount = channelCount.coerceAtLeast(1)
        this.encoding = encoding
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!buffer.hasRemaining()) return
        val copy = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)

        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            return
        }

        val stepBytes = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val totalSamples = copy.remaining() / stepBytes
        if (totalSamples <= 0) return

        val stride = (totalSamples / 180).coerceAtLeast(1)
        val bandBins = FloatArray(18)
        val bandCounts = IntArray(18)
        var rmsSum = 0.0
        var rmsCount = 0

        var sampleIndex = 0
        while (copy.remaining() >= stepBytes) {
            val raw = if (encoding == C.ENCODING_PCM_FLOAT) {
                copy.float.coerceIn(-1f, 1f)
            } else {
                copy.short / 32768f
            }
            if (sampleIndex % stride == 0) {
                val magnitude = abs(raw)
                rmsSum += raw * raw
                rmsCount++

                val bin = (sampleIndex * 18) / totalSamples.coerceAtLeast(1)
                val clampedBin = bin.coerceIn(0, 17)
                bandBins[clampedBin] += magnitude
                bandCounts[clampedBin]++
            }
            sampleIndex++
        }

        val rms = if (rmsCount > 0) sqrt(rmsSum / rmsCount).toFloat() else 0f
        val normalizedPulse = (rms * 2.8f).coerceIn(0f, 1f)
        smoothedPulse = if (normalizedPulse > smoothedPulse) {
            smoothedPulse * 0.45f + normalizedPulse * 0.55f
        } else {
            smoothedPulse * 0.86f + normalizedPulse * 0.14f
        }

        val outBands = ArrayList<Float>(18)
        for (i in 0 until 18) {
            val avg = if (bandCounts[i] > 0) bandBins[i] / bandCounts[i] else 0f
            // Shape curve across spectrum for lively anime visualizer aesthetics
            val shaped = min(1f, avg * (2.6f + (i % 5) * 0.28f) + normalizedPulse * 0.25f)
            val prev = smoothedBands[i]
            val next = if (shaped > prev) {
                prev * 0.4f + shaped * 0.6f
            } else {
                prev * 0.82f + shaped * 0.18f
            }
            smoothedBands[i] = next
            outBands.add(next.coerceIn(0.08f, 1f))
        }

        _spectrum.value = SpectrumSnapshot(
            bands = outBands,
            beatPulse = smoothedPulse,
        )
    }

    fun resetIdle() {
        for (i in smoothedBands.indices) smoothedBands[i] = 0.08f
        smoothedPulse = 0f
        _spectrum.value = SpectrumSnapshot(
            bands = List(18) { 0.08f },
            beatPulse = 0f,
        )
    }

    fun createProcessor(): AudioProcessor = TeeAudioProcessor(this)
}
