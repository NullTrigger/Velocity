/*
 * Copyright (C) 2026 The Spartial Music Authors.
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.core.model.Track
import app.nodes.ui.components.AddToPlaylistBus
import app.nodes.ui.components.Artwork
import app.nodes.ui.components.EmptyState
import app.nodes.ui.components.LoadingRows
import app.nodes.ui.components.SongRow
import app.nodes.ui.components.TrackMenuButton
import app.nodes.ui.components.glass
import app.nodes.ui.components.glassPill
import app.nodes.ui.screens.player.PlayerViewModel
import app.nodes.ui.theme.GlassBorderStrong
import app.nodes.ui.theme.SpartialBlack
import app.nodes.ui.theme.SpartialGrey
import app.nodes.ui.theme.SpartialGreyDim
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.SpartialSpacing
import app.nodes.ui.theme.SpartialWhite
import app.nodes.ui.theme.VelocityColors
import app.nodes.ui.theme.rememberArtworkTint
import kotlinx.coroutines.delay

/**
 * Artist page.
 *
 * Layout from top to bottom:
 *   1. Full-bleed portrait hero (44% of the screen) with a bottom-fade scrim,
 *      a frosted circular back and overflow button overlay, and a "Verified
 *      artist" glass chip.
 *   2. Name (32sp extra-bold, left-aligned) + a glowing indigo play button.
 *   3. Three equal-width glass action pills: Follow/Following, Shuffle, Radio.
 *   4. "POPULAR" section header + up to 5 ranked song rows.
 *   5. "ALBUMS" shelf (108dp rounded-18 cards) with new releases first.
 *   6. Empty / loading state when no data is available.
 *
 * The screen is a [LazyColumn] so the chrome buttons (back + overflow) are
 * pinned in a fixed [Box] overlay rather than a scroll item.
 *
 * Data comes from [CollectionViewModel] with kind = ARTIST; this composable
 * is invoked when [CollectionScreen] detects that kind.
 */
