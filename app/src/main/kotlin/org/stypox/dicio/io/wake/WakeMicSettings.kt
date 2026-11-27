package org.stypox.dicio.io.wake

import android.content.Context
import android.content.SharedPreferences

/** Microphone settings for the wake word, toggled from the wake word notification. */
object WakeMicSettings {
    private const val PREFS_NAME = "wake_mic"
    private const val KEY_ECHO_CANCELLATION = "echo_cancellation"

    private var prefs: SharedPreferences? = null
    @Volatile
    private var echoCancellation = true

    @Synchronized
    private fun load(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .also { echoCancellation = it.getBoolean(KEY_ECHO_CANCELLATION, true) }
        }
    }

    /**
     * Whether to record with Android's echo canceller and noise suppressor, which try to remove
     * the phone's own playback (music, videos) from what the microphone hears.
     */
    fun isEchoCancellation(context: Context): Boolean {
        load(context)
        return echoCancellation
    }

    fun setEchoCancellation(context: Context, value: Boolean) {
        load(context)
        echoCancellation = value
        prefs?.edit()?.putBoolean(KEY_ECHO_CANCELLATION, value)?.apply()
    }
}
