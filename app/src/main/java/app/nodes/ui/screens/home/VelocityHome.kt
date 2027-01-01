/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.home

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.core.model.HomeSection
import app.nodes.core.model.Track
import app.nodes.ui.components.Artwork
import app.nodes.ui.components.NewSongsPager
import app.nodes.ui.components.ScrollTopBus
import app.nodes.ui.components.sourceErrorMessage
import app.nodes.ui.screens.onboarding.avatarDrawableFor
import app.nodes.ui.screens.player.PlayerViewModel
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.VelocityLightBars
import app.nodes.ui.theme.VelocityWordmark
import app.nodes.ui.theme.velocityGlass

/**
 * Velocity Home, drawn to the light reference sheet: a white page with the
 * indigo script logo.
 *
 * One white scroll: the avatar with its indigo dot, the indigo script
 * "Velocity" logo and a glass settings gear; an exclusive hero rail
 * whose cards carry an eyebrow, bold title, indigo script artist and the
 * cover with a play button; a "BLAST TODAY" rail of white cards holding
 * circular artwork; and a "PLAYLIST OF THE DAY" rail of full-bleed cover cards
 * carrying an Album or Song tag. The floating dock and mini player sit over
 * the page from [app.nodes.ui.navigation.SpartialApp].
 *
 * Data comes from the same [HomeViewModel] the dark page used: banners and
 * section tracks become the exclusive rail and the shelves. While the feed is
 * empty the rails show the reference sheet's own placeholder cards, which are
 * inert until real tracks arrive.
 */
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenSection: (HomeSection) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSuggestions: () -> Unit,
    onOpenTrending: () -> Unit = {},
    onOpenNewReleases: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val profileAvatarId by viewModel.profileAvatarId.collectAsStateWithLifecycle()
    val playerState by playerViewModel.state.collectAsStateWithLifecycle()
    val radioSuggestions by playerViewModel.suggestions.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    VelocityLightBars()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refreshOnOpen() }

    LaunchedEffect(Unit) {
        ScrollTopBus.events.collect { target ->
            if (target == "home") runCatching { listState.scrollToItem(0) }
        }
    }

    // Everything the source knows about, deduped: banners first, then shelves
    // and history. Rows without any way to play or open are dropped.
    val pool = remember(state.banners, state.feed, state.recents, state.loading) {
        (state.banners + state.feed.sections.flatMap { it.tracks } + state.recents)
            .filter { it.isOpenableRow() }
            .distinctBy { it.id }
    }

    fun openTrack(track: Track, queue: List<Track>) {
        if (track.isPlayableRow()) {
            playerViewModel.play(
                track,
                queue.filter { it.isPlayableRow() }.ifEmpty { listOf(track) },
            )
            onOpenPlayer()
        } else {
            track.collectionId?.takeIf { it.isNotBlank() }?.let(onOpenCollection)
        }
    }

    val currentTrackId = playerState.current?.id
    // Live radio for whatever is playing leads; before the first play (or
    // when the radio answer is empty) the feed's own suggestions do, and a
    // small feed still falls back to its playable pool so the rail never
    // disappears. The list follows the current track: a new song means new
    // suggestions.
    val homeSuggestions = remember(radioSuggestions, state.newSongs, state.searchSuggestions, pool, currentTrackId) {
        val live = radioSuggestions
            .filter { it.isPlayableRow() && it.id != currentTrackId }
            .distinctBy { it.id }
        val derived = (state.newSongs + state.searchSuggestions)
            .filter { it.isPlayableRow() && it.id != currentTrackId }
            .distinctBy { it.id }
        val fallback = pool
            .filter { it.isPlayableRow() && it.id != currentTrackId }
            .distinctBy { it.id }
        live.ifEmpty { derived }.ifEmpty { fallback }.take(10)
    }

    val heroQueue = pool
    val blastTracks = remember(pool) { pool.drop(1).take(8) }
    val dayTracks = remember(pool) { pool.drop(1 + blastTracks.size).take(10).ifEmpty { pool.take(6) } }
    val exclusiveEyebrow = stringResource(R.string.velocity_section_exclusive)
    val newTracksEyebrow = stringResource(R.string.velocity_section_new_tracks)
    val exclusives: List<VelocityHero> = if (pool.isNotEmpty()) {
        pool.take(4).mapIndexed { index, track ->
            val playable = track.isPlayableRow()
            VelocityHero(
                eyebrow = if (index == 0) exclusiveEyebrow else newTracksEyebrow,
                title = if (playable) {
                    track.album?.takeIf { it.isNotBlank() } ?: track.title
                } else {
                    track.title
                },
                script = track.artist,
                description = if (playable) {
                    listOfNotNull(track.title, track.album).distinct().joinToString(" · ")
                } else {
                    stringResource(R.string.velocity_tap_to_open)
                },
                artworkUri = track.artworkUri,
                onPlay = { openTrack(track, heroQueue) },
            )
        }
    } else {
        listOf(
            VelocityHero(
                eyebrow = exclusiveEyebrow,
                title = "Best Songs for 2026",
                script = "Velora Music",
                description = "The songs that brought from reflect to release in 2026.",
                artworkUri = null,
                onPlay = null,
            ),
            VelocityHero(
                eyebrow = newTracksEyebrow,
                title = "Wicked: For Good",
                script = "Wicked Movie Collection",
                description = "The soundtracks everyone has on repeat this week.",
                artworkUri = null,
                onPlay = null,
            ),
        )
    }

    val blastCards: List<VelocityCard> = if (blastTracks.isNotEmpty()) {
        blastTracks.map { track ->
            VelocityCard(
                key = track.id,
                artworkUri = track.artworkUri,
                title = track.album?.takeIf { it.isNotBlank() } ?: track.title,
                subtitle = track.artist,
                eyebrow = stringResource(R.string.velocity_tag_public),
                tag = null,
                onTap = { openTrack(track, pool) },
            )
        }
    } else {
        listOf(
            VelocityCard("ph-pop", null, "Pop Sauce", "Next gen pop: Haute & Freddy", "PUBLIC PLAYLIST", null, null),
            VelocityCard("ph-new", null, "New Music, Fri.", "New music from Travis Scott", "PUBLIC PLAYLIST", null, null),
        )
    }

    val dayCards: List<VelocityCard> = if (dayTracks.isNotEmpty()) {
        dayTracks.mapIndexed { index, track ->
            val tag = when {
                track.isPlayableRow() -> if (!track.album.isNullOrBlank()) {
                    stringResource(R.string.velocity_tag_album)
                } else {
                    stringResource(R.string.velocity_tag_song)
                }
                track.artist.equals("Playlist", ignoreCase = true) ->
                    stringResource(R.string.playlist_kicker)
                else -> stringResource(R.string.velocity_tag_album)
            }
            VelocityCard(
                key = "${track.id}-$index",
                artworkUri = track.artworkUri,
                title = track.title,
                subtitle = track.artist,
                eyebrow = null,
                tag = tag,
                onTap = { openTrack(track, pool) },
            )
        }
    } else {
        listOf(
            VelocityCard("ph-day-1", null, "Quiet machines", "Placeholder catalogue", null, "Album", null),
            VelocityCard("ph-day-2", null, "Electric sketches", "Placeholder catalogue", null, "Song", null),
            VelocityCard("ph-day-3", null, "Slow bloom", "Placeholder catalogue", null, "Album", null),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VelocityColors.Page),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp),
        ) {
            item(key = "header") {
                VelocityHomeHeader(
                    avatarId = profileAvatarId,
                    onOpenSettings = onOpenSettings,
                )
            }

            state.error?.let { error ->
                item(key = "error") {
                    VelocityHomeError(
                        message = sourceErrorMessage(error),
                        onRetry = viewModel::refresh,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            item(key = "hero") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(exclusives.size, key = { "ex-$it-${exclusives[it].artworkUri}" }) { index ->
                        VelocityHeroColumn(hero = exclusives[index])
                    }
                }
            }

            item(key = "blast-label") {
                VelocitySectionLabel(
                    text = stringResource(R.string.velocity_section_blast),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                )
            }

            item(key = "blast-rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(blastCards.size, key = { blastCards[it].key }) { index ->
                        VelocityBlastCard(card = blastCards[index])
                    }
                }
            }

            item(key = "day-label") {
                VelocitySectionLabel(
                    text = stringResource(R.string.velocity_section_pod),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 12.dp),
                )
            }

            item(key = "day-rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(dayCards.size, key = { dayCards[it].key }) { index ->
                        VelocityDayCard(card = dayCards[index])
                    }
                }
            }

            item(key = "for-you") {
                if (homeSuggestions.isNotEmpty() || state.loading) {
                    NewSongsPager(
                        songs = homeSuggestions,
                        loading = state.loading,
                        onPlay = { track, queue ->
                            openTrack(track, queue.ifEmpty { homeSuggestions })
                        },
                        onSeeAll = onOpenSuggestions,
                        modifier = Modifier.padding(top = 26.dp),
                        light = true,
                    )
                }
            }
        }
    }
}