@Composable
fun ArtistScreen(
    onBack: () -> Unit,
    onOpenAlbum: (String, String?) -> Unit,
    onOpenAllAlbums: () -> Unit,
    viewModel: CollectionViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val following by viewModel.isFollowing.collectAsStateWithLifecycle()
    val playerState by playerViewModel.state.collectAsStateWithLifecycle()

    val name = viewModel.name.ifBlank { stringResource(R.string.collection_none) }
    val tracks = state.tracks
    val page = state.artistPage

    // Artwork resolution: prefer the provider-supplied artist photo, fall back
    // through song / album / playlist artwork so the page is never blank.
    val artworkUri = page.imageUrl
        ?: tracks.firstNotNullOfOrNull { it.artworkUri }
        ?: page.topAlbums.firstNotNullOfOrNull { it.artworkUri }
        ?: page.newReleases.firstNotNullOfOrNull { it.artworkUri }
        ?: page.featuredPlaylists.firstNotNullOfOrNull { it.artworkUri }
    val tint = rememberArtworkTint(artworkUri, name)

    // All albums / EPs: new releases first, then top albums, deduped by id.
    val albums = (page.newReleases + page.topAlbums).distinctBy { it.collectionId ?: it.id }

    // Track IDs currently in the artist's loaded set, for play-state detection.
    val trackIds = tracks.map { it.id }.toSet()

    val playAll: () -> Unit = {
        tracks.firstOrNull()?.let { playerViewModel.play(it, tracks) }
    }
    val doShuffle: () -> Unit = {
        val shuffled = tracks.shuffled()
        shuffled.firstOrNull()?.let { playerViewModel.play(it, shuffled) }
    }
    // Artist radio is seeded from the top song; the playback controller's
    // own queue-fill and suggestions logic keeps it going from there.
    val doRadio: () -> Unit = {
        tracks.firstOrNull()?.let { playerViewModel.play(it, tracks) }
    }

    // Auto-dismiss the undo snackbar after 5 s.
    if (viewModel.lastUnfollow != null) {
        LaunchedEffect(viewModel.lastUnfollow) {
            delay(5_000)
            viewModel.dismissUnfollowPrompt()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(SpartialBlack)) {
        // Tinted backdrop: a vertical gradient that dissolves the hero colour
        // into the near-black base.  This matches what TintedBackdrop does for
        // the player and playlist screens, keeps the page dark, and avoids a
        // hard seam at the hero boundary.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .background(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = 0.52f),
                        0.28f to tint.copy(alpha = 0.26f),
                        0.56f to tint.copy(alpha = 0.08f),
                        1f to Color.Transparent,
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = SpartialSpacing.dockSpace),
        ) {
            // 1. Hero ------------------------------------------------------------
            item(key = "hero") {
                ArtistHero(artworkUri = artworkUri, name = name)
            }

            // 2. Name + big play button -----------------------------------------
            item(key = "identity") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = SpartialSpacing.gutter,
                            end = SpartialSpacing.gutter,
                            top = 14.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = name,
                            fontFamily = SpartialSans,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 32.sp,
                            lineHeight = 35.sp,
                            letterSpacing = (-0.9).sp,
                            color = SpartialWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.artist_songs_count, tracks.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SpartialGrey,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    // Glowing indigo play / pause button.
                    val isArtistPlaying = playerState.isPlaying && playerState.current?.id in trackIds
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .shadow(
                                elevation = 18.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = VelocityColors.Indigo.copy(alpha = 0.55f),
                                spotColor = VelocityColors.Indigo.copy(alpha = 0.55f),
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(VelocityColors.IndigoBright, VelocityColors.Indigo),
                                ),
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(role = Role.Button, onClick = {
                                if (playerState.current != null && playerState.current?.id in trackIds) {
                                    playerViewModel.togglePlayPause()
                                } else {
                                    playAll()
                                }
                            }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.action_play),
                            tint = SpartialWhite,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // 3. Follow / Shuffle / Radio pills ----------------------------------
            item(key = "actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SpartialSpacing.gutter, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtistActionPill(
                        label = stringResource(if (following) R.string.following else R.string.follow),
                        icon = if (following) null else Icons.Rounded.Add,
                        emphasized = !following,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (following) viewModel.unfollowArtist() else viewModel.followArtist()
                        },
                    )
                    ArtistActionPill(
                        label = stringResource(R.string.playlist_shuffle),
                        icon = Icons.Rounded.Shuffle,
                        modifier = Modifier.weight(1f),
                        onClick = doShuffle,
                    )
                    ArtistActionPill(
                        label = stringResource(R.string.artist_radio),
                        icon = Icons.Rounded.GraphicEq,
                        modifier = Modifier.weight(1f),
                        onClick = doRadio,
                    )
                }
            }

            // Undo prompt shown for 5 s after unfollow.
            if (viewModel.lastUnfollow != null) {
                item(key = "undo-prompt") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = SpartialSpacing.gutter,
                                end = 4.dp,
                                bottom = 8.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.follow_stopped, name),
                            style = MaterialTheme.typography.bodySmall,
                            color = SpartialGrey,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.TextButton(
                            onClick = viewModel::undoLastUnfollow,
                        ) {
                            Text(
                                text = stringResource(R.string.action_undo),
                                color = SpartialWhite,
                            )
                        }
                    }
                }
            }

            // 4. Popular songs ---------------------------------------------------
            if (tracks.isNotEmpty()) {
                item(key = "popular-head") {
                    ArtistSectionLabel(
                        text = stringResource(
                            if (state.hasPopularRanking) {
                                R.string.artist_all_time_top_content
                            } else {
                                R.string.artist_top_songs
                            },
                        ),
                        modifier = Modifier.padding(
                            start = SpartialSpacing.gutter,
                            end = SpartialSpacing.gutter,
                            top = 6.dp,
                            bottom = 8.dp,
                        ),
                    )
                }

                itemsIndexed(items = tracks, key = { _, t -> t.id }) { index, track ->
                    val isCurrent = playerState.current?.id == track.id
                    SongRow(
                        track = track,
                        onClick = { playerViewModel.play(track, tracks) },
                        position = index + 1,
                        isLiked = track.id in likedIds,
                        onToggleLike = { viewModel.toggleLike(track) },
                        showDownload = false,
                        active = isCurrent,
                        activePlaying = isCurrent && playerState.isPlaying,
                        activeTint = VelocityColors.IndigoBright,
                        menu = {
                            TrackMenuButton(
                                onPlayNext = { playerViewModel.playNext(track) },
                                onAddToQueue = { playerViewModel.addToQueue(track) },
                                onViewAlbum = {
                                    onOpenAlbum(track.album ?: track.title, track.albumId)
                                },
                                onAddToPlaylist = { AddToPlaylistBus.request(track) },
                            )
                        },
                    )
                }
            }

            // 5. Albums shelf ---------------------------------------------------
            if (albums.isNotEmpty()) {
                item(key = "albums-head") {
                    ArtistSectionLabel(
                        text = stringResource(R.string.artist_top_album),
                        trailing = {
                            if (albums.size > 4) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenAllAlbums),
                                ) {
                                    Text(
                                        text = stringResource(R.string.artist_see_all),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SpartialGreyDim,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        tint = SpartialGreyDim,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.padding(
                            start = SpartialSpacing.gutter,
                            end = SpartialSpacing.gutter,
                            top = 18.dp,
                            bottom = 8.dp,
                        ),
                    )
                }
                item(key = "albums-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = SpartialSpacing.gutter),
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        items(albums, key = { it.collectionId ?: it.id }) { album ->
                            ArtistAlbumCard(
                                album = album,
                                onClick = {
                                    album.collectionId?.let { id -> onOpenAlbum(album.title, id) }
                                },
                            )
                        }
                    }
                }
            }

            when {
                state.loading && tracks.isEmpty() -> item(key = "loading") { LoadingRows() }
                !state.loading && tracks.isEmpty() && albums.isEmpty() -> item(key = "empty") {
                    EmptyState(
                        title = name,
                        description = stringResource(R.string.collection_empty),
                    )
                }
            }

            item(key = "bottom") { Spacer(Modifier.height(12.dp)) }
        }

        // Chrome overlay — back and overflow stay fixed at any scroll offset.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .glass(CircleShape, strong = true, scrim = 0.22f)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = SpartialWhite,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .glass(CircleShape, strong = true, scrim = 0.22f)
                    .clickable(role = Role.Button, onClick = {}),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = SpartialWhite,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared sub-composables (also used / reusable by VelocityAlbumScreen later)
