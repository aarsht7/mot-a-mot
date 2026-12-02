package com.aarsht7.motamot.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class WidgetTime(val wallMs: Long, val elapsedMs: Long, val bootCount: Int)

/** Freeze a small snapshot so an updated word deck cannot change a question midway through recall. */
@Serializable
data class WidgetCard(
    val wordId: String, val french: String, val english: String,
    val example: String, val exampleEnglish: String,
    val kind: String, val gender: String? = null, val sentence: Boolean = false, val level: CefrLevel? = null,
    val informal: Boolean = false,
) {
    fun prompt(reverse: Boolean): String = when {
        sentence && reverse -> exampleEnglish
        sentence -> example
        reverse -> english
        else -> french
    }
    fun answer(reverse: Boolean): String = prompt(!reverse)
}

@Serializable
data class WidgetUndo(val wordId: String, val eventId: String, val previous: Review?, val day: String)

@Serializable
data class WidgetSession(
    val id: String,
    val cards: List<WidgetCard>,
    val position: Int = 0,
    val revealed: Boolean = false,
    val reverse: Boolean = false,
    val nextOffset: Int = 0,
    val finishedAt: WidgetTime? = null,
    val undo: WidgetUndo? = null,
    val level: CefrLevel? = null,
    val textOffset: Int = 0,
    val includeInformal: Boolean = true,
) {
    val empty: Boolean get() = cards.isEmpty()
    val complete: Boolean get() = !empty && position == cards.size
    val current: WidgetCard? get() = cards.getOrNull(position)

    fun remaining(time: WidgetTime): Long {
        val finished = finishedAt ?: return 0
        // A wall-clock adjustment cannot skip the break within the same boot.
        val elapsed = if (finished.bootCount >= 0 && finished.bootCount == time.bootCount && time.elapsedMs >= finished.elapsedMs)
            time.elapsedMs - finished.elapsedMs else time.wallMs - finished.wallMs
        return (WidgetSessionEngine.COOLDOWN_MS - elapsed).coerceIn(0, WidgetSessionEngine.COOLDOWN_MS)
    }

    fun validated(): WidgetSession = apply {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,80}")))
        require(cards.size in 0..15 && cards.map { it.wordId }.distinct().size == cards.size)
        require(position in 0..cards.size && nextOffset in 0..5000)
        require((finishedAt != null) == complete && (!complete || !revealed))
        require(!empty || (!revealed && undo == null))
        val face = current?.let { if (revealed) it.answer(reverse) else it.prompt(reverse) }
        require(if (face == null) textOffset == 0 else textOffset in face.indices)
        require(level == null || cards.all { it.level == level })
        require(includeInformal || cards.none { it.informal })
        cards.forEach {
            require(it.wordId.matches(Regex("[a-z0-9-]{1,80}")))
            require(listOf(it.french, it.english, it.example, it.exampleEnglish).all { text -> text.isNotBlank() && text.length <= 500 })
            require(it.kind in setOf("noun", "verb", "adjective", "adverb", "phrase"))
            require(it.gender == null || it.gender in setOf("m", "f", "m/f"))
        }
        finishedAt?.let { require(it.wallMs >= 0 && it.elapsedMs >= 0 && it.bootCount >= -1) }
        undo?.let {
            require(position > 0 && cards[position - 1].wordId == it.wordId && it.eventId.length <= 80)
            java.time.LocalDate.parse(it.day)
            it.previous?.let { previous ->
                require(previous.successes in 0..100000 && previous.reviews in 0..1000000 && previous.dueAt >= 0 && previous.lastEventId.length <= 80)
            }
        }
    }
}

enum class WidgetAction { RENDER, REVEAL, NEXT_PART, KNOWN, AGAIN, UNDO, REFRESH }

object WidgetSessionEngine {
    const val DECK_SIZE = 15
    const val COOLDOWN_MS = 60 * 60 * 1000L

    fun newSession(words: List<Word>, reviews: Map<String, Review>, previous: WidgetSession?,
                   reverse: Boolean, now: Long, level: CefrLevel? = null, includeInformal: Boolean = true): WidgetSession {
        val matching = words.filter { it.matchesPractice(level, includeInformal) }
        if (matching.isEmpty()) return WidgetSession(UUID.randomUUID().toString(), emptyList(), reverse = reverse,
            level = level, includeInformal = includeInformal)
        val start = (previous?.nextOffset ?: 0) % matching.size
        val rotated = matching.drop(start) + matching.take(start)
        val previousIds = previous?.cards?.map { it.wordId }?.toSet().orEmpty()
        val chosen = rotated.sortedWith(compareBy<Word> { if (it.id in previousIds) 1 else 0 }
            .thenBy {
                val review = reviews[it.id] ?: Review()
                when {
                    review.knowledge != Knowledge.NEW && review.dueAt <= now -> 0
                    review.knowledge == Knowledge.NEW -> 1
                    review.knowledge in setOf(Knowledge.AGAIN, Knowledge.LEARNING) -> 2
                    else -> 3
                }
            }.thenBy { reviews[it.id]?.dueAt ?: 0 }).take(DECK_SIZE)
        return WidgetSession(UUID.randomUUID().toString(), chosen.mapIndexed { index, word ->
            WidgetCard(word.id, word.french, word.english, word.example, word.exampleEnglish, word.kind, word.gender,
                sentence = index % 3 == 2, level = word.level, informal = word.informal)
        }, reverse = reverse, nextOffset = (matching.indexOfFirst { it.id == chosen.last().id } + 1) % matching.size,
            level = level, includeInformal = includeInformal)
    }

