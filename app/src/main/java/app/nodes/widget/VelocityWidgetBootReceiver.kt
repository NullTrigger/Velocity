/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Redraws every Velocity widget once the phone has finished booting.
 *
 * A launcher keeps the last RemoteViews it was given, but after a reboot some
 * launchers (and every launcher after a theme change or a crash) ask for a
 * fresh update before the app process has ever started. Without this the
 * widgets came back as the placeholder tile until the next song change.
 *
 * This only repaints from the state already on disk, so it costs no network
 * call and never touches playback.
 */
class VelocityWidgetBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            -> VelocityWidgetUpdater.refreshAll(context)
        }
    }
}
