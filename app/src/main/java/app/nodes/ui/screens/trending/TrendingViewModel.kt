/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.trending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nodes.core.data.LibraryRepository
import app.nodes.core.data.SettingsRepository
import app.nodes.core.integrations.IntegrationPreferences
import app.nodes.core.integrations.spotify.SpotifyApi
import app.nodes.core.model.SourceErrorType
import app.nodes.core.model.SourceId
import app.nodes.core.model.SourceResult
import app.nodes.core.model.Track
import app.nodes.core.source.MusicSource
import app.nodes.core.source.SourceRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrendingUiState(
    val loading: Boolean = true,
    val tracks: List<Track> = emptyList(),
    val error: SourceErrorType? = null,
    val sourceName: String = "",
    val sourceId: SourceId = SourceId.LOCAL,
    /** True while the current list came from the signed-in Spotify account. */
    val spotifyActive: Boolean = false,
)

@HiltViewModel
class TrendingViewModel @Inject constructor(
    private val registry: SourceRegistry,
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
    private val integrationPrefs: IntegrationPreferences,
    private val spotify: SpotifyApi,
) : ViewModel() {

    private val _state = MutableStateFlow(TrendingUiState())
    val state: StateFlow<TrendingUiState> = _state.asStateFlow()

    val likedIds: StateFlow<Set<String>> = library.likedTracks
        .map { tracks -> tracks.mapTo(HashSet()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        viewModelScope.launch {
            combine(
                settings.settings.map { it.primarySource },
                integrationPrefs.flow.map { it.spotifyConnected },
            ) { source, spotifyConnected -> source to spotifyConnected }
                .distinctUntilChanged()
                .collectLatest { (source, spotifyConnected) ->
                    load(source, spotifyConnected && spotify.isConnected())
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val source = _state.value.sourceId
            load(source, _state.value.spotifyActive && spotify.isConnected())
        }
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch { library.toggleLike(track) }
    }

    private suspend fun load(sourceId: SourceId, useSpotify: Boolean) {
        _state.update { it.copy(loading = true, error = null) }
        val source = registry.byId(sourceId) ?: registry.primary()
        if (useSpotify) {
            loadSpotifyTracks(source)
        } else {
            loadCatalogTracks(source)
        }
    }

    /**
     * Spotify's own made-for-you playlists (Today's Top Hits and friends) are
     * the account's closest thing to a chart. Their rows are matched to the
     * playable catalog, since Spotify audio is never streamed here. When the
     * account returns nothing usable the regular YouTube trend shows instead.
     */
    private suspend fun loadSpotifyTracks(source: MusicSource) {
        val playlists = spotify.playlists().getOrNull().orEmpty()
        val madeForYou = playlists.filter { it.isMadeForYou }
        val picked = madeForYou.firstOrNull { it.name.contains("Top Hits", ignoreCase = true) }
            ?: madeForYou.firstOrNull()
            ?: playlists.firstOrNull()
        if (picked == null) {
            loadCatalogTracks(source)
            return
        }
        val tracks = spotifyTracksFor(picked.id, source)
        if (tracks.isEmpty()) {
            loadCatalogTracks(source)
            return
        }
        _state.update {
            it.copy(
                loading = false,
                tracks = tracks,
                error = null,
                sourceName = "Spotify",
                sourceId = source.id,
                spotifyActive = true,
            )
        }
    }

    private suspend fun spotifyTracksFor(playlistId: String, source: MusicSource): List<Track> {
        val remote = spotify.playlistTracks(playlistId).getOrNull().orEmpty()
        return remote.mapNotNull { item ->
            val candidates = (source.search("${item.title} ${item.artist}", limit = 8) as? SourceResult.Success)
                ?.data.orEmpty()
            val title = normalize(item.title)
            val artist = normalize(item.artist.substringBefore(','))
            candidates.firstOrNull { candidate ->
                normalize(candidate.title) == title && normalize(candidate.artist).contains(artist)
            }
        }.distinctBy { it.videoId ?: it.id }.take(30)
    }

    private suspend fun loadCatalogTracks(source: MusicSource) {
        when (val result = source.getTrending(30, null)) {
            is SourceResult.Success -> {
                runCatching { library.cacheTracks(result.data) }
                _state.update {
                    it.copy(
                        loading = false,
                        tracks = result.data,
                        error = if (result.data.isEmpty()) SourceErrorType.NOT_FOUND else null,
                        sourceName = source.displayName,
                        sourceId = source.id,
                        spotifyActive = false,
                    )
                }
            }

            is SourceResult.Failure -> _state.update {
                it.copy(
                    loading = false,
                    error = result.type,
                    sourceName = source.displayName,
                    sourceId = source.id,
                    spotifyActive = false,
                )
            }
        }
    }

    private fun normalize(value: String) = value.lowercase().filter(Char::isLetterOrDigit)
}
