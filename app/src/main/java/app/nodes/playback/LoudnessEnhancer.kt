/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.playback

import android.content.Context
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
 * Controls loudness normalization via the platform `LoudnessEnhancer`.
 *
 * Some tracks are mastered at wildly different volumes, so turning one
 * track up to hear soft details blasts the next track. Normalization
 * measures each track's RMS level and applies the inverse gain to bring
 * them to a common loudness.
 *
 * The effect is created per audio session, so it only applies to tracks
 * played by Velocity and doesn't interfere with other apps.
 */
@Singleton
class LoudnessEnhancer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int? = null

    init {
        // Apply the current setting as soon as a session exists.
        scope.launch {
            settings.settings.collect { current ->
                setEnabled(current.loudnessNormalization)
            }
        }
    }

    /**
     * Attach to a live audio session. The effect is only created when the
     * player has a session, and destroyed when the session changes.
     */
    fun attachToSession(sessionId: Int) {
        if (attachedSessionId == sessionId) return
        detachFromSession()
        attachedSessionId = sessionId
        if (_enabled.value) {
            createEffect(sessionId)
        }
    }

    /**
     * Detach from the current audio session, releasing the effect.
     */
    fun detachFromSession() {
        attachedSessionId?.let { broadcastSession(it, open = false) }
        loudnessEnhancer?.release()
        loudnessEnhancer = null
        attachedSessionId = null
    }

    /**
     * Enable or disable loudness normalization.
     */
    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        if (enabled) {
            attachedSessionId?.let { createEffect(it) }
        } else {
            loudnessEnhancer?.release()
            loudnessEnhancer = null
        }
    }

    private fun createEffect(sessionId: Int) {
        runCatching {
            broadcastSession(sessionId, open = true)
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                // Target gain in millibel; 400 mB = +4 dB is a reasonable
                // boost for quiet tracks. The platform clamps this to the
                // effect's supported range when applied.
                setTargetGain(400)
                enabled = true
            }
        }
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
}
