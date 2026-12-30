/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.trending

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.core.model.Track
import app.nodes.ui.components.AddToPlaylistBus
import app.nodes.ui.components.Artwork
import app.nodes.ui.components.sourceErrorMessage
import app.nodes.ui.screens.player.PlayerViewModel
import app.nodes.ui.screens.settings.YoutubeRegions
import app.nodes.ui.screens.settings.regionLabel
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.TheSignatureFamily
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.VelocityLightBars
import app.nodes.ui.theme.VelocityWordmark
import app.nodes.ui.theme.velocityGlass
import kotlinx.coroutines.launch

/**
 * Trending, drawn to the same light reference sheet as the album page.
 *
 * Top to bottom: back circle, centered script wordmark and a sparkle circle
 * (shuffle); a frosted "Connect Spotify" pill; a swipeable cover flow of
 * rounded covers where the leading chart cover sits upright and swiping
 * snaps to the next or previous song; source, title and track count;
 * a glass transport pill (previous, indigo-ringed play/pause, next); and a
 * three-column grid of numbered artwork tiles that start playback at that
 * row. The floating dock and mini player belong to the app shell and sit
 * over the bottom padding.
 *
 * Data is the provider's chart from [TrendingViewModel]; while it is empty
 * the page shows loading, error or empty copy in place of the fan and grid.
 */
@Composable
fun TrendingScreen(
    onBack: () -> Unit,
    onConnectSpotify: () -> Unit,
    viewModel: TrendingViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.state.collectAsStateWithLifecycle()
    val tracks = state.tracks

    VelocityLightBars()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VelocityColors.Page),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp),
        ) {
            item(key = "top") {
                TrendingTopBar(
                    onBack = onBack,
                    onShuffle = {
                        val shuffled = tracks.shuffled()
                        shuffled.firstOrNull()?.let { playerViewModel.play(it, shuffled) }
                    },
                )
            }

            item(key = "spotify") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val connect = stringResource(R.string.velocity_connect_spotify)
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .velocityGlass(
                                shape = RoundedCornerShape(percent = 50),
                                shadow = 8.dp,
                            )
                            .clickable(role = Role.Button, onClick = onConnectSpotify)
                            .semantics { contentDescription = connect }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color(0xFF1DB954),
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = connect,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = VelocityColors.Ink,
                        )
                    }
                }
            }

            state.error?.let { error ->
                item(key = "error") {
                    TrendingError(
                        message = sourceErrorMessage(error),
                        onRetry = viewModel::refresh,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
            }

            if (state.loading && tracks.isEmpty()) {
                item(key = "loading") {
                    TrendingNote(stringResource(R.string.velocity_loading))
                }
            }

            if (!state.loading && tracks.isEmpty() && state.error == null) {
                item(key = "empty") {
                    TrendingNote(stringResource(R.string.velocity_no_tracks))
                }
            }

            item(key = "region") {
                TrendingRegionPicker(
                    selected = state.region,
                    onSelect = viewModel::setRegion,
                )
            }

            if (tracks.isNotEmpty()) {
                item(key = "fan") {
                    TrendingCoverFan(
                        tracks = tracks,
                        onPlay = { playerViewModel.play(it, tracks) },
                    )
                }

                item(key = "meta") {
                    val source = state.sourceName.ifBlank {
                        stringResource(R.string.trending_subtitle)
                    }
                    val countLabel = if (tracks.size == 1) {
                        "1 Track"
                    } else {
                        "${tracks.size} Tracks"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 26.dp)
                            .padding(top = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = source,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            color = VelocityColors.InkSoft,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.trending_title),
                            fontFamily = TheSignatureFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 34.sp,
                            lineHeight = 40.sp,
                            letterSpacing = 0.sp,
                            color = VelocityColors.Ink,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = countLabel,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.sp,
                            color = VelocityColors.InkSoft,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                item(key = "graph") {
                    TrendingArtistGraph(tracks = tracks)
                }

                item(key = "transport") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        TrendingTransportPill(
                            isPlaying = playerState.isPlaying,
                            onPrevious = playerViewModel::previous,
                            onTogglePlay = {
                                if (playerState.current == null) {
                                    playerViewModel.play(tracks.first(), tracks)
                                } else {
                                    playerViewModel.togglePlayPause()
                                }
                            },
                            onNext = playerViewModel::next,
                        )
                    }
                }

                item(key = "trending-grid") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(tracks, key = { _, track -> "tile-${track.id}" }) { index, track ->
                            TrendingTrackTile(
                                index = index,
                                track = track,
                                isCurrent = playerState.current?.id == track.id,
                                onClick = { playerViewModel.play(track, tracks) },
                                onLongClick = { AddToPlaylistBus.request(track) },
                                modifier = Modifier.size(width = 122.dp, height = 156.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingTopBar(
    onBack: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrendingGlassCircle(
            onClick = onBack,
            description = stringResource(R.string.cd_back),
            testTag = "trending-back",
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = VelocityColors.Ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            VelocityWordmark(
                size = 36.sp,
                color = VelocityColors.Indigo,
            )
        }
        TrendingGlassCircle(
            onClick = onShuffle,
            description = stringResource(R.string.velocity_shuffle),
            testTag = "trending-shuffle",
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = VelocityColors.Indigo,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun TrendingGlassCircle(
    onClick: () -> Unit,
    description: String,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .velocityGlass(shape = CircleShape, shadow = 8.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Swipeable cover flow: the leading postcard sits upright in front, the next
 * two tracks peek out behind it, and dragging pulls the stack with the finger
 * before the nearest song snaps in. Tapping the front cover starts playback.
 */
@Composable
private fun TrendingCoverFan(
    tracks: List<Track>,
    onPlay: (Track) -> Unit,
) {
    if (tracks.isEmpty()) return
    val count = tracks.size
    val pagerState = rememberPagerState(pageCount = { count })
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(30.dp)
    val cardWidth = 196.dp
    val cardHeight = 222.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(282.dp)
            .padding(top = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 0.dp,
            beyondViewportPageCount = 2,
            verticalAlignment = Alignment.CenterVertically,
        ) { page ->
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .coerceIn(-1f, 1f)
            val distance = abs(pageOffset)
            val dragScale = 1f - (distance * 0.22f).coerceAtMost(0.35f)
            val dragRotation = pageOffset * 14f
            val dragX = pageOffset * 240.dp.value

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f - distance)
                    .graphicsLayer {
                        scaleX = dragScale
                        scaleY = dragScale
                        rotationZ = dragRotation
                        translationX = dragX.dp.toPx()
                        alpha = (1f - distance * 0.35f).coerceIn(0f, 1f)
                    },
                contentAlignment = Alignment.Center,
            ) {
                val track = tracks[page]
                val isFront = page == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .size(width = cardWidth, height = cardHeight)
                        .shadow(
                            elevation = if (isFront) 18.dp else 10.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = VelocityColors.Shadow,
                            spotColor = VelocityColors.Shadow,
                        )
                        .clip(shape)
                        .background(VelocityColors.PageSoft, shape)
                        .then(
                            if (isFront) {
                                Modifier.clickable(role = Role.Button) { onPlay(track) }
                            } else {
                                Modifier.clickable(role = Role.Button) {
                                    scope.launch { pagerState.animateScrollToPage(page) }
                                }
                            },
                        ),
                ) {
                    Artwork(
                        artworkUri = track.artworkUri,
                        title = track.title,
                        modifier = Modifier.fillMaxSize(),
                        shape = shape,
                        contentScale = ContentScale.Crop,
                        targetPx = 700,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.18f),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendingTransportPill(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .width(210.dp)
            .height(58.dp)
            .velocityGlass(shape = RoundedCornerShape(percent = 50)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(R.string.velocity_previous),
            tint = VelocityColors.InkSoft,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onPrevious)
                .padding(4.dp),
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .border(1.6.dp, VelocityColors.Indigo, CircleShape)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) R.string.velocity_pause else R.string.velocity_play,
                ),
                tint = VelocityColors.Indigo,
                modifier = Modifier.size(26.dp),
            )
        }
        Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.velocity_next),
            tint = VelocityColors.InkSoft,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onNext)
                .padding(4.dp),
        )
    }
}

/** Numbered artwork tile; tapping starts the chart at this row. */
@Composable
private fun TrendingTrackTile(
    index: Int,
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(156.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                clip = false,
                ambientColor = VelocityColors.Shadow,
                spotColor = VelocityColors.Shadow,
            )
            .clip(shape)
            .background(VelocityColors.PageSoft)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Artwork(
            artworkUri = track.artworkUri,
            title = track.title,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            contentScale = ContentScale.Crop,
            targetPx = 500,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f),
                    ),
                ),
        )
        Text(
            text = (index + 1).toString(),
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 36.sp,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp),
        )
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(10.dp)
                    .background(VelocityColors.IndigoBright, CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
            )
        }
        Text(
            text = track.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}

