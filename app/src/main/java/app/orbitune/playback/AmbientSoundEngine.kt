package app.orbitune.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.orbitune.data.model.AmbientSoundscapeState
import app.orbitune.data.prefs.OrbiTunePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural stereo ambient soundscape synthesizer (Rain, Ocean Waves, Vinyl Crackle, Cafe).
 * Plays gently alongside active music or standalone for focus/sleep with zero network or storage assets.
 */
class AmbientSoundEngine(
    private val prefs: OrbiTunePreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var currentState = AmbientSoundscapeState()
    private var renderJob: Job? = null

    fun startObserving() {
        scope.launch {
            prefs.ambientSoundscapeState.collectLatest { state ->
                currentState = state
                val hasActiveSound = state.enabled &&
                    state.masterVolume > 0.01f &&
                    (state.rainLevel > 0.01f ||
                        state.wavesLevel > 0.01f ||
                        state.vinylLevel > 0.01f ||
                        state.cafeLevel > 0.01f)
                if (hasActiveSound) {
                    ensureRunning()
                } else {
                    stopEngine()
                }
            }
        }
    }

    private fun ensureRunning() {
        if (renderJob?.isActive == true) return
        renderJob = scope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = runCatching {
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()
            }.getOrNull() ?: return@launch

            runCatching { track.play() }.onFailure {
                runCatching { track.release() }
                return@launch
            }

            val chunkFrames = 1024
            val pcm = ShortArray(chunkFrames * 2)
            val rng = Random(System.currentTimeMillis())

            // Filter states
            var pinkL = 0f
            var pinkR = 0f
            var brownL = 0f
            var brownR = 0f
            var cafeLpL = 0f
            var cafeLpR = 0f
            var crackleDecayL = 0f
            var crackleDecayR = 0f
            var wavePhase = 0.0
            var cafePhase = 0.0

            try {
                while (isActive && currentState.enabled) {
                    val st = currentState
                    val master = st.masterVolume.coerceIn(0f, 1f) * 0.42f
                    val rainAmt = st.rainLevel.coerceIn(0f, 1f)
                    val wavesAmt = st.wavesLevel.coerceIn(0f, 1f)
                    val vinylAmt = st.vinylLevel.coerceIn(0f, 1f)
                    val cafeAmt = st.cafeLevel.coerceIn(0f, 1f)

                    if (master <= 0.005f || (rainAmt + wavesAmt + vinylAmt + cafeAmt) <= 0.02f) {
                        break
                    }

                    for (i in 0 until chunkFrames) {
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f

                        // Smooth pink-ish noise for rain
                        pinkL = pinkL * 0.86f + wL * 0.14f
                        pinkR = pinkR * 0.86f + wR * 0.14f

                        // Deeper brown noise modulated by slow ocean surf LFO
                        brownL = (brownL * 0.965f + wL * 0.035f).coerceIn(-1f, 1f)
                        brownR = (brownR * 0.965f + wR * 0.035f).coerceIn(-1f, 1f)
                        wavePhase += (2.0 * PI * 0.11) / sampleRate
                        if (wavePhase > 2.0 * PI) wavePhase -= 2.0 * PI
                        val waveEnvL = 0.45f + 0.55f * ((sin(wavePhase) + 1.0) * 0.5).toFloat()
                        val waveEnvR = 0.45f + 0.55f * ((sin(wavePhase + 0.55) + 1.0) * 0.5).toFloat()

                        // Vinyl warm floor + sparse micro crackles
                        if (vinylAmt > 0.01f && rng.nextFloat() < 0.0022f) {
                            crackleDecayL = (rng.nextFloat() * 0.8f + 0.2f) * (if (rng.nextBoolean()) 1f else -1f)
                        }
                        if (vinylAmt > 0.01f && rng.nextFloat() < 0.0022f) {
                            crackleDecayR = (rng.nextFloat() * 0.8f + 0.2f) * (if (rng.nextBoolean()) 1f else -1f)
                        }
                        crackleDecayL *= 0.72f
                        crackleDecayR *= 0.72f

                        // Cafe murmur: warm band-limited room tone + gentle undulating chatter
                        cafePhase += (2.0 * PI * 0.37) / sampleRate
                        if (cafePhase > 2.0 * PI) cafePhase -= 2.0 * PI
                        val murmurMod = 0.65f + 0.35f * sin(cafePhase).toFloat()
                        cafeLpL = cafeLpL * 0.92f + wL * 0.08f
                        cafeLpR = cafeLpR * 0.92f + wR * 0.08f

                        val mixL =
                            pinkL * rainAmt * 1.15f +
                                brownL * waveEnvL * wavesAmt * 2.1f +
                                (brownL * 0.25f + crackleDecayL * 0.45f) * vinylAmt +
                                cafeLpL * murmurMod * cafeAmt * 1.55f
                        val mixR =
                            pinkR * rainAmt * 1.15f +
                                brownR * waveEnvR * wavesAmt * 2.1f +
                                (brownR * 0.25f + crackleDecayR * 0.45f) * vinylAmt +
                                cafeLpR * murmurMod * cafeAmt * 1.55f

                        val sL = (mixL * master * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        val sR = (mixR * master * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        pcm[i * 2] = sL
                        pcm[i * 2 + 1] = sR
                    }

                    val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
                    if (written < 0) break
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }

    fun stopEngine() {
        renderJob?.cancel()
        renderJob = null
    }
}
