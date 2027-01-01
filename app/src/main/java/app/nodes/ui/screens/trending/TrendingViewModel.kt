/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.trending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nodes.core.data.LibraryRepository
import app.nodes.core.data.SettingsRepository
import app.nodes.core.model.ArtistCredits
import app.nodes.core.model.SourceErrorType
import app.nodes.core.model.SourceId
import app.nodes.core.model.SourceResult
import app.nodes.core.model.Track
import app.nodes.core.source.MusicSource
import app.nodes.core.source.SourceRegistry
import app.nodes.core.suggestions.TasteProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

/** One artist tile in the Trending rail. */
data class TrendingArtist(
    val name: String,
    val imageUrl: String? = null,
)

data class TrendingUiState(
    val loading: Boolean = true,
    val tracks: List<Track> = emptyList(),
    val error: SourceErrorType? = null,
    val sourceName: String = "",
    val sourceId: SourceId = SourceId.LOCAL,
    /** Individual artist tiles, with portraits resolved from the source. */
    val artists: List<TrendingArtist> = emptyList(),
    /** The categories this listener plays most, strongest first; empty until they have played something. */
    val tasteClusters: List<String> = emptyList(),
)

@HiltViewModel
class TrendingViewModel @Inject constructor(
    private val registry: SourceRegistry,
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TrendingUiState())
    val state: StateFlow<TrendingUiState> = _state.asStateFlow()

    val likedIds: StateFlow<Set<String>> = library.likedTracks
        .map { tracks -> tracks.mapTo(HashSet()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        viewModelScope.launch {
            settings.settings
                .map { it.primarySource }
                .distinctUntilChanged()
                .collectLatest { source -> load(source) }
        }
    }

    fun refresh() {
        viewModelScope.launch { load(_state.value.sourceId) }
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch { library.toggleLike(track) }
    }

    private suspend fun load(sourceId: SourceId) {
        _state.update { it.copy(loading = true, error = null, artists = emptyList()) }
        val source = registry.byId(sourceId) ?: registry.primary()
        loadCatalogTracks(source)
    }

    private suspend fun loadCatalogTracks(source: MusicSource) {
        when (val result = source.getTrending(30, null)) {
            is SourceResult.Success -> {
                runCatching { library.cacheTracks(result.data) }
                val taste = tasteProfile()
                // The chart in popularity order, as the source ranks it.
                val chart = result.data
                // The same chart ranked around what this listener plays and
                // likes: their artists and categories first, the rest of the
                // chart behind them in popularity order. Nothing is added or
                // removed, so it is still the real chart.
                val tracks = taste.rank(chart)
                val credits = tracks.map { it.artist }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(MAX_ARTISTS)
                _state.update {
                    it.copy(
                        loading = false,
                        tracks = tracks,
                        tasteClusters = taste.topClusters,
                        error = if (result.data.isEmpty()) SourceErrorType.NOT_FOUND else null,
                        sourceName = source.displayName,
                        sourceId = source.id,
                        // Placeholders keep the rail's order stable while the
                        // portraits resolve in parallel below.
                        artists = credits.map { name -> TrendingArtist(name) },
                    )
                }
                resolveArtists(source, tracks, credits)
            }

            is SourceResult.Failure -> _state.update {
                it.copy(
                    loading = false,
                    error = result.type,
                    sourceName = source.displayName,
                    sourceId = source.id,
                )
            }
        }
    }

    /**
     * This listener's taste, from the likes and plays kept on this device.
     * Never fails the caller: a storage error is "no taste yet", and the
     * chart keeps the source's popularity order.
     */
    private suspend fun tasteProfile(): TasteProfile = runCatching {
        TasteProfile.of(
            liked = library.likedTracks.first(),
            played = library.recentlyPlayed.first(),
        )
    }.getOrDefault(TasteProfile())

    /**
     * Artist portraits are not carried on track rows, so each chart credit is
     * resolved to a square portrait through the source. A combined credit
     * ("A, B & C") is first tried whole (so names that contain commas stay
     * intact), then split into individual artists when the search has no exact
     * match. Portraits land incrementally as each lookup finishes.
     */
    private suspend fun resolveArtists(
        source: MusicSource,
        tracks: List<Track>,
        credits: List<String>,
    ) {
        if (credits.isEmpty()) return
        val cache = mutableMapOf<String, String?>()
        suspend fun lookup(name: String): String? {
            val key = name.trim().lowercase()
            if (cache.containsKey(key)) return cache[key]
            val image = runCatching { source.getArtistImage(name) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
            cache[key] = image
            return image
        }

        val results = Array(credits.size) { index ->
            listOf(TrendingArtist(credits[index]))
        }
        fun currentArtists(): List<TrendingArtist> {
            val seen = mutableSetOf<String>()
            val out = mutableListOf<TrendingArtist>()
            for (items in results) {
                for (artist in items) {
                    if (!seen.add(artist.name.lowercase())) continue
                    out += artist
                    if (out.size >= MAX_ARTISTS) return out
                }
            }
            return out
        }

        val gate = Semaphore(MAX_PARALLEL_ARTIST_LOOKUPS)
        coroutineScope {
            credits.mapIndexed { index, credit ->
                launch {
                    gate.withPermit {
                        if (_state.value.tracks !== tracks) return@withPermit
                        results[index] = resolveCredit(credit) { name -> lookup(name) }
                        val artists = currentArtists()
                        _state.update { current ->
                            if (current.tracks === tracks) {
                                current.copy(artists = artists)
                            } else {
                                current
                            }
                        }
                    }
                }
            }.joinAll()
        }
    }

    private suspend fun resolveCredit(
        credit: String,
        lookup: suspend (String) -> String?,
    ): List<TrendingArtist> {
        val cleaned = credit.trim()
        val fullImage = lookup(cleaned)
        if (fullImage != null) return listOf(TrendingArtist(cleaned, fullImage))
        val names = ArtistCredits.names(cleaned)
        if (names.size <= 1) return listOf(TrendingArtist(cleaned))
        val parts = coroutineScope {
            names.map { name ->
                async { TrendingArtist(name, lookup(name)) }
            }.awaitAll()
        }
        return if (parts.any { it.imageUrl != null }) {
            parts
        } else {
            listOf(TrendingArtist(cleaned))
        }
    }

    private companion object {
        const val MAX_ARTISTS = 12
        const val MAX_PARALLEL_ARTIST_LOOKUPS = 4
    }
}
