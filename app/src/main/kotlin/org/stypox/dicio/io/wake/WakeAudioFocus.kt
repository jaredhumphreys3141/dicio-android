package org.stypox.dicio.io.wake

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import org.dicio.skill.context.SpeechOutputDevice

/**
 * Pauses whatever is playing (YouTube, YouTube Music, ...) while Dicio handles a command started by
 * the wake word, by holding transient audio focus, the same mechanism used by phone calls and
 * navigation prompts. Well-behaved media apps pause on losing transient focus and resume by
 * themselves when it is given back.
 *
 * Commands that change playback ("pause the music", "next song") run while focus is still held:
 * media apps remember the new state and apply it when focus returns, so the music doesn't briefly
 * resume before being paused.
 */
object WakeAudioFocus {
    private const val TAG = "WakeAudioFocus"

    // safety net, in case the end of an interaction is never reported (e.g. a TTS error)
    private const val MAX_HOLD_MILLIS = 20_000L

    // TextToSpeech.isSpeaking() only becomes true shortly after speak() is called
    private const val TTS_START_DELAY_MILLIS = 700L

    private val handler = Handler(Looper.getMainLooper())
    private val releaseRunnable = Runnable { release() }
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS) {
            release() // another app took over audio permanently, nothing left to give back
        }
    }

    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var held = false

    /** Called when the wake word is heard: pauses media until [release] is called. */
    fun pauseMedia(context: Context) {
        val appContext = context.applicationContext
        handler.post {
            handler.removeCallbacks(releaseRunnable)
            handler.postDelayed(releaseRunnable, MAX_HOLD_MILLIS)
            if (held) {
                return@post
            }

            val manager = ContextCompat.getSystemService(appContext, AudioManager::class.java)
                ?: return@post
            audioManager = manager

            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    // pause, don't just lower the volume
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener(focusListener, handler)
                    .build()
                focusRequest = request
                manager.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                )
            }

            held = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            Log.d(TAG, "Audio focus requested, granted=$held")
        }
    }

    /** Gives audio focus back right away, so paused media resumes. */
    fun release() {
        handler.post {
            handler.removeCallbacks(releaseRunnable)
            if (!held) {
                return@post
            }
            val manager = audioManager ?: return@post
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(focusListener)
            }
            focusRequest = null
            held = false
            Log.d(TAG, "Audio focus released")
        }
    }

    /** Gives audio focus back once Dicio has finished speaking its reply. */
    fun releaseAfterSpeaking(speechOutputDevice: SpeechOutputDevice) {
        handler.postDelayed({
            speechOutputDevice.runWhenFinishedSpeaking { release() }
        }, TTS_START_DELAY_MILLIS)
    }
}
