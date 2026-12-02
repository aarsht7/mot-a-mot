package com.aarsht7.motamot.model

import java.time.LocalDate

/** Small, deterministic scheduling policy. It is not a calibrated FSRS model. */
object ReviewEngine {
    private const val MINUTE = 60_000L
    private const val DAY = 86_400_000L
    private val intervals = listOf(1, 3, 7, 14, 30, 60)

    fun rate(previous: Review, knows: Boolean, elapsedMs: Long, assisted: Boolean,
             thresholdSeconds: Int, now: Long): Review {
        val fastRecall = knows && !assisted && elapsedMs <= thresholdSeconds * 1000L
        val state = when { !knows -> Knowledge.AGAIN; fastRecall -> Knowledge.KNOWN; else -> Knowledge.LEARNING }
        val successes = if (fastRecall) (previous.successes + 1).coerceAtMost(100000) else 0
        val delay = when (state) {
            Knowledge.AGAIN -> 10 * MINUTE
            Knowledge.LEARNING -> DAY
            else -> intervals[(successes - 1).coerceIn(intervals.indices)] * DAY
        }
        return Review(state, successes, now + delay, (previous.reviews + 1).coerceAtMost(1000000))
    }

    fun queue(words: List<Word>, reviews: Map<String, Review>, mode: StudyMode, now: Long,
              level: CefrLevel? = null, includeInformal: Boolean = true): List<String> =
        words.filter { word ->
            val r = reviews[word.id] ?: Review()
            word.matchesPractice(level, includeInformal) && when (mode) {
                StudyMode.DAILY -> r.dueAt <= now
                StudyMode.LEARNING -> r.knowledge in setOf(Knowledge.AGAIN, Knowledge.LEARNING)
                StudyMode.ALL -> true
            }
        }.sortedWith(compareBy<Word> {
            val r = reviews[it.id] ?: Review()
            if (r.knowledge == Knowledge.NEW) 1 else 0
        }.thenBy { reviews[it.id]?.dueAt ?: 0L }).map { it.id }

    fun streak(counts: Map<String, Int>, today: LocalDate): Int {
        var date = if ((counts[today.toString()] ?: 0) > 0) today else today.minusDays(1)
        var total = 0
        while ((counts[date.toString()] ?: 0) > 0) { total++; date = date.minusDays(1) }
        return total
    }
}