/** Frosted failure strip with a white Retry pill; absent on a healthy load. */
@Composable
private fun VelocityHomeError(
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

/** Banner at the top: avatar with its indigo dot, script logo, glass gear. */
@Composable
private fun VelocityHomeHeader(
    avatarId: Int,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 18.dp)
            .height(50.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .align(Alignment.CenterStart)
                .background(VelocityColors.PageSoft, CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        ) {
            Image(
                painter = painterResource(avatarDrawableFor(avatarId)),
                contentDescription = stringResource(R.string.onb_avatar_preview),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(CircleShape),
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.TopEnd)
                    .background(VelocityColors.Page, CircleShape)
                    .padding(2.dp)
                    .background(VelocityColors.Indigo, CircleShape),
            )
        }

        VelocityWordmark(
            text = "Velocity",
            size = 40.sp,
            color = VelocityColors.Indigo,
            modifier = Modifier.align(Alignment.Center),
        )

        Box(
            modifier = Modifier
                .size(46.dp)
                .align(Alignment.CenterEnd)
                .velocityGlass(
                    shape = CircleShape,
                    borderColor = VelocityColors.GlassLine,
                    shadow = 8.dp,
                )
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .semantics { contentDescription = "Open settings" }
                .testTag("home-settings"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = VelocityColors.Ink,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private data class VelocityHero(
    val eyebrow: String,
    val title: String,
    val script: String,
    val description: String,
    val artworkUri: String?,
    val onPlay: (() -> Unit)?,
)

/**
 * One slot of the exclusive hero rail: eyebrow, bold title, indigo script
 * artist, then the cover card with its play button.
 */
@Composable
private fun VelocityHeroColumn(hero: VelocityHero) {
    Column(modifier = Modifier.width(296.dp)) {
        Text(
            text = hero.eyebrow,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 1.1.sp,
            color = VelocityColors.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = hero.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Bold,
            fontSize = 25.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp,
            color = VelocityColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VelocityWordmark(
            text = hero.script.ifBlank { "Velocity" },
            size = 25.sp,
            color = VelocityColors.Indigo,
        )
        Spacer(Modifier.height(12.dp))
        VelocityHeroCard(hero = hero)
    }
}

/** Full-width cover card: title top-left, description bottom-left, play bottom-right. */
@Composable
private fun VelocityHeroCard(hero: VelocityHero) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(214.dp)
            .shadow(
                elevation = 12.dp,
                shape = shape,
                clip = false,
                ambientColor = VelocityColors.Shadow,
                spotColor = VelocityColors.Shadow,
            )
            .clip(shape)
            .background(VelocityColors.PageSoft)
            .then(
                hero.onPlay?.let { action ->
                    Modifier.clickable(role = Role.Button, onClick = action)
                } ?: Modifier,
            ),
    ) {
        Artwork(
            artworkUri = hero.artworkUri,
            title = hero.title,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            contentScale = ContentScale.Crop,
            targetPx = 900,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to VelocityColors.ScrimTop,
                        0.55f to Color.Transparent,
                        1f to VelocityColors.ScrimBottom,
                    ),
                ),
        )
        Text(
            text = hero.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(18.dp),
        )
        Text(
            text = hero.description,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, end = 84.dp, bottom = 18.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .size(52.dp)
                .background(Color.Black.copy(alpha = 0.28f), CircleShape)
                .border(1.2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.velocity_play),
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun VelocitySectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontFamily = SpartialSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.9.sp,
        color = VelocityColors.Indigo,
    )
}

private data class VelocityCard(
    val key: String,
    val artworkUri: String?,
    val title: String,
    val subtitle: String,
    val eyebrow: String?,
    val tag: String?,
    val onTap: (() -> Unit)?,
)

/** Rounded white card: circular artwork, 99+ badge, eyebrow, title, subtitle. */
@Composable
private fun VelocityBlastCard(card: VelocityCard) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = Modifier
            .width(176.dp)
            .heightIn(min = 198.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                clip = false,
                ambientColor = VelocityColors.Shadow,
                spotColor = VelocityColors.Shadow,
            )
            .clip(shape)
            .background(VelocityColors.Card)
            .border(1.dp, VelocityColors.CardLine, shape)
            .then(
                card.onTap?.let { action ->
                    Modifier.clickable(role = Role.Button, onClick = action)
                } ?: Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(102.dp),
            contentAlignment = Alignment.Center,
        ) {
            Artwork(
                artworkUri = card.artworkUri,
                title = card.title,
                modifier = Modifier.size(94.dp),
                shape = CircleShape,
                targetPx = 400,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Color(0xD91C1C22), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "99+",
                    fontFamily = SpartialSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = Color.White,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(24.dp)
                    .background(VelocityColors.Indigo, CircleShape)
                    .border(2.dp, VelocityColors.Card, CircleShape),
            )
        }
        Spacer(Modifier.height(10.dp))
        card.eyebrow?.let { eyebrow ->
            Text(
                text = eyebrow,
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                letterSpacing = 0.8.sp,
                color = VelocityColors.InkFaint,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
        }
        Text(
            text = card.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = VelocityColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = card.subtitle,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = VelocityColors.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Full-bleed cover card with a small Album / Song tag in the corner. */
@Composable
private fun VelocityDayCard(card: VelocityCard) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .width(196.dp)
            .height(196.dp)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = VelocityColors.Shadow,
                spotColor = VelocityColors.Shadow,
            )
            .clip(shape)
            .background(VelocityColors.PageSoft)
            .then(
                card.onTap?.let { action ->
                    Modifier.clickable(role = Role.Button, onClick = action)
                } ?: Modifier,
            ),
    ) {
        Artwork(
            artworkUri = card.artworkUri,
            title = card.title,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            contentScale = ContentScale.Crop,
            targetPx = 700,
        )
        card.tag?.let { tag ->
            Text(
                text = tag,
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .background(Color.White.copy(alpha = 0.24f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

/**
 * A row the player can start: a stream or a video. Collection cards carry
 * only a browse id and must never be handed to the player.
 */
private fun Track.isPlayableRow(): Boolean = videoId != null || mediaUri != null

/**
 * A row worth showing on Home: either playable now, or a collection card
 * that opens its album or playlist page.
 */
private fun Track.isOpenableRow(): Boolean =
    isPlayableRow() || !collectionId.isNullOrBlank()
