/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.nodes.R
import app.nodes.ui.theme.VelocityColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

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

/** Dock geometry matched to the reference: 54dp liquid-glass circles & pill. */
private val DockHeight = 54.dp
private val DockGap = 8.dp
private val DockInset = 18.dp
private val DockBottom = 16.dp
private val DockGlyph = 25.dp
private val CenterCircleSize = 42.dp
private val MiniPlayerGap = 8.dp
private val PillShape = RoundedCornerShape(percent = 50)

/** Visual constants for the clear, smoked-mist iOS liquid glass dock. */
private object LiquidNavDefaults {
    val blurRadius = 16.dp
    const val noiseFactor = 0.025f
    const val saturation = 1.25f

    /**
     * Neutral translucent tint so artwork glows clearly through the glass
     * while white icons stay legible even over pure white page gaps.
     */
    val glassTint = Color(0x52808088)
    val fallbackTint = Color(0xBD9A9AA4)
    val shadowElevation = 14.dp
    const val shadowAlpha = 0.14f
    val rimWidth = 1.15.dp
    val chromaWidth = 1.1.dp
    const val chromaOffsetPx = 1.1f
    const val chromaAlpha = 0.10f

    /** Specular sheen: soft top highlight and gentle bottom rim bounce. */
    val sheen: Brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.28f),
        0.28f to Color.White.copy(alpha = 0.08f),
        0.72f to Color.White.copy(alpha = 0.02f),
        1f to Color.White.copy(alpha = 0.18f),
    )

    /** Gradient rim catching top-left light and bottom-right bounce. */
    val rim: Brush = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.78f),
        0.48f to Color.White.copy(alpha = 0.28f),
        1f to Color.White.copy(alpha = 0.56f),
    )

    /** Soft luminous halo behind the active non-center tab (e.g., Flame). */
    val activeHalo = Color.White.copy(alpha = 0.16f)
}

