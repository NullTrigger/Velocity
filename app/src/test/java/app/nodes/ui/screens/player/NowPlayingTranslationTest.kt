/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.player

import android.app.Application
import android.content.Context
import android.os.Looper.getMainLooper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nodes.core.cover.CoverResolver
import app.nodes.core.data.LibraryRepository
import app.nodes.core.data.LyricsRepository
import app.nodes.core.data.SettingsRepository
import app.nodes.core.data.db.SpartialDatabase
import app.nodes.core.integrations.IntegrationPreferences
import app.nodes.core.lyrics.LyricsPayload
import app.nodes.core.lyrics.LyricsProviders
import app.nodes.core.lyrics.LyricsProvider
import app.nodes.core.lyrics.LyricsQuery
import app.nodes.core.lyrics.LyricsTranslation
import app.nodes.core.model.LyricLine
import app.nodes.core.model.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import kotlin.io.path.createTempDirectory

/**
 * The lyrics translation switch on Now Playing, against the real repository,
 * settings store and library database. Only the translator is replaced: its
 * endpoint is hardcoded, so a unit test would otherwise reach Google.
 *
 * The plain [Application] is deliberate. The real one starts
 * [app.nodes.core.integrations.NowPlayingBridge], which needs
 * [app.nodes.playback.PlaybackController], whose constructor binds a Media3
 * `MediaController` to the app's own session service. Robolectric answers that
 * bind with a null component name, and Media3 dereferences it inside
 * `MediaControllerImplBase$SessionServiceConnection.onServiceConnected` when
 * the main looper next idles - an NPE that fails every test here. The view
 * model under test builds no media session, so it is not given one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NowPlayingTranslationTest {

    private lateinit var db: SpartialDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var viewModel: NowPlayingViewModel
    private lateinit var tempDir: File
    private val translator = RecordingTranslator()
    private val stub = StubLyricsProvider()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        tempDir = createTempDirectory("now-playing-translation").toFile()
        db = Room.inMemoryDatabaseBuilder(context, SpartialDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = SettingsRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { File(tempDir, "settings.preferences_pb") },
            ),
        )
        val library = LibraryRepository(db.trackDao(), db.libraryDao(), db.queueDao())
        val repository = LyricsRepository(
            context,
            settings,
            Json { ignoreUnknownKeys = true },
            setOf(stub),
        )
        viewModel = NowPlayingViewModel(
            appContext = context,
            repository = repository,
            library = library,
            settings = settings,
            integrationPreferences = IntegrationPreferences(context),
            coverResolver = CoverResolver(emptySet()),
            lyricsTranslation = translator,
        )
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `translation is off by default`() = runBlocking {
        viewModel.onTrackChanged(TRACK)

        awaitLyrics()

        assertFalse(viewModel.showTranslatedLyrics.value)
        assertNull(viewModel.translatedLyrics.value)
        assertEquals(0, translator.requests.size)
    }

    @Test
    fun `switching on translates the current song`() = runBlocking {
        viewModel.onTrackChanged(TRACK)
        awaitLyrics()
        assertEquals(0, translator.requests.size)

        settings.setLyricsTranslate(true)

        awaitTranslation()
        assertTrue(viewModel.showTranslatedLyrics.value)
        assertEquals("en", translator.requests.single().second)
        assertEquals("Test Song", translator.requests.single().first)
    }

    @Test
    fun `a new song is translated when the switch is on`() = runBlocking {
        settings.setLyricsTranslate(true)
        viewModel.onTrackChanged(TRACK)

        awaitLyrics()
        awaitTranslation()

        assertTrue(viewModel.showTranslatedLyrics.value)
        assertEquals(1, translator.requests.size)
    }

    @Test
    fun `changing the target language re-translates the current song`() = runBlocking {
        viewModel.onTrackChanged(TRACK)
        awaitLyrics()
        settings.setLyricsTranslate(true)
        awaitTranslation()

        settings.setLyricsTargetLanguage("es")

        awaitTranslation(count = 2)
        assertEquals(listOf("en", "es"), translator.requests.map { it.second })
        assertEquals("es", viewModel.translatedLanguage.value)
    }

    @Test
    fun `switching off returns to the original lyrics`() = runBlocking {
        viewModel.onTrackChanged(TRACK)
        awaitLyrics()
        settings.setLyricsTranslate(true)
        awaitTranslation()
        assertTrue(viewModel.showTranslatedLyrics.value)

        settings.setLyricsTranslate(false)

        awaitCondition { !viewModel.showTranslatedLyrics.value }
        assertFalse(viewModel.translationLoading.value)
        assertFalse(viewModel.translationError.value)
        assertNull(viewModel.translatedLyrics.value)
    }

    @Test
    fun `a new song does not keep the previous translation`() = runBlocking {
        settings.setLyricsTranslate(true)
        viewModel.onTrackChanged(TRACK)
        awaitLyrics()
        awaitTranslation()
        assertEquals(1, translator.requests.size)

        val other = TRACK.copy(id = "other:1", videoId = "video-other", title = "Other Song")
        viewModel.onTrackChanged(other)

        awaitCondition { viewModel.lyrics.value.lines.size == 2 }
        awaitTranslation(count = 2)
        // The stub answers each song with its own title as the first line, so
        // this tells the first song's lyrics apart from the second's.
        assertEquals("Other Song", translator.requests.last().first)
        // Auto-translate is on, so the new song's translation is shown.
        assertTrue(viewModel.showTranslatedLyrics.value)
        assertEquals("Other Song", viewModel.translatedLyrics.value?.firstOrNull()?.text)
    }

    @Test
    fun `a new song with no lyrics does not keep the previous translation`() = runBlocking {
        settings.setLyricsTranslate(true)
        viewModel.onTrackChanged(TRACK)
        awaitLyrics()
        awaitTranslation()
        assertTrue(viewModel.showTranslatedLyrics.value)

        val other = TRACK.copy(id = "other:1", videoId = "video-other", title = "Other Song")
        viewModel.onTrackChanged(other)
        // The second song resolves no lyrics, so nothing starts a new translation.
        stub.missTitles = setOf("Other Song")

        awaitCondition { !viewModel.lyricsLoading.value }
        assertEquals(1, translator.requests.size)
        assertNull(viewModel.translatedLyrics.value)
        assertFalse(viewModel.showTranslatedLyrics.value)
    }

    private suspend fun awaitLyrics() {
        awaitCondition { viewModel.lyrics.value.lines.size == 2 }
    }

    private suspend fun awaitTranslation(count: Int = 1) {
        awaitCondition { translator.requests.size >= count && !viewModel.translationLoading.value }
    }

    private suspend fun awaitCondition(condition: () -> Boolean) {
        withTimeout(10_000L) {
            while (!condition()) {
                // The view model runs on Dispatchers.Main, which Robolectric
                // backs with a paused looper and a paused clock. Idling runs
                // the coroutines the view model posted there. Advancing the
                // clock by the lyrics start delay lets the view model's
                // `delay` before a cold lookup fire. The real time the test
                // thread then sleeps lets DataStore edits and Room queries,
                // which use their own dispatchers, finish.
                shadowOf(getMainLooper()).idle()
                ShadowSystemClock.advanceBy(Duration.ofMillis(LYRICS_START_DELAY_MS))
                kotlinx.coroutines.delay(10L)
            }
        }
    }

    private companion object {
        /**
         * Mirrors NowPlayingViewModel's private cold-lookup delay. If the two
         * drift apart the test still passes - the loop just advances past the
         * delay in more, smaller steps - so this is not a coupling to avoid.
         */
        const val LYRICS_START_DELAY_MS = 250L

        val TRACK = Track(
            id = "track:1",
            title = "Test Song",
            artist = "Test Artist",
            videoId = "video-1",
        )
    }
}

