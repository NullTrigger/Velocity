/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.core.suggestions

import app.nodes.core.model.Track
import app.nodes.playback.MoodProfile
import java.util.Locale

/**
 * What this listener likes, learned from what they play and like on this
 * device. Pure and local: likes, plays and the track's own text are the only
 * inputs - no provider call, no account, nothing leaves the phone.
 *
 * A "category" is the language or film industry a song belongs to (Bhojpuri,
 * Tamil, Bollywood, Punjabi...), read from the song's own title, artist and
 * album by [MoodProfile.clusterOf]. The app has no genre tag for a YouTube
 * track, so this is the category signal it does have.
 *
 * [score] turns the profile into an ordering. A candidate earns
 *
 *  - its artist's weight, when the artist is one the listener plays or likes;
 *  - the same weight when the artist's name sits in the song title, which is
 *    how many regional rows credit their singer ("Kabira (Arijit Singh)");
 *  - its category's weight, when the listener plays or likes that category.
 *
 * So a track by a liked artist outranks one that merely shares a language, and
 * a track from a category the listener never touches scores nothing. A track
 * with no language signal is neutral: it is never punished.
 */
internal data class TasteProfile(
    /** Lower-cased artist name -> weight; likes count for more than plays. */
    val artists: Map<String, Int> = emptyMap(),
    /** Category -> weight, counted the same way. */
    val clusters: Map<String, Int> = emptyMap(),
) {
    /** True once the listener has played or liked enough to have a taste. */
    val isReady: Boolean get() = artists.isNotEmpty() || clusters.isNotEmpty()

    /** The listener's strongest categories, strongest first. */
    val topClusters: List<String>
        get() = clusters.entries.sortedByDescending { it.value }.map { it.key }

    /** The listener's strongest artists, strongest first. */
    val topArtists: List<String>
        get() = artists.entries.sortedByDescending { it.value }.map { it.key }

    /** How well [track] fits this listener; 0 means "no evidence either way". */
    fun score(track: Track): Int {
        var points = 0
        val artist = track.artist.keyOrNull()
        if (artist != null) points += artists[artist] ?: 0
        val title = track.title.lowercase(Locale.ROOT)
        for ((name, weight) in artists) {
            if (name.length >= TITLE_MATCH_MIN_CHARS && title.contains(name)) {
                points += weight
                break
            }
        }
        val cluster = MoodProfile.clusterOf(track)
        if (cluster != MoodProfile.UNSTATED) points += clusters[cluster] ?: 0
        return points
    }

    /**
     * [candidates] with the best-fitting tracks first. The sort is stable, so
     * tracks that score alike keep their own order, and a listener with no
     * history yet gets the list back exactly as it came.
     */
    fun rank(candidates: List<Track>): List<Track> {
        if (!isReady || candidates.size < 2) return candidates
        return candidates.sortedByDescending { score(it) }
    }

    companion object {
        /** An artist name shorter than this is too common a word to look for in a title. */
        private const val TITLE_MATCH_MIN_CHARS = 4

        /** What one like is worth; a play counts 1. */
        private const val LIKE_WEIGHT = 2

        /** Artists and categories kept, strongest first; the rest are too weak to rank by. */
        private const val MAX_ARTISTS = 40
        private const val MAX_CLUSTERS = 8

        /**
         * The profile behind [liked] and [played] tracks. A like is a
         * deliberate statement, so it weighs [LIKE_WEIGHT]; a play weighs 1.
         */
        fun of(liked: List<Track>, played: List<Track>): TasteProfile {
            val artistCounts = HashMap<String, Int>()
            val clusterCounts = HashMap<String, Int>()
            for ((tracks, weight) in listOf(liked to LIKE_WEIGHT, played to 1)) {
                for (track in tracks) {
                    track.artist.keyOrNull()?.let { artistCounts[it] = (artistCounts[it] ?: 0) + weight }
                    val cluster = MoodProfile.clusterOf(track)
                    if (cluster != MoodProfile.UNSTATED) {
                        clusterCounts[cluster] = (clusterCounts[cluster] ?: 0) + weight
                    }
                }
            }
            return TasteProfile(
                artists = artistCounts.strongest(MAX_ARTISTS),
                clusters = clusterCounts.strongest(MAX_CLUSTERS),
            )
        }

        private fun Map<String, Int>.strongest(limit: Int): Map<String, Int> =
            entries.sortedByDescending { it.value }.take(limit).associate { it.key to it.value }
    }
}

private fun String.keyOrNull(): String? =
    trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }
