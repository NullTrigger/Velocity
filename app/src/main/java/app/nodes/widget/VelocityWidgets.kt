/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Compact 4x1 dark pill player widget. */
class VelocityMiniWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        VelocityWidgetUpdater.refreshAll(context)
    }
}

/** Spacious 4x2 dark card player widget with large cover art and brand label. */
class VelocityCardWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        VelocityWidgetUpdater.refreshAll(context)
    }
}

/** Compact 2x2 square artwork tile widget with overlay play/pause button. */
class VelocitySquareWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        VelocityWidgetUpdater.refreshAll(context)
    }
}

/** Light frosted glass 4x1 pill widget styled after the Velocity dock. */
class VelocityGlassWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        VelocityWidgetUpdater.refreshAll(context)
    }
}

/** 4x2 Now Playing widget with live status badge and dedicated song-switch bar. */
class VelocityNowPlayingWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        VelocityWidgetUpdater.refreshAll(context)
    }
}
