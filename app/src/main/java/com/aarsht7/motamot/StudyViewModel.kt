package com.aarsht7.motamot

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.time.LocalDate

data class StudyState(
    val loading: Boolean = true,
    val error: String? = null,
    val deck: Deck? = null,
    val data: LearningData = LearningData(),
    val queue: List<String> = emptyList(),
    val mode: StudyMode = StudyMode.DAILY,
    val revealed: Boolean = false,
    val assisted: Boolean = false,
    val destination: Destination = Destination.STUDY,
    val sessionCount: Int = 0,
    val canUndo: Boolean = false,
    val notice: String? = null,
    val updating: Boolean = false,
    val releaseUrl: String? = null,
) {
    val current: Word? get() = deck?.words?.firstOrNull { it.id == queue.firstOrNull() }
    val today: Int get() = data.dailyCounts[LocalDate.now().toString()] ?: 0
}

private data class Undo(val wordId: String, val review: Review?, val day: String, val count: Int)

class StudyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = Repository(application)
    private val mutable = MutableStateFlow(StudyState())
    val state = mutable.asStateFlow()
    private val clock = RecallClock(SystemClock::elapsedRealtime)
    private var active = false
    private var undo: Undo? = null
    private val saves = Channel<LearningData>(Channel.UNLIMITED)

    init {
        // One ordered writer prevents a slower old snapshot from overwriting a newer one.
        viewModelScope.launch {
            for (snapshot in saves) try { repository.save(snapshot) }
            catch (_: Exception) { mutable.value = mutable.value.copy(notice = "Progress could not be saved. Check device storage and export a backup.") }
        }
        load()
    }

    fun load() = viewModelScope.launch {
        mutable.value = mutable.value.copy(loading = true, error = null)
        try {
            val loaded = repository.load()
            mutable.value = StudyState(loading = false, deck = loaded.deck, data = loaded.data, notice = loaded.notice)
            rebuild()
        } catch (_: Exception) { mutable.value = mutable.value.copy(loading = false, error = "The bundled words could not be opened.") }
    }

    fun setActive(value: Boolean) {
        active = value
        if (value && !mutable.value.revealed && mutable.value.current != null) clock.start() else clock.pause()
    }

    private fun resetClock() { clock.reset(); if (active && mutable.value.current != null) clock.start() }

    fun reveal(assisted: Boolean = false) {
        clock.reveal()
        mutable.value = mutable.value.copy(revealed = true, assisted = mutable.value.assisted || assisted)
    }

    fun markAssisted() { reveal(assisted = true) }

    fun elapsedRecall(): Long = clock.elapsed()

    fun rate(knows: Boolean, elapsedMs: Long? = null) {
        val s = mutable.value
        val word = s.current ?: return
        if (s.loading) return
        val day = LocalDate.now().toString()
        val previous = s.data.reviews[word.id]
        val review = ReviewEngine.rate(previous ?: Review(), knows, elapsedMs ?: clock.elapsed(), s.assisted,
            s.data.preferences.recallSeconds, System.currentTimeMillis())
        undo = Undo(word.id, previous, day, s.data.dailyCounts[day] ?: 0)
        val data = s.data.copy(reviews = s.data.reviews + (word.id to review),
            dailyCounts = s.data.dailyCounts + (day to ((s.data.dailyCounts[day] ?: 0) + 1)))
        mutable.value = s.copy(data = data, queue = s.queue.drop(1), revealed = false, assisted = false,
            sessionCount = s.sessionCount + 1, canUndo = true,
            notice = when (review.knowledge) {
                Knowledge.AGAIN -> "Saved for another look in 10 minutes"
                Knowledge.LEARNING -> "Kept in Learning · review tomorrow"
                else -> "You knew it · review spaced out"
            })
        persist(data)
        resetClock()
    }

    fun undo() {
        val last = undo ?: return
        val s = mutable.value
        val reviews = if (last.review == null) s.data.reviews - last.wordId else s.data.reviews + (last.wordId to last.review)
        val data = s.data.copy(reviews = reviews, dailyCounts = s.data.dailyCounts + (last.day to last.count))
        mutable.value = s.copy(data = data, queue = listOf(last.wordId) + s.queue.filterNot { it == last.wordId },
            revealed = false, assisted = false, canUndo = false, sessionCount = (s.sessionCount - 1).coerceAtLeast(0), notice = "Last swipe undone")
        undo = null
        persist(data)
        resetClock()
    }

    fun navigate(destination: Destination) { mutable.value = mutable.value.copy(destination = destination) }

    fun setMode(mode: StudyMode) { mutable.value = mutable.value.copy(mode = mode); rebuild() }

    fun rebuild() {
        val s = mutable.value
        mutable.value = s.copy(queue = ReviewEngine.queue(s.deck?.words.orEmpty(), s.data.reviews, s.mode, System.currentTimeMillis()),
            revealed = false, assisted = false, canUndo = false, sessionCount = 0)
        undo = null
        resetClock()
    }

    fun practice(word: Word) {
        mutable.value = mutable.value.copy(destination = Destination.STUDY, mode = StudyMode.ALL,
            queue = listOf(word.id), revealed = false, assisted = false, canUndo = false, sessionCount = 0)
        undo = null
        resetClock()
    }

    fun preferences(change: (Preferences) -> Preferences) {
        val s = mutable.value
        val updated = change(s.data.preferences)
        val data = s.data.copy(preferences = updated)
        mutable.value = s.copy(data = data)
        persist(data)
        if (updated.reverse != s.data.preferences.reverse) {
            mutable.value = mutable.value.copy(revealed = false, assisted = false)
            resetClock()
        }
    }

    fun welcome() {
        val data = mutable.value.data.copy(welcomed = true)
        mutable.value = mutable.value.copy(data = data)
        persist(data)
    }

    fun clearNotice() { mutable.value = mutable.value.copy(notice = null) }
    fun message(text: String) { mutable.value = mutable.value.copy(notice = text) }
    fun export(): String = codec.encodeToString(mutable.value.data)

    fun importBackup(raw: String) {
        try {
            val restored = codec.decodeFromString<LearningData>(raw).validated().copy(welcomed = true)
            mutable.value = mutable.value.copy(data = restored, notice = "Backup restored")
            persist(restored)
            rebuild()
        } catch (_: Exception) { message("That file is not a valid Mot à Mot Android backup") }
    }

    fun updateWords() = viewModelScope.launch {
        if (mutable.value.updating) return@launch
        val deck = mutable.value.deck ?: return@launch
        mutable.value = mutable.value.copy(updating = true)
        try {
            val newer = repository.updateDeck(deck)
            if (newer != null) {
                mutable.value = mutable.value.copy(deck = newer, notice = "Word deck updated · your progress is kept")
                rebuild()
            } else message("Your word deck is up to date")
        } catch (_: Exception) { message("Couldn't reach the word updates. Your offline deck is ready to use.") }
        finally { mutable.value = mutable.value.copy(updating = false) }
    }

    fun checkAppUpdate() = viewModelScope.launch {
        if (mutable.value.updating) return@launch
        mutable.value = mutable.value.copy(updating = true, releaseUrl = null)
        try {
            val release = repository.latestRelease()
            if (release != null && isNewer(release.version, BuildConfig.VERSION_NAME.substringBefore("-"))) {
                mutable.value = mutable.value.copy(releaseUrl = release.url, notice = "Version ${release.version} is available")
            } else message(if (release == null) "No signed public release is available yet" else "Your app is up to date")
        } catch (_: Exception) { message("Couldn't check app updates. Try again when you're online.") }
        finally { mutable.value = mutable.value.copy(updating = false) }
    }

    private fun persist(data: LearningData) { saves.trySend(data) }
}

internal fun isNewer(candidate: String, current: String): Boolean {
    val pattern = Regex("\\d+\\.\\d+\\.\\d+")
    if (!pattern.matches(candidate) || !pattern.matches(current)) return false
    val a = candidate.split('.').map { it.toLongOrNull() ?: return false }
    val b = current.split('.').map { it.toLongOrNull() ?: return false }
    for (i in a.indices) if (a[i] != b[i]) return a[i] > b[i]
    return false
}
