/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.nodes.playback.PlaybackController
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Handles play/pause, previous, and next button taps from any Velocity widget. */
@AndroidEntryPoint
class VelocityWidgetActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var playback: Lazy<PlaybackController>

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            VelocityWidgetUpdater.ACTION_PLAY_PAUSE -> playback.get().togglePlayPause()
            VelocityWidgetUpdater.ACTION_NEXT -> playback.get().next()
            VelocityWidgetUpdater.ACTION_PREVIOUS -> playback.get().previous()
        }
    }
}
