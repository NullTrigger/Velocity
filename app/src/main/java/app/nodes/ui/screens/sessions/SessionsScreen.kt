/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.sessions

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.core.session.RoomStatus
import app.nodes.core.session.RoomUiState
import app.nodes.ui.components.BarCollapseOnScroll
import app.nodes.ui.screens.onboarding.OnboardingAvatar
import app.nodes.ui.screens.onboarding.OnboardingRules
import app.nodes.ui.screens.onboarding.rememberAnimatorDisabled
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.SpartialSpacing
import app.nodes.ui.theme.SpartialWhite
import app.nodes.ui.theme.TheSignatureFamily
import app.nodes.ui.theme.VelocityBrushFamily
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.VelocityLightBars
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sessions - the Listen Together playground.
 *
 * Out of a room it is the playground: the profile avatar in the middle, every
 * other bundled avatar orbiting it and the two ways in - Join and Create -
 * pinned under the system. Join asks for the six-character room code in a
 * small sheet; Create starts straight away under the profile name. Nothing is
 * asked twice: the name and avatar were picked in onboarding and can be
 * changed in Profile.
 *
 * In a room it shows the same ticket to the host and to everyone who joined
 * it, because the room is the same room whichever end you hold: the code is
 * the invite, printed on the stub.
 */
