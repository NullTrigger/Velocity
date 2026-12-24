/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.nodes.R

/**
 * The Velocity light palette. The reference screens are a white page, black
 * type, a single deep indigo for selection, and frosted white glass for every
 * floating control. The dark Spartial tokens stay untouched so legacy screens
 * still compile while they are migrated one by one.
 */
object VelocityColors {
    /** The page. Pure white, the way the reference sheets are drawn. */
    val Page = Color(0xFFFFFFFF)
    val PageSoft = Color(0xFFF7F7F9)

    /** Type. */
    val Ink = Color(0xFF0B0B0F)
    val InkSoft = Color(0xFF6E6E78)
    val InkFaint = Color(0xFF9C9CA5)

    /** The one accent: the selected tab, the wordmark, the play ring. */
    val Indigo = Color(0xFF2D2A8C)
    val IndigoBright = Color(0xFF4A44C9)
    val IndigoSoft = Color(0xFFEDEDFA)

    /** Frosted glass: white film, hairline, soft shadow. */
    val GlassTop = Color(0xD9FFFFFF)
    val GlassBottom = Color(0xA8FFFFFF)
    val GlassBorder = Color(0xB8FFFFFF)
    val GlassLine = Color(0x14000000)
    val Shadow = Color(0x26000000)

    /** Neutral card surfaces on the white page. */
    val Card = Color(0xFFFFFFFF)
    val CardLine = Color(0x14000000)
    val TagFill = Color(0x33FFFFFF)
    val ScrimTop = Color(0x66000000)
    val ScrimBottom = Color(0xCC000000)

    /** The home screen's violet backdrop, sampled from the supplied reference. */
    val VioletTop = Color(0xFF4333A0)
    val Violet = Color(0xFF382A8E)
    val VioletDeep = Color(0xFF281D70)
    val VioletGlow = Color(0x664A39C6)
    val Lavender = Color(0xFFD8D0FF)
    val LavenderSoft = Color(0xFFB7ADEF)
    val OnViolet = Color(0xFFFFFFFF)
    val OnVioletSoft = Color(0xB8FFFFFF)
}

/** Thin signature face for the "Velocity" headers (Sacramento, OFL). */
val VelocityScriptFamily = FontFamily(Font(R.font.velocity_script, FontWeight.Normal))

/** Heavier brush face for the onboarding wordmark (Yellowtail, Apache-2.0). */
val VelocityBrushFamily = FontFamily(Font(R.font.velocity_brush, FontWeight.Normal))

/**
 * The neon script logo from the reference: "Velocity" as a hollow white
 * outline with a soft glow, drawn with the signature script face. The outer
 * layers blur on API 31+; older devices fall back to a wider translucent
 * stroke, so the mark stays legible everywhere.
 */
@Composable
fun VelocityNeonLogo(
    modifier: Modifier = Modifier,
    size: TextUnit = 40.sp,
    text: String = "Velocity",
) {
    val strokeWidth = with(androidx.compose.ui.platform.LocalDensity.current) {
        1.4.dp.toPx()
    }
    fun outline(width: Float, alpha: Float): TextStyle = TextStyle(
        fontFamily = VelocityScriptFamily,
        fontWeight = FontWeight.Normal,
        fontSize = size,
        lineHeight = (size.value * 1.3f).sp,
        color = Color.White.copy(alpha = alpha),
        drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
            width = width,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        ),
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = outline(strokeWidth * 4.2f, 0.26f),
            maxLines = 1,
            modifier = Modifier
                .blur(10.dp)
                .alpha(0.85f),
        )
        Text(
            text = text,
            style = outline(strokeWidth * 2.2f, 0.48f),
            maxLines = 1,
            modifier = Modifier.blur(4.dp),
        )
        Text(
            text = text,
            style = outline(strokeWidth, 0.97f),
            maxLines = 1,
        )
    }
}

/**
 * The "Velocity" script wordmark. [size] is the font size; the line height is
 * kept generous so the descender of the y is never clipped.
 */
@Composable
fun VelocityWordmark(
    modifier: Modifier = Modifier,
    size: TextUnit = 30.sp,
    color: Color = VelocityColors.Indigo,
    brush: Boolean = false,
    text: String = "Velocity",
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = TextStyle(
            fontFamily = if (brush) VelocityBrushFamily else VelocityScriptFamily,
            fontWeight = FontWeight.Normal,
            fontSize = size,
            lineHeight = (size.value * 1.35f).sp,
            letterSpacing = 0.sp,
        ),
        maxLines = 1,
    )
}

/**
 * The black brush "Velocity." mark shared by the launch loading screen and
 * the login page. Sized from the page width so it spans just under half the
 * screen on any phone, matching the reference frames.
 */
@Composable
fun VelocitySplashWordmark(
    modifier: Modifier = Modifier,
    color: Color = Color.Black,
) {
    val widthDp = LocalConfiguration.current.screenWidthDp
    VelocityWordmark(
        modifier = modifier,
        size = (widthDp * 0.14f).sp,
        brush = true,
        color = color,
        text = "Velocity.",
    )
}

/**
 * One frosted-glass surface: soft shadow, white film gradient, hairline, fully
 * clipped to [shape]. A gradient rather than a blur so it renders identically
 * from API 26 up; where a real backdrop exists the caller can layer its own
 * haze behind this.
 */
fun Modifier.velocityGlass(
    shape: Shape = CircleShape,
    top: Color = VelocityColors.GlassTop,
    bottom: Color = VelocityColors.GlassBottom,
    borderColor: Color = VelocityColors.GlassBorder,
    borderWidth: Dp = 1.dp,
    shadow: Dp = 14.dp,
): Modifier = this
    .shadow(
        elevation = shadow,
        shape = shape,
        clip = false,
        ambientColor = VelocityColors.Shadow,
        spotColor = VelocityColors.Shadow,
    )
    .clip(shape)
    .background(Brush.verticalGradient(listOf(top, bottom)), shape)
    .border(borderWidth, borderColor, shape)

/**
 * Light system bars for the Velocity screens: dark status icons on the white
 * page. Idempotent and cheap, called once per screen.
 */
@Composable
fun VelocityLightBars() {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }
}

/**
 * White system icons for the violet Home backdrop, so the clock and battery
 * stay readable over the deep purple instead of flipping to dark.
 */
@Composable
fun VelocityVioletBars() {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
}