/**
 * The Velocity floating dock with an iOS-style Liquid Glass treatment.
 *
 * **Layout.** Three siblings in one row: the first destination (Home) in its
 * own glass circle, the middle destinations (Trending, Sessions, Library)
 * inside one glass pill that takes the remaining width, and the last
 * destination (Search) in its own glass circle.
 *
 * **Surface.** A dedicated backdrop layer behind the icons renders real Haze
 * backdrop blur (API 31+), saturation boost, top/bottom specular sheen,
 * chromatic edge fringe (API 33+), gradient hairline rim, and touch-reactive
 * refraction/highlight — so every glyph stays razor sharp on top of the glass.
 * A translucent sliding glass lens glides between middle tabs with a spring.
 *
 * When [hazeState] is null (or below API 31), the dock gracefully falls back to
 * a luminous frosted white glass film with the same sheen, rim, and sliding lens.
 * [accent], [collapsed] and [onExpand] remain in the signature so existing
 * callers keep compiling.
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
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val home = items.first()
    val search = items.last()
    val middle = if (items.size > 2) items.subList(1, items.size - 1) else emptyList()
    val effectiveHaze = rememberGlassBlur(hazeState)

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
                hazeState = effectiveHaze,
                onExpand = onExpand,
            )
            if (middle.isNotEmpty()) {
                DockMiddlePill(
                    items = middle,
                    currentRoute = currentRoute,
                    onSelect = onSelect,
                    hazeState = effectiveHaze,
                    modifier = Modifier
                        .weight(1f)
                        .height(DockHeight),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            DockCircle(
                item = search,
                selected = currentRoute == search.route,
                onSelect = onSelect,
                size = DockHeight,
                hazeState = effectiveHaze,
                onExpand = null,
            )
        }
    }
}

/** The center liquid-glass pill with a sliding spring lens under the active tab. */
@Composable
private fun DockMiddlePill(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    val touch = rememberLiquidTouch()
    val pressScale by animateFloatAsState(
        targetValue = if (touch.pressed) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "dockPillScale",
    )
    LaunchedEffect(touch.pressed) {
        if (touch.pressed) {
            touch.pressProgress.snapTo(0f)
            touch.pressProgress.animateTo(1f, tween(110))
        } else {
            touch.pressProgress.animateTo(0f, tween(160))
        }
    }

    val selectedIndex = items.indexOfFirst { it.route == currentRoute }
    val showHalo = selectedIndex >= 0 && items[selectedIndex].route != "sessions"
    val animatedIndex by animateFloatAsState(
        targetValue = if (selectedIndex >= 0) selectedIndex.toFloat() else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "dockHaloIndex",
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (showHalo) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "dockHaloAlpha",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .observeLiquidTouch(touch)
            .testTag("bubble"),
    ) {
        // Glass backdrop lives behind the icons so blur/refraction never smear glyphs.
        LiquidNavBackdrop(
            hazeState = hazeState,
            shape = PillShape,
            touch = touch,
            selected = false,
            modifier = Modifier.matchParentSize(),
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            val slotCount = items.size
            val slotWidth = maxWidth / slotCount
            val slotWidthPx = constraints.maxWidth.toFloat() / slotCount

            if (haloAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (animatedIndex * slotWidthPx).roundToInt(),
                                y = 0,
                            )
                        }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = haloAlpha }
                        .clip(PillShape)
                        .background(LiquidNavDefaults.activeHalo),
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    DockTab(
                        item = item,
                        selected = currentRoute == item.route,
                        isCenterHighlight = item.route == "sessions",
                        onSelect = onSelect,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/** A standalone liquid-glass circle (Home on the left, Search on the right). */
@Composable
private fun DockCircle(
    item: BottomNavItem,
    selected: Boolean,
    onSelect: (String) -> Unit,
    size: Dp,
    hazeState: HazeState?,
    onExpand: (() -> Unit)?,
) {
    val touch = rememberLiquidTouch()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "dockCircleScale",
    )
    LaunchedEffect(touch.pressed) {
        if (touch.pressed) {
            touch.pressProgress.snapTo(0f)
            touch.pressProgress.animateTo(1f, tween(110))
        } else {
            touch.pressProgress.animateTo(0f, tween(160))
        }
    }
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .observeLiquidTouch(touch)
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
        LiquidNavBackdrop(
            hazeState = hazeState,
            shape = CircleShape,
            touch = touch,
            selected = selected,
            modifier = Modifier.matchParentSize(),
        )
        val tint by animateColorAsState(
            targetValue = if (selected) VelocityColors.Indigo else Color.White.copy(alpha = 0.96f),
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

/** One destination inside the middle liquid-glass pill. */
@Composable
private fun DockTab(
    item: BottomNavItem,
    selected: Boolean,
    isCenterHighlight: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 620f),
        label = "dockTabScale",
    )
    val haptics = LocalHapticFeedback.current
    val tint by animateColorAsState(
        targetValue = when {
            selected -> VelocityColors.Indigo
            isCenterHighlight -> VelocityColors.Ink
            else -> Color.White.copy(alpha = 0.96f)
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "dockTabTint",
    )
    Box(
        modifier = modifier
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
        if (isCenterHighlight) {
            Box(
                modifier = Modifier
                    .size(CenterCircleSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.14f),
                    )
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (selected) item.icon else item.iconOutline),
                    contentDescription = stringResource(item.labelRes),
                    tint = tint,
                    modifier = Modifier.size(DockGlyph - 1.dp),
                )
            }
        } else {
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
}

/**
 * The layered iOS-style Liquid Glass surface drawn strictly behind the icons:
 * soft drop shadow, Haze backdrop blur (API 31+), saturation boost, subtle
 * AGSL press magnification lens (API 33+), chromatic rim fringe (API 33+),
 * specular sky/bounce sheen, touch spotlight, and crisp gradient hairline rim.
 */
@Composable
private fun LiquidNavBackdrop(
    hazeState: HazeState?,
    shape: Shape,
    touch: LiquidTouchState,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val api31 = Build.VERSION.SDK_INT >= 31
    val api33 = Build.VERSION.SDK_INT >= 33
    val tintBoost by animateFloatAsState(
        targetValue = if (selected) 0.14f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
        label = "dockSelectedTint",
    )
    val glassColor = if (tintBoost > 0f) {
        Color.White.copy(alpha = (0.14f + tintBoost).coerceAtMost(0.45f))
    } else {
        LiquidNavDefaults.glassTint
    }
    val fallbackColor = if (tintBoost > 0f) {
        Color(0xD8E8E8EE)
    } else {
        LiquidNavDefaults.fallbackTint
    }
    val lensShader = if (api33) {
        remember { Api33NavLens.createShader() }
    } else {
        null
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = LiquidNavDefaults.shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = LiquidNavDefaults.shadowAlpha),
                spotColor = Color.Black.copy(alpha = LiquidNavDefaults.shadowAlpha),
            )
            .clip(shape),
    ) {
        // Wrap hazeEffect + sheen inside graphicsLayer so saturation (API 31+)
        // and the AGSL press lens (API 33+) actually process the blurred backdrop.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (api31) {
                        Modifier.graphicsLayer {
                            val matrix = ColorMatrix().apply {
                                setSaturation(LiquidNavDefaults.saturation)
                            }
                            val filter = ColorMatrixColorFilter(matrix)
                            renderEffect = RenderEffect
                                .createColorFilterEffect(filter)
                                .asComposeRenderEffect()
                        }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (api33 && lensShader != null) {
                        Modifier.graphicsLayer {
                            val progress = touch.pressProgress.value
                            if (progress > 0.01f) {
                                renderEffect = Api33NavLens.buildEffect(
                                    shader = lensShader,
                                    center = touch.position,
                                    radius = maxOf(size.width, size.height) * 0.65f,
                                    progress = progress,
                                )
                            } else {
                                renderEffect = null
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (hazeState != null) {
                        Modifier.hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = Color.Transparent,
                                tints = listOf(HazeTint(glassColor)),
                                blurRadius = LiquidNavDefaults.blurRadius,
                                noiseFactor = LiquidNavDefaults.noiseFactor,
                                fallbackTint = HazeTint(fallbackColor),
                            ),
                        )
                    } else {
                        Modifier.background(fallbackColor)
                    },
                )
                .background(LiquidNavDefaults.sheen)
                .drawWithContent {
                    drawContent()
                    val progress = touch.pressProgress.value
                    if (progress > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.34f * progress),
                                    Color.Transparent,
                                ),
                                center = touch.position,
                                radius = size.minDimension * 1.1f,
                            ),
                        )
                    }
                },
        )
        // Rim and chromatic edge dispersion stay crisp and undistorted on the boundary.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (api33) {
                        Modifier.drawBehind {
                            val outline = shape.createOutline(size, layoutDirection, this)
                            val stroke = Stroke(width = LiquidNavDefaults.chromaWidth.toPx())
                            translate(left = LiquidNavDefaults.chromaOffsetPx) {
                                drawNavOutlineStroke(
                                    outline = outline,
                                    color = Color(0xFFFF4D6D).copy(alpha = LiquidNavDefaults.chromaAlpha),
                                    stroke = stroke,
                                )
                            }
                            translate(left = -LiquidNavDefaults.chromaOffsetPx) {
                                drawNavOutlineStroke(
                                    outline = outline,
                                    color = Color(0xFF3A86FF).copy(alpha = LiquidNavDefaults.chromaAlpha),
                                    stroke = stroke,
                                )
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .border(
                    width = LiquidNavDefaults.rimWidth,
                    brush = LiquidNavDefaults.rim,
                    shape = shape,
                ),
        )
    }
}