// ---------------------------------------------------------------------------

/**
 * Full-bleed artist portrait. 44% screen height, artwork fills the box and
 * fades through a bottom-to-black scrim so the name below reads clearly.
 * When no artwork is available [Artwork] draws the generated gradient fallback.
 */
@Composable
fun ArtistHero(
    artworkUri: String?,
    name: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(360.dp),
    ) {
        Artwork(
            artworkUri = artworkUri,
            title = name,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            contentScale = ContentScale.Crop,
            targetPx = 1080,
            crossfadeMillis = 320,
        )
        // The scrim: transparent at the top (so the artwork fills the frame),
        // then fading fast to the near-black base so the chrome and name below
        // read against the same colour as the rest of the page.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.18f),
                        0.46f to Color.Transparent,
                        0.70f to SpartialBlack.copy(alpha = 0.52f),
                        0.88f to SpartialBlack.copy(alpha = 0.90f),
                        1f to SpartialBlack,
                    ),
                ),
        )
        // Verified artist chip — anchored bottom-left over the hero.
        ArtistVerifiedChip(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = SpartialSpacing.gutter, bottom = 18.dp),
        )
    }
}

/** "Verified artist" frosted-glass chip with a checkmark badge. */
@Composable
fun ArtistVerifiedChip(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .glassPill(borderColor = GlassBorderStrong)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(SpartialWhite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = VelocityColors.Indigo,
                modifier = Modifier.size(10.dp),
            )
        }
        Text(
            text = "Artist",
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
            color = SpartialWhite,
        )
    }
}

/**
 * Section label row. Renders the uppercased label on the left and an optional
 * trailing slot (e.g. "See all →") on the right.
 */
@Composable
fun ArtistSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = SpartialSans,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            color = SpartialGrey,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/**
 * One pill in the action row. [emphasized] fills it slightly brighter (used
 * for Follow when the user is not yet following), the default is a plain glass
 * pill.
 */
@Composable
fun ArtistActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    emphasized: Boolean = false,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .glassPill()
            .then(
                if (emphasized) {
                    Modifier.border(
                        width = 1.dp,
                        color = SpartialWhite.copy(alpha = 0.38f),
                        shape = CircleShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SpartialWhite,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = SpartialWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 108×108dp album card in the horizontal shelf. Rounded-18 artwork with
 * a hairline border, album title below, and year/type in grey.
 */
@Composable
fun ArtistAlbumCard(
    album: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(108.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(18.dp),
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.4f),
                    spotColor = Color.Black.copy(alpha = 0.4f),
                ),
        ) {
            Artwork(
                artworkUri = album.artworkUri,
                title = album.title,
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(18.dp),
                    ),
                shape = RoundedCornerShape(18.dp),
                targetPx = 420,
                crossfadeMillis = 240,
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = album.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            lineHeight = 15.sp,
            color = SpartialWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (album.artist.isNotBlank()) {
            Text(
                text = album.artist,
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                color = SpartialGreyDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
