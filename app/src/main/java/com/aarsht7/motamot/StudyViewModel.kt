package com.aarsht7.motamot

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.widget.WidgetUpdates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.util.Collections
import java.util.UUID
import kotlin.random.Random

data class StudyState(
    val loading: Boolean = true,
    val error: String? = null,
    val deck: Deck? = null,
    val data: LearningData = LearningData(),
    val queue: List<String> = emptyList(),
    val mode: StudyMode = StudyMode.DAILY,
    val singleWordPractice: Boolean = false,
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
    val canShuffle: Boolean get() = !loading && queue.size > 1
    val today: Int get() = data.dailyCounts[LocalDate.now().toString()] ?: 0
}

private data class Undo(val wordId: String, @Volatile var review: Review?, val day: String, val eventId: String)
private class ProgressChange(val apply: (LearningData) -> LearningData,
                             val committed: (LearningData, LearningData) -> Unit = { _, _ -> }) {
    @Volatile var durable = false
}

class StudyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = Repository(application)
    private val mutable = MutableStateFlow(StudyState())
    val state = mutable.asStateFlow()
    private val clock = RecallClock(SystemClock::elapsedRealtime)
    private var active = false
    private var undo: Undo? = null
    private val saves = Channel<ProgressChange>(Channel.UNLIMITED)
    private val pending = mutableListOf<ProgressChange>()

    init {
        viewModelScope.launch {
            repository.changes.collect { data ->
                if (data != null) {
                    val projected = project(data)
                    val old = mutable.value
                    val filtersChanged = projected.preferences.practiceLevel != old.data.preferences.practiceLevel ||
                        projected.preferences.includeInformal != old.data.preferences.includeInformal
                    val externalReview = projected.widgetRevision != old.data.widgetRevision
                    val validUndo = undo?.let { projected.reviews[it.wordId]?.lastEventId == it.eventId } ?: false
                    val queue = if (filtersChanged) ReviewEngine.queue(old.deck?.words.orEmpty(), projected.reviews,
                        old.mode, System.currentTimeMillis(), projected.preferences.practiceLevel, projected.preferences.includeInformal)
                    else if (externalReview && old.mode != StudyMode.ALL) old.queue.filter { id ->
                        val review = projected.reviews[id] ?: Review()
                        if (old.mode == StudyMode.DAILY) review.dueAt <= System.currentTimeMillis()
                        else review.knowledge in setOf(Knowledge.AGAIN, Knowledge.LEARNING)
                    } else old.queue
                    mutable.value = old.copy(data = projected, queue = queue,
                        canUndo = if (externalReview && !validUndo) false else old.canUndo)
                    if (filtersChanged) {
                        mutable.value = mutable.value.copy(singleWordPractice = false, revealed = false, assisted = false,
                            canUndo = false, sessionCount = 0)
                        undo = null
                    }
                    if (externalReview && !validUndo) undo = null
                    if (filtersChanged || queue.firstOrNull() != old.queue.firstOrNull()) resetClock()
                }
            }
        }
        // Queue operations, not snapshots: widget and app mutations share atomic read-modify-write transactions.
        viewModelScope.launch {
            for (change in saves) try {
                val (_, after) = repository.updateProgress(acknowledged = { before, committed ->
                    change.committed(before, committed)
                    change.durable = true
                }, transform = change.apply)
                pending.remove(change)
                mutable.value = mutable.value.copy(data = project(repository.changes.value ?: after))
                WidgetUpdates.refreshPlaced(getApplication())
            }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                pending.remove(change)
                mutable.value = mutable.value.copy(data = project(repository.changes.value ?: mutable.value.data),
                    notice = "Progress could not be saved. Check device storage and export a backup.")
            }
        }
        load()
    }

    fun load() = viewModelScope.launch {
        mutable.value = mutable.value.copy(loading = true, error = null)
        try {
            val loaded = repository.load()
            mutable.value = StudyState(loading = false, deck = loaded.deck,
                data = project(repository.changes.value ?: loaded.data), notice = loaded.notice)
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
        val now = System.currentTimeMillis()
        val elapsed = elapsedMs ?: clock.elapsed()
        val event = UUID.randomUUID().toString()
        val review = ReviewEngine.rate(previous ?: Review(), knows, elapsed, s.assisted,
            s.data.preferences.recallSeconds, now).copy(lastEventId = event)
        val token = Undo(word.id, previous, day, event)
        undo = token
        val data = s.data.copy(reviews = s.data.reviews + (word.id to review),
            dailyCounts = s.data.dailyCounts + (day to ((s.data.dailyCounts[day] ?: 0) + 1)))
        mutable.value = s.copy(data = data, queue = s.queue.drop(1), revealed = false, assisted = false,
            sessionCount = s.sessionCount + 1, canUndo = true,
            notice = when (review.knowledge) {
                Knowledge.AGAIN -> "Saved for another look in 10 minutes"
                Knowledge.LEARNING -> "Kept in Learning · review tomorrow"
                else -> "You knew it · review spaced out"
            })
        persist({ latest ->
            val stored = ReviewEngine.rate(latest.reviews[word.id] ?: Review(), knows, elapsed, s.assisted,
                s.data.preferences.recallSeconds, now).copy(lastEventId = event)
            latest.copy(reviews = latest.reviews + (word.id to stored),
                dailyCounts = latest.dailyCounts + (day to ((latest.dailyCounts[day] ?: 0) + 1)))
        }, { before, _ -> token.review = before.reviews[word.id] })
        resetClock()
    }

    fun undo() {
        val last = undo ?: return
        val s = mutable.value
        val reviews = if (last.review == null) s.data.reviews - last.wordId else s.data.reviews + (last.wordId to requireNotNull(last.review))
        val data = s.data.copy(reviews = reviews,
            dailyCounts = s.data.dailyCounts + (last.day to ((s.data.dailyCounts[last.day] ?: 0) - 1).coerceAtLeast(0)))
        mutable.value = s.copy(data = data, queue = listOf(last.wordId) + s.queue.filterNot { it == last.wordId },
            revealed = false, assisted = false, canUndo = false, sessionCount = (s.sessionCount - 1).coerceAtLeast(0), notice = "Last swipe undone")
        undo = null
        persist({ latest ->
            if (latest.reviews[last.wordId]?.lastEventId != last.eventId) latest
            else latest.copy(reviews = if (last.review == null) latest.reviews - last.wordId
                else latest.reviews + (last.wordId to requireNotNull(last.review)),
                dailyCounts = latest.dailyCounts + (last.day to ((latest.dailyCounts[last.day] ?: 0) - 1).coerceAtLeast(0)))
        })
        resetClock()
    }

    fun navigate(destination: Destination) { mutable.value = mutable.value.copy(destination = destination) }

    fun setMode(mode: StudyMode) {
        val current = mutable.value
        if (current.mode == mode && !current.singleWordPractice && current.queue.isNotEmpty()) return
        mutable.value = current.copy(mode = mode)
        rebuild()
    }

    fun shuffle() {
        val s = mutable.value
        if (!s.canShuffle) return
        val queue = s.queue.toMutableList()
        // Pick a different first card, then mix the previous card into the remaining ones.
        Collections.swap(queue, 0, Random.nextInt(1, queue.size))
        queue.subList(1, queue.size).shuffle()
        mutable.value = s.copy(queue = queue, revealed = false, assisted = false)
        resetClock()
    }

    fun rebuild() {
        val s = mutable.value
        mutable.value = s.copy(queue = ReviewEngine.queue(s.deck?.words.orEmpty(), s.data.reviews, s.mode,
            System.currentTimeMillis(), s.data.preferences.practiceLevel, s.data.preferences.includeInformal),
            singleWordPractice = false, revealed = false, assisted = false, canUndo = false, sessionCount = 0)
        undo = null
        resetClock()
    }

    fun practice(word: Word) {
        val state = mutable.value
        val current = state.deck?.words?.firstOrNull { it.id == word.id } ?: return
        if (!current.matchesPractice(state.data.preferences.practiceLevel, state.data.preferences.includeInformal)) return
        mutable.value = mutable.value.copy(destination = Destination.STUDY, mode = StudyMode.ALL,
            singleWordPractice = true, queue = listOf(word.id), revealed = false, assisted = false, canUndo = false, sessionCount = 0)
        undo = null
        resetClock()
    }

    fun preferences(change: (Preferences) -> Preferences) {
        val s = mutable.value
        val updated = change(s.data.preferences)
        val data = s.data.copy(preferences = updated)
        mutable.value = s.copy(data = data)
        persist({ latest -> latest.copy(preferences = change(latest.preferences)) })
        if (updated.practiceLevel != s.data.preferences.practiceLevel || updated.includeInformal != s.data.preferences.includeInformal) rebuild()
        if (updated.reverse != s.data.preferences.reverse) {
            mutable.value = mutable.value.copy(revealed = false, assisted = false)
            resetClock()
        }
    }

    fun selectLevel(level: CefrLevel?) = preferences { it.copy(practiceLevel = level) }

    fun includeInformal(include: Boolean) = preferences { it.copy(includeInformal = include) }

    fun welcome() {
        val data = mutable.value.data.copy(welcomed = true)
        mutable.value = mutable.value.copy(data = data)
        persist({ latest -> latest.copy(welcomed = true) })
    }

    fun clearNotice() { mutable.value = mutable.value.copy(notice = null) }
    fun message(text: String) { mutable.value = mutable.value.copy(notice = text) }
    fun export(): String = codec.encodeToString(mutable.value.data.copy(widgetSessions = emptyMap(), widgetRevision = 0))

    fun importBackup(raw: String) {
        try {
            val restored = codec.decodeFromString<LearningData>(raw).validated().copy(welcomed = true,
                widgetSessions = emptyMap(), widgetRevision = 0)
            mutable.value = mutable.value.copy(data = restored, notice = "Backup restored")
            persist({ current -> restored.copy(widgetSessions = current.widgetSessions, widgetRevision = current.widgetRevision + 1) })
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
                WidgetUpdates.refreshPlaced(getApplication())
            } else message("Your word deck is up to date")
        } catch (_: Exception) { message("Couldn't reach the word updates. Your offline deck is ready to use.") }
        finally { mutable.value = mutable.value.copy(updating = false) }
    }

    fun checkAppUpdate() = viewModelScope.launch {
        if (mutable.value.updating) return@launch
        mutable.value = mutable.value.copy(updating = true, releaseUrl = null)
        try {
            val release = repository.latestRelease()
            if (release == null) {
                message(if (BuildConfig.DEBUG) "No public development build is available yet" else "No signed public release is available yet")
            } else if (BuildConfig.DEBUG) {
                if (release.sourceCommit != null && release.sourceCommit == BuildConfig.SOURCE_COMMIT) message("Your development app is up to date")
                else mutable.value = mutable.value.copy(releaseUrl = release.url, notice = "The latest development APK is available on GitHub")
            } else if (isNewer(release.version, BuildConfig.VERSION_NAME)) {
                mutable.value = mutable.value.copy(releaseUrl = release.url, notice = "Version ${release.version} is available")
            } else message("Your app is up to date")
        } catch (_: Exception) { message("Couldn't check app updates. Try again when you're online.") }
        finally { mutable.value = mutable.value.copy(updating = false) }
    }

    private fun persist(change: (LearningData) -> LearningData, committed: (LearningData, LearningData) -> Unit = { _, _ -> }) {
        val operation = ProgressChange(change, committed)
        pending += operation
        mutable.value = mutable.value.copy(data = project(repository.changes.value ?: mutable.value.data))
        saves.trySend(operation)
    }

    private fun project(data: LearningData): LearningData = pending.filterNot { it.durable }.fold(data) { latest, change -> change.apply(latest) }
}

internal fun isNewer(candidate: String, current: String): Boolean {
    val pattern = Regex("\\d+\\.\\d+\\.\\d+")
    if (!pattern.matches(candidate) || !pattern.matches(current)) return false
    val a = candidate.split('.').map { it.toLongOrNull() ?: return false }
    val b = current.split('.').map { it.toLongOrNull() ?: return false }
    for (i in a.indices) if (a[i] != b[i]) return a[i] > b[i]
    return false
}
