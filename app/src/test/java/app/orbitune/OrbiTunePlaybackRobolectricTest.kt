package app.orbitune

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.test.core.app.ApplicationProvider
import app.orbitune.playback.SpectrumAudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrbiTunePlaybackRobolectricTest {

    @Test
    fun manifest_declaresWakeLockAndMediaPlaybackPermissions() {
        val app = ApplicationProvider.getApplicationContext<OrbiTuneApp>()
        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.WAKE_LOCK in perms)
        assertTrue(Manifest.permission.FOREGROUND_SERVICE in perms)
        assertTrue(Manifest.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK in perms)
        assertTrue(Manifest.permission.INTERNET in perms)
    }

    @OptIn(UnstableApi::class)
    @Config(sdk = [36], application = Application::class)
    @Test
    fun exoPlayer_withWakeModeNetwork_prepareAndPlayDoesNotThrow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val spectrumProcessor = SpectrumAudioProcessor()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(spectrumProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        try {
            player.setMediaItem(MediaItem.fromUri("content://media/external/audio/media/1"))
            player.prepare()
            player.play()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertTrue(player.playWhenReady)
        } finally {
            player.release()
        }
    }

    @OptIn(UnstableApi::class)
    @Config(sdk = [36], application = Application::class)
    @Test
    fun spectrumAudioProcessor_handlesPcm16WithoutAlteringBytes() {
        val processor = SpectrumAudioProcessor()
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format, processor.configure(format))
        processor.flush()

        val input = ByteBuffer.allocateDirect(128).order(ByteOrder.nativeOrder())
        for (i in 0 until 64) {
            input.putShort(((i * 300) % 16000).toShort())
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output
        assertEquals(128, out.remaining())
        assertTrue(processor.spectrumFlow.value.any { it > 0f })

        processor.clearLevels()
        assertTrue(processor.spectrumFlow.value.all { it == 0f })
    }
}
