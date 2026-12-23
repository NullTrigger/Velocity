/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.ui.components.MessageBanner
import app.nodes.ui.theme.SpartialElevation
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.VelocityLightBars
import app.nodes.ui.theme.VelocitySplashWordmark
import app.nodes.ui.theme.velocityGlass
import kotlin.math.abs
import kotlin.math.floor

/**
 * Screen 1: the Velocity welcome page. A white page, the tagline at the top,
 * the large brush wordmark in the middle, and the two ways in at the bottom -
 * Sign in with Google in a frosted white pill, or continue as a guest - with
 * the one-paragraph promise underneath.
 */
@Composable
fun OnboardingWelcomeScreen(
    onContinue: () -> Unit,
    onOpenWebViewLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        // Navigate from the result itself. The signed-in flag is persistent,
        // so observing it here would also bounce a user who deliberately came
        // back from avatar selection.
        viewModel.onGoogleSignInResult(result.resultCode, result.data, onSignedIn = onContinue)
    }
    VelocityLightBars()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingColors.Background)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp)
                .padding(top = 22.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.velocity_tagline),
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                color = OnboardingColors.Text,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.weight(1f))

            VelocitySplashWordmark(color = OnboardingColors.Text)

            Spacer(Modifier.weight(1f))

            state.notice?.let { notice ->
                MessageBanner(
                    message = stringResource(
                        when (notice) {
                            OnboardingNotice.SIGN_IN_CANCELLED -> R.string.onb_sign_in_cancelled
                            OnboardingNotice.SIGN_IN_FAILED -> R.string.onb_sign_in_failed
                        },
                    ),
                    onDismiss = viewModel::dismissNotice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                )
            }

            if (state.signInMode != OnboardingSignInMode.NONE) {
                VelocityGoogleButton(
                    onClick = {
                        val intent = viewModel.googleSignInIntent()
                        if (intent != null) {
                            // If no activity can take the Google intent, fall
                            // back to the in-app login the other flavour uses.
                            runCatching { signInLauncher.launch(intent) }
                                .onFailure { onOpenWebViewLogin() }
                        } else {
                            onOpenWebViewLogin()
                        }
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.onb_continue_guest),
                    fontFamily = SpartialSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp,
                    color = OnboardingColors.Text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onContinue)
                        .padding(horizontal = 26.dp, vertical = 14.dp),
                )
            } else {
                // A build with no sign-in at all: the guest button is the
                // primary, and there is nothing to explain about accounts.
                OnboardingButton(
                    label = stringResource(R.string.onb_continue_guest),
                    onClick = onContinue,
                    filled = true,
                )
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = stringResource(R.string.velocity_intro),
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = OnboardingColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The frosted white "Sign in with Google" pill from the reference sheet. */
@Composable
private fun VelocityGoogleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.onb_sign_in_google)
    Row(
        modifier = modifier
            .fillMaxWidth(0.88f)
            .height(58.dp)
            .velocityGlass(shape = RoundedCornerShape(percent = 50))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_google_g),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            color = OnboardingColors.Text,
        )
    }
}

/**
 * The welcome page's last line: who made it. The affiliation disclaimer that
 * used to sit above it now lives where it is actually looked for - the About
 * page and the settings footer - and the privacy policy is one tap away in
 * Settings, so this page opens on the name and nothing else.
 */
@Composable
private fun WelcomeFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.onb_footer_credits),
            fontFamily = SpartialSans,
            fontSize = 11.sp,
            color = OnboardingColors.Footer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
        )
    }
}

/** The 56 dp fully rounded onboarding button, filled (primary) or glass. */
@Composable
internal fun OnboardingButton(
    label: String,
    onClick: () -> Unit,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val foreground = if (filled) OnboardingColors.Background else OnboardingColors.Text
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .then(
                if (filled) {
                    Modifier.background(
                        if (enabled) OnboardingColors.Text else OnboardingColors.Text.copy(alpha = 0.3f),
                    )
                } else {
                    Modifier.onbGlass()
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = foreground,
        )
    }
}

// ---------------------------------------------------------------------
// The rotating card carousel.
// ---------------------------------------------------------------------

/** One loop: 2.8 s in the centre, then two 0.5 s moves and two side holds. */
internal const val CAROUSEL_LOOP_MS = 9000

private const val CARD_WIDTH_DP = 180f
private const val CARD_HEIGHT_DP = 250f
private const val SIDE_OFFSET_DP = 118f
private const val SIDE_DROP_DP = 10f
private const val SIDE_SCALE = 0.88f
private const val SIDE_TILT_DEGREES = 40f

/** Where a card sits at one point of the loop. */
internal data class CardPose(
    val translationXDp: Float,
    val translationYDp: Float,
    val scale: Float,
    val rotationY: Float,
)

private val PoseCentre = CardPose(0f, 0f, 1f, 0f)
private val PoseLeft = CardPose(-SIDE_OFFSET_DP, SIDE_DROP_DP, SIDE_SCALE, SIDE_TILT_DEGREES)
private val PoseRight = CardPose(SIDE_OFFSET_DP, SIDE_DROP_DP, SIDE_SCALE, -SIDE_TILT_DEGREES)

