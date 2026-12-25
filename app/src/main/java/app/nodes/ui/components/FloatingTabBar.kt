/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nodes.R
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.velocityGlass

/**
 * One destination of the Velocity dock: a Phosphor glyph pair (MIT) at two
 * weights - [icon] filled for the selected tab, [iconOutline] regular for the
 * rest.
 */
data class BottomNavItem(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val iconOutline: Int,
)

/**
 * Whether the mini player is laid out in the compact slot. Kept for
 * [MiniPlayer]'s defaulting; the dock itself always renders its glass row.
 */
val LocalBarCompact = compositionLocalOf { false }

/** Dock geometry, matched to the reference: compact 50dp circles & pill, tight gaps. */
private val DockHeight = 50.dp
private val DockGap = 8.dp
private val DockInset = 20.dp
private val DockBottom = 16.dp
private val DockGlyph = 23.dp
private val MiniPlayerGap = 8.dp

/**
 * The Velocity floating dock, in frosted white glass over the page.
 *
 * **Layout.** Three siblings in one row: the first destination (Home) in its
 * own glass circle, the middle destinations (Trending, Sessions, Library)
 * inside one glass pill that takes the remaining width, and the last
 * destination (Search) in its own glass circle. Every glyph is a 27dp outline;
 * the selected destination fills in and turns indigo, and only it.
 *
 * **Surface.** A white film gradient, hairline border and soft shadow, clipped
 * to the circle or pill. There is no dark slab and no tinted bubble: the
 * selection is carried by the glyph weight and the indigo, as in the
 * reference. [accent], [collapsed] and [onExpand] remain in the signature so
 * existing callers keep compiling; the dock ignores them by design.
 *
 * The mini player, when present, stacks above the row with an 8dp gap.
 */
@Composable
fun FloatingTabBar(
    currentRoute: String?,
    items: List<BottomNavItem>,
    onSelect: (String) -> Unit,
    collapsed: Boolean = false,
    miniPlayer: (@Composable () -> Unit)? = null,
    onExpand: () -> Unit = {},
    accent: Color? = null,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val home = items.first()
    val search = items.last()
    val middle = if (items.size > 2) items.subList(1, items.size - 1) else emptyList()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DockInset)
            .padding(bottom = DockBottom),
    ) {
        if (miniPlayer != null) {
            CompositionLocalProvider(LocalBarCompact provides collapsed) {
                Box(Modifier.fillMaxWidth()) { miniPlayer() }
            }
            Spacer(Modifier.height(MiniPlayerGap))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DockHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DockGap),
        ) {
            DockCircle(
                item = home,
                selected = currentRoute == home.route,
                onSelect = onSelect,
                size = DockHeight,
                onExpand = onExpand,
            )
            if (middle.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(DockHeight)
                        .velocityGlass(shape = RoundedCornerShape(percent = 50))
                        .testTag("bubble"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    middle.forEach { item ->
                        DockTab(
                            item = item,
                            selected = currentRoute == item.route,
                            onSelect = onSelect,
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            DockCircle(
                item = search,
                selected = currentRoute == search.route,
                onSelect = onSelect,
                size = DockHeight,
                onExpand = null,
            )
        }
    }
}

/** A standalone glass circle (Home on the left, Search on the right). */
@Composable
private fun DockCircle(
    item: BottomNavItem,
    selected: Boolean,
    onSelect: (String) -> Unit,
    size: Dp,
    onExpand: (() -> Unit)?,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 620f),
        label = "dockCircleScale",
    )
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .velocityGlass(shape = CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(item.route)
                },
            )
            .testTag("tab-${item.route}")
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        val tint by animateColorAsState(
            targetValue = if (selected) VelocityColors.Indigo else VelocityColors.Ink,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            label = "dockCircleTint",
        )
        Icon(
            painter = painterResource(if (selected) item.icon else item.iconOutline),
            contentDescription = stringResource(item.labelRes),
            tint = tint,
            modifier = Modifier.size(DockGlyph),
        )
    }
}

/** One destination inside the middle glass pill. */
@Composable
private fun DockTab(
    item: BottomNavItem,
    selected: Boolean,
    onSelect: (String) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 620f),
        label = "dockTabScale",
    )
    val haptics = LocalHapticFeedback.current
    val tint by animateColorAsState(
        targetValue = if (selected) VelocityColors.Indigo else VelocityColors.Ink,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "dockTabTint",
    )
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(item.route)
                },
            )
            .testTag("tab-${item.route}")
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (selected) item.icon else item.iconOutline),
            contentDescription = stringResource(item.labelRes),
            tint = tint,
            modifier = Modifier
                .size(DockGlyph)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

/**
 * The bar's destinations, in display order: Home in the left circle, Trending
 * (flame), Sessions (people) and Library in the middle pill, Search in the
 * right circle. Glyphs are Phosphor drawables at two weights from the same
 * release.
 */
val SpartialNavItems = listOf(
    BottomNavItem(
        "home",
        R.string.nav_home,
        R.drawable.ic_nav_home,
        R.drawable.ic_nav_home_outline,
    ),
    BottomNavItem(
        "trending",
        R.string.nav_trending,
        R.drawable.ic_nav_fire,
        R.drawable.ic_nav_fire_outline,
    ),
    BottomNavItem(
        "sessions",
        R.string.nav_sessions,
        R.drawable.ic_nav_sessions,
        R.drawable.ic_nav_sessions_outline,
    ),
    BottomNavItem(
        "library",
        R.string.nav_library,
        R.drawable.ic_nav_library,
        R.drawable.ic_nav_library_outline,
    ),
    BottomNavItem(
        "search",
        R.string.nav_search,
        R.drawable.ic_nav_search,
        R.drawable.ic_nav_search_outline,
    ),
)
