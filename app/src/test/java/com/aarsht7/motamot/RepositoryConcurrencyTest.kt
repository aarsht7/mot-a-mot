package com.aarsht7.motamot

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.model.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryConcurrencyTest {
    @get:Rule val folder = TemporaryFolder()
    private fun context(): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        return object : ContextWrapper(app) { override fun getFilesDir(): File = folder.root }
    }
    private val day = "2026-12-01"

    @Test fun `independent app and widget repositories merge concurrent transactions`() = runBlocking {
        val context = context()
        val app = Repository(context)
        val widget = Repository(context)
        app.load()
        coroutineScope {
            (0 until 40).map { index -> async(Dispatchers.IO) {
                val repository = if (index % 2 == 0) app else widget
                repository.updateProgress { latest -> latest.copy(
                    reviews = latest.reviews + ("review-$index" to Review(Knowledge.KNOWN, reviews = 1, lastEventId = "event-$index")),
                    dailyCounts = latest.dailyCounts + (day to ((latest.dailyCounts[day] ?: 0) + 1))) }
            } }.awaitAll()
        }
        val loaded = Repository(context).load().data
        assertEquals(40, loaded.reviews.size)
        assertEquals(40, loaded.dailyCounts[day])
        assertEquals(loaded, app.changes.value)
    }

    @Test fun `review cursor and count are durable together and settings preserve active deck`() = runBlocking {
        val context = context()
        val app = Repository(context)
        val widget = Repository(context)
        val words = app.loadDeck().words
        val time = WidgetTime(1_800_000_000_000, 10_000, 4)
        widget.updateProgress { WidgetSessionEngine.apply(it, words, 7, WidgetAction.RENDER, time, day) }
        val initial = app.load().data.widgetSessions.getValue(7)
        widget.updateProgress { WidgetSessionEngine.apply(it, words, 7, WidgetAction.REVEAL, time, day,
            initial.id, 0, false) }
        coroutineScope {
            awaitAll(async(Dispatchers.IO) {
                app.updateProgress { it.copy(preferences = it.preferences.copy(theme = ThemeMode.DARK), welcomed = true) }
            }, async(Dispatchers.IO) {
                widget.updateProgress { WidgetSessionEngine.apply(it, words, 7, WidgetAction.KNOWN, time, day,
                    initial.id, 0, true) }
            })
        }
        val restored = Repository(context).load().data
        assertEquals(ThemeMode.DARK, restored.preferences.theme)
        assertTrue(restored.welcomed)
        assertEquals(1, restored.widgetSessions.getValue(7).position)
        assertEquals(1, restored.dailyCounts[day])
        assertEquals(1, restored.reviews.getValue(initial.current!!.wordId).reviews)
        assertEquals(restored.reviews.getValue(initial.current!!.wordId).lastEventId,
            restored.widgetSessions.getValue(7).undo!!.eventId)
    }
}
