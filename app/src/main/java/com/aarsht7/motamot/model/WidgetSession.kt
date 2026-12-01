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
                   reverse: Boolean, now: Long, level: CefrLevel? = null): WidgetSession {
        val matching = words.filter { it.matchesLevel(level) }
        if (matching.isEmpty()) return WidgetSession(UUID.randomUUID().toString(), emptyList(), reverse = reverse, level = level)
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
                sentence = index % 3 == 2, level = word.level)
        }, reverse = reverse, nextOffset = (matching.indexOfFirst { it.id == chosen.last().id } + 1) % matching.size, level = level)
    }

    /** A single reduction is committed with the review, daily count and card cursor in one atomic write. */
    fun apply(data: LearningData, words: List<Word>, widgetId: Int, action: WidgetAction, time: WidgetTime,
              day: String, expectedSession: String = "", expectedPosition: Int = -1,
              expectedRevealed: Boolean = false, expectedTextOffset: Int = 0, nextTextOffset: Int = 0): LearningData {
        require(widgetId > 0)
        val old = data.widgetSessions[widgetId]
        val level = data.preferences.practiceLevel
        fun fresh(previous: WidgetSession?) = newSession(words, data.reviews, previous, data.preferences.reverse, time.wallMs, level)
        if (old == null) {
            if (data.widgetSessions.size >= 16) return data
            return data.copy(widgetSessions = data.widgetSessions +
                (widgetId to fresh(null)))
        }
        // An explicit level change starts a matching deck. Old card intents cannot rate its first card.
        if (old.level != level || (old.empty && words.any { it.matchesLevel(level) }))
            return data.copy(widgetSessions = data.widgetSessions + (widgetId to fresh(null)))
        if (action == WidgetAction.RENDER) {
            return if (old.complete && old.remaining(time) == 0L)
                data.copy(widgetSessions = data.widgetSessions +
                    (widgetId to fresh(old))) else data
        }
        // PendingIntents from an old face/card cannot double-rate or skip the following card.
        if (old.id != expectedSession || old.position != expectedPosition || old.revealed != expectedRevealed ||
            old.textOffset != expectedTextOffset) return data
        fun withSession(session: WidgetSession) = data.copy(widgetSessions = data.widgetSessions + (widgetId to session))
        when (action) {
            WidgetAction.REFRESH -> return if (old.complete || old.empty) withSession(fresh(old)) else data
            WidgetAction.REVEAL -> return if (!old.complete && !old.empty)
                withSession(old.copy(revealed = !old.revealed, textOffset = 0)) else data
            WidgetAction.NEXT_PART -> {
                val card = old.current ?: return data
                val text = if (old.revealed) card.answer(old.reverse) else card.prompt(old.reverse)
                return if (nextTextOffset > old.textOffset && nextTextOffset < text.length &&
                    !Character.isLowSurrogate(text[nextTextOffset]))
                    withSession(old.copy(textOffset = nextTextOffset)) else data
            }
            WidgetAction.UNDO -> {
                val undo = old.undo ?: return data
                if (data.reviews[undo.wordId]?.lastEventId != undo.eventId) return withSession(old.copy(undo = null))
                val reviews = if (undo.previous == null) data.reviews - undo.wordId else data.reviews + (undo.wordId to undo.previous)
                return data.copy(reviews = reviews,
                    dailyCounts = data.dailyCounts + (undo.day to ((data.dailyCounts[undo.day] ?: 0) - 1).coerceAtLeast(0)),
                    widgetRevision = data.widgetRevision + 1,
                    widgetSessions = data.widgetSessions + (widgetId to old.copy(position = old.position - 1,
                        revealed = false, finishedAt = null, undo = null, textOffset = 0)))
            }
            WidgetAction.KNOWN, WidgetAction.AGAIN -> {
                val card = old.current ?: return data
                if (!old.revealed) return data
                val event = "${old.id}-${old.position}"
                val previous = data.reviews[card.wordId]
                // A launcher cannot measure attention time. Word ratings are explicit self-reports;
                // sentence recall has context and keeps the underlying word in Learning.
                val review = ReviewEngine.rate(previous ?: Review(), action == WidgetAction.KNOWN, 0,
                    assisted = card.sentence, thresholdSeconds = data.preferences.recallSeconds, now = time.wallMs).copy(lastEventId = event)
                val position = old.position + 1
                return data.copy(reviews = data.reviews + (card.wordId to review),
                    dailyCounts = data.dailyCounts + (day to ((data.dailyCounts[day] ?: 0) + 1)),
                    widgetRevision = data.widgetRevision + 1,
                    widgetSessions = data.widgetSessions + (widgetId to old.copy(position = position, revealed = false, textOffset = 0,
                        finishedAt = time.takeIf { position == old.cards.size },
                        undo = WidgetUndo(card.wordId, event, previous, day))))
            }
            WidgetAction.RENDER -> return data
        }
    }
}
