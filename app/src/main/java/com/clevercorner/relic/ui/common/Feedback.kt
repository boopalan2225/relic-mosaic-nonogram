package com.clevercorner.relic.ui.common

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * What the game can do to the player's hand and ears: a tick per mark, a
 * thump per finished line.
 *
 * The caller passes the player's preference with every call rather than the
 * service remembering it, so a toggle takes effect on the very next mark
 * with no state to keep in sync.
 *
 * Why this is not `View.performHapticFeedback` / `View.playSoundEffect`:
 * both are the *system's* UI feedback, and each is silently muted by a
 * system-wide switch ("Touch feedback", "Touch sounds") that many phones
 * ship switched off. The player's in-app toggle then controlled nothing
 * they could feel or hear. The vibrator and an audio track answer to the
 * in-app switch alone (and to the volume and silent controls, as they should).
 */
interface Feedback {
    fun tick(sound: Boolean, haptics: Boolean)

    fun thump(haptics: Boolean)
}

/** The default outside a provider (previews, tests): does nothing, crashes nowhere. */
private object SilentFeedback : Feedback {
    override fun tick(sound: Boolean, haptics: Boolean) = Unit

    override fun thump(haptics: Boolean) = Unit
}

val LocalFeedback = staticCompositionLocalOf<Feedback> { SilentFeedback }

/** Owns the app's one [Feedback] and gives its audio back when the UI goes. */
@Composable
fun ProvideFeedback(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val feedback = remember(context) { AndroidFeedback(context) }
    DisposableEffect(feedback) { onDispose(feedback::release) }
    CompositionLocalProvider(LocalFeedback provides feedback, content = content)
}

/**
 * The real thing. Everything is best-effort: a phone with no vibrator, or an
 * audio stack that refuses a track, loses that one effect and nothing else.
 */
private class AndroidFeedback(context: Context) : Feedback {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    /**
     * Several tracks, taken in turn: a drag lands a mark every few
     * milliseconds, and one track restarted that often would chop each click
     * off at the start of the next.
     */
    private val clicks: List<AudioTrack> = List(ClickVoices) { buildClickTrack() }.filterNotNull()
    private var nextClick = 0

    override fun tick(sound: Boolean, haptics: Boolean) {
        if (haptics) vibrate(Weight.Tick)
        if (sound) playClick()
    }

    override fun thump(haptics: Boolean) {
        if (haptics) vibrate(Weight.Thump)
    }

    fun release() {
        clicks.forEach { runCatching { it.release() } }
    }

    private fun playClick() {
        if (clicks.isEmpty()) return
        val track = clicks[nextClick]
        nextClick = (nextClick + 1) % clicks.size
        runCatching {
            // A static track that has played to the end must be rewound.
            track.stop()
            track.setPlaybackHeadPosition(0)
            track.play()
        }
    }

    private fun vibrate(weight: Weight) {
        val device = vibrator?.takeIf { it.hasVibrator() } ?: return
        runCatching { device.vibrateAsGameplay(weight.effect()) }
    }

    /**
     * The usage is stated, never defaulted. Left alone, Android files the
     * predefined tick and click effects under TOUCH usage, which is exactly
     * the class the system's "Touch feedback" switch mutes -- the original
     * bug, back by the side door. Game and media usage answer to the
     * player's in-app choice instead.
     */
    private fun Vibrator.vibrateAsGameplay(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            vibrate(effect, GameAudioAttributes)
        }
    }

    private fun buildClickTrack(): AudioTrack? = runCatching {
        val pcm = clickPcm()
        val track = AudioTrack.Builder()
            .setAudioAttributes(GameAudioAttributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
            .build()
        track.write(pcm, 0, pcm.size)
        track
    }.getOrNull()

    // The two `predefined` ids are API 29 constants, but they are compile-time
    // ints: nothing loads a missing class on API 26-28, and `effect()` only
    // hands them to the platform behind an SDK_INT >= Q check.
    @SuppressLint("InlinedApi")
    private enum class Weight(val oneShotMillis: Long, val amplitude: Int, val predefined: Int) {
        Tick(oneShotMillis = 14, amplitude = 90, predefined = VibrationEffect.EFFECT_TICK),
        Thump(oneShotMillis = 40, amplitude = 220, predefined = VibrationEffect.EFFECT_HEAVY_CLICK),
        ;

        fun effect(): VibrationEffect =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(predefined)
            } else {
                VibrationEffect.createOneShot(oneShotMillis, amplitude)
            }
    }

    private companion object {
        val GameAudioAttributes: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        const val ClickVoices = 3
        const val SampleRate = 22_050
        const val ClickMillis = 28
        const val ClickHz = 1_900.0

        /** How fast the click dies away; bigger is a drier, tighter tap. */
        const val ClickDecay = 150.0

        /** Kept well under full scale: a tick is a texture, not an alert. */
        const val ClickLevel = 0.35

        /** A short sine that decays exponentially: the soft "tk" of a stone set on stone. */
        fun clickPcm(): ShortArray = ShortArray(SampleRate * ClickMillis / 1_000) { i ->
            val t = i.toDouble() / SampleRate
            val sample = sin(2 * PI * ClickHz * t) * exp(-ClickDecay * t) * ClickLevel
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
