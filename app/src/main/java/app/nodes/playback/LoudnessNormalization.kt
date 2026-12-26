/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.playback

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import app.nodes.core.data.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies the "loudness normalization" preference through the platform
 * `LoudnessEnhancer` effect.
 *
 * Tracks are mastered at wildly different levels, so a quiet acoustic song
 * followed by a loud master makes the volume jump. This applies a fixed gain
 * lift to the player's own audio session, which evens out the quietest end of
 * the library without touching anyone else's audio.
 *
 * The class is named [LoudnessNormalization] rather than after the platform
 * effect so the imported `LoudnessEnhancer` stays unambiguous inside it.
 *
 * Everything is wrapped in `runCatching`: effects are a courtesy on Android,
 * some routes (Bluetooth SCO, cast) refuse them, and a refused effect must
 * degrade to "no boost" rather than take the player down.
 */
@Singleton
class LoudnessNormalization @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val mutex = Any()
    private var enhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int? = null

    init {
        // The preference can arrive before any player session exists, so it is
        // remembered here and applied the moment there is one to attach to.
        scope.launch {
            settings.settings.collect { current -> setEnabled(current.loudnessNormalization) }
        }
    }

    /** Called from the service whenever the player announces an audio session. */
    fun attachToSession(sessionId: Int) {
        synchronized(mutex) {
            if (attachedSessionId == sessionId && enhancer != null) return
            releaseLocked()
            attachedSessionId = sessionId
            if (_enabled.value) createLocked(sessionId)
        }
    }

    /** Enables or disables the boost, creating or dropping the effect at once. */
    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        synchronized(mutex) {
            val session = attachedSessionId ?: return
            if (enabled) {
                if (enhancer == null) createLocked(session)
            } else {
                releaseLocked()
            }
        }
    }

    /** Drops the effect; the session itself is owned by the player. */
    fun detach() {
        synchronized(mutex) {
            releaseLocked()
            attachedSessionId = null
        }
    }

    private fun createLocked(sessionId: Int) {
        runCatching {
            enhancer = LoudnessEnhancer(sessionId).apply {
                // Millibels: +6 dB lifts quiet masters toward the loud ones
                // without clipping a track that is already at full scale.
                setTargetGain(TARGET_GAIN_MB)
                enabled = true
            }
            broadcastSession(sessionId, open = true)
        }.onFailure { enhancer = null }
    }

    private fun releaseLocked() {
        val effect = enhancer ?: return
        runCatching { effect.enabled = false }
        runCatching { effect.release() }
        enhancer = null
    }

    private fun broadcastSession(sessionId: Int, open: Boolean) {
        val action = if (open) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
        } else {
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION
        }
        runCatching {
            context.sendBroadcast(
                Intent(action)
                    .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC),
            )
        }
    }

    private companion object {
        /** Target gain in millibels; 600 mB is +6 dB. */
        const val TARGET_GAIN_MB = 600
    }
}