@Composable
fun SessionsScreen(
    viewModel: SessionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val avatarId by viewModel.profileAvatarId.collectAsStateWithLifecycle()
    val code by viewModel.code.collectAsStateWithLifecycle()
    val pendingConnect by viewModel.pendingConnect.collectAsStateWithLifecycle()

    // One-time, before the first connection: what crosses the socket, and who
    // runs the server. Asked again never; answered "not now", nothing connects.
    if (pendingConnect != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissConnect,
            containerColor = Color(0xFF15171B),
            title = {
                Text(stringResource(R.string.sessions_consent_title), color = SpartialWhite)
            },
            text = {
                Text(
                    text = stringResource(R.string.sessions_consent_body),
                    color = Color(0xFF9EA0A8),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmConnect) {
                    Text(stringResource(R.string.sessions_consent_accept), color = SpartialWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissConnect) {
                    Text(stringResource(R.string.sessions_consent_decline), color = Color(0xFF9EA0A8))
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    val inRoom = state.status == RoomStatus.IN_ROOM && state.code.isNotBlank()

    VelocityLightBars()

    if (inRoom) {
        RoomView(
            state = state,
            name = name,
            onLeave = viewModel::leave,
            onApprove = viewModel::approve,
            onDecline = viewModel::decline,
            onClearNotice = viewModel::clearNotice,
        )
        return
    }

    var joinOpen by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(VelocityColors.Page),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.sessions_playground_title),
                fontFamily = TheSignatureFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 46.sp,
                lineHeight = 58.sp,
                color = VelocityColors.Indigo,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )

            // The playground orbit takes the space between title and buttons.
            // It needs a minimum height to avoid clipping avatars. It sits a
            // little high so the buttons clear the mini player below.
            Box(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AvatarOrbit(centerAvatarId = avatarId)
            }

            state.notice?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(VelocityColors.PageSoft)
                        .clickable(onClick = viewModel::clearNotice)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message,
                        fontFamily = SpartialSans,
                        fontSize = 13.sp,
                        color = VelocityColors.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.sessions_dismiss),
                        fontFamily = SpartialSans,
                        fontSize = 12.sp,
                        color = VelocityColors.InkSoft,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(bottom = SpartialSpacing.dockSpace),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaygroundButton(
                    label = stringResource(R.string.sessions_join),
                    onClick = { joinOpen = true },
                    solid = true,
                    modifier = Modifier.weight(1f),
                )
                PlaygroundButton(
                    label = stringResource(R.string.sessions_create),
                    onClick = viewModel::create,
                    solid = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (joinOpen) {
        AlertDialog(
            onDismissRequest = { joinOpen = false },
            containerColor = Color(0xFF15171B),
            title = {
                Text(stringResource(R.string.sessions_join_title), color = SpartialWhite)
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.sessions_join_body),
                        color = Color(0xFF9EA0A8),
                        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                    )
                    Spacer(Modifier.height(14.dp))
                    PillField(
                        value = code,
                        onValueChange = viewModel::setCode,
                        placeholder = stringResource(R.string.sessions_code_placeholder),
                        imeAction = ImeAction.Done,
                        onDone = {
                            joinOpen = false
                            viewModel.join()
                        },
                        letterSpacing = 4.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        joinOpen = false
                        viewModel.join()
                    },
                ) {
                    Text(stringResource(R.string.sessions_join), color = SpartialWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { joinOpen = false }) {
                    Text(stringResource(R.string.sessions_dismiss), color = Color(0xFF9EA0A8))
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }
}

/**
 * The room. A light page holding the ticket, the leave control, the host's
 * door list and the one-line role hint.
 */
@Composable
private fun RoomView(
    state: RoomUiState,
    name: String,
    onLeave: () -> Unit,
    onApprove: (String) -> Unit,
    onDecline: (String) -> Unit,
    onClearNotice: () -> Unit,
) {
    val listState = rememberLazyListState()
    BarCollapseOnScroll(listState)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VelocityColors.Page),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.sessions_title),
            fontFamily = TheSignatureFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 42.sp,
            lineHeight = 52.sp,
            color = VelocityColors.Indigo,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 8.dp),
        )
        Text(
            text = stringResource(R.string.sessions_subtitle),
            fontFamily = SpartialSans,
            fontSize = 14.sp,
            color = VelocityColors.InkSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.notice?.let { message ->
                item(key = "notice") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VelocityColors.PageSoft)
                            .clickable(onClick = onClearNotice)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message,
                            fontFamily = SpartialSans,
                            fontSize = 13.sp,
                            color = VelocityColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.sessions_dismiss),
                            fontFamily = SpartialSans,
                            fontSize = 12.sp,
                            color = VelocityColors.InkSoft,
                        )
                    }
                }
            }

            item(key = "ticket") {
                SessionTicket(state = state, name = name)
            }

            item(key = "leave") {
                PlaygroundButton(
                    label = stringResource(
                        if (state.isHost) R.string.sessions_stop else R.string.sessions_leave_session,
                    ),
                    onClick = onLeave,
                    solid = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }

            if (state.isHost && state.pending.isNotEmpty()) {
                item(key = "pending") {
                    PendingCard(
                        names = state.pending.map { it.username },
                        onApprove = { index -> onApprove(state.pending[index].userId) },
                        onDecline = { index -> onDecline(state.pending[index].userId) },
                    )
                }
            }

            item(key = "role-hint") {
                Text(
                    text = stringResource(
                        if (state.isHost) R.string.sessions_host_hint else R.string.sessions_guest_hint,
                    ),
                    fontFamily = SpartialSans,
                    fontSize = 13.sp,
                    color = VelocityColors.InkSoft,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * The two ways into a room, as drawn in the reference: a solid indigo pill
 * for Join and a white pill with an ink outline for Create. The label wears the
 * brush face, so both read as the same hand-drawn pair.
 */
@Composable
private fun PlaygroundButton(
    label: String,
    onClick: () -> Unit,
    solid: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(shape)
            .background(if (solid) VelocityColors.Indigo else VelocityColors.Page)
            .border(1.5.dp, if (solid) Color.Transparent else VelocityColors.Ink, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = VelocityBrushFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 29.sp,
            lineHeight = 34.sp,
            color = if (solid) Color.White else VelocityColors.Ink,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The Sessions playground: the listener's chosen avatar sits at the centre and
 * every other bundled avatar orbits it on two faint rings, like planets round
 * a sun. Each avatar id is drawn exactly once - the centre is excluded from
 * the orbiters - and the whole system stops moving when the system animation
 * scale is off.
 */
@Composable
private fun AvatarOrbit(
    centerAvatarId: Int,
    modifier: Modifier = Modifier,
) {
    val orbiters = remember(centerAvatarId) {
        (OnboardingRules.MIN_AVATAR..OnboardingRules.MAX_AVATAR).filter { it != centerAvatarId }
    }
    val outer = orbiters.chunked(ORBIT_GROUP).getOrElse(0) { emptyList() }
    val inner = orbiters.chunked(ORBIT_GROUP).getOrElse(1) { emptyList() }

    val reduceMotion = rememberAnimatorDisabled()
    val transition = rememberInfiniteTransition(label = "avatarOrbit")
    val outerSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(OUTER_PERIOD_MS, easing = LinearEasing)),
        label = "outerSpin",
    )
    val innerSpin by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(INNER_PERIOD_MS, easing = LinearEasing)),
        label = "innerSpin",
    )
    val outerAngle = if (reduceMotion) 0f else outerSpin
    val innerAngle = if (reduceMotion) 0f else innerSpin

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val outerAvatar = 72.dp
        val innerAvatar = 54.dp
        val centerAvatar = 88.dp
        val outerAvatarPx = with(density) { outerAvatar.toPx() }
        val innerAvatarPx = with(density) { innerAvatar.toPx() }
        val centerAvatarPx = with(density) { centerAvatar.toPx() }

        // Radii are derived from the available box, leaving margin for the full
        // avatar diameter so nothing clips at the edge.
        val shortSide = minOf(widthPx, heightPx)
        val outerRadius = (shortSide * 0.42f).coerceAtMost(shortSide / 2f - outerAvatarPx / 2f - 8f)
        val innerMin = centerAvatarPx / 2f + innerAvatarPx / 2f + 12f
        val innerMax = outerRadius - innerAvatarPx / 2f - outerAvatarPx / 2f - 8f
        val innerRadius = if (innerMax > innerMin) {
            (innerMin + innerMax) / 2f
        } else {
            innerMin
        }

        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = RingColor,
                radius = outerRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = RingColor,
                radius = innerRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        OnboardingAvatar(
            id = centerAvatarId,
            diameter = centerAvatar,
            contentDescription = stringResource(R.string.sessions_you_avatar),
        )

        outer.forEachIndexed { index, id ->
            val step = 360f / outer.size
            val rad = Math.toRadians((outerAngle + index * step).toDouble())
            // The Box centres every child before applying offset, so only the
            // polar vector from the centre belongs here. Adding width/2 again
            // pushed the whole orbit off the right and bottom edges.
            val dx = (cos(rad) * outerRadius).toFloat()
            val dy = (sin(rad) * outerRadius).toFloat()
            OnboardingAvatar(
                id = id,
                diameter = outerAvatar,
                modifier = Modifier.offset { IntOffset(dx.roundToInt(), dy.roundToInt()) },
            )
        }

        inner.forEachIndexed { index, id ->
            val step = 360f / inner.size
            // Half a step of phase keeps the inner planets between the outer
            // ones instead of lining up behind them.
            val rad = Math.toRadians((innerAngle + 180f / inner.size + index * step).toDouble())
            val dx = (cos(rad) * innerRadius).toFloat()
            val dy = (sin(rad) * innerRadius).toFloat()
            OnboardingAvatar(
                id = id,
                diameter = innerAvatar,
                modifier = Modifier.offset { IntOffset(dx.roundToInt(), dy.roundToInt()) },
            )
        }
    }
}

