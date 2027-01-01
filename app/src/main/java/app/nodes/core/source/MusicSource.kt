/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.core.source

import app.nodes.core.model.ArtistPage
import app.nodes.core.model.HomeFeed
import app.nodes.core.model.PlaybackHandle
import app.nodes.core.model.PlaylistDetail
import app.nodes.core.model.RadioPage
import app.nodes.core.model.SourceAvailability
import app.nodes.core.model.SourceId
import app.nodes.core.model.SourceResult
import app.nodes.core.model.Track

/**
 * The one contract every music provider implements.
 *
 * Rules that apply to all implementations:
 *  - Mode 1 YouTube tracks resolve to [PlaybackHandle.EmbeddedVideo] and are
 *    played by the official IFrame player; the opt-in InnerTube source returns
 *    [PlaybackHandle.Stream] instead; only the separate, user-initiated Mode 2
 *    download feature may save a resolved stream in app-private storage.
 *  - Never add a third unofficial API without a maintainer decision. See
 *    YOUTUBE.md and PRIVACY.md.
 *  - Report configuration problems through [availability] instead of throwing,
 *    so the UI can explain the fix.
 */
interface MusicSource {

    val id: SourceId

    val displayName: String

    /** Whether this provider is usable right now (key present, permission granted). */
    suspend fun availability(): SourceAvailability

    /** Free text search over the provider's legal catalogue. */
    suspend fun search(query: String, limit: Int = 25): SourceResult<List<Track>>

    /** Content for the Home screen. */
    suspend fun getHome(): SourceResult<HomeFeed>

    /** Artist-specific popularity and release shelves when the provider supplies them. */
    suspend fun getArtistPage(artist: String): SourceResult<ArtistPage> =
        SourceResult.Success(ArtistPage())

    /**
     * The artist's portrait, resolved without loading the full artist page
     * when the source can answer from search. Null when the source has no
     * portrait; callers show a neutral placeholder rather than another
     * artist's or track's art.
     */
    suspend fun getArtistImage(artist: String): String? =
        (getArtistPage(artist) as? SourceResult.Success)?.data?.imageUrl
            ?.takeIf { it.isNotBlank() }

    /** Charts / most popular. [region] is the ISO 3166-1 alpha-2 code (e.g.
     * "US", "IN") the chart should be served for; null means the source's
     * configured or default region. */
    suspend fun getTrending(limit: Int = 25, region: String? = null): SourceResult<List<Track>>

    /** Resolve a playlist (provider playlist id). */
    suspend fun getPlaylist(playlistId: String): SourceResult<PlaylistDetail>

    /** Decide how this track should be played. */
    suspend fun play(track: Track): SourceResult<PlaybackHandle>

    /**
     * Drop any cached stream URL for [track]. A 403 from the CDN means the URL
     * went stale; the next [play] must mint a fresh one. Sources that resolve
     * nothing have nothing to drop.
     */
    fun invalidateStream(track: Track) = Unit

    /**
     * Do the slow network work [play] would need, ahead of time, so the track
     * starts fast when it is reached. Must never throw; the default does
     * nothing.
     */
    suspend fun prefetch(track: Track) = Unit

    /**
     * Tracks related to [track] - radio, similar listening - for the infinite
     * queue. Optional: the default answers "nothing known", so a source that
     * has no such API keeps compiling and the queue falls back to local data.
     * Must never throw.
     */
    suspend fun getRelated(track: Track, limit: Int): SourceResult<List<Track>> =
        SourceResult.Success(emptyList())

    /**
     * The next page of [track]'s radio: [continuation] null asks for the first
     * page, and the returned token asks for the page after it. Sources whose
     * radio is not paged return null, and [getRelated] keeps answering.
     * Must never throw.
     */
    suspend fun radioPage(track: Track, continuation: String?, limit: Int): RadioPage? = null
}
