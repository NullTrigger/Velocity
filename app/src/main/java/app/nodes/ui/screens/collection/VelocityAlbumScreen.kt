/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import app.nodes.R
import app.nodes.core.model.Track
import app.nodes.ui.components.Artwork
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.VelocityLightBars
import app.nodes.ui.theme.VelocityWordmark
import app.nodes.ui.theme.velocityGlass

/**
 * Album detail, drawn to the light reference sheet.
 *
 * Top to bottom: back circle, centered script wordmark and a sparkle circle
 * (shuffle); a frosted "Connect Spotify" pill; a fanned stack of five rounded
 * covers with the current album upright; artist, title and track count;
 * a glass transport pill (previous, indigo-ringed play/pause, next); and a
 * three-column grid of numbered artwork tiles that start playback at that
 * row. The floating dock belongs to the app shell and sits over the bottom
 * padding.
 */
@Composable
fun VelocityAlbumScreen(
    albumName: String,
    tracks: List<Track>,
    loading: Boolean,
    isPlaying: Boolean,
    currentTrackId: String?,
    onBack: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onConnectSpotify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VelocityLightBars()
    val artist = tracks.firstOrNull { !it.artist.isBlank() }?.artist
        ?: tracks.firstNotNullOfOrNull { it.album?.takeIf { name -> name.isNotBlank() } }
        ?: ""
    val countLabel = if (tracks.size == 1) "1 Track" else "${tracks.size} Tracks"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VelocityColors.Page),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp),
        ) {
            item(key = "top") {
                VelocityAlbumTopBar(
                    onBack = onBack,
                    onShuffle = onShuffle,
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

            item(key = "fan") {
                AlbumCoverFan(
                    tracks = tracks,
                    albumName = albumName,
                )
            }

            item(key = "meta") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp)
                        .padding(top = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (artist.isNotBlank()) {
                        Text(
                            text = artist,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            color = VelocityColors.InkSoft,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = albumName,
                        fontFamily = SpartialSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 27.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-0.5).sp,
                        color = VelocityColors.Ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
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

            item(key = "transport") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AlbumTransportPill(
                        isPlaying = isPlaying,
                        onPrevious = onPrevious,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                    )
                }
            }

            if (tracks.isNotEmpty()) {
                val rows = tracks.chunked(3)
                items(rows.size, key = { "row-$it" }) { rowIndex ->
                    val row = rows[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEachIndexed { column, track ->
                            val index = rowIndex * 3 + column
                            AlbumTrackTile(
                                index = index,
                                track = track,
                                isCurrent = currentTrackId == track.id,
                                onClick = { onPlayTrack(index) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                item(key = "empty") {
                    val label = if (loading) "Loading tracks…" else "No tracks here yet"
                    Text(
                        text = label,
                        fontFamily = SpartialSans,
                        fontSize = 14.sp,
                        color = VelocityColors.InkSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VelocityAlbumTopBar(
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
        GlassCircleButton(
            onClick = onBack,
            description = stringResource(R.string.cd_back),
            testTag = "album-back",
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
        GlassCircleButton(
            onClick = onShuffle,
            description = stringResource(R.string.velocity_shuffle),
            testTag = "album-shuffle",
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
private fun GlassCircleButton(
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

private data class FanSlot(
    val angle: Float,
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val layer: Float,
)

private val FanSlots = listOf(
    FanSlot(angle = -24f, offsetX = -150f, offsetY = 26f, scale = 0.80f, layer = 1f),
    FanSlot(angle = -12f, offsetX = -86f, offsetY = 8f, scale = 0.92f, layer = 2f),
    FanSlot(angle = 0f, offsetX = 0f, offsetY = 0f, scale = 1f, layer = 5f),
    FanSlot(angle = 10f, offsetX = 86f, offsetY = 10f, scale = 0.92f, layer = 2f),
    FanSlot(angle = 22f, offsetX = 148f, offsetY = 28f, scale = 0.80f, layer = 1f),
)

/** Five rounded covers fanned around the upright current album. */
@Composable
private fun AlbumCoverFan(
    tracks: List<Track>,
    albumName: String,
) {
    val arts = tracks.map { it.artworkUri }.filter { !it.isNullOrBlank() }.distinct()
    val titles = tracks.map { it.title }.distinct()
    val shape = RoundedCornerShape(30.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(282.dp)
            .padding(top = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        FanSlots.forEachIndexed { index, slot ->
            val artworkUri = when {
                arts.isEmpty() -> null
                else -> arts[index % arts.size]
            }
            val title = titles.getOrElse(index) { albumName }
            Box(
                modifier = Modifier
                    .zIndex(slot.layer)
                    .size(width = 196.dp, height = 222.dp)
                    .graphicsTransform(slot)
                    .shadow(
                        elevation = 18.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = VelocityColors.Shadow,
                        spotColor = VelocityColors.Shadow,
                    )
                    .clip(shape)
                    .background(VelocityColors.PageSoft, shape),
            ) {
                Artwork(
                    artworkUri = artworkUri,
                    title = title.ifBlank { albumName },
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

/** Rotation, fan offsets and scale for one cover card. */
private fun Modifier.graphicsTransform(slot: FanSlot): Modifier =
    graphicsLayer {
        rotationZ = slot.angle
        translationX = slot.offsetX.dp.toPx()
        translationY = slot.offsetY.dp.toPx()
        scaleX = slot.scale
        scaleY = slot.scale
    }

@Composable
private fun AlbumTransportPill(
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

/** Numbered artwork tile; tapping starts the album at this row. */
@Composable
private fun AlbumTrackTile(
    index: Int,
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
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
            .clickable(role = Role.Button, onClick = onClick),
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
