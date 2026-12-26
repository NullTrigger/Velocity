/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.collection

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.nodes.R
import app.nodes.core.model.ArtistPage
import app.nodes.core.model.SourceResult
import app.nodes.core.model.Track
import app.nodes.core.source.SourceRegistry
import app.nodes.ui.components.Artwork
import app.nodes.ui.components.EmptyState
import app.nodes.ui.components.LoadingRows
import app.nodes.ui.components.glass
import app.nodes.ui.theme.SpartialBlack
import app.nodes.ui.theme.SpartialGrey
import app.nodes.ui.theme.SpartialGreyDim
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.SpartialSpacing
import app.nodes.ui.theme.SpartialWhite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Every album the provider knows for one artist.
 *
 * The artist page shows a fixed-width shelf; this page is the full grid behind
 * its "See all" affordance. Albums and singles come from [ArtistPage], which
 * splits them into new releases and top albums.
 */
@HiltViewModel
class ArtistAlbumsViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val sources: SourceRegistry,
) : ViewModel() {

    val artistName: String = saved.get<String>("artistName").orEmpty()

    private val _albums = MutableStateFlow<List<Track>>(emptyList())
    val albums: StateFlow<List<Track>> = _albums.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (artistName.isBlank()) {
            _loading.value = false
            return
        }
        _loading.value = true
        viewModelScope.launch {
            try {
                when (val result = sources.primary().getArtistPage(artistName)) {
                    is SourceResult.Success -> {
                        _albums.value = (result.data.newReleases + result.data.topAlbums)
                            .distinctBy { it.collectionId ?: it.id }
                    }
                    is SourceResult.Failure -> _albums.value = emptyList()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A provider failure leaves the page empty rather than crashing.
            } finally {
                _loading.value = false
            }
        }
    }
}

/** Two-column grid of an artist's albums, reached from the artist page shelf. */
@Composable
fun ArtistAlbumsScreen(
    onBack: () -> Unit,
    onOpenAlbum: (String, String?) -> Unit,
    viewModel: ArtistAlbumsViewModel = hiltViewModel(),
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val name = viewModel.artistName.ifBlank { stringResource(R.string.collection_none) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpartialBlack),
    ) {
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
        }

        Column(
            modifier = Modifier.padding(
                start = SpartialSpacing.gutter,
                end = SpartialSpacing.gutter,
                top = 8.dp,
                bottom = 18.dp,
            ),
        ) {
            Text(
                text = name,
                fontFamily = SpartialSans,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                lineHeight = 33.sp,
                letterSpacing = (-0.8).sp,
                color = SpartialWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (albums.isEmpty()) {
                    stringResource(R.string.artist_all_albums)
                } else {
                    "${stringResource(R.string.artist_all_albums)} · ${albums.size}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SpartialGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when {
            loading && albums.isEmpty() -> LoadingRows(modifier = Modifier.padding(horizontal = 4.dp))

            albums.isEmpty() -> EmptyState(
                title = name,
                description = stringResource(R.string.collection_empty),
            )

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = SpartialSpacing.gutter,
                    end = SpartialSpacing.gutter,
                    bottom = SpartialSpacing.dockSpace,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(albums, key = { it.collectionId ?: it.id }) { album ->
                    ArtistAlbumGridCard(
                        album = album,
                        onClick = {
                            album.collectionId?.let { id -> onOpenAlbum(album.title, id) }
                        },
                    )
                }
            }
        }
    }
}

/** One square tile in the albums grid: cover, title, artist. */
@Composable
private fun ArtistAlbumGridCard(
    album: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f),
                ),
        ) {
            Artwork(
                artworkUri = album.artworkUri,
                title = album.title,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                targetPx = 520,
                crossfadeMillis = 240,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            fontFamily = SpartialSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            color = SpartialWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (album.artist.isNotBlank()) {
            Text(
                text = album.artist,
                fontFamily = SpartialSans,
                fontSize = 11.5.sp,
                color = SpartialGreyDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
