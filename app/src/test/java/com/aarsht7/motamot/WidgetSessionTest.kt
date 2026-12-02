package com.aarsht7.motamot

import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class WidgetSessionTest {
    @Test fun `reading long text never counts as a review and stale page taps are ignored`() {
        val long = words.first().copy(french = "Une question assez longue pour plusieurs parties.",
            english = "A question long enough to need several readable parts.")
        var data = WidgetSessionEngine.apply(LearningData(), listOf(long), 7, WidgetAction.RENDER, now, day)
        val first = data.widgetSessions.getValue(7)
        data = WidgetSessionEngine.apply(data, listOf(long), 7, WidgetAction.NEXT_PART, now, day,
            first.id, 0, false, 0, 12).validated()
        assertEquals(12, data.widgetSessions.getValue(7).textOffset)
        assertTrue(data.reviews.isEmpty())
        assertTrue(data.dailyCounts.isEmpty())
        assertNull(data.widgetSessions.getValue(7).finishedAt)
        val stale = WidgetSessionEngine.apply(data, listOf(long), 7, WidgetAction.NEXT_PART, now, day,
            first.id, 0, false, 0, 24)
        assertEquals(data, stale)
        data = WidgetSessionEngine.apply(data, listOf(long), 7, WidgetAction.REVEAL, now, day,
            first.id, 0, false, 12).validated()
        assertEquals(0, data.widgetSessions.getValue(7).textOffset)
        data = WidgetSessionEngine.apply(data, listOf(long), 7, WidgetAction.NEXT_PART, now, day,
            first.id, 0, true, 0, 10).validated()
        // Offsets survive process death along with the frozen face.
        data = codec.decodeFromString<LearningData>(codec.encodeToString(data)).validated()
        assertEquals(10, data.widgetSessions.getValue(7).textOffset)
        data = WidgetSessionEngine.apply(data, listOf(long), 7, WidgetAction.KNOWN, now, day,
            first.id, 0, true, 10).validated()
        assertEquals(1, data.dailyCounts[day])
        assertEquals(0, data.widgetSessions.getValue(7).textOffset)
        assertEquals(now, data.widgetSessions.getValue(7).finishedAt)
    }
    @Test fun `level changes replace the deck without losing ratings and ignore old taps`() {
        val scoped = words.mapIndexed { index, word -> word.copy(level = if (index % 2 == 0) CefrLevel.A1 else CefrLevel.C2) }
        var data = LearningData(preferences = Preferences(practiceLevel = CefrLevel.A1))
        fun apply(action: WidgetAction, expected: WidgetSession? = data.widgetSessions[7]): LearningData =
            WidgetSessionEngine.apply(data, scoped, 7, action, now, day, expected?.id.orEmpty(),
                expected?.position ?: -1, expected?.revealed ?: false).validated()
        data = apply(WidgetAction.RENDER)
        assertEquals(15, data.widgetSessions.getValue(7).cards.size)
        assertTrue(data.widgetSessions.getValue(7).cards.all { it.level == CefrLevel.A1 })
        data = apply(WidgetAction.REVEAL)
        val old = data.widgetSessions.getValue(7)
        data = apply(WidgetAction.KNOWN)
        val reviewed = data.reviews
        data = data.copy(preferences = data.preferences.copy(practiceLevel = CefrLevel.C2))
        data = apply(WidgetAction.KNOWN, old)
        val fresh = data.widgetSessions.getValue(7)
        assertNotEquals(old.id, fresh.id)
        assertEquals(0, fresh.position)
        assertTrue(fresh.cards.all { it.level == CefrLevel.C2 })
        assertEquals(reviewed, data.reviews)
        assertEquals(1, data.dailyCounts[day])
        data = apply(WidgetAction.KNOWN, old)
        assertEquals(0, data.widgetSessions.getValue(7).position)
        assertEquals(1, data.dailyCounts[day])
    }

    @Test fun `an empty level stays idle and starts when matching content arrives`() {
        val beginner = words.map { it.copy(level = CefrLevel.A1) }
        var data = LearningData(preferences = Preferences(practiceLevel = CefrLevel.C2))
        data = WidgetSessionEngine.apply(data, beginner, 7, WidgetAction.RENDER, now, day).validated()
        assertTrue(data.widgetSessions.getValue(7).empty)
        assertFalse(data.widgetSessions.getValue(7).complete)
        assertNull(data.widgetSessions.getValue(7).finishedAt)
        val incoming = beginner + words.first().copy(id = "advanced", level = CefrLevel.C2)
        data = WidgetSessionEngine.apply(data, incoming, 7, WidgetAction.RENDER, now, day).validated()
        assertEquals(listOf("advanced"), data.widgetSessions.getValue(7).cards.map { it.wordId })
        assertTrue(data.reviews.isEmpty())
    }
    @Test fun `informal filter replaces widget decks preserves reviews and rejects stale taps`() {
        val mixed = words.mapIndexed { index, word -> word.copy(level = if (index < 60) CefrLevel.A1 else CefrLevel.C2,
            informal = index % 3 == 0) }
        var data = LearningData(preferences = Preferences(practiceLevel = CefrLevel.A1))
        data = WidgetSessionEngine.apply(data, mixed, 7, WidgetAction.RENDER, now, day).validated()
        var first = data.widgetSessions.getValue(7)
        data = WidgetSessionEngine.apply(data, mixed, 7, WidgetAction.REVEAL, now, day, first.id, 0, false).validated()
        first = data.widgetSessions.getValue(7)
        data = WidgetSessionEngine.apply(data, mixed, 7, WidgetAction.KNOWN, now, day, first.id, 0, true).validated()
        val reviews = data.reviews
        data = data.copy(preferences = data.preferences.copy(includeInformal = false))
        data = WidgetSessionEngine.apply(data, mixed, 7, WidgetAction.KNOWN, now, day, first.id, 0, true).validated()
        val fresh = data.widgetSessions.getValue(7)
        assertNotEquals(first.id, fresh.id)
        assertEquals(15, fresh.cards.size)
        assertTrue(fresh.cards.all { it.level == CefrLevel.A1 && !it.informal })
        assertFalse(fresh.includeInformal)
        assertEquals(0, fresh.position)
        assertEquals(reviews, data.reviews)
        assertEquals(1, data.dailyCounts[day])
        assertEquals(data, WidgetSessionEngine.apply(data, mixed, 7, WidgetAction.KNOWN, now, day, first.id, 0, true))
    }

    @Test fun `an excluded informal-only deck stays idle until its filter is enabled`() {
        val informal = words.take(4).map { it.copy(level = CefrLevel.A1, informal = true) }
        var data = LearningData(preferences = Preferences(practiceLevel = CefrLevel.A1, includeInformal = false))
        data = WidgetSessionEngine.apply(data, informal, 7, WidgetAction.RENDER, now, day).validated()
        assertTrue(data.widgetSessions.getValue(7).empty)
        assertNull(data.widgetSessions.getValue(7).finishedAt)
        assertEquals(data, WidgetSessionEngine.apply(data, informal, 7, WidgetAction.RENDER, later(1000), day))
        data = data.copy(preferences = data.preferences.copy(includeInformal = true))
        data = WidgetSessionEngine.apply(data, informal, 7, WidgetAction.RENDER, now, day).validated()
        assertEquals(4, data.widgetSessions.getValue(7).cards.size)
        assertTrue(data.widgetSessions.getValue(7).cards.all { it.informal })
        assertTrue(data.reviews.isEmpty())
    }

    @Test fun `legacy widget gets informal metadata without losing its current face or page`() {
        val raw = """{"widgetSessions":{"7":{"id":"legacy","cards":[{"wordId":"legacy-word","french":"C’est chouette !","english":"That is great!","example":"Ce livre est chouette.","exampleEnglish":"This book is great.","kind":"phrase"}],"revealed":true,"textOffset":3}}}"""
        val before = com.aarsht7.motamot.data.codec.decodeFromString<LearningData>(raw).validated()
        val word = Word("legacy-word", "C’est chouette !", "That is great!", "phrase", topic = "Greetings",
            example = "Ce livre est chouette.", exampleEnglish = "This book is great.", informal = true)
        val after = WidgetSessionEngine.apply(before, listOf(word), 7, WidgetAction.RENDER, now, day).validated()
        val old = before.widgetSessions.getValue(7)
        val updated = after.widgetSessions.getValue(7)
        assertEquals(old.id, updated.id)
        assertEquals(old.position, updated.position)
        assertEquals(old.revealed, updated.revealed)
        assertEquals(old.textOffset, updated.textOffset)
        assertEquals(old.finishedAt, updated.finishedAt)
        assertEquals(old.current!!.prompt(old.reverse), updated.current!!.prompt(updated.reverse))
        assertTrue(updated.current!!.informal)
        assertTrue(after.reviews.isEmpty())
    }

    private val words = (0 until 80).map { Word("word-$it", "mot $it", "word $it", "phrase",
        topic = "Test", example = "Une phrase $it.", exampleEnglish = "A sentence $it.") }
    private val day = "2026-12-01"
    private val now = WidgetTime(1_800_000_000_000, 10_000, 4)
    private fun later(ms: Long) = now.copy(wallMs = now.wallMs + ms, elapsedMs = now.elapsedMs + ms)
    private fun start() = WidgetSessionEngine.apply(LearningData(), words, 7, WidgetAction.RENDER, now, day)
    private fun act(data: LearningData, action: WidgetAction, time: WidgetTime = now): LearningData {
        val session = data.widgetSessions.getValue(7)
        return WidgetSessionEngine.apply(data, words, 7, action, time, day, session.id, session.position, session.revealed).validated()
    }
    private fun finish(initial: LearningData = start(), time: WidgetTime = now): LearningData {
        var data = initial
        while (!data.widgetSessions.getValue(7).complete) {
            if (!data.widgetSessions.getValue(7).revealed) data = act(data, WidgetAction.REVEAL, time)
            data = act(data, WidgetAction.KNOWN, time)
        }
        return data
    }

    @Test fun `deck has fifteen distinct cards including five contextual sentences`() {
        val session = start().widgetSessions.getValue(7)
        assertEquals(15, session.cards.size)
        assertEquals(15, session.cards.map { it.wordId }.toSet().size)
        assertEquals(5, session.cards.count { it.sentence })
        assertEquals("mot 0", session.current!!.prompt(false))
        assertEquals("word 0", session.current!!.answer(false))
        assertEquals("word 0", session.current!!.prompt(true))
        assertEquals("mot 0", session.current!!.answer(true))
        assertEquals("Une phrase 2.", session.cards[2].prompt(false))
        val short = WidgetSessionEngine.newSession(words.take(4), emptyMap(), null, false, now.wallMs)
        assertEquals(4, short.cards.size)
        short.validated()
    }

    @Test fun `unfinished deck persists without starting the hour timer`() {
        var data = start()
        repeat(14) { data = act(act(data, WidgetAction.REVEAL), WidgetAction.KNOWN) }
        val session = data.widgetSessions.getValue(7)
        assertNull(session.finishedAt)
        assertEquals(14, data.dailyCounts[day])
        assertEquals(data, act(data, WidgetAction.RENDER, later(24 * 3_600_000L)))
        assertEquals(data, act(data, WidgetAction.REFRESH))
        data = act(act(data, WidgetAction.REVEAL), WidgetAction.KNOWN, later(90_000))
        assertEquals(later(90_000), data.widgetSessions.getValue(7).finishedAt)
        assertEquals(15, data.dailyCounts[day])
    }

    @Test fun `fresh deck is available one hour after the last review and avoids previous words`() {
        val data = finish(time = later(120_000))
        val original = data.widgetSessions.getValue(7)
        assertEquals(3_600_000L, original.remaining(later(120_000)))
        assertEquals(data, act(data, WidgetAction.RENDER, later(120_000 + 3_599_999)))
        val fresh = act(data, WidgetAction.RENDER, later(120_000 + 3_600_000))
        val session = fresh.widgetSessions.getValue(7)
        assertNotEquals(original.id, session.id)
        assertTrue(session.cards.none { card -> original.cards.any { it.wordId == card.wordId } })
        assertEquals(0, session.position)
        assertEquals(15, fresh.dailyCounts[day])
        assertEquals(fresh, act(fresh, WidgetAction.RENDER, later(24 * 3_600_000L)))
    }

    @Test fun `manual refresh bypasses only a finished deck's wait`() {
        val finished = finish()
        val fresh = act(finished, WidgetAction.REFRESH)
        assertNotEquals(finished.widgetSessions.getValue(7).id, fresh.widgetSessions.getValue(7).id)
        assertEquals(0, fresh.widgetSessions.getValue(7).position)
        assertEquals(15, fresh.dailyCounts[day])
        assertEquals(fresh, act(fresh, WidgetAction.REFRESH))
    }

    @Test fun `ratings require reveal and old taps cannot double count or skip cards`() {
        val initial = start()
        assertEquals(initial, act(initial, WidgetAction.KNOWN))
        val revealed = act(initial, WidgetAction.REVEAL)
        val saved = act(revealed, WidgetAction.AGAIN)
        val old = revealed.widgetSessions.getValue(7)
        val duplicate = WidgetSessionEngine.apply(saved, words, 7, WidgetAction.AGAIN, now, day,
            old.id, old.position, old.revealed)
        assertEquals(saved, duplicate)
        assertEquals(1, saved.dailyCounts[day])
        assertEquals(Knowledge.AGAIN, saved.reviews.getValue(old.current!!.wordId).knowledge)
        val fresh = act(finish(saved), WidgetAction.REFRESH)
        assertEquals(fresh, WidgetSessionEngine.apply(fresh, words, 7, WidgetAction.REVEAL, now, day,
            old.id, old.position, old.revealed))
    }

    @Test fun `sentence recall stays learning while explicit word recall can be known`() {
        val data = finish()
        val session = data.widgetSessions.getValue(7)
        session.cards.forEach { card ->
            assertEquals(if (card.sentence) Knowledge.LEARNING else Knowledge.KNOWN,
                data.reviews.getValue(card.wordId).knowledge)
        }
    }

    @Test fun `undo final review removes cooldown and regrading starts a new hour`() {
        val finished = finish()
        var data = act(finished, WidgetAction.UNDO, later(10_000))
        val session = data.widgetSessions.getValue(7)
        assertEquals(14, session.position)
        assertNull(session.finishedAt)
        assertNull(data.reviews[session.current!!.wordId])
        assertEquals(14, data.dailyCounts[day])
        data = act(act(data, WidgetAction.REVEAL, later(20_000)), WidgetAction.AGAIN, later(20_000))
        assertEquals(later(20_000), data.widgetSessions.getValue(7).finishedAt)
        assertEquals(3_600_000L, data.widgetSessions.getValue(7).remaining(later(20_000)))
    }

    @Test fun `undo does not overwrite a newer app review`() {
        val data = act(act(start(), WidgetAction.REVEAL), WidgetAction.KNOWN)
        val id = data.widgetSessions.getValue(7).undo!!.wordId
        val newer = data.copy(reviews = data.reviews + (id to Review(Knowledge.AGAIN, reviews = 2, lastEventId = "app-event")),
            dailyCounts = mapOf(day to 2))
        val undone = act(newer, WidgetAction.UNDO)
        assertEquals(newer.reviews, undone.reviews)
        assertEquals(2, undone.dailyCounts[day])
        assertEquals(1, undone.widgetSessions.getValue(7).position)
        assertNull(undone.widgetSessions.getValue(7).undo)
    }

    @Test fun `same-boot clock changes cannot bypass cooldown and reboot uses persisted wall time`() {
        val session = finish().widgetSessions.getValue(7)
        assertEquals(3_599_000L, session.remaining(now.copy(wallMs = now.wallMs + 86_400_000, elapsedMs = now.elapsedMs + 1000)))
        assertEquals(3_599_000L, session.remaining(now.copy(wallMs = now.wallMs - 86_400_000, elapsedMs = now.elapsedMs + 1000)))
        assertEquals(3_598_000L, session.remaining(now.copy(wallMs = now.wallMs + 2000, elapsedMs = 100, bootCount = 5)))
    }

    @Test fun `session and progress survive serialization and old backups gain safe defaults`() {
        val data = finish()
        assertEquals(data, codec.decodeFromString<LearningData>(codec.encodeToString(data)).validated())
        val old = codec.decodeFromString<LearningData>("""{"schemaVersion":1,"reviews":{"old":{"knowledge":"KNOWN","successes":1,"dueAt":42,"reviews":1}}}""").validated()
        assertTrue(old.widgetSessions.isEmpty())
        assertEquals("", old.reviews.getValue("old").lastEventId)
        assertEquals(0L, old.widgetRevision)
    }
}