/** Observes touch position without consuming events so child tab clicks fire normally. */
private fun Modifier.observeLiquidTouch(touch: LiquidTouchState): Modifier =
    pointerInput(touch) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touch.position = down.position
            touch.pressed = true
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                touch.position = change.position
                if (!change.pressed) break
            }
            touch.pressed = false
        }
    }

/** Strokes only an outline's boundary for the chromatic edge dispersion. */
private fun DrawScope.drawNavOutlineStroke(outline: Outline, color: Color, stroke: Stroke) {
    when (outline) {
        is Outline.Rectangle -> drawRect(
            color = color,
            topLeft = outline.rect.topLeft,
            size = outline.rect.size,
            style = stroke,
        )

        is Outline.Rounded -> drawRoundRect(
            color = color,
            topLeft = Offset(outline.roundRect.left, outline.roundRect.top),
            size = Size(outline.roundRect.width, outline.roundRect.height),
            cornerRadius = CornerRadius(
                outline.roundRect.topLeftCornerRadius.x,
                outline.roundRect.topLeftCornerRadius.y,
            ),
            style = stroke,
        )

        is Outline.Generic -> drawPath(
            path = outline.path,
            color = color,
            style = stroke,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33NavLens {
    fun createShader(): RuntimeShader = RuntimeShader(NAV_REFRACTION_SHADER_SRC.trimIndent())

    fun buildEffect(
        shader: RuntimeShader,
        center: Offset,
        radius: Float,
        progress: Float,
    ) = run {
        shader.setFloatUniform("uCenter", center.x, center.y)
        shader.setFloatUniform("uRadius", radius.coerceAtLeast(1f))
        shader.setFloatUniform("uProgress", progress)
        RenderEffect
            .createRuntimeShaderEffect(shader, "uContent")
            .asComposeRenderEffect()
    }
}

private const val NAV_REFRACTION_SHADER_SRC = """
    uniform shader uContent;
    uniform float2 uCenter;
    uniform float uRadius;
    uniform float uProgress;

    half4 main(float2 p) {
        float2 toC = p - uCenter;
        float r = length(toC);
        float k = 1.0 - 0.08 * uProgress * max(0.0, 1.0 - r / uRadius);
        return uContent.eval(uCenter + toC * k);
    }
"""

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
