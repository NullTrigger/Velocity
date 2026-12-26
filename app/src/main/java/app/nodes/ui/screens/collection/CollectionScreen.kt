/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.collection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.nodes.R
import app.nodes.core.data.LibraryRepository
import app.nodes.core.model.ArtistCredits
import app.nodes.core.model.ArtistPage
import app.nodes.core.model.SourceResult
import app.nodes.core.model.Track
import app.nodes.core.source.SourceRegistry
import app.nodes.ui.screens.player.PlayerViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Which collection a [CollectionScreen] shows. Both are plain Room joins over
 * the cached tracks table - the same data search and playlists read.
 */
enum class CollectionKind(val key: String) {
    ARTIST("artist"),
    ALBUM("album"),
    ;

    companion object {
        fun from(key: String): CollectionKind =
            entries.firstOrNull { it.key == key } ?: ARTIST
    }
}

data class CollectionUiState(
    val tracks: List<Track> = emptyList(),
    val artistPage: ArtistPage = ArtistPage(),
    val hasPopularRanking: Boolean = false,
    val loading: Boolean = true,
)

/**
 * One ViewModel serves both kinds: the route carries which one it is, the
 * repository picks the matching column.
 */
@HiltViewModel
class CollectionViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val library: LibraryRepository,
    private val follows: app.nodes.core.data.FollowRepository,
    private val sources: SourceRegistry,
) : ViewModel() {

    val kind: CollectionKind = CollectionKind.from(saved.get<String>("kind") ?: "artist")
    val name: String = saved.get<String>("name").orEmpty()

    private val _state = MutableStateFlow(CollectionUiState())
    val state: StateFlow<CollectionUiState> = _state.asStateFlow()
    private var artistLookupComplete = kind != CollectionKind.ARTIST
    // Every song the cache holds for this artist, before the page ranks and
    // caps it. Kept so a re-rank never needs another Room round-trip.
    private var cachedTracks: List<Track> = emptyList()
    // The artist's songs in the order the source returned them. That order is
    // the ranking: a music search answers with the best-known songs first,
    // while Room can only order by recency.
    private var artistTopIds: List<String> = emptyList()
    private var artistPage = ArtistPage()
    private var hasPopularRanking = false

    val likedIds: StateFlow<Set<String>> = library.likedTracks
        .map { tracks -> tracks.mapTo(HashSet()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /**
     * Follow state for artist pages. The artist identity is the page name -
     * these pages are name-keyed everywhere. Follows are local-first, so the
     * identity column is LOCAL for every follow the UI can make today; the
     * sourceId stays in the key so a future provider-side follow can coexist.
     */
    val isFollowing: StateFlow<Boolean> = if (kind == CollectionKind.ARTIST && name.isNotBlank()) {
        follows.isFollowing(
            app.nodes.core.data.FollowRepository.artistIdFor(name),
            app.nodes.core.model.SourceId.LOCAL,
        )
    } else {
        MutableStateFlow(false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** True right after an unfollow, while the Undo window is open. */
    var lastUnfollow by mutableStateOf<app.nodes.core.data.FollowedArtist?>(null)
        private set

    fun followArtist() {
        if (kind != CollectionKind.ARTIST || name.isBlank()) return
        viewModelScope.launch {
            val image = artistPage.imageUrl
                ?: _state.value.tracks.firstNotNullOfOrNull { it.artworkUri }
                ?: artistPage.topAlbums.firstNotNullOfOrNull { it.artworkUri }
                ?: artistPage.newReleases.firstNotNullOfOrNull { it.artworkUri }
            follows.follow(
                artistId = app.nodes.core.data.FollowRepository.artistIdFor(name),
                sourceId = app.nodes.core.model.SourceId.LOCAL,
                name = name,
                imageUrl = image,
            )
        }
    }

    /** Unfollow now; [undoLastUnfollow] puts it back inside the snackbar window. */
    fun unfollowArtist() {
        if (kind != CollectionKind.ARTIST || name.isBlank()) return
        val artistId = app.nodes.core.data.FollowRepository.artistIdFor(name)
        viewModelScope.launch {
            val source = app.nodes.core.model.SourceId.LOCAL
            lastUnfollow = app.nodes.core.data.FollowedArtist(
                artistId = artistId,
                sourceId = source,
                name = name,
                imageUrl = artistPage.imageUrl
                    ?: _state.value.tracks.firstNotNullOfOrNull { it.artworkUri },
                followedAt = System.currentTimeMillis(),
            )
            follows.unfollow(artistId, source)
        }
    }

    fun undoLastUnfollow() {
        val artist = lastUnfollow ?: return
        lastUnfollow = null
        viewModelScope.launch {
            follows.follow(artist.artistId, artist.sourceId, artist.name, artist.imageUrl)
        }
    }

    fun dismissUnfollowPrompt() {
        lastUnfollow = null
    }

    init {
        viewModelScope.launch {
            val flow = if (kind == CollectionKind.ARTIST) {
                library.artistTracks(name)
            } else {
                library.albumTracks(name)
            }
            flow.collect { tracks ->
                cachedTracks = tracks
                publish()
            }
        }
        if (kind == CollectionKind.ARTIST && name.isNotBlank()) {
            // The page shows the artist's top songs, not every song that ever
            // passed through the cache. Slightly more candidates than the page
            // needs are fetched, because the search also answers with other
            // artists under this name and those are dropped below.
            viewModelScope.launch {
                try {
                    val source = sources.primary()
                    when (val pageResult = source.getArtistPage(name)) {
                        is SourceResult.Success -> {
                            artistPage = pageResult.data
                            val popular = artistPage.popularSongs
                            if (popular.isNotEmpty()) {
                                hasPopularRanking = true
                                artistTopIds = popular.map { it.id }
                                library.cacheTracks(popular)
                            }
                        }
                        is SourceResult.Failure -> Unit
                    }
                    if (artistPage.popularSongs.isEmpty()) {
                        when (val result = source.search(name, ARTIST_SEARCH_LIMIT)) {
                            is SourceResult.Success -> {
                                val matching = result.data.filter { track ->
                                    ArtistCredits.contains(track.artist, name)
                                }
                                artistTopIds = matching.map { it.id }
                                library.cacheTracks(matching)
                            }
                            is SourceResult.Failure -> Unit
                        }
                    }
                    library.cacheTracks(
                        artistPage.topAlbums + artistPage.newReleases + artistPage.featuredPlaylists,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Keep showing already-cached tracks if a lookup or cache write fails.
                } finally {
                    artistLookupComplete = true
                    // The cache write normally re-emits, but a failed or empty
                    // lookup does not: publish anyway so the page settles.
                    publish()
                }
            }
        }
    }

    /** Rebuilds the visible list from the cache and whatever ranking is known. */
    private fun publish() {
        val shown = if (kind == CollectionKind.ARTIST) topArtistTracks(cachedTracks) else cachedTracks
        _state.value = CollectionUiState(
            tracks = shown,
            artistPage = artistPage,
            hasPopularRanking = hasPopularRanking,
            loading = shown.isEmpty() && !artistLookupComplete,
        )
    }

    /**
     * The artist's [ARTIST_VISIBLE_LIMIT] top songs. Ranked candidates come
     * first in source order; songs the search did not return only fill the
     * remaining slots, which keeps the page usable offline or when a lookup
     * fails.
     */
    private fun topArtistTracks(cached: List<Track>): List<Track> {
        if (cached.isEmpty() || artistTopIds.isEmpty()) return cached.take(ARTIST_VISIBLE_LIMIT)
        val byId = cached.associateBy { it.id }
        if (hasPopularRanking) {
            return artistTopIds.mapNotNull { byId[it] }.take(ARTIST_VISIBLE_LIMIT)
        }
        val top = artistTopIds.toSet()
        val ranked = artistTopIds.mapNotNull { byId[it] }
        val spare = cached.filterNot { it.id in top }
        return (ranked + spare).take(ARTIST_VISIBLE_LIMIT)
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch { library.toggleLike(track) }
    }

    fun setAllLiked(liked: Boolean) {
        val tracks = _state.value.tracks
        viewModelScope.launch {
            tracks.forEach { library.setLiked(it, liked) }
        }
    }

    private companion object {
        /** Candidates asked for, a little more than the page shows. */
        const val ARTIST_SEARCH_LIMIT = 15

        /** Songs an artist page lists. */
        const val ARTIST_VISIBLE_LIMIT = 5
    }
}

/**
 * Collection route dispatcher.
 *
 * Artist pages live in their own [ArtistScreen], drawn to the full-bleed hero
 * design. Album pages keep the [VelocityAlbumScreen] light sheet.
 */
@Composable
fun CollectionScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String?) -> Unit,
    onOpenAllAlbums: () -> Unit,
    onConnectSpotify: () -> Unit = {},
    viewModel: CollectionViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    if (viewModel.kind == CollectionKind.ARTIST) {
        ArtistScreen(
            onBack = onBack,
            onOpenAlbum = onOpenAlbum,
            onOpenAllAlbums = onOpenAllAlbums,
            viewModel = viewModel,
            playerViewModel = playerViewModel,
        )
        return
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.state.collectAsStateWithLifecycle()
    val tracks = state.tracks
    val title = viewModel.name.ifBlank { stringResource(R.string.collection_none) }
    VelocityAlbumScreen(
        albumName = title,
        tracks = tracks,
        loading = state.loading,
        isPlaying = playerState.isPlaying,
        currentTrackId = playerState.current?.id,
        onBack = onBack,
        onShuffle = {
            val shuffled = tracks.shuffled()
            shuffled.firstOrNull()?.let { playerViewModel.play(it, shuffled) }
        },
        onPlayTrack = { index ->
            tracks.getOrNull(index)?.let { playerViewModel.play(it, tracks) }
        },
        onNext = playerViewModel::next,
        onPrevious = playerViewModel::previous,
        onTogglePlay = {
            if (playerState.current != null) {
                playerViewModel.togglePlayPause()
            } else {
                tracks.firstOrNull()?.let { playerViewModel.play(it, tracks) }
            }
        },
        onConnectSpotify = onConnectSpotify,
    )
}