private fun lerp(a: CardPose, b: CardPose, t: Float): CardPose = CardPose(
    translationXDp = a.translationXDp + (b.translationXDp - a.translationXDp) * t,
    translationYDp = a.translationYDp + (b.translationYDp - a.translationYDp) * t,
    scale = a.scale + (b.scale - a.scale) * t,
    rotationY = a.rotationY + (b.rotationY - a.rotationY) * t,
)

/** The move curve of the design sheet: cubic-bezier(.65, 0, .35, 1). */
internal fun easeInOutCard(fraction: Float): Float =
    cubicBezierPoint(fraction.coerceIn(0f, 1f), 0.65f, 0f, 0.35f, 1f)

private fun cubicBezierPoint(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    if (x <= 0f) return 0f
    if (x >= 1f) return 1f
    var t = x
    // Three Newton steps on the x curve is plenty at this precision.
    repeat(4) {
        val dx = bezierAxis(t, x1, x2) - x
        val slope = bezierAxisDerivative(t, x1, x2)
        if (slope < 1e-5f && slope > -1e-5f) return@repeat
        t = (t - dx / slope).coerceIn(0f, 1f)
    }
    return bezierAxis(t, y1, y2)
}

private fun bezierAxis(t: Float, a: Float, b: Float): Float {
    val u = 1f - t
    return 3f * u * u * t * a + 3f * u * t * t * b + t * t * t
}

private fun bezierAxisDerivative(t: Float, a: Float, b: Float): Float {
    val u = 1f - t
    return 3f * u * u * a + 6f * u * t * (b - a) + 3f * t * t * (1f - b)
}

/**
 * The loop as a pure function of progress, so the reduced-motion layout and the
 * animation share one schedule: centre until 0.28, glide to the left, hold,
 * glide across (behind the centre card) to the right, hold, glide back in.
 */
internal fun cardPose(progress: Float): CardPose {
    val p = progress - floor(progress)
    return when {
        p < 0.28f -> PoseCentre
        p < 0.33f -> lerp(PoseCentre, PoseLeft, easeInOutCard((p - 0.28f) / 0.05f))
        p < 0.61f -> PoseLeft
        p < 0.66f -> lerp(PoseLeft, PoseRight, easeInOutCard((p - 0.61f) / 0.05f))
        p < 0.94f -> PoseRight
        else -> lerp(PoseRight, PoseCentre, easeInOutCard((p - 0.94f) / 0.06f))
    }
}

private data class WelcomeCard(
    val drawableName: String,
    val titleRes: Int,
    val descriptionRes: Int,
    val fallbackBrush: Brush,
    val fallbackTitleColor: Color,
    /** Where this card starts in the loop: 0 centre, 1/3 left, 2/3 right. */
    val phase: Float,
)

/** The card nearest the middle of the stage, which is the one the dot follows. */
private fun centreCardIndex(cards: List<WelcomeCard>, loop: Float): Int {
    var best = 0
    var bestDistance = Float.MAX_VALUE
    cards.forEachIndexed { index, card ->
        val distance = abs(cardPose(loop + card.phase).translationXDp)
        if (distance < bestDistance) {
            bestDistance = distance
            best = index
        }
    }
    return best
}

/** The stage and its page dots, sharing one clock so they never disagree. */
@Composable
private fun WelcomeShowcase(cards: List<WelcomeCard>) {
    val motionDisabled = rememberAnimatorDisabled()
    val transition = rememberInfiniteTransition(label = "onboarding-carousel")
    val animated by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(CAROUSEL_LOOP_MS, easing = LinearEasing),
        ),
        label = "onboarding-carousel-progress",
    )
    // Reduced motion freezes the schedule at its opening frame, which is
    // already the reference layout: the quality card centred, the other two
    // parked left and right.
    val loop = if (motionDisabled) 0f else animated

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(CARD_HEIGHT_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            cards.forEach { card ->
                val pose = cardPose(loop + card.phase)
                val description = stringResource(card.descriptionRes)
                Box(
                    modifier = Modifier
                        .size(width = CARD_WIDTH_DP.dp, height = CARD_HEIGHT_DP.dp)
                        .graphicsLayer {
                            rotationY = pose.rotationY
                            cameraDistance = 12f * density
                            scaleX = pose.scale
                            scaleY = pose.scale
                            translationX = pose.translationXDp.dp.toPx()
                            translationY = pose.translationYDp.dp.toPx()
                        }
                        .zIndex(pose.scale)
                        .shadow(SpartialElevation.high, RoundedCornerShape(22.dp), clip = false)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .semantics { this.contentDescription = description },
                ) {
                    OnboardingCardArt(
                        drawableName = card.drawableName,
                        title = stringResource(card.titleRes),
                        fallbackBrush = card.fallbackBrush,
                        titleColor = card.fallbackTitleColor,
                        contentDescription = description,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        PageDots(count = cards.size, centre = centreCardIndex(cards, loop))
    }
}

@Composable
private fun PageDots(count: Int, centre: Int) {
    val selected = stringResource(R.string.onb_dot_selected)
    val other = stringResource(R.string.onb_dot_other)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(18.dp),
    ) {
        for (index in 0 until count) {
            val isCentre = index == centre
            Box(
                modifier = Modifier
                    .width(if (isCentre) 18.dp else 6.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCentre) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.35f)
                        },
                    )
                    .semantics {
                        contentDescription = if (isCentre) selected else other
                    },
            )
        }
    }
}
