package com.aarsht7.motamot

import com.aarsht7.motamot.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReviewEngineTest {
    private val now = 1_000_000L
    @Test fun `fast recall grows intervals and lapse resets them`() {
        val first = ReviewEngine.rate(Review(), true, 12000, false, 12, now)
        assertEquals(Knowledge.KNOWN, first.knowledge)
        assertEquals(now + 86_400_000, first.dueAt)
        val next = ReviewEngine.rate(first, true, 400, false, 12, now)
        assertEquals(now + 3 * 86_400_000L, next.dueAt)
        val missed = ReviewEngine.rate(next, false, 400, false, 12, now)
        assertEquals(Knowledge.AGAIN, missed.knowledge)
        assertEquals(0, missed.successes)
        assertEquals(now + 600_000, missed.dueAt)
    }
    @Test fun `slow or assisted recall stays in learning`() {
        val slow = ReviewEngine.rate(Review(), true, 12001, false, 12, now)
        val helped = ReviewEngine.rate(Review(), true, 300, true, 12, now)
        assertEquals(Knowledge.LEARNING, slow.knowledge)
        assertEquals(Knowledge.LEARNING, helped.knowledge)
        assertEquals(now + 86_400_000, helped.dueAt)
    }
    @Test fun `daily queue keeps future reviews out and due words before new words`() {
        val words = listOf(word("new"), word("due"), word("later"))
        val reviews = mapOf("due" to Review(Knowledge.AGAIN, dueAt = now), "later" to Review(Knowledge.KNOWN, dueAt = now + 1))
        assertEquals(listOf("due", "new"), ReviewEngine.queue(words, reviews, StudyMode.DAILY, now))
        assertEquals(listOf("due"), ReviewEngine.queue(words, reviews, StudyMode.LEARNING, now))
        assertEquals(3, ReviewEngine.queue(words, reviews, StudyMode.ALL, now).size)
    }
    @Test fun `recall excludes background time and stops on reveal`() {
        var time = 0L
        val clock = RecallClock { time }
        clock.start(); time = 3000; clock.pause()
        time = 600_000; clock.start(); time += 2000; clock.reveal()
        time += 20_000; clock.start()
        assertEquals(5000, clock.elapsed())
        clock.reset(); clock.start(); time += 7
        assertEquals(7, clock.elapsed())
    }
    @Test fun `streak gives today a chance to be completed`() {
        val today = LocalDate.of(2026, 12, 1)
        val counts = mapOf("2026-11-30" to 2, "2026-11-29" to 1, "2026-11-27" to 4)
        assertEquals(2, ReviewEngine.streak(counts, today))
        assertEquals(3, ReviewEngine.streak(counts + ("2026-12-01" to 1), today))
    }
    @Test fun `app versions compare numerically and reject malformed releases`() {
        assertTrue(isNewer("0.10.0", "0.9.9"))
        assertFalse(isNewer("0.1.0", "0.1.0"))
        assertFalse(isNewer("bad", "0.1.0"))
        assertFalse(isNewer("0.0.9", "0.1.0"))
    }
    @Test fun `informal filtering combines with levels and every study mode without changing reviews`() {
        val now = 1000L
        val words = listOf(word("neutral-due").copy(level = CefrLevel.A1),
            word("informal-due").copy(level = CefrLevel.A1, informal = true),
            word("neutral-later").copy(level = CefrLevel.A1),
            word("other-level").copy(level = CefrLevel.C2))
        val reviews = mapOf("neutral-due" to Review(Knowledge.LEARNING, dueAt = 0),
            "informal-due" to Review(Knowledge.AGAIN, dueAt = 0),
            "neutral-later" to Review(Knowledge.KNOWN, dueAt = 5000))
        assertEquals(listOf("neutral-due"), ReviewEngine.queue(words, reviews, StudyMode.DAILY, now, CefrLevel.A1, false))
        assertEquals(listOf("neutral-due"), ReviewEngine.queue(words, reviews, StudyMode.LEARNING, now, CefrLevel.A1, false))
        assertEquals(setOf("neutral-due", "neutral-later"),
            ReviewEngine.queue(words, reviews, StudyMode.ALL, now, CefrLevel.A1, false).toSet())
        assertEquals(3, ReviewEngine.queue(words, reviews, StudyMode.ALL, now, CefrLevel.A1, true).size)
        assertEquals(3, ReviewEngine.queue(words, reviews, StudyMode.ALL, now, includeInformal = false).size)
        assertEquals(setOf("neutral-due", "informal-due", "neutral-later"), reviews.keys)
        assertEquals(5000L, reviews.getValue("neutral-later").dueAt)
    }

    private fun word(id: String) = Word(id, id, id, "phrase", topic = "Test", example = "Test", exampleEnglish = "Test")

    @Test fun `level composes with due learning and all word scopes`() {
        val words = listOf(word("beginner").copy(level = CefrLevel.A1),
            word("advanced-due").copy(level = CefrLevel.C1), word("advanced-later").copy(level = CefrLevel.C1), word("unrated"))
        val reviews = mapOf("advanced-due" to Review(Knowledge.AGAIN, dueAt = now),
            "advanced-later" to Review(Knowledge.LEARNING, dueAt = now + 86_400_000))
        assertEquals(listOf("beginner"), ReviewEngine.queue(words, reviews, StudyMode.ALL, now, CefrLevel.A1))
        assertEquals(listOf("advanced-due"), ReviewEngine.queue(words, reviews, StudyMode.DAILY, now, CefrLevel.C1))
        assertEquals(setOf("advanced-due", "advanced-later"), ReviewEngine.queue(words, reviews, StudyMode.LEARNING, now, CefrLevel.C1).toSet())
        assertEquals(2, ReviewEngine.queue(words, reviews, StudyMode.ALL, now, CefrLevel.C1).size)
        assertTrue(ReviewEngine.queue(words, reviews, StudyMode.ALL, now, CefrLevel.C2).isEmpty())
        assertEquals(4, ReviewEngine.queue(words, reviews, StudyMode.ALL, now).size)
    }
}