/** Frosted failure strip with an indigo Retry pill; absent on a healthy load. */
@Composable
private fun TrendingError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VelocityColors.PageSoft)
            .border(1.dp, VelocityColors.CardLine, shape)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            color = VelocityColors.InkSoft,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.action_retry),
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = VelocityColors.OnViolet,
            modifier = Modifier
                .clip(CircleShape)
                .background(VelocityColors.Indigo)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** Quiet centered copy for the loading and empty states. */
@Composable
private fun TrendingNote(text: String) {
    Text(
        text = text,
        fontFamily = SpartialSans,
        fontSize = 14.sp,
        color = VelocityColors.InkSoft,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
    )
}

/** Country chips that switch the chart to another region. */
@Composable
private fun TrendingRegionPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(YoutubeRegions, key = { it.first }) { (code, _) ->
            val isSelected = code == selected
            val shape = RoundedCornerShape(percent = 50)
            Text(
                text = regionLabel(code),
                fontFamily = SpartialSans,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp,
                color = if (isSelected) VelocityColors.OnViolet else VelocityColors.Ink,
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (isSelected) VelocityColors.Indigo else VelocityColors.PageSoft,
                    )
                    .border(1.dp, VelocityColors.CardLine, shape)
                    .clickable(role = Role.Button) { onSelect(code) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** Horizontal rank bars for the chart's leading tracks. */
@Composable
private fun TrendingArtistGraph(tracks: List<Track>) {
    val top = tracks.take(10)
    if (top.isEmpty()) return
    val maxScore = top.size.toFloat()
    val transition = rememberInfiniteTransition(label = "trending-graph")
    val pulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "trending-graph-grow",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .padding(top = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        top.forEachIndexed { index, track ->
            val fraction = (maxScore - index) / maxScore
            val barLength = fraction * (0.35f + 0.65f * pulse.value)
            Column {
                Text(
                    text = "${index + 1}. ${track.title}",
                    fontFamily = SpartialSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = VelocityColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barLength.coerceIn(0f, 1f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(VelocityColors.Indigo),
                )
            }
        }
    }
}