    /** Add register metadata to saved decks without changing a question, cursor or cooldown. */
    private fun updateInformalTags(data: LearningData, words: List<Word>, widgetId: Int): LearningData {
        val old = data.widgetSessions[widgetId] ?: return data
        val byId = words.associateBy { it.id }
        val cards = old.cards.map { card ->
            val informal = byId[card.wordId]?.informal ?: card.informal
            if (informal == card.informal) card else card.copy(informal = informal)
        }
        return if (cards == old.cards) data else data.copy(widgetSessions = data.widgetSessions + (widgetId to old.copy(cards = cards)))
    }

    /** A single reduction is committed with the review, daily count and card cursor in one atomic write. */
    fun apply(data: LearningData, words: List<Word>, widgetId: Int, action: WidgetAction, time: WidgetTime,
              day: String, expectedSession: String = "", expectedPosition: Int = -1,
              expectedRevealed: Boolean = false, expectedTextOffset: Int = 0, nextTextOffset: Int = 0): LearningData {
        require(widgetId > 0)
        val currentData = updateInformalTags(data, words, widgetId)
        val old = currentData.widgetSessions[widgetId]
        val level = currentData.preferences.practiceLevel
        val includeInformal = currentData.preferences.includeInformal
        fun fresh(previous: WidgetSession?) = newSession(words, currentData.reviews, previous, currentData.preferences.reverse, time.wallMs, level, includeInformal)
        if (old == null) {
            if (currentData.widgetSessions.size >= 16) return currentData
            return currentData.copy(widgetSessions = currentData.widgetSessions +
                (widgetId to fresh(null)))
        }
        // Explicit filter changes start a matching deck. Old card intents cannot rate its first card.
        if (old.level != level || old.includeInformal != includeInformal ||
            (!includeInformal && old.cards.any { it.informal }) ||
            (old.empty && words.any { it.matchesPractice(level, includeInformal) }))
            return currentData.copy(widgetSessions = currentData.widgetSessions + (widgetId to fresh(null)))
        if (action == WidgetAction.RENDER) {
            return if (old.complete && old.remaining(time) == 0L)
                currentData.copy(widgetSessions = currentData.widgetSessions +
                    (widgetId to fresh(old))) else currentData
        }
        // PendingIntents from an old face/card cannot double-rate or skip the following card.
        if (old.id != expectedSession || old.position != expectedPosition || old.revealed != expectedRevealed ||
            old.textOffset != expectedTextOffset) return currentData
        fun withSession(session: WidgetSession) = currentData.copy(widgetSessions = currentData.widgetSessions + (widgetId to session))
        when (action) {
            WidgetAction.REFRESH -> return if (old.complete || old.empty) withSession(fresh(old)) else currentData
            WidgetAction.REVEAL -> return if (!old.complete && !old.empty)
                withSession(old.copy(revealed = !old.revealed, textOffset = 0)) else currentData
            WidgetAction.NEXT_PART -> {
                val card = old.current ?: return currentData
                val text = if (old.revealed) card.answer(old.reverse) else card.prompt(old.reverse)
                return if (nextTextOffset > old.textOffset && nextTextOffset < text.length &&
                    !Character.isLowSurrogate(text[nextTextOffset]))
                    withSession(old.copy(textOffset = nextTextOffset)) else currentData
            }
            WidgetAction.UNDO -> {
                val undo = old.undo ?: return currentData
                if (currentData.reviews[undo.wordId]?.lastEventId != undo.eventId) return withSession(old.copy(undo = null))
                val reviews = if (undo.previous == null) currentData.reviews - undo.wordId else currentData.reviews + (undo.wordId to undo.previous)
                return currentData.copy(reviews = reviews,
                    dailyCounts = currentData.dailyCounts + (undo.day to ((currentData.dailyCounts[undo.day] ?: 0) - 1).coerceAtLeast(0)),
                    widgetRevision = currentData.widgetRevision + 1,
                    widgetSessions = currentData.widgetSessions + (widgetId to old.copy(position = old.position - 1,
                        revealed = false, finishedAt = null, undo = null, textOffset = 0)))
            }
            WidgetAction.KNOWN, WidgetAction.AGAIN -> {
                val card = old.current ?: return currentData
                if (!old.revealed) return currentData
                val event = "${old.id}-${old.position}"
                val previous = currentData.reviews[card.wordId]
                // A launcher cannot measure attention time. Word ratings are explicit self-reports;
                // sentence recall has context and keeps the underlying word in Learning.
                val review = ReviewEngine.rate(previous ?: Review(), action == WidgetAction.KNOWN, 0,
                    assisted = card.sentence, thresholdSeconds = currentData.preferences.recallSeconds, now = time.wallMs).copy(lastEventId = event)
                val position = old.position + 1
                return currentData.copy(reviews = currentData.reviews + (card.wordId to review),
                    dailyCounts = currentData.dailyCounts + (day to ((currentData.dailyCounts[day] ?: 0) + 1)),
                    widgetRevision = currentData.widgetRevision + 1,
                    widgetSessions = currentData.widgetSessions + (widgetId to old.copy(position = position, revealed = false, textOffset = 0,
                        finishedAt = time.takeIf { position == old.cards.size },
                        undo = WidgetUndo(card.wordId, event, previous, day))))
            }
            WidgetAction.RENDER -> return currentData
        }
    }
}
