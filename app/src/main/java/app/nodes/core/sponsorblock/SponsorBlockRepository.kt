/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 *
 * SponsorBlock support ported from ArchiveTune
 * (https://github.com/rukamori/ArchiveTune), GPL-3.0.
 */

package app.nodes.core.sponsorblock

import app.nodes.core.crash.AppLogger
import app.nodes.core.data.SettingsRepository
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Asks the public SponsorBlock database for the segments of a YouTube video
 * and hands back the ones the listener chose to skip.
 *
 * The database is keyed by video id and answers with *all* segment kinds in
 * one list. Filtering by category is therefore ours to do, and it has to
 * happen before anything is skipped: a listener who leaves "outros"
 * unselected means the outro must not be skipped, not that it should be
 * skipped and then explained away.
 *
 * Lookups are optional on top of playback: nothing in here is allowed to
 * interrupt the song, and a failure is just "no segments for now".
 */
@Singleton
class SponsorBlockRepository @Inject constructor(
    private val http: OkHttpClient,
    private val settings: SettingsRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val client = http.newBuilder()
        .callTimeout(REQUEST_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    /**
     * Recent answers, so scrubbing back over a segment does not re-ask the API
     * for a list we already have. Small and access-ordered: the last videos
     * played are the ones a listener returns to.
     */
    private val responseCache =
        object : LinkedHashMap<SponsorBlockRequestKey, List<SponsorBlockRawSegment>>(
            MAX_CACHE_ENTRIES + 1,
            0.75f,
            true,
        ) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<SponsorBlockRequestKey, List<SponsorBlockRawSegment>>,
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    /**
     * The segments of [videoId] the listener asked to skip, in playback order
     * and with overlapping entries merged so one skip can cover both.
     *
     * Never throws. `null` means the question was never answered (the API was
     * unreachable once the retry gave up), which is not the same as "this video
     * has nothing to skip": only a real answer is cached, so a caller that gets
     * `null` may ask again and a failed lookup can never be remembered as an
     * empty one.
     */
    suspend fun getSegments(videoId: String): List<SponsorBlockSegment>? {
        val current = settings.current()
        val choice = current.sponsorBlockSettings()
        if (!isLookupWorthwhile(videoId, choice)) return emptyList()

        val orderedCategories = SponsorBlockCategory.entries.filter(choice.categories::contains)
        val fetched = fetchWithRetry(videoId, orderedCategories) ?: return null

        val selected = fetched
            .mapNotNull { raw -> raw.toSegmentOrNull(choice.categories) }
            .sortedWith(compareBy(SponsorBlockSegment::startMs, SponsorBlockSegment::endMs))

        if (selected.isEmpty()) return emptyList()

        val merged = ArrayList<SponsorBlockSegment>(selected.size)
        selected.forEach { segment ->
            val previous = merged.lastOrNull()
            if (previous != null && segment.startMs <= previous.endMs) {
                merged[merged.lastIndex] = previous.copy(endMs = max(previous.endMs, segment.endMs))
            } else {
                merged += segment
            }
        }
        return merged
    }

    /**
     * Asks for the segments of videos that have not started yet.
     *
     * A queued track begins the instant the one before it ends, so a lookup
     * that only starts then is racing the very segment it means to skip: a
     * sponsor read from 0:00 is usually over before the answer lands. Asking
     * while the previous song still plays removes that race.
     *
     * Best effort: a video that cannot be answered now is simply not cached,
     * and the next call for it asks again.
     */
    suspend fun prefetchSegments(videoIds: Collection<String>) {
        val choice = settings.current().sponsorBlockSettings()
        if (!choice.enabled || choice.categories.isEmpty()) return

        val orderedCategories = SponsorBlockCategory.entries.filter(choice.categories::contains)
        val categoryValues = orderedCategories.map(SponsorBlockCategory::apiValue)

        videoIds.forEach { videoId ->
            if (!YOUTUBE_VIDEO_ID.matches(videoId)) return@forEach
            val requestKey = SponsorBlockRequestKey(videoId, categoryValues)
            if (getCached(requestKey) != null) return@forEach
            try {
                fetchWithRetry(videoId, orderedCategories)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.w(TAG, "SponsorBlock prefetch failed for $videoId")
            }
        }
    }

    private fun isLookupWorthwhile(
        videoId: String,
        settings: SponsorBlockSettings,
    ): Boolean =
        YOUTUBE_VIDEO_ID.matches(videoId) &&
            settings.enabled &&
            settings.categories.isNotEmpty()

    /**
     * One lookup, retried once when the failure looks transient. The API
     * rate-limits and occasionally drops requests, and a song only gets one
     * chance at a skip.
     */
    private suspend fun fetchWithRetry(
        videoId: String,
        categories: List<SponsorBlockCategory>,
    ): List<SponsorBlockRawSegment>? {
        repeat(LOOKUP_ATTEMPTS) { attemptIndex ->
            val segments = try {
                fetchSegments(videoId, categories)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.w(TAG, "SponsorBlock lookup failed for $videoId")
                null
            }
            if (segments != null) return segments
            if (attemptIndex < LOOKUP_ATTEMPTS - 1) {
                delay(RETRY_DELAY_MILLIS * (attemptIndex + 1))
            }
        }
        return null
    }

    private suspend fun fetchSegments(
        videoId: String,
        categories: List<SponsorBlockCategory>,
    ): List<SponsorBlockRawSegment>? = withContext(Dispatchers.IO) {
        val categoryValues = categories.map(SponsorBlockCategory::apiValue)
        val requestKey = SponsorBlockRequestKey(videoId, categoryValues)
        getCached(requestKey)?.let { return@withContext it }

        val url = "$DEFAULT_SPONSOR_BLOCK_API_URL/api/skipSegments/${videoId.sha256Prefix()}"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("categories", json.encodeToString(categoryValues))
            .addQueryParameter("actionTypes", SKIP_ACTION_TYPES_JSON)
            .addQueryParameter("service", YOUTUBE_SERVICE)
            .build()

        val result: FetchResult = get(url)
        when (result) {
            FetchResult.NotFound -> return@withContext emptyList()
            FetchResult.Failed -> return@withContext null
            is FetchResult.Ok -> {
                val parsed = runCatching {
                    json.decodeFromString<List<SponsorBlockVideoResponse>>(result.body)
                        .firstOrNull { it.videoId == videoId }
                        ?.segments
                        .orEmpty()
                        .map { raw ->
                            SponsorBlockRawSegment(
                                segment = raw.segment,
                                category = raw.category,
                                actionType = raw.actionType,
                            )
                        }
                }.getOrDefault(emptyList())
                putCached(requestKey, parsed)
                return@withContext parsed
            }
        }
    }

    /** One HTTP GET with the cancellation wired into OkHttp. */
    private suspend fun get(url: okhttp3.HttpUrl): FetchResult =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(
                Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .build(),
            )
            continuation.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    if (continuation.isActive) continuation.resumeWith(Result.success(FetchResult.Failed))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        val result = when {
                            it.code == 404 -> FetchResult.NotFound
                            it.isSuccessful -> FetchResult.Ok(it.body?.string().orEmpty())
                            else -> {
                                AppLogger.w(TAG, "SponsorBlock answered HTTP ${it.code}")
                                FetchResult.Failed
                            }
                        }
                        if (continuation.isActive) continuation.resumeWith(Result.success(result))
                    }
                }
            })
        }

    private sealed interface FetchResult {
        data class Ok(val body: String) : FetchResult
        data object NotFound : FetchResult
        data object Failed : FetchResult
    }

    @Synchronized
    private fun getCached(key: SponsorBlockRequestKey): List<SponsorBlockRawSegment>? = responseCache[key]

    @Synchronized
    private fun putCached(key: SponsorBlockRequestKey, segments: List<SponsorBlockRawSegment>) {
        responseCache[key] = segments
    }

    private fun SponsorBlockRawSegment.toSegmentOrNull(
        selectedCategories: Set<SponsorBlockCategory>,
    ): SponsorBlockSegment? {
        if (actionType != SKIP_ACTION_TYPE) return null
        val parsedCategory = SponsorBlockCategory.fromApiValue(category) ?: return null
        if (parsedCategory !in selectedCategories || segment.size < 2) return null

        val startSeconds = segment[0]
        val endSeconds = segment[1]
        if (
            !startSeconds.isFinite() ||
            !endSeconds.isFinite() ||
            startSeconds < 0.0 ||
            endSeconds <= startSeconds
        ) {
            return null
        }
        if (endSeconds > MAX_SUPPORTED_SECONDS) return null

        val startMs = (startSeconds * MILLIS_PER_SECOND).roundToLong().coerceAtLeast(0L)
        val endMs = (endSeconds * MILLIS_PER_SECOND).roundToLong()
        if (endMs - startMs < MIN_SEGMENT_DURATION_MILLIS) return null
        return SponsorBlockSegment(startMs = startMs, endMs = endMs)
    }

    /**
     * The first [HASH_PREFIX_LENGTH] hex characters of the video id's SHA-256.
     * This is the API's privacy prefix: the request says "give me everything
     * that hashes to abcd" and the app picks its own video out of the answer,
     * so the database never learns which video is being watched.
     */
    private fun String.sha256Prefix(): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
        return buildString(HASH_PREFIX_LENGTH) {
            for (index in 0 until HASH_PREFIX_LENGTH / 2) {
                val value = digest[index].toInt() and 0xFF
                append(HEX_DIGITS[value ushr 4])
                append(HEX_DIGITS[value and 0x0F])
            }
        }
    }

    private data class SponsorBlockRequestKey(
        val videoId: String,
        val categories: List<String>,
    )

    private companion object {
        const val TAG = "SponsorBlock"
        const val REQUEST_TIMEOUT_SECONDS = 10L
        const val LOOKUP_ATTEMPTS = 2
        const val RETRY_DELAY_MILLIS = 500L
        const val MAX_CACHE_ENTRIES = 64
        const val HASH_PREFIX_LENGTH = 4
        const val SKIP_ACTION_TYPES_JSON = "[\"skip\"]"
        const val YOUTUBE_SERVICE = "YouTube"
        const val HEX_DIGITS = "0123456789abcdef"
        const val SKIP_ACTION_TYPE = "skip"
        const val MILLIS_PER_SECOND = 1_000.0
        const val MIN_SEGMENT_DURATION_MILLIS = 100L
        const val MAX_SUPPORTED_SECONDS = Long.MAX_VALUE / 1_000.0
        const val USER_AGENT = "Spartial Music/1.0 (Android)"
        val YOUTUBE_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    }
}