private const val ORBIT_GROUP = 4
private const val OUTER_PERIOD_MS = 60_000
private const val INNER_PERIOD_MS = 44_000
private val RingColor = Color(0xFFE6E3F7)

/**
 * The ticket. Same card for the host and for everyone who joined with the code,
 * because both ends hold the same room: who is playing, how many are in it,
 * when this device got in, what is on now, and the code on the stub.
 */
@Composable
private fun SessionTicket(
    state: RoomUiState,
    name: String,
) {
    val hostName = state.hostName.ifBlank { name }
    val from = remember(state.startedAtMs) {
        if (state.startedAtMs <= 0L) "" else DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.startedAtMs))
    }
    val track = state.playingTrack

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(30.dp), clip = false, ambientColor = VelocityColors.Shadow, spotColor = VelocityColors.Shadow)
            .background(SpartialWhite, RoundedCornerShape(30.dp))
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Image(
            painter = painterResource(R.drawable.sessions_ticket_mark),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(20.dp)),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.sessions_ticket_title, hostName),
            style = TextStyle(
                fontFamily = TheSignatureFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                color = TicketInk,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Perforation()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TicketLabel(stringResource(R.string.sessions_ticket_members, state.members.size + 1))
            Spacer(Modifier.width(16.dp))
            TicketLabel(stringResource(R.string.sessions_ticket_from, from))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.sessions_ticket_playing),
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = TicketLabelColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = track?.let { "${it.title}${if (it.artist.isBlank()) "" else " (${it.artist})"}" }
                ?: stringResource(R.string.sessions_ticket_none),
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = TicketInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Perforation()

        Text(
            text = state.code,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            letterSpacing = 6.sp,
            color = TicketInk,
        )
        Spacer(Modifier.height(8.dp))
        TicketBarcode(code = state.code, modifier = Modifier.fillMaxWidth().height(48.dp))
        Spacer(Modifier.height(18.dp))
    }
}

/** The dashed cut line, with the punch holes that bite into its ends. */
@Composable
private fun Perforation() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val inset = 18.dp.toPx()
            val y = size.height / 2f
            drawLine(
                color = Color(0xFFB9B9BE),
                start = Offset(inset, y),
                end = Offset(size.width - inset, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f)),
            )
        }
        // The holes are the screen showing through the card, so they wear the
        // page colour rather than a fake shadow.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-11).dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(VelocityColors.Page),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 11.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(VelocityColors.Page),
        )
    }
}

/**
 * The stub's barcode.
 *
 * Decorative: the pattern is derived from the code so the same room always
 * prints the same bars, but it is deliberately not a scannable symbology -
 * nobody should be aiming a camera at a phone to join a listening room when
 * they can type six characters.
 */
@Composable
private fun TicketBarcode(code: String, modifier: Modifier = Modifier) {
    val bars = remember(code) { barcodeModules(code) }
    val total = bars.sum().coerceAtLeast(1)
    Canvas(modifier) {
        val unit = size.width / total
        var x = 0f
        var black = true
        for (module in bars) {
            if (black) {
                drawRect(color = TicketInk, topLeft = Offset(x, 0f), size = Size(unit * module, size.height))
            }
            x += unit * module
            black = !black
        }
    }
}

private fun barcodeModules(code: String): List<Int> {
    val out = mutableListOf(2, 1, 2) // quiet start + guard
    code.forEachIndexed { index, char ->
        val seed = char.code + index * 31
        repeat(4) { bit -> out += 1 + ((seed shr bit) and 3) }
    }
    out += 2
    out += 1
    out += 2
    return out
}

/** The grey pill the reference uses for the typed room code. */
@Composable
private fun PillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF2A2C33))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                fontFamily = SpartialSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                letterSpacing = letterSpacing,
                color = SpartialWhite,
            ),
            cursorBrush = SolidColor(SpartialWhite),
            keyboardOptions = KeyboardOptions(imeAction = imeAction, autoCorrectEnabled = false),
            keyboardActions = onDone?.let { done ->
                KeyboardActions(onDone = { done() })
            } ?: KeyboardActions(),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = Color(0xFF9EA0A8),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

/** Host-only: the people waiting at the door. */
@Composable
private fun PendingCard(
    names: List<String>,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelocityColors.PageSoft, RoundedCornerShape(20.dp))
            .padding(14.dp),
    ) {
        Text(
            text = stringResource(R.string.sessions_pending),
            fontFamily = SpartialSans,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = VelocityColors.InkSoft,
        )
        names.forEachIndexed { index, who ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = who,
                    fontFamily = SpartialSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = VelocityColors.Ink,
                    modifier = Modifier.weight(1f),
                )
                PendingAction(
                    label = stringResource(R.string.sessions_approve),
                    onClick = { onApprove(index) },
                    solid = true,
                )
                Spacer(Modifier.width(6.dp))
                PendingAction(
                    label = stringResource(R.string.sessions_decline),
                    onClick = { onDecline(index) },
                    solid = false,
                )
            }
        }
    }
}

/** The small allow/block pills beside a waiting listener. */
@Composable
private fun PendingAction(
    label: String,
    onClick: () -> Unit,
    solid: Boolean,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (solid) VelocityColors.Indigo else VelocityColors.Page)
            .border(1.dp, if (solid) Color.Transparent else VelocityColors.Ink, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = if (solid) Color.White else VelocityColors.Ink,
        )
    }
}

@Composable
private fun TicketLabel(text: String) {
    Text(
        text = text,
        fontFamily = SpartialSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = TicketLabelColor,
    )
}

private val TicketInk = Color(0xFF0B0B0C)
private val TicketLabelColor = Color(0xFF8B7629)
