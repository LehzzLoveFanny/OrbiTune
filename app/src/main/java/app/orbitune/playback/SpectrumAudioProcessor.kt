package app.orbitune.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Extracts real-time 16-band audio energy levels from decoded PCM audio without
 * needing RECORD_AUDIO permission, feeding Dynamic Island & seekbar spectrum visualizers.
 * Also provides smooth stereo 8D auto-pan modulation when [spatial8dEnabled] is active.
 */
@UnstableApi
class SpectrumAudioProcessor : BaseAudioProcessor() {

    private val bandCount = 16
    private val smoothedBands = FloatArray(bandCount)
    private val _spectrumFlow = MutableStateFlow(List(bandCount) { 0f })
    val spectrumFlow: StateFlow<List<Float>> = _spectrumFlow.asStateFlow()

    @Volatile
    var spatial8dEnabled: Boolean = false

    @Volatile
    var vocalReducerEnabled: Boolean = false

    private var spatialPhaseRad: Double = 0.0
    private var currentSampleRateHz: Int = 44_100
    private var currentChannelCount: Int = 2

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        currentSampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        currentChannelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val readCopy = inputBuffer.asReadOnlyBuffer().order(inputBuffer.order())
        val sampleCount = remaining / 2
        if (sampleCount >= bandCount) {
            val step = (sampleCount / (bandCount * 4)).coerceAtLeast(1)
            val bands = FloatArray(bandCount)
            val counts = IntArray(bandCount)
            var idx = 0
            while (readCopy.remaining() >= 2) {
                val sample = readCopy.short
                if (idx % step == 0) {
                    val band = ((idx / step) % bandCount)
                    bands[band] += abs(sample.toInt()) / 32768f
                    counts[band]++
                }
                idx++
            }
            for (b in 0 until bandCount) {
                val raw = if (counts[b] > 0) (bands[b] / counts[b]) * 2.4f else 0f
                val clamped = min(1f, raw.coerceAtLeast(0f))
                smoothedBands[b] = smoothedBands[b] * 0.55f + clamped * 0.45f
            }
            _spectrumFlow.value = smoothedBands.toList()
        }

        val out = replaceOutputBuffer(remaining)
        val applyStereoFx = (spatial8dEnabled || vocalReducerEnabled) && currentChannelCount == 2
        if (applyStereoFx) {
            // Orbit around head at ~0.14 Hz (one 360-deg cycle every ~7 seconds)
            val phaseStep = (2.0 * PI * 0.14) / currentSampleRateHz.toDouble()
            val work = inputBuffer.order()
            out.order(work)
            while (inputBuffer.remaining() >= 4) {
                var lSample = inputBuffer.short.toFloat()
                var rSample = inputBuffer.short.toFloat()
                if (vocalReducerEnabled) {
                    // Attenuate center-panned vocal energy while preserving stereo instruments & warmth
                    val mid = (lSample + rSample) * 0.5f
                    val side = (lSample - rSample) * 0.5f
                    val reducedMid = mid * 0.18f
                    val sideBoost = side * 1.15f
                    lSample = reducedMid + sideBoost
                    rSample = reducedMid - sideBoost
                }
                if (spatial8dEnabled) {
                    val pan = sin(spatialPhaseRad) // -1.0 (left) .. +1.0 (right)
                    val gainL = (0.72 - 0.38 * pan).toFloat().coerceIn(0.32f, 1.12f)
                    val gainR = (0.72 + 0.38 * pan).toFloat().coerceIn(0.32f, 1.12f)
                    lSample *= gainL
                    rSample *= gainR
                    spatialPhaseRad += phaseStep
                    if (spatialPhaseRad >= 2.0 * PI) spatialPhaseRad -= 2.0 * PI
                }
                val outL = lSample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                val outR = rSample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out.putShort(outL)
                out.putShort(outR)
            }
            if (inputBuffer.hasRemaining()) {
                out.put(inputBuffer)
            }
        } else {
            out.put(inputBuffer)
        }
        out.flip()
    }

    override fun onReset() {
        smoothedBands.fill(0f)
        spatialPhaseRad = 0.0
        _spectrumFlow.value = List(bandCount) { 0f }
    }

    fun clearLevels() {
        smoothedBands.fill(0f)
        _spectrumFlow.value = List(bandCount) { 0f }
    }
}