/**
 * Answers every query with two synced lines that pass the repository's match
 * guard. The first line is the song's title, so each song gets its own lyrics
 * and a test can tell which song the translator was handed.
 *
 * The repository only reaches providers whose id is on its known list, so the
 * stub borrows one that is on by default.
 */
private class StubLyricsProvider : LyricsProvider {
    override val id = LyricsProviders.LRCLIB
    override val displayName = "Stub"

    /** Titles that get no lyrics at all, as a real provider would answer a miss. */
    var missTitles: Set<String> = emptySet()

    override suspend fun fetch(query: LyricsQuery): LyricsPayload {
        if (query.title in missTitles) return LyricsPayload.NotFound
        return LyricsPayload.Found(
            raw = "[00:01.00] ${query.title}\n[00:02.00] Line two\n",
            title = query.title,
            artist = query.artist,
            videoId = query.videoId,
        )
    }
}

/** Stands in for the translator and remembers what it was asked. */
private class RecordingTranslator : LyricsTranslation(OkHttpClient()) {
    val requests = mutableListOf<Pair<String, String>>()

    /** One entry per call: the first line's text and the target language. */
    override suspend fun translate(lines: List<LyricLine>, targetLanguage: String): List<LyricLine> {
        requests.add(lines.firstOrNull()?.text.orEmpty() to targetLanguage)
        return lines
    }
}